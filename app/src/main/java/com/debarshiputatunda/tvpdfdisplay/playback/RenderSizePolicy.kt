package com.debarshiputatunda.tvpdfdisplay.playback

import androidx.compose.ui.unit.IntSize
import kotlin.math.min
import kotlin.math.roundToInt

object RenderSizePolicy {
    fun fit(
        pageWidth: Int,
        pageHeight: Int,
        viewportWidth: Int,
        viewportHeight: Int,
        maxDimension: Int = 1920,
    ): IntSize {
        require(pageWidth > 0 && pageHeight > 0) { "PDF page dimensions must be positive" }
        require(viewportWidth > 0 && viewportHeight > 0) { "Viewport dimensions must be positive" }
        require(maxDimension > 0) { "Bitmap cap must be positive" }

        val scale = min(
            min(
                viewportWidth.toDouble() / pageWidth,
                viewportHeight.toDouble() / pageHeight,
            ),
            min(
                maxDimension.toDouble() / pageWidth,
                maxDimension.toDouble() / pageHeight,
            ),
        )
        return IntSize(
            width = (pageWidth * scale).roundToInt().coerceAtLeast(1),
            height = (pageHeight * scale).roundToInt().coerceAtLeast(1),
        )
    }
}
