package ru.mesh.expressive.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.remote.ObrkartaApi
import ru.mesh.expressive.data.remote.ObrkartaChild
import ru.mesh.expressive.data.remote.ObrkartaException
import java.io.IOException

data class ObrkartaUiState(
    val hasSession: Boolean = false,
    val isLoading: Boolean = false,
    val children: List<ObrkartaChild> = emptyList(),
    val error: String? = null,
    val sessionExpired: Boolean = false
)

/**
 * Чтение карт «Обркарты» по токену, сохранённому после входа в официальный
 * личный кабинет. Платежи и пополнение сюда не входят.
 */
class ObrkartaRepository(
    private val sessionManager: SessionManager
) {
    suspend fun loadChildren(): List<ObrkartaChild> = withContext(Dispatchers.IO) {
        val token = sessionManager.obrkartaToken?.trim().orEmpty()
        val deviceId = sessionManager.obrkartaDeviceId?.trim().orEmpty()
        if (token.isEmpty() || deviceId.isEmpty()) {
            throw ObrkartaException(
                "Войдите в личный кабинет Обркарты, чтобы увидеть карту и баланс.",
                requiresLogin = true
            )
        }
        try {
            ObrkartaApi.fetchChildren(token, deviceId)
        } catch (error: ObrkartaException) {
            throw error
        } catch (error: IOException) {
            throw ObrkartaException("Нет связи с Обркартой. Проверьте подключение к интернету.")
        }
    }
}
