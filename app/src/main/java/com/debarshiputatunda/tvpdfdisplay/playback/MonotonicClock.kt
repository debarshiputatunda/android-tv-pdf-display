package com.debarshiputatunda.tvpdfdisplay.playback

import android.os.SystemClock
import kotlinx.coroutines.delay

interface MonotonicClock {
    fun nowMs(): Long

    suspend fun delayMs(durationMs: Long)
}

object SystemMonotonicClock : MonotonicClock {
    override fun nowMs(): Long = SystemClock.elapsedRealtime()

    override suspend fun delayMs(durationMs: Long) {
        delay(durationMs)
    }
}

fun interface PageTransition {
    suspend fun run(durationMs: Int)
}

object DelayedPageTransition : PageTransition {
    override suspend fun run(durationMs: Int) {
        if (durationMs > 0) delay(durationMs.toLong())
    }
}
