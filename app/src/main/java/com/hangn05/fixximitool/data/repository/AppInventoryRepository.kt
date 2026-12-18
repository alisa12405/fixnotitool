package com.hangn05.fixximitool.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.core.app.NotificationManagerCompat
import com.hangn05.fixximitool.data.hyperos.DeviceEnvironmentDetector
import com.hangn05.fixximitool.domain.model.AppInfoItem
import com.hangn05.fixximitool.domain.util.MilletListParser

class AppInventoryRepository(private val context: Context) {

    private val recommendedMessagingAndBankPrefixes = listOf(
        // Chat, Social & Email
        "com.zing.zalo",
        "com.facebook.orca",
        "com.facebook.katana",
        "org.telegram.messenger",
        "com.whatsapp",
        "com.google.android.gm",
        "com.instagram.android",
        "com.discord",
        "com.microsoft.teams",
        "com.microsoft.office.outlook",
        "com.Slack",
        "com.twitter.android",
        "com.ss.android.ugc.trill",
        "com.viber.voip",
        "jp.naver.line.android",
        "com.android.email",
        // E-commerce, Delivery & Telecom
        "com.shopee.vn",
        "com.deliverynow",
        "com.grabtaxi.passenger",
        "xyz.be.customer",
        "com.viettel.appviettel",
        "com.vnp.myvinaphone",
        "com.rad.hifpt",
        // Banking, E-Wallet, Gov & Authenticator
        "com.vnpay.",
        "com.VCB",
        "vn.com.techcombank",
        "com.mbmobile",
        "mobile.acb.com.vn",
        "com.vietinbank",
        "vn.com.vpbank",
        "com.mservice.momotransfer",
        "com.beeasy.toppay",
        "com.bplus.vtpay",
        "vn.gov.vneid",
        "com.vnid",
        "com.bhxhapp",
        "com.etax.icanhan",
        "com.ots.c08.vnetraffic",
        "com.google.android.apps.authenticator2",
        "com.azure.authenticator",
        "com.google.android.apps.walletnfcrel"
    )

    fun loadInstalledApps(
        rawMilletValue: String?,
        dozeWhitelisted: Set<String>,
        protectedPackages: Set<String>,
        sensitivePackages: Set<String>,
        manualAutostartConfirmed: Set<String>
    ): List<AppInfoItem> {
        val pm = context.packageManager
        val milletSet = MilletListParser.parse(rawMilletValue)
        val selfPkg = context.packageName
        val notificationsEnabledGlobally = NotificationManagerCompat.from(context).areNotificationsEnabled()

        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { info ->
                val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isCoreGoogle = info.packageName == DeviceEnvironmentDetector.PKG_GMS ||
                    info.packageName == DeviceEnvironmentDetector.PKG_GSF
                info.packageName != selfPkg && (!isSystem || isCoreGoogle)
            }
            .map { info ->
                val pkg = info.packageName
                val isCoreGoogle = pkg == DeviceEnvironmentDetector.PKG_GMS ||
                    pkg == DeviceEnvironmentDetector.PKG_GSF
                val isRecommended = recommendedMessagingAndBankPrefixes.any { prefix ->
                    pkg.startsWith(prefix, ignoreCase = true)
                }
                val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(pkg)

                AppInfoItem(
                    packageName = pkg,
                    appName = label,
                    isCoreGoogleService = isCoreGoogle,
                    isRecommendedMessagingOrBank = isRecommended,
                    isSensitiveBankingApp = sensitivePackages.contains(pkg),
                    isEnabledForGuard = isCoreGoogle || protectedPackages.contains(pkg),
                    milletProtected = milletSet.contains(pkg),
                    dozeWhitelisted = dozeWhitelisted.contains(pkg),
                    standbyBucket = null,
                    notificationsEnabled = notificationsEnabledGlobally,
                    manualAutostartConfirmed = manualAutostartConfirmed.contains(pkg)
                )
            }
            .sortedWith(
                compareByDescending<AppInfoItem> { it.isCoreGoogleService }
                    .thenByDescending { it.isEnabledForGuard }
                    .thenByDescending { it.isRecommendedMessagingOrBank }
                    .thenBy { it.appName.lowercase() }
            )

        return apps
    }
}
