package com.debarshiputatunda.tvpdfdisplay.ui.orientation

import android.content.pm.ActivityInfo
import com.debarshiputatunda.tvpdfdisplay.core.model.OrientationMode
import org.junit.Assert.assertEquals
import org.junit.Test

class OrientationPolicyTest {
    @Test
    fun auto_never_forces_activity_orientation() {
        assertEquals(
            OrientationDecision(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED, 0f, false),
            OrientationPolicy.decide(OrientationMode.AUTO, 1920, 1080, 0),
        )
    }

    @Test
    fun clockwise_portrait_falls_back_to_ninety_degrees_when_surface_stays_landscape() {
        assertEquals(
            OrientationDecision(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, 90f, true),
            OrientationPolicy.decide(OrientationMode.PORTRAIT_CLOCKWISE, 1920, 1080, 0),
        )
    }

    @Test
    fun counter_clockwise_uses_reverse_portrait_and_negative_rotation() {
        assertEquals(
            OrientationDecision(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT, -90f, true),
            OrientationPolicy.decide(
                OrientationMode.PORTRAIT_COUNTER_CLOCKWISE,
                1920,
                1080,
                0,
            ),
        )
    }
}
