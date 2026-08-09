package com.debarshiputatunda.tvpdfdisplay.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DisplaySettingsTest {
    @Test
    fun defaults_match_the_approved_display_timing() {
        val settings = DisplaySettings()

        assertEquals(20_000L, settings.dwellMs)
        assertEquals(600, settings.pageTransitionMs)
        assertEquals(900, settings.pdfTransitionMs)
        assertEquals(OrientationMode.AUTO, settings.orientation)
        assertEquals(SlideshowBackground.WHITE, settings.slideshowBackground)
        assertFalse(settings.bootResume)
    }

    @Test
    fun validation_clamps_values_to_operator_safe_ranges() {
        val below = DisplaySettings(
            dwellMs = 1,
            pageTransitionMs = -1,
            pdfTransitionMs = -1,
        ).validated()
        val above = DisplaySettings(
            dwellMs = Long.MAX_VALUE,
            pageTransitionMs = Int.MAX_VALUE,
            pdfTransitionMs = Int.MAX_VALUE,
        ).validated()

        assertEquals(5_000L, below.dwellMs)
        assertEquals(0, below.pageTransitionMs)
        assertEquals(0, below.pdfTransitionMs)
        assertEquals(3_600_000L, above.dwellMs)
        assertEquals(5_000, above.pageTransitionMs)
        assertEquals(5_000, above.pdfTransitionMs)
    }
}
