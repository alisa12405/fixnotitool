package com.hangn05.fixximitool.di

import android.content.Context
import com.hangn05.fixximitool.data.adb.AdbKeyStore
import com.hangn05.fixximitool.data.adb.AdbMdnsDiscovery
import com.hangn05.fixximitool.data.adb.AndroidDebugFlagBackend
import com.hangn05.fixximitool.data.adb.FixXimiAdbManager
import com.hangn05.fixximitool.data.adb.LocalAdbShellEngine
import com.hangn05.fixximitool.data.adb.StealthBurstExecutor
import com.hangn05.fixximitool.data.local.AuditLogDatabase
import com.hangn05.fixximitool.data.local.GuardPreferencesStore
import com.hangn05.fixximitool.data.repository.AppInventoryRepository
import com.hangn05.fixximitool.domain.usecase.FixEngineCoordinator
import com.hangn05.fixximitool.domain.usecase.UtilitiesCoordinator

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val prefsStore = GuardPreferencesStore(appContext)
    val auditDb = AuditLogDatabase(appContext)
    val appInventoryRepository = AppInventoryRepository(appContext)

    val adbKeyStore = AdbKeyStore(appContext)
    val adbMdnsDiscovery = AdbMdnsDiscovery(appContext)
    val adbManager = FixXimiAdbManager(adbKeyStore)
    val shellEngine = LocalAdbShellEngine(appContext, adbManager)
    val debugBackend = AndroidDebugFlagBackend(appContext)

    val stealthExecutor = StealthBurstExecutor(
        backend = debugBackend,
        hasStoredKeys = { adbKeyStore.hasStoredKeys() },
        connectLocalAdb = { shellEngine.connectTlsAuto(6_000L) },
        disconnectLocalAdb = { shellEngine.disconnect() }
    )

    val fixEngineCoordinator = FixEngineCoordinator(
        context = appContext,
        keyStore = adbKeyStore,
        shellEngine = shellEngine,
        debugBackend = debugBackend,
        stealthExecutor = stealthExecutor,
        prefsStore = prefsStore,
        auditDb = auditDb
    )

    val utilitiesCoordinator = UtilitiesCoordinator(
        context = appContext,
        shellEngine = shellEngine,
        debugBackend = debugBackend,
        prefsStore = prefsStore,
        auditDb = auditDb
    )
}
