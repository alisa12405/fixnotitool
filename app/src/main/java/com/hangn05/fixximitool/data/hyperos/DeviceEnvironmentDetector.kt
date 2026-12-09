package com.hangn05.fixximitool.data.hyperos

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.hangn05.fixximitool.domain.model.DeviceEnvironment

object DeviceEnvironmentDetector {

    const val PKG_GMS = "com.google.android.gms"
    const val PKG_GSF = "com.google.android.gsf"

    fun detect(context: Context): DeviceEnvironment {
        val manufacturer = Build.MANUFACTURER.orEmpty()
        val model = Build.MODEL.orEmpty()
        val hyperOsVersion = getSystemProperty("ro.mi.os.version.name")
        val miuiVersion = getSystemProperty("ro.miui.ui.version.name")
        val miuiRegion = getSystemProperty("ro.miui.region")
        val modDevice = getSystemProperty("ro.product.mod_device")

        val isXiaomi = manufacturer.contains("xiaomi", ignoreCase = true) ||
            manufacturer.contains("redmi", ignoreCase = true) ||
            manufacturer.contains("poco", ignoreCase = true) ||
            hyperOsVersion != null ||
            miuiVersion != null

        val isChinaRom = (miuiRegion.equals("CN", ignoreCase = true)) ||
            (modDevice != null && !modDevice.contains("global", ignoreCase = true) &&
                !modDevice.contains("eea", ignoreCase = true) &&
                !modDevice.contains("in_", ignoreCase = true))

        val pm = context.packageManager
        val gmsInfo = runCatching { pm.getApplicationInfo(PKG_GMS, 0) }.getOrNull()
        val gsfInfo = runCatching { pm.getApplicationInfo(PKG_GSF, 0) }.getOrNull()

        return DeviceEnvironment(
            manufacturer = manufacturer,
            model = model,
            hyperOsVersion = hyperOsVersion,
            miuiVersion = miuiVersion,
            miuiRegion = miuiRegion,
            isXiaomiDevice = isXiaomi,
            isChinaRom = isChinaRom,
            isGmsInstalled = gmsInfo != null,
            isGmsEnabled = gmsInfo?.enabled == true,
            isGsfInstalled = gsfInfo != null
        )
    }

    @SuppressLint("PrivateApi")
    fun getSystemProperty(key: String): String? = runCatching {
        val spClass = Class.forName("android.os.SystemProperties")
        val getMethod = spClass.getMethod("get", String::class.java, String::class.java)
        val value = getMethod.invoke(null, key, "") as? String
        value?.takeIf { it.isNotBlank() }
    }.getOrNull()
}
