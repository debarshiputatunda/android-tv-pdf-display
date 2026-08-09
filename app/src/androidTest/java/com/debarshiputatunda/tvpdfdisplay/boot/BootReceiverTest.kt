package com.debarshiputatunda.tvpdfdisplay.boot

import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BootReceiverTest {
    @Test
    fun receiver_is_enabled_non_exported_and_requires_boot_decision() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val info = context.packageManager.getReceiverInfo(
            ComponentName(context, BootReceiver::class.java),
            0,
        )

        assertTrue(info.enabled)
        assertFalse(info.exported)
        assertTrue(
            decideBoot(
                bootResume = false,
                selectedCount = 12,
                overlayGranted = true,
                isDefaultHome = false,
            ) is BootDecision.Ignore,
        )
        assertTrue(
            decideBoot(
                bootResume = true,
                selectedCount = 1,
                overlayGranted = true,
                isDefaultHome = false,
            ) is BootDecision.ResumeSlideshow,
        )
        assertTrue(
            decideBoot(
                bootResume = true,
                selectedCount = 1,
                overlayGranted = true,
                isDefaultHome = true,
            ) is BootDecision.AwaitSystemHome,
        )
        assertTrue(
            decideBoot(
                bootResume = true,
                selectedCount = 1,
                overlayGranted = false,
                isDefaultHome = false,
            ) is BootDecision.PermissionMissing,
        )
    }
}
