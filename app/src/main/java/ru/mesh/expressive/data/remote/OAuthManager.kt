package ru.mesh.expressive.data.remote

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import android.webkit.CookieManager
import androidx.browser.customtabs.CustomTabsIntent
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import ru.mesh.expressive.MeshApplication
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.util.RegionDiagnosticsLog
import java.io.IOException
import java.net.InetAddress
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit

class OAuthManager(
    private val sessionManager: SessionManager,
    okHttpClient: OkHttpClient? = null
) {
    private val gson = Gson()
    private val registerMutex = Mutex()
    private val hasInjectedClient = okHttpClient != null

    private val webViewCookieJar: CookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            runCatching {
                val cm = CookieManager.getInstance()
                val urlStr = url.toString()
                cookies.forEach { cookie ->
                    cm.setCookie(urlStr, cookie.toString())
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val raw = runCatching {
                CookieManager.getInstance().getCookie(url.toString())
            }.getOrNull()
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split(";").mapNotNull { part ->
                Cookie.parse(url, part.trim())
            }
        }
    }

    private val okHttpClient: OkHttpClient = okHttpClient ?: OkHttpClient.Builder()
        .cookieJar(webViewCookieJar)
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    companion object {
        const val REDIRECT_URI = "dnevnik-mes://oauth2redirect"
        const val REDIRECT_URI_PO = "diary-po://oauth2redirect"
        const val REGION_REDIRECT_URI = "dnevnik-mes://authRegionRedirect"
        const val REGION_OAUTH_REDIRECT_URI = "dnevnik-mes://oauth2redirect-region"
        const val AUTH_ENDPOINT = "https://login.mos.ru/sps/oauth/ae"
        const val TOKEN_ENDPOINT = "https://login.mos.ru/sps/oauth/te"
        const val REGISTER_ENDPOINT = "https://login.mos.ru/sps/oauth/register"
        const val MESH_AUTH_ENDPOINT = "https://school.mos.ru/v3/auth/sudir/auth"
        const val MESH_REFRESH_ENDPOINT = "https://school.mos.ru/v3/token/refresh"
        const val SCOPES = "birthday+contacts+openid+profile+snils+blitz_change_password+blitz_user_rights+blitz_qr_auth"
        const val SCOPES_PO = "openid+profile+snils+birthday+contacts+blitz_qr_auth"
        private const val TIMEOUT_SECONDS = 30L
        private const val LEGAL_AUTH_REGISTRATION_PERIOD_MS = 3600L * 1000L
        private const val RECENT_REFRESH_DEDUP_WINDOW_MS = 15_000L

        private val globalRefreshMutex = Mutex()
        @Volatile
        private var lastGlobalRefreshSuccessMs: Long = 0L
        @Volatile
        private var lastGlobalRefreshedToken: String? = null

        private val MESH_REFRESH_TERMINAL_MSGS = setOf(
            "empty_token",
            "verification_failed",
            "bad_issuer",
            "bad_audience",
            "token_expired",
            "token_revoked",
            "user_not_found"
        )

        internal fun resetGlobalRefreshState() {
            lastGlobalRefreshSuccessMs = 0L
            lastGlobalRefreshedToken = null
        }

        internal fun shouldInvalidateMeshRefreshToken(httpCode: Int, responseBody: String): Boolean {
            if (httpCode == 400 || httpCode == 401 || httpCode == 403) return true
            if (httpCode == 404) {
                val msg = runCatching {
                    JsonParser.parseString(responseBody).asJsonObject
                        .get("msg")?.takeIf { !it.isJsonNull }?.asString?.trim()
                }.getOrNull()
                return msg != null && msg in MESH_REFRESH_TERMINAL_MSGS
            }
            return false
        }

        internal fun syncAupdCookieIfPresent(sessionManager: SessionManager, newToken: String) {
            val rawCookies = sessionManager.authCookies
            if (rawCookies.isNullOrBlank()) return
            val raw = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(newToken)
            if (raw.isBlank()) return
            val jar = ru.mesh.expressive.data.local.CookieRefresh.parseJar(rawCookies).toMutableMap()
            if (jar.isNotEmpty()) {
                jar["aupd_token"] = raw
                sessionManager.authCookies = ru.mesh.expressive.data.local.CookieRefresh.jarToJson(jar)
            }
        }

        internal fun isNetworkFailure(err: Throwable?): Boolean {
            var cur: Throwable? = err
            var depth = 0
            while (cur != null && depth < 8) {
                if (cur is IOException) return true
                cur = cur.cause
                depth++
            }
            return false
        }

        /**
         * Единая синхронизированная точка обновления сессии для MESH / Колледжа / ФГИС:
         * сначала OAuth (`/v3/token/refresh` -> `mosRefreshToken`), затем при необходимости
         * cookie-refresh (`/v3/auth/sudir/login`) под тем же глобальным lock.
         */
        suspend fun refreshMeshOrCookieSession(
            sessionManager: SessionManager,
            okHttpClient: OkHttpClient? = null,
            failedToken: String? = null,
            force: Boolean = false
        ): Result<String> = withContext(Dispatchers.IO) {
            val oauthRes = OAuthManager(sessionManager, okHttpClient)
                .refreshTokens(failedToken = failedToken, force = force)
            if (oauthRes.isSuccess) {
                return@withContext oauthRes
            }
            val oauthErr = oauthRes.exceptionOrNull()
            if (isNetworkFailure(oauthErr)) {
                return@withContext oauthRes
            }
            globalRefreshMutex.withLock {
                val region = sessionManager.getActiveRegion()
                val curRaw = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(sessionManager.authToken)
                val failedRaw = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(failedToken)
                if (!force && curRaw.length > 20 &&
                    !ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(curRaw) &&
                    failedRaw.isNotEmpty() &&
                    curRaw != failedRaw
                ) {
                    return@withLock Result.success(curRaw)
                }
                val rawCookies = sessionManager.authCookies
                if (region.usesMosRuOAuth &&
                    !rawCookies.isNullOrBlank() &&
                    MeshAntiFraudGuard.canAttemptCookieRefresh()
                ) {
                    val cookieRes = runCatching {
                        val jar = ru.mesh.expressive.data.local.CookieRefresh.parseJar(rawCookies)
                        ru.mesh.expressive.data.local.CookieRefresh.refresh(
                            jar = jar,
                            isCollege = region.isCollege,
                            roleCookie = region.aupdRoleCookie
                        )
                    }.getOrNull()
                    if (cookieRes != null) {
                        val clean = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(cookieRes.token)
                        sessionManager.authCookies = ru.mesh.expressive.data.local.CookieRefresh.jarToJson(cookieRes.jar)
                        sessionManager.authToken = clean
                        lastGlobalRefreshSuccessMs = System.currentTimeMillis()
                        lastGlobalRefreshedToken = clean
                        return@withLock Result.success(clean)
                    }
                }
                oauthRes
            }
        }

        internal fun isRedirectStateMismatch(
            isRegionalRedirect: Boolean,
            savedState: String?,
            returnedState: String?,
        ): Boolean = if (isRegionalRedirect) {
            savedState.isNullOrBlank() || (!returnedState.isNullOrBlank() && savedState != returnedState)
        } else {
            savedState.isNullOrBlank() || returnedState.isNullOrBlank() || savedState != returnedState
        }

        internal fun buildMosOAuthUrlString(
            isCollege: Boolean,
            clientId: String,
            state: String,
            codeChallenge: String
        ): String {
            val scope = if (isCollege) SCOPES_PO else SCOPES
            val redirectUri = if (isCollege) REDIRECT_URI_PO else REDIRECT_URI
            val enc = { s: String -> java.net.URLEncoder.encode(s, "UTF-8") }
            val rawQuery = buildString {
                append("scope=").append(scope)
                append("&access_type=offline")
                append("&response_type=code")
                append("&state=").append(enc(state))
                append("&client_id=").append(enc(clientId))
                append("&redirect_uri=").append(enc(redirectUri))
                append("&prompt=login")
                append("&code_challenge=").append(enc(codeChallenge))
                append("&code_challenge_method=S256")
            }
            return "$AUTH_ENDPOINT?$rawQuery"
        }

        internal fun mapAupdErrorMessage(httpCode: Int, errBody: String): String {
            val errorCode = try {
                val obj = JsonParser.parseString(errBody).asJsonObject
                obj.get("error")?.takeIf { !it.isJsonNull }?.asString?.trim()
            } catch (_: Exception) {
                null
            }
            return when (errorCode) {
                "E1105" -> "Ошибка отсутствия СНИЛС (E1105): проверьте на mos.ru наличие и корректность СНИЛС. Если все данные указаны верно — обратитесь в техподдержку МЭШ."
                "E1112" -> "Учётная запись МЭШ не найдена (E1112): проверьте на mos.ru ФИО, СНИЛС, номер телефона и почту. Если всё верно — обратитесь в техподдержку."
                "E1110" -> "Доступ ограничен (E1110): учётная запись ЕСИА неполная или временно не может быть применена в системе МЭШ."
                else -> {
                    val codeSuffix = if (!errorCode.isNullOrBlank()) "$errorCode, HTTP $httpCode" else "HTTP $httpCode"
                    "МЭШ отклонил авторизацию ($codeSuffix). Попробуйте очистить сессию браузера или нажать «Войти во встроенном окне», а также проверьте вход на school.mos.ru."
                }
            }
        }

        private const val INITIAL_ACCESS_TOKEN =
            "ZPw1bweVJlJAGrRzXRTjPpToF53DOWCr2c5hGSUJQZvuE9MtLEOuQXGSFAAmiT5NlAYyzTwUaWbsaXLg7s0Pvg"

        private const val SOFTWARE_STATEMENT =
            "eyJraWQiOiJkZWZhdWx0IiwidHlwIjoiSldUIiwiYmxpdHo6a2luZCI6IlNPRlRfU1RNIiwiYWxnIjoiUlMyNTYifQ.eyJncmFudF90eXBlcyI6WyJhdXRob3JpemF0aW9uX2NvZGUiLCJjbGllbnRfY3JlZGVudGlhbHMiLCJyZWZyZXNoX3Rva2VuIiwidXJuOmlldGY6cGFyYW1zOm9hdXRoOmdyYW50LXR5cGU6dG9rZW4tZXhjaGFuZ2UiXSwic2NvcGUiOiJiaXJ0aGRheSBibGl0el9jaGFuZ2VfcGFzc3dvcmQgYmxpdHpfcXJfYXV0aCBibGl0el91c2VyX3JpZ2h0cyBjb250YWN0cyBvcGVuaWQgcHJvZmlsZSBzbmlscyIsImp0aSI6ImZmZjkwZWQ1LTZiZGQtNDU3OC1hYTMyLTc3YzQ0NTIwY2YzNSIsInNvZnR3YXJlX2lkIjoiZG5ldm5pay1tZXMiLCJzb2Z0d2FyZV92ZXJzaW9uIjoiMyIsInJlc3BvbnNlX3R5cGVzIjpbImNvZGUiXSwiaWF0IjoxNzg1OTI1NTMwLCJpc3MiOiJodHRwczovL2xvZ2luLm1vcy5ydSIsInJlZGlyZWN0X3VyaXMiOlsiZG5ldm5pay1tZXM6LyJdLCJhdWQiOlsiZG5ldm5pay1tZXMiXX0.MdwxLwmvFsGHAYYrq7EVR-uiMy7w3-cVc4UXCi2dU1uQjSFucgvVju4hl_EXlFHKbj6WHn_RRIM9RTku2h7FXhr0SmEv1Dm47oDb3CPhtcipSjPdQ0xKLU1dymM_HTsAYHGtlwIFdUmsPnFE2BOHjQ6HOr6lzLJ0mk7WxRkZDqkYehxhhT2ZV3b9SplggJBP92UId6X1Ad2QpRLATiPEKqViRbd1coEpdD907jYOE0lMwJ8f2S5C2mAsUKdTZrqHR7rnPvm5LTlIN0yBd3d92jkUYmgHBSMwki8YQb7gb736iZv1XZf6eN2CQP1jNDsuQeggUaMx_jws1D7t1qRSJg"

        private const val INITIAL_ACCESS_TOKEN_PO =
            "0WiYJIAXFbFC7_Gf0FQKbP76zcSXiYEn1gZxwyymXUOYiQsk8E3BIlOf2f6tFKtcuh20MZ3Frh6Ik_E7IRNsGA"

        private const val SOFTWARE_STATEMENT_PO =
            "eyJ0eXAiOiJKV1QiLCJibGl0ejpraW5kIjoiU09GVF9TVE0iLCJhbGciOiJSUzI1NiJ9.eyJncmFudF90eXBlcyI6WyJhdXRob3JpemF0aW9uX2NvZGUiLCJjbGllbnRfY3JlZGVudGlhbHMiLCJyZWZyZXNoX3Rva2VuIl0sInNjb3BlIjoiYmlydGhkYXkgYmxpdHpfcXJfYXV0aCBjb250YWN0cyBvcGVuaWQgcHJvZmlsZSBzbmlscyIsImp0aSI6ImFhYTI1ZWU5LTM5YjAtNGExOC1hNGZjLTBlMjU4MjVhZGIwZCIsInNvZnR3YXJlX2lkIjoiZGlhcnktcG8iLCJzb2Z0d2FyZV92ZXJzaW9uIjoiMSIsInJlc3BvbnNlX3R5cGVzIjpbImNvZGUiXSwiaWF0IjoxNzIxMTI4MzU2LCJpc3MiOiJodHRwczovL2xvZ2luLm1vcy5ydSIsInJlZGlyZWN0X3VyaXMiOlsiZGlhcnktcG86LyJdLCJhdWQiOlsiZGlhcnktcG8iXX0.MjSC_9InwsAHJxPTELJyeAtgV0J_iC7JVGlYjjm-6DLokZRokyXR5hq1Bxf_e5RjeePbnYrxXpiqKZoPy0_-u-eolhUndJFakpoUy-rqE6QCia05Z5RLepvpiO2TGkNy8thUtbA0mf_IbFwIdjELbZLWEe5ipjT43TQOlI9Fh4zKBAQKxEP79pFy0Ljzqm67i17bO5QIUPw7aIE5n6D0ZoEHBMxa-nzYpuOE7eS0-rvlQvQ4vhHtSKvFBORW1XsPGCSupjcsKQtz0wMaIY-39ojK_NyqTN6lJs7F3TMQRZJGgTUGlzA9Az2opfsiifwIbS-luO-NEt83UPhwNE1Y1g"

        internal fun createEpermFallbackInterceptor(
            sessionManager: SessionManager? = null
        ): okhttp3.Interceptor = okhttp3.Interceptor { chain ->
            val request = chain.request()
            try {
                chain.proceed(request)
            } catch (e: IOException) {
                var cur: Throwable? = e
                var eperm = false
                while (cur != null) {
                    val m = cur.message.orEmpty()
                    if (m.contains("EPERM", ignoreCase = true) || m.contains("Operation not permitted", ignoreCase = true)) {
                        eperm = true
                        break
                    }
                    cur = cur.cause
                }
                if (!eperm) throw e
                val ctx = MeshApplication.appContext ?: throw e
                val sm = sessionManager ?: SessionManager(ctx)
                val preferNonVpn = !sm.bypassVpnForNetwork
                val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: throw e
                @Suppress("DEPRECATION")
                val altNet = cm.allNetworks.firstOrNull { net ->
                    val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        if (preferNonVpn) !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) else caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                } ?: throw e
                val fallback = OkHttpClient.Builder()
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .connectTimeout(25, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .writeTimeout(25, TimeUnit.SECONDS)
                    .socketFactory(altNet.socketFactory)
                    .dns(object : Dns {
                        override fun lookup(hostname: String): List<InetAddress> =
                            altNet.getAllByName(hostname).toList()
                    })
                    .build()
                fallback.newCall(request).execute()
            }
        }
    }

    private data class RegisterRequest(
        @SerializedName("software_id") val softwareId: String,
        @SerializedName("device_type") val deviceType: String,
        @SerializedName("software_statement") val softwareStatement: String
    )

    private data class RegisterResponse(
        @SerializedName("client_id") val clientId: String,
        @SerializedName("client_secret") val clientSecret: String,
        @SerializedName("registration_client_uri") val registrationClientUri: String?,
        @SerializedName("registration_access_token") val registrationAccessToken: String?
    )

    private data class MosTokenResponse(
        @SerializedName("access_token") val accessToken: String,
        @SerializedName("refresh_token") val refreshToken: String?,
        @SerializedName("expires_in") val expiresIn: Long?
    )

    private data class MeshAuthRequest(
        @SerializedName("user_authentication_for_mobile_request") val payload: MeshAuthPayload
    )

    private data class MeshAuthPayload(
        @SerializedName("mos_access_token") val mosAccessToken: String
    )

    private fun parseMeshAuthJson(json: String): Triple<String?, String?, String?> {
        return try {
            val root = com.google.gson.JsonParser.parseString(json).asJsonObject
            val nested = root.getAsJsonObject("user_authentication_for_mobile_response")
            val target = nested ?: root
            val token = target.get("mesh_access_token")?.takeIf { !it.isJsonNull }?.asString
                ?: target.get("token")?.takeIf { !it.isJsonNull }?.asString
                ?: target.get("access_token")?.takeIf { !it.isJsonNull }?.asString
            val refresh = target.get("mesh_refresh_token")?.takeIf { !it.isJsonNull }?.asString
                ?: target.get("refreshToken")?.takeIf { !it.isJsonNull }?.asString
                ?: target.get("refresh_token")?.takeIf { !it.isJsonNull }?.asString
            val profileId = target.get("profile_id")?.takeIf { !it.isJsonNull }?.asString
                ?: root.get("profile_id")?.takeIf { !it.isJsonNull }?.asString
            Triple(token, refresh, profileId)
        } catch (_: Exception) {
            Triple(null, null, null)
        }
    }

    private fun resolveDeviceType(): String {
        val swDp = MeshApplication.appContext?.resources?.configuration?.smallestScreenWidthDp ?: 0
        return if (swDp >= 600) "android_tab" else "android_phone"
    }

    private fun isMosClientValid(authUrl: String): Boolean {
        val probe = Request.Builder()
            .url(authUrl)
            .get()
            .build()
        return try {
            executeCall(probe).use { resp ->
                val contentType = resp.header("Content-Type").orEmpty()
                val shouldInspectBody = resp.code in listOf(400, 401, 403) ||
                    (resp.code == 200 && contentType.contains("json", ignoreCase = true))
                val body = if (shouldInspectBody) {
                    runCatching { resp.peekBody(2048).string() }.getOrDefault("")
                } else {
                    ""
                }
                val location = resp.header("Location").orEmpty()
                val rejected = body.contains("invalid_client", ignoreCase = true) ||
                    body.contains("unauthorized_client", ignoreCase = true) ||
                    body.contains("Unknown client", ignoreCase = true) ||
                    body.contains("Неизвестный клиент", ignoreCase = true) ||
                    location.contains("invalid_client", ignoreCase = true)
                !rejected
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun isEpermError(t: Throwable): Boolean {
        var cur: Throwable? = t
        while (cur != null) {
            val msg = cur.message.orEmpty()
            if (msg.contains("EPERM", ignoreCase = true) ||
                msg.contains("Operation not permitted", ignoreCase = true)
            ) {
                return true
            }
            cur = cur.cause
        }
        return false
    }

    private fun findFallbackNetwork(preferNonVpn: Boolean): Network? {
        val ctx = MeshApplication.appContext ?: return null
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return null
        @Suppress("DEPRECATION")
        val nets = cm.allNetworks
        return nets.firstOrNull { net ->
            val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            hasInternet && if (preferNonVpn) !isVpn else isVpn
        }
    }

    /**
     * Executes an OkHttp request with automatic network fallback if VPN/firewall triggers EPERM.
     */
    private fun executeCall(request: Request): Response {
        return try {
            okHttpClient.newCall(request).execute()
        } catch (e: IOException) {
            if (hasInjectedClient || !isEpermError(e)) {
                throw e
            }
            val preferNonVpn = !sessionManager.bypassVpnForNetwork
            RegionDiagnosticsLog.log(
                "OAUTH_NET",
                "EPERM on ${request.url.host}${request.url.encodedPath}, bypassVpn=${sessionManager.bypassVpnForNetwork}, trying fallback(nonVpn=$preferNonVpn)"
            )
            val altNetwork = findFallbackNetwork(preferNonVpn)
            if (altNetwork == null) {
                RegionDiagnosticsLog.log("OAUTH_NET", "No fallback network available after EPERM")
                throw IOException(
                    "Сетевой сокет заблокирован системой (EPERM). Если включён VPN или «Блокировать подключения без VPN», переключите «Обход VPN» в Настройках или добавьте приложение в исключения VPN.",
                    e
                )
            }
            try {
                val fallbackClient = okHttpClient.newBuilder()
                    .socketFactory(altNetwork.socketFactory)
                    .dns(object : Dns {
                        override fun lookup(hostname: String): List<InetAddress> {
                            return altNetwork.getAllByName(hostname).toList()
                        }
                    })
                    .build()
                fallbackClient.newCall(request).execute()
            } catch (fallbackErr: IOException) {
                RegionDiagnosticsLog.log(
                    "OAUTH_NET",
                    "Fallback network also failed: ${fallbackErr.javaClass.simpleName}: ${fallbackErr.message}"
                )
                if (isEpermError(fallbackErr)) {
                    throw IOException(
                        "Сетевой сокет заблокирован системой (EPERM). Отключите режим «Блокировать подключения без VPN» или добавьте приложение в исключения VPN.",
                        fallbackErr
                    )
                }
                throw fallbackErr
            }
        }
    }

    private fun clearClientCredentials(isCollege: Boolean) {
        if (isCollege) {
            sessionManager.oauthClientIdPo = null
            sessionManager.oauthClientSecretPo = null
            sessionManager.oauthClientRegisteredAtPo = 0L
            sessionManager.oauthClientDeviceTypePo = null
        } else {
            sessionManager.oauthClientId = null
            sessionManager.oauthClientSecret = null
            sessionManager.oauthClientRegisteredAt = 0L
            sessionManager.oauthClientDeviceType = null
        }
    }

    suspend fun getOrRegisterClient(
        isCollege: Boolean = sessionManager.getActiveRegion().isCollege,
        checkTtl: Boolean = false,
        forceReRegister: Boolean = false
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        registerMutex.withLock {
            val currentDeviceType = resolveDeviceType()
            val existingClientId = if (isCollege) sessionManager.oauthClientIdPo else sessionManager.oauthClientId
            val existingClientSecret = if (isCollege) sessionManager.oauthClientSecretPo else sessionManager.oauthClientSecret
            val registeredAt = if (isCollege) sessionManager.oauthClientRegisteredAtPo else sessionManager.oauthClientRegisteredAt
            val registeredDeviceType = if (isCollege) sessionManager.oauthClientDeviceTypePo else sessionManager.oauthClientDeviceType

            val isStaleDeviceType = registeredDeviceType != currentDeviceType
            val isExpiredForFreshLogin = checkTtl &&
                !sessionManager.isLoggedIn &&
                sessionManager.mosRefreshToken.isNullOrBlank() &&
                registeredAt > 0L &&
                (System.currentTimeMillis() - registeredAt) >= LEGAL_AUTH_REGISTRATION_PERIOD_MS

            if (!forceReRegister &&
                !existingClientId.isNullOrBlank() &&
                !existingClientSecret.isNullOrBlank() &&
                !(checkTtl && isStaleDeviceType) &&
                !isExpiredForFreshLogin
            ) {
                return@withLock Pair(existingClientId, existingClientSecret)
            }

            val regBody = RegisterRequest(
                softwareId = if (isCollege) "diary-po" else "dnevnik-mes",
                deviceType = currentDeviceType,
                softwareStatement = if (isCollege) SOFTWARE_STATEMENT_PO else SOFTWARE_STATEMENT
            )
            val initToken = if (isCollege) INITIAL_ACCESS_TOKEN_PO else INITIAL_ACCESS_TOKEN
            val jsonBody = gson.toJson(regBody).toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(REGISTER_ENDPOINT)
                .post(jsonBody)
                .addHeader("Authorization", "Bearer $initToken")
                .addHeader("Content-Type", "application/json")
                .build()

            executeCall(request).use { response ->
                val respBody = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    RegionDiagnosticsLog.log(
                        "OAUTH_REG",
                        "register (po=$isCollege, dev=$currentDeviceType) -> HTTP ${response.code} ${respBody.take(160)}"
                    )
                    throw IllegalStateException("Ошибка регистрации клиента OAuth: HTTP ${response.code} $respBody")
                }
                if (respBody.isBlank()) {
                    throw IllegalStateException("Пустой ответ от сервера регистрации")
                }
                val parsed = gson.fromJson(respBody, RegisterResponse::class.java)
                val now = System.currentTimeMillis()
                if (isCollege) {
                    sessionManager.oauthClientIdPo = parsed.clientId
                    sessionManager.oauthClientSecretPo = parsed.clientSecret
                    sessionManager.oauthClientRegisteredAtPo = now
                    sessionManager.oauthClientDeviceTypePo = currentDeviceType
                } else {
                    sessionManager.oauthClientId = parsed.clientId
                    sessionManager.oauthClientSecret = parsed.clientSecret
                    sessionManager.oauthClientRegisteredAt = now
                    sessionManager.oauthClientDeviceType = currentDeviceType
                }

                Pair(parsed.clientId, parsed.clientSecret)
            }
        }
    }

    suspend fun buildAuthUrl(useEsia: Boolean = true): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val region = sessionManager.getActiveRegion()
            val state = UUID.randomUUID().toString()
            sessionManager.oauthState = state

            val authUrl = if (region.usesMosRuOAuth) {
                val isCollege = region.isCollege
                var (clientId, _) = getOrRegisterClient(isCollege, checkTtl = true)
                val codeVerifier = generateCodeVerifier()
                val codeChallenge = generateCodeChallenge(codeVerifier)
                sessionManager.oauthCodeVerifier = codeVerifier

                var urlString = buildMosOAuthUrlString(
                    isCollege = isCollege,
                    clientId = clientId,
                    state = state,
                    codeChallenge = codeChallenge
                )
                if (!isMosClientValid(urlString)) {
                    RegionDiagnosticsLog.log("OAUTH_URL", "Cached client_id rejected by login.mos.ru, re-registering (po=$isCollege)")
                    clearClientCredentials(isCollege)
                    clientId = getOrRegisterClient(isCollege, forceReRegister = true).first
                    urlString = buildMosOAuthUrlString(
                        isCollege = isCollege,
                        clientId = clientId,
                        state = state,
                        codeChallenge = codeChallenge
                    )
                }
                Uri.parse(urlString)
            } else {
                val authType = if (useEsia) "esia" else "kauth"
                val baseUrl = region.authBaseUrl.trimEnd('/')
                val scheme = region.deeplinkScheme.takeIf { it.isNotBlank() } ?: "dnevnik-mes"
                Uri.parse("$baseUrl/v3/auth/$authType/login").buildUpon()
                    .appendQueryParameter("redirect_url", "$scheme://authRegionRedirect")
                    .appendQueryParameter("state", state)
                    .build()
            }
            Result.success(authUrl)
        } catch (e: Exception) {
            RegionDiagnosticsLog.log("OAUTH_URL", "buildAuthUrl failed: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun startAuthFlow(context: Context, useEsia: Boolean = true): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            val authUrl = buildAuthUrl(useEsia).getOrElse { return@withContext Result.failure(it) }

            try {
                val customTabsIntent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                // Отдельный task нужен, чтобы на Xiaomi (MIUI/HyperOS) ResolverActivity
                // не терял первый deep link при возврате в singleTask MainActivity
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                customTabsIntent.launchUrl(context, authUrl)
            } catch (_: Exception) {
                // Fallback to standard browser Intent
                val browserIntent = Intent(Intent.ACTION_VIEW, authUrl).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(browserIntent)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun handleAuthRedirect(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        try {
            val code = uri.getQueryParameter("code")
                ?: run {
                    RegionDiagnosticsLog.log("OAUTH_REDIRECT", "Missing 'code' param on redirect: ${uri.scheme}://${uri.host}")
                    return@withContext Result.failure(IllegalArgumentException("Параметр 'code' отсутствует в ссылке возврата"))
                }
            val state = uri.getQueryParameter("state")
            val savedState = sessionManager.oauthState
            val region = sessionManager.getActiveRegion()
            val isRegionalRedirect = uri.host == "authRegionRedirect" ||
                uri.host == "oauth2redirect-region" ||
                !region.usesMosRuOAuth

            val stateMismatch = isRedirectStateMismatch(isRegionalRedirect, savedState, state)
            if (stateMismatch) {
                RegionDiagnosticsLog.log(
                    "OAUTH_REDIRECT",
                    "State mismatch or missing (regional=$isRegionalRedirect, saved=${!savedState.isNullOrBlank()}, returned=${!state.isNullOrBlank()})"
                )
                return@withContext Result.failure(IllegalStateException("Несовпадение или отсутствие параметра state (CSRF защита)"))
            }
            sessionManager.oauthState = null

            if (isRegionalRedirect) {
                val effectiveState = state?.takeIf { it.isNotBlank() } ?: savedState!!
                val tokenUrl = Uri.parse("${region.apiSchoolUrl.trimEnd('/')}/v3/auth/token").buildUpon()
                    .appendQueryParameter("code", code)
                    .appendQueryParameter("state", effectiveState)
                    .build()
                    .toString()

                val req = Request.Builder()
                    .url(tokenUrl)
                    .get()
                    .build()

                executeCall(req).use { resp ->
                    val respBody = resp.body?.string() ?: ""
                    if (!resp.isSuccessful) {
                        RegionDiagnosticsLog.log("OAUTH_REGION", "v3/auth/token -> HTTP ${resp.code} ${respBody.take(160)}")
                        return@withContext Result.failure(IllegalStateException("Ошибка авторизации региона (${region.shortName}): HTTP ${resp.code} $respBody"))
                    }

                    val (meshToken, meshRefreshToken, meshProfileId) = parseMeshAuthJson(respBody)
                    if (meshToken.isNullOrBlank()) {
                        RegionDiagnosticsLog.log("OAUTH_REGION", "v3/auth/token missing token: ${respBody.take(160)}")
                        return@withContext Result.failure(IllegalStateException("Сервер региона не вернул токен: $respBody"))
                    }

                    resetGlobalRefreshState()
                    sessionManager.clearSessionIdentity(clearProfileId = true)
                    sessionManager.authToken = meshToken
                    if (!meshRefreshToken.isNullOrBlank()) {
                        sessionManager.meshRefreshToken = meshRefreshToken
                    }
                    syncAupdCookieIfPresent(sessionManager, meshToken)
                    if (!meshProfileId.isNullOrBlank()) {
                        sessionManager.profileId = meshProfileId
                    }
                    return@withContext Result.success(meshToken)
                }
            }

            val codeVerifier = sessionManager.oauthCodeVerifier
                ?: run {
                    RegionDiagnosticsLog.log("OAUTH_TE", "Missing code_verifier in session")
                    return@withContext Result.failure(IllegalStateException("Параметр code_verifier отсутствует в сессии"))
                }

            val isCollege = uri.scheme == "diary-po" || region.isCollege
            val effectiveRedirectUri = if (uri.scheme == "diary-po" || region.isCollege) REDIRECT_URI_PO else REDIRECT_URI

            // 1. Обмен кода авторизации на токен mos.ru (с перерегистрацией при invalid_client)
            var mosTokenJson = ""
            var teSuccess = false
            for (attempt in 0..1) {
                val (clientId, clientSecret) = getOrRegisterClient(isCollege, forceReRegister = attempt > 0)
                val basicCredentials = Base64.encodeToString("$clientId:$clientSecret".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                val tokenRequestBody = FormBody.Builder()
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", effectiveRedirectUri)
                    .add("code_verifier", codeVerifier)
                    .build()

                val tokenRequest = Request.Builder()
                    .url(TOKEN_ENDPOINT)
                    .post(tokenRequestBody)
                    .addHeader("Authorization", "Basic $basicCredentials")
                    .addHeader("Content-Type", "application/x-www-form-urlencoded")
                    .build()

                executeCall(tokenRequest).use { tokenResponse ->
                    mosTokenJson = tokenResponse.body?.string() ?: ""
                    if (tokenResponse.isSuccessful && !mosTokenJson.contains("\"invalid_client\"", ignoreCase = true)) {
                        teSuccess = true
                    } else {
                        RegionDiagnosticsLog.log(
                            "OAUTH_TE",
                            "oauth/te (po=$isCollege, attempt=$attempt) -> HTTP ${tokenResponse.code} ${mosTokenJson.take(160)}"
                        )
                        val isClientRejected = (tokenResponse.code in listOf(200, 400, 401)) && (
                            mosTokenJson.contains("invalid_client", ignoreCase = true) ||
                                mosTokenJson.contains("unauthorized_client", ignoreCase = true) ||
                                mosTokenJson.contains("Unknown client", ignoreCase = true)
                            )
                        if (isClientRejected && attempt == 0) {
                            clearClientCredentials(isCollege)
                        } else {
                            return@withContext Result.failure(
                                IllegalStateException("Ошибка обмена кода mos.ru: HTTP ${tokenResponse.code} $mosTokenJson")
                            )
                        }
                    }
                }
                if (teSuccess) break
            }

            val mosTokens = gson.fromJson(mosTokenJson, MosTokenResponse::class.java)
            sessionManager.mosAccessToken = mosTokens.accessToken
            sessionManager.mosRefreshToken = mosTokens.refreshToken

            // 2. Обмен токена mos.ru на JWT токен МЭШ (АУПД)
            val meshRequestBody = MeshAuthRequest(
                payload = MeshAuthPayload(mosAccessToken = mosTokens.accessToken)
            )
            val meshJsonBody = gson.toJson(meshRequestBody).toRequestBody("application/json".toMediaType())
            val meshRequest = Request.Builder()
                .url(MESH_AUTH_ENDPOINT)
                .post(meshJsonBody)
                .addHeader("Content-Type", "application/json")
                .build()

            executeCall(meshRequest).use { meshResponse ->
                val meshRespJson = meshResponse.body?.string() ?: ""
                if (!meshResponse.isSuccessful) {
                    RegionDiagnosticsLog.log(
                        "OAUTH_MESH",
                        "v3/auth/sudir/auth (po=$isCollege) -> HTTP ${meshResponse.code} ${meshRespJson.take(160)}"
                    )
                    val friendlyMsg = if (meshResponse.code in 400..499) {
                        mapAupdErrorMessage(meshResponse.code, meshRespJson)
                    } else {
                        "Сервер МЭШ временно недоступен (HTTP ${meshResponse.code}). Попробуйте позже."
                    }
                    return@withContext Result.failure(IllegalStateException(friendlyMsg))
                }

                val (meshToken, meshRefreshToken, meshProfileId) = parseMeshAuthJson(meshRespJson)
                if (meshToken.isNullOrBlank()) {
                    RegionDiagnosticsLog.log("OAUTH_MESH", "v3/auth/sudir/auth missing mesh token: ${meshRespJson.take(160)}")
                    return@withContext Result.failure(IllegalStateException("Сервер не вернул токен МЭШ: $meshRespJson"))
                }

                resetGlobalRefreshState()
                sessionManager.clearSessionIdentity(clearProfileId = true)
                sessionManager.oauthClientScopeIsCollege = isCollege
                sessionManager.authToken = meshToken
                if (!meshRefreshToken.isNullOrBlank()) {
                    sessionManager.meshRefreshToken = meshRefreshToken
                }
                syncAupdCookieIfPresent(sessionManager, meshToken)
                if (!meshProfileId.isNullOrBlank()) {
                    sessionManager.profileId = meshProfileId
                }
                RegionDiagnosticsLog.log(
                    "OAUTH_OK",
                    "login success (po=$isCollege, ${ru.mesh.expressive.data.local.TokenUtils.describeJwtForDiagnostics(meshToken)})"
                )

                Result.success(meshToken)
            }
        } catch (e: Exception) {
            RegionDiagnosticsLog.log("OAUTH_ERR", "handleAuthRedirect failed: ${e.javaClass.simpleName}: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun refreshTokens(
        failedToken: String? = null,
        force: Boolean = false
    ): Result<String> = withContext(Dispatchers.IO) {
        globalRefreshMutex.withLock {
            try {
                val currentRaw = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(sessionManager.authToken)
                val failedRaw = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(failedToken)
                if (!force && currentRaw.length > 20 && !ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(currentRaw)) {
                    val rotatedByPeer = failedRaw.isNotEmpty() && currentRaw != failedRaw
                    val refreshedRecently = lastGlobalRefreshedToken == currentRaw &&
                        (failedRaw.isEmpty() || failedRaw != currentRaw) &&
                        (System.currentTimeMillis() - lastGlobalRefreshSuccessMs) < RECENT_REFRESH_DEDUP_WINDOW_MS
                    if (rotatedByPeer || refreshedRecently) {
                        return@withLock Result.success(currentRaw)
                    }
                }

                val region = sessionManager.getActiveRegion()
                val refreshUrl = "${region.apiSchoolUrl.trimEnd('/')}/v3/token/refresh"
                var lastIoError: IOException? = null

                // Попытка 1: Рефреш токена МЭШ / Моя школа напрямую по refresh_token
                val meshRefresh = sessionManager.meshRefreshToken
                if (!meshRefresh.isNullOrBlank()) {
                    val formBody = FormBody.Builder()
                        .add("refresh_token", meshRefresh)
                        .build()
                    val request = Request.Builder()
                        .url(refreshUrl)
                        .post(formBody)
                        .addHeader("Content-Type", "application/x-www-form-urlencoded")
                        .build()

                    try {
                        executeCall(request).use { response ->
                            val body = response.body?.string() ?: ""
                            if (response.isSuccessful) {
                                val (parsedToken, parsedRefresh, _) = parseMeshAuthJson(body)
                                if (!parsedToken.isNullOrBlank()) {
                                    val clean = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(parsedToken)
                                    sessionManager.authToken = clean
                                    if (!parsedRefresh.isNullOrBlank()) {
                                        sessionManager.meshRefreshToken = parsedRefresh
                                    }
                                    syncAupdCookieIfPresent(sessionManager, clean)
                                    lastGlobalRefreshSuccessMs = System.currentTimeMillis()
                                    lastGlobalRefreshedToken = clean
                                    return@withLock Result.success(clean)
                                }
                            } else {
                                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                    "TOKEN_REFRESH",
                                    "v3/token/refresh -> HTTP ${response.code} ${body.take(160)}"
                                )
                                if (shouldInvalidateMeshRefreshToken(response.code, body)) {
                                    // Не повторяем запросы с отозванным или протухшим refresh_token
                                    sessionManager.meshRefreshToken = null
                                }
                            }
                        }
                    } catch (ioe: IOException) {
                        lastIoError = ioe
                        ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                            "TOKEN_REFRESH",
                            "v3/token/refresh IO error: ${ioe.javaClass.simpleName}: ${ioe.message}"
                        )
                    }
                }

                // Попытка 2: Рефреш токена mos.ru через refresh_token (только для контуров с СУДИР mos.ru)
                val mosRefresh = sessionManager.mosRefreshToken
                if (region.usesMosRuOAuth && !mosRefresh.isNullOrBlank()) {
                    val clientOrder = listOf(
                        sessionManager.oauthClientScopeIsCollege,
                        !sessionManager.oauthClientScopeIsCollege
                    ).distinct()
                    var clearedByAuthRejection = false
                    for (clientIsCollege in clientOrder) {
                        val (clientId, clientSecret) = getOrRegisterClient(clientIsCollege)
                        val basicCredentials = Base64.encodeToString("$clientId:$clientSecret".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                        val tokenRequestBody = FormBody.Builder()
                            .add("grant_type", "refresh_token")
                            .add("refresh_token", mosRefresh)
                            .build()

                        val tokenRequest = Request.Builder()
                            .url(TOKEN_ENDPOINT)
                            .post(tokenRequestBody)
                            .addHeader("Authorization", "Basic $basicCredentials")
                            .addHeader("Content-Type", "application/x-www-form-urlencoded")
                            .build()

                        var shouldTryOtherClient = false
                        executeCall(tokenRequest).use { tokenResponse ->
                            val mosTokenJson = tokenResponse.body?.string() ?: ""
                            if (tokenResponse.isSuccessful) {
                                val mosTokens = gson.fromJson(mosTokenJson, MosTokenResponse::class.java)
                                sessionManager.oauthClientScopeIsCollege = clientIsCollege
                                sessionManager.mosAccessToken = mosTokens.accessToken
                                if (!mosTokens.refreshToken.isNullOrBlank()) {
                                    sessionManager.mosRefreshToken = mosTokens.refreshToken
                                }

                                // Обмен обновленного токена mos.ru на токен МЭШ
                                val meshRequestBody = MeshAuthRequest(
                                    payload = MeshAuthPayload(mosAccessToken = mosTokens.accessToken)
                                )
                                val meshJsonBody = gson.toJson(meshRequestBody).toRequestBody("application/json".toMediaType())
                                val meshAuthUrl = "${region.authBaseUrl.ifBlank { "https://school.mos.ru" }.trimEnd('/')}/v3/auth/sudir/auth"
                                val meshRequest = Request.Builder()
                                    .url(meshAuthUrl)
                                    .post(meshJsonBody)
                                    .addHeader("Content-Type", "application/json")
                                    .build()

                                executeCall(meshRequest).use { meshResponse ->
                                    val meshRespJson = meshResponse.body?.string() ?: ""
                                    if (meshResponse.isSuccessful) {
                                        val (meshToken, meshRefreshToken, _) = parseMeshAuthJson(meshRespJson)
                                        if (!meshToken.isNullOrBlank()) {
                                            val clean = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(meshToken)
                                            sessionManager.authToken = clean
                                            if (!meshRefreshToken.isNullOrBlank()) {
                                                sessionManager.meshRefreshToken = meshRefreshToken
                                            }
                                            syncAupdCookieIfPresent(sessionManager, clean)
                                            lastGlobalRefreshSuccessMs = System.currentTimeMillis()
                                            lastGlobalRefreshedToken = clean
                                            return@withLock Result.success(clean)
                                        }
                                    } else {
                                        ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                            "TOKEN_REFRESH",
                                            "v3/auth/sudir/auth -> HTTP ${meshResponse.code} ${meshRespJson.take(160)}"
                                        )
                                    }
                                }
                            } else {
                                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                                    "TOKEN_REFRESH",
                                    "oauth/te (po=$clientIsCollege) -> HTTP ${tokenResponse.code} ${mosTokenJson.take(160)}"
                                )
                                if (mosTokenJson.contains("invalid_client", ignoreCase = true) ||
                                    mosTokenJson.contains("unauthorized_client", ignoreCase = true)
                                ) {
                                    if (clientIsCollege) {
                                        sessionManager.oauthClientIdPo = null
                                        sessionManager.oauthClientSecretPo = null
                                    } else {
                                        sessionManager.oauthClientId = null
                                        sessionManager.oauthClientSecret = null
                                    }
                                    shouldTryOtherClient = true
                                } else if (tokenResponse.code == 400 && mosTokenJson.contains("invalid_grant", ignoreCase = true)) {
                                    shouldTryOtherClient = true
                                    clearedByAuthRejection = true
                                } else if (tokenResponse.code == 400 || tokenResponse.code == 401 || tokenResponse.code == 403) {
                                    sessionManager.mosRefreshToken = null
                                    clearedByAuthRejection = true
                                }
                            }
                        }
                        if (!shouldTryOtherClient) break
                    }
                    if (clearedByAuthRejection) {
                        // Не спамим СУДИР повторно невалидным grant
                        sessionManager.mosRefreshToken = null
                    }
                }

                if (lastIoError != null) {
                    return@withLock Result.failure(lastIoError)
                }
                Result.failure(IllegalStateException("Не удалось обновить токен в фоне"))
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(hash, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
