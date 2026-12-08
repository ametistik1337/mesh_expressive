package ru.mesh.expressive.data.repository

import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import ru.mesh.expressive.data.ai.AiChatMessage
import ru.mesh.expressive.data.ai.AiChatRequest
import ru.mesh.expressive.data.ai.AiChatResponse
import ru.mesh.expressive.data.ai.AiSseChunkDecoder
import ru.mesh.expressive.data.ai.AiEndpoint
import ru.mesh.expressive.data.ai.AiErrorEnvelope
import ru.mesh.expressive.data.ai.contentText
import ru.mesh.expressive.data.ai.extractAiModelIds
import ru.mesh.expressive.data.ai.isValidAiBaseUrl
import ru.mesh.expressive.data.ai.normalizeAiBaseUrl
import ru.mesh.expressive.data.remote.AiApiService
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class AiRequestException(message: String) : Exception(message)

/**
 * Клиент сторонних OpenAI-совместимых API.
 *
 * Сеть — Retrofit + Gson. Ключ не логируется и не попадает в тексты ошибок.
 */
class AiRepository(
    private val gson: Gson = Gson(),
    private val httpClient: OkHttpClient = defaultHttpClient(),
) {
    private val services = ConcurrentHashMap<String, AiApiService>()
    private val streamingServices = ConcurrentHashMap<String, AiApiService>()
    private val streamingClient by lazy {
        httpClient.newBuilder()
            // Генерация большого JSON может идти дольше обычного запроса.
            // Ограничиваем только простой соединения/чтения, а не весь вызов.
            .callTimeout(0, TimeUnit.SECONDS)
            .readTimeout(STREAM_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .build()
    }

    suspend fun listModels(endpoint: AiEndpoint): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            val response = service(endpoint).listModels(authorization(endpoint))
            if (!response.isSuccessful) {
                return@withContext Result.failure(AiRequestException(httpError(response)))
            }
            Result.success(extractAiModelIds(response.body()))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure.asAiException())
        }
    }

    suspend fun complete(
        endpoint: AiEndpoint,
        userPrompt: String,
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = service(endpoint).chat(
                authorization = authorization(endpoint),
                request = AiChatRequest(
                    model = endpoint.model.trim(),
                    messages = listOf(
                        AiChatMessage(role = "system", content = systemPrompt),
                        AiChatMessage(role = "user", content = userPrompt),
                    ),
                ),
            )
            if (!response.isSuccessful) {
                return@withContext Result.failure(AiRequestException(httpError(response)))
            }
            val body = response.body()
                ?: return@withContext Result.failure(AiRequestException("Пустой ответ API."))
            body.error?.message?.takeIf { it.isNotBlank() }?.let {
                return@withContext Result.failure(AiRequestException(it))
            }
            val text = body.choices.firstOrNull()?.message?.content?.contentText()
                ?: body.choices.firstOrNull()?.text
            if (text.isNullOrBlank()) {
                Result.failure(AiRequestException("Модель вернула пустой ответ."))
            } else {
                Result.success(text.trim())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure.asAiException())
        }
    }

    /**
     * Потоковый вариант [complete]. Каждый текст чанка сразу отдаётся в
     * [onDelta], поэтому UI может показывать ответ по мере генерации.
     *
     * Поддерживаются нормальный SSE (`text/event-stream`), ответ провайдера,
     * который проигнорировал `stream`, и чанки без префикса `data:`.
     */
    suspend fun completeStreaming(
        endpoint: AiEndpoint,
        userPrompt: String,
        systemPrompt: String = DEFAULT_SYSTEM_PROMPT,
        onDelta: (String) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val response = streamService(endpoint).chatStream(
                authorization = authorization(endpoint),
                accept = "text/event-stream",
                request = AiChatRequest(
                    model = endpoint.model.trim(),
                    messages = listOf(
                        AiChatMessage(role = "system", content = systemPrompt),
                        AiChatMessage(role = "user", content = userPrompt),
                    ),
                    stream = true,
                ),
            )
            if (!response.isSuccessful) {
                return@withContext Result.failure(AiRequestException(httpError(response)))
            }
            val body = response.body()
                ?: return@withContext Result.failure(AiRequestException("Пустой ответ API."))
            val contentType = body.contentType()?.toString().orEmpty()
            val text = if (contentType.contains("application/json", ignoreCase = true)) {
                readWholeBody(body, onDelta)
            } else {
                readEventStream(body, onDelta)
            }
            if (text.isBlank()) {
                Result.failure(AiRequestException("Модель вернула пустой ответ."))
            } else {
                Result.success(text.trim())
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure.asAiException())
        }
    }

    private fun validatedBaseUrl(endpoint: AiEndpoint): String {
        val normalized = normalizeAiBaseUrl(endpoint.baseUrl)
        if (!isValidAiBaseUrl(normalized)) {
            throw AiRequestException("Некорректный Base URL в настройках ИИ. Укажите адрес вида https://api.openai.com/v1")
        }
        return normalized.trimEnd('/') + "/"
    }

    private fun streamService(endpoint: AiEndpoint): AiApiService {
        val baseUrl = validatedBaseUrl(endpoint)
        return streamingServices.getOrPut(baseUrl) {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(streamingClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(AiApiService::class.java)
        }
    }

    private fun service(endpoint: AiEndpoint): AiApiService {
        val baseUrl = validatedBaseUrl(endpoint)
        return services.getOrPut(baseUrl) {
            Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(httpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(AiApiService::class.java)
        }
    }

    private fun readWholeBody(body: ResponseBody, onDelta: (String) -> Unit): String {
        val raw = body.use { it.string() }
        val whole = parseWholeResponse(raw)
        if (!whole.isNullOrBlank()) {
            onDelta(whole)
            return whole
        }
        // Провайдер мог ответить SSE, несмотря на application/json.
        return readEventText(raw, onDelta)
    }

    private fun readEventStream(body: ResponseBody, onDelta: (String) -> Unit): String {
        val decoder = AiSseChunkDecoder(gson)
        val full = StringBuilder()
        val rawBody = StringBuilder()
        body.use { response ->
            val source = response.source()
            while (true) {
                val line = source.readUtf8Line() ?: break
                rawBody.append(line).append('\n')
                if (consumeStreamLine(line, decoder, full, onDelta)) break
            }
        }
        if (full.isEmpty()) {
            val fallback = parseWholeResponse(rawBody.toString())
            if (!fallback.isNullOrBlank()) {
                onDelta(fallback)
                return fallback
            }
        }
        return full.toString()
    }

    private fun readEventText(raw: String, onDelta: (String) -> Unit): String {
        val decoder = AiSseChunkDecoder(gson)
        val full = StringBuilder()
        raw.lineSequence().forEach { line ->
            consumeStreamLine(line, decoder, full, onDelta)
        }
        return full.toString()
    }

    /** Возвращает true, если сервер прислал `[DONE]`. */
    private fun consumeStreamLine(
        line: String,
        decoder: AiSseChunkDecoder,
        full: StringBuilder,
        onDelta: (String) -> Unit,
    ): Boolean {
        val clean = line.trimStart('\uFEFF')
        val trimmed = clean.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(":") ||
            clean.startsWith("event:", ignoreCase = true)
        ) {
            return false
        }
        val payload = when {
            clean.startsWith("data:", ignoreCase = true) ->
                clean.substringAfter(':').trimStart()
            trimmed.startsWith("{") -> trimmed
            else -> return false
        }.trim()
        if (payload == "[DONE]") return true
        if (payload.isEmpty()) return false

        val delta = decoder.decode(payload)
        delta.error?.takeIf { it.isNotBlank() }?.let { throw AiRequestException(it) }
        val text = delta.text
        if (!text.isNullOrEmpty()) {
            full.append(text)
            onDelta(text)
        }
        return false
    }

    private fun parseWholeResponse(raw: String): String? {
        if (raw.isBlank()) return null
        val body = runCatching { gson.fromJson(raw, AiChatResponse::class.java) }.getOrNull()
            ?: return null
        body.error?.message?.takeIf { it.isNotBlank() }?.let {
            throw AiRequestException(it)
        }
        return body.choices.firstOrNull()?.message?.content?.contentText()
            ?: body.choices.firstOrNull()?.text
    }

    private fun authorization(endpoint: AiEndpoint): String? =
        endpoint.apiKey.trim().takeIf { it.isNotBlank() }?.let { "Bearer $it" }

    private fun httpError(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string().orEmpty() }.getOrDefault("")
        val parsed = runCatching { gson.fromJson(raw, AiErrorEnvelope::class.java) }.getOrNull()
        val message = parsed?.error?.message
            ?.takeIf { it.isNotBlank() }
            ?: parsed?.message?.takeIf { it.isNotBlank() }
        return message ?: "HTTP ${response.code()}"
    }

    private fun Exception.asAiException(): AiRequestException {
        if (this is AiRequestException) return this
        val message = message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName
        return AiRequestException(message)
    }

    companion object {
        private const val DEFAULT_SYSTEM_PROMPT =
            "Ты решаешь задания ЦДЗ. Внимательно прочитай условие и варианты. " +
                "Верни только валидный JSON в формате из сообщения пользователя, без пояснений."
        private const val STREAM_READ_TIMEOUT_SECONDS = 300L

        private fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .addInterceptor(ru.mesh.expressive.data.remote.OAuthManager.createEpermFallbackInterceptor())
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(180, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(240, TimeUnit.SECONDS)
            .build()
    }
}
