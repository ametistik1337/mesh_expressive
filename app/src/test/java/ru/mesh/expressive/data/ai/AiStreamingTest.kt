package ru.mesh.expressive.data.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiStreamingTest {

    private val decoder = AiSseChunkDecoder()

    @Test
    fun `decodes content delta chunks`() {
        val first = decoder.decode(
            """{"choices":[{"delta":{"role":"assistant","content":"При"}}]}"""
        )
        val second = decoder.decode(
            """{"choices":[{"delta":{"content":"вет"},"finish_reason":null}]}"""
        )

        assertEquals("При", first.text)
        assertEquals("вет", second.text)
        assertFalse(first.done)
    }

    @Test
    fun `decodes full message fallback inside stream`() {
        val chunk = decoder.decode(
            """{"choices":[{"message":{"role":"assistant","content":"готовый ответ"}}]}"""
        )

        assertEquals("готовый ответ", chunk.text)
    }

    @Test
    fun `decodes array content and done marker`() {
        val chunk = decoder.decode(
            """{"choices":[{"delta":{"content":[{"type":"text","text":"A"},{"type":"text","text":"B"}]}}]}"""
        )
        val done = decoder.decode("[DONE]")

        assertEquals("AB", chunk.text)
        assertTrue(done.done)
    }

    @Test
    fun `returns api error from stream chunk`() {
        val error = decoder.decode(
            """{"error":{"message":"invalid api key"}}"""
        )

        assertEquals("invalid api key", error.error)
        assertNull(error.text)
    }

    @Test
    fun `ignores metadata chunks without text`() {
        val chunk = decoder.decode(
            """{"choices":[{"delta":{"role":"assistant"},"finish_reason":"stop"}]}"""
        )

        assertNull(chunk.text)
        assertTrue(chunk.done)
    }
}
