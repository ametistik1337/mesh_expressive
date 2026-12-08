package ru.mesh.expressive.data.remote

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Карта ребёнка в личном кабинете «Обркарта». */
data class ObrkartaCard(
    val type: Int? = null,
    val number: String? = null,
    val balanceKopecks: Long? = null
)

/** Ребёнок (договор) из аккаунта «Обркарты» вместе с его картами. */
data class ObrkartaChild(
    val contractId: String? = null,
    val displayName: String = "Ученик",
    val balanceKopecks: Long? = null,
    val cards: List<ObrkartaCard> = emptyList()
) {
    val primaryCard: ObrkartaCard?
        get() = cards.firstOrNull { it.type == 1 } ?: cards.firstOrNull()
}

class ObrkartaException(
    message: String,
    val requiresLogin: Boolean = false
) : Exception(message)

/**
 * Официальный API личного кабинета «Обркарта».
 *
 * Запросы авторизуются парой заголовков `ZToken`/`ZDeviceId`, которую сайт
 * lk.obrkarta.ru сохраняет после входа по номеру телефона. Токен не даёт
 * доступа к платежам: через API только читаем профиль и карты, пополнение
 * остаётся на защищённой странице кабинета.
 */
object ObrkartaApi {
    private const val BASE_URL = "https://app.obrkarta.ru/api/"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Возвращает список детей и их карт. Пустой список — валидный ответ:
     * аккаунт существует, но карты ещё не привязаны.
     */
    fun fetchChildren(token: String, deviceId: String): List<ObrkartaChild> =
        parseChildren(get("v2/accounts", token, deviceId))

    internal fun parseChildren(root: JsonObject): List<ObrkartaChild> {
        val data = root.get("data")?.takeIf { !it.isJsonNull }
        val contracts = when {
            data == null -> JsonArray()
            data.isJsonArray -> data.asJsonArray
            data.isJsonObject -> data.asJsonObject.get("contracts") as? JsonArray ?: JsonArray()
            else -> JsonArray()
        }
        return contracts.mapNotNull { element ->
            element as? JsonObject
        }.map { obj ->
            val cards = (obj.get("cards") as? JsonArray).orEmpty().mapNotNull { cardElement ->
                (cardElement as? JsonObject)?.let { card ->
                    ObrkartaCard(
                        type = card.intValue("type"),
                        number = card.stringValue("number"),
                        balanceKopecks = card.longValue("balance")
                    )
                }
            }
            val first = obj.stringValue("firstName").orEmpty()
            val last = obj.stringValue("lastName").orEmpty()
            val middle = obj.stringValue("middleName").orEmpty()
            val fullName = listOf(first, last, middle)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { "Ученик" }
            ObrkartaChild(
                contractId = obj.stringValue("contractId"),
                displayName = fullName,
                balanceKopecks = obj.longValue("balance"),
                cards = cards
            )
        }
    }

    private fun get(path: String, token: String, deviceId: String): JsonObject {
        val request = Request.Builder()
            .url(BASE_URL + path)
            .header("ZToken", token)
            .header("ZDeviceId", deviceId)
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 401 || response.code == 403) {
                throw ObrkartaException(
                    "Сессия Обркарты истекла. Войдите в личный кабинет заново.",
                    requiresLogin = true
                )
            }
            if (!response.isSuccessful) {
                throw ObrkartaException("Сервис Обркарты вернул ошибку ${response.code}.")
            }
            val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
                ?: throw ObrkartaException("Обркарта вернула неожиданный ответ.")
            val success = root.get("success")?.takeIf { it.isJsonPrimitive }?.asBoolean
            if (success == false) {
                val message = root.stringValue("message")
                    ?: (root.get("data") as? JsonObject)?.stringValue("message")
                throw ObrkartaException(message?.takeIf { it.isNotBlank() } ?: "Обркарта отклонила запрос.")
            }
            return root
        }
    }

    private fun JsonArray?.orEmpty(): List<JsonElement> = this?.toList().orEmpty()

    private fun JsonObject.stringValue(name: String): String? {
        val element = get(name) ?: return null
        if (element.isJsonNull || !element.isJsonPrimitive) return null
        return runCatching { element.asString }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    private fun JsonObject.longValue(name: String): Long? {
        val element = get(name) ?: return null
        if (element.isJsonNull || !element.isJsonPrimitive) return null
        runCatching { return element.asLong }.getOrNull()
        return runCatching { element.asString.replace(',', '.').toDouble().toLong() }.getOrNull()
    }

    private fun JsonObject.intValue(name: String): Int? {
        val element = get(name) ?: return null
        if (element.isJsonNull || !element.isJsonPrimitive) return null
        runCatching { return element.asInt }.getOrNull()
        return runCatching { element.asString.toInt() }.getOrNull()
    }
}
