package com.debarshiputatunda.tvpdfdisplay.ui.orientation

import android.content.pm.ActivityInfo
import android.view.Surface
import com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode

data class OrientationDecision(
    val requestedOrientation: Int,
    val fallbackDegrees: Float,
    val swapConstraints: Boolean,
)

object OrientationPolicy {
    fun decide(
        mode: OrientationMode,
        surfaceWidth: Int,
        surfaceHeight: Int,
        displayRotation: Int,
    ): OrientationDecision = when (mode) {
        OrientationMode.AUTO -> OrientationDecision(
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,
            fallbackDegrees = 0f,
            swapConstraints = false,
        )

        OrientationMode.PORTRAIT_CLOCKWISE -> portraitDecision(
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            fallbackDegrees = 90f,
            surfaceWidth = surfaceWidth,
            surfaceHeight = surfaceHeight,
        )

        OrientationMode.PORTRAIT_COUNTER_CLOCKWISE -> portraitDecision(
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
            fallbackDegrees = -90f,
            surfaceWidth = surfaceWidth,
            surfaceHeight = surfaceHeight,
        )

        OrientationMode.LANDSCAPE -> {
            val needsFallback = surfaceHeight > surfaceWidth
            OrientationDecision(
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
                fallbackDegrees = if (!needsFallback) {
                    0f
                } else if (displayRotation == Surface.ROTATION_270) {
                    -90f
                } else {
                    90f
                },
                swapConstraints = needsFallback,
            )
        }
    }

    private fun portraitDecision(
        requestedOrientation: Int,
        fallbackDegrees: Float,
        surfaceWidth: Int,
        surfaceHeight: Int,
    ): OrientationDecision {
        val needsFallback = surfaceWidth > surfaceHeight
        return OrientationDecision(
            requestedOrientation = requestedOrientation,
            fallbackDegrees = if (needsFallback) fallbackDegrees else 0f,
            swapConstraints = needsFallback,
        )
    }
}
