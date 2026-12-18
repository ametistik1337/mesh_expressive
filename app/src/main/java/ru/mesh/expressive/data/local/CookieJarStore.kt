package ru.mesh.expressive.data.local

import android.content.Context
import android.webkit.CookieManager
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Единый снимок cookie-сессии для протокольных запросов, которым нужен
 * cookie jar, а не только Bearer-токен.
 *
 * Основной источник — [SessionManager.authCookies] (QR/cookie-вход). Дополняем
 * его cookie из [CookieManager]: WebView-вход и OAuth-клиент пишут сессию туда.
 *
 * Веб-вход (OAuth/Госуслуги) сохраняет только Bearer-токен. Поэтому
 * [webLoginCookies] переносит его в те же cookie, которые видимый WebView
 * ставит перед открытием теста: без них протокольные клиенты ЦДЗ и
 * «Москвёнка» не поднимают SSO-сессию.
 *
 * Значения cookie никогда не логируются.
 */
object CookieJarStore {

    private val gson = Gson()

    private val cookieUrls = listOf(
        "https://school.mos.ru",
        "https://login.mos.ru",
        "https://uchebnik.mos.ru",
        "https://id.mos.ru"
    )

    internal fun parseAuthCookies(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val type = object : TypeToken<Map<String, String>>() {}.type
            gson.fromJson<Map<String, String>>(raw, type)
                ?.filterValues { it.isNotBlank() }
                .orEmpty()
        }.getOrDefault(emptyMap())
    }

    internal fun parseCookieHeader(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split(';')
            .mapNotNull { part ->
                val pair = part.trim()
                val separator = pair.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                val name = pair.substring(0, separator).trim()
                val value = pair.substring(separator + 1).trim()
                if (name.isBlank() || value.isBlank()) null else name to value
            }
            .toMap()
    }

    /**
     * Похож ли jar на полноценный QR/cookie-вход.
     *
     * Веб-вход (OAuth/Госуслуги) сохраняет только Bearer и никогда не пишет
     * `auth_cookies`. Поэтому любой непустой сохранённый jar — это QR/cookie-
     * вход. Раньше проверялись только `Ltpatoken2`/`session-cookie`, из-за чего
     * живые QR-сессии без этих имён (другие регионы/старые версии) ошибочно
     * помечались как веб-вход и «Москвёнок» показывал «QR-карта недоступна».
     */
    internal fun hasQrCookieSession(jar: Map<String, String>): Boolean = jar.isNotEmpty()

    /**
     * Cookie, которые видимый WebView ставит по Bearer-токену веб-входа.
     *
     * `aupd_token` берётся из актуального `authToken` (WebView делает так же),
     * роль и `student_person_id` добавляются только если их ещё нет в
     * QR/cookie-сессии. Токен — тот же JWT, что WebView кладёт в `aupd_token`.
     */
    internal fun webLoginCookies(
        token: String?,
        isCollege: Boolean,
        studentPersonId: String?,
    ): Map<String, String> {
        val bearer = token
            ?.removePrefix("Bearer ")
            ?.trim()
            .orEmpty()
        if (bearer.isBlank()) return emptyMap()
        val cookies = LinkedHashMap<String, String>()
        cookies["aupd_token"] = bearer
        cookies["aupd_current_role"] = when {
            isCollege -> "2:${ru.mesh.expressive.data.remote.RegionRegistry.collegeRoleId}"
            ru.mesh.expressive.data.remote.RegionRegistry.collegeRoleId == "2" -> "2:2"
            else -> "2:1"
        }
        studentPersonId?.trim()?.takeIf { it.isNotBlank() }?.let {
            cookies["student_person_id"] = it
        }
        return cookies
    }

    /**
     * Кладёт cookie веб-входа в общий jar.
     *
     * Актуальный `aupd_token` заменяет старый (как в WebView), а роль и
     * `student_person_id` не перетирают уже сохранённую QR/cookie-сессию.
     */
    internal fun mergeWebLoginCookies(
        cookies: MutableMap<String, String>,
        token: String?,
        isCollege: Boolean,
        studentPersonId: String?,
    ) {
        webLoginCookies(token, isCollege, studentPersonId).forEach { (name, value) ->
            if (name == "aupd_token") {
                cookies[name] = value
            } else {
                cookies.putIfAbsent(name, value)
            }
        }
    }

    suspend fun collect(context: Context, sessionManager: SessionManager): Map<String, String> =
        withContext(Dispatchers.Main) {
            val cookies = LinkedHashMap<String, String>()
            cookies.putAll(parseAuthCookies(sessionManager.authCookies))
            val region = runCatching { sessionManager.getActiveRegion() }.getOrNull()
            val urls = buildList {
                addAll(cookieUrls)
                region?.let {
                    add(it.apiSchoolUrl)
                    add(it.apiBaseUrl)
                }
            }.map { it.trim().trimEnd('/') }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .distinct()
            runCatching {
                val manager = CookieManager.getInstance()
                urls.forEach { url ->
                    cookies.putAll(parseCookieHeader(manager.getCookie(url)))
                }
            }
            mergeWebLoginCookies(
                cookies = cookies,
                token = sessionManager.authToken,
                isCollege = region?.isCollege == true,
                studentPersonId = sessionManager.cachedProfile?.contingentGuid,
            )
            cookies
        }
}
