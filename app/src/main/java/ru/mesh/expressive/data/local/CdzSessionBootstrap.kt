package ru.mesh.expressive.data.local

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URI
import java.net.URLDecoder
import java.util.UUID

/**
 * Первичная SSO-сессия `uchebnik.mos.ru` по cookie МЭШ.
 *
 * Это протокольный OAuth/cookie-обмен: редиректы отключены, Location,
 * meta-refresh и Set-Cookie разбираются вручную. Никаких попыток ЦДЗ здесь
 * не создаётся — только авторизация для read-only просмотра результата.
 */
object CdzSessionBootstrap {

    private const val SCHOOL = "https://school.mos.ru"
    private const val BASE = "https://uchebnik.mos.ru"
    private const val UA =
        "Mozilla/5.0 (X11; Linux x86_64; rv:160.0) Gecko/20100101 Firefox/160.0"
    private const val HTML_ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8"
    private const val SCOPE =
        "email phone profile oic_given_name oic_family_name oic_middle_name oic_birthdate"
    private const val ROLE = "student"
    private const val RGN = "77"
    private const val RGN_COLLEGE = "7701"

    internal fun normalizeLibraryRgn(rgn: String): String {
        val trimmed = rgn.trim()
        return if (trimmed.isBlank() || trimmed == RGN_COLLEGE) RGN else trimmed
    }

    internal data class Result(val token: String?, val cookies: Map<String, String>)

    fun libraryOAuthEntryUrl(
        rgn: String = RGN,
        role: String = "2:1",
        backUrl: String = "/exam/"
    ): String {
        val regionCode = normalizeLibraryRgn(rgn)
        val normalizedRole = role.ifBlank { "2:1" }
        return "$BASE/authenticate?" + query(
            "backurl" to backUrl.ifBlank { "/exam/" },
            "role" to normalizedRole,
            "rgn" to regionCode
        )
    }

    internal fun authorizeUrl(
        state: String,
        schoolBaseUrl: String = SCHOOL,
        rgn: String = RGN,
        role: String = ROLE
    ): String {
        val school = schoolBaseUrl.trimEnd('/').ifBlank { SCHOOL }
        val regionCode = normalizeLibraryRgn(rgn)
        val isMoscow = regionCode == RGN &&
            runCatching { URI(school).host.orEmpty() }
                .getOrDefault("")
                .contains("school.mos.ru", ignoreCase = true)
        val oauthPath = if (isMoscow) "/v1/oauth/sudir/authorize" else "/v1/oauth/authorize"
        val redirect = "$BASE/authenticate?" + query(
            "backurl" to "/exam/",
            "role" to role.ifBlank { ROLE },
            "rgn" to regionCode
        )
        return "$school$oauthPath?" + query(
            "client_id" to "library",
            "scope" to SCOPE,
            "response_type" to "code",
            "response_mode" to "query",
            "redirect_uri" to redirect,
            "state" to state
        )
    }

    internal fun callbackUrl(
        state: String,
        code: String,
        rgn: String = RGN,
        role: String = ROLE,
        v2: Boolean = true
    ): String {
        val path = if (v2) "/acl/api/session/v2/callback" else "/acl/api/session/callback"
        return "$BASE$path?" + query(
            "state" to state,
            "code" to code,
            "rgn" to normalizeLibraryRgn(rgn),
            "aupd_current_role" to role.ifBlank { ROLE }
        )
    }

    internal fun metaRefreshUrl(html: String): String? {
        val head = Regex(
            "(?is)<meta[^>]+http-equiv\\s*=\\s*[\"']?refresh[\"']?[^>]*content\\s*=\\s*[\"']([^\"']+)[\"']"
        ).find(html)?.groupValues?.getOrNull(1)
            ?: Regex(
                "(?is)<meta[^>]+content\\s*=\\s*[\"']([^\"']+)[\"'][^>]*http-equiv\\s*=\\s*[\"']?refresh[\"']?"
            ).find(html)?.groupValues?.getOrNull(1)
            ?: return null
        val url = Regex("(?i)url\\s*=\\s*(.+)$")
            .find(head)?.groupValues?.getOrNull(1)?.trim()
            ?: return null
        return unescapeAmp(url)
    }

    internal fun isUchebnikAuth(url: String): Boolean = runCatching {
        val uri = URI(url)
        uri.host?.equals("uchebnik.mos.ru", ignoreCase = true) == true &&
            uri.path.orEmpty().startsWith("/authenticate")
    }.getOrDefault(false)

    internal fun codeAndState(url: String): Pair<String, String>? = runCatching {
        val raw = URI(url).rawQuery ?: return@runCatching null
        val values = raw.split('&').mapNotNull { pair ->
            val key = decode(pair.substringBefore('='))
            val value = decode(pair.substringAfter('=', ""))
            if (key.isBlank()) null else key to value
        }.toMap()
        val code = values["code"].orEmpty()
        val state = values["state"].orEmpty()
        if (code.isBlank() || state.isBlank()) null else code to state
    }.getOrNull()

    internal suspend fun bootstrap(
        cookies: MutableMap<String, String>,
        client: OkHttpClient,
        schoolBaseUrl: String = SCHOOL,
        rgn: String = RGN
    ): Result? = withContext(Dispatchers.IO) {
        if (cookies.isEmpty()) return@withContext null
        val normalizedRgn = normalizeLibraryRgn(rgn)
        val state = UUID.randomUUID().toString().replace("-", "")
        var current = authorizeUrl(state, schoolBaseUrl = schoolBaseUrl, rgn = normalizedRgn)
        var code: String? = null
        var callbackState: String? = null

        for (hop in 0 until 8) {
            val response = get(client, current, cookies, HTML_ACCEPT)
            if (response.status !in 200..399) return@withContext null
            val next = response.location ?: metaRefreshUrl(response.body) ?: return@withContext null
            val resolved = resolve(current, next)
            if (isUchebnikAuth(resolved)) {
                val pair = codeAndState(resolved) ?: return@withContext null
                code = pair.first
                callbackState = pair.second
                break
            }
            current = resolved
        }

        val freshCode = code ?: return@withContext null
        val freshState = callbackState ?: return@withContext null
        if (freshState != state) return@withContext null

        var callback = get(
            client,
            callbackUrl(freshState, freshCode, rgn = normalizedRgn, v2 = true),
            cookies,
            "application/json, text/plain, */*"
        )
        if (callback.status == 404 || callback.status == 405) {
            callback = get(
                client,
                callbackUrl(freshState, freshCode, rgn = normalizedRgn, v2 = false),
                cookies,
                "application/json, text/plain, */*"
            )
        }
        if (callback.status !in 200..299) return@withContext null

        val body = callback.body.trim()
        val token = body.takeIf { looksLikeJwt(it) }
            ?: runCatching {
                JsonParser.parseString(body).asJsonObject
                    .get("accessTokenEom")?.asString?.takeIf { it.isNotBlank() }
            }.getOrNull()

        if (token.isNullOrBlank() && !CdzCookieJar.hasSessionCookies(cookies)) {
            return@withContext null
        }
        Result(token, cookies.toMap())
    }

    private class HttpResponse(
        val status: Int,
        val location: String?,
        val body: String
    )

    private fun get(
        client: OkHttpClient,
        url: String,
        cookies: MutableMap<String, String>,
        accept: String
    ): HttpResponse {
        val schoolHost = runCatching { URI(url).host.orEmpty() }.getOrDefault("")
        val bearer = cookies["aet"]?.takeIf { it.isNotBlank() }
            ?: cookies["auth_token"]?.takeIf { it.isNotBlank() }
            ?: cookies["aupd_token"]?.takeIf { it.isNotBlank() }
        val request = Request.Builder()
            .url(url)
            .get()
            .header("User-Agent", UA)
            .header("Accept", accept)
            .header("Accept-Language", "ru-RU,ru;q=0.9")
            .header("Referer", "$BASE/exam/")
            .apply {
                if ((schoolHost.contains("school.mos.ru") ||
                        schoolHost.contains("login.mos.ru") ||
                        schoolHost.contains("mosreg.ru")) && !bearer.isNullOrBlank()
                ) {
                    header("Authorization", "Bearer $bearer")
                }
                if (cookies.isNotEmpty()) {
                    header("Cookie", CdzCookieJar.header(cookies))
                }
            }
            .build()

        return client.newCall(request).execute().use { response ->
            val setCookies = response.headers("Set-Cookie")
            CdzCookieJar.store(setCookies, cookies)
            HttpResponse(
                status = response.code,
                location = response.header("Location"),
                body = response.body?.string().orEmpty()
            )
        }
    }

    private fun resolve(base: String, location: String): String =
        runCatching { URI(base).resolve(location).toString() }.getOrDefault(location)

    private fun query(vararg values: Pair<String, String>): String =
        values.joinToString("&") { (key, value) -> "$key=${encode(value)}" }

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun unescapeAmp(value: String): String =
        value.replace("&amp;", "&").replace("&#38;", "&")

    private fun looksLikeJwt(value: String): Boolean =
        value.count { it == '.' } == 2 && value.length > 40

    internal fun profileHeaderJson(profile: JsonObject?, fallbackProfileId: String): String {
        val obj = JsonObject()
        val rawId = profile?.get("id")
        when {
            rawId != null && rawId.isJsonPrimitive && !rawId.asJsonPrimitive.asString.isNullOrBlank() ->
                obj.add("id", rawId)
            fallbackProfileId.isNotBlank() ->
                fallbackProfileId.toLongOrNull()?.let { obj.addProperty("id", it) }
                    ?: obj.addProperty("id", fallbackProfileId)
        }
        val type = runCatching {
            if (profile != null && profile.has("type") && !profile.get("type").isJsonNull) {
                profile.get("type").asString
            } else {
                null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: ROLE
        obj.addProperty("type", type)
        return obj.toString()
    }
}
