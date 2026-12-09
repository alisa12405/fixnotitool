package com.hangn05.fixximitool.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MilletListParserTest {

    @Test
    fun `parse handles null, string null, and whitespace safely`() {
        assertTrue(MilletListParser.parse(null).isEmpty())
        assertTrue(MilletListParser.parse("").isEmpty())
        assertTrue(MilletListParser.parse("null").isEmpty())
        assertTrue(MilletListParser.parse("   ").isEmpty())
    }

    @Test
    fun `merge preserves existing user packages and avoids duplicates`() {
        val existing = "com.tencent.mm, com.eg.android.AlipayGphone , bad;pkg"
        val merged = MilletListParser.merge(
            existingRawValue = existing,
            requiredPackages = listOf(
                "com.hangn05.fixximitool",
                "com.google.android.gms",
                "com.tencent.mm"
            )
        )
        assertEquals(
            "com.tencent.mm,com.eg.android.AlipayGphone,com.hangn05.fixximitool,com.google.android.gms",
            merged
        )
    }

    @Test
    fun `containsAll verifies required packages accurately`() {
        val raw = "com.hangn05.fixximitool,com.google.android.gms,com.zing.zalo"
        assertTrue(
            MilletListParser.containsAll(
                raw,
                listOf("com.hangn05.fixximitool", "com.google.android.gms")
            )
        )
        assertFalse(
            MilletListParser.containsAll(
                raw,
                listOf("com.hangn05.fixximitool", "com.google.android.gsf")
            )
        )
    }
}
