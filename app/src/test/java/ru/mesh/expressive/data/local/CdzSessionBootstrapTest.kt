package ru.mesh.expressive.data.local

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CdzSessionBootstrapTest {

    @Test
    fun `authorizeUrl uses regional oauth endpoint for mosreg`() {
        val url = CdzSessionBootstrap.authorizeUrl(
            state = "abc123",
            schoolBaseUrl = "https://authedu.mosreg.ru",
            rgn = "50",
        )
        assertTrue(url.startsWith("https://authedu.mosreg.ru/v1/oauth/authorize?"))
        assertFalse(url.contains("/v1/oauth/sudir/authorize"))
        assertTrue(url.contains("rgn%3D50"))
    }

    @Test
    fun `authorizeUrl keeps sudir endpoint for moscow`() {
        val url = CdzSessionBootstrap.authorizeUrl(
            state = "abc123",
            schoolBaseUrl = "https://school.mos.ru",
            rgn = "77",
        )
        assertTrue(url.startsWith("https://school.mos.ru/v1/oauth/sudir/authorize?"))
    }

    @Test
    fun `authorizeUrl normalizes moscow college 7701 to sudir and rgn 77`() {
        val url = CdzSessionBootstrap.authorizeUrl(
            state = "abc123",
            schoolBaseUrl = "https://school.mos.ru",
            rgn = "7701",
        )
        assertTrue(url.startsWith("https://school.mos.ru/v1/oauth/sudir/authorize?"))
        assertTrue(url.contains("rgn%3D77"))
        assertFalse(url.contains("7701"))

        val entry = CdzSessionBootstrap.libraryOAuthEntryUrl(rgn = "7701", role = "2:32")
        assertTrue(entry.contains("rgn=77"))
        assertFalse(entry.contains("7701"))

        val callback = CdzSessionBootstrap.callbackUrl(state = "s", code = "c", rgn = "7701")
        assertTrue(callback.contains("rgn=77"))
        assertFalse(callback.contains("7701"))
    }

    @Test
    fun `libraryOAuthEntryUrl encodes role and region`() {
        val url = CdzSessionBootstrap.libraryOAuthEntryUrl(rgn = "50", role = "2:1")
        assertTrue(url.startsWith("https://uchebnik.mos.ru/authenticate?"))
        assertTrue(url.contains("rgn=50"))
        assertTrue(url.contains("role=2%3A1"))
        assertTrue(url.contains("backurl=%2Fexam%2F"))
    }

    @Test
    fun `callbackUrl targets v2 by default and falls back to v1`() {
        assertTrue(
            CdzSessionBootstrap.callbackUrl(state = "s", code = "c", rgn = "50")
                .startsWith("https://uchebnik.mos.ru/acl/api/session/v2/callback?")
        )
        assertTrue(
            CdzSessionBootstrap.callbackUrl(state = "s", code = "c", rgn = "50", v2 = false)
                .startsWith("https://uchebnik.mos.ru/acl/api/session/callback?")
        )
    }

    @Test
    fun `profileHeaderJson keeps only numeric id and type`() {
        val claimProfile = JsonParser.parseString(
            """{"id":2058843,"type":"student","name":"Иван Иванов"}"""
        ).asJsonObject
        val json = CdzSessionBootstrap.profileHeaderJson(claimProfile, "2058843")
        assertEquals("""{"id":2058843,"type":"student"}""", json)
    }

    @Test
    fun `profileHeaderJson builds numeric id from fallback`() {
        val json = CdzSessionBootstrap.profileHeaderJson(null, "2058843")
        assertEquals("""{"id":2058843,"type":"student"}""", json)
    }
}
