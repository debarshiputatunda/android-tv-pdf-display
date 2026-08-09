package com.debarshiputatunda.tvpdfdisplay.startup

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

interface TvStartupController {
    fun status(): TvStartupStatus

    fun setHomeAliasEnabled(enabled: Boolean): Result<Unit>

    fun overlayPermissionSettingsIntent(): Intent?

    fun homeSettingsIntent(): Intent?

    fun androidSettingsIntent(): Intent
}

class AndroidTvStartupController(context: Context) : TvStartupController {
    private val applicationContext = context.applicationContext
    private val packageManager = applicationContext.packageManager
    private val homeAlias = ComponentName(
        applicationContext.packageName,
        "${applicationContext.packageName}.SignageHome",
    )

    override fun status(): TvStartupStatus = TvStartupStatus(
        overlayGranted = Settings.canDrawOverlays(applicationContext),
        overlaySettingsAvailable = overlayPermissionSettingsIntent() != null,
        homeAliasEnabled = isHomeAliasEnabled(),
        isDefaultHome = isDefaultHome(),
        homeSettingsAvailable = homeSettingsIntent() != null,
    )

    override fun setHomeAliasEnabled(enabled: Boolean): Result<Unit> = runCatching {
        packageManager.setComponentEnabledSetting(
            homeAlias,
            if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP,
        )
    }

    override fun overlayPermissionSettingsIntent(): Intent? {
        val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            intent.data = Uri.parse("package:${applicationContext.packageName}")
        }
        return intent.takeIf(::canResolve)
    }

    override fun homeSettingsIntent(): Intent? =
        Intent(Settings.ACTION_HOME_SETTINGS).takeIf(::canResolve)

    override fun androidSettingsIntent(): Intent = Intent(Settings.ACTION_SETTINGS)

    private fun isHomeAliasEnabled(): Boolean =
        packageManager.getComponentEnabledSetting(homeAlias) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    private fun isDefaultHome(): Boolean {
        val resolved = packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)
        return resolved?.activityInfo?.packageName == applicationContext.packageName
    }

    private fun canResolve(intent: Intent): Boolean = intent.resolveActivity(packageManager) != null

    private fun homeIntent(): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
}
