package com.hangn05.fixximitool.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hangn05.fixximitool.domain.model.GuardConfig
import com.hangn05.fixximitool.domain.model.ManualChecklistState
import com.hangn05.fixximitool.domain.model.SystemSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.guardDataStore: DataStore<Preferences> by preferencesDataStore(name = "fixximi_prefs")

class GuardPreferencesStore(private val context: Context) {

    private object Keys {
        val FOREGROUND_BRIDGE_ENABLED = booleanPreferencesKey("foreground_bridge_enabled")
        val AUTO_WATCHDOG_ENABLED = booleanPreferencesKey("auto_watchdog_enabled")
        val CHECK_INTERVAL_MINUTES = intPreferencesKey("check_interval_minutes")
        val AUTO_STEALTH_BURST_REBOOT = booleanPreferencesKey("auto_stealth_burst_reboot")
        val BANKING_FOREGROUND_GUARD = booleanPreferencesKey("banking_foreground_guard")

        val PROTECTED_PACKAGES = stringSetPreferencesKey("protected_packages")
        val SENSITIVE_PACKAGES = stringSetPreferencesKey("sensitive_packages")
        val MANUAL_AUTOSTART_PACKAGES = stringSetPreferencesKey("manual_autostart_packages")
        val PENDING_WIFI_RECOVERY = booleanPreferencesKey("pending_wifi_recovery")

        val SNAPSHOT_CAPTURED_AT = longPreferencesKey("snapshot_captured_at")
        val SNAPSHOT_RAW_MILLET = stringPreferencesKey("snapshot_raw_millet")
        val SNAPSHOT_DOZE_PACKAGES = stringSetPreferencesKey("snapshot_doze_packages")

        val CHECK_BRIDGE_AUTOSTART = booleanPreferencesKey("check_bridge_autostart")
        val CHECK_BRIDGE_BATTERY = booleanPreferencesKey("check_bridge_battery")
        val CHECK_BRIDGE_RECENTS = booleanPreferencesKey("check_bridge_recents")
        val CHECK_GOOGLE_BASIC = booleanPreferencesKey("check_google_basic")
        val CHECK_CHAT_AUTOSTART_BATTERY = booleanPreferencesKey("check_chat_autostart_battery")
        val CHECK_CHAT_RECENTS_NOTI = booleanPreferencesKey("check_chat_recents_noti")

        val HAS_LOCALE_SNAPSHOT = booleanPreferencesKey("has_locale_snapshot")
        val ORIGINAL_SYSTEM_LOCALES = stringPreferencesKey("original_system_locales")
        val PREFERRED_LOCALE_PRESET = stringPreferencesKey("preferred_locale_preset")
        val LAST_STAGED_THEME_PATH = stringPreferencesKey("last_staged_theme_path")
    }

    companion object {
        val DEFAULT_SENSITIVE_PACKAGES = setOf(
            "com.vnpay.bidv",
            "com.VCB",
            "vn.com.techcombank.bb.app",
            "com.mbmobile",
            "mobile.acb.com.vn",
            "com.vietinbank.ipay",
            "vn.gov.vneid",
            "com.vnid",
            "com.mservice.momotransfer",
            "vn.com.vpbank.neobank"
        )
    }

    val guardConfigFlow: Flow<GuardConfig> = context.guardDataStore.data.map { prefs ->
        GuardConfig(
            foregroundBridgeEnabled = prefs[Keys.FOREGROUND_BRIDGE_ENABLED] ?: true,
            autoWatchdogEnabled = prefs[Keys.AUTO_WATCHDOG_ENABLED] ?: true,
            checkIntervalMinutes = prefs[Keys.CHECK_INTERVAL_MINUTES] ?: 15,
            autoStealthBurstOnReboot = prefs[Keys.AUTO_STEALTH_BURST_REBOOT] ?: true,
            bankingForegroundGuardEnabled = prefs[Keys.BANKING_FOREGROUND_GUARD] ?: true
        )
    }

    val protectedPackagesFlow: Flow<Set<String>> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.PROTECTED_PACKAGES] ?: emptySet()
    }

    val sensitivePackagesFlow: Flow<Set<String>> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.SENSITIVE_PACKAGES] ?: DEFAULT_SENSITIVE_PACKAGES
    }

    val manualAutostartPackagesFlow: Flow<Set<String>> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.MANUAL_AUTOSTART_PACKAGES] ?: emptySet()
    }

    val pendingWifiRecoveryFlow: Flow<Boolean> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.PENDING_WIFI_RECOVERY] ?: false
    }

    val snapshotFlow: Flow<SystemSnapshot?> = context.guardDataStore.data.map { prefs ->
        val ts = prefs[Keys.SNAPSHOT_CAPTURED_AT] ?: return@map null
        SystemSnapshot(
            capturedAtMillis = ts,
            rawMilletValue = prefs[Keys.SNAPSHOT_RAW_MILLET],
            dozeWhitelistedPackages = prefs[Keys.SNAPSHOT_DOZE_PACKAGES] ?: emptySet()
        )
    }

    val hasLocaleSnapshotFlow: Flow<Boolean> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.HAS_LOCALE_SNAPSHOT] ?: false
    }

    val originalSystemLocalesFlow: Flow<String?> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.ORIGINAL_SYSTEM_LOCALES]
    }

    val preferredLocalePresetFlow: Flow<String> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_LOCALE_PRESET] ?: "vi-VN"
    }

    val lastStagedThemePathFlow: Flow<String?> = context.guardDataStore.data.map { prefs ->
        prefs[Keys.LAST_STAGED_THEME_PATH]
    }

    val checklistFlow: Flow<ManualChecklistState> = context.guardDataStore.data.map { prefs ->
        ManualChecklistState(
            bridgeAutostartDone = prefs[Keys.CHECK_BRIDGE_AUTOSTART] ?: false,
            bridgeBatteryNoRestrictDone = prefs[Keys.CHECK_BRIDGE_BATTERY] ?: false,
            bridgeRecentsLockDone = prefs[Keys.CHECK_BRIDGE_RECENTS] ?: false,
            googleBasicServicesDone = prefs[Keys.CHECK_GOOGLE_BASIC] ?: false,
            chatAppsAutostartAndBatteryDone = prefs[Keys.CHECK_CHAT_AUTOSTART_BATTERY] ?: false,
            chatAppsRecentsAndNotiStyleDone = prefs[Keys.CHECK_CHAT_RECENTS_NOTI] ?: false
        )
    }

    suspend fun getGuardConfig(): GuardConfig = guardConfigFlow.first()
    suspend fun getProtectedPackages(): Set<String> = protectedPackagesFlow.first()
    suspend fun getSensitivePackages(): Set<String> = sensitivePackagesFlow.first()
    suspend fun getSnapshot(): SystemSnapshot? = snapshotFlow.first()
    suspend fun isPendingWifiRecovery(): Boolean = pendingWifiRecoveryFlow.first()
    suspend fun hasLocaleSnapshot(): Boolean = hasLocaleSnapshotFlow.first()
    suspend fun getOriginalSystemLocales(): String? = originalSystemLocalesFlow.first()
    suspend fun getPreferredLocalePreset(): String = preferredLocalePresetFlow.first()
    suspend fun getLastStagedThemePath(): String? = lastStagedThemePathFlow.first()

    suspend fun updateGuardConfig(transform: (GuardConfig) -> GuardConfig) {
        val current = getGuardConfig()
        val updated = transform(current)
        context.guardDataStore.edit { prefs ->
            prefs[Keys.FOREGROUND_BRIDGE_ENABLED] = updated.foregroundBridgeEnabled
            prefs[Keys.AUTO_WATCHDOG_ENABLED] = updated.autoWatchdogEnabled
            prefs[Keys.CHECK_INTERVAL_MINUTES] = updated.checkIntervalMinutes
            prefs[Keys.AUTO_STEALTH_BURST_REBOOT] = updated.autoStealthBurstOnReboot
            prefs[Keys.BANKING_FOREGROUND_GUARD] = updated.bankingForegroundGuardEnabled
        }
    }

    suspend fun setAppProtected(packageName: String, enabled: Boolean) {
        context.guardDataStore.edit { prefs ->
            val current = (prefs[Keys.PROTECTED_PACKAGES] ?: emptySet()).toMutableSet()
            if (enabled) current.add(packageName) else current.remove(packageName)
            prefs[Keys.PROTECTED_PACKAGES] = current
        }
    }

    suspend fun setAppSensitive(packageName: String, sensitive: Boolean) {
        context.guardDataStore.edit { prefs ->
            val current = (prefs[Keys.SENSITIVE_PACKAGES] ?: DEFAULT_SENSITIVE_PACKAGES).toMutableSet()
            if (sensitive) current.add(packageName) else current.remove(packageName)
            prefs[Keys.SENSITIVE_PACKAGES] = current
        }
    }

    suspend fun markManualAutostartConfirmed(packageName: String, confirmed: Boolean) {
        context.guardDataStore.edit { prefs ->
            val current = (prefs[Keys.MANUAL_AUTOSTART_PACKAGES] ?: emptySet()).toMutableSet()
            if (confirmed) current.add(packageName) else current.remove(packageName)
            prefs[Keys.MANUAL_AUTOSTART_PACKAGES] = current
        }
    }

    suspend fun setPendingWifiRecovery(pending: Boolean) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.PENDING_WIFI_RECOVERY] = pending
        }
    }

    suspend fun saveSnapshotIfAbsent(snapshot: SystemSnapshot) {
        context.guardDataStore.edit { prefs ->
            if (prefs.contains(Keys.SNAPSHOT_CAPTURED_AT)) return@edit
            prefs[Keys.SNAPSHOT_CAPTURED_AT] = snapshot.capturedAtMillis
            if (snapshot.rawMilletValue != null) {
                prefs[Keys.SNAPSHOT_RAW_MILLET] = snapshot.rawMilletValue
            }
            prefs[Keys.SNAPSHOT_DOZE_PACKAGES] = snapshot.dozeWhitelistedPackages
        }
    }

    suspend fun clearSnapshot() {
        context.guardDataStore.edit { prefs ->
            prefs.remove(Keys.SNAPSHOT_CAPTURED_AT)
            prefs.remove(Keys.SNAPSHOT_RAW_MILLET)
            prefs.remove(Keys.SNAPSHOT_DOZE_PACKAGES)
        }
    }

    suspend fun updateChecklist(transform: (ManualChecklistState) -> ManualChecklistState) {
        val current = checklistFlow.first()
        val updated = transform(current)
        context.guardDataStore.edit { prefs ->
            prefs[Keys.CHECK_BRIDGE_AUTOSTART] = updated.bridgeAutostartDone
            prefs[Keys.CHECK_BRIDGE_BATTERY] = updated.bridgeBatteryNoRestrictDone
            prefs[Keys.CHECK_BRIDGE_RECENTS] = updated.bridgeRecentsLockDone
            prefs[Keys.CHECK_GOOGLE_BASIC] = updated.googleBasicServicesDone
            prefs[Keys.CHECK_CHAT_AUTOSTART_BATTERY] = updated.chatAppsAutostartAndBatteryDone
            prefs[Keys.CHECK_CHAT_RECENTS_NOTI] = updated.chatAppsRecentsAndNotiStyleDone
        }
    }

    suspend fun saveOriginalLocalesSnapshotIfAbsent(raw: String?) {
        context.guardDataStore.edit { prefs ->
            if (prefs[Keys.HAS_LOCALE_SNAPSHOT] == true) return@edit
            prefs[Keys.HAS_LOCALE_SNAPSHOT] = true
            val normalized = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
            if (normalized != null) {
                prefs[Keys.ORIGINAL_SYSTEM_LOCALES] = normalized
            } else {
                prefs.remove(Keys.ORIGINAL_SYSTEM_LOCALES)
            }
        }
    }

    suspend fun clearOriginalLocalesSnapshot() {
        context.guardDataStore.edit { prefs ->
            prefs.remove(Keys.HAS_LOCALE_SNAPSHOT)
            prefs.remove(Keys.ORIGINAL_SYSTEM_LOCALES)
        }
    }

    suspend fun setPreferredLocalePreset(tag: String) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_LOCALE_PRESET] = tag
        }
    }

    suspend fun setLastStagedThemePath(path: String) {
        context.guardDataStore.edit { prefs ->
            prefs[Keys.LAST_STAGED_THEME_PATH] = path
        }
    }
}
