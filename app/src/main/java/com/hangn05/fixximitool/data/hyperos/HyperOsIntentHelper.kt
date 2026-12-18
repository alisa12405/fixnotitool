package com.hangn05.fixximitool.data.hyperos

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/**
 * Safe Intent deep-link launcher for Xiaomi HyperOS settings screens with automatic fallbacks.
 */
object HyperOsIntentHelper {

    fun openDeveloperOptions(context: Context): Boolean =
        tryStartActivity(
            context,
            Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        ) || openSettingsHome(context)

    fun openWirelessDebuggingSettings(context: Context): Boolean =
        tryStartActivity(
            context,
            Intent("android.settings.WIFI_ADB_SETTINGS")
        ) || openDeveloperOptions(context)

    fun openAutostartSettings(context: Context, packageName: String? = null): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"
                )
            ),
            Intent("miui.intent.action.OP_AUTO_START").addCategory(Intent.CATEGORY_DEFAULT)
        )
        for (intent in candidates) {
            if (tryStartActivity(context, intent)) return true
        }
        return if (packageName != null) {
            openAppInfo(context, packageName)
        } else {
            openSettingsHome(context)
        }
    }

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context, packageName: String): Boolean {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$packageName")
        }
        return tryStartActivity(context, directIntent) || openMiuiBatterySaver(context, packageName)
    }

    fun openMiuiBatterySaver(context: Context, packageName: String): Boolean {
        val miuiIntent = Intent("miui.intent.action.POWER_HIDE_MODE_APP_LIST").apply {
            putExtra("package_name", packageName)
        }
        val explicitMiui = Intent().apply {
            component = ComponentName(
                "com.miui.powerkeeper",
                "com.miui.powerkeeper.ui.HiddenAppsConfigActivity"
            )
            putExtra("package_name", packageName)
            putExtra("package_label", packageName)
        }
        return tryStartActivity(context, explicitMiui) ||
            tryStartActivity(context, miuiIntent) ||
            openAppInfo(context, packageName)
    }

    fun openAppInfo(context: Context, packageName: String): Boolean =
        tryStartActivity(
            context,
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
        ) || openSettingsHome(context)

    fun openAppNotificationSettings(context: Context, packageName: String): Boolean =
        tryStartActivity(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
        ) || openAppInfo(context, packageName)

    fun openGoogleBasicServicesSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.android.settings",
                    "com.android.settings.Settings\$GoogleBasicServiceActivity"
                )
            ),
            Intent(Settings.ACTION_SYNC_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.any { tryStartActivity(context, it) }
    }

    fun openFcmDiagnostics(context: Context): Boolean {
        val gcmActivity = Intent().setComponent(
            ComponentName(
                "com.google.android.gms",
                "com.google.android.gms.gcm.GcmDiagnostics"
            )
        )
        if (tryStartActivity(context, gcmActivity)) return true
        val dialIntent = Intent(Intent.ACTION_DIAL).apply {
            data = Uri.parse("tel:*%23*%23426%23*%23*")
        }
        return tryStartActivity(context, dialIntent)
    }

    fun openUsageAccessSettings(context: Context): Boolean =
        tryStartActivity(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) ||
            openSettingsHome(context)

    fun openThemeManager(context: Context): Boolean {
        val launchIntent = runCatching {
            context.packageManager.getLaunchIntentForPackage("com.android.thememanager")
        }.getOrNull()
        if (launchIntent != null && tryStartActivity(context, launchIntent)) return true

        val candidates = listOf(
            Intent().setComponent(
                ComponentName(
                    "com.android.thememanager",
                    "com.android.thememanager.ThemeResourceTabActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.android.thememanager",
                    "com.android.thememanager.activity.ThemeTabActivity"
                )
            )
        )
        return candidates.any { tryStartActivity(context, it) } || openSettingsHome(context)
    }

    fun openThemeFileWithManager(context: Context, contentUri: Uri): Boolean {
        val directThemeIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage("com.android.thememanager")
        }
        if (tryStartActivity(context, directThemeIntent)) return true

        val genericIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return tryStartActivity(
            context,
            Intent.createChooser(genericIntent, "Mở tệp theme .mtz")
        ) || openThemeManager(context)
    }

    fun openAppLocaleSettings(context: Context, packageName: String): Boolean =
        tryStartActivity(
            context,
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
        ) || openAppInfo(context, packageName)

    fun openSettingsHome(context: Context): Boolean =
        tryStartActivity(context, Intent(Settings.ACTION_SETTINGS))

    private fun tryStartActivity(context: Context, intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}
