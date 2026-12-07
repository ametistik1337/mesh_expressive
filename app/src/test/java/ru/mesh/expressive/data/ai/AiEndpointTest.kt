package ru.mesh.expressive.data.ai

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiEndpointTest {

    @Test
    fun `base url is normalized without endpoint suffixes`() {
        assertEquals(
            "https://api.example.com/v1",
            normalizeAiBaseUrl("https://api.example.com/v1/"),
        )
        assertEquals(
            "https://api.example.com/v1",
            normalizeAiBaseUrl("api.example.com/v1/chat/completions"),
        )
        assertEquals(
            "https://api.example.com/v1",
            normalizeAiBaseUrl("https://api.example.com/v1/models"),
        )
        assertEquals("", normalizeAiBaseUrl("   "))
        assertEquals(
            "https://api.deepseek.com",
            normalizeAiBaseUrl("base_url=\"https://api.deepseek.com\""),
        )
        assertEquals(
            "https://api.deepseek.com/v1",
            normalizeAiBaseUrl("  base_url = 'https://api.deepseek.com/v1/chat/completions', "),
        )
        assertTrue(isValidAiBaseUrl("base_url=\"https://api.deepseek.com\""))
        assertFalse(isValidAiBaseUrl("not a url with spaces"))
    }

    @Test
    fun `endpoint without model is not ready`() {
        val endpoint = AiEndpoint(
            id = "id",
            name = "API",
            baseUrl = "https://api.example.com/v1",
        )

        assertFalse(endpoint.isReady())
        assertNull(AiEndpointConfig(endpoints = listOf(endpoint)).activeReadyEndpoint())
    }

    @Test
    fun `first endpoint becomes active and active is not replaced`() {
        val first = AiEndpoint(
            id = "1",
            name = "First",
            baseUrl = "https://first.example.com/v1/",
            model = "model-1",
        )
        val second = AiEndpoint(
            id = "2",
            name = "Second",
            baseUrl = "https://second.example.com/v1",
            model = "model-2",
        )

        var config = AiEndpointConfig()
        config = config.withEndpoint(first)
        assertEquals("1", config.activeId)
        assertEquals("https://first.example.com/v1", config.endpoints.single().baseUrl)

        config = config.withEndpoint(second)
        assertEquals("1", config.activeId)
        assertEquals(2, config.endpoints.size)
    }

    @Test
    fun `deleting active endpoint selects another ready endpoint`() {
        val first = AiEndpoint("1", "First", "https://first.example.com/v1", "", "model-1")
        val second = AiEndpoint("2", "Second", "https://second.example.com/v1", "", "model-2")
        val config = AiEndpointConfig(
            endpoints = listOf(first, second),
            activeId = "1",
        )

        val updated = config.withoutEndpoint("1")

        assertEquals(1, updated.endpoints.size)
        assertEquals("2", updated.activeId)
        assertEquals(second, updated.activeReadyEndpoint())
    }

    @Test
    fun `active endpoint can be switched`() {
        val first = AiEndpoint("1", "First", "https://first.example.com/v1", "", "model-1")
        val second = AiEndpoint("2", "Second", "https://second.example.com/v1", "", "model-2")
        val config = AiEndpointConfig(
            endpoints = listOf(first, second),
            activeId = "1",
        )

        val updated = config.withActive("2")

        assertEquals("2", updated.activeId)
        assertEquals(second, updated.activeReadyEndpoint())
    }

    @Test
    fun `model ids are extracted from data and models responses`() {
        val data = JsonParser.parseString(
            """{"data":[{"id":"model-a"},{"id":"model-b"},{"id":"model-a"}]}"""
        )
        val models = JsonParser.parseString(
            """{"models":[{"id":"model-c"},"model-d"]}"""
        )
        val array = JsonParser.parseString("""["model-e",{"id":"model-f"}]""")

        assertEquals(listOf("model-a", "model-b"), extractAiModelIds(data))
        assertEquals(listOf("model-c", "model-d"), extractAiModelIds(models))
        assertEquals(listOf("model-e", "model-f"), extractAiModelIds(array))
        assertTrue(extractAiModelIds(null).isEmpty())
    }

    @Test
    fun `chat content supports string and text parts`() {
        val string = JsonParser.parseString("\"hello\"")
        val parts = JsonParser.parseString(
            """[{"type":"text","text":"first"},{"type":"text","text":"second"}]"""
        )

        assertEquals("hello", string.contentText())
        assertEquals("first\nsecond", parts.contentText())
        assertNull(JsonParser.parseString("null").contentText())
    }
}
