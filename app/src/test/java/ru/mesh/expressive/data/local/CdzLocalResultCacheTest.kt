package ru.mesh.expressive.data.local

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.remote.CdzAttemptResultResponse

class CdzLocalResultCacheTest {

    private val baseTime = 1_700_000_000_000L

    @Test
    fun `reconcile uses cached result when server has no result yet`() {
        val entry = CdzLocalResultCache.Entry(
            scope = "1",
            materialUuid = "mat-1",
            score = 9,
            maxScore = 10,
            completedAtMs = baseTime,
        )
        val res = CdzLocalResultCache.reconcile(
            cached = entry,
            serverIsDone = false,
            serverNeedsReview = false,
            serverScoreText = null,
            nowMs = baseTime + 5_000L,
        )
        assertTrue(res is CdzLocalResultCache.ReconcileResult.UseCached)
        assertEquals("9/10", (res as CdzLocalResultCache.ReconcileResult.UseCached).entry.scoreText)
    }

    @Test
    fun `reconcile evicts cached result once server reports equal or higher score`() {
        val entry = CdzLocalResultCache.Entry(
            scope = "1",
            materialUuid = "mat-1",
            score = 8,
            maxScore = 10,
            completedAtMs = baseTime,
        )
        val equal = CdzLocalResultCache.reconcile(
            cached = entry,
            serverIsDone = true,
            serverNeedsReview = false,
            serverScoreText = "8/10",
            nowMs = baseTime + 5_000L,
        )
        assertTrue(equal is CdzLocalResultCache.ReconcileResult.EvictAndKeepServer)

        val higher = CdzLocalResultCache.reconcile(
            cached = entry,
            serverIsDone = true,
            serverNeedsReview = false,
            serverScoreText = "10/10",
            nowMs = baseTime + 5_000L,
        )
        assertTrue(higher is CdzLocalResultCache.ReconcileResult.EvictAndKeepServer)
    }

    @Test
    fun `reconcile keeps higher cached score while server still shows older lower score`() {
        val entry = CdzLocalResultCache.Entry(
            scope = "1",
            materialUuid = "mat-1",
            score = 9,
            maxScore = 10,
            completedAtMs = baseTime,
        )
        val res = CdzLocalResultCache.reconcile(
            cached = entry,
            serverIsDone = true,
            serverNeedsReview = false,
            serverScoreText = "5/10",
            nowMs = baseTime + 5_000L,
        )
        assertTrue(res is CdzLocalResultCache.ReconcileResult.UseCached)
    }

    @Test
    fun `reconcile evicts expired entry and scoreless entry when server replies`() {
        val scoreless = CdzLocalResultCache.Entry(
            scope = "1",
            challengeId = "12345",
            score = -1,
            maxScore = -1,
            completedAtMs = baseTime,
        )
        assertTrue(
            CdzLocalResultCache.reconcile(
                cached = scoreless,
                serverIsDone = false,
                serverNeedsReview = true,
                serverScoreText = null,
                nowMs = baseTime + 5_000L,
            ) is CdzLocalResultCache.ReconcileResult.EvictAndKeepServer
        )
        val expired = scoreless.copy(score = 9, maxScore = 10)
        assertTrue(
            CdzLocalResultCache.reconcile(
                cached = expired,
                serverIsDone = false,
                serverNeedsReview = false,
                serverScoreText = null,
                nowMs = baseTime + CdzLocalResultCache.TTL_MS + 1L,
            ) is CdzLocalResultCache.ReconcileResult.EvictAndKeepServer
        )
    }

    @Test
    fun `matches prefers materialUuid and challengeId without cross-matching distinct tests in same hw`() {
        val entry = CdzLocalResultCache.Entry(
            scope = "1",
            materialUuid = "mat-a",
            homeworkEntryId = 100L,
            challengeId = "555",
        )
        assertTrue(entry.matches("MAT-A", 999L, null))
        assertTrue(entry.matches(null, null, "555"))
        assertFalse(entry.matches("mat-b", 100L, "666"))
        assertNull(CdzLocalResultCache.parseServerScore("done"))
        assertEquals(7.5, CdzLocalResultCache.parseServerScore("7,5/10")!!, 0.001)
    }

    @Test
    fun `cookie jar detects Session-Id-External case-insensitively across multiple headers`() {
        assertTrue(CdzCookieJar.hasSessionCookies(mapOf("session-id-external" to "abc")))
        assertTrue(
            CdzCookieJar.hasSessionCookiesInAny(
                listOf(null, "aupd_token=xyz", "foo=bar; Session-Id-External=ok; path=/")
            )
        )
        assertFalse(CdzCookieJar.hasSessionCookiesInAny(listOf("aupd_token=xyz", "Session-Id-External= ")))
    }

    @Test
    fun `CdzAttemptResultResponse deserializes JsonNull user_answer and feedback safely`() {
        val json = """
            {
              "attempt_info": { "got_score": 0, "max_score": 10 },
              "groups_context_info": null,
              "results": [
                {
                  "test_group_num": 0,
                  "challenge_tasks": [
                    {
                      "id": 1,
                      "answer": null,
                      "user_answer": null,
                      "answer_feedback": null,
                      "score": 0,
                      "max_score": 10
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = Gson().fromJson(json, CdzAttemptResultResponse::class.java)
        val task = parsed.results!!.first().tasks!!.first()
        assertTrue(task.userAnswer == null || task.userAnswer!!.isJsonNull)
        assertTrue(task.answer == null || task.answer!!.isJsonNull)
        assertTrue(task.feedback == null || task.feedback!!.isJsonNull)
        assertTrue(parsed.groupsContextInfo == null || parsed.groupsContextInfo!!.isJsonNull)
    }
}
