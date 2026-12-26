package ru.mesh.expressive.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.mesh.expressive.data.local.SessionManager
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

class GosuslugiAuthManager(
    private val sessionManager: SessionManager,
    private val okHttpClient: OkHttpClient = OkHttpClient()
) {
    private val gson = Gson()

    companion object {
        private val globalRefreshMutex = Mutex()
        const val CLIENT_ID = "PGU"
        const val REDIRECT_URI = "gosuslugi-school://delegatedauth"
        const val TOKEN_REDIRECT_URI = "https://www.gosuslugi.ru/tut-nichego-net"
        const val SCOPE = "http://esia.gosuslugi.ru/usr_inf?mode=w http://esia.gosuslugi.ru/usr_sec?mode=w"
        const val SIGN_ENDPOINT = "https://www.gosuslugi.ru/auth-provider/mobile/sign"
        const val AUTHORIZE_ENDPOINT = "https://esia.gosuslugi.ru/aas/oauth2/fc"
        const val TOKEN_ENDPOINT = "https://esia.gosuslugi.ru/aas/oauth2/te"
        const val SAVE_TOKEN_ENDPOINT = "https://www.gosuslugi.ru/auth-provider/mobile/saveToken"
        const val CREATE_SESSION_ENDPOINT = "https://www.gosuslugi.ru/auth-provider/mobile/v2/createSession"
        const val USER_AGENT = "mp_gosuslugi_android_school/5.3.0.486"

        private const val VERIFIER_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
        private const val VERIFIER_LENGTH = 43
    }

    private data class SignRequest(
        @SerializedName("scope") val scope: String,
        @SerializedName("client_id") val clientId: String
    )

    private data class SignResponse(
        @SerializedName("secret") val secret: String,
        @SerializedName("time") val time: String,
        @SerializedName("stateMarker") val stateMarker: String
    )

    private data class EntTokenPersistent(
        @SerializedName("device_id") val deviceId: String
    )

    private data class EntTokenPayload(
        @SerializedName("persistent") val persistent: EntTokenPersistent,
        @SerializedName("rnd_id") val rndId: String,
        @SerializedName("app_name") val appName: String = "MP_SCHOOL",
        @SerializedName("phone_model") val phoneModel: String,
        @SerializedName("os_type") val osType: String,
        @SerializedName("os_version") val osVersion: String
    )

    private data class EsiaTokenResponse(
        @SerializedName("access_token") val accessToken: String,
        @SerializedName("refresh_token") val refreshToken: String?,
        @SerializedName("expires_in") val expiresIn: Long?,
        @SerializedName("oid") val oid: String?
    )

    private data class SaveTokensRequest(
        @SerializedName("id") val id: String,
        @SerializedName("userId") val userId: String,
        @SerializedName("name") val name: String,
        @SerializedName("expires") val expires: Long,
        @SerializedName("accessToken") val accessToken: String,
        @SerializedName("type") val type: String,
        @SerializedName("refreshToken") val refreshToken: String,
        @SerializedName("entToken") val entToken: String
    )

    private data class CreateSessionRequest(
        @SerializedName("userId") val userId: String,
        @SerializedName("accessToken") val accessToken: String,
        @SerializedName("entToken") val entToken: String,
        @SerializedName("id") val id: String,
        @SerializedName("name") val name: String,
        @SerializedName("type") val type: String
    )

    private data class EpguSessionResponse(
        @SerializedName("sessionId") val sessionId: String?,
        @SerializedName("accessToken") val accessToken: String?
    )

    suspend fun buildAuthUrl(): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val deviceId = sessionManager.epguDeviceId?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also { sessionManager.epguDeviceId = it }

            val entToken = buildEntToken(deviceId)
            sessionManager.epguEntToken = entToken

            // Регистрация instanceId/entToken в ЕСИА (как authTrmPing в официальном клиенте)
            try {
                val pingReq = Request.Builder()
                    .url("https://esia.gosuslugi.ru/esia-rs/api/public/v1/trm/ping?deviceId=${Uri.encode(entToken)}")
                    .get()
                    .addHeader("User-Agent", USER_AGENT)
                    .build()
                okHttpClient.newCall(pingReq).execute().close()
            } catch (_: Exception) {}

            val signBody = gson.toJson(SignRequest(scope = SCOPE, clientId = CLIENT_ID))
                .toRequestBody("application/json".toMediaType())
            val signRequest = Request.Builder()
                .url(SIGN_ENDPOINT)
                .post(signBody)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/json")
                .build()

            val signResponse = okHttpClient.newCall(signRequest).execute()
            if (!signResponse.isSuccessful) {
                val errBody = signResponse.body?.string() ?: ""
                return@withContext Result.failure(
                    IllegalStateException("Ошибка pre-auth sign Госуслуг: HTTP ${signResponse.code} $errBody")
                )
            }

            val signJson = signResponse.body?.string()
                ?: return@withContext Result.failure(IllegalStateException("Пустой ответ pre-auth sign Госуслуг"))
            val signData = gson.fromJson(signJson, SignResponse::class.java)

            sessionManager.epguClientSecret = signData.secret
            sessionManager.epguTimeMarker = signData.time
            sessionManager.oauthState = signData.stateMarker

            val codeVerifier = generateCodeVerifier()
            val codeChallenge = generateCodeChallenge(codeVerifier)
            sessionManager.oauthCodeVerifier = codeVerifier

            val encodedTimestamp = signData.time.replace("+", "%2B").replace(" ", "+")
            val rawScope = "http://esia.gosuslugi.ru/usr_inf?mode=w%20http://esia.gosuslugi.ru/usr_sec?mode=w"
            val encodedRedirect = Uri.encode(REDIRECT_URI)
            val encodedInstanceId = Uri.encode(entToken)
            // Как в com.esiasdk.android.domain.b.a (EXTRA_PERMISSIONS не передаётся): без access_type и permissions.
            val authUriString = "$AUTHORIZE_ENDPOINT?" +
                "client_id=$CLIENT_ID" +
                "&client_secret=${Uri.encode(signData.secret)}" +
                "&redirect_uri=$encodedRedirect" +
                "&scope=$rawScope" +
                "&response_type=fat_code" +
                "&state=${Uri.encode(signData.stateMarker)}" +
                "&timestamp=$encodedTimestamp" +
                "&code_challenge=${Uri.encode(codeChallenge)}" +
                "&code_challenge_method=S256" +
                "&instanceId=$encodedInstanceId"

            Result.success(Uri.parse(authUriString))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun startAuthFlow(context: Context): Result<Unit> = withContext(Dispatchers.Main) {
        try {
            val authUrl = buildAuthUrl().getOrElse { return@withContext Result.failure(it) }
            try {
                val customTabsIntent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                // Отдельный task предотвращает потерю первого deep link в MIUI/HyperOS Resolver
                customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                customTabsIntent.launchUrl(context, authUrl)
            } catch (_: Exception) {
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
            val callbackError = uri.getQueryParameter("error")
            if (!callbackError.isNullOrBlank()) {
                val desc = uri.getQueryParameter("error_description") ?: callbackError
                return@withContext Result.failure(
                    IllegalStateException("Ошибка ЕСИА: $callbackError ($desc)")
                )
            }

            val fatCode = uri.getQueryParameter("fat_code")
                ?: uri.getQueryParameter("code")
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Параметр 'fat_code' отсутствует в ссылке возврата: $uri")
                )

            val state = uri.getQueryParameter("state")
            val savedState = sessionManager.oauthState
            if (savedState.isNullOrBlank() || state.isNullOrBlank() || savedState != state) {
                return@withContext Result.failure(
                    IllegalStateException("Несовпадение или отсутствие параметра state (CSRF защита)")
                )
            }

            val effectiveState = state
            val codeVerifier = sessionManager.oauthCodeVerifier
                ?: return@withContext Result.failure(IllegalStateException("Параметр code_verifier отсутствует в сессии"))
            val clientSecret = sessionManager.epguClientSecret
                ?: return@withContext Result.failure(IllegalStateException("Параметр client_secret отсутствует в сессии"))
            val timeMarker = sessionManager.epguTimeMarker
                ?: return@withContext Result.failure(IllegalStateException("Параметр timestamp отсутствует в сессии"))
            val deviceId = sessionManager.epguDeviceId?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also { sessionManager.epguDeviceId = it }
            val entToken = sessionManager.epguEntToken?.takeIf { it.isNotBlank() }
                ?: buildEntToken(deviceId).also { sessionManager.epguEntToken = it }

            val vendor = "Android"

            // Шаг А: обмен fat_code на токены ЕСИА
            val tokenForm = FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("client_secret", clientSecret)
                .add("scope", SCOPE)
                .add("state", effectiveState)
                .add("timestamp", timeMarker)
                .add("instanceId", entToken)
                .add("redirect_uri", TOKEN_REDIRECT_URI)
                .add("fat_code", fatCode)
                .add("grant_type", "fat_code")
                .add("token_type", "Bearer")
                .add("terminal_name", Build.MODEL.ifBlank { "Android" })
                .add("terminal_type", vendor)
                .add("code_verifier", codeVerifier)
                .build()

            val tokenRequest = Request.Builder()
                .url(TOKEN_ENDPOINT)
                .post(tokenForm)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/x-www-form-urlencoded")
                .build()

            val tokenResponse = okHttpClient.newCall(tokenRequest).execute()
            if (!tokenResponse.isSuccessful) {
                val errBody = tokenResponse.body?.string() ?: ""
                return@withContext Result.failure(
                    IllegalStateException("Ошибка обмена fat_code ЕСИА: HTTP ${tokenResponse.code} $errBody")
                )
            }

            val tokenJson = tokenResponse.body?.string() ?: ""
            val esiaTokens = gson.fromJson(tokenJson, EsiaTokenResponse::class.java)
            val oid = esiaTokens.oid?.takeIf { it.isNotBlank() }
                ?: extractOidFromJwt(esiaTokens.accessToken)
                ?: ""

            // Шаг Б: сохранение токенов и создание sp_session
            val saveRequestObj = SaveTokensRequest(
                id = deviceId,
                userId = oid,
                name = Build.MODEL.ifBlank { "Android" },
                expires = esiaTokens.expiresIn ?: 3600L,
                accessToken = esiaTokens.accessToken,
                type = vendor,
                refreshToken = esiaTokens.refreshToken ?: "",
                entToken = entToken
            )
            val saveBody = gson.toJson(saveRequestObj).toRequestBody("application/json".toMediaType())
            val saveRequest = Request.Builder()
                .url(SAVE_TOKEN_ENDPOINT)
                .post(saveBody)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/json")
                .build()

            val saveResponse = okHttpClient.newCall(saveRequest).execute()
            if (!saveResponse.isSuccessful) {
                val errBody = saveResponse.body?.string() ?: ""
                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                    "EPGU_AUTH",
                    "saveToken failed: HTTP ${saveResponse.code}"
                )
                return@withContext Result.failure(
                    IllegalStateException("Ошибка создания сессии Госуслуг (saveToken): HTTP ${saveResponse.code} $errBody")
                )
            }

            val saveJson = saveResponse.body?.string() ?: ""
            val sessionResp = gson.fromJson(saveJson, EpguSessionResponse::class.java)
            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                "EPGU_AUTH",
                "saveToken ok: HTTP ${saveResponse.code}, sessionLen=${sessionResp?.sessionId?.length ?: 0}, accessLen=${sessionResp?.accessToken?.length ?: 0}"
            )
            val sessionId = sessionResp.sessionId
                ?: return@withContext Result.failure(IllegalStateException("Сервер не вернул sessionId: $saveJson"))
            val effectiveAccessToken = sessionResp.accessToken?.takeIf { it.isNotBlank() }
                ?: esiaTokens.accessToken

            sessionManager.epguUserId = oid
            sessionManager.epguSessionId = sessionId
            sessionManager.epguAccessToken = effectiveAccessToken
            sessionManager.epguRefreshToken = esiaTokens.refreshToken
            sessionManager.authToken = effectiveAccessToken

            Result.success(effectiveAccessToken)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun refreshSession(forceEsiaRefresh: Boolean = false): Result<String> = withContext(Dispatchers.IO) {
        globalRefreshMutex.withLock {
        try {
            val accessToken = sessionManager.epguAccessToken?.takeIf { it.isNotBlank() }
                ?: return@withLock Result.failure(IllegalStateException("Отсутствует epguAccessToken для обновления сессии"))
            val userId = sessionManager.epguUserId?.takeIf { it.isNotBlank() }
                ?: extractOidFromJwt(accessToken)?.also { sessionManager.epguUserId = it }
                ?: return@withLock Result.failure(IllegalStateException("Отсутствует epguUserId для обновления сессии"))
            val deviceId = sessionManager.epguDeviceId?.takeIf { it.isNotBlank() }
                ?: UUID.randomUUID().toString().also { sessionManager.epguDeviceId = it }
            val entToken = sessionManager.epguEntToken?.takeIf { it.isNotBlank() }
                ?: buildEntToken(deviceId).also { sessionManager.epguEntToken = it }

            val refreshToken = sessionManager.epguRefreshToken?.takeIf { it.isNotBlank() }
            val accessExpired = ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(accessToken)
            if ((forceEsiaRefresh || accessExpired) && refreshToken != null) {
                val refreshed = refreshEsiaAndCreateSession(userId, refreshToken, deviceId, entToken)
                if (refreshed != null) {
                    return@withLock Result.success(refreshed)
                }
            }

            val vendor = "Android"
            val reqObj = CreateSessionRequest(
                userId = userId,
                accessToken = accessToken,
                entToken = entToken,
                id = deviceId,
                name = Build.MODEL.ifBlank { "Android" },
                type = vendor
            )
            val reqBody = gson.toJson(reqObj).toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(CREATE_SESSION_ENDPOINT)
                .post(reqBody)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/json")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val respJson = response.body?.string() ?: ""
                val parsed = gson.fromJson(respJson, EpguSessionResponse::class.java)
                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                    "EPGU_AUTH",
                    "createSession ok: HTTP ${response.code}, sessionLen=${parsed?.sessionId?.length ?: 0}, accessLen=${parsed?.accessToken?.length ?: 0}"
                )
                val newSessionId = parsed.sessionId
                    ?: return@withLock Result.failure(IllegalStateException("Сервер не вернул новый sessionId"))
                val newAccessToken = parsed.accessToken?.takeIf { it.isNotBlank() } ?: accessToken

                sessionManager.epguSessionId = newSessionId
                sessionManager.epguAccessToken = newAccessToken
                sessionManager.authToken = newAccessToken

                return@withLock Result.success(newAccessToken)
            }

            val errCode = response.code
            val errBody = response.body?.string() ?: ""

            // Fallback: пробуем обновить access_token через ESIA refresh_token и пересоздать sp_session
            if ((errCode == 401 || errCode == 403 || errCode == 400) && refreshToken != null) {
                val refreshed = refreshEsiaAndCreateSession(userId, refreshToken, deviceId, entToken)
                if (refreshed != null) {
                    return@withLock Result.success(refreshed)
                }
            }

            Result.failure(
                IllegalStateException("Ошибка обновления сессии Госуслуг: HTTP $errCode $errBody")
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
        }
    }

    private fun refreshEsiaAndCreateSession(
        userId: String,
        refreshToken: String,
        deviceId: String,
        entToken: String
    ): String? {
        return try {
            // Запрашиваем свежие sign-параметры вместо протухших от первичного входа
            val signBody = gson.toJson(SignRequest(scope = SCOPE, clientId = CLIENT_ID))
                .toRequestBody("application/json".toMediaType())
            val signReq = Request.Builder()
                .url(SIGN_ENDPOINT)
                .post(signBody)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/json")
                .build()
            val signData = okHttpClient.newCall(signReq).execute().use { sResp ->
                if (!sResp.isSuccessful) null
                else gson.fromJson(sResp.body?.string().orEmpty(), SignResponse::class.java)
            }
            val clientSecret = signData?.secret ?: sessionManager.epguClientSecret ?: return null
            val timeMarker = signData?.time ?: sessionManager.epguTimeMarker ?: return null
            val state = signData?.stateMarker ?: sessionManager.oauthState ?: UUID.randomUUID().toString()
            val form = FormBody.Builder()
                .add("client_id", CLIENT_ID)
                .add("client_secret", clientSecret)
                .add("scope", SCOPE)
                .add("state", state)
                .add("timestamp", timeMarker)
                .add("instanceId", entToken)
                .add("redirect_uri", TOKEN_REDIRECT_URI)
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .add("token_type", "Bearer")
                .build()
            val req = Request.Builder()
                .url(TOKEN_ENDPOINT)
                .post(form)
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/x-www-form-urlencoded")
                .build()
            val resp = okHttpClient.newCall(req).execute()
            if (!resp.isSuccessful) return null
            val esiaTokens = gson.fromJson(resp.body?.string().orEmpty(), EsiaTokenResponse::class.java)
            val saveReq = SaveTokensRequest(
                id = deviceId,
                userId = esiaTokens.oid?.takeIf { it.isNotBlank() } ?: userId,
                name = Build.MODEL.ifBlank { "Android" },
                expires = esiaTokens.expiresIn ?: 3600L,
                accessToken = esiaTokens.accessToken,
                type = "Android",
                refreshToken = esiaTokens.refreshToken ?: refreshToken,
                entToken = entToken
            )
            val saveHttp = Request.Builder()
                .url(SAVE_TOKEN_ENDPOINT)
                .post(gson.toJson(saveReq).toRequestBody("application/json".toMediaType()))
                .addHeader("User-Agent", USER_AGENT)
                .addHeader("Content-Type", "application/json")
                .build()
            val saveResp = okHttpClient.newCall(saveHttp).execute()
            if (!saveResp.isSuccessful) {
                ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                    "EPGU_AUTH",
                    "refresh saveToken failed: HTTP ${saveResp.code}"
                )
                return null
            }
            val parsed = gson.fromJson(saveResp.body?.string().orEmpty(), EpguSessionResponse::class.java)
            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                "EPGU_AUTH",
                "refresh saveToken ok: HTTP ${saveResp.code}, sessionLen=${parsed?.sessionId?.length ?: 0}, accessLen=${parsed?.accessToken?.length ?: 0}"
            )
            val newSessionId = parsed.sessionId ?: return null
            val newAccess = parsed.accessToken?.takeIf { it.isNotBlank() } ?: esiaTokens.accessToken
            sessionManager.epguSessionId = newSessionId
            sessionManager.epguAccessToken = newAccess
            if (!esiaTokens.refreshToken.isNullOrBlank()) {
                sessionManager.epguRefreshToken = esiaTokens.refreshToken
            }
            sessionManager.authToken = newAccess
            newAccess
        } catch (_: Exception) {
            null
        }
    }

    private fun extractOidFromJwt(jwt: String): String? {
        return try {
            val parts = jwt.split(".")
            if (parts.size < 2) return null
            val payloadJson = String(
                Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP),
                Charsets.UTF_8
            )
            val obj = com.google.gson.JsonParser.parseString(payloadJson).asJsonObject
            obj.get("urn:esia:sbj_id")?.takeIf { !it.isJsonNull }?.asString
                ?: obj.get("sub")?.takeIf { !it.isJsonNull }?.asString
        } catch (_: Exception) {
            null
        }
    }

    private fun buildEntToken(deviceId: String): String {
        val payload = EntTokenPayload(
            persistent = EntTokenPersistent(deviceId = deviceId),
            rndId = UUID.randomUUID().toString(),
            phoneModel = Build.MODEL.ifBlank { "Android" },
            osType = "android",
            osVersion = Build.VERSION.RELEASE ?: "14"
        )
        val json = gson.toJson(payload)
        return Base64.encodeToString(
            json.toByteArray(Charsets.UTF_8),
            Base64.NO_WRAP
        )
    }

    private fun generateCodeVerifier(): String {
        val random = SecureRandom()
        return buildString(VERIFIER_LENGTH) {
            repeat(VERIFIER_LENGTH) {
                append(VERIFIER_CHARS[random.nextInt(VERIFIER_CHARS.length)])
            }
        }
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(hash, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
    }
}
