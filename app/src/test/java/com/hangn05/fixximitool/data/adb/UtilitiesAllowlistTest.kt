package com.hangn05.fixximitool.data.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UtilitiesAllowlistTest {

    @Test
    fun `allows only weather and gallery for uninstall or restore`() {
        assertEquals(
            "com.miui.weather2",
            LocalAdbShellEngine.requireAllowedArabicFixPackage("com.miui.weather2")
        )
        assertEquals(
            "com.miui.gallery",
            LocalAdbShellEngine.requireAllowedArabicFixPackage("com.miui.gallery")
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects powerkeeper from arabic fix uninstall allowlist`() {
        LocalAdbShellEngine.requireAllowedArabicFixPackage("com.miui.powerkeeper")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects securitycenter from arabic fix uninstall allowlist`() {
        LocalAdbShellEngine.requireAllowedArabicFixPackage("com.miui.securitycenter")
    }

    @Test
    fun `parses cmd locale get-app-locales output properly`() {
        assertEquals(
            "en-US",
            LocalAdbShellEngine.parseAppLocalesOutput(
                "Locales for com.miui.weather2 for user 0 are [en-US]"
            )
        )
        assertNull(
            LocalAdbShellEngine.parseAppLocalesOutput(
                "Locales for com.miui.gallery for user 0 are []"
            )
        )
        assertNull(LocalAdbShellEngine.parseAppLocalesOutput("null"))
    }
}
