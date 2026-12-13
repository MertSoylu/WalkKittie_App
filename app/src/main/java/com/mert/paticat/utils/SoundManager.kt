package com.mert.paticat.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.mert.paticat.R
import com.mert.paticat.data.local.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEffect {
    COIN,
    FEED,
    CELEBRATE,
    SPLASH,
    POP,
    SOFT_REJECT
}

/**
 * App-wide cozy audio manager:
 * - Respects the user's Sound preference.
 * - Uses USAGE_ASSISTANCE_SONIFICATION so music/podcasts are never interrupted.
 * - Plays R.raw.purr (one-shot for petting/feeding, looping for Purr Break) plus soft synthesized chimes.
 */
@Singleton
class SoundManager @Inject constructor(
    @ApplicationContext private val context: Context,
    preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var enabled: Boolean = true

    @Volatile
    private var purrLoopRequested: Boolean = false

    private val purrLock = Any()
    private var oneShotPurr: MediaPlayer? = null
    private var loopPurr: MediaPlayer? = null

    private val sonificationAttrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    init {
        scope.launch {
            preferencesRepository.soundEnabled.collect { isOn ->
                enabled = isOn
                if (!isOn) stopPurrLoop()
            }
        }
    }

    fun playPurr() {
        if (!enabled) return
        scope.launch {
            synchronized(purrLock) {
                try {
                    val mp = oneShotPurr ?: createPurrPlayer(looping = false)?.also { oneShotPurr = it } ?: return@launch
                    if (mp.isPlaying) return@launch
                    mp.seekTo(0)
                    mp.start()
                } catch (e: Exception) {
                    Log.w(TAG, "playPurr failed", e)
                }
            }
        }
    }

    fun startPurrLoop() {
        if (!enabled) return
        purrLoopRequested = true
        scope.launch {
            synchronized(purrLock) {
                if (!purrLoopRequested || !enabled) return@launch
                try {
                    val mp = loopPurr ?: createPurrPlayer(looping = true)?.also { loopPurr = it } ?: return@launch
                    if (!purrLoopRequested || !enabled) return@launch
                    mp.setVolume(0.55f, 0.55f)
                    if (!mp.isPlaying) {
                        mp.seekTo(0)
                        mp.start()
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "startPurrLoop failed", e)
                }
            }
        }
    }

    fun stopPurrLoop() {
        purrLoopRequested = false
        synchronized(purrLock) {
            try {
                loopPurr?.let { mp ->
                    if (mp.isPlaying) mp.pause()
                    mp.seekTo(0)
                }
            } catch (e: Exception) {
                Log.w(TAG, "stopPurrLoop failed", e)
            }
        }
    }

    fun play(effect: SoundEffect) {
        if (!enabled) return
        scope.launch {
            try {
                val notes = when (effect) {
                    SoundEffect.COIN -> listOf(587.33 to 75, 880.0 to 120)          // D5 -> A5 bright chime
                    SoundEffect.FEED -> listOf(440.0 to 65, 554.37 to 95)           // A4 -> C#5 warm munch
                    SoundEffect.CELEBRATE -> listOf(523.25 to 85, 659.25 to 85, 783.99 to 95, 1046.5 to 170) // C major arpeggio
                    SoundEffect.SPLASH -> listOf(330.0 to 55, 493.88 to 95)         // gentle bloop
                    SoundEffect.POP -> listOf(520.0 to 45)                          // tiny rubber pop
                    SoundEffect.SOFT_REJECT -> listOf(260.0 to 80, 210.0 to 100)    // gentle low bonk
                }
                playSoftChime(notes)
            } catch (e: Exception) {
                Log.w(TAG, "play($effect) failed", e)
            }
        }
    }

    private fun createPurrPlayer(looping: Boolean): MediaPlayer? {
        return try {
            val afd = context.resources.openRawResourceFd(R.raw.purr) ?: return null
            MediaPlayer().apply {
                setAudioAttributes(sonificationAttrs)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = looping
                prepare()
            }
        } catch (e: Exception) {
            Log.w(TAG, "createPurrPlayer failed", e)
            null
        }
    }

    /** Synthesizes a warm, low-volume marimba-like sine+harmonic tone sequence. */
    private fun playSoftChime(notes: List<Pair<Double, Int>>) {
        val sampleRate = 22050
        val totalSamples = notes.sumOf { (it.second * sampleRate) / 1000 }
        if (totalSamples <= 0) return
        val pcm = ShortArray(totalSamples)
        var cursor = 0
        for ((freq, ms) in notes) {
            val count = (ms * sampleRate) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val attack = (i / (sampleRate * 0.008)).coerceAtMost(1.0)
                val decay = exp(-t * 14.0)
                val wave = sin(2.0 * PI * freq * t) * 0.75 + sin(2.0 * PI * freq * 2.0 * t) * 0.25
                val sample = (wave * attack * decay * Short.MAX_VALUE * 0.16).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                if (cursor < totalSamples) pcm[cursor++] = sample.toShort()
            }
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(sonificationAttrs)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        try {
            track.write(pcm, 0, pcm.size)
            track.play()
            val totalMs = notes.sumOf { it.second }.toLong() + 40L
            Thread.sleep(totalMs)
        } finally {
            runCatching { track.stop() }
            runCatching { track.release() }
        }
    }

    private companion object {
        const val TAG = "SoundManager"
    }
}
