package com.debarshiputatunda.tvpdfdisplay.startup

import android.content.Intent
import com.debarshiputatunda.tvpdfdisplay.boot.BootReceiver
import org.junit.Assert.assertEquals
import org.junit.Test

class TvStartupDecisionsTest {
    @Test
    fun boot_enable_requires_verified_overlay_permission() {
        assertEquals(
            BootSetupDecision.OpenOverlaySettings,
            decideBootSetup(overlayGranted = false, settingsAvailable = true),
        )
        assertEquals(
            BootSetupDecision.EnableBootResume,
            decideBootSetup(overlayGranted = true, settingsAvailable = true),
        )
        assertEquals(
            BootSetupDecision.PermissionSettingsUnavailable,
            decideBootSetup(overlayGranted = false, settingsAvailable = false),
        )
    }

    @Test
    fun home_and_boot_launch_only_start_with_selected_documents() {
        assertEquals(
            SystemLaunchDecision.ShowHome,
            decideSystemLaunch(SystemLaunchSource.Normal, selectedCount = 12),
        )
        assertEquals(
            SystemLaunchDecision.StartSlideshow,
            decideSystemLaunch(SystemLaunchSource.Home, selectedCount = 1),
        )
        assertEquals(
            SystemLaunchDecision.ShowEmptyHome,
            decideSystemLaunch(SystemLaunchSource.Home, selectedCount = 0),
        )
        assertEquals(
            SystemLaunchDecision.StartSlideshow,
            decideSystemLaunch(SystemLaunchSource.BootResume, selectedCount = 1),
        )
        assertEquals(
            SystemLaunchDecision.ShowEmptyHome,
            decideSystemLaunch(SystemLaunchSource.BootResume, selectedCount = 0),
        )
    }

    @Test
    fun launch_source_prioritizes_home_category_over_boot_action() {
        assertEquals(
            SystemLaunchSource.Home,
            classifySystemLaunch(Intent.ACTION_MAIN, setOf(Intent.CATEGORY_HOME)),
        )
        assertEquals(
            SystemLaunchSource.BootResume,
            classifySystemLaunch(BootReceiver.ACTION_RESUME_AFTER_BOOT, emptySet()),
        )
        assertEquals(
            SystemLaunchSource.Normal,
            classifySystemLaunch(Intent.ACTION_MAIN, emptySet()),
        )
        assertEquals(
            SystemLaunchSource.Home,
            classifySystemLaunch(
                BootReceiver.ACTION_RESUME_AFTER_BOOT,
                setOf(Intent.CATEGORY_HOME),
            ),
        )
    }

    @Test
    fun home_alias_cannot_be_removed_while_app_is_default_home() {
        assertEquals(
            HomeRemovalDecision.SelectAnotherHomeFirst,
            decideHomeRemoval(isDefaultHome = true),
        )
        assertEquals(
            HomeRemovalDecision.DisableAlias,
            decideHomeRemoval(isDefaultHome = false),
        )
    }
}
