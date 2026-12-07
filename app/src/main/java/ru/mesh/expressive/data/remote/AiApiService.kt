package ru.mesh.expressive.data.remote

import com.google.gson.JsonElement
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming
import ru.mesh.expressive.data.ai.AiChatRequest
import ru.mesh.expressive.data.ai.AiChatResponse

/**
 * Минимальный OpenAI-совместимый контракт.
 *
 * База подставляется динамически, поэтому здесь только относительные пути.
 */
interface AiApiService {
    @GET("models")
    suspend fun listModels(
        @Header("Authorization") authorization: String?,
    ): Response<JsonElement>

    @POST("chat/completions")
    suspend fun chat(
        @Header("Authorization") authorization: String?,
        @Body request: AiChatRequest,
    ): Response<AiChatResponse>

    /**
     * Тот же endpoint в режиме SSE. Тело читается построчно, поэтому Retrofit
     * не должен буферизовать его целиком.
     */
    @Streaming
    @POST("chat/completions")
    suspend fun chatStream(
        @Header("Authorization") authorization: String?,
        @Header("Accept") accept: String?,
        @Body request: AiChatRequest,
    ): Response<ResponseBody>
}
