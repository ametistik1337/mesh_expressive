package ru.mesh.expressive.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieRefreshTest {
    @Test
    fun `parseJar accepts json object`() {
        val jar = CookieRefresh.parseJar("""{"aupd_token":"token","session-cookie":"abc"}""")
        assertEquals("token", jar["aupd_token"])
        assertEquals("abc", jar["session-cookie"])
    }

    @Test
    fun `parseJar accepts browser export array`() {
        val jar = CookieRefresh.parseJar(
            """
            [
              {"name":"aupd_token","value":"token","domain":"school.mos.ru"},
              {"name":"session-cookie","value":"abc","domain":"school.mos.ru"}
            ]
            """.trimIndent()
        )
        assertEquals("token", jar["aupd_token"])
        assertEquals("abc", jar["session-cookie"])
    }

    @Test
    fun `parseJar accepts cookie header and keeps values containing equals`() {
        val jar = CookieRefresh.parseJar("aupd_token=abc.def; session-cookie=x=y")
        assertEquals("abc.def", jar["aupd_token"])
        assertEquals("x=y", jar["session-cookie"])
    }

    @Test
    fun `jarToJson round trips`() {
        val jar = mapOf("one" to "1", "two" to "2")
        assertEquals(jar, CookieRefresh.parseJar(CookieRefresh.jarToJson(jar)))
    }

    @Test
    fun `cookieHeader uses college subsystem and role defaults`() {
        val schoolHeader = CookieRefresh.cookieHeader(mapOf("Ltpatoken2" to "ltpa"), isCollege = false)
        assertTrue(schoolHeader.contains("subsystem_id=2"))
        assertTrue(schoolHeader.contains("aupd_current_role=2:2"))

        val collegeHeader = CookieRefresh.cookieHeader(mapOf("Ltpatoken2" to "ltpa"), isCollege = true)
        assertTrue(collegeHeader.contains("subsystem_id=59"))
        assertTrue(collegeHeader.contains("aupd_current_role=59:32"))
    }

    @Test
    fun `hasRefreshableSessionCookies accepts session cookies even without aupd_token`() {
        assertTrue(CookieRefresh.hasRefreshableSessionCookies(mapOf("Ltpatoken2" to "abc")))
        assertTrue(CookieRefresh.hasRefreshableSessionCookies(mapOf("session-cookie" to "xyz")))
        assertTrue(CookieRefresh.hasRefreshableSessionCookies(mapOf("aupd_token" to "jwt")))
        assertFalse(CookieRefresh.hasRefreshableSessionCookies(emptyMap()))
        assertFalse(CookieRefresh.hasRefreshableSessionCookies(mapOf("other" to "1")))
    }
}
