package ru.mesh.expressive.util

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import ru.mesh.expressive.MainActivity
import ru.mesh.expressive.R
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.service.MarksSyncJobService
import ru.mesh.expressive.service.MarksSyncReceiver
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object MarksNotificationManager {

    private const val CHANNEL_UPDATES = "marks_updates"
    private const val CHANNEL_ALERTS = "marks_alerts"
    private const val JOB_ID = 4201
    private const val NOTIFICATIONS_SEARCH_BACKOFF_MS = 10L * 60L * 1000L

    @Volatile
    private var notificationsSearchBackoffUntilMs: Long = 0L

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val updatesChannel = NotificationChannel(
                CHANNEL_UPDATES,
                "Оценки",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления о новых и исправленных оценках"
            }
            val alertsChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Точки и итоги",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Напоминания об истекающих точках и итоговых оценках"
            }
            nm.createNotificationChannel(updatesChannel)
            nm.createNotificationChannel(alertsChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun schedulePeriodicSync(context: Context, sessionManager: SessionManager) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val alarmIntent = PendingIntent.getBroadcast(
            context,
            JOB_ID,
            Intent(context, MarksSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!sessionManager.marksNotifyEnabled) {
            scheduler?.cancel(JOB_ID)
            alarmMgr?.cancel(alarmIntent)
            return
        }

        val intervalMin = sessionManager.marksNotifyIntervalMin.coerceAtLeast(10)
        val intervalMs = intervalMin * 60_000L

        if (intervalMin < 15) {
            // Для частых интервалов (1-14 мин) используем только AlarmManager
            runCatching { scheduler?.cancel(JOB_ID) }
            runCatching {
                val triggerAt = SystemClock.elapsedRealtime() + intervalMs
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmMgr?.canScheduleExactAlarms() == true) {
                    alarmMgr.setExactAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        alarmIntent
                    )
                } else {
                    alarmMgr?.setAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAt,
                        alarmIntent
                    )
                }
            }
        } else {
            // Для 15+ мин используем только JobScheduler, чтобы не дублировать вызовы
            runCatching { alarmMgr?.cancel(alarmIntent) }
            val component = ComponentName(context, MarksSyncJobService::class.java)
            val jobInfo = JobInfo.Builder(JOB_ID, component)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(intervalMs)
                .setPersisted(true)
                .build()
            runCatching { scheduler?.schedule(jobInfo) }
        }
    }

    fun cancelPeriodicSync(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
        scheduler?.cancel(JOB_ID)
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val alarmIntent = PendingIntent.getBroadcast(
            context,
            JOB_ID,
            Intent(context, MarksSyncReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmMgr?.cancel(alarmIntent)
    }

    private val pollLock = Any()

    private fun isOlderThanDays(isoDate: String?, days: Long): Boolean {
        val raw = isoDate?.substringBefore("T")?.trim().orEmpty()
        if (raw.length < 10) return true
        return try {
            val d = java.time.LocalDate.parse(raw.take(10))
            d.isBefore(java.time.LocalDate.now().minusDays(days))
        } catch (_: Exception) {
            true
        }
    }

    /**
     * Быстрая проверка официальной ленты уведомлений МЭШ:
     * GET /api/family/mobile/v1/notifications/search?student_id=...
     * (точно как в оригинальном клиенте МЭШ, без скачивания всего дневника)
     */
    fun pollNotificationsSearch(context: Context, sessionManager: SessionManager) = synchronized(pollLock) {
        if (!sessionManager.marksNotifyEnabled) return
        val nowMs = System.currentTimeMillis()
        if (nowMs < notificationsSearchBackoffUntilMs) return
        val token = sessionManager.authToken?.takeIf { it.isNotBlank() } ?: return
        val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return
        val profileId = sessionManager.profileId

        try {
            val region = sessionManager.getActiveRegion()
            val client = OkHttpClient.Builder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            var currentToken = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(token)
            if (ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(currentToken)) {
                val preRefreshed = kotlinx.coroutines.runBlocking {
                    ru.mesh.expressive.data.remote.OAuthManager
                        .refreshMeshOrCookieSession(sessionManager, client, failedToken = currentToken)
                }.getOrNull()
                if (!preRefreshed.isNullOrBlank()) {
                    currentToken = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(preRefreshed)
                }
            }

            fun executeSearch(authToken: String): Pair<Int, String> {
                val baseReq = Request.Builder()
                    .url("https://school.mos.ru/api/family/mobile/v1/notifications/search?student_id=$studentId")
                    .get()
                    .addHeader("Authorization", "Bearer $authToken")
                    .addHeader("Auth-Token", authToken)
                    .addHeader("Profile-Id", profileId)
                    .addHeader("X-Mes-Subsystem", region.mesSubsystem)
                    .build()
                val req = ru.mesh.expressive.data.remote.MeshNetworkClient.applyRegionAndAuthHeaders(
                    request = baseReq,
                    region = region,
                    collegeRoleId = ru.mesh.expressive.data.remote.RegionRegistry.collegeRoleId
                )
                return client.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            var (code, body) = executeSearch(currentToken)
            if (ru.mesh.expressive.data.remote.MeshAntiFraudGuard.isSuspiciousOrBlocked(code, body)) {
                notificationsSearchBackoffUntilMs = System.currentTimeMillis() +
                    ru.mesh.expressive.data.remote.MeshAntiFraudGuard.HARD_BLOCK_COOLDOWN_MS
                ru.mesh.expressive.data.remote.MeshAntiFraudGuard.recordRateLimit(null)
                RegionDiagnosticsLog.log(
                    "ANTIFRAUD",
                    "notifications/search HTTP $code suspicious/429 (rgn=${region.rgn}), backoff 60m"
                )
                return
            }
            if ((code == 401 || (code == 403 && ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(currentToken))) &&
                !ru.mesh.expressive.data.remote.MeshAntiFraudGuard.isRateLimited()
            ) {
                val refreshed = kotlinx.coroutines.runBlocking {
                    ru.mesh.expressive.data.remote.OAuthManager.refreshMeshOrCookieSession(
                        sessionManager = sessionManager,
                        okHttpClient = client,
                        failedToken = currentToken,
                        force = false
                    )
                }.getOrNull()
                if (!refreshed.isNullOrBlank()) {
                    val retried = executeSearch(refreshed)
                    code = retried.first
                    body = retried.second
                }
            }
            if (code in setOf(502, 503, 504) ||
                (code == 500 && (
                    body.contains("BAD_GATEWAY", ignoreCase = true) ||
                        body.contains("ResourceAccessException", ignoreCase = true) ||
                        body.contains("timed out", ignoreCase = true)
                    ))
            ) {
                notificationsSearchBackoffUntilMs = System.currentTimeMillis() + NOTIFICATIONS_SEARCH_BACKOFF_MS
                RegionDiagnosticsLog.log(
                    "NOTIFICATIONS",
                    "notifications/search HTTP $code (rgn=${region.rgn}), backoff 10m"
                )
                return
            }
            if (code !in 200..299 || body.isBlank()) return
            notificationsSearchBackoffUntilMs = 0L

            val parsed = JsonParser.parseString(body)
            val arr = when {
                parsed.isJsonArray -> parsed.asJsonArray
                parsed.isJsonObject && parsed.asJsonObject.has("payload") -> parsed.asJsonObject.getAsJsonArray("payload")
                parsed.isJsonObject && parsed.asJsonObject.has("items") -> parsed.asJsonObject.getAsJsonArray("items")
                else -> return
            }

            val seen = sessionManager.marksNotifySeenIds.toMutableSet()
            val isInitialBaseline = !sessionManager.marksNotifyBaselineInitialized
            val allowedValues = sessionManager.marksNotifyValues
            val showDetails = sessionManager.marksNotifyShowDetails
            val eventsToShow = mutableListOf<Triple<String, String, String>>()

            for (el in arr) {
                if (!el.isJsonObject) continue
                val obj = el.asJsonObject
                fun strField(key: String): String? =
                    obj.get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString?.trim()?.takeIf { it.isNotBlank() }

                val eventType = strField("event_type") ?: continue
                val dtStr = strField("datetime") ?: strField("created_at")
                val subject = strField("subject_name") ?: "Предмет"
                val eventId = strField("id")
                    ?: strField("event_id")
                    ?: "${eventType}_${dtStr.orEmpty()}_$subject"
                if (eventId in seen) continue
                seen.add(eventId)

                if (isInitialBaseline) continue
                if (isOlderThanDays(dtStr, 3)) continue

                val controlForm = strField("control_form_name")
                val newValStr = strField("new_mark_value").orEmpty()
                val oldValStr = strField("old_mark_value").orEmpty()
                val newWeight = obj.get("new_mark_weight")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asDouble ?: 1.0
                val isPt = obj.get("new_mark_is_point")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asBoolean == true || newValStr.endsWith(".")
                val numericVal = newValStr.removeSuffix(".").removeSuffix("*").toIntOrNull()

                val detailLine = if (showDetails) {
                    val parts = mutableListOf<String>()
                    if (controlForm != null) parts.add(controlForm)
                    if (newWeight > 1.0) parts.add("вес ×$newWeight")
                    if (parts.isNotEmpty()) "\n${parts.joinToString(" • ")}" else ""
                } else ""

                val todayKey = java.time.LocalDate.now().toString()
                when (eventType) {
                    "create_mark" -> {
                        if (numericVal != null && numericVal in 2..5 && numericVal !in allowedValues) continue
                        seen.add("diff:$subject|$newValStr|$todayKey")
                        if (isPt && sessionManager.marksNotifyPoint) {
                            eventsToShow.add(Triple(CHANNEL_ALERTS, "$subject: точка $newValStr", "Выставлена точка$detailLine"))
                        } else if (!isPt && sessionManager.marksNotifyNew) {
                            eventsToShow.add(Triple(CHANNEL_UPDATES, "$subject: оценка $newValStr", "Новая оценка$detailLine"))
                        }
                    }
                    "update_mark" -> {
                        if (!sessionManager.marksNotifyChanged) continue
                        if (numericVal != null && numericVal in 2..5 && numericVal !in allowedValues) continue
                        seen.add("diff:$subject|$newValStr|$todayKey")
                        val transition = if (oldValStr.isNotBlank()) "$oldValStr → $newValStr" else newValStr
                        eventsToShow.add(Triple(CHANNEL_UPDATES, "$subject: исправлено $transition", "Оценка изменена$detailLine"))
                    }
                    "create_mark_comment", "update_mark_comment" -> {
                        if (!sessionManager.marksNotifyChanged) continue
                        val commentText = obj.get("new_mark_comment")?.asString?.takeIf { it.isNotBlank() } ?: "Новый комментарий учителя"
                        eventsToShow.add(Triple(CHANNEL_ALERTS, "$subject: комментарий к оценке", commentText))
                    }
                }
            }

            sessionManager.marksNotifySeenIds = seen
            if (isInitialBaseline) {
                sessionManager.marksNotifyBaselineInitialized = true
                return
            }

            if (eventsToShow.isNotEmpty() && hasNotificationPermission(context) && !isQuietHoursNow(sessionManager)) {
                ensureChannels(context)
                val nm = NotificationManagerCompat.from(context)
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    putExtra("open_tab", "MARKS")
                }
                val pi = PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                eventsToShow.take(5).forEach { (channel, title, bodyText) ->
                    val notif = NotificationCompat.Builder(context, channel)
                        .setSmallIcon(R.drawable.ic_launcher_foreground)
                        .setContentTitle(title)
                        .setContentText(bodyText)
                        .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
                        .setPriority(if (channel == CHANNEL_UPDATES) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                        .setAutoCancel(true)
                        .setContentIntent(pi)
                        .build()
                    try {
                        val stableId = 6000 + kotlin.math.abs((title + bodyText).hashCode() % 10000)
                        nm.notify(stableId, notif)
                    } catch (_: SecurityException) {}
                }
            }
        } catch (_: Exception) {}

        try {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                .build()
            val latestToken = ru.mesh.expressive.data.local.TokenUtils
                .normalizeRawToken(sessionManager.authToken)
                .ifBlank { ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(token) }
            pollClassmateBirthdays(context, sessionManager, client, latestToken, profileId)
        } catch (_: Exception) {}
    }

    private fun pollClassmateBirthdays(
        context: Context,
        sessionManager: SessionManager,
        client: OkHttpClient,
        token: String,
        profileId: String
    ) {
        if (!sessionManager.marksNotifyEnabled || !sessionManager.marksNotifyBirthdays) return
        if (!hasNotificationPermission(context) || isQuietHoursNow(sessionManager)) return
        val classUid = sessionManager.classUid.takeIf { it.isNotBlank() } ?: return
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (sessionManager.marksNotifyLastBirthdayDate == todayStr) return

        val payload = JsonObject().apply {
            add("filters", JsonObject().apply { addProperty("classUid", classUid) })
            add("sorting", JsonObject().apply {
                addProperty("orderBy", "firstName")
                addProperty("direction", "ASC")
            })
        }
        val reqBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        val searchUrl = ru.mesh.expressive.data.remote.RegionRegistry.rewriteUrl(
            "https://school.mos.ru/api/gamification/v1/persons/search"
        )
        val req = Request.Builder()
            .url(searchUrl)
            .post(reqBody)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Profile-id", profileId)
            .addHeader("X-Mes-Subsystem", ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.mesSubsystem)
            .addHeader("client-type", "diary-mobile")
            .build()

        val resp = client.newCall(req).execute()
        val body = resp.body?.string().orEmpty()
        if (!resp.isSuccessful || body.isBlank()) return

        val parsed = JsonParser.parseString(body)
        if (!parsed.isJsonArray) return

        val myGamifId = sessionManager.cachedGamificationProfile?.gamificationId.orEmpty()
        val birthdayNames = parsed.asJsonArray.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            if (obj.get("isBirthdayToday")?.asBoolean != true) return@mapNotNull null
            val gamifId = obj.get("gamificationId")?.asString.orEmpty()
            if (myGamifId.isNotEmpty() && gamifId == myGamifId) return@mapNotNull null
            val firstName = obj.get("firstName")?.asString.orEmpty()
            val lastName = obj.get("lastName")?.asString.orEmpty()
            "$firstName $lastName".trim().takeIf { it.isNotBlank() }
        }

        if (birthdayNames.isNotEmpty()) {
            notifyClassmateBirthdaysIfNeeded(context, sessionManager, birthdayNames)
        }
    }

    fun notifyClassmateBirthdaysIfNeeded(
        context: Context,
        sessionManager: SessionManager,
        birthdayNames: List<String>
    ) {
        if (!sessionManager.marksNotifyEnabled || !sessionManager.marksNotifyBirthdays) return
        if (!hasNotificationPermission(context)) return
        if (isQuietHoursNow(sessionManager)) return
        val names = birthdayNames.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (names.isEmpty()) return

        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        if (sessionManager.marksNotifyLastBirthdayDate == todayStr) return
        sessionManager.marksNotifyLastBirthdayDate = todayStr

        ensureChannels(context)
        val title = if (names.size == 1) "День рождения сегодня" else "Дни рождения сегодня (${names.size})"
        val body = if (names.size == 1) {
            "Сегодня день рождения у ${names.first()}"
        } else {
            "Сегодня день рождения у: ${names.joinToString(", ")}"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "CLASSMATES")
        }
        val pi = PendingIntent.getActivity(
            context,
            5900,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(5900, notif)
        } catch (_: SecurityException) {}
    }

    private fun isQuietHoursNow(sessionManager: SessionManager): Boolean {
        if (!sessionManager.marksNotifyQuietHours) return false
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 22 || hour < 8
    }

    private fun markUniqueKey(subjName: String, mark: MarkItem): String {
        return if (mark.id.isNotBlank()) "id:${mark.id}"
        else "k:${subjName}_${mark.date}_${mark.controlFormName}_${mark.topic}"
    }

    private fun scopeToActivePeriod(
        subj: SubjectSummary,
        referencePeriods: List<ru.mesh.expressive.data.model.SubjectPeriodInfo>,
        todayStr: String
    ): SubjectSummary {
        val periods = subj.periods.ifEmpty { referencePeriods }
        if (periods.isEmpty()) return subj
        val activePeriod = periods.lastOrNull { p ->
            p.startDate.isNotBlank() && p.endDate.isNotBlank() && todayStr in p.startDate..p.endDate
        } ?: periods.lastOrNull { it.marks.isNotEmpty() } ?: return subj

        val scopedMarks = if (activePeriod.startDate.isNotBlank() && activePeriod.endDate.isNotBlank()) {
            val byDate = subj.marks.filter { m ->
                val d = m.date.substringBefore("T").trim()
                d.isNotBlank() && d in activePeriod.startDate..activePeriod.endDate
            }
            if (byDate.isNotEmpty()) byDate else activePeriod.marks
        } else {
            activePeriod.marks.ifEmpty { subj.marks }
        }
        return if (scopedMarks.isNotEmpty()) subj.copy(marks = scopedMarks) else subj
    }

    fun processDiffAndNotify(
        context: Context,
        sessionManager: SessionManager,
        oldSummaries: List<SubjectSummary>,
        newSummaries: List<SubjectSummary>
    ) = synchronized(pollLock) {
        if (!sessionManager.marksNotifyEnabled) return
        if (!hasNotificationPermission(context)) return
        if (isQuietHoursNow(sessionManager)) return
        if (oldSummaries.isEmpty() || newSummaries.isEmpty()) return

        ensureChannels(context)

        val oldBySubj = oldSummaries.associateBy { it.subject }
        val allowedValues = sessionManager.marksNotifyValues
        val showDetails = sessionManager.marksNotifyShowDetails
        val showGpaDelta = sessionManager.marksNotifyShowGpaDelta
        val showWeighted = sessionManager.showWeightedGpa
        val seen = sessionManager.marksNotifySeenIds.toMutableSet()
        val todayKey = java.time.LocalDate.now().toString()

        val events = mutableListOf<Triple<String, String, String>>() // channel, title, body

        for (newSubj in newSummaries) {
            val oldSubj = oldBySubj[newSubj.subject]
            val oldMarksMap = oldSubj?.marks?.associateBy { markUniqueKey(newSubj.subject, it) }.orEmpty()
            val isBulkNewSubject = oldSubj == null && newSubj.marks.size > 3

            val refPeriods = newSubj.periods.ifEmpty { oldSubj?.periods.orEmpty() }
            val scopedNewSubj = scopeToActivePeriod(newSubj, refPeriods, todayKey)
            val scopedOldSubj = oldSubj?.let { scopeToActivePeriod(it, refPeriods, todayKey) }

            val oldAvg = scopedOldSubj?.getEffectiveAverage(showWeighted) ?: 0.0
            val newAvg = scopedNewSubj.getEffectiveAverage(showWeighted)

            fun formatGpaDelta(isNumericMark: Boolean, markValue: Int, isNewMark: Boolean, isPt: Boolean, markKey: String): String {
                if (!showGpaDelta || newAvg <= 0.0) return ""
                val newAvgFormatted = String.format(Locale.US, "%.2f", newAvg)
                if (!isNumericMark) {
                    return " • Ср. балл: $newAvgFormatted"
                }
                var effectiveOldAvg = oldAvg
                if (isNewMark && !isPt && markValue in 2..5 && effectiveOldAvg > 0.0) {
                    val impossibleDrop = markValue >= effectiveOldAvg && newAvg < effectiveOldAvg - 0.005
                    val impossibleRise = markValue <= effectiveOldAvg && newAvg > effectiveOldAvg + 0.005
                    if (impossibleDrop || impossibleRise) {
                        val withoutNew = scopedNewSubj.marks.filter { markUniqueKey(newSubj.subject, it) != markKey }
                        effectiveOldAvg = if (withoutNew.isNotEmpty()) {
                            scopedNewSubj.copy(marks = withoutNew).getEffectiveAverage(showWeighted)
                        } else 0.0
                    }
                }
                return if (effectiveOldAvg > 0.0 && abs(newAvg - effectiveOldAvg) >= 0.005) {
                    val sign = if (newAvg > effectiveOldAvg) "↑" else "↓"
                    " • Ср. балл: ${String.format(Locale.US, "%.2f", effectiveOldAvg)} → $newAvgFormatted $sign"
                } else {
                    " • Ср. балл: $newAvgFormatted"
                }
            }

            // 1. Новые и исправленные/изменённые оценки
            for (mark in newSubj.marks) {
                val key = markUniqueKey(newSubj.subject, mark)
                val oldMark = oldMarksMap[key]
                val isPt = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
                val valStr = mark.rawValue.ifBlank { if (mark.value in 2..5) "${mark.value}" else "?" }
                val diffStateKey = "diff:$key|$valStr|$isPt"
                val dayDedupKey = "diff:${newSubj.subject}|$valStr|$todayKey"

                if (diffStateKey in seen || dayDedupKey in seen) continue

                val detailPart = if (showDetails) {
                    val parts = mutableListOf<String>()
                    mark.controlFormName?.trim()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
                    val topicClean = mark.topic.trim()
                    if (topicClean.isNotBlank() && parts.none { it.equals(topicClean, ignoreCase = true) }) {
                        parts.add(topicClean)
                    }
                    if (mark.weight > 1.0) parts.add("вес ×${mark.weight}")
                    if (parts.isNotEmpty()) "\n${parts.joinToString(" • ")}" else ""
                } else ""

                val isNumericMark = mark.value in 2..5 || (isPt && mark.isPointExpired)
                val markGpaStr = formatGpaDelta(
                    isNumericMark = isNumericMark,
                    markValue = mark.value,
                    isNewMark = oldMark == null,
                    isPt = isPt,
                    markKey = key
                )

                if (oldMark == null) {
                    seen.add(diffStateKey)
                    if (isBulkNewSubject || isOlderThanDays(mark.date.ifBlank { mark.createdAt }, 3)) {
                        continue
                    }
                    seen.add(dayDedupKey)
                    // Новая оценка или точка
                    if (isPt) {
                        if (sessionManager.marksNotifyPoint && (mark.value !in 2..5 || mark.value in allowedValues)) {
                            val deadline = mark.pointDate?.takeIf { it.isNotBlank() }?.let { " (до ${DateUtils.formatPointDate(it)})" } ?: ""
                            val title = "${newSubj.subject}: точка $valStr$deadline"
                            val body = "Выставлена точка$markGpaStr$detailPart"
                            events.add(Triple(CHANNEL_ALERTS, title, body))
                        }
                    } else if (sessionManager.marksNotifyNew) {
                        if (mark.value !in 2..5 || mark.value in allowedValues) {
                            val title = "${newSubj.subject}: оценка $valStr"
                            val body = "Новая оценка$markGpaStr$detailPart"
                            events.add(Triple(CHANNEL_UPDATES, title, body))
                        }
                    }
                } else {
                    // Проверка на исправление / изменение
                    val oldIsPt = oldMark.isPoint || !oldMark.pointDate.isNullOrBlank() || oldMark.rawValue.endsWith(".") || oldMark.rawValue == "."
                    val valueChanged = oldMark.value != mark.value || oldMark.rawValue != mark.rawValue
                    val metaOnlyChanged = !valueChanged && (oldIsPt != isPt || (!oldMark.isPointCorrected && mark.isPointCorrected))
                    val markDateStr = mark.date.ifBlank { mark.createdAt }
                    val isOldMark = isOlderThanDays(markDateStr, 14)
                    val changedVal = valueChanged || (metaOnlyChanged && !isOldMark)
                    if (changedVal && sessionManager.marksNotifyChanged) {
                        seen.add(diffStateKey)
                        seen.add(dayDedupKey)
                        if (isOlderThanDays(markDateStr, 30)) {
                            continue
                        }
                        if (mark.value !in 2..5 || mark.value in allowedValues) {
                            val oldValStr = oldMark.rawValue.ifBlank { "${oldMark.value}" }
                            val title = "${newSubj.subject}: исправлено $oldValStr → $valStr"
                            val body = "Оценка изменена$markGpaStr$detailPart"
                            events.add(Triple(CHANNEL_UPDATES, title, body))
                        }
                    }
                }
            }

            // 2. Итоговая оценка
            if (sessionManager.marksNotifyFinal && !newSubj.finalMark.isNullOrBlank() && newSubj.finalMark != oldSubj?.finalMark) {
                val finalKey = "final:${newSubj.subject}|${newSubj.finalMark}"
                if (seen.add(finalKey)) {
                    val finalGpaStr = if (showGpaDelta && newAvg > 0.0) {
                        " • Ср. балл: ${String.format(Locale.US, "%.2f", newAvg)}"
                    } else ""
                    val title = "${newSubj.subject}: итог ${newSubj.finalMark}"
                    val body = "Выставлена итоговая оценка за период$finalGpaStr"
                    events.add(Triple(CHANNEL_ALERTS, title, body))
                }
            }
        }
        sessionManager.marksNotifySeenIds = seen

        // 3. Напоминание об истекающих точках (раз в день)
        if (sessionManager.marksNotifyPointExpiring) {
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            if (sessionManager.marksNotifyLastExpiringDate != todayStr) {
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, 2)
                val limitStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
                val expiring = newSummaries.flatMap { it.marks }.filter { m ->
                    val isPt = m.isPoint || !m.pointDate.isNullOrBlank() || m.rawValue.endsWith(".")
                    val pd = m.pointDate?.substringBefore("T")?.trim().orEmpty()
                    isPt && !m.isPointExpired && pd.isNotBlank() && pd >= todayStr && pd <= limitStr
                }
                if (expiring.isNotEmpty()) {
                    sessionManager.marksNotifyLastExpiringDate = todayStr
                    val subjectsList = expiring.map { it.subject }.distinct().take(3).joinToString(", ")
                    events.add(
                        Triple(
                            CHANNEL_ALERTS,
                            "Скоро истекают точки (${expiring.size})",
                            "Предметы: $subjectsList. Успейте сдать до дедлайна."
                        )
                    )
                }
            }
        }

        if (events.isEmpty()) return

        val nm = NotificationManagerCompat.from(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "MARKS")
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        events.take(8).forEachIndexed { index, (channel, title, body) ->
            val notif = NotificationCompat.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(if (channel == CHANNEL_UPDATES) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            try {
                val stableId = 5000 + kotlin.math.abs((title + body).hashCode() % 10000)
                nm.notify(stableId, notif)
            } catch (_: SecurityException) {}
        }
    }

    fun sendTestNotification(context: Context, sessionManager: SessionManager) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val nm = NotificationManagerCompat.from(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "MARKS")
        }
        val pi = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val detail = if (sessionManager.marksNotifyShowDetails) "\nКонтрольная работа • вес ×1.5" else ""
        val delta = if (sessionManager.marksNotifyShowGpaDelta) " • Ср. балл: 4.33 → 4.50 ↑" else ""
        val body = "Оценка изменена$delta$detail"
        val notif = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Алгебра: исправлено 2. → 5*")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            nm.notify(4999, notif)
        } catch (_: SecurityException) {}
    }
}
