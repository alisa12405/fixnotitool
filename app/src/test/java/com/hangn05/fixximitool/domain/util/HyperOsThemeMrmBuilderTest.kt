package com.hangn05.fixximitool.domain.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HyperOsThemeMrmBuilderTest {

    @Test
    fun `deterministicLocalId is stable UUID for filename`() {
        val id1 = HyperOsThemeMrmBuilder.deterministicLocalId("HyperOS_VietHoa_Default.mtz")
        val id2 = HyperOsThemeMrmBuilder.deterministicLocalId("HyperOS_VietHoa_Default.mtz")
        val idOther = HyperOsThemeMrmBuilder.deterministicLocalId("Other.mtz")

        assertEquals(id1, id2)
        assertTrue(Regex("^[a-f0-9-]{36}$").matches(id1))
        assertFalse(id1 == idOther)
    }

    @Test
    fun `buildThemeMrmJson escapes quotes and contains required HyperOS metadata keys`() {
        val localId = HyperOsThemeMrmBuilder.deterministicLocalId("HyperOS_VietHoa_Default.mtz")
        val json = HyperOsThemeMrmBuilder.buildThemeMrmJson(
            localId = localId,
            sanitizedFileName = "HyperOS_VietHoa_Default.mtz",
            title = "Việt Hóa \"HyperOS\"",
            author = "FixXimi Tool",
            designer = "FixXimi Tool",
            uiVersion = "17",
            sizeBytes = 7272480L,
            sha1Hex = "0123456789abcdef0123456789abcdef01234567",
            previewFileNames = listOf("preview_cover_0.jpg", "preview_launcher_0.jpg"),
            updatedTimeMillis = 1796900000000L
        )

        assertTrue(json.contains("\"localId\": \"$localId\""))
        assertTrue(json.contains("\"title\": \"Việt Hóa \\\"HyperOS\\\"\""))
        assertTrue(json.contains("\"platform\": 17"))
        assertTrue(json.contains("\"size\": 7272480"))
        assertTrue(json.contains("content/theme/$localId.mrc"))
        assertTrue(json.contains("meta/theme/$localId.mrm"))
        assertTrue(json.contains("preview/theme/$localId/preview_cover_0.jpg"))
        assertTrue(json.contains("preview/theme/$localId/preview_launcher_0.jpg"))
    }
}
