package com.debarshiputatunda.tvpdfdisplay.startup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TvStartupControllerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val controller = AndroidTvStartupController(context)

    @After
    fun restoreDisabledAlias() {
        controller.setHomeAliasEnabled(false)
    }

    @Test
    fun home_alias_is_disabled_until_admin_enables_it() {
        assertFalse(controller.status().homeAliasEnabled)

        assertTrue(controller.setHomeAliasEnabled(true).isSuccess)
        assertTrue(controller.status().homeAliasEnabled)

        val handlers = context.packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY,
        )
        assertTrue(handlers.any { it.activityInfo.packageName == context.packageName })
    }
}
