package com.debarshiputatunda.tvpdfdisplay.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.debarshiputatunda.tvpdfdisplay.TvPdfDisplayApplication
import com.debarshiputatunda.tvpdfdisplay.MainActivity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val application = context.applicationContext as? TvPdfDisplayApplication ?: return
        val pendingResult = goAsync()
        application.container.applicationScope.launch {
            try {
                withTimeout(RECEIVER_TIMEOUT_MS) {
                    val settings = application.container.settingsRepository.settings.first()
                    val selectedCount = application.container.catalogRepository
                        .observePlaylist()
                        .first()
                        .count { it.selected && it.document.available }
                    val startupStatus = application.container.tvStartupController.status()
                    when (
                        decideBoot(
                            bootResume = settings.bootResume,
                            selectedCount = selectedCount,
                            overlayGranted = startupStatus.overlayGranted,
                            isDefaultHome = startupStatus.isDefaultHome,
                        )
                    ) {
                        BootDecision.Ignore -> application.container.diagnosticLog.append(
                            eventCode = "boot_resume_ignored",
                        )
                        BootDecision.AwaitSystemHome -> application.container.diagnosticLog.append(
                            eventCode = "boot_home_launch_expected",
                        )
                        BootDecision.PermissionMissing -> application.container.diagnosticLog.append(
                            eventCode = "boot_permission_missing",
                        )
                        BootDecision.ResumeSlideshow -> requestResume(context, application)
                    }
                }
            } catch (error: RuntimeException) {
                application.container.diagnosticLog.append(
                    eventCode = "boot_receiver_failed",
                    error = error,
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun requestResume(
        context: Context,
        application: TvPdfDisplayApplication,
    ) {
        val resumeIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_RESUME_AFTER_BOOT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        try {
            context.startActivity(resumeIntent)
            application.container.diagnosticLog.append(eventCode = "boot_resume_requested")
        } catch (error: RuntimeException) {
            application.container.diagnosticLog.append(
                eventCode = "boot_resume_blocked",
                error = error,
            )
        }
    }

    companion object {
        const val ACTION_RESUME_AFTER_BOOT =
            "com.debarshiputatunda.tvpdfdisplay.action.RESUME_AFTER_BOOT"
        private const val RECEIVER_TIMEOUT_MS = 9_000L
    }
}
