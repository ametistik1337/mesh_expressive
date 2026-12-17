package ru.mesh.expressive.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class TokenUtilsTest {

    private fun jwt(expSeconds: Long): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        val header = encoder.encodeToString("""{"alg":"none"}""".toByteArray())
        val payload = encoder.encodeToString("""{"exp":$expSeconds}""".toByteArray())
        return "$header.$payload.signature"
    }

    @Test
    fun `fresh jwt from cookie import is accepted`() {
        val token = jwt(System.currentTimeMillis() / 1000L + 3600L)
        assertTrue(TokenUtils.isFreshJwt(token))
    }

    @Test
    fun `expired or opaque cookie token is rejected`() {
        val expired = jwt(System.currentTimeMillis() / 1000L - 3600L)
        assertFalse(TokenUtils.isFreshJwt(expired))
        assertFalse(TokenUtils.isFreshJwt("opaque-token-that-is-not-a-jwt-but-long"))
        assertFalse(TokenUtils.isFreshJwt(null))
    }

    @Test
    fun `isJwtExpired uses 180s leeway matching official client`() {
        val nowMs = 1_700_000_000_000L
        val nowSec = nowMs / 1000L
        assertEquals(180_000L, TokenUtils.EXPIRY_LEEWAY_MS)

        // За 120с до exp (меньше 180с) — токен уже требует обновления
        val expiringSoon = jwt(nowSec + 120L)
        assertTrue(TokenUtils.isJwtExpired(expiringSoon, nowMillis = nowMs))
        // С нулевым допуском он еще не истек строго
        assertFalse(TokenUtils.isJwtExpired(expiringSoon, leewayMs = 0L, nowMillis = nowMs))

        // За 240с до exp (больше 180с) — токен еще свежий
        val fresh = jwt(nowSec + 240L)
        assertFalse(TokenUtils.isJwtExpired(fresh, nowMillis = nowMs))
    }

    @Test
    fun `normalizeRawToken strips Bearer case insensitively`() {
        assertEquals("abc.def.ghi", TokenUtils.normalizeRawToken("  bearer abc.def.ghi  "))
        assertEquals("abc.def.ghi", TokenUtils.normalizeRawToken("Bearer abc.def.ghi"))
        assertEquals("", TokenUtils.normalizeRawToken(null))
    }
}
