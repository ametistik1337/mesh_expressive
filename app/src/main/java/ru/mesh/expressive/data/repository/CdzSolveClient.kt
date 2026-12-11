package ru.mesh.expressive.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.mesh.expressive.data.local.CdzCookieJar
import ru.mesh.expressive.data.local.CdzSessionBootstrap
import ru.mesh.expressive.data.local.CookieJarStore
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.remote.CdzReadApi
import ru.mesh.expressive.data.remote.CdzRefreshPayload
import ru.mesh.expressive.data.remote.RegionRegistry
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.TimeUnit

open class CdzSolveException(message: String) : Exception(message)

class CdzEomAuthRequiredException(message: String) : CdzSolveException(message)

/**
 * Клиент нативного решения ЦДЗ (`uchebnik.mos.ru`) — порт MESHFOSS
 * `CdzNativeClient` на OkHttp/Retrofit expressive.
 *
 * Здесь есть start-attempt / answer / complete_attempt: это осознанное
 * решение владельца проекта, нативный решатель должен уметь отправлять
 * ответы. Сеть не логируется, токены и cookie не попадают в журнал.
 */
class CdzSolveClient private constructor(
    private val appContext: Context,
    private val sessionManager: SessionManager,
    val pageUrl: String,
) {

    companion object {
        const val BASE = "https://uchebnik.mos.ru"
        private const val SECURE = "$BASE/webtests/exam/rest/secure"
        private const val UA =
            "Mozilla/5.0 (X11; Linux x86_64; rv:160.0) Gecko/20100101 Firefox/160.0"

        private val CHALLENGE = Regex("/exam/challenge/([0-9]+)")

        /** Достаёт UUID/страницу ЦДЗ из launcher-ссылки `activity_url`. */
        fun derivePageUrl(startUrl: String): String? {
            val query = startUrl.substringAfter('?', "")
            val params = LinkedHashMap<String, String>()
            query.split('&').forEach { pair ->
                if (pair.isBlank()) return@forEach
                val key = runCatching {
                    URLDecoder.decode(pair.substringBefore('='), "UTF-8")
                }.getOrNull()
                val value = runCatching {
                    URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
                }.getOrNull()
                if (!key.isNullOrBlank() && value != null) params[key] = value
            }
            val activity = params.remove("activity_url")?.takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            } ?: return null
            val rest = params.entries.joinToString("&") { (key, value) ->
                "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
            }
            return activity + if (rest.isBlank()) "" else "?$rest"
        }

        fun challengeOf(url: String): String? =
            CHALLENGE.find(url)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

        private suspend fun resolveLauncherRedirect(
            sessionManager: SessionManager,
            startUrl: String
        ): String? = withContext(Dispatchers.IO) {
            if (!startUrl.contains("/launcher/", ignoreCase = true)) return@withContext null
            val rawToken = sessionManager.authToken?.removePrefix("Bearer ")?.trim().orEmpty()
            if (rawToken.isBlank()) return@withContext null
            val region = RegionRegistry.currentRegion
            val pid = sessionManager.profileId.takeIf { it.isNotBlank() }
                ?: sessionManager.studentId.takeIf { it > 0L }?.toString()
                ?: ""
            runCatching {
                val req = okhttp3.Request.Builder()
                    .url(startUrl)
                    .get()
                    .addHeader("User-Agent", UA)
                    .addHeader("Authorization", "Bearer $rawToken")
                    .addHeader("Auth-Token", rawToken)
                    .apply { if (pid.isNotBlank()) addHeader("Profile-Id", pid) }
                    .addHeader("x-mes-subsystem", region.mesSubsystem)
                    .addHeader("client-type", "diary-mobile")
                    .addHeader("x-mes-role", "student")
                    .build()
                val http = ru.mesh.expressive.data.remote.MeshNetworkClient.noRedirectOkHttpClient
                val direct = http.newCall(req).execute().use { resp ->
                    val loc = resp.header("Location")?.trim()
                    if (!loc.isNullOrBlank() && challengeOf(loc) != null) loc else null
                }
                if (direct != null) return@runCatching direct
                if (!startUrl.contains("/v1/launch", ignoreCase = true)) return@runCatching null
                val urlEndpoint = startUrl.replace("/v1/launch", "/v1/url", ignoreCase = true)
                val urlReq = req.newBuilder().url(urlEndpoint).build()
                http.newCall(urlReq).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val target = resp.body?.string()?.trim().orEmpty()
                    if (target.startsWith("http") && challengeOf(target) != null) target else null
                }
            }.getOrNull()
        }

        suspend fun create(
            context: Context,
            sessionManager: SessionManager,
            startUrl: String,
        ): CdzSolveClient {
            val derived = derivePageUrl(startUrl)
            val needsLauncherResolve = derived != null &&
                (!derived.contains("context=", ignoreCase = true) ||
                    !derived.contains("registration=", ignoreCase = true))
            val resolvedLauncher = if (needsLauncherResolve) {
                resolveLauncherRedirect(sessionManager, startUrl)
            } else null
            val pageUrl = resolvedLauncher
                ?: derived
                ?: startUrl.takeIf { challengeOf(it) != null }
                ?: throw CdzSolveException("В ссылке запуска нет задания ЦДЗ.")
            if (challengeOf(pageUrl) == null) {
                throw CdzSolveException("В ссылке запуска нет задания ЦДЗ.")
            }
            return CdzSolveClient(context.applicationContext, sessionManager, pageUrl)
        }
    }

    private val gson: Gson = GsonBuilder().setLenient().create()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor(ru.mesh.expressive.data.remote.OAuthManager.createEpermFallbackInterceptor(sessionManager))
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val api: CdzReadApi by lazy {
        Retrofit.Builder()
            .baseUrl("$BASE/")
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(CdzReadApi::class.java)
    }

    private val jar = LinkedHashMap<String, String>()
    private var auth: SessionAuth? = null

    private data class SessionAuth(
        val token: String,
        val userId: String,
        val profileId: String,
        val profileJson: String
    )

    private data class RefreshResult(val token: String?, val profileId: String?)

    suspend fun ensureSession(): Boolean = withContext(Dispatchers.IO) {
        if (auth != null) return@withContext true
        jar.putAll(CookieJarStore.collect(appContext, sessionManager))
        if (jar.isEmpty()) {
            throw CdzEomAuthRequiredException("Нет сессии Библиотеки МЭШ (uchebnik.mos.ru). Войдите для прохождения ЦДЗ.")
        }
        auth = establishSession(pageUrl) ?: auth
        if (auth == null) {
            throw CdzEomAuthRequiredException("Требуется авторизация в Библиотеке МЭШ (uchebnik.mos.ru).")
        }
        persistCookies()
        true
    }

    /**
     * Принудительный refresh перед отправкой ответа/завершением.
     *
     * AccessTokenEom живёт 15 минут. MESHFOSS 2.7.3 обновлял сессию перед
     * каждым сохранением; без этого сервер на устаревшем токене отвечает
     * 500, а не 401, и автоматический retry не срабатывает.
     */
    suspend fun refreshSession(): Boolean = withContext(Dispatchers.IO) {
        jar.putAll(CookieJarStore.collect(appContext, sessionManager))
        if (jar.isEmpty()) return@withContext false
        auth = establishSession(pageUrl) ?: auth
        persistCookies()
        auth != null
    }

    private fun persistCookies() {
        if (jar.isNotEmpty()) {
            sessionManager.authCookies = gson.toJson(jar)
        }
    }

    private suspend fun establishSession(referer: String): SessionAuth? {
        // Как в MESHFOSS 2.7.3: сначала пробуем уже имеющийся aupd_token/токен
        // сессии. refresh ниже заменит его на accessTokenEom, если сервер
        // ответит; иначе останется рабочий запасной вариант.
        var eomToken: String? = null
        var profileIdOverride: String? = null

        // QR/cookie-вход уже содержит Session-*: дешёвый refresh.
        // Если же Session-* нет или refresh не вернул свежий accessTokenEom,
        // сбрасываем протухшие Session-* и поднимаем библиотечную SSO-сессию.
        var sessionRefreshed = false
        if (CdzCookieJar.hasSessionCookies(jar)) {
            val refreshed = refreshOnce(referer)
            if (refreshed != null && !refreshed.token.isNullOrBlank()) {
                eomToken = refreshed.token
                if (!refreshed.profileId.isNullOrBlank()) profileIdOverride = refreshed.profileId
                sessionRefreshed = true
            }
        }

        if (!sessionRefreshed) {
            jar.remove("Session-Id-External")
            jar.remove("Session-Eom-Profile")
            val region = RegionRegistry.currentRegion
            val boot = CdzSessionBootstrap.bootstrap(
                cookies = jar,
                client = httpClient,
                schoolBaseUrl = region.authBaseUrl.ifBlank { "https://school.mos.ru" }.trimEnd('/'),
                rgn = region.rgn.takeIf { it > 0 }?.toString() ?: "77"
            )
            if (boot != null) {
                jar.putAll(boot.cookies)
                if (!boot.token.isNullOrBlank()) eomToken = boot.token
                val refreshed = refreshOnce(referer)
                if (refreshed != null) {
                    if (!refreshed.token.isNullOrBlank()) eomToken = refreshed.token
                    if (!refreshed.profileId.isNullOrBlank()) profileIdOverride = refreshed.profileId
                }
            }
            if (eomToken.isNullOrBlank()) {
                val refreshed = refreshOnce(referer)
                if (refreshed != null) {
                    if (!refreshed.token.isNullOrBlank()) eomToken = refreshed.token
                    if (!refreshed.profileId.isNullOrBlank()) profileIdOverride = refreshed.profileId
                }
            }
        }

        persistCookies()
        val accessToken = eomToken?.takeIf { it.isNotBlank() } ?: return null
        val claims = claimsOf(accessToken)
        val userId = claims.string("usr")
            .ifBlank { claims.string("sub") }
            .ifBlank { jar["obr_id"].orEmpty() }
            .ifBlank { sessionManager.personId.takeIf { it > 0L }?.toString().orEmpty() }
            .ifBlank { sessionManager.studentId.takeIf { it > 0L }?.toString().orEmpty() }
            .ifBlank { sessionManager.profileId.takeIf { it.isNotBlank() }.orEmpty() }
        val profiles = profilesOf(claims)
        val preferredId = profileIdOverride?.takeIf { it.isNotBlank() }
        val profile = if (preferredId != null) {
            profiles.firstOrNull { it.string("id") == preferredId }
                ?: profiles.firstOrNull { it.string("type") == "student" }
                ?: profiles.firstOrNull()
        } else {
            profiles.firstOrNull { it.string("type") == "student" }
                ?: profiles.firstOrNull()
        }
        val claimProfileId = preferredId ?: profile?.string("id").orEmpty()
        val profileId = claimProfileId.ifBlank {
            sessionManager.studentId.takeIf { it > 0L }?.toString()
                ?: sessionManager.profileId
        }
        val profileJson = CdzSessionBootstrap.profileHeaderJson(profile, profileId)
        return SessionAuth(
            token = accessToken,
            userId = userId,
            profileId = profileId,
            profileJson = profileJson
        )
    }

    private suspend fun refreshOnce(referer: String): RefreshResult? {
        if (jar["aupd_token"].isNullOrBlank()) {
            val fallbackBearer = sessionManager.authToken?.removePrefix("Bearer ")?.trim()
            if (!fallbackBearer.isNullOrBlank()) {
                jar["aupd_token"] = fallbackBearer
            }
        }
        val refreshHeaders = buildMap {
            put("User-Agent", UA)
            put("Accept", "application/json;charset=UTF-8")
            put("Content-Type", "application/json")
            put("X-Mes-Subsystem", "testw")
            put("Origin", BASE)
            put("Referer", referer)
            val sharingKey = param("sharing_key")
            if (sharingKey.isNotBlank()) put("Sharing-key", sharingKey)
            if (jar.isNotEmpty()) put("Cookie", CdzCookieJar.header(jar))
        }
        val response = api.refresh(
            headers = refreshHeaders,
            body = "null".toRequestBody("application/json".toMediaType())
        )
        CdzCookieJar.store(response.headers().values("Set-Cookie"), jar)
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            return null
        }
        val raw = response.body()?.string().orEmpty()
        val payload = parseRefreshPayload(raw)
        val token = payload?.accessTokenEom?.takeIf { it.isNotBlank() }
        return RefreshResult(token, payload?.profileId)
    }

    /** Cookie нативной CDZ-сессии для скачивания видео и файлов. */
    fun cookieHeader(): String = CdzCookieJar.header(jar)

    private fun headers(
        referer: String,
        contentType: String? = "application/json",
    ): Map<String, String> {
        val current = auth ?: throw CdzSolveException("Сессия не установлена.")
        return buildMap {
            put("User-Agent", UA)
            put("Accept", "application/json;charset=UTF-8")
            // GET и JSON-POST идут с application/json, как в MESHFOSS 2.7.3.
            // Для multipart тип с boundary выставляет сам RequestBody.
            if (contentType != null) put("Content-Type", contentType)
            if (current.userId.isNotBlank()) put("User-Id", current.userId)
            if (current.profileId.isNotBlank()) put("Profile-Id", current.profileId)
            put("Profile", current.profileJson)
            put("Authorization", "Bearer ${current.token}")
            put("X-Mes-Subsystem", "testw")
            put("Origin", BASE)
            put("Referer", referer)
            val sharingKey = param("sharing_key")
            if (sharingKey.isNotBlank()) put("Sharing-key", sharingKey)
            if (jar.isNotEmpty()) put("Cookie", CdzCookieJar.header(jar))
        }
    }

    private fun param(name: String): String {
        val query = pageUrl.substringAfter('?', "")
        val raw = query.split('&')
            .firstOrNull { it.substringBefore('=') == name }
            ?.substringAfter('=', "")
            .orEmpty()
        if (raw.isEmpty()) return ""
        return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
    }

    /** Повторяет запрос один раз после переустановки сессии при 401/403. */
    private suspend fun <T> withSessionRetry(
        call: suspend () -> retrofit2.Response<T>
    ): retrofit2.Response<T> {
        ensureSession()
        var response = call()
        when (response.code()) {
            401, 403 -> {
                response.errorBody()?.close()
                auth = null
                jar.remove("Session-Id-External")
                jar.remove("Session-Eom-Profile")
                ensureSession()
                response = call()
            }
            500 -> {
                if (refreshSession()) {
                    response.errorBody()?.close()
                    response = call()
                }
            }
        }
        persistCookies()
        return response
    }

    suspend fun challengeInfo(challenge: String): JsonObject =
        withContext(Dispatchers.IO) {
            val response = withSessionRetry {
                api.challengeInfo(challenge, headers(pageUrl))
            }
            if (response.code() == 401 || response.code() == 403) {
                response.errorBody()?.close()
                throw CdzEomAuthRequiredException("Сессия Библиотеки МЭШ истекла (HTTP ${response.code()}).")
            }
            // MESHFOSS 2.7.3 не считает ошибку info фатальной: сервер иногда
            // отвечает 500 на метаданные, но сама попытка стартует нормально.
            // Поэтому отдаём то, что пришло, а решение об ошибке принимает
            // start-attempt с понятным сообщением.
            val text = if (response.isSuccessful) {
                response.body()?.string().orEmpty()
            } else {
                response.errorBody()?.string().orEmpty()
            }
            runCatching { JsonParser.parseString(text).asJsonObject }
                .getOrDefault(JsonObject())
        }

    suspend fun startAttempt(challenge: String): JsonObject =
        withContext(Dispatchers.IO) {
            val rawActor = param("actor")
            val rawActivityId = param("activityId")
            val regParam = param("registration")
            val contextParam = param("context")
            val hasAnyLrsParam = rawActor.isNotBlank() || rawActivityId.isNotBlank() ||
                regParam.isNotBlank() || contextParam.isNotBlank()

            val emptyBody = "".toRequestBody(null)
            val lrsBody: okhttp3.RequestBody? = if (hasAnyLrsParam) {
                val personId = sessionManager.personId.takeIf { it > 0L }
                    ?: sessionManager.studentId.takeIf { it > 0L }
                    ?: sessionManager.profileId.toLongOrNull()?.takeIf { it > 0L }
                    ?: jar["obr_id"]?.toLongOrNull()
                    ?: auth?.userId?.toLongOrNull()
                    ?: 0L
                val regionCode = RegionRegistry.currentRegion.rgn.takeIf { it > 0 } ?: 77
                val actorFromUrl = rawActor.trim().takeIf { it.startsWith("{") }
                val actorStr = actorFromUrl ?: JsonObject().apply {
                    addProperty("objectType", "Agent")
                    add("account", JsonObject().apply { addProperty("name", "$regionCode:$personId") })
                }.toString()
                val activityIdParam = rawActivityId.ifBlank { "$BASE/exam/challenge/$challenge" }
                val isCorrupted = challenge.isBlank() || actorStr.isBlank() ||
                    regParam.isBlank() || activityIdParam.isBlank() || contextParam.isBlank()
                JsonObject().apply {
                    addProperty("actorParam", actorStr)
                    addProperty("registrationParam", regParam)
                    addProperty("activityIdParam", activityIdParam)
                    addProperty(
                        "resultOverviewUrl",
                        "$BASE/webtests/exam/challenge/$challenge/attempt/{attemptId}"
                    )
                    addProperty(
                        "resultManagementUrl",
                        "$BASE/webtests/exam/challenge/$challenge/context/{assignmentContextId}/attempt/{attemptId}"
                    )
                    addProperty("context", contextParam)
                    addProperty("contextCorrupted", isCorrupted)
                }.toString().toRequestBody("application/json".toMediaType())
            } else {
                null
            }

            var response = withSessionRetry {
                if (lrsBody != null) {
                    api.startAttempt(
                        challenge = challenge,
                        headers = headers(pageUrl, contentType = "application/json"),
                        body = lrsBody
                    )
                } else {
                    api.startAttempt(
                        challenge = challenge,
                        headers = headers(pageUrl, contentType = null),
                        body = emptyBody
                    )
                }
            }
            if (!response.isSuccessful && lrsBody != null && (response.code() == 422 || response.code() == 500)) {
                response.errorBody()?.close()
                response = withSessionRetry {
                    api.startAttempt(
                        challenge = challenge,
                        headers = headers(pageUrl, contentType = null),
                        body = emptyBody
                    )
                }
            }
            if (!response.isSuccessful && (response.code() == 422 || response.code() == 500)) {
                response.errorBody()?.close()
                response = withSessionRetry {
                    api.startAttempt(
                        challenge = challenge,
                        headers = headers(pageUrl, contentType = "application/json"),
                        body = "{}".toRequestBody("application/json".toMediaType())
                    )
                }
            }
            if (response.code() == 401 || response.code() == 403) {
                response.errorBody()?.close()
                throw CdzEomAuthRequiredException("Требуется повторная авторизация в Библиотеке МЭШ (HTTP ${response.code()}).")
            }
            if (!response.isSuccessful) {
                val errDetail = runCatching { response.errorBody()?.string() }.getOrNull()
                    ?.take(180)?.takeIf { it.isNotBlank() }
                response.errorBody()?.close()
                throw CdzSolveException(
                    "Не удалось начать попытку (HTTP ${response.code()})." +
                        (errDetail?.let { " $it" } ?: "")
                )
            }
            JsonParser.parseString(response.body()?.string().orEmpty()).asJsonObject
        }

    /** Один ответ уходит на сервер только явным действием «Сохранить». */
    suspend fun sendAnswer(taskId: Long, attemptId: Long, answer: JsonObject) =
        withContext(Dispatchers.IO) {
            refreshSession()
            val payload = JsonObject().apply {
                addProperty("challenge_task_id", taskId)
                addProperty("challenge_attempt_id", attemptId)
                add("answer", answer)
            }.toString()
            val part = MultipartBody.Part.createFormData(
                "request",
                "blob",
                payload.toRequestBody("application/json".toMediaType())
            )
            val response = withSessionRetry {
                api.sendAnswer(
                    headers = headers(pageUrl, contentType = null),
                    request = part
                )
            }
            if (!response.isSuccessful) {
                val errDetail = runCatching { response.errorBody()?.string() }.getOrNull()
                    ?.take(180)?.takeIf { it.isNotBlank() }
                response.errorBody()?.close()
                throw CdzSolveException(
                    "Не удалось сохранить ответ (HTTP ${response.code()})." +
                        (errDetail?.let { " $it" } ?: "")
                )
            }
            response.body()?.close()
        }

    suspend fun completeAttempt(challenge: String) = withContext(Dispatchers.IO) {
        refreshSession()
        val body = JsonObject().apply {
            addProperty("challenge_id", challenge.toLongOrNull() ?: 0L)
        }.toString()
        val response = withSessionRetry {
            api.completeAttempt(
                challenge = challenge,
                headers = headers(pageUrl),
                body = body.toRequestBody("application/json".toMediaType())
            )
        }
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            throw CdzSolveException("Не удалось завершить попытку (HTTP ${response.code()}).")
        }
        response.body()?.close()
    }

    suspend fun attemptResult(challenge: String, attemptId: Long): JsonObject =
        withContext(Dispatchers.IO) {
            val response = withSessionRetry {
                api.resultRaw(challenge, attemptId, headers(pageUrl))
            }
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                throw CdzSolveException("Не удалось получить результат (HTTP ${response.code()}).")
            }
            JsonParser.parseString(response.body()?.string().orEmpty()).asJsonObject
        }

    /**
     * Метаданные материала CMS (нужны для прямых ссылок на видео).
     *
     * Это read-only GET; ошибка не фатальна — при сбое используем исходный URL.
     */
    suspend fun materialMetadata(materialId: String): JsonObject? =
        withContext(Dispatchers.IO) {
            if (materialId.isBlank()) return@withContext null
            val response = runCatching {
                withSessionRetry {
                    api.material(materialId, headers("$BASE/material/$materialId"))
                }
            }.getOrNull() ?: return@withContext null
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return@withContext null
            }
            runCatching {
                JsonParser.parseString(response.body()?.string().orEmpty()).asJsonObject
            }.getOrNull()
        }

    /** История попыток: assignments/my -> context/{id}/result. */
    suspend fun attemptHistory(challenge: String): JsonObject =
        withContext(Dispatchers.IO) {
            val mine = withSessionRetry {
                api.assignmentsMy(challenge, headers(pageUrl))
            }
            if (!mine.isSuccessful) {
                val code = mine.code()
                mine.errorBody()?.close()
                if (code == 404 || code == 500) {
                    val info = runCatching { challengeInfo(challenge) }.getOrNull()
                    val lastId = info?.get("last_attempt_id")
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asString
                        ?.toLongOrNull() ?: 0L
                    val count = info?.get("number_of_attempt")
                        ?.takeIf { it.isJsonPrimitive }
                        ?.asInt ?: 0
                    val fallbackAttempts = JsonArray()
                    if (lastId > 0L) {
                        val res = runCatching { attemptResult(challenge, lastId) }.getOrNull()
                        if (res != null) {
                            fallbackAttempts.add(JsonObject().apply {
                                addProperty("attempt_id", lastId)
                                res.get("complete_attempt")?.let { add("complete_attempt", it) }
                                res.get("result")?.let { add("result", it) }
                                res.get("percent")?.let { add("percent", it) }
                            })
                        }
                    }
                    if (fallbackAttempts.size() > 0 || count == 0) {
                        return@withContext JsonObject().apply {
                            add("attempts", fallbackAttempts)
                        }
                    }
                }
                throw CdzSolveException("Не удалось получить историю (HTTP $code).")
            }
            val mineJson = JsonParser.parseString(mine.body()?.string().orEmpty()).asJsonObject
            val contextId = mineJson.get("assignment")
                ?.takeIf { it.isJsonObject }
                ?.asJsonObject
                ?.get("assignment_context_id")
                ?.takeIf { it.isJsonPrimitive }
                ?.asLong ?: 0L
            val attempts = JsonArray()
            if (contextId > 0L) {
                val history = withSessionRetry {
                    api.assignmentContextResult(contextId, headers(pageUrl))
                }
                if (history.isSuccessful) {
                    val historyJson =
                        JsonParser.parseString(history.body()?.string().orEmpty()).asJsonObject
                    historyJson.get("user_results")
                        ?.takeIf { it.isJsonArray }
                        ?.asJsonArray
                        ?.forEach { group ->
                            val obj = group.takeIf { it.isJsonObject }?.asJsonObject
                                ?: return@forEach
                            val list = obj.get("attempts")
                                ?.takeIf { it.isJsonArray }
                                ?.asJsonArray ?: return@forEach
                            list.forEach { attempts.add(it) }
                        }
                } else {
                    history.errorBody()?.close()
                }
            }
            mineJson.add("attempts", attempts)
            mineJson
        }

    private fun parseRefreshPayload(raw: String): CdzRefreshPayload? {
        val text = raw.trim()
        if (text.isBlank()) return null
        if (looksLikeJwt(text)) return CdzRefreshPayload(accessTokenEom = text)
        return runCatching {
            val element = JsonParser.parseString(text)
            when {
                element.isJsonPrimitive && element.asJsonPrimitive.isString -> {
                    val value = element.asString.trim()
                    if (looksLikeJwt(value)) CdzRefreshPayload(accessTokenEom = value) else null
                }
                element.isJsonObject -> gson.fromJson(element, CdzRefreshPayload::class.java)
                else -> null
            }
        }.getOrNull()
    }

    private fun claimsOf(token: String): JsonObject {
        val part = token.substringAfter('.', "").substringBefore('.')
        if (part.isBlank()) return JsonObject()
        val padded = part + "=".repeat((4 - part.length % 4) % 4)
        return runCatching {
            val json = String(Base64.getUrlDecoder().decode(padded), Charsets.UTF_8)
            JsonParser.parseString(json).asJsonObject
        }.getOrDefault(JsonObject())
    }

    private fun profilesOf(claims: JsonObject): List<JsonObject> {
        val profiles = runCatching { claims.getAsJsonArray("prf") }.getOrNull()
            ?: return emptyList()
        return profiles.mapNotNull { profile ->
            if (profile.isJsonObject) profile.asJsonObject else null
        }
    }

    private fun JsonObject.string(key: String): String {
        val value = get(key) ?: return ""
        return if (value.isJsonPrimitive) {
            value.asString.trim()
        } else {
            ""
        }
    }

    private fun looksLikeJwt(value: String): Boolean =
        value.count { it == '.' } == 2 && value.length > 40
}