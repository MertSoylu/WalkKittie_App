package com.mert.paticat

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import com.mert.paticat.demo.DemoMode
import com.mert.paticat.domain.model.EconomyConfig
import com.mert.paticat.domain.repository.CatRepository
import com.mert.paticat.domain.repository.HealthRepository
import com.mert.paticat.domain.repository.UserProfileRepository
import com.mert.paticat.ui.screens.walk.TempoTier
import com.mert.paticat.ui.screens.walk.WalkSessionState
import com.mert.paticat.utils.CatLook
import com.mert.paticat.utils.KittieNotifications
import com.mert.paticat.utils.NotificationChannels
import com.mert.paticat.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject
import kotlin.math.abs

/**
 * Foreground service that counts steps while the app is closed.
 * Supports locale-formatted step notifications, active walk Pause/Resume/Finish quick actions
 * with deep-link to ActiveWalkScreen, persisted restart hydration, and Goal Achieved alerts.
 */
@AndroidEntryPoint
class StepCounterService : Service(), SensorEventListener {

    @Inject lateinit var stepLedger: StepLedger
    @Inject lateinit var walkSessionManager: WalkSessionManager
    @Inject lateinit var healthRepository: HealthRepository
    @Inject lateinit var userProfileRepository: UserProfileRepository
    @Inject lateinit var catRepository: CatRepository
    @Inject lateinit var userPreferencesRepository: UserPreferencesRepository
    @Inject lateinit var stepCounterManager: StepCounterManager

    private lateinit var sensorManager: SensorManager
    private var stepSensor: Sensor? = null
    private var usesDetector = false
    private var listening = false

    private var registeredLatencyUs = BATCH_LATENCY_US
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var walk = WalkSessionState()
    @Volatile private var appVisible = false
    private var lastWalkNotice: WalkNotice? = null

    private val serviceJob = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.IO + serviceJob)

    private val wakeups = Channel<Unit>(Channel.CONFLATED)

    /**
     * Readings not yet applied, oldest first, at most one per local day. Each sensor event is dated
     * by its own timestamp, so steps batched before midnight but delivered after it still land on
     * the day they were walked. Value = cumulative counter, or detector steps for that day.
     */
    private class Pending(val date: String, var value: Long)
    private val pendingLock = Any()
    private val pending = ArrayDeque<Pending>()
    @Volatile private var lastCounter: Long = -1L

    // Main-thread cache of the current local day's wall-clock bounds for dating events cheaply.
    private var dayStartMs = 0L
    private var dayEndMs = 0L
    private var dayLabel = ""
    @Volatile private var dayCacheValid = false

    private var widgetSteps = -1
    private var widgetPushedAtMs = 0L
    private var lookLoadedAtMs = 0L

    private val clockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SHUTDOWN -> flushSensor()
                else -> {
                    dayCacheValid = false
                    wakeups.trySend(Unit)
                }
            }
        }
    }
    private var clockReceiverRegistered = false

    private var shownDate = ""
    private var shownSteps = 0
    private var shownGoal = DEFAULT_STEP_GOAL

    /** The user's cat (name, coat, hat, pose) for the notification's large icon and copy. */
    @Volatile private var look: CatLook? = null

    private suspend fun refreshLook(force: Boolean = true) {
        val now = System.currentTimeMillis()
        if (!force && look != null && now - lookLoadedAtMs < LOOK_REFRESH_MS) return
        look = runCatching { CatLook.load(catRepository, userPreferencesRepository) }.getOrNull() ?: look
        lookLoadedAtMs = now
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
        // The cumulative counter loses nothing when the CPU sleeps. A detector only reports single
        // steps, so its wake-up variant is preferred: a full non-wake-up FIFO would drop steps.
        stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        usesDetector = stepSensor?.type == Sensor.TYPE_STEP_DETECTOR

        // Hydrate persisted steps/goal so restart never stays stuck showing "0 / 8,000"
        scope.launch {
            try {
                val stats = healthRepository.getTodayStats().first()
                val goal = userProfileRepository.getUserProfileOnce()?.dailyStepGoal ?: DEFAULT_STEP_GOAL
                val today = LocalDate.now().toString()
                if (shownDate.isEmpty()) {
                    shownDate = today
                    shownSteps = stats.steps
                    shownGoal = goal
                } else if (shownDate == today) {
                    shownSteps = maxOf(shownSteps, stats.steps)
                    shownGoal = goal
                }
                refreshLook()
                refreshNotification()
            } catch (_: Exception) {
                // Non-fatal
            }
        }

        scope.launch {
            wakeups.receiveAsFlow().collect { processPending() }
        }

        scope.launch {
            walkSessionManager.state.combine(stepCounterManager.appVisible) { state, visible -> state to visible }
                .collect { (state, visible) ->
                    walk = state
                    val becameVisible = visible && !appVisible
                    appVisible = visible
                    mainHandler.post { applySensorLatency() }
                    // Opening the app pulls the steps still waiting in the sensor's batch buffer.
                    if (becameVisible) flushSensor()
                    val notice = WalkNotice(state.active, state.paused, state.tier)
                    if (notice != lastWalkNotice) {
                        lastWalkNotice = notice
                        refreshNotification()
                    }
                }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_SHUTDOWN)
        }
        clockReceiverRegistered = runCatching {
            ContextCompat.registerReceiver(this, clockReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        }.isSuccess
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTracking()
                return START_NOT_STICKY
            }
            ACTION_WALK_PAUSE -> {
                scope.launch {
                    walkSessionManager.pause()
                    if (!listening) stopSelf()
                }
                return if (listening) START_STICKY else START_NOT_STICKY
            }
            ACTION_WALK_RESUME -> {
                scope.launch {
                    walkSessionManager.resume()
                    if (!listening) stopSelf()
                }
                return if (listening) START_STICKY else START_NOT_STICKY
            }
            ACTION_WALK_FINISH -> {
                scope.launch {
                    walkSessionManager.finish()
                    if (!listening) stopSelf()
                }
                return if (listening) START_STICKY else START_NOT_STICKY
            }
            ACTION_SYNC -> {
                if (!listening) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                flushSensor()
                wakeups.trySend(Unit)
                return START_STICKY
            }
        }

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

    /** Live updates while walking or while the app is on screen; long batches otherwise to save battery. */
    private fun wantedLatencyUs(): Int = if (walk.active || appVisible) LIVE_LATENCY_US else BATCH_LATENCY_US

    private fun flushSensor() {
        if (!listening) return
        runCatching { sensorManager.flush(this) }
    }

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
            Log.w(TAG, "Could not change sensor latency")
            listening = sensorManager.registerListener(
                this, sensor, SensorManager.SENSOR_DELAY_NORMAL, BATCH_LATENCY_US
            )
            registeredLatencyUs = BATCH_LATENCY_US
            if (!listening) isRunning = false
        }
    }

    private fun refreshNotification() {
        if (!listening) return
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(shownSteps, shownGoal))
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event ?: return
        val type = values.sensor.type
        if (type != Sensor.TYPE_STEP_COUNTER && type != Sensor.TYPE_STEP_DETECTOR) return
        val date = dateOfEvent(values.timestamp)
        synchronized(pendingLock) {
            val tail = pending.lastOrNull()?.takeIf { it.date == date }
            if (type == Sensor.TYPE_STEP_COUNTER) {
                val reading = values.values[0].toLong()
                lastCounter = reading
                if (tail != null) tail.value = reading else pending.addLast(Pending(date, reading))
            } else {
                if (tail != null) tail.value += 1 else pending.addLast(Pending(date, 1L))
            }
        }
        wakeups.trySend(Unit)
    }

    /** Local date on which a sensor event happened (timestamps share elapsedRealtimeNanos' base). */
    private fun dateOfEvent(timestampNs: Long): String {
        val ageMs = (SystemClock.elapsedRealtimeNanos() - timestampNs) / 1_000_000L
        val wallMs = System.currentTimeMillis() - (if (ageMs in 0..MAX_EVENT_AGE_MS) ageMs else 0L)
        if (!dayCacheValid || wallMs < dayStartMs || wallMs >= dayEndMs) {
            val zone = ZoneId.systemDefault()
            val day = java.time.Instant.ofEpochMilli(wallMs).atZone(zone).toLocalDate()
            dayStartMs = day.atStartOfDay(zone).toInstant().toEpochMilli()
            dayEndMs = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            dayLabel = day.toString()
            dayCacheValid = true
        }
        return dayLabel
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private suspend fun processPending() {
        val batch = synchronized(pendingLock) { pending.toList().also { pending.clear() } }
        val today = LocalDate.now().toString()
        val elapsed = SystemClock.elapsedRealtime()
        var applied = 0
        try {
            for (item in batch) {
                val snapshot = if (usesDetector) {
                    stepLedger.recordDetections(item.value, elapsed, item.date)
                } else {
                    stepLedger.recordCounter(item.value, elapsed, item.date)
                }
                applied++
                onSnapshot(snapshot)
            }
            // Nothing dated today yet (midnight tick, sync, or a batch from yesterday): roll the
            // ledger over to today with the latest known reading so the new day starts cleanly.
            if (batch.lastOrNull()?.date != today) {
                val snapshot = when {
                    usesDetector -> stepLedger.recordDetections(0L, elapsed, today)
                    lastCounter >= 0 -> stepLedger.recordCounter(lastCounter, elapsed, today)
                    else -> null
                }
                if (snapshot != null) {
                    onSnapshot(snapshot)
                } else if (shownDate.isNotEmpty() && shownDate != today) {
                    // Midnight passed before any sensor event arrived after service restart:
                    // clear stale yesterday display in notification, live counter, and widgets.
                    val goal = userProfileRepository.getUserProfileOnce()?.dailyStepGoal ?: shownGoal
                    stepCounterManager.clearLiveStepsIfStale(today)
                    onSnapshot(StepSnapshot(date = today, steps = 0, stepGoal = goal))
                }
            }
        } catch (e: CancellationException) {
            requeue(batch.drop(applied))
            throw e
        } catch (e: Exception) {
            requeue(batch.drop(applied))
            Log.e(TAG, "Failed to record steps", e)
        }
    }

    /** Puts readings that could not be applied back in front, so detector steps are never lost. */
    private fun requeue(items: List<Pending>) {
        if (items.isEmpty()) return
        synchronized(pendingLock) { items.asReversed().forEach { pending.addFirst(it) } }
    }

    private suspend fun onSnapshot(snapshot: StepSnapshot) {
        if (snapshot.justReachedGoal && snapshot.date == LocalDate.now().toString()) {
            maybeNotifyGoalReached()
        }

        val dayChanged = snapshot.date != shownDate
        val goalChanged = snapshot.stepGoal != shownGoal
        val delta = if (walk.active) WALK_NOTIFICATION_STEP_DELTA else NOTIFICATION_STEP_DELTA
        val bigEnough = abs(snapshot.steps - shownSteps) >= delta
        if (!dayChanged && !goalChanged && !bigEnough && !snapshot.justReachedGoal) return

        shownDate = snapshot.date
        shownSteps = snapshot.steps
        shownGoal = snapshot.stepGoal
        refreshLook(force = dayChanged || snapshot.justReachedGoal)
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(shownSteps, shownGoal))

        // Widgets re-render every instance, so they follow in coarser steps than the notification.
        val now = System.currentTimeMillis()
        val widgetDue = dayChanged || goalChanged || snapshot.justReachedGoal ||
            abs(snapshot.steps - widgetSteps) >= WIDGET_STEP_DELTA ||
            (snapshot.steps != widgetSteps && now - widgetPushedAtMs >= WIDGET_MIN_INTERVAL_MS)
        if (widgetDue) {
            widgetSteps = snapshot.steps
            widgetPushedAtMs = now
            runCatching { WidgetUpdater.refreshFromStorage(applicationContext) }
        }
    }

    private suspend fun maybeNotifyGoalReached() {
        try {
            if (!userPreferencesRepository.notificationsEnabled.first()) return
            if (!NotificationManagerCompat.from(applicationContext).areNotificationsEnabled()) return
            if (!userPreferencesRepository.markGoalNotifSent(LocalDate.now())) return
            val cat = CatLook.load(catRepository, userPreferencesRepository)
            val text = getString(R.string.notif_goal_achieved_text, EconomyConfig.DAILY_GOAL_GOLD_REWARD)
            val builder = NotificationCompat.Builder(this, NotificationChannels.GOALS_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_star)
                .setColor(KittieNotifications.ACCENT)
                .setContentTitle(getString(R.string.notif_goal_achieved_title, cat.name))
                .setContentText(text)
                .setLargeIcon(KittieNotifications.catIcon(this, cat, R.drawable.cat_excited))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(KittieNotifications.deepLink(this, MainViewModel.DEEP_LINK_TODAY, GOAL_NOTIFICATION_ID))
                .setAutoCancel(true)
            val picture = KittieNotifications.celebration(this, cat)
            builder.setStyle(
                if (picture != null) {
                    NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(text)
                } else {
                    NotificationCompat.BigTextStyle().bigText(text)
                }
            )
            val notif = builder.build()
            getSystemService(NotificationManager::class.java).notify(GOAL_NOTIFICATION_ID, notif)
        } catch (e: Exception) {
            Log.w(TAG, "Could not post goal notification", e)
        }
    }

    /**
     * Rolls the day over shortly after midnight. delay() pauses while the CPU sleeps, so it wakes at
     * least every [DAY_CHECK_MS] to re-check the date; at the turn of the day it first flushes the
     * sensor so steps buffered before midnight are dated and booked to the old day.
     */
    private fun startMidnightTicker() {
        scope.launch {
            var day = LocalDate.now()
            while (isActive) {
                delay(millisUntilMidnight().coerceAtMost(DAY_CHECK_MS))
                val now = LocalDate.now()
                if (now != day) {
                    day = now
                    flushSensor()
                    delay(FLUSH_SETTLE_MS)
                    wakeups.trySend(Unit)
                }
            }
        }
    }

    private fun millisUntilMidnight(): Long {
        val zone = ZoneId.systemDefault()
        val now = ZonedDateTime.now(zone)
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
        return Duration.between(now, midnight).toMillis() + MIDNIGHT_MARGIN_MS
    }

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
        if (clockReceiverRegistered) runCatching { unregisterReceiver(clockReceiver) }
        unregisterSensor()
        isRunning = false
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun buildNotification(steps: Int, goal: Int): Notification {
        val current = walk
        val cat = look
        val fmt = NumberFormat.getIntegerInstance()
        val catName = cat?.name ?: getString(R.string.ui_default_cat_name)
        val openApp = KittieNotifications.deepLink(
            this,
            if (current.active) MainViewModel.DEEP_LINK_WALK else MainViewModel.DEEP_LINK_TODAY,
            if (current.active) 2 else 0
        )

        val safeGoal = goal.coerceAtLeast(1)
        val percent = (steps * 100L / safeGoal).toInt()
        val line = when {
            steps >= safeGoal -> getString(R.string.notif_steps_done, catName)
            steps <= 0 -> getString(R.string.notif_steps_none, catName)
            else -> getString(R.string.notif_steps_left, fmt.format(safeGoal - steps), catName)
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(KittieNotifications.ACCENT)
            .setContentTitle(getString(R.string.notif_steps_title, fmt.format(steps), percent))
            .setContentText(line)
            .setLargeIcon(KittieNotifications.catIcon(this, cat))
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (!current.active) KittieNotifications.applyGoalProgress(this, builder, steps, safeGoal)

        if (current.active) {
            // An active walk is a Live Update: status-bar chip with the step count, ticking clock.
            val walkSteps = fmt.format(current.steps)
            builder.setSmallIcon(R.drawable.ic_stat_walk)
                .setContentTitle(getString(R.string.notif_walk_title, catName))
                .setLargeIcon(KittieNotifications.catIcon(this, cat, R.drawable.cat_walk))
                .setRequestPromotedOngoing(true)
                .setShortCriticalText(walkSteps)
            KittieNotifications.applyWalkProgress(this, builder, current.elapsedSec, current.targetMin)
            val stepsText = "$walkSteps ${getString(R.string.walk_steps)}"
            if (current.paused) {
                builder.setContentText("${getString(R.string.walk_paused)} · $stepsText")
                    .setUsesChronometer(false)
                builder.addAction(
                    0,
                    getString(R.string.notif_walk_resume),
                    serviceActionIntent(ACTION_WALK_RESUME, REQUEST_WALK_RESUME)
                )
            } else {
                builder.setContentText(
                    getString(R.string.notif_walk_text, getString(tierLabelRes(current.tier)), walkSteps, current.coins)
                )
                    .setUsesChronometer(true)
                    .setShowWhen(true)
                    .setWhen(System.currentTimeMillis() - current.elapsedSec * 1000L)
                builder.addAction(
                    0,
                    getString(R.string.notif_walk_pause),
                    serviceActionIntent(ACTION_WALK_PAUSE, REQUEST_WALK_PAUSE)
                )
            }
            builder.addAction(
                0,
                getString(R.string.notif_walk_finish),
                serviceActionIntent(ACTION_WALK_FINISH, REQUEST_WALK_FINISH)
            )
        }
        return builder.build()
    }

    private fun serviceActionIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, StepCounterService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun tierLabelRes(tier: TempoTier): Int = when (tier) {
        TempoTier.EASY -> R.string.walk_tier_easy
        TempoTier.BRISK -> R.string.walk_tier_brisk
        TempoTier.FAST -> R.string.walk_tier_fast
        TempoTier.CAPPED -> R.string.walk_tier_capped
    }

    private data class WalkNotice(val active: Boolean, val paused: Boolean, val tier: TempoTier)

    companion object {
        private const val TAG = "StepCounterService"

        const val CHANNEL_ID = NotificationChannels.STEP_COUNTER_CHANNEL_ID
        const val NOTIFICATION_ID = 2001
        private const val GOAL_NOTIFICATION_ID = 2005

        const val ACTION_START = "com.mert.paticat.START_STEP_COUNTER"
        const val ACTION_STOP = "com.mert.paticat.STOP_STEP_COUNTER"
        const val ACTION_SYNC = "com.mert.paticat.SYNC_STEP_COUNTER"
        const val ACTION_WALK_PAUSE = "com.mert.paticat.WALK_PAUSE"
        const val ACTION_WALK_RESUME = "com.mert.paticat.WALK_RESUME"
        const val ACTION_WALK_FINISH = "com.mert.paticat.WALK_FINISH"

        @Volatile
        var isRunning: Boolean = false
            private set

        private const val REQUEST_RESTART = 2002
        private const val REQUEST_WALK_PAUSE = 2010
        private const val REQUEST_WALK_RESUME = 2011
        private const val REQUEST_WALK_FINISH = 2012
        private const val BATCH_LATENCY_US = 90 * 1000 * 1000
        private const val RESTART_DELAY_MS = 1_000L
        private const val MIDNIGHT_MARGIN_MS = 1_000L
        private const val NOTIFICATION_STEP_DELTA = 100
        private const val WALK_NOTIFICATION_STEP_DELTA = 20
        private const val DEFAULT_STEP_GOAL = 8000
        private const val LIVE_LATENCY_US = 2 * 1000 * 1000
        private const val MAX_EVENT_AGE_MS = 12 * 60 * 60 * 1000L
        private const val DAY_CHECK_MS = 10 * 60 * 1000L
        private const val FLUSH_SETTLE_MS = 1_500L
        private const val WIDGET_STEP_DELTA = 250
        private const val WIDGET_MIN_INTERVAL_MS = 2 * 60 * 1000L
        private const val LOOK_REFRESH_MS = 5 * 60 * 1000L

        fun hasActivityRecognition(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED

        fun hasStepSensor(context: Context): Boolean {
            if (DemoMode.forcesStepSensor(context)) return true
            val sensors = context.getSystemService(SensorManager::class.java)
            return sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null ||
                sensors.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
        }

        fun startService(context: Context) {
            if (!hasActivityRecognition(context) || DemoMode.forcesStepSensor(context)) return
            try {
                context.startForegroundService(
                    Intent(context, StepCounterService::class.java).setAction(ACTION_START)
                )
            } catch (e: RuntimeException) {
                Log.w(TAG, "startForegroundService refused", e)
            }
        }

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
