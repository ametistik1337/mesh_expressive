package ru.mesh.expressive.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileNameFormatterTest {

    @Test
    fun `full name omits punctuation-only and blank parts`() {
        assertEquals("Иван Петров", ProfileNameFormatter.fullName(" Иван ", "Петров"))
        assertEquals("Иван", ProfileNameFormatter.fullName("Иван", "."))
        assertEquals("Петров", ProfileNameFormatter.fullName("", "Петров"))
        assertEquals("", ProfileNameFormatter.fullName("", "…"))
    }

    @Test
    fun `initials ignore punctuation and use only letters`() {
        assertEquals("ИП", ProfileNameFormatter.initials("иван", "петров"))
        assertEquals("И", ProfileNameFormatter.initials("Иван", "."))
        assertEquals("", ProfileNameFormatter.initials(".", "…"))
        assertEquals("", ProfileNameFormatter.initials("", ""))
        assertEquals("А", ProfileNameFormatter.initials("-Анна-", " "))
    }

    @Test
    fun `valid name is shown without status`() {
        val display = ProfileNameFormatter.resolve("Иван", "Петров", hasIdentity = true)

        assertEquals("Иван Петров", display.name)
        assertEquals("ИП", display.initials)
        assertFalse(display.isLoading)
        assertFalse(display.isError)
    }

    @Test
    fun `empty profile without identity is loading`() {
        val display = ProfileNameFormatter.resolve("", ".", hasIdentity = false)

        assertEquals(ProfileNameFormatter.LOADING_NAME, display.name)
        assertEquals("", display.initials)
        assertTrue(display.isLoading)
        assertFalse(display.isError)
    }

    @Test
    fun `garbage name with loaded profile is an error`() {
        val display = ProfileNameFormatter.resolve(".", "…", hasIdentity = true)

        assertEquals(ProfileNameFormatter.ERROR_NAME, display.name)
        assertEquals("", display.initials)
        assertFalse(display.isLoading)
        assertTrue(display.isError)
    }
}
