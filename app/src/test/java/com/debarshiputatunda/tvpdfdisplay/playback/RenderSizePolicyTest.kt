package com.debarshiputatunda.tvpdfdisplay.playback

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenderSizePolicyTest {
    @Test
    fun portrait_page_fits_portrait_viewport_without_exceeding_cap() {
        assertEquals(
            IntSize(1080, 1528),
            RenderSizePolicy.fit(
                pageWidth = 595,
                pageHeight = 842,
                viewportWidth = 1080,
                viewportHeight = 1920,
            ),
        )
    }

    @Test
    fun landscape_page_is_letterboxed_in_portrait_viewport() {
        assertEquals(
            IntSize(1080, 763),
            RenderSizePolicy.fit(842, 595, 1080, 1920),
        )
    }

    @Test
    fun four_k_viewport_is_capped_to_1920_square_bounds() {
        val size = RenderSizePolicy.fit(3840, 2160, 2160, 3840)

        assertTrue(size.width <= 1920 && size.height <= 1920)
    }
}
