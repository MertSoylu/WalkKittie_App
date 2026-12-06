package com.mert.paticat

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.mert.paticat.ui.screens.walk.TempoTier
import com.mert.paticat.ui.screens.walk.WalkSessionState
import com.mert.paticat.utils.NotificationChannels
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import kotlin.math.abs

/**
 * Foreground service that counts steps while the app is closed.
 *
 * The sensor framework calls [onSensorChanged] on the main thread; it only records the latest
 * value and wakes one consumer coroutine. That consumer applies readings through [StepLedger],
 * so ledger writes never overlap and the sensor callback never blocks.
 */
@AndroidEntryPoint
class StepCounterService : Service(), SensorEventListener {

    @Inject lateinit var stepLedger: StepLedger
    @Inject lateinit var walkSessionManager: WalkSessionManager

    private lateinit var sensorManager: SensorManager
    private var stepSensor: Sensor? = null
    private var usesDetector = false
    private var listening = false

    /** Latency the sensor is currently registered with. Short while a walk runs, batched otherwise. */
    private var registeredLatencyUs = BATCH_LATENCY_US
    private val mainHandler = Handler(Looper.getMainLooper())

    /** Latest walk state. Written by the walk collector, read here when building the notification. */
    @Volatile private var walk = WalkSessionState()
    private var lastWalkNotice: WalkNotice? = null

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + serviceJob)

    /** Conflated: a burst of sensor events costs a single ledger write. */
    private val wakeups = Channel<Unit>(Channel.CONFLATED)

    @Volatile private var latestCounter: Long = -1L
    private val pendingDetections = AtomicLong(0L)

    /** What the notification currently shows; used to throttle updates. */
    private var shownDate = ""
    private var shownSteps = 0
    private var shownGoal = DEFAULT_STEP_GOAL

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        // Prefer the cumulative counter; the detector emits one event per step and is the fallback
        stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        usesDetector = stepSensor?.type == Sensor.TYPE_STEP_DETECTOR

        scope.launch {
            wakeups.receiveAsFlow().collect { processPending() }
        }

        scope.launch {
            walkSessionManager.state.collect { state ->
                walk = state
                val notice = WalkNotice(state.active, state.paused, state.tier)
                if (notice != lastWalkNotice) {
                    lastWalkNotice = notice
                    mainHandler.post { applySensorLatency() }
                    refreshNotification()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                return START_NOT_STICKY
            }
            ACTION_SYNC -> {
                // Re-applies the latest reading (writes the DB row); meaningless when not tracking
                if (!listening) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                wakeups.trySend(Unit)
                return START_STICKY
            }
        }

        // startForegroundService() requires startForeground() within seconds, even if we stop after
        if (!enterForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (!startTracking()) {
            stopTracking()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun enterForeground(): Boolean = try {
        val notification = buildNotification(shownSteps, shownGoal)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        true
    } catch (e: RuntimeException) {
        // ForegroundServiceStartNotAllowedException (Android 12+ background limits) or
        // SecurityException (health type without its permissions, Android 14+)
        Log.w(TAG, "Could not enter the foreground", e)
        false
    }

    private fun startTracking(): Boolean {
        if (listening) return true

        val sensor = stepSensor
        if (sensor == null) {
            Log.w(TAG, "No step sensor on this device")
            return false
        }
        if (!hasActivityRecognition(this)) {
            Log.w(TAG, "ACTIVITY_RECOGNITION not granted")
            return false
        }

        val latency = wantedLatencyUs()
        listening = try {
            // Hardware batching cuts CPU wakeups; the 90 s latency is fine for a daily total
            sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, latency)
        } catch (e: SecurityException) {
            Log.w(TAG, "Sensor registration denied", e)
            false
        }
        if (!listening) return false
        registeredLatencyUs = latency

        isRunning = true
        startMidnightTicker()
        wakeups.trySend(Unit)
        return true
    }

    private fun stopTracking() {
        unregisterSensor()
        isRunning = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun unregisterSensor() {
        if (listening) {
            sensorManager.unregisterListener(this)
            listening = false
        }
    }

    private fun wantedLatencyUs(): Int = if (walk.active) WALK_LATENCY_US else BATCH_LATENCY_US

    /** Re-registers the sensor when a walk starts or ends so its steps arrive with low latency. Main thread. */
    private fun applySensorLatency() {
        if (!listening) return
        val sensor = stepSensor ?: return
        val wanted = wantedLatencyUs()
        if (wanted == registeredLatencyUs) return

        sensorManager.unregisterListener(this)
        listening = sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, wanted)
        if (listening) {
            registeredLatencyUs = wanted
        } else {
            // Keep counting: fall back to batched delivery, and let the watchdog restart if even that fails
            Log.w(TAG, "Could not change sensor latency")
            listening = sensorManager.registerListener(
                this, sensor, SensorManager.SENSOR_DELAY_NORMAL, BATCH_LATENCY_US
            )
            registeredLatencyUs = BATCH_LATENCY_US
            if (!listening) isRunning = false
        }
    }

    /** Re-posts the ongoing notification in its current form. Only while the service is counting. */
    private fun refreshNotification() {
        if (!listening) return
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(shownSteps, shownGoal))
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event ?: return
        when (values.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> latestCounter = values.values[0].toLong()
            Sensor.TYPE_STEP_DETECTOR -> pendingDetections.incrementAndGet()
            else -> return
        }
        wakeups.trySend(Unit)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** Applies the newest reading. Runs only on the consumer coroutine. */
    private suspend fun processPending() {
        val today = LocalDate.now().toString()
        val elapsed = SystemClock.elapsedRealtime()
        val detections = if (usesDetector) pendingDetections.getAndSet(0L) else 0L
        try {
            val snapshot = if (usesDetector) {
                stepLedger.recordDetections(detections, elapsed, today)
            } else {
                val reading = latestCounter
                if (reading < 0) return
                stepLedger.recordCounter(reading, elapsed, today)
            }
            onSnapshot(snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Put detector events back so the next pass still counts them
            if (usesDetector) pendingDetections.addAndGet(detections)
            Log.e(TAG, "Failed to record steps", e)
        }
    }

    private fun onSnapshot(snapshot: StepSnapshot) {
        val dayChanged = snapshot.date != shownDate
        val goalChanged = snapshot.stepGoal != shownGoal
        val delta = if (walk.active) WALK_NOTIFICATION_STEP_DELTA else NOTIFICATION_STEP_DELTA
        val bigEnough = abs(snapshot.steps - shownSteps) >= delta
        if (!dayChanged && !goalChanged && !bigEnough) return

        shownDate = snapshot.date
        shownSteps = snapshot.steps
        shownGoal = snapshot.stepGoal
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(shownSteps, shownGoal))

        // The widget is cosmetic; a failure here must not affect counting
        runCatching { WidgetUpdater.refreshFromStorage(applicationContext) }
    }

    /**
     * The day only changes when a reading arrives. This wakes the ledger at local midnight so
     * yesterday is closed and the live counter resets even if the user is not walking.
     */
    private fun startMidnightTicker() {
        scope.launch {
            while (isActive) {
                delay(millisUntilMidnight())
                wakeups.trySend(Unit)
            }
        }
    }

    private fun millisUntilMidnight(): Long {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        return Duration.between(now, midnight).toMillis() + MIDNIGHT_MARGIN_MS
    }

    /**
     * Some vendors kill services when the task is swiped away even though the service is
     * foreground. Re-arm a start shortly after so counting resumes.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!listening) return
        try {
            val restart = PendingIntent.getForegroundService(
                applicationContext,
                REQUEST_RESTART,
                Intent(applicationContext, StepCounterService::class.java).setAction(ACTION_START),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            getSystemService(AlarmManager::class.java).set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + RESTART_DELAY_MS,
                restart
            )
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not schedule restart after task removal", e)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterSensor()
        isRunning = false
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun buildNotification(steps: Int, goal: Int): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_paw_small)
            .setContentTitle(getString(R.string.notif_channel_steps_name))
            .setContentText("$steps / $goal")
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        val current = walk
        if (current.active) {
            val stepsText = "${current.steps} ${getString(R.string.walk_steps)}"
            if (current.paused) {
                builder.setContentText("${getString(R.string.walk_paused)} · $stepsText")
                    .setUsesChronometer(false)
            } else {
                // The chronometer counts up from a base that matches the walk's active time
                builder.setContentText("${getString(tierLabelRes(current.tier))} · $stepsText")
                    .setUsesChronometer(true)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis() - current.elapsedSec * 1000L)
            }
        }
        return builder.build()
    }

    private fun tierLabelRes(tier: TempoTier): Int = when (tier) {
        TempoTier.EASY -> R.string.walk_tier_easy
        TempoTier.BRISK -> R.string.walk_tier_brisk
        TempoTier.FAST -> R.string.walk_tier_fast
        TempoTier.CAPPED -> R.string.walk_tier_capped
    }

    /** The walk fields the notification depends on. A change means the notification must be re-posted. */
    private data class WalkNotice(val active: Boolean, val paused: Boolean, val tier: TempoTier)

    companion object {
        private const val TAG = "StepCounterService"

        const val CHANNEL_ID = NotificationChannels.STEP_COUNTER_CHANNEL_ID
        const val NOTIFICATION_ID = 2001

        const val ACTION_START = "com.mert.paticat.START_STEP_COUNTER"
        const val ACTION_STOP = "com.mert.paticat.STOP_STEP_COUNTER"
        const val ACTION_SYNC = "com.mert.paticat.SYNC_STEP_COUNTER"

        /** True while this process is actively tracking. Read by the watchdog. */
        @Volatile
        var isRunning: Boolean = false
            private set

        private const val REQUEST_RESTART = 2002
        private const val BATCH_LATENCY_US = 90 * 1000 * 1000
        private const val RESTART_DELAY_MS = 1_000L
        private const val MIDNIGHT_MARGIN_MS = 1_000L
        private const val NOTIFICATION_STEP_DELTA = 100
        private const val WALK_NOTIFICATION_STEP_DELTA = 20
        private const val DEFAULT_STEP_GOAL = 8000

        /** Short batching while a walk runs, so cadence and coins follow the steps closely. */
        private const val WALK_LATENCY_US = 2 * 1000 * 1000

        /** Step counting needs ACTIVITY_RECOGNITION from Android 10 (API 29) on. */
        fun hasActivityRecognition(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

        fun hasStepSensor(context: Context): Boolean {
            val sensors = context.getSystemService(SensorManager::class.java)
            return sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null ||
                sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
        }

        /** Starts the foreground service. Refused starts are logged and retried later by the watchdog. */
        fun startService(context: Context) {
            if (!hasActivityRecognition(context)) return
            try {
                context.startForegroundService(
                    Intent(context, StepCounterService::class.java).setAction(ACTION_START)
                )
            } catch (e: RuntimeException) {
                Log.w(TAG, "startForegroundService refused", e)
            }
        }

        /** Asks a running service to re-apply its latest reading. Does nothing when it is not running. */
        fun requestSync(context: Context) {
            try {
                context.startService(Intent(context, StepCounterService::class.java).setAction(ACTION_SYNC))
            } catch (e: RuntimeException) {
                Log.w(TAG, "Sync request refused", e)
            }
        }

        fun stopService(context: Context) {
            try {
                context.stopService(Intent(context, StepCounterService::class.java))
            } catch (e: RuntimeException) {
                Log.w(TAG, "Stop request failed", e)
            }
        }
    }
}
