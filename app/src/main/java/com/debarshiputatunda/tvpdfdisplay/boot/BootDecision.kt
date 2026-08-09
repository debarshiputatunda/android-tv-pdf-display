package com.debarshiputatunda.tvpdfdisplay.boot

sealed interface BootDecision {
    data object Ignore : BootDecision

    data object AwaitSystemHome : BootDecision

    data object PermissionMissing : BootDecision

    data object ResumeSlideshow : BootDecision
}

fun decideBoot(
    bootResume: Boolean,
    selectedCount: Int,
    overlayGranted: Boolean,
    isDefaultHome: Boolean,
): BootDecision = when {
    !bootResume || selectedCount <= 0 -> BootDecision.Ignore
    isDefaultHome -> BootDecision.AwaitSystemHome
    !overlayGranted -> BootDecision.PermissionMissing
    else -> BootDecision.ResumeSlideshow
}
