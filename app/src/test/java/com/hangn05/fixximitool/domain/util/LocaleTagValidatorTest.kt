package com.hangn05.fixximitool.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocaleTagValidatorTest {

    @Test
    fun `validates standard BCP-47 locale lists`() {
        assertTrue(LocaleTagValidator.isValid("vi-VN"))
        assertTrue(LocaleTagValidator.isValid("vi-VN,en-US"))
        assertTrue(LocaleTagValidator.isValid("zh-Hans-CN,en-US"))
        assertEquals("vi-VN,en-US", LocaleTagValidator.requireValid(" vi-VN,en-US "))
    }

    @Test
    fun `rejects empty strings and shell injection payloads`() {
        assertFalse(LocaleTagValidator.isValid(""))
        assertFalse(LocaleTagValidator.isValid("   "))
        assertFalse(LocaleTagValidator.isValid("vi-VN; id"))
        assertFalse(LocaleTagValidator.isValid("vi-VN && ls"))
        assertFalse(LocaleTagValidator.isValid("\"vi-VN\""))
        assertFalse(LocaleTagValidator.isValid("vi-VN\nwhoami"))
    }

    @Test
    fun `detects primary Vietnamese tag and matches normalized lists`() {
        assertTrue(LocaleTagValidator.isVietnamesePrimary("vi-VN"))
        assertTrue(LocaleTagValidator.isVietnamesePrimary("vi-VN,en-US"))
        assertFalse(LocaleTagValidator.isVietnamesePrimary("en-US,vi-VN"))
        assertFalse(LocaleTagValidator.isVietnamesePrimary(null))

        assertTrue(LocaleTagValidator.matchesLocaleTag("VI-vn , EN-us", "vi-VN,en-US"))
        assertFalse(LocaleTagValidator.matchesLocaleTag("en-US", "vi-VN"))
    }
}
