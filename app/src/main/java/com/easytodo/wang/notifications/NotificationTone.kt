package com.easytodo.wang.notifications

import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/** 用 ToneGenerator 合成系统提醒的短提示音，不依赖额外音频资源文件。 */
internal object NotificationTone {
    private const val VOLUME = 80
    private const val DURATION_MILLIS = 220L
    private const val MIN_INTERVAL_MILLIS = 1_500L
    private val handler = Handler(Looper.getMainLooper())
    private var lastPlayedAt = 0L

    fun playReminder() {
        val now = SystemClock.elapsedRealtime()
        synchronized(this) {
            if (now - lastPlayedAt < MIN_INTERVAL_MILLIS) return
            lastPlayedAt = now
        }
        val generator = runCatching {
            ToneGenerator(AudioManager.STREAM_NOTIFICATION, VOLUME)
        }.getOrNull() ?: return
        val started = runCatching {
            generator.startTone(ToneGenerator.TONE_PROP_ACK, DURATION_MILLIS.toInt())
        }.getOrDefault(false)
        if (!started) {
            generator.release()
            return
        }
        handler.postDelayed({ runCatching { generator.release() } }, DURATION_MILLIS + 100L)
    }
}