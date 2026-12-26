package ru.mesh.expressive.feature.cdz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CdzNumberInputTest {

    @Test
    fun `normalizeCdzNumberInput converts dot to comma and prepends leading zero`() {
        assertEquals("3,", normalizeCdzNumberInput("3."))
        assertEquals("3,", normalizeCdzNumberInput("3,"))
        assertEquals("3,5", normalizeCdzNumberInput("3.5"))
        assertEquals("0,5", normalizeCdzNumberInput(".5"))
        assertEquals("-0,25", normalizeCdzNumberInput("-.25"))
        assertEquals("-12,3", normalizeCdzNumberInput("−12.3"))
        assertEquals("0,5", normalizeCdzNumberInput("00.5"))
        assertEquals("5", normalizeCdzNumberInput("05"))
        assertEquals("-5", normalizeCdzNumberInput("-05"))
        assertNull(normalizeCdzNumberInput("1,2."))
        assertNull(normalizeCdzNumberInput("12a"))
    }

    @Test
    fun `parseCdzNumber parses comma and dot while ignoring incomplete input`() {
        assertEquals(3.5, parseCdzNumber("3,5") ?: 0.0, 0.0001)
        assertEquals(-0.25, parseCdzNumber("-0.25") ?: 0.0, 0.0001)
        assertEquals(0.0, parseCdzNumber("-0") ?: 1.0, 0.0001)
        assertNull(parseCdzNumber("-"))
        assertNull(parseCdzNumber("3,"))
        assertEquals(3.0, parseCdzNumber("3,", trimTrailingSeparator = true) ?: 0.0, 0.0001)
        assertEquals(-12.0, parseCdzNumber("-12.", trimTrailingSeparator = true) ?: 0.0, 0.0001)
        assertNull(parseCdzNumber(""))
    }

    @Test
    fun `formatCdzNumberDisplay formats dot numbers as Russian decimal commas`() {
        assertEquals("0,5", formatCdzNumberDisplay("0.5"))
        assertEquals("-3,14", formatCdzNumberDisplay("-3.14"))
        assertEquals("0,75", formatCdzNumberDisplay("00,75"))
        assertEquals("5", formatCdzNumberDisplay("05"))
        assertEquals("-5", formatCdzNumberDisplay("-05"))
    }
}
