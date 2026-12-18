package ru.mesh.expressive.data.repository

import android.content.Context
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.mesh.expressive.data.local.CdzCookieJar
import ru.mesh.expressive.data.local.CdzSessionBootstrap
import ru.mesh.expressive.data.local.CookieJarStore
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.remote.CdzAttemptInfoDto
import ru.mesh.expressive.data.remote.CdzAttemptResultResponse
import ru.mesh.expressive.data.remote.CdzReadApi
import ru.mesh.expressive.data.remote.CdzRefreshPayload
import ru.mesh.expressive.data.remote.CdzResultTaskDto
import ru.mesh.expressive.data.remote.CdzResultUrl
import java.util.Base64
import java.util.concurrent.TimeUnit

data class CdzAttemptInfoView(
    val scoreText: String? = null,
    val durationText: String? = null,
    val completedAt: String? = null,
    val attemptNum: Int? = null,
    val amountCorrect: Int? = null,
    val amountPartiallyCorrect: Int? = null,
    val amountWrong: Int? = null,
    val amountMissed: Int? = null,
    val amountWaiting: Int? = null
)

data class CdzResultTaskView(
    val number: Int,
    val status: String? = null,
    val scoreText: String? = null,
    val awaitingReview: Boolean = false,
    val question: JSONArray = JSONArray(),
    val answer: JSONObject = JSONObject(),
    val userAnswer: JSONObject? = null,
    val feedback: JSONObject? = null,
    val feedbackText: String = ""
)

data class CdzResultData(
    val info: CdzAttemptInfoView? = null,
    val tasks: List<CdzResultTaskView> = emptyList()
)

class CdzResultException(message: String) : Exception(message)

/**
 * Read-only просмотр сохранённого результата ЦДЗ.
 *
 * Никаких `start-attempt`, отправки ответов или `complete_attempt` здесь нет:
 * только refresh сессии и GET готового результата.
 */
class CdzResultRepository(
    context: Context,
    private val sessionManager: SessionManager
) {

    private val appContext = context.applicationContext
    private val gson: Gson = GsonBuilder().setLenient().create()

    /**
     * Отдельный клиент без logging-интерсептора: URL результата содержит
     * длинные numeric id попытки, их нельзя писать в журнал.
     */
    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val api by lazy {
        Retrofit.Builder()
            .baseUrl("$BASE/")
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(CdzReadApi::class.java)
    }

    suspend fun load(resultUrl: String): CdzResultData = withContext(Dispatchers.IO) {
        val ref = CdzResultUrl.parse(resultUrl)
            ?: throw CdzResultException("Ссылка не является результатом попытки ЦДЗ.")

        val jar = CookieJarStore.collect(appContext, sessionManager).toMutableMap()
        if (jar.isEmpty()) {
            throw CdzResultException("Нет cookie-сессии МЭШ. Войдите заново через QR или cookie.")
        }

        var auth = establishSession(jar, resultUrl)
            ?: throw CdzResultException("Не удалось обновить сессию uchebnik.mos.ru.")

        var response = api.result(
            challenge = ref.challenge,
            attempt = ref.attempt,
            headers = headers(auth, resultUrl, jar)
        )

        if (response.code() == 401 || response.code() == 403) {
            response.errorBody()?.close()
            jar.remove("Session-Id-External")
            jar.remove("Session-Eom-Profile")
            auth = establishSession(jar, resultUrl)
                ?: throw CdzResultException("Сессия uchebnik.mos.ru истекла. Войдите заново.")
            response = api.result(
                challenge = ref.challenge,
                attempt = ref.attempt,
                headers = headers(auth, resultUrl, jar)
            )
        }

        persistCookies(jar)
        if (!response.isSuccessful) {
            response.errorBody()?.close()
            throw CdzResultException("Не удалось загрузить результат (HTTP ${response.code()}).")
        }
        val body = response.body()
            ?: throw CdzResultException("Сервер не вернул результат попытки.")
        parseResult(body)
    }

    private data class SessionAuth(
        val token: String,
        val userId: String,
        val profileId: String,
        val profileJson: String
    )

    private data class RefreshResult(val token: String?, val profileId: String?)

    private suspend fun establishSession(
        jar: MutableMap<String, String>,
        referer: String
    ): SessionAuth? {
        var token: String? = null
        var profileIdOverride: String? = null

        if (CdzCookieJar.hasSessionCookies(jar)) {
            val refreshed = refreshOnce(jar, referer)
            token = refreshed?.token
            profileIdOverride = refreshed?.profileId
        }

        if (token.isNullOrBlank()) {
            jar.remove("Session-Id-External")
            jar.remove("Session-Eom-Profile")
            val region = ru.mesh.expressive.data.remote.RegionRegistry.currentRegion
            val boot = CdzSessionBootstrap.bootstrap(
                cookies = jar,
                client = httpClient,
                schoolBaseUrl = region.authBaseUrl.ifBlank { "https://school.mos.ru" }.trimEnd('/'),
                rgn = region.rgn.takeIf { it > 0 }?.toString() ?: "77"
            )
            if (boot != null) {
                jar.putAll(boot.cookies)
                token = boot.token
                // После SSO всё равно обновляем 15-минутный EOM-токен: так
                // появляется актуальный profileId, даже если callback уже дал JWT.
                val refreshed = refreshOnce(jar, referer)
                val refreshedToken = refreshed?.token
                if (!refreshedToken.isNullOrBlank()) token = refreshedToken
                val refreshedProfile = refreshed?.profileId
                if (!refreshedProfile.isNullOrBlank()) profileIdOverride = refreshedProfile
            }
        }

        if (token.isNullOrBlank()) {
            val refreshed = refreshOnce(jar, referer)
            token = refreshed?.token
            profileIdOverride = refreshed?.profileId
        }

        persistCookies(jar)
        val accessToken = token?.takeIf { it.isNotBlank() } ?: return null
        val claims = claimsOf(accessToken)
        val userId = claims.string("usr").ifBlank { claims.string("sub") }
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
        val profileId = preferredId ?: profile?.string("id").orEmpty()
        val profileJson = CdzSessionBootstrap.profileHeaderJson(profile, profileId)
        return SessionAuth(
            token = accessToken,
            userId = userId,
            profileId = profileId,
            profileJson = profileJson
        )
    }

    private suspend fun refreshOnce(
        jar: MutableMap<String, String>,
        referer: String
    ): RefreshResult? {
        val refreshHeaders = buildMap {
            put("User-Agent", UA)
            put("Accept", "application/json;charset=UTF-8")
            put("Content-Type", "application/json")
            put("X-Mes-Subsystem", "testw")
            put("Origin", BASE)
            put("Referer", referer)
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

    private fun persistCookies(jar: Map<String, String>) {
        if (jar.isNotEmpty()) {
            sessionManager.authCookies = gson.toJson(jar)
        }
    }

    private fun headers(
        auth: SessionAuth,
        referer: String,
        jar: Map<String, String>
    ): Map<String, String> = buildMap {
        put("User-Agent", UA)
        put("Accept", "application/json;charset=UTF-8")
        put("Content-Type", "application/json")
        put("User-Id", auth.userId)
        put("Profile-Id", auth.profileId)
        put("Profile", auth.profileJson)
        put("Authorization", "Bearer ${auth.token}")
        put("X-Mes-Subsystem", "testw")
        put("Origin", BASE)
        put("Referer", referer)
        if (jar.isNotEmpty()) put("Cookie", CdzCookieJar.header(jar))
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

    internal fun parseResult(response: CdzAttemptResultResponse): CdzResultData {
        val info = response.attemptInfo?.let(::toInfoView)
        val taskDtos = response.results.orEmpty()
            .flatMapIndexed { groupIndex, group ->
                group.tasks.orEmpty().mapIndexedNotNull { taskIndex, task ->
                    if ((task.id ?: 0L) <= 0L) {
                        null
                    } else {
                        IndexedCdzTask(
                            groupOrder = group.groupNum ?: groupIndex,
                            groupIndex = groupIndex,
                            taskIndex = taskIndex,
                            task = task
                        )
                    }
                }
            }
            .sortedWith(
                compareBy(
                    { it.groupOrder },
                    { it.groupIndex },
                    { it.task.taskOrder ?: it.taskIndex },
                    { it.taskIndex }
                )
            )
            .map { it.task }

        val tasks = taskDtos.mapIndexed { index, task -> toTaskView(index + 1, task) }
        return CdzResultData(info = info, tasks = tasks)
    }

    private data class IndexedCdzTask(
        val groupOrder: Int,
        val groupIndex: Int,
        val taskIndex: Int,
        val task: CdzResultTaskDto
    )

    private fun toInfoView(info: CdzAttemptInfoDto): CdzAttemptInfoView =
        CdzAttemptInfoView(
            scoreText = formatScore(info.gotScore, info.maxScore),
            durationText = formatDuration(info.timeDuration),
            completedAt = info.completeAttempt
                ?.trim()
                ?.take(19)
                ?.replace('T', ' ')
                ?.takeIf { it.isNotBlank() },
            attemptNum = info.attemptNum?.takeIf { it > 0 },
            amountCorrect = info.amountCorrect,
            amountPartiallyCorrect = info.amountPartiallyCorrect,
            amountWrong = info.amountWrong,
            amountMissed = info.amountMissed,
            amountWaiting = info.amountWaiting
        )

    private fun toTaskView(number: Int, task: CdzResultTaskDto): CdzResultTaskView {
        val question = task.questionElements
            ?.takeIf { it.isJsonArray }
            ?.asJsonArray
            ?.toString()
            ?.let { runCatching { JSONArray(it) }.getOrNull() }
            ?: JSONArray()
        val answerObj = task.answer?.takeIf { it.isJsonObject }?.asJsonObject
        val userAnswerObj = task.userAnswer?.takeIf { it.isJsonObject }?.asJsonObject
        val feedbackObj = task.feedback?.takeIf { it.isJsonObject }?.asJsonObject
        val answer = answerObj
            ?.toString()
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
            ?: JSONObject()
        val userAnswer = userAnswerObj
            ?.toString()
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
        val feedback = feedbackObj
            ?.toString()
            ?.let { runCatching { JSONObject(it) }.getOrNull() }
        val status = feedback?.optString("correctness")?.trim()?.takeIf { it.isNotBlank() }
            ?: task.status?.trim()?.takeIf { it.isNotBlank() }
        val awaitingReview = status.equals("AWAIT_FOR_REVIEW", ignoreCase = true) ||
            task.status.equals("AWAIT_FOR_REVIEW", ignoreCase = true)
        return CdzResultTaskView(
            number = number,
            status = status,
            scoreText = formatScore(task.score, task.maxScore),
            awaitingReview = awaitingReview,
            question = question,
            answer = answer,
            userAnswer = userAnswer,
            feedback = feedback,
            feedbackText = feedbackText(feedbackObj)
        )
    }

    private fun answerType(answer: JsonObject?): String {
        if (answer == null) return ""
        return answer.string("answer.type").ifBlank { answer.string("type") }
    }

    private fun correctAnswerElement(task: CdzResultTaskDto): JsonObject? {
        val feedback = task.feedback?.takeIf { it.isJsonObject }?.asJsonObject
        val answer = task.answer?.takeIf { it.isJsonObject }?.asJsonObject
        if (feedback?.bool("hideCorrectAnswer") == true ||
            feedback?.bool("hide_correct_answer") == true
        ) {
            return null
        }
        return feedback?.obj("correct_answer")?.takeIf { hasVisibleAnswer(it) }
            ?: feedback?.obj("correctAnswer")?.takeIf { hasVisibleAnswer(it) }
            ?: answer?.obj("reference_right_answer")?.takeIf { hasVisibleAnswer(it) }
            ?: answer?.obj("right_answer")?.takeIf { hasVisibleAnswer(it) }
    }

    private fun hasVisibleAnswer(answer: JsonObject?): Boolean {
        if (answer == null || answer.size() == 0) return false
        return ANSWER_KEYS.any { key ->
            val value = answer.get(key) ?: return@any false
            when {
                value.isJsonNull -> false
                value.isJsonArray -> value.asJsonArray.size() > 0
                value.isJsonObject -> value.asJsonObject.size() > 0
                value.isJsonPrimitive -> (value.asJsonPrimitive.isString ||
                    value.asJsonPrimitive.isNumber) && value.asString.isNotBlank()
                else -> false
            }
        }
    }

    private fun formatAnswer(
        payload: JsonObject?,
        answer: JsonObject?,
        type: String
    ): String {
        if (payload == null || payload.size() == 0) return ""
        val optionTexts = optionTextById(answer)
        when (type) {
            "answer/single", "answer/multiple" -> {
                val ids = collectKeyStrings(payload, "ids") +
                    collectKeyStrings(payload, "options_ids")
                val values = ids.mapNotNull { optionTexts[it] }.distinct()
                if (values.isNotEmpty()) return values.joinToString(", ")
            }

            "answer/order" -> {
                val ids = collectKeyStrings(payload, "ids_order")
                val values = ids.mapNotNull { optionTexts[it] }
                if (values.isNotEmpty()) {
                    return values.mapIndexed { index, value -> "${index + 1}. $value" }
                        .joinToString("\n")
                }
            }

            "answer/gap/text/input" -> {
                val values = collectKeyStrings(payload, "input_strings") +
                    collectKeyStrings(payload, "value")
                if (values.isNotEmpty()) return values.distinct().joinToString(", ")
            }

            "answer/number", "answer/number/interval", "answer/string",
            "answer/free", "answer/string/multiple" -> {
                val values = collectKeyStrings(payload, "value") +
                    collectKeyStrings(payload, "text") +
                    collectKeyStrings(payload, "string") +
                    collectKeyStrings(payload, "strings") +
                    collectKeyStrings(payload, "answers") +
                    collectKeyStrings(payload, "answer")
                if (values.isNotEmpty()) return values.distinct().joinToString(", ")
            }
        }

        val direct = collectTexts(payload)
        if (direct.isNotEmpty()) return direct.joinToString(", ")
        val ids = collectIds(payload).mapNotNull { optionTexts[it] }.distinct()
        return ids.joinToString(", ")
    }

    private fun feedbackText(feedback: JsonObject?): String {
        if (feedback == null) return ""
        val statuses = setOf("CORRECT", "INCORRECT", "PARTIALLY_CORRECT", "AWAIT_FOR_REVIEW")
        return listOf("comment", "teacher_comment", "feedback", "message", "description", "text")
            .mapNotNull { key -> feedback.string(key).takeIf { it.isNotBlank() } }
            .filterNot { it.uppercase() in statuses }
            .distinctBy { it.lowercase() }
            .joinToString("\n")
    }

    private fun formatScore(score: Double?, maxScore: Double?): String? {
        val got = score?.takeIf { it >= 0.0 } ?: return null
        val max = maxScore?.takeIf { it >= 0.0 }
        return if (max != null) {
            "${formatNumber(got)}/${formatNumber(max)}"
        } else {
            formatNumber(got)
        }
    }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(java.util.Locale.US, "%.1f", value)

    private fun formatDuration(millis: Long?): String? {
        val totalSeconds = ((millis ?: return null) / 1000L).coerceAtLeast(0L)
        if (totalSeconds <= 0L) return null
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    private fun collectTexts(element: JsonElement?): List<String> {
        if (element == null || element.isJsonNull) return emptyList()
        val out = mutableListOf<String>()
        collectTextsInto(element, out)
        return out.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(80)
    }

    private fun collectTextsInto(element: JsonElement, out: MutableList<String>) {
        when {
            element.isJsonArray -> element.asJsonArray.forEach { collectTextsInto(it, out) }
            element.isJsonObject -> {
                val obj = element.asJsonObject
                TEXT_KEYS.forEach { key ->
                    val value = obj.get(key)
                    if (value != null && value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                        out += value.asString
                    }
                }
                obj.entrySet().forEach { (key, value) ->
                    if (key !in TEXT_KEYS) collectTextsInto(value, out)
                }
            }
        }
    }

    private fun collectKeyStrings(element: JsonElement?, key: String): List<String> {
        if (element == null || element.isJsonNull) return emptyList()
        val out = mutableListOf<String>()
        collectKeyStringsInto(element, key, out)
        return out.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
    }

    private fun collectKeyStringsInto(
        element: JsonElement,
        key: String,
        out: MutableList<String>
    ) {
        when {
            element.isJsonArray -> element.asJsonArray.forEach {
                collectKeyStringsInto(it, key, out)
            }

            element.isJsonObject -> {
                element.asJsonObject.entrySet().forEach { (entryKey, value) ->
                    if (entryKey == key) collectPrimitiveStrings(value, out)
                    collectKeyStringsInto(value, key, out)
                }
            }
        }
    }

    private fun collectPrimitiveStrings(element: JsonElement?, out: MutableList<String>) {
        when {
            element == null || element.isJsonNull -> Unit
            element.isJsonArray -> element.asJsonArray.forEach {
                collectPrimitiveStrings(it, out)
            }

            element.isJsonObject -> element.asJsonObject.entrySet().forEach { (_, value) ->
                collectPrimitiveStrings(value, out)
            }

            element.isJsonPrimitive -> {
                val primitive = element.asJsonPrimitive
                if (primitive.isString || primitive.isNumber) out += element.asString
            }
        }
    }

    private fun collectIds(element: JsonElement?): List<String> {
        if (element == null || element.isJsonNull) return emptyList()
        val out = mutableListOf<String>()
        collectIdsInto(element, out)
        return out.distinct()
    }

    private fun collectIdsInto(element: JsonElement, out: MutableList<String>) {
        when {
            element.isJsonArray -> element.asJsonArray.forEach { collectIdsInto(it, out) }
            element.isJsonObject -> {
                element.asJsonObject.entrySet().forEach { (key, value) ->
                    if (key == "id" && value.isJsonPrimitive && value.asJsonPrimitive.isString) {
                        out += value.asString
                    } else {
                        collectIdsInto(value, out)
                    }
                }
            }
        }
    }

    private fun optionTextById(answer: JsonObject?): Map<String, String> {
        val options = runCatching { answer?.getAsJsonArray("options") }.getOrNull()
            ?: return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (option in options) {
            if (!option.isJsonObject) continue
            val obj = option.asJsonObject
            val id = obj.string("id").takeIf { it.isNotBlank() } ?: continue
            val texts = collectTexts(obj)
            if (texts.isNotEmpty()) {
                result[id] = texts.joinToString(" ")
            }
        }
        return result
    }

    private fun JsonObject.string(key: String): String {
        val value = get(key) ?: return ""
        return if (value.isJsonPrimitive && value.asJsonPrimitive.isString) {
            value.asString.trim()
        } else {
            ""
        }
    }

    private fun JsonObject.bool(key: String): Boolean {
        val value = get(key) ?: return false
        return value.isJsonPrimitive &&
            value.asJsonPrimitive.isBoolean &&
            value.asBoolean
    }

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun looksLikeJwt(value: String): Boolean =
        value.count { it == '.' } == 2 && value.length > 40

    private companion object {
        const val BASE = "https://uchebnik.mos.ru"
        val UA: String
            get() = ru.mesh.expressive.data.remote.MeshAntiFraudGuard.browserUserAgent
        val TEXT_KEYS = setOf("text", "caption", "description", "comment")
        val ANSWER_KEYS = setOf(
            "ids", "options", "options_ids", "ids_order", "input_strings",
            "answers", "groups", "strings", "values", "text", "value", "answer"
        )
    }
}
