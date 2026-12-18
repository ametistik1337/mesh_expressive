package ru.mesh.expressive.data.remote

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MoskvenokApiTest {

    @Test
    fun `enabling a doc keeps every already connected service`() {
        val current = MoskvenokSettings(
            profile = listOf(1, 7, 22),
            favorites = listOf(2, 7)
        )

        val updated = MoskvenokApi.withDocEnabled(current, docId = 31)

        assertEquals(listOf(1, 7, 22, 31), updated.profile)
        assertEquals(listOf(2, 7, 31), updated.favorites)
    }

    @Test
    fun `enabling an already connected doc does not duplicate it`() {
        val current = MoskvenokSettings(
            profile = listOf(1, 22),
            favorites = listOf(22)
        )

        val updated = MoskvenokApi.withDocEnabled(current)

        assertEquals(listOf(1, 22), updated.profile)
        assertEquals(listOf(22), updated.favorites)
    }

    @Test
    fun `missing lists are treated as empty but still preserve the new doc`() {
        val updated = MoskvenokApi.withDocEnabled(MoskvenokSettings())

        assertEquals(listOf(MoskvenokApi.MOSKVENOK_DOC_ID), updated.profile)
        assertEquals(listOf(MoskvenokApi.MOSKVENOK_DOC_ID), updated.favorites)
    }

    @Test
    fun `enabled check uses the selected profile list`() {
        assertTrue(MoskvenokApi.isDocEnabled(MoskvenokSettings(profile = listOf(1, 22))))
        assertFalse(MoskvenokApi.isDocEnabled(MoskvenokSettings(profile = listOf(1, 7))))
        assertFalse(MoskvenokApi.isDocEnabled(null))
    }

    @Test
    fun `settings without either list are rejected before saving`() {
        assertFalse(MoskvenokApi.canMergeSettings(null))
        assertFalse(MoskvenokApi.canMergeSettings(MoskvenokSettings()))
        assertTrue(MoskvenokApi.canMergeSettings(MoskvenokSettings(profile = emptyList())))
        assertTrue(MoskvenokApi.canMergeSettings(MoskvenokSettings(favorites = emptyList())))
    }

    @Test
    fun `refresh without message still means documents are processing`() {
        // Официальное приложение считает обработкой HTTP 202 / refresh, а message
        // может отсутствовать. Раньше мы требовали message != null и показывали
        // «сервис не включён» вместо экрана обработки.
        assertTrue(MoskvenokApi.isProcessing(MoskvenokObjectsResponse(refresh = 1)))
        assertTrue(MoskvenokApi.isProcessing(MoskvenokDocumentResponse(refresh = 5)))
        assertFalse(MoskvenokApi.isProcessing(MoskvenokObjectsResponse(refresh = 0)))
        assertFalse(MoskvenokApi.isProcessing(MoskvenokDocumentResponse(refresh = 0)))
        assertFalse(MoskvenokApi.isProcessing(MoskvenokObjectsResponse()))
    }

    @Test
    fun `server refresh is used as the retry pause in seconds`() {
        assertEquals(1_000L, MoskvenokApi.refreshDelayMs(1))
        assertEquals(7_000L, MoskvenokApi.refreshDelayMs(7))
        // Без refresh официальное приложение ждёт 5 секунд.
        assertEquals(5_000L, MoskvenokApi.refreshDelayMs(null))
        assertEquals(5_000L, MoskvenokApi.refreshDelayMs(0))
        assertEquals(5_000L, MoskvenokApi.refreshDelayMs(-3))
        // Не даём серверу подвесить обновление на минуты.
        assertEquals(30_000L, MoskvenokApi.refreshDelayMs(600))
    }

    @Test
    fun `session refresh response reads docs availability`() {
        val parsed = Gson().fromJson(
            """{"favs":2,"docs":2,"doc_usersettings_empty":"false"}""",
            MoskvenokSessionRefreshResponse::class.java
        )

        assertEquals(2, parsed.docs)
        assertEquals(2, parsed.favs)
        assertEquals("false", parsed.docUsersettingsEmpty)
        assertFalse(MoskvenokApi.isProcessing(parsed))
    }

    @Test
    fun `session refresh can still report processing`() {
        assertTrue(MoskvenokApi.isProcessing(MoskvenokSessionRefreshResponse(refresh = 1)))
        assertFalse(MoskvenokApi.isProcessing(MoskvenokSessionRefreshResponse(refresh = 0)))
        val empty: MoskvenokSessionRefreshResponse? = null
        assertFalse(MoskvenokApi.isProcessing(empty))
    }

    @Test
    fun `session refresh request keeps the android platform`() {
        assertEquals(
            """{"platform":"android"}""",
            Gson().toJson(MoskvenokSessionRefreshRequest())
        )
    }

    @Test
    fun `buildMealTransactionDetails includes all items and quantities from receipt`() {
        val multiItemOrder = OrderItemDTO(
            orderId = 101L,
            price = 12900,
            items = listOf(
                OrderSubItemDTO(dish = DishDTO(name = "Сок \"Сады Придонья\"", price = 4900, amount = 1)),
                OrderSubItemDTO(dish = DishDTO(name = "Пицца школьная", price = 8000, amount = 1)),
            )
        )
        val (multiTitle, multiList) = ru.mesh.expressive.data.repository.buildMealTransactionDetails(multiItemOrder)
        assertEquals("Сок \"Сады Придонья\", Пицца школьная", multiTitle)
        assertEquals(2, multiList.size)

        val multiQtyOrder = OrderItemDTO(
            orderId = 102L,
            price = 9400,
            items = listOf(
                OrderSubItemDTO(dish = DishDTO(name = "Сок \"Сады Придонья\"", price = 4700, amount = 2)),
            )
        )
        val (qtyTitle, qtyList) = ru.mesh.expressive.data.repository.buildMealTransactionDetails(multiQtyOrder)
        assertEquals("Сок \"Сады Придонья\" ×2", qtyTitle)
        assertEquals(2, qtyList.single().amount)
        assertEquals(47.0, qtyList.single().priceRub ?: 0.0, 0.01)

        val nonSelectableMultiComplex = OrderItemDTO(
            orderId = 103L,
            price = 12900,
            items = listOf(
                OrderSubItemDTO(
                    complex = ComplexDTO(
                        name = "Сок \"Сады Придонья\"",
                        allowSelectItems = false,
                        amount = 1,
                        complexItems = listOf(
                            ComplexItemDTO(name = "Сок \"Сады Придонья\"", price = 4900, amount = 1),
                            ComplexItemDTO(name = "Пицца школьная", price = 8000, amount = 1)
                        )
                    )
                )
            )
        )
        val (complexTitle, complexList) = ru.mesh.expressive.data.repository.buildMealTransactionDetails(nonSelectableMultiComplex)
        assertEquals("Сок \"Сады Придонья\", Пицца школьная", complexTitle)
        assertEquals(2, complexList.size)
        assertEquals(49.0, complexList[0].priceRub ?: 0.0, 0.01)
        assertEquals(80.0, complexList[1].priceRub ?: 0.0, 0.01)
    }
}
