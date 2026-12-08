package ru.mesh.expressive.data.repository

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import ru.mesh.expressive.data.local.CdzCookieJar
import ru.mesh.expressive.data.local.CdzSessionBootstrap
import ru.mesh.expressive.data.local.CookieJarStore
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.feature.cdz.CdzTask
import java.io.StringReader
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Нативный клиент для модулей «Облако знаний» (`fizikon_module`, `mes-physicon.mos.ru`).
 *
 * Проходит OAuth `fizicon-cloud`, загружает SCORM-манифест и CourseML-задания,
 * переводит их в [CdzTask] для единого кастомного UI и ИИ-помощника,
 * а ответы отправляет через TinCan API (`mobilev1/resulttc`).
 */
class CdzFizikonClient private constructor(
    private val config: PlayerConfig,
    private val httpClient: OkHttpClient,
    val title: String,
    val tasks: List<CdzTask>,
    private val metas: Map<Long, ItemMeta>,
) {
    val sessionId: Long get() = config.sessionId

    private val scoredResults = LinkedHashMap<Long, Pair<Boolean, Int>>()

    private data class PlayerConfig(
        val userLogin: String,
        val sessionKey: String,
        val sessionId: Long,
        val courseId: String,
        val courseTitle: String,
        val courseManifest: String,
        val contentPath: String,
        val registration: String,
        val apiUrl: String,
        val contextExtensions: JSONObject?,
    )

    private data class ManifestItem(
        val id: String,
        val subtype: String,
        val title: String,
        val points: Int,
        val dir: String,
    )

    private data class ItemMeta(
        val taskId: Long,
        val moduleId: String,
        val subtype: String,
        val maxPoints: Int,
        val validOptionIds: Set<String> = emptySet(),
        val validStrings: List<String> = emptyList(),
        val validMatchPairs: Map<String, String> = emptyMap(),
        val validOrderIds: List<String> = emptyList(),
        val validGroups: Map<String, Set<String>> = emptyMap(),
    )

    suspend fun sendAnswer(taskId: Long, answer: JSONObject) = withContext(Dispatchers.IO) {
        val meta = metas[taskId] ?: throw CdzSolveException("Задание Облака знаний не найдено.")
        val eval = evaluateAnswer(meta, answer)
        scoredResults[taskId] = eval.success to eval.rawScore

        val statement = JSONObject().apply {
            put("context", JSONObject().apply {
                if (config.registration.isNotBlank()) put("registration", config.registration)
                if (config.contextExtensions != null) put("extensions", config.contextExtensions)
            })
            put("module", meta.moduleId)
            put("progress", 100)
            put("timestamp", isoUtcNow())
            put("actor", JSONObject().put("mbox", "mailto:${config.userLogin}"))
            put("verb", JSONObject().put("id", "http://adlnet.gov/expapi/verbs/responded"))
            put("object", JSONObject().put("id", "http://fizikon.ru/${config.courseId}/${meta.moduleId}/"))
            put("result", JSONObject().apply {
                put("score", JSONObject().apply {
                    put("raw", eval.rawScore)
                    put("max", meta.maxPoints)
                    val scaled = if (meta.maxPoints > 0) {
                        (eval.rawScore.toDouble() / meta.maxPoints.toDouble())
                    } else 1.0
                    put("scaled", kotlin.math.round(scaled * 100.0) / 100.0)
                })
                put("success", eval.success)
                put("completion", true)
                put("response", eval.responseJson.toString())
                put("duration", "PT10S")
                put("category", meta.subtype)
            })
        }
        postResultTc(statement)
    }

    suspend fun completeAttempt(): JSONObject = withContext(Dispatchers.IO) {
        val totalMax = metas.values.sumOf { it.maxPoints }.coerceAtLeast(1)
        val totalRaw = scoredResults.values.sumOf { it.second }
        val scaled = kotlin.math.round((totalRaw.toDouble() / totalMax.toDouble()) * 100.0) / 100.0

        val statement = JSONObject().apply {
            put("context", JSONObject().apply {
                if (config.registration.isNotBlank()) put("registration", config.registration)
                if (config.contextExtensions != null) put("extensions", config.contextExtensions)
            })
            put("timestamp", isoUtcNow())
            put("actor", JSONObject().put("mbox", "mailto:${config.userLogin}"))
            put("verb", JSONObject().put("id", "http://adlnet.gov/expapi/verbs/completed"))
            put("object", JSONObject().put("id", "http://fizikon.ru/${config.courseId}"))
            put("result", JSONObject().apply {
                put("duration", "PT60S")
                put("score", JSONObject().apply {
                    put("raw", totalRaw)
                    put("max", totalMax)
                    put("scaled", scaled)
                })
            })
        }
        postResultTc(statement)
        JSONObject().apply {
            put("raw", totalRaw)
            put("max", totalMax)
            put("scaled", scaled)
        }
    }

    private fun postResultTc(statement: JSONObject) {
        val apiBase = config.apiUrl.trimEnd('/') + "/"
        val url = "${apiBase}mobilev1/resulttc"
        val envelope = JSONObject().apply {
            put("method", "POST")
            put("url", "/statements")
            put("content", JSONArray().put(statement))
        }
        val dataStr = envelope.toString()
        val key = sha256Hex("${config.sessionKey}$url${config.userLogin}$dataStr")
        val body = FormBody.Builder()
            .add("uid", config.userLogin)
            .add("data", dataStr)
            .add("key", key)
            .build()
        val req = Request.Builder()
            .url(url)
            .post(body)
            .header("Origin", "https://mes-physicon.mos.ru")
            .header("Referer", "https://mes-physicon.mos.ru/")
            .header("User-Agent", UA)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw CdzSolveException("Не удалось сохранить ответ Облака знаний (HTTP ${resp.code}).")
            }
            val parsed = runCatching { JSONObject(text) }.getOrNull()
            if (parsed?.optString("result") == "Error") {
                val msg = parsed.optString("errorMessage").ifBlank { "Ошибка сервера Облака знаний" }
                throw CdzSolveException(msg)
            }
        }
    }

    private data class EvalResult(val success: Boolean, val rawScore: Int, val responseJson: JSONObject)

    private fun evaluateAnswer(meta: ItemMeta, answer: JSONObject): EvalResult {
        val type = answer.optString("@answer_type")
        val isCorrect = when (type) {
            "answer/single" -> {
                val id = answer.optString("id")
                id.isNotBlank() && id in meta.validOptionIds
            }
            "answer/multiple" -> {
                val arr = answer.optJSONArray("ids") ?: JSONArray()
                val chosen = (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }.toSet()
                chosen.isNotEmpty() && chosen == meta.validOptionIds
            }
            "answer/string", "answer/string/multiple" -> {
                val arr = answer.optJSONArray("string") ?: JSONArray()
                val text = (0 until arr.length()).firstOrNull()?.let { arr.optString(it) }.orEmpty().trim()
                text.isNotBlank() && meta.validStrings.any { it.equals(text, ignoreCase = true) }
            }
            "answer/number" -> {
                val num = answer.optString("number").trim().replace(',', '.')
                num.isNotBlank() && meta.validStrings.any {
                    it.trim().replace(',', '.').equals(num, ignoreCase = true)
                }
            }
            "answer/order" -> {
                val arr = answer.optJSONArray("ids_order") ?: JSONArray()
                val order = (0 until arr.length()).map { arr.optString(it) }
                order.isNotEmpty() && order == meta.validOrderIds
            }
            "answer/match" -> {
                val obj = answer.optJSONObject("match") ?: JSONObject()
                val pairs = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val arr = obj.optJSONArray(k)
                    if (arr != null && arr.length() > 0) pairs[k] = arr.optString(0)
                }
                pairs.isNotEmpty() && pairs == meta.validMatchPairs
            }
            else -> false
        }
        val raw = if (isCorrect) meta.maxPoints else 0
        val payloadObj = JSONObject().apply {
            put("answer", answer.toString())
        }
        val responseJson = JSONObject().apply {
            put("state", "answered")
            put("result", if (isCorrect) "correct" else "incorrect")
            put("payload", payloadObj)
        }
        return EvalResult(isCorrect, raw, responseJson)
    }

    companion object {
        private const val UA = "Mozilla/5.0 (X11; Linux x86_64; rv:160.0) Gecko/20100101 Firefox/160.0"

        fun isFizikonUrl(url: String): Boolean {
            fun matches(candidate: String): Boolean {
                val low = candidate.lowercase(Locale.ROOT)
                return low.contains("mes-physicon.mos.ru") ||
                    low.contains("physicon") ||
                    low.contains("oblakoz") ||
                    low.contains("fizikon")
            }
            if (matches(url)) return true
            val derived = CdzSolveClient.derivePageUrl(url)
            return derived != null && matches(derived)
        }

        suspend fun open(
            context: Context,
            sessionManager: SessionManager,
            startUrl: String,
        ): CdzFizikonClient = withContext(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .addInterceptor(ru.mesh.expressive.data.remote.OAuthManager.createEpermFallbackInterceptor(sessionManager))
                .connectTimeout(25, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .writeTimeout(25, TimeUnit.SECONDS)
                .build()

            val jar = LinkedHashMap<String, String>()
            jar.putAll(CookieJarStore.collect(context, sessionManager))
            val schoolToken = sessionManager.authToken
                ?.removePrefix("Bearer ")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: jar["aet"]
                ?: jar["auth_token"]
                ?: throw CdzSolveException("Нет токена МЭШ. Войдите заново.")

            val physUrl = resolvePhysiconUrl(client, jar, schoolToken, startUrl)
            val html = loadPhysiconPlayerHtml(client, jar, schoolToken, physUrl)
            val cfg = parsePlayerConfig(html)

            val manifestXml = fetchText(client, cfg.courseManifest)
                ?: throw CdzSolveException("Не удалось загрузить манифест Облака знаний.")
            val manifestItems = parseManifest(manifestXml)
            if (manifestItems.isEmpty()) {
                throw CdzSolveException("В модуле Облака знаний не найдено заданий.")
            }

            val tasks = mutableListOf<CdzTask>()
            val metas = LinkedHashMap<Long, ItemMeta>()
            val baseContent = cfg.contentPath.trimEnd('/') + "/" + cfg.courseId + "/content/"

            manifestItems.forEachIndexed { index, item ->
                val jsUrl = "$baseContent${item.dir}/${item.dir}.js"
                val rawJs = fetchText(client, jsUrl) ?: return@forEachIndexed
                val decodedXml = decodeImumkJs(rawJs) ?: return@forEachIndexed
                val taskId = item.dir.toLongOrNull() ?: (index + 1L)
                val converted = convertXmlToCdzTask(
                    xml = decodedXml,
                    taskId = taskId,
                    order = index,
                    manifestItem = item,
                    itemBaseUrl = "$baseContent${item.dir}/",
                )
                if (converted != null) {
                    tasks += converted.first
                    metas[taskId] = converted.second
                }
            }

            if (tasks.isEmpty()) {
                throw CdzSolveException("Не удалось разобрать задания Облака знаний. Откройте в браузере.")
            }

            CdzFizikonClient(
                config = cfg,
                httpClient = client,
                title = cfg.courseTitle.ifBlank { "Облако знаний" },
                tasks = tasks,
                metas = metas,
            )
        }

        private suspend fun resolvePhysiconUrl(
            client: OkHttpClient,
            jar: MutableMap<String, String>,
            schoolToken: String,
            startUrl: String,
        ): String {
            if (startUrl.contains("mes-physicon.mos.ru")) {
                return sanitizeActivityId(startUrl)
            }

            var eomToken = jar["aupd_token"]?.takeIf { it.isNotBlank() }
            if (eomToken.isNullOrBlank() || !CdzCookieJar.hasSessionCookies(jar)) {
                val boot = CdzSessionBootstrap.bootstrap(jar, client)
                if (boot != null) {
                    jar.putAll(boot.cookies)
                    if (!boot.token.isNullOrBlank()) eomToken = boot.token
                }
            }
            val token = eomToken ?: schoolToken
            val profileId = extractEomProfileId(token)

            val launchPageUrl = if (startUrl.contains("/launcher/api/v1/launch") || startUrl.contains("/launcher/api/v2/launch")) {
                startUrl
            } else {
                val cmsUrl = extractCmsUrlFromLauncher(startUrl) ?: startUrl
                val req = Request.Builder()
                    .url(cmsUrl)
                    .get()
                    .header("Auth-Token", token)
                    .apply { if (profileId.isNotBlank()) header("Profile-Id", profileId) }
                    .apply { if (jar.isNotEmpty()) header("Cookie", CdzCookieJar.header(jar)) }
                    .header("User-Agent", UA)
                    .build()
                client.newCall(req).execute().use { resp ->
                    resp.header("Location")?.let { resolveUri(cmsUrl, it) }
                        ?: throw CdzSolveException("Не удалось получить ссылку запуска Облака знаний (HTTP ${resp.code}).")
                }
            }

            val urlEndpoint = when {
                launchPageUrl.contains("/v2/launch") -> launchPageUrl.replace("/v2/launch", "/v2/url")
                launchPageUrl.contains("/v1/launch") -> launchPageUrl.replace("/v1/launch", "/v1/url")
                else -> launchPageUrl
            }
            val req2 = Request.Builder()
                .url(urlEndpoint)
                .get()
                .header("Authorization", "Bearer $token")
                .apply { if (profileId.isNotBlank()) header("Profile-Id", profileId) }
                .apply { if (jar.isNotEmpty()) header("Cookie", CdzCookieJar.header(jar)) }
                .header("User-Agent", UA)
                .build()
            val physUrl = client.newCall(req2).execute().use { resp ->
                val body = resp.body?.string().orEmpty().trim()
                if (!resp.isSuccessful || !body.startsWith("http")) {
                    throw CdzSolveException("Не удалось получить URL курса Облака знаний (HTTP ${resp.code}).")
                }
                body
            }
            return sanitizeActivityId(physUrl)
        }

        private fun loadPhysiconPlayerHtml(
            client: OkHttpClient,
            jar: MutableMap<String, String>,
            schoolToken: String,
            physUrl: String,
        ): String {
            var current = physUrl
            val physCookies = LinkedHashMap<String, String>()
            for (hop in 0 until 12) {
                val normalized = if (current.contains("school.mos.ru/v1/oauth/authorize")) {
                    current.replace("school.mos.ru/v1/oauth/authorize", "school.mos.ru/v1/oauth/sudir/authorize")
                } else current
                val host = runCatching { URI(normalized).host.orEmpty() }.getOrDefault("")
                val reqBuilder = Request.Builder()
                    .url(normalized)
                    .get()
                    .header("User-Agent", UA)
                    .header("Accept", "text/html,application/xhtml+xml,*/*")

                if (host.contains("school.mos.ru") || host.contains("login.mos.ru")) {
                    reqBuilder.header("Authorization", "Bearer $schoolToken")
                    reqBuilder.header("Cookie", "aet=$schoolToken; auth_token=$schoolToken")
                } else if (host.contains("mes-physicon.mos.ru") && physCookies.isNotEmpty()) {
                    reqBuilder.header("Cookie", physCookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
                }

                val (code, loc, body) = client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (host.contains("mes-physicon.mos.ru")) {
                        resp.headers("Set-Cookie").forEach { setCookie ->
                            val pair = setCookie.substringBefore(';').trim()
                            val k = pair.substringBefore('=').trim()
                            val v = pair.substringAfter('=', "").trim()
                            if (k.isNotBlank()) physCookies[k] = v
                        }
                    }
                    Triple(resp.code, resp.header("Location"), resp.body?.string().orEmpty())
                }

                if (!loc.isNullOrBlank()) {
                    current = resolveUri(normalized, loc)
                    continue
                }
                val meta = CdzSessionBootstrap.metaRefreshUrl(body)
                if (!meta.isNullOrBlank()) {
                    current = resolveUri(normalized, meta)
                    continue
                }
                if (code !in 200..299) {
                    throw CdzSolveException("Ошибка загрузки Облака знаний (HTTP $code).")
                }
                return body
            }
            throw CdzSolveException("Слишком много редиректов при входе в Облако знаний.")
        }

        private fun parsePlayerConfig(html: String): PlayerConfig {
            val match = Regex("""var\s+data\s*=\s*(\{.*?\});""", setOf(RegexOption.DOT_MATCHES_ALL)).find(html)
                ?: throw CdzSolveException("Не найдена конфигурация плеера Облака знаний. Откройте в браузере.")
            val obj = JSONObject(match.groupValues[1])
            val error = obj.optString("error").takeIf { it.isNotBlank() && it != "null" }
            if (error != null) throw CdzSolveException(error)
            return PlayerConfig(
                userLogin = obj.optString("userLogin"),
                sessionKey = obj.optString("sessionKey"),
                sessionId = obj.optLong("sessionId"),
                courseId = obj.optString("courseID"),
                courseTitle = obj.optString("courseTitle"),
                courseManifest = obj.optString("courseManifest"),
                contentPath = obj.optString("contentPath"),
                registration = obj.optString("registration"),
                apiUrl = obj.optString("API_URL").ifBlank { "https://appmes.oblakoz.ru/api/" },
                contextExtensions = obj.optJSONObject("contextExtensions"),
            )
        }

        private fun parseManifest(manifestJs: String): List<ManifestItem> {
            val xmlStart = manifestJs.indexOf("<?xml")
            val xmlEnd = manifestJs.lastIndexOf("</manifest>")
            if (xmlStart < 0 || xmlEnd < 0) return emptyList()
            val xml = manifestJs.substring(xmlStart, xmlEnd + "</manifest>".length)
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                .parse(InputSource(StringReader(xml)))

            val resMap = LinkedHashMap<String, String>()
            val resNodes = doc.getElementsByTagName("resource")
            for (i in 0 until resNodes.length) {
                val el = resNodes.item(i) as? Element ?: continue
                val id = el.getAttribute("identifier")
                val href = el.getAttribute("href")
                if (id.isNotBlank() && href.isNotBlank()) {
                    resMap[id] = href.substringBefore('/')
                }
            }

            val items = mutableListOf<ManifestItem>()
            val itemNodes = doc.getElementsByTagName("item")
            for (i in 0 until itemNodes.length) {
                val el = itemNodes.item(i) as? Element ?: continue
                val id = el.getAttribute("identifier")
                val ref = el.getAttribute("identifierref").ifBlank { id }
                val subtype = el.getAttribute("subtype")
                val dir = resMap[ref] ?: continue
                val points = el.getAttribute("point").toIntOrNull()?.coerceAtLeast(1) ?: 1
                var title = ""
                for (j in 0 until el.childNodes.length) {
                    val child = el.childNodes.item(j)
                    if (child.nodeType == Node.ELEMENT_NODE && child.nodeName == "title") {
                        title = child.textContent.orEmpty().trim()
                        break
                    }
                }
                items += ManifestItem(id, subtype, title, points, dir)
            }
            return items
        }

        internal fun decodeImumkJs(rawJs: String): String? {
            val start = rawJs.indexOf("='")
            val end = rawJs.lastIndexOf("';")
            if (start < 0 || end <= start + 2) return null
            val encoded = rawJs.substring(start + 2, end)
            if (encoded.startsWith("<?xml") || encoded.trimStart().startsWith("<")) return encoded
            val sb = StringBuilder(encoded.length)
            for (ch in encoded) {
                val code = ch.code
                val decoded = when {
                    code in 42..127 -> (code - 1).toChar()
                    code in 1039..1102 -> (code + 1).toChar()
                    else -> ch
                }
                sb.append(decoded)
            }
            return sb.toString().replace("&#x5B;", "[")
        }

        private fun convertXmlToCdzTask(
            xml: String,
            taskId: Long,
            order: Int,
            manifestItem: ManifestItem,
            itemBaseUrl: String,
        ): Pair<CdzTask, ItemMeta>? {
            val doc = runCatching {
                DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(InputSource(StringReader(xml)))
            }.getOrNull() ?: return null

            val root = doc.documentElement
            val subtype = root.getAttribute("subtype").ifBlank { manifestItem.subtype }

            val qElements = JSONArray()
            val condNode = doc.getElementsByTagName("conditions").item(0) as? Element
            if (condNode != null) {
                val imgs = condNode.getElementsByTagName("object")
                for (i in 0 until imgs.length) {
                    val imgEl = imgs.item(i) as? Element ?: continue
                    val file = imgEl.getAttribute("file").trim()
                    if (file.isNotBlank() && (file.endsWith(".jpg", true) || file.endsWith(".png", true) || file.endsWith(".jpeg", true) || file.endsWith(".webp", true))) {
                        qElements.put(JSONObject().apply {
                            put("type", "content/image")
                            put("url", itemBaseUrl + file)
                        })
                    }
                }
                val condText = extractReadableText(condNode)
                if (condText.isNotBlank()) {
                    qElements.put(JSONObject().apply {
                        put("type", "content/text")
                        put("text", condText)
                    })
                }
            }

            when (subtype) {
                "singlechoice", "multichoice" -> {
                    val choiceEl = doc.getElementsByTagName("choice").item(0) as? Element ?: return null
                    val multiple = choiceEl.getAttribute("multiple").equals("yes", ignoreCase = true) || subtype == "multichoice"
                    val cdzType = if (multiple) "answer/multiple" else "answer/single"
                    val options = JSONArray()
                    val validIds = linkedSetOf<String>()
                    val variants = choiceEl.getElementsByTagName("variant")
                    for (i in 0 until variants.length) {
                        val vEl = variants.item(i) as? Element ?: continue
                        val optId = "opt_${taskId}_$i"
                        if (vEl.getAttribute("valid").equals("true", ignoreCase = true)) {
                            validIds += optId
                        }
                        val vTextEl = vEl.getElementsByTagName("varianttext").item(0) as? Element
                        val text = if (vTextEl != null) extractReadableText(vTextEl) else extractReadableText(vEl)
                        options.put(JSONObject().apply {
                            put("id", optId)
                            put("text", text)
                            put("type", "option_type/default")
                        })
                    }
                    val answerObj = JSONObject().apply {
                        put("@answer_type", cdzType)
                        put("options", options)
                    }
                    val task = CdzTask(taskId, 0, order, cdzType, qElements, answerObj, null)
                    val meta = ItemMeta(taskId, manifestItem.dir, subtype, manifestItem.points, validOptionIds = validIds)
                    return task to meta
                }
                "stringanswer", "valueanswer" -> {
                    val tag = if (subtype == "valueanswer") "valueanswer" else "stringanswer"
                    val ansEl = doc.getElementsByTagName(tag).item(0) as? Element ?: return null
                    val pre = (ansEl.getElementsByTagName("preunit").item(0) as? Element)?.let { extractReadableText(it) }.orEmpty()
                    val post = (ansEl.getElementsByTagName("postunit").item(0) as? Element)?.let { extractReadableText(it) }.orEmpty()
                    if (pre.isNotBlank() || post.isNotBlank()) {
                        val promptLine = buildString {
                            if (pre.isNotBlank()) append(pre.trimEnd()).append(' ')
                            append("[_____]")
                            if (post.isNotBlank()) append(' ').append(post.trimStart())
                        }
                        qElements.put(JSONObject().apply {
                            put("type", "content/text")
                            put("text", promptLine)
                        })
                    }
                    val validStrings = mutableListOf<String>()
                    val answers = ansEl.getElementsByTagName("answer")
                    for (i in 0 until answers.length) {
                        val aEl = answers.item(i) as? Element ?: continue
                        if (!aEl.getAttribute("valid").equals("false", ignoreCase = true)) {
                            val strNodes = aEl.getElementsByTagName("string")
                            for (j in 0 until strNodes.length) {
                                val valStr = strNodes.item(j).textContent.orEmpty().trim()
                                if (valStr.isNotBlank()) validStrings += valStr
                            }
                            val valNodes = aEl.getElementsByTagName("value")
                            for (j in 0 until valNodes.length) {
                                val valStr = valNodes.item(j).textContent.orEmpty().trim()
                                if (valStr.isNotBlank()) validStrings += valStr
                            }
                        }
                    }
                    val cdzType = if (subtype == "valueanswer") "answer/number" else "answer/string"
                    val answerObj = JSONObject().put("@answer_type", cdzType)
                    val task = CdzTask(taskId, 0, order, cdzType, qElements, answerObj, null)
                    val meta = ItemMeta(taskId, manifestItem.dir, subtype, manifestItem.points, validStrings = validStrings)
                    return task to meta
                }
                else -> {
                    // Fallback: show readable question as free text if unsupported interactive subtype
                    if (qElements.length() == 0 && manifestItem.title.isNotBlank()) {
                        qElements.put(JSONObject().apply {
                            put("type", "content/text")
                            put("text", manifestItem.title)
                        })
                    }
                    val answerObj = JSONObject().put("@answer_type", "answer/string")
                    val task = CdzTask(taskId, 0, order, "answer/string", qElements, answerObj, null)
                    val meta = ItemMeta(taskId, manifestItem.dir, subtype, manifestItem.points)
                    return task to meta
                }
            }
        }

        private fun extractReadableText(element: Element): String {
            val sb = StringBuilder()
            fun walk(node: Node) {
                when (node.nodeType) {
                    Node.TEXT_NODE -> {
                        sb.append(node.nodeValue.orEmpty().replace('\u00A0', ' '))
                    }
                    Node.ELEMENT_NODE -> {
                        val name = node.nodeName.lowercase(Locale.ROOT)
                        if (name == "object" || name == "caption" || name == "comment") return
                        val isBlock = name == "p" || name == "br" || name == "li"
                        if (isBlock && sb.isNotEmpty() && !sb.endsWith("\n")) {
                            sb.append('\n')
                        }
                        val children = node.childNodes
                        for (i in 0 until children.length) {
                            walk(children.item(i))
                        }
                        if (isBlock && sb.isNotEmpty() && !sb.endsWith("\n")) {
                            sb.append('\n')
                        }
                    }
                }
            }
            walk(element)
            return sb.toString()
                .replace(Regex("[ \t]+"), " ")
                .replace(Regex(" ?\n ?"), "\n")
                .replace(Regex("\n{3,}"), "\n\n")
                .trim()
        }

        private fun extractCmsUrlFromLauncher(startUrl: String): String? {
            val query = startUrl.substringAfter('?', "")
            if (query.isBlank()) return null
            val params = LinkedHashMap<String, String>()
            query.split('&').forEach { pair ->
                if (pair.isBlank()) return@forEach
                val k = runCatching { URLDecoder.decode(pair.substringBefore('='), "UTF-8") }.getOrNull()
                val v = runCatching { URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8") }.getOrNull()
                if (!k.isNullOrBlank() && v != null) params[k] = v
            }
            val activity = params.remove("activity_url")?.takeIf {
                it.startsWith("http://") || it.startsWith("https://")
            } ?: return null
            val rest = params.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            return activity + if (rest.isBlank()) "" else "?$rest"
        }

        private fun sanitizeActivityId(url: String): String {
            return runCatching {
                val uri = URI(url)
                val rawQuery = uri.rawQuery ?: return url
                val params = rawQuery.split('&').mapNotNull { pair ->
                    val k = URLDecoder.decode(pair.substringBefore('='), "UTF-8")
                    val v = URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
                    if (k.isBlank()) null else k to v
                }.toMap(LinkedHashMap())
                val act = params["activityId"]
                if (act != null && act.contains('?')) {
                    params["activityId"] = act.substringBefore('?')
                }
                val rebuilt = params.entries.joinToString("&") { (k, v) ->
                    "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
                }
                URI(uri.scheme, uri.authority, uri.path, null, null).toString() + "?" + rebuilt
            }.getOrDefault(url)
        }

        private fun extractEomProfileId(token: String): String = runCatching {
            val parts = token.split('.')
            if (parts.size < 2) return ""
            val payload = String(Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP))
            val claims = JSONObject(payload)
            val prf = claims.optJSONArray("prf")
            if (prf != null && prf.length() > 0) {
                for (i in 0 until prf.length()) {
                    val p = prf.optJSONObject(i) ?: continue
                    if (p.optString("type") == "student") return p.optString("id")
                }
                return prf.optJSONObject(0)?.optString("id").orEmpty()
            }
            claims.optJSONObject("prf")?.optString("id").orEmpty()
        }.getOrDefault("")

        private fun fetchText(client: OkHttpClient, url: String): String? {
            if (url.isBlank()) return null
            return runCatching {
                val req = Request.Builder().url(url).get().header("User-Agent", UA).build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) resp.body?.string() else null
                }
            }.getOrNull()
        }

        private fun resolveUri(base: String, ref: String): String = runCatching {
            URI(base).resolve(ref).toString()
        }.getOrDefault(ref)

        private fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }

        private fun isoUtcNow(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            return fmt.format(Date())
        }
    }
}
