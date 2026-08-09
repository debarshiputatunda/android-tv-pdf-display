package com.debarshiputatunda.tvpdfdisplay.boot

import org.junit.Assert.assertEquals
import org.junit.Test

class BootDecisionTest {
    @Test
    fun disabled_or_empty_playlist_never_launches() {
        assertEquals(
            BootDecision.Ignore,
            decideBoot(
                bootResume = false,
                selectedCount = 12,
                overlayGranted = true,
                isDefaultHome = false,
            ),
        )
        assertEquals(
            BootDecision.Ignore,
            decideBoot(
                bootResume = true,
                selectedCount = 0,
                overlayGranted = true,
                isDefaultHome = false,
            ),
        )
    }

    @Test
    fun default_home_waits_for_android_home_launch() {
        assertEquals(
            BootDecision.AwaitSystemHome,
            decideBoot(
                bootResume = true,
                selectedCount = 12,
                overlayGranted = true,
                isDefaultHome = true,
            ),
        )
    }

    @Test
    fun missing_overlay_permission_blocks_background_resume() {
        assertEquals(
            BootDecision.PermissionMissing,
            decideBoot(
                bootResume = true,
                selectedCount = 12,
                overlayGranted = false,
                isDefaultHome = false,
            ),
        )
    }

    @Test
    fun verified_overlay_permission_allows_background_resume() {
        assertEquals(
            BootDecision.ResumeSlideshow,
            decideBoot(
                bootResume = true,
                selectedCount = 12,
                overlayGranted = true,
                isDefaultHome = false,
            ),
        )
    }
}
