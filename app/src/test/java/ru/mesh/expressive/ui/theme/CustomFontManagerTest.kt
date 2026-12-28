package ru.mesh.expressive.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomFontManagerTest {

    @Test
    fun `isSupportedFontHeader accepts TTF, Apple TrueType, OTF, and TTC`() {
        assertTrue(CustomFontManager.isSupportedFontHeader(byteArrayOf(0x00, 0x01, 0x00, 0x00, 0x00)))
        assertTrue(CustomFontManager.isSupportedFontHeader("true0000".toByteArray(Charsets.US_ASCII)))
        assertTrue(CustomFontManager.isSupportedFontHeader("OTTO0000".toByteArray(Charsets.US_ASCII)))
        assertTrue(CustomFontManager.isSupportedFontHeader("ttcf0000".toByteArray(Charsets.US_ASCII)))
    }

    @Test
    fun `isSupportedFontHeader rejects PNG, ZIP, PDF, and short arrays`() {
        assertFalse(CustomFontManager.isSupportedFontHeader(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))
        assertFalse(CustomFontManager.isSupportedFontHeader("PK\u0003\u0004".toByteArray(Charsets.US_ASCII)))
        assertFalse(CustomFontManager.isSupportedFontHeader("%PDF".toByteArray(Charsets.US_ASCII)))
        assertFalse(CustomFontManager.isSupportedFontHeader(byteArrayOf(0x00, 0x01)))
    }

    @Test
    fun `hasFvarTable detects variable font table and ignores static fonts`() {
        // Minimal SFNT header with 2 tables: "head" and "fvar"
        val variableHeader = ByteArray(12 + 2 * 16)
        variableHeader[0] = 0x00
        variableHeader[1] = 0x01
        variableHeader[2] = 0x00
        variableHeader[3] = 0x00
        variableHeader[4] = 0x00
        variableHeader[5] = 0x02
        "head".toByteArray(Charsets.US_ASCII).copyInto(variableHeader, 12)
        "fvar".toByteArray(Charsets.US_ASCII).copyInto(variableHeader, 28)

        assertTrue(CustomFontManager.hasFvarTable(variableHeader))

        val staticHeader = variableHeader.copyOf()
        "cmap".toByteArray(Charsets.US_ASCII).copyInto(staticHeader, 28)
        assertFalse(CustomFontManager.hasFvarTable(staticHeader))
        assertFalse(CustomFontManager.hasFvarTable(byteArrayOf(0x00, 0x01, 0x00)))
    }

    @Test
    fun `deriveDisplayName cleans paths, extensions, underscores, and hyphens`() {
        assertEquals("GoogleSans Regular", CustomFontManager.deriveDisplayName("GoogleSans_Regular.ttf"))
        assertEquals("My cool font", CustomFontManager.deriveDisplayName("/storage/emulated/0/Download/my-cool_font.OTF"))
        assertEquals("Мой шрифт", CustomFontManager.deriveDisplayName("   .ttf"))
        assertEquals("Мой шрифт", CustomFontManager.deriveDisplayName(null))
    }

    @Test
    fun `resolveExtension prefers valid file extension or falls back to header`() {
        assertEquals("otf", CustomFontManager.resolveExtension("MyFont.OTF", byteArrayOf(0, 1, 0, 0)))
        assertEquals("otf", CustomFontManager.resolveExtension("document", "OTTO1234".toByteArray(Charsets.US_ASCII)))
        assertEquals("ttc", CustomFontManager.resolveExtension(null, "ttcf1234".toByteArray(Charsets.US_ASCII)))
        assertEquals("ttf", CustomFontManager.resolveExtension("font_without_ext", byteArrayOf(0, 1, 0, 0)))
    }

    @Test
    fun `makeUniqueDisplayName appends incremental suffix on collision`() {
        val existing = setOf("Roboto", "Roboto (2)")
        assertEquals("Inter", CustomFontManager.makeUniqueDisplayName("Inter", existing))
        assertEquals("Roboto (3)", CustomFontManager.makeUniqueDisplayName("Roboto", existing))
    }

    @Test
    fun `serializeEntries and parseEntries round-trip cleanly`() {
        val original = listOf(
            CustomFontEntry(
                id = "${APP_FONT_CUSTOM_PREFIX}ABC123",
                displayName = "Comic Neue",
                fileName = "custom_abc123.ttf",
                sizeBytes = 148_200L,
                isVariable = true,
                addedAt = 1_700_000_000_000L
            ),
            CustomFontEntry(
                id = "${APP_FONT_CUSTOM_PREFIX}DEF456",
                displayName = "Pixel Font",
                fileName = "custom_def456.otf",
                sizeBytes = 52_000L,
                isVariable = false,
                addedAt = 1_700_000_100_000L
            )
        )

        val json = CustomFontManager.serializeEntries(original)
        val parsed = CustomFontManager.parseEntries(json)

        assertEquals(original, parsed)
    }
}
