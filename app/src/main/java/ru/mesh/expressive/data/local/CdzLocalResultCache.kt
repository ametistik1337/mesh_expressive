package ru.mesh.expressive.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import ru.mesh.expressive.data.model.LessonMaterialItem

/**
 * Локальный кэш недавно завершённых попыток ЦДЗ для карточек ДЗ.
 *
 * Сервер LRS обновляет результат с задержкой. Запись живёт локально, пока
 * сервер не вернёт актуальный результат (после чего автоматически удаляется),
 * либо до истечения [TTL_MS].
 */
object CdzLocalResultCache {

    private const val PREFS_NAME = "cdz_local_results"
    private const val KEY_ENTRIES = "entries_v1"
    internal const val TTL_MS = 24L * 60L * 60L * 1000L

    private val CHALLENGE_REGEX = Regex("""(?:/webtests)?(?:/exam)?/challenge/([0-9]+)""")
    private val SCORE_REGEX = Regex("""^\s*([0-9]+(?:[.,][0-9]+)?)\s*/\s*([0-9]+(?:[.,][0-9]+)?)\s*$""")

    data class Entry(
        val scope: String,
        val materialUuid: String? = null,
        val homeworkEntryId: Long? = null,
        val challengeId: String? = null,
        val attemptId: Long = 0L,
        val score: Int = -1,
        val maxScore: Int = -1,
        val completedAtMs: Long = 0L,
    ) {
        val scoreText: String?
            get() = if (score >= 0 && maxScore > 0) "$score/$maxScore" else null

        fun matches(
            itemMaterialUuid: String?,
            itemHomeworkEntryId: Long?,
            itemChallengeId: String?,
        ): Boolean {
            val mat = materialUuid?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            val iMat = itemMaterialUuid?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
            if (mat != null && iMat != null && mat == iMat) return true

            val chal = challengeId?.trim()?.takeIf { it.isNotBlank() }
            val iChal = itemChallengeId?.trim()?.takeIf { it.isNotBlank() }
            if (chal != null && iChal != null && chal == iChal) return true

            val hw = homeworkEntryId?.takeIf { it > 0L }
            val iHw = itemHomeworkEntryId?.takeIf { it > 0L }
            // Используем homeworkEntryId как ключ только если у обоих нет materialUuid/challengeId
            // (иначе разные тесты одного ДЗ могли бы совпасть).
            if (hw != null && iHw != null && hw == iHw &&
                (mat == null || iMat == null) &&
                (chal == null || iChal == null)
            ) {
                return true
            }
            return false
        }
    }

    sealed class ReconcileResult {
        data object KeepServer : ReconcileResult()
        data class EvictAndKeepServer(val evicted: Entry) : ReconcileResult()
        data class UseCached(val entry: Entry) : ReconcileResult()
    }

    fun record(
        context: Context,
        sessionManager: SessionManager,
        materialUuid: String? = null,
        homeworkEntryId: Long? = null,
        challengeId: String? = null,
        attemptId: Long = 0L,
        score: Int = -1,
        maxScore: Int = -1,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        val scope = scopeOf(sessionManager)
        val normalizedMat = materialUuid?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
        val normalizedChal = challengeId?.trim()?.takeIf { it.isNotBlank() }
        val normalizedHw = homeworkEntryId?.takeIf { it > 0L }
        if (normalizedMat == null && normalizedChal == null && normalizedHw == null) return

        val entry = Entry(
            scope = scope,
            materialUuid = normalizedMat,
            homeworkEntryId = normalizedHw,
            challengeId = normalizedChal,
            attemptId = attemptId,
            score = score,
            maxScore = maxScore,
            completedAtMs = nowMs,
        )
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = readAll(prefs).filterNot { it.completedAtMs <= nowMs - TTL_MS }.toMutableList()
        current.removeAll { existing ->
            existing.scope == scope && existing.matches(normalizedMat, normalizedHw, normalizedChal)
        }
        current.add(entry)
        writeAll(prefs, current)
    }

    fun applyToMaterial(
        context: Context?,
        sessionManager: SessionManager,
        item: LessonMaterialItem,
        nowMs: Long = System.currentTimeMillis(),
    ): LessonMaterialItem {
        val appCtx = context?.applicationContext ?: return item
        val scope = scopeOf(sessionManager)
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val all = readAll(prefs)
        if (all.isEmpty()) return item

        val pruned = all.filter { nowMs - it.completedAtMs < TTL_MS }
        var dirty = pruned.size != all.size
        val itemChallenge = extractChallengeId(item.url)
        val matched = pruned.firstOrNull { entry ->
            entry.scope == scope && entry.matches(item.materialUuid, item.homeworkEntryId, itemChallenge)
        }
        if (matched == null) {
            if (dirty) writeAll(prefs, pruned)
            return item
        }

        val outcome = reconcile(
            cached = matched,
            serverIsDone = item.isDone,
            serverNeedsReview = item.needsReview,
            serverScoreText = item.resultScoreText,
            nowMs = nowMs,
        )
        return when (outcome) {
            is ReconcileResult.KeepServer -> {
                if (dirty) writeAll(prefs, pruned)
                item
            }
            is ReconcileResult.EvictAndKeepServer -> {
                val updated = pruned.filterNot { it == outcome.evicted }
                writeAll(prefs, updated)
                item.copy(isCached = false)
            }
            is ReconcileResult.UseCached -> {
                if (dirty) writeAll(prefs, pruned)
                item.copy(
                    isDone = true,
                    needsReview = if (outcome.entry.score >= 0) false else item.needsReview,
                    resultScoreText = outcome.entry.scoreText ?: item.resultScoreText,
                    isCached = true,
                )
            }
        }
    }

    internal fun reconcile(
        cached: Entry,
        serverIsDone: Boolean,
        serverNeedsReview: Boolean,
        serverScoreText: String?,
        nowMs: Long,
    ): ReconcileResult {
        if (nowMs - cached.completedAtMs >= TTL_MS) {
            return ReconcileResult.EvictAndKeepServer(cached)
        }
        val serverHasResult = serverIsDone || serverNeedsReview || !serverScoreText.isNullOrBlank()
        if (!serverHasResult) {
            return ReconcileResult.UseCached(cached)
        }
        val cachedScore = cached.score
        val serverScore = parseServerScore(serverScoreText)
        return when {
            // Если локальный результат без известного балла (ожидание пересчёта) —
            // любое появление результата на сервере вытесняет кэш.
            cachedScore < 0 -> ReconcileResult.EvictAndKeepServer(cached)
            // Если сервер вернул тот же или более высокий балл — кэш больше не нужен.
            serverScore != null && serverScore >= cachedScore.toDouble() ->
                ReconcileResult.EvictAndKeepServer(cached)
            // Если сервер пока показывает более низкий балл старой попытки — держим кэш до обновления.
            serverScore != null && serverScore < cachedScore.toDouble() ->
                ReconcileResult.UseCached(cached)
            // Если сервер отметил выполнение без текста балла, а локально балл известен —
            // показываем кэш, пока не придёт балл.
            cached.scoreText != null -> ReconcileResult.UseCached(cached)
            else -> ReconcileResult.EvictAndKeepServer(cached)
        }
    }

    internal fun extractChallengeId(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val decoded = runCatching { java.net.URLDecoder.decode(url, "UTF-8") }.getOrDefault(url)
        return CHALLENGE_REGEX.find(url)?.groupValues?.getOrNull(1)
            ?: CHALLENGE_REGEX.find(decoded)?.groupValues?.getOrNull(1)
    }

    internal fun parseServerScore(scoreText: String?): Double? {
        if (scoreText.isNullOrBlank()) return null
        val match = SCORE_REGEX.find(scoreText) ?: return null
        return match.groupValues[1].replace(',', '.').toDoubleOrNull()
    }

    private fun scopeOf(sessionManager: SessionManager): String =
        sessionManager.personId.takeIf { it > 0L }?.toString()
            ?: sessionManager.studentId.takeIf { it > 0L }?.toString()
            ?: sessionManager.profileId.ifBlank { "default" }

    private fun readAll(prefs: android.content.SharedPreferences): List<Entry> {
        val raw = prefs.getString(KEY_ENTRIES, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                Entry(
                    scope = obj.optString("scope").ifBlank { return@mapNotNull null },
                    materialUuid = obj.optString("materialUuid").takeIf { it.isNotBlank() },
                    homeworkEntryId = obj.optLong("homeworkEntryId", 0L).takeIf { it > 0L },
                    challengeId = obj.optString("challengeId").takeIf { it.isNotBlank() },
                    attemptId = obj.optLong("attemptId", 0L),
                    score = obj.optInt("score", -1),
                    maxScore = obj.optInt("maxScore", -1),
                    completedAtMs = obj.optLong("completedAtMs", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeAll(prefs: android.content.SharedPreferences, entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("scope", e.scope)
                    .put("materialUuid", e.materialUuid ?: "")
                    .put("homeworkEntryId", e.homeworkEntryId ?: 0L)
                    .put("challengeId", e.challengeId ?: "")
                    .put("attemptId", e.attemptId)
                    .put("score", e.score)
                    .put("maxScore", e.maxScore)
                    .put("completedAtMs", e.completedAtMs)
            )
        }
        prefs.edit().putString(KEY_ENTRIES, arr.toString()).apply()
    }
}
