package ru.mesh.expressive.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieJarStoreTest {

    @Test
    fun `webLoginCookies is empty without token`() {
        assertTrue(CookieJarStore.webLoginCookies(null, isCollege = false, studentPersonId = "guid").isEmpty())
        assertTrue(CookieJarStore.webLoginCookies("   ", isCollege = true, studentPersonId = null).isEmpty())
    }

    @Test
    fun `webLoginCookies strips Bearer and uses school role`() {
        val cookies = CookieJarStore.webLoginCookies(
            token = "Bearer eyJ.school.token",
            isCollege = false,
            studentPersonId = "  student-guid  ",
        )

        assertEquals("eyJ.school.token", cookies["aupd_token"])
        assertEquals("2:1", cookies["aupd_current_role"])
        assertEquals("student-guid", cookies["student_person_id"])
    }

    @Test
    fun `webLoginCookies uses college role and omits blank student id`() {
        val cookies = CookieJarStore.webLoginCookies(
            token = "eyJ.college.token",
            isCollege = true,
            studentPersonId = "   ",
        )

        assertEquals("eyJ.college.token", cookies["aupd_token"])
        assertEquals("2:32", cookies["aupd_current_role"])
        assertFalse(cookies.containsKey("student_person_id"))
    }

    @Test
    fun `mergeWebLoginCookies replaces token but keeps existing session values`() {
        val jar = linkedMapOf(
            "aupd_token" to "old.qr.token",
            "aupd_current_role" to "7:1",
            "student_person_id" to "qr-student",
            "session-cookie" to "keep",
        )

        CookieJarStore.mergeWebLoginCookies(
            cookies = jar,
            token = "Bearer fresh.web.token",
            isCollege = false,
            studentPersonId = "web-student",
        )

        assertEquals("fresh.web.token", jar["aupd_token"])
        assertEquals("7:1", jar["aupd_current_role"])
        assertEquals("qr-student", jar["student_person_id"])
        assertEquals("keep", jar["session-cookie"])
    }

    @Test
    fun `mergeWebLoginCookies adds missing web login values`() {
        val jar = linkedMapOf("session-cookie" to "keep")

        CookieJarStore.mergeWebLoginCookies(
            cookies = jar,
            token = "fresh.web.token",
            isCollege = true,
            studentPersonId = "web-student",
        )

        assertEquals("fresh.web.token", jar["aupd_token"])
        assertEquals("2:32", jar["aupd_current_role"])
        assertEquals("web-student", jar["student_person_id"])
        assertEquals("keep", jar["session-cookie"])
    }

    @Test
    fun `hasQrCookieSession detects any saved qr cookie jar`() {
        assertTrue(CookieJarStore.hasQrCookieSession(mapOf("session-cookie" to "x")))
        assertTrue(CookieJarStore.hasQrCookieSession(mapOf("Ltpatoken2" to "x")))
        assertTrue(CookieJarStore.hasQrCookieSession(mapOf("aupd_token" to "t", "ltpatoken2" to "x")))
        // Основной баг: у живых QR-сессий может не быть Ltpatoken2/session-cookie.
        assertTrue(CookieJarStore.hasQrCookieSession(mapOf("aupd_token" to "t")))
        assertTrue(CookieJarStore.hasQrCookieSession(mapOf("u" to "x", "sp_session" to "s")))
    }

    @Test
    fun `hasQrCookieSession ignores empty jar`() {
        assertFalse(CookieJarStore.hasQrCookieSession(emptyMap()))
    }

    @Test
    fun `hasSessionCookies accepts Session-Id-External without Session-Eom-Profile`() {
        assertTrue(CdzCookieJar.hasSessionCookies(mapOf("Session-Id-External" to "ext-123")))
        assertFalse(CdzCookieJar.hasSessionCookies(mapOf("Session-Eom-Profile" to "prof-1")))
        assertFalse(CdzCookieJar.hasSessionCookies(emptyMap()))
    }
}
