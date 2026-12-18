package com.hangn05.fixximitool.domain.util

import com.hangn05.fixximitool.domain.model.MtzSourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MtzThemeInspectorTest {

    @Test
    fun `parses valid mtz zip with description xml and modules`() {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("description.xml"))
            zos.write(
                """
                <?xml version="1.0" encoding="utf-8"?>
                <theme>
                    <title>HyperOS Global Viet</title>
                    <author>FixXimi Community</author>
                    <uiVersion>HyperOS 2.0</uiVersion>
                </theme>
                """.trimIndent().toByteArray(Charsets.UTF_8)
            )
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("framework-res/res/values-vi/strings.xml"))
            zos.write("<resources/>".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("com.android.settings/theme_values.xml"))
            zos.write("<MIUI_Theme_Values/>".toByteArray())
            zos.closeEntry()

            // Zip slip style entry should be safely ignored without failing
            zos.putNextEntry(ZipEntry("../../etc/passwd"))
            zos.write("ignored".toByteArray())
            zos.closeEntry()
        }

        val bytes = baos.toByteArray()
        val meta = MtzThemeInspector.inspect(
            inputStream = ByteArrayInputStream(bytes),
            sourceType = MtzSourceType.USER_DOCUMENT,
            sourceRef = "content://test/theme.mtz",
            fileName = "HyperOS Global (VN)!.mtz",
            sizeBytes = bytes.size.toLong()
        )

        assertTrue(meta.isValid)
        assertEquals("HyperOS Global Viet", meta.title)
        assertEquals("FixXimi Community", meta.author)
        assertEquals("HyperOS 2.0", meta.uiVersion)
        assertEquals("HyperOS_Global_VN.mtz", meta.sanitizedFileName)
        assertTrue(meta.detectedModules.contains("Hệ thống (framework-res)"))
        assertTrue(meta.detectedModules.contains("Cài đặt"))
    }

    @Test
    fun `rejects non-zip payload and sanitizes dangerous filenames`() {
        val fakeBytes = "not a zip file".toByteArray()
        val meta = MtzThemeInspector.inspect(
            inputStream = ByteArrayInputStream(fakeBytes),
            sourceType = MtzSourceType.USER_DOCUMENT,
            sourceRef = "content://test/bad.mtz",
            fileName = "../../bad;theme name.mtz",
            sizeBytes = fakeBytes.size.toLong()
        )

        assertFalse(meta.isValid)
        assertEquals("bad_theme_name.mtz", meta.sanitizedFileName)
        assertTrue(MtzThemeInspector.isSafeFileName(meta.sanitizedFileName))
    }
}
