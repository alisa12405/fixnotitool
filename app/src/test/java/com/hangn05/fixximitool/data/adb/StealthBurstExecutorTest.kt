package com.hangn05.fixximitool.data.adb

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeDebugFlagBackend(
    var devOptions: Boolean = false,
    var adb: Boolean = false,
    var adbWifi: Boolean = false,
    var writeSecureGranted: Boolean = true,
    var dumpGranted: Boolean = true,
    var wifiConnected: Boolean = true,
    var sensitiveForeground: Boolean = false,
    var directMilletSuccess: Boolean = false,
    var directMilletValue: String? = null,
    var extraDebugClean: Boolean = true,
    var adbWifiBounceCount: Int = 0
) : DebugFlagBackend {
    val flagTransitions = mutableListOf<Triple<Boolean, Boolean, Boolean>>()
    val phaseEvents = mutableListOf<String>()
    var disableDebugCalls = 0
    var disableDevOptionsCalls = 0

    override fun isDevOptionsEnabled() = devOptions
    override fun isAdbEnabled() = adb
    override fun isAdbWifiEnabled() = adbWifi
    override fun hasWriteSecureSettings() = writeSecureGranted
    override fun hasDumpPermission() = dumpGranted
    override fun isWifiConnected() = wifiConnected
    override fun isSensitiveAppInForeground(sensitivePackages: Set<String>) = sensitiveForeground
    override fun areExtraDebuggingFlagsClean() = extraDebugClean

    override fun setDebugFlags(devOptions: Boolean, adb: Boolean, adbWifi: Boolean): Boolean {
        if (!writeSecureGranted) return false
        this.devOptions = devOptions
        this.adb = adb
        this.adbWifi = adbWifi
        flagTransitions.add(Triple(devOptions, adb, adbWifi))
        return true
    }

    override fun disableAllDebuggingFlags(): Boolean {
        if (!writeSecureGranted) return false
        disableDebugCalls++
        phaseEvents.add("DISABLE_DEBUG(dev=$devOptions)")
        adb = false
        extraDebugClean = true
        adbWifi = if (adbWifiBounceCount > 0) {
            adbWifiBounceCount--
            true
        } else {
            false
        }
        flagTransitions.add(Triple(devOptions, adb, adbWifi))
        return true
    }

    override fun disableDeveloperOptions(): Boolean {
        if (!writeSecureGranted) return false
        disableDevOptionsCalls++
        phaseEvents.add("DISABLE_DEV_OPTIONS(adb=$adb,wifi=$adbWifi)")
        devOptions = false
        flagTransitions.add(Triple(devOptions, adb, adbWifi))
        return true
    }

    override fun tryDirectMilletWrite(mergedCsv: String): Boolean {
        if (!directMilletSuccess) return false
        directMilletValue = mergedCsv
        return true
    }

    override fun readDirectMilletValue(): String? = directMilletValue
}

class StealthBurstExecutorTest {

    @Test
    fun `enterStealthMode disables all debugging first while devOptions is still enabled then disables devOptions`() = runTest {
        val backend = FakeDebugFlagBackend(
            devOptions = true,
            adb = true,
            adbWifi = true,
            extraDebugClean = false
        )
        var disconnected = false
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = { disconnected = true }
        )

        val result = executor.enterStealthMode()
        assertTrue(result.isSuccess)
        assertTrue(disconnected)
        val status = result.getOrThrow()
        assertTrue(status.isBankingSafe)
        assertTrue(executor.isFullyBankingSafe())
        assertFalse(backend.devOptions)
        assertFalse(backend.adb)
        assertFalse(backend.adbWifi)
        assertEquals(
            listOf("DISABLE_DEBUG(dev=true)", "DISABLE_DEV_OPTIONS(adb=false,wifi=false)"),
            backend.phaseEvents
        )
    }

    @Test
    fun `enterStealthMode retries disabling debugging when adbWifi bounces before disabling devOptions`() = runTest {
        val backend = FakeDebugFlagBackend(
            devOptions = true,
            adb = true,
            adbWifi = true,
            adbWifiBounceCount = 1
        )
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = {}
        )

        val result = executor.enterStealthMode()
        assertTrue(result.isSuccess)
        assertEquals(2, backend.disableDebugCalls)
        assertEquals(1, backend.disableDevOptionsCalls)
        assertEquals(
            listOf(
                "DISABLE_DEBUG(dev=true)",
                "DISABLE_DEBUG(dev=true)",
                "DISABLE_DEV_OPTIONS(adb=false,wifi=false)"
            ),
            backend.phaseEvents
        )
        assertTrue(result.getOrThrow().isBankingSafe)
    }

    @Test
    fun `executeWithStealthBurst always runs 2-phase shutdown in finally even when action throws`() = runTest {
        val backend = FakeDebugFlagBackend(devOptions = false, adb = false, adbWifi = false)
        var disconnected = false
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = { disconnected = true }
        )

        val result = executor.executeWithStealthBurst<String>(
            bankingGuardEnabled = true,
            sensitivePackages = setOf("vn.gov.vneid")
        ) {
            throw RuntimeException("Simulated shell failure")
        }

        assertTrue(result.isFailure)
        assertTrue(disconnected)
        // First transition enabled temporary Wireless ADB (keeping usb adb=false), final transition turned all off in 2 phases
        assertEquals(Triple(true, false, true), backend.flagTransitions.first())
        assertEquals(
            listOf("DISABLE_DEBUG(dev=true)", "DISABLE_DEV_OPTIONS(adb=false,wifi=false)"),
            backend.phaseEvents
        )
        assertEquals(Triple(false, false, false), backend.flagTransitions.last())
        assertTrue(executor.readStealthStatus().isBankingSafe)
    }

    @Test
    fun `executeWithStealthBurst refuses when sensitive banking app is in foreground`() = runTest {
        val backend = FakeDebugFlagBackend(sensitiveForeground = true)
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = {}
        )

        val result = executor.executeWithStealthBurst(
            bankingGuardEnabled = true,
            sensitivePackages = setOf("vn.gov.vneid")
        ) { "OK" }

        assertTrue(result.isFailure)
        assertTrue(backend.flagTransitions.isEmpty())
    }

    @Test
    fun `enableDebugAndReconnect turns debug flags on and keeps them enabled`() = runTest {
        val backend = FakeDebugFlagBackend(devOptions = false, adb = false, adbWifi = false)
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = {}
        )

        val result = executor.enableDebugAndReconnect(enableUsbAdb = true)
        assertTrue(result.isSuccess)
        val status = result.getOrThrow()
        assertTrue(status.devOptionsEnabled)
        assertTrue(status.adbEnabled)
        assertTrue(status.adbWifiEnabled)
        assertEquals(listOf(Triple(true, true, true)), backend.flagTransitions)
    }
}
