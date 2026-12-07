package ru.mesh.expressive.data.ai

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName

/** Один SSE-чанк `chat.completion.chunk`. */
data class AiChatStreamChunk(
    @SerializedName("choices") val choices: List<AiChatStreamChoice> = emptyList(),
    @SerializedName("error") val error: AiApiError? = null,
)

data class AiChatStreamChoice(
    @SerializedName("delta") val delta: AiChatMessageResponse? = null,
    @SerializedName("message") val message: AiChatMessageResponse? = null,
    @SerializedName("text") val text: String? = null,
    @SerializedName("finish_reason") val finishReason: String? = null,
)

/** Текст потокового чанка: сохраняет пробелы и переводы строк. */
fun JsonElement?.streamText(): String? {
    val value = this ?: return null
    if (value.isJsonPrimitive) {
        return value.asString.takeIf { it.isNotEmpty() }
    }
    if (value.isJsonArray) {
        val parts = value.asJsonArray.mapNotNull { part ->
            when {
                part.isJsonPrimitive -> part.asString
                part.isJsonObject -> part.asJsonObject.stringOrNull("text")
                    ?: part.asJsonObject.stringOrNull("content")
                else -> null
            }
        }
        return parts.joinToString("").takeIf { it.isNotEmpty() }
    }
    if (value.isJsonObject) {
        return value.asJsonObject.stringOrNull("text")
            ?: value.asJsonObject.stringOrNull("content")
    }
    return null
}

/**
 * Разбирает один SSE-payload (`data: {...}`) OpenAI-совместимого сервера.
 *
 * Чанки бывают с `delta.content`, с полным `message.content` (провайдер
 * проигнорировал `stream`) и с `error`. Ошибку возвращаем текстом, чтобы слой
 * репозитория мог обернуть её в [ru.mesh.expressive.data.repository.AiRequestException].
 */
internal class AiSseChunkDecoder(
    private val gson: Gson = Gson(),
) {
    fun decode(payload: String): AiSseDelta {
        val trimmed = payload.trim()
        if (trimmed == "[DONE]") return AiSseDelta(done = true)
        if (trimmed.isEmpty()) return AiSseDelta()

        val element = runCatching { JsonParser.parseString(trimmed) }.getOrNull()
            ?: return AiSseDelta()
        val chunk = runCatching {
            gson.fromJson(element, AiChatStreamChunk::class.java)
        }.getOrNull() ?: return AiSseDelta()

        chunk.error?.message?.takeIf { it.isNotBlank() }?.let {
            return AiSseDelta(error = it)
        }
        val choice = chunk.choices.firstOrNull() ?: return AiSseDelta()
        val text = choice.delta?.content?.streamText()
            ?: choice.message?.content?.contentText()
            ?: choice.text?.takeIf { it.isNotEmpty() }
        return AiSseDelta(
            text = text,
            done = choice.finishReason != null,
        )
    }
}

internal data class AiSseDelta(
    val text: String? = null,
    val done: Boolean = false,
    val error: String? = null,
)

private fun JsonObject.stringOrNull(key: String): String? {
    val value = get(key) ?: return null
    return if (value.isJsonPrimitive) value.asString else null
}
