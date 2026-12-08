package ru.mesh.expressive.data.remote

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObrkartaApiTest {

    private fun parse(json: String): List<ObrkartaChild> =
        ObrkartaApi.parseChildren(JsonParser.parseString(json).asJsonObject)

    @Test
    fun `parses contracts, names, balances and primary card`() {
        val children = parse(
            """
            {
              "success": true,
              "data": {
                "popup": { "contractId": 0, "needChangePassword": false },
                "contracts": [
                  {
                    "contractId": 1234567,
                    "firstName": "Иван",
                    "lastName": "Иванов",
                    "middleName": "Иванович",
                    "balance": 12345,
                    "cards": [
                      { "type": 2, "number": "1234567890" },
                      { "type": 1, "number": "0123456789", "balance": 12345 }
                    ]
                  }
                ]
              }
            }
            """.trimIndent()
        )

        assertEquals(1, children.size)
        val child = children.first()
        assertEquals("1234567", child.contractId)
        assertEquals("Иван Иванов Иванович", child.displayName)
        assertEquals(12345L, child.balanceKopecks)
        assertEquals(2, child.cards.size)
        assertEquals("0123456789", child.primaryCard?.number)
    }

    @Test
    fun `accepts numeric strings and missing optional fields`() {
        val children = parse(
            """
            {
              "data": {
                "contracts": [
                  {
                    "contractId": "7654321",
                    "firstName": "Анна",
                    "lastName": "Петрова",
                    "balance": "900,50",
                    "cards": [ { "type": "1", "number": 9876543210 } ]
                  }
                ]
              }
            }
            """.trimIndent()
        )

        assertEquals(1, children.size)
        val child = children.first()
        assertEquals("7654321", child.contractId)
        assertEquals("Анна Петрова", child.displayName)
        assertEquals(900L, child.balanceKopecks)
        assertEquals("9876543210", child.primaryCard?.number)
    }

    @Test
    fun `returns empty list when account has no contracts`() {
        assertTrue(parse("""{"success":true,"data":{"contracts":[]}}""").isEmpty())
        assertTrue(parse("""{"success":true,"data":{}}""").isEmpty())
        assertTrue(parse("""{"success":true}""").isEmpty())
    }

    @Test
    fun `falls back to default name and no card`() {
        val children = parse(
            """
            {"data":{"contracts":[{"contractId":1}]}}
            """.trimIndent()
        )
        assertEquals(1, children.size)
        assertEquals("Ученик", children.first().displayName)
        assertNull(children.first().primaryCard)
        assertNull(children.first().balanceKopecks)
    }
}
