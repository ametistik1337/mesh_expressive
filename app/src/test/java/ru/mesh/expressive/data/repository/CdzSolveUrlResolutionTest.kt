package ru.mesh.expressive.data.repository

import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class CdzSolveUrlResolutionTest {

    @Test
    fun `challengeOf extracts challenge id from exam webtests and bare challenge paths`() {
        assertEquals("987654", CdzSolveClient.challengeOf("https://uchebnik.mos.ru/exam/challenge/987654?context=abc"))
        assertEquals("12345", CdzSolveClient.challengeOf("https://uchebnik.mos.ru/webtests/exam/challenge/12345"))
        assertEquals("555", CdzSolveClient.challengeOf("https://uchebnik.mos.ru/challenge/555"))
        assertNull(CdzSolveClient.challengeOf("https://uchebnik.mos.ru/cms/materials/uuid-1/launch"))
    }

    @Test
    fun `derivePageUrl preserves existing query on activity_url without double question mark`() {
        val launcher = "https://school.mos.ru/api/launcher/v1/launch" +
            "?activity_url=https%3A%2F%2Fuchebnik.mos.ru%2Fexam%2Fchallenge%2F777%3Fcontext%3Dctx1" +
            "&registration=reg2"
        val derived = CdzSolveClient.derivePageUrl(launcher)
        assertEquals(
            "https://uchebnik.mos.ru/exam/challenge/777?context=ctx1&registration=reg2",
            derived
        )
    }

    @Test
    fun `cmsMaterialLaunchCandidate converts cms view url to launch url keeping query`() {
        assertEquals(
            "https://uchebnik.mos.ru/cms/materials/3f7a8cc9-8b4f-764e-e18f-136c843461ee/launch?foo=1",
            CdzSolveClient.cmsMaterialLaunchCandidate(
                "https://uchebnik.mos.ru/cms/materials/3f7a8cc9-8b4f-764e-e18f-136c843461ee/view?foo=1"
            )
        )
        assertNull(
            CdzSolveClient.cmsMaterialLaunchCandidate(
                "https://uchebnik.mos.ru/cms/materials/3f7a8cc9-8b4f-764e-e18f-136c843461ee/launch"
            )
        )
    }

    @Test
    fun `isResolvableNativeUrl recognizes launcher cms materials and specification routes`() {
        assertTrue(CdzSolveClient.isResolvableNativeUrl("https://school.mos.ru/api/launcher/v1/launch?activity_url=https%3A%2F%2Fuchebnik.mos.ru%2Fcms%2Fmaterials%2Fabc%2Flaunch"))
        assertTrue(CdzSolveClient.isResolvableNativeUrl("https://uchebnik.mos.ru/cms/materials/abc-12345678/view"))
        assertTrue(CdzSolveClient.isResolvableNativeUrl("https://uchebnik.mos.ru/webtests/exam/specification/445566"))
        assertFalse(CdzSolveClient.isResolvableNativeUrl("https://school.mos.ru/attachments/files/123.pdf"))
    }

    @Test
    fun `extractNativeTargetFromBody extracts challenge from json html and specification metadata`() {
        val fromJsonChallengeId = CdzSolveClient.extractNativeTargetFromBody(
            """{"challenge_id": 456789}""",
            "https://uchebnik.mos.ru/cms/api/v5/materials/uuid-1"
        )
        assertEquals("https://uchebnik.mos.ru/exam/challenge/456789", fromJsonChallengeId)

        val fromSpecMeta = CdzSolveClient.extractNativeTargetFromBody(
            """{"custom_meta": {"test_specification_id": 889900}}""",
            "https://uchebnik.mos.ru/cms/api/v5/materials/uuid-1"
        )
        assertEquals(
            "https://uchebnik.mos.ru/webtests/exam/rest/secure/challenge/specification/889900/preview?mode=default",
            fromSpecMeta
        )

        val fromHtml = CdzSolveClient.extractNativeTargetFromBody(
            """<script>window.location.href="/exam/challenge/321654?sharing_key=sk"</script>""",
            "https://uchebnik.mos.ru/cms/materials/uuid-1/launch"
        )
        assertEquals("https://uchebnik.mos.ru/exam/challenge/321654?sharing_key=sk", fromHtml)
    }

    @Test
    fun `mergeQueryParamsIfMissing appends missing LRS parameters without duplicating existing ones`() {
        val merged = CdzSolveClient.mergeQueryParamsIfMissing(
            targetUrl = "https://uchebnik.mos.ru/exam/challenge/100?context=newCtx",
            sourceUrl = "https://school.mos.ru/api/launcher/v1/launch?activity_url=ignored&context=oldCtx&registration=reg1"
        )
        assertEquals(
            "https://uchebnik.mos.ru/exam/challenge/100?context=newCtx&registration=reg1",
            merged
        )
    }

    @Test
    fun `decodeQueryParam handles single and double URL encoding for actor`() {
        val rawDoubleEncoded = "%257B%2522objectType%2522%253A%2522Agent%2522%257D"
        assertEquals("{\"objectType\":\"Agent\"}", CdzSolveClient.decodeQueryParam(rawDoubleEncoded))

        val url = "https://uchebnik.mos.ru/exam/challenge/100?actor=$rawDoubleEncoded&registration=r1"
        assertEquals("{\"objectType\":\"Agent\"}", CdzSolveClient.queryParamFromUrl(url, "actor"))
    }

    @Test
    fun `extractNativeTargetFromBody extracts cms launch url from launcher html`() {
        val html = """
            <div id="activity-launch" data-activity-url="/cms/materials/3f7a8cc9-8b4f-764e-e18f-136c843461ee/launch?context=jwt1"></div>
        """.trimIndent()
        val extracted = CdzSolveClient.extractNativeTargetFromBody(
            html,
            "https://school.mos.ru/api/launcher/v1/launch"
        )
        assertEquals(
            "https://school.mos.ru/cms/materials/3f7a8cc9-8b4f-764e-e18f-136c843461ee/launch?context=jwt1",
            extracted
        )
    }

    @Test
    fun `buildStartAttemptLrsJson uses clean exam paths and decodes actor`() {
        val url = "https://uchebnik.mos.ru/exam/challenge/42" +
            "?actor=%257B%2522objectType%2522%253A%2522Agent%2522%257D" +
            "&activityId=https%3A%2F%2Fuchebnik.mos.ru%2Fexam%2Fchallenge%2F42" +
            "&registration=reg-1" +
            "&context=ctx-jwt"
        val json = CdzSolveClient.buildStartAttemptLrsJson(
            pageUrl = url,
            challenge = "42",
            regionCode = 77,
            fallbackPersonId = 12345L
        )
        assertNotNull(json)
        assertEquals("{\"objectType\":\"Agent\"}", json!!.get("actorParam").asString)
        assertEquals("reg-1", json.get("registrationParam").asString)
        assertEquals("https://uchebnik.mos.ru/exam/challenge/42/attempt/{attemptId}", json.get("resultOverviewUrl").asString)
        assertEquals("https://uchebnik.mos.ru/exam/challenge/42/context/{assignmentContextId}/attempt/{attemptId}", json.get("resultManagementUrl").asString)
        assertFalse(json.get("contextCorrupted").asBoolean)
    }

    @Test
    fun `executeStartAttemptWithFallback falls back to empty body on HTTP 422 when allowed`() = runBlocking {
        val lrsBody = """{"context":"stale"}""".toRequestBody("application/json".toMediaType())
        val emptyBody = "".toRequestBody(null)
        val contentTypes = mutableListOf<String?>()

        val result = CdzSolveClient.executeStartAttemptWithFallback(
            lrsBody = lrsBody,
            emptyBody = emptyBody,
            allowEmptyFallback = true,
        ) { _, contentType ->
            contentTypes += contentType
            if (contentTypes.size == 1) {
                Response.error(
                    422,
                    """{"status":422,"message":"Ссылка по которой вы перешли недействительна"}"""
                        .toResponseBody("application/json".toMediaType())
                )
            } else {
                Response.success(
                    """{"challenge_attempt_id":777}"""
                        .toResponseBody("application/json".toMediaType())
                )
            }
        }

        assertEquals(listOf("application/json", null), contentTypes)
        assertEquals(777L, result.get("challenge_attempt_id").asLong)
    }

    @Test(expected = CdzInvalidLaunchLinkException::class)
    fun `executeStartAttemptWithFallback throws CdzInvalidLaunchLinkException before fallback when refreshable`() {
        runBlocking {
            val lrsBody = """{"context":"stale"}""".toRequestBody("application/json".toMediaType())
            val emptyBody = "".toRequestBody(null)
            CdzSolveClient.executeStartAttemptWithFallback(
                lrsBody = lrsBody,
                emptyBody = emptyBody,
                allowEmptyFallback = false,
            ) { _, _ ->
                Response.error(
                    422,
                    """{"status":422,"message":"Ссылка по которой вы перешли, недействительна"}"""
                        .toResponseBody("application/json".toMediaType())
                )
            }
        }
    }

    @Test
    fun `executeStartAttemptWithFallback does not mask fallback HTTP 500 with initial 422 link error`() = runBlocking {
        val lrsBody = """{"context":"stale"}""".toRequestBody("application/json".toMediaType())
        val emptyBody = "".toRequestBody(null)
        var calls = 0
        var thrown: CdzSolveException? = null
        try {
            CdzSolveClient.executeStartAttemptWithFallback(
                lrsBody = lrsBody,
                emptyBody = emptyBody,
                allowEmptyFallback = true,
            ) { _, _ ->
                calls++
                if (calls == 1) {
                    Response.error(
                        422,
                        """{"status":422,"message":"Ссылка по которой вы перешли, недействительна"}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                } else {
                    Response.error(
                        500,
                        """{"status":500,"message":"Internal Error"}"""
                            .toResponseBody("application/json".toMediaType())
                    )
                }
            }
        } catch (e: CdzSolveException) {
            thrown = e
        }
        assertNotNull(thrown)
        assertFalse(thrown is CdzInvalidLaunchLinkException)
        assertTrue(thrown!!.message.orEmpty().contains("500"))
    }
}
