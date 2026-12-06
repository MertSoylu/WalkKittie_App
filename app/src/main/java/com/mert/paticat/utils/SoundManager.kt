package com.mert.paticat.utils

import android.content.Context
import android.media.MediaPlayer
import com.mert.paticat.R

class SoundManager(context: Context) {
    private var purrMediaPlayer: MediaPlayer? = null

    init {
        try {
            purrMediaPlayer = MediaPlayer.create(context, R.raw.purr)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun playPurr() {
        try {
            val mp = purrMediaPlayer ?: return
            if (mp.isPlaying) return
            mp.seekTo(0)
            mp.start()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun release() {
        try {
            purrMediaPlayer?.release()
            purrMediaPlayer = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
