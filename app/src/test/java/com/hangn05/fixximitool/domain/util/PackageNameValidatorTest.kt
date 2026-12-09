package com.hangn05.fixximitool.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackageNameValidatorTest {

    @Test
    fun `valid Android package names pass`() {
        assertTrue(PackageNameValidator.isValid("com.google.android.gms"))
        assertTrue(PackageNameValidator.isValid("com.hangn05.fixximitool"))
        assertTrue(PackageNameValidator.isValid("vn.gov.vneid"))
        assertTrue(PackageNameValidator.isValid("com.zing.zalo"))
        assertTrue(PackageNameValidator.isValid("org.telegram.messenger"))
    }

    @Test
    fun `malformed or injection payloads are rejected`() {
        assertFalse(PackageNameValidator.isValid(""))
        assertFalse(PackageNameValidator.isValid("   "))
        assertFalse(PackageNameValidator.isValid("com"))
        assertFalse(PackageNameValidator.isValid("com.google.android.gms; rm -rf /"))
        assertFalse(PackageNameValidator.isValid("com.google.android.gms && whoami"))
        assertFalse(PackageNameValidator.isValid("com.google.android.gms | id"))
        assertFalse(PackageNameValidator.isValid("com.google.android.gms\nid"))
        assertFalse(PackageNameValidator.isValid("../com.google.android.gms"))
        assertFalse(PackageNameValidator.isValid("123.invalid.pkg"))
    }

    @Test
    fun `filterValid strips invalid entries and duplicates`() {
        val input = listOf(
            " com.google.android.gms ",
            "bad;cmd",
            "com.zing.zalo",
            "com.google.android.gms"
        )
        assertEquals(
            listOf("com.google.android.gms", "com.zing.zalo"),
            PackageNameValidator.filterValid(input)
        )
    }
}
