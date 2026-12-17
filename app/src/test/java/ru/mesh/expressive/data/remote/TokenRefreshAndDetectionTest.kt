package ru.mesh.expressive.data.remote

import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

class TokenRefreshAndDetectionTest {

    private fun jwt(expSeconds: Long): String {
        val enc = Base64.getUrlEncoder().withoutPadding()
        val header = enc.encodeToString("""{"alg":"none"}""".toByteArray())
        val payload = enc.encodeToString("""{"exp":$expSeconds}""".toByteArray())
        return "$header.$payload.sig"
    }

    private fun startStubServer(
        handler: (attempt: Int, headers: Map<String, String>) -> Pair<Int, String>
    ): Pair<ServerSocket, AtomicInteger> {
        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val calls = AtomicInteger(0)
        thread(isDaemon = true) {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                try {
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    val requestLine = reader.readLine()
                    if (requestLine.isNullOrBlank()) {
                        socket.close()
                        continue
                    }
                    val headers = linkedMapOf<String, String>()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                        val idx = line.indexOf(':')
                        if (idx > 0) {
                            headers[line.substring(0, idx).trim().lowercase()] =
                                line.substring(idx + 1).trim()
                        }
                    }
                    val attempt = calls.incrementAndGet()
                    val (code, body) = handler(attempt, headers)
                    val reason = when (code) {
                        200 -> "OK"
                        401 -> "Unauthorized"
                        403 -> "Forbidden"
                        else -> "Error"
                    }
                    val bodyBytes = body.toByteArray(Charsets.UTF_8)
                    val rawResp = buildString {
                        append("HTTP/1.1 $code $reason\r\n")
                        append("Content-Type: application/json; charset=utf-8\r\n")
                        append("Content-Length: ${bodyBytes.size}\r\n")
                        append("Connection: close\r\n\r\n")
                    }.toByteArray(Charsets.US_ASCII)
                    socket.getOutputStream().apply {
                        write(rawResp)
                        write(bodyBytes)
                        flush()
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { socket.close() }
                }
            }
        }
        return server to calls
    }

    @After
    fun tearDown() {
        MeshNetworkClient.currentAuthTokenProvider = null
        MeshNetworkClient.synchronousTokenRefresher = null
        MeshNetworkClient.onUnauthorizedListener = null
        MeshNetworkClient.resetAuthState()
    }

    @Test
    fun `shouldAttemptTokenRefreshOnResponse triggers on 401 across all authenticated endpoints`() {
        assertTrue(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 401,
                path = "/api/family/mobile/v1/attendance",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = false,
                last403RefreshMs = 0L,
                nowMs = 1_000_000L
            )
        )
        assertTrue(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 401,
                path = "/api/ej/core/family/v1/academic_years",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = false,
                last403RefreshMs = 0L,
                nowMs = 1_000_000L
            )
        )
        assertFalse(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 401,
                path = "/v3/token/refresh",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = true,
                last403RefreshMs = 0L,
                nowMs = 1_000_000L
            )
        )
        assertFalse(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 401,
                path = "/api/family/mobile/v1/profile",
                hasAuthHeader = true,
                hasSkipUnauthTag = true,
                isAlreadyRetried = false,
                tokenExpiredLocally = true,
                last403RefreshMs = 0L,
                nowMs = 1_000_000L
            )
        )
        assertFalse(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 401,
                path = "/api/family/mobile/v1/profile",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = true,
                tokenExpiredLocally = true,
                last403RefreshMs = 0L,
                nowMs = 1_000_000L
            )
        )
    }

    @Test
    fun `shouldAttemptTokenRefreshOnResponse handles 403 cooldown on MAPI like official bundle`() {
        val now = 2_000_000L
        assertTrue(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 403,
                path = "/api/family/mobile/v1/marks",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = false,
                last403RefreshMs = 0L,
                nowMs = now
            )
        )
        assertFalse(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 403,
                path = "/api/family/mobile/v1/marks",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = false,
                last403RefreshMs = now - 60_000L,
                nowMs = now
            )
        )
        assertTrue(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 403,
                path = "/api/profeducation/family/mobile/v1/marks",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = true,
                last403RefreshMs = now - 60_000L,
                nowMs = now
            )
        )
        assertFalse(
            MeshNetworkClient.shouldAttemptTokenRefreshOnResponse(
                statusCode = 403,
                path = "/api/portfolio/v1/student",
                hasAuthHeader = true,
                hasSkipUnauthTag = false,
                isAlreadyRetried = false,
                tokenExpiredLocally = false,
                last403RefreshMs = 0L,
                nowMs = now
            )
        )
    }

    @Test
    fun `shouldInvalidateMeshRefreshToken handles OpenAPI 403 and 404 error codes`() {
        assertTrue(OAuthManager.shouldInvalidateMeshRefreshToken(401, ""))
        assertTrue(OAuthManager.shouldInvalidateMeshRefreshToken(403, """{"msg":"token_expired"}"""))
        assertTrue(OAuthManager.shouldInvalidateMeshRefreshToken(404, """{"msg":"token_revoked"}"""))
        assertTrue(OAuthManager.shouldInvalidateMeshRefreshToken(404, """{"msg":"user_not_found"}"""))
        assertFalse(OAuthManager.shouldInvalidateMeshRefreshToken(404, "Not Found"))
        assertFalse(OAuthManager.shouldInvalidateMeshRefreshToken(502, "Bad Gateway"))
        assertFalse(OAuthManager.shouldInvalidateMeshRefreshToken(500, ""))
    }

    @Test
    fun `authInterceptor transparently refreshes on 401 and retries request with new token`() {
        val freshToken = jwt(System.currentTimeMillis() / 1000L + 3600L)
        val oldToken = jwt(System.currentTimeMillis() / 1000L + 900L)
        val refreshCount = AtomicInteger(0)
        val unauthCount = AtomicInteger(0)

        val (server, callCount) = startStubServer { attempt, headers ->
            val auth = headers["authorization"]
            val authTokenHeader = headers["auth-token"]
            if (attempt >= 2 && auth == "Bearer $freshToken" && authTokenHeader == freshToken) {
                200 to """{"ok":true}"""
            } else {
                401 to """{"message":"Unauthorized"}"""
            }
        }

        try {
            MeshNetworkClient.resetAuthState()
            MeshNetworkClient.currentAuthTokenProvider = { oldToken }
            MeshNetworkClient.synchronousTokenRefresher = { failedToken, _ ->
                assertEquals(oldToken, failedToken)
                refreshCount.incrementAndGet()
                MeshNetworkClient.TokenRefreshOutcome(
                    newToken = freshToken,
                    shouldNotifyUnauthorized = false
                )
            }
            MeshNetworkClient.onUnauthorizedListener = {
                unauthCount.incrementAndGet()
            }

            val req = Request.Builder()
                .url("http://127.0.0.1:${server.localPort}/api/family/mobile/v1/attendance")
                .header("Authorization", "Bearer $oldToken")
                .header("Auth-Token", oldToken)
                .build()

            MeshNetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                assertEquals(200, resp.code)
                assertEquals("""{"ok":true}""", resp.body?.string())
            }
            assertEquals(2, callCount.get())
            assertEquals(1, refreshCount.get())
            assertEquals(0, unauthCount.get())
        } finally {
            server.close()
        }
    }

    @Test
    fun `authInterceptor proactively refreshes token within 180s expiry leeway before sending request`() {
        val freshToken = jwt(System.currentTimeMillis() / 1000L + 3600L)
        val expiringSoonToken = jwt(System.currentTimeMillis() / 1000L + 90L)
        val refreshCount = AtomicInteger(0)

        val (server, callCount) = startStubServer { _, headers ->
            if (headers["authorization"] == "Bearer $freshToken") {
                200 to """{"marks":[]}"""
            } else {
                401 to """{"message":"Expired"}"""
            }
        }

        try {
            MeshNetworkClient.resetAuthState()
            MeshNetworkClient.currentAuthTokenProvider = { expiringSoonToken }
            MeshNetworkClient.synchronousTokenRefresher = { failedToken, is403 ->
                assertEquals(expiringSoonToken, failedToken)
                assertFalse(is403)
                refreshCount.incrementAndGet()
                MeshNetworkClient.TokenRefreshOutcome(newToken = freshToken, shouldNotifyUnauthorized = false)
            }

            val req = Request.Builder()
                .url("http://127.0.0.1:${server.localPort}/api/family/mobile/v1/marks")
                .header("Authorization", "Bearer $expiringSoonToken")
                .build()

            MeshNetworkClient.okHttpClient.newCall(req).execute().use { resp ->
                assertEquals(200, resp.code)
            }
            assertEquals(1, callCount.get())
            assertEquals(1, refreshCount.get())
        } finally {
            server.close()
        }
    }

    @Test
    fun `authInterceptor refreshes once on MAPI 403 and respects 30min cooldown`() {
        val freshToken1 = jwt(System.currentTimeMillis() / 1000L + 3600L)
        val freshToken2 = jwt(System.currentTimeMillis() / 1000L + 7200L)
        val refreshCount = AtomicInteger(0)

        val (server, callCount) = startStubServer { attempt, _ ->
            if (attempt == 2) {
                200 to """{"ok":true}"""
            } else {
                403 to """{"message":"Forbidden"}"""
            }
        }

        try {
            MeshNetworkClient.resetAuthState()
            var active = freshToken1
            MeshNetworkClient.currentAuthTokenProvider = { active }
            MeshNetworkClient.synchronousTokenRefresher = { _, is403 ->
                assertTrue(is403)
                refreshCount.incrementAndGet()
                active = freshToken2
                MeshNetworkClient.TokenRefreshOutcome(newToken = freshToken2, shouldNotifyUnauthorized = false)
            }

            val req1 = Request.Builder()
                .url("http://127.0.0.1:${server.localPort}/api/family/mobile/v1/schedule")
                .header("Authorization", "Bearer $freshToken1")
                .build()
            MeshNetworkClient.okHttpClient.newCall(req1).execute().use { resp ->
                assertEquals(200, resp.code)
            }

            val req2 = Request.Builder()
                .url("http://127.0.0.1:${server.localPort}/api/family/mobile/v1/schedule")
                .header("Authorization", "Bearer $freshToken2")
                .build()
            MeshNetworkClient.okHttpClient.newCall(req2).execute().use { resp ->
                assertEquals(403, resp.code)
            }

            assertEquals(3, callCount.get())
            assertEquals(1, refreshCount.get())
        } finally {
            server.close()
        }
    }
}
