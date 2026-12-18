package ru.mesh.expressive.data.local

import android.util.Log
import ru.mesh.expressive.data.remote.MeshAntiFraudGuard
import java.net.HttpURLConnection
import java.net.URL

/**
 * Exchanges a saved QR/cookie jar for a fresh `aupd_token` without another QR scan.
 *
 * The flow mirrors the web diary:
 *  1. `school.mos.ru/v3/auth/sudir/login` redirects to the mos.ru OAuth entry;
 *  2. trusted cookies let `login.mos.ru/sps/oauth/ae` return a callback code;
 *  3. the callback rotates the cookies and issues a new `aupd_token`.
 *
 * This is a protocol/cookie exchange, so it intentionally uses raw
 * `HttpURLConnection` with redirects disabled instead of Retrofit.
 */
object CookieRefresh {
    private const val TAG = "CookieRefresh"
    private const val SCHOOL = "https://school.mos.ru"
    private const val LOGIN = "https://login.mos.ru"
    private val UA: String
        get() = MeshAntiFraudGuard.browserUserAgent
    private const val HTML_ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"

    private const val MAX_REDIRECT_HOPS = 8
    private const val CALLBACK_MARK = "/v3/auth/sudir/callback?code="
    private val OAUTH_URL = Regex("https://login\\.mos\\.ru/sps/oauth/ae[^\"'<>\\s]*")

    data class Result(val token: String, val jar: Map<String, String>)

    internal fun defaultCookies(
        isCollege: Boolean = false,
        roleCookie: String = ""
    ): List<Pair<String, String>> {
        val subsystemId = if (isCollege) "59" else "2"
        val defaultRole = roleCookie.takeIf { it.isNotBlank() }
            ?: if (isCollege) "59:32" else "2:2"
        return listOf(
            "auth_flag" to "main",
            "subsystem_id" to subsystemId,
            "aupd_current_role" to defaultRole
        )
    }

    internal fun cookieHeader(
        jar: Map<String, String>,
        isCollege: Boolean = false,
        roleCookie: String = ""
    ): String {
        val all = LinkedHashMap(jar)
        defaultCookies(isCollege = isCollege, roleCookie = roleCookie).forEach { (key, value) ->
            if (!all.containsKey(key)) all[key] = value
        }
        return all.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    internal fun hasRefreshableSessionCookies(jar: Map<String, String>): Boolean {
        if (jar.isEmpty()) return false
        return !jar["aupd_token"].isNullOrBlank() ||
            !jar["Ltpatoken2"].isNullOrBlank() ||
            !jar["session-cookie"].isNullOrBlank()
    }

    internal fun oauthUrlFromHtml(html: String): String? =
        OAUTH_URL.find(html)?.value?.replace("&amp;", "&")

    internal fun isCallbackUrl(url: String): Boolean = url.contains(CALLBACK_MARK)

    /**
     * Accepts a flat JSON object (`{"aupd_token":"..."}`), a browser export
     * (`[{"name":"aupd_token","value":"..."}]`) or a `name=value; ...` header.
     */
    fun parseJar(raw: String?): Map<String, String> {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return emptyMap()
        if (text.startsWith("[")) {
            return runCatching {
                val array = org.json.JSONArray(text)
                buildMap {
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val name = item.optString("name", "").trim()
                        val value = item.optString("value", "").trim()
                        if (name.isNotEmpty() && value.isNotEmpty()) put(name, value)
                    }
                }
            }.getOrDefault(emptyMap())
        }
        if (text.startsWith("{")) {
            return runCatching {
                val obj = org.json.JSONObject(text)
                buildMap {
                    obj.keys().forEach { key ->
                        val value = obj.optString(key, "").trim()
                        if (key.isNotBlank() && value.isNotEmpty()) put(key, value)
                    }
                }
            }.getOrDefault(emptyMap())
        }
        return text.split(';').mapNotNull { part ->
            val idx = part.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val name = part.substring(0, idx).trim()
            val value = part.substring(idx + 1).trim()
            if (name.isNotEmpty() && value.isNotEmpty()) name to value else null
        }.toMap()
    }

    fun jarToJson(jar: Map<String, String>): String {
        val obj = org.json.JSONObject()
        jar.forEach { (key, value) -> obj.put(key, value) }
        return obj.toString()
    }

    fun refresh(
        jar: Map<String, String>,
        isCollege: Boolean = false,
        roleCookie: String = ""
    ): Result? {
        if (!hasRefreshableSessionCookies(jar)) return null
        if (!MeshAntiFraudGuard.canAttemptCookieRefresh()) {
            Log.d(TAG, "cookie refresh skipped: antifraud cooldown active")
            return null
        }
        return try {
            val cookies = LinkedHashMap(jar)
            val old = cookies["aupd_token"]
            Log.d(TAG, "cookie refresh started (${cookies.size} cookies, college=$isCollege)")

            var response = get("$SCHOOL/v3/auth/sudir/login", "$SCHOOL/", cookies, isCollege, roleCookie)
            if (MeshAntiFraudGuard.isSuspiciousOrBlocked(response.code, response.body)) {
                MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = true)
                Log.w(TAG, "cookie refresh aborted: suspicious/captcha/429 on login entry (code=${response.code})")
                return null
            }
            var nextUrl = response.location?.let { resolve(response.url, it) }
                ?: oauthUrlFromHtml(response.body)
                ?: run {
                    MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = false)
                    Log.d(TAG, "cookie refresh: no OAuth entry")
                    return null
                }

            var referer = "$SCHOOL/"
            var hops = 0
            while (!isCallbackUrl(nextUrl) && hops < MAX_REDIRECT_HOPS) {
                response = get(nextUrl, referer, cookies, isCollege, roleCookie)
                if (MeshAntiFraudGuard.isSuspiciousOrBlocked(response.code, response.body)) {
                    MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = true)
                    Log.w(TAG, "cookie refresh aborted: suspicious/captcha/429 on hop $hops (code=${response.code})")
                    return null
                }
                referer = response.url
                nextUrl = response.location?.let { resolve(response.url, it) }
                    ?: oauthUrlFromHtml(response.body)
                    ?: break
                hops++
            }
            if (!isCallbackUrl(nextUrl)) {
                MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = false)
                Log.d(TAG, "cookie refresh: OAuth did not reach callback (hops=$hops)")
                return null
            }

            var callbackUrl: String? = nextUrl
            var callbackReferer = referer
            var callbackHops = 0
            while (callbackUrl != null && callbackHops < 3) {
                val cbResp = get(callbackUrl, callbackReferer, cookies, isCollege, roleCookie)
                if (MeshAntiFraudGuard.isSuspiciousOrBlocked(cbResp.code, cbResp.body)) {
                    MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = true)
                    Log.w(TAG, "cookie refresh aborted: suspicious/captcha/429 on callback (code=${cbResp.code})")
                    return null
                }
                val loc = cbResp.location?.let { resolve(cbResp.url, it) }
                if (loc != null && loc != callbackUrl && (cookies["aupd_token"].isNullOrBlank() || cookies["aupd_token"] == old)) {
                    callbackReferer = cbResp.url
                    callbackUrl = loc
                    callbackHops++
                } else {
                    break
                }
            }

            val fresh = cookies["aupd_token"]?.takeIf { candidate ->
                candidate.isNotBlank() && ((old != null && candidate != old) || TokenUtils.isFreshJwt(candidate))
            } ?: run {
                MeshAntiFraudGuard.recordCookieRefreshFailure(hardBlock = false)
                Log.d(TAG, "cookie refresh: aupd_token was not rotated")
                return null
            }
            MeshAntiFraudGuard.recordCookieRefreshSuccess()
            Log.d(TAG, "cookie refresh: token renewed")
            Result(fresh, cookies)
        } catch (e: Exception) {
            Log.d(TAG, "cookie refresh failed: ${e.message}")
            null
        }
    }

    private class Http(val url: String, val code: Int, val location: String?, val body: String)

    private fun get(
        url: String,
        referer: String,
        cookies: MutableMap<String, String>,
        isCollege: Boolean,
        roleCookie: String
    ): Http {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 30_000
            readTimeout = 30_000
            instanceFollowRedirects = false
            useCaches = false
            runCatching { setRequestProperty("User-Agent", UA) }
            runCatching { setRequestProperty("Accept", HTML_ACCEPT) }
            runCatching { setRequestProperty("Accept-Language", MeshAntiFraudGuard.ACCEPT_LANGUAGE_RU) }
            runCatching { setRequestProperty("Referer", referer) }
            runCatching {
                setRequestProperty(
                    "Cookie",
                    cookieHeader(cookies, isCollege = isCollege, roleCookie = roleCookie)
                )
            }
        }
        try {
            val code = connection.responseCode
            storeCookies(connection, cookies)
            val location = connection.getHeaderField("Location")
            val stream = runCatching { connection.inputStream }.getOrNull() ?: connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() } ?: ""
            return Http(url, code, location, body)
        } finally {
            connection.disconnect()
        }
    }

    private fun storeCookies(connection: HttpURLConnection, cookies: MutableMap<String, String>) {
        val fields = runCatching { connection.headerFields }.getOrNull() ?: return
        for ((key, values) in fields) {
            if (key == null || !key.equals("Set-Cookie", ignoreCase = true)) continue
            for (raw in values) {
                val pair = raw.substringBefore(';').trim()
                val idx = pair.indexOf('=')
                if (idx <= 0) continue
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isNotEmpty() && value.isNotEmpty()) cookies[name] = value
            }
        }
    }

    private fun resolve(base: String, location: String): String = try {
        URL(URL(base), location).toString()
    } catch (_: Exception) {
        location
    }
}
