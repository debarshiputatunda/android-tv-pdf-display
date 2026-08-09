package com.debarshiputatunda.tvpdfdisplay.startup

import android.content.Intent
import com.debarshiputatunda.tvpdfdisplay.boot.BootReceiver

data class TvStartupStatus(
    val overlayGranted: Boolean = false,
    val overlaySettingsAvailable: Boolean = false,
    val homeAliasEnabled: Boolean = false,
    val isDefaultHome: Boolean = false,
    val homeSettingsAvailable: Boolean = false,
)

enum class BootSetupDecision {
    EnableBootResume,
    OpenOverlaySettings,
    PermissionSettingsUnavailable,
}

enum class SystemLaunchSource {
    Normal,
    BootResume,
    Home,
}

enum class SystemLaunchDecision {
    ShowHome,
    ShowEmptyHome,
    StartSlideshow,
}

enum class HomeRemovalDecision {
    SelectAnotherHomeFirst,
    DisableAlias,
}

fun decideBootSetup(
    overlayGranted: Boolean,
    settingsAvailable: Boolean,
): BootSetupDecision = when {
    overlayGranted -> BootSetupDecision.EnableBootResume
    settingsAvailable -> BootSetupDecision.OpenOverlaySettings
    else -> BootSetupDecision.PermissionSettingsUnavailable
}

fun classifySystemLaunch(
    action: String?,
    categories: Set<String>?,
): SystemLaunchSource = when {
    categories?.contains(Intent.CATEGORY_HOME) == true -> SystemLaunchSource.Home
    action == BootReceiver.ACTION_RESUME_AFTER_BOOT -> SystemLaunchSource.BootResume
    else -> SystemLaunchSource.Normal
}

fun decideSystemLaunch(
    source: SystemLaunchSource,
    selectedCount: Int,
): SystemLaunchDecision = when {
    source == SystemLaunchSource.Normal -> SystemLaunchDecision.ShowHome
    selectedCount <= 0 -> SystemLaunchDecision.ShowEmptyHome
    else -> SystemLaunchDecision.StartSlideshow
}

fun decideHomeRemoval(isDefaultHome: Boolean): HomeRemovalDecision =
    if (isDefaultHome) {
        HomeRemovalDecision.SelectAnotherHomeFirst
    } else {
        HomeRemovalDecision.DisableAlias
    }
