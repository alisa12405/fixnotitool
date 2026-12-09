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
    var directMilletValue: String? = null
) : DebugFlagBackend {
    val flagTransitions = mutableListOf<Triple<Boolean, Boolean, Boolean>>()

    override fun isDevOptionsEnabled() = devOptions
    override fun isAdbEnabled() = adb
    override fun isAdbWifiEnabled() = adbWifi
    override fun hasWriteSecureSettings() = writeSecureGranted
    override fun hasDumpPermission() = dumpGranted
    override fun isWifiConnected() = wifiConnected
    override fun isSensitiveAppInForeground(sensitivePackages: Set<String>) = sensitiveForeground

    override fun setDebugFlags(devOptions: Boolean, adb: Boolean, adbWifi: Boolean): Boolean {
        if (!writeSecureGranted) return false
        this.devOptions = devOptions
        this.adb = adb
        this.adbWifi = adbWifi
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
    fun `enterStealthMode disables all 3 debug flags`() {
        val backend = FakeDebugFlagBackend(devOptions = true, adb = true, adbWifi = true)
        val executor = StealthBurstExecutor(
            backend = backend,
            hasStoredKeys = { true },
            connectLocalAdb = { true },
            disconnectLocalAdb = {}
        )

        val result = executor.enterStealthMode()
        assertTrue(result.isSuccess)
        val status = result.getOrThrow()
        assertTrue(status.isBankingSafe)
        assertFalse(backend.devOptions)
        assertFalse(backend.adb)
        assertFalse(backend.adbWifi)
    }

    @Test
    fun `executeWithStealthBurst always disables debug flags in finally even when action throws`() = runTest {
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
        // First transition enabled temporary Wireless ADB (keeping usb adb=false), final transition turned all off
        assertEquals(Triple(true, false, true), backend.flagTransitions.first())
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
}
