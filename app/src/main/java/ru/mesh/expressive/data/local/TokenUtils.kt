package ru.mesh.expressive.data.local

import android.util.Base64
import org.json.JSONObject

object TokenUtils {
    /**
     * Буфер до `exp` в официальном клиенте (`getIsNeedRefresh`: `Date.now() + 180000`).
     */
    const val EXPIRY_LEEWAY_MS = 180_000L

    fun normalizeRawToken(token: String?): String {
        val trimmed = token?.trim().orEmpty()
        return if (trimmed.startsWith("Bearer ", ignoreCase = true)) {
            trimmed.substring(7).trim()
        } else {
            trimmed
        }
    }

    private fun decodeJwtPayloadJson(token: String?): JSONObject? {
        if (token.isNullOrBlank()) return null
        val raw = normalizeRawToken(token)
        val parts = raw.split(".")
        if (parts.size < 2) return null
        return try {
            val payload = parts[1]
            val decodedBytes = try {
                java.util.Base64.getUrlDecoder().decode(payload)
            } catch (_: Throwable) {
                var padded = payload
                val padLength = (4 - (padded.length % 4)) % 4
                if (padLength in 1..3) padded += "=".repeat(padLength)
                Base64.decode(padded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.DEFAULT)
            }
            JSONObject(String(decodedBytes, Charsets.UTF_8))
        } catch (_: Exception) {
            null
        }
    }

    fun isJwtExpired(
        token: String,
        leewayMs: Long = EXPIRY_LEEWAY_MS,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val obj = decodeJwtPayloadJson(token) ?: return false
        return try {
            if (obj.has("exp")) {
                val expSeconds = obj.getLong("exp")
                val expMillis = expSeconds * 1000L
                nowMillis >= (expMillis - leewayMs)
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Извлекает числовые идентификаторы ролей АУПД (1, 2, 32 и т.д.) из claim `rls` JWT-токена.
     */
    fun extractRoleIds(token: String?): List<String> {
        val obj = decodeJwtPayloadJson(token) ?: return emptyList()
        val rls = obj.optString("rls", "")
        if (rls.isBlank()) return emptyList()
        return rls.split("{")
            .mapNotNull { entry ->
                entry.substringBefore(":").trim().takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
            }
            .distinct()
    }

    fun extractSub(token: String?): String? {
        val obj = decodeJwtPayloadJson(token) ?: return null
        return obj.optString("sub", "").trim().takeIf { it.isNotEmpty() }
    }

    fun extractPersonGuid(token: String?): String? {
        val obj = decodeJwtPayloadJson(token) ?: return null
        val keys = listOf("person_id", "person_guid", "contingent_guid", "personId", "sub")
        for (k in keys) {
            val v = obj.optString(k, "").trim()
            if (v.isNotEmpty() && v.length >= 16) return v
        }
        return null
    }

    fun describeJwtForDiagnostics(token: String?): String {
        val obj = decodeJwtPayloadJson(token) ?: return "jwt=unparsed"
        val roles = extractRoleIds(token).joinToString(",")
        val aud = obj.opt("aud")?.toString()?.take(40).orEmpty()
        val iss = obj.optString("iss", "").substringAfterLast("://").take(32)
        val expSec = if (obj.has("exp")) obj.optLong("exp", 0L) - (System.currentTimeMillis() / 1000L) else null
        val guid = extractPersonGuid(token)
        return "roles=[$roles], iss=$iss, aud=$aud, guidLen=${guid?.length ?: 0}, ttlSec=${expSec ?: "?"}"
    }

    fun isTokenValidAndNotExpired(token: String?): Boolean {
        if (token.isNullOrBlank() || token.length <= 20) return false
        if (isJwtExpired(token)) return false
        return true
    }

    /**
     * Строгая проверка токена, который импортирован из cookie-файла.
     * `aupd_token` — JWT, поэтому непрозрачную строку нельзя считать живой:
     * именно так протухший токен раньше проходил в приложение, хотя куки
     * (Ltpatoken2/session-cookie) ещё живы.
     */
    fun isFreshJwt(token: String?): Boolean {
        val clean = token?.removePrefix("Bearer ")?.trim().orEmpty()
        if (clean.length <= 20 || clean.split('.').size != 3) return false
        val obj = decodeJwtPayloadJson(clean) ?: return false
        if (!obj.has("exp")) return false
        return !isJwtExpired(clean)
    }

    fun extractValidTokenFromCookies(cookies: String): String? {
        val map = cookies.split(";").mapNotNull {
            val parts = it.split("=")
            if (parts.size >= 2) parts[0].trim() to parts.subList(1, parts.size).joinToString("=").trim() else null
        }.toMap()

        val candidates = listOfNotNull(
            map["auth_token"],
            map["mes_session"],
            map["aupd_token"]
        )

        for (token in candidates) {
            if (isTokenValidAndNotExpired(token)) {
                return token
            }
        }

        return null
    }
}
