package ru.mesh.expressive.util

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.gson.JsonParser
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.mesh.expressive.MainActivity
import ru.mesh.expressive.R
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.local.TokenUtils
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.remote.MeshAntiFraudGuard
import ru.mesh.expressive.data.remote.MeshNetworkClient
import ru.mesh.expressive.data.remote.OAuthManager
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.service.HomeworkReminderReceiver
import ru.mesh.expressive.ui.components.NextSchoolDayInfo
import ru.mesh.expressive.ui.components.computeNextSchoolDayInfo
import ru.mesh.expressive.ui.components.matchesNextSchoolDay
import ru.mesh.expressive.ui.widgets.WidgetExtras
import java.time.LocalDate
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class HomeworkReminderPayload(
    val title: String,
    val body: String,
    val subjectCount: Int
)

object HomeworkReminderManager {

    const val ACTION_HOMEWORK_REMINDER = "ru.mesh.expressive.ACTION_HOMEWORK_REMINDER"
    const val REMINDER_HOUR = 17
    const val REMINDER_MINUTE = 0

    private const val CHANNEL_HOMEWORK_REMINDER = "homework_reminder"
    private const val ALARM_REQUEST_CODE = 4217
    private const val NOTIFICATION_ID = 5917
    private const val TEST_NOTIFICATION_ID = 5918

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_HOMEWORK_REMINDER,
                "Напоминания о ДЗ",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Ежедневное напоминание о домашнем задании в 17:00"
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildAlarmPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, HomeworkReminderReceiver::class.java).apply {
            action = ACTION_HOMEWORK_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    internal fun computeNextTriggerMillis(
        nowMillis: Long,
        hour: Int = REMINDER_HOUR,
        minute: Int = REMINDER_MINUTE,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= nowMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return cal.timeInMillis
    }

    fun scheduleDailyReminder(context: Context, sessionManager: SessionManager) {
        val appContext = context.applicationContext
        if (!sessionManager.homeworkReminderEnabled) {
            cancelDailyReminder(appContext)
            return
        }
        ensureChannel(appContext)
        val alarmMgr = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = buildAlarmPendingIntent(appContext)
        val triggerAt = computeNextTriggerMillis(System.currentTimeMillis())

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmMgr.canScheduleExactAlarms()) {
                    alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                } else {
                    alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            } else {
                alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        }.onFailure {
            runCatching { alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi) }
        }
    }

    fun cancelDailyReminder(context: Context) {
        val appContext = context.applicationContext
        val alarmMgr = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { alarmMgr.cancel(buildAlarmPendingIntent(appContext)) }
    }

    internal fun HomeworkItem.matchesTomorrowStrict(info: NextSchoolDayInfo): Boolean {
        val tIso = rawTargetDate.substringBefore("T").trim()
        val dIso = rawDueDate.substringBefore("T").trim()
        return (tIso.isNotBlank() && tIso == info.tomorrowIso) ||
            (dIso.isNotBlank() && dIso == info.tomorrowIso) ||
            targetDate.equals("Завтра", ignoreCase = true) ||
            dueDate.equals("Завтра", ignoreCase = true) ||
            dueDate.equals(info.tomorrowFormatted, ignoreCase = true)
    }

    internal fun buildReminderPayload(
        homeworks: List<HomeworkItem>,
        nextSchoolDay: NextSchoolDayInfo
    ): HomeworkReminderPayload? {
        val pending = homeworks.filter { !it.isDone }
        if (pending.isEmpty()) return null

        val tomorrowSubjects = pending
            .filter { it.matchesTomorrowStrict(nextSchoolDay) }
            .map { it.subject.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        if (tomorrowSubjects.isNotEmpty()) {
            return HomeworkReminderPayload(
                title = "ДЗ на завтра",
                body = tomorrowSubjects.joinToString(", "),
                subjectCount = tomorrowSubjects.size
            )
        }

        if (nextSchoolDay.isWeekendJump) {
            val nextDaySubjects = pending
                .filter { it.matchesNextSchoolDay(nextSchoolDay) }
                .map { it.subject.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            if (nextDaySubjects.isNotEmpty()) {
                return HomeworkReminderPayload(
                    title = "ДЗ на понедельник",
                    body = nextDaySubjects.joinToString(", "),
                    subjectCount = nextDaySubjects.size
                )
            }
        }

        return null
    }

    internal fun parseShortHomeworksJson(body: String): List<HomeworkItem> {
        if (body.isBlank()) return emptyList()
        val parsed = runCatching { JsonParser.parseString(body) }.getOrNull() ?: return emptyList()
        val arr = when {
            parsed.isJsonArray -> parsed.asJsonArray
            parsed.isJsonObject && parsed.asJsonObject.has("payload") ->
                parsed.asJsonObject.get("payload")?.takeIf { it.isJsonArray }?.asJsonArray
            else -> null
        } ?: return emptyList()

        return arr.mapNotNull { el ->
            if (!el.isJsonObject) return@mapNotNull null
            val obj = el.asJsonObject
            fun str(key: String): String =
                obj.get(key)?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asString?.trim().orEmpty()

            val subject = str("subject_name").ifBlank { str("subject") }
            if (subject.isBlank()) return@mapNotNull null
            val isDone = obj.get("is_done")?.takeIf { !it.isJsonNull && it.isJsonPrimitive }?.asBoolean == true
            val dateIso = str("date").substringBefore("T")
                .ifBlank { str("lesson_date_time").substringBefore("T") }
            val desc = str("description")

            HomeworkItem(
                id = str("homework_entry_student_id").ifBlank { "${subject}_$dateIso" },
                subject = subject,
                description = desc,
                date = dateIso,
                dueDate = dateIso,
                isDone = isDone,
                rawDueDate = dateIso,
                rawTargetDate = dateIso,
                targetDate = dateIso
            )
        }
    }

    private fun fetchFreshHomeworksIfPossible(
        sessionManager: SessionManager,
        nextSchoolDay: NextSchoolDayInfo
    ): List<HomeworkItem>? {
        val token = sessionManager.authToken?.takeIf { it.isNotBlank() } ?: return null
        val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return null
        val profileId = sessionManager.profileId
        val region = sessionManager.getActiveRegion()
        if (region.isGosuslugiProvider || MeshAntiFraudGuard.isRateLimited()) return null

        val fromIso = nextSchoolDay.tomorrowIso
        val toIso = maxOf(nextSchoolDay.tomorrowIso, nextSchoolDay.targetIso)

        return runCatching {
            val client = OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()

            var currentToken = TokenUtils.normalizeRawToken(token)
            if (TokenUtils.isJwtExpired(currentToken)) {
                val refreshed = kotlinx.coroutines.runBlocking {
                    OAuthManager.refreshMeshOrCookieSession(sessionManager, client, failedToken = currentToken)
                }.getOrNull()
                if (!refreshed.isNullOrBlank()) {
                    currentToken = TokenUtils.normalizeRawToken(refreshed)
                }
            }

            fun execute(authToken: String): Pair<Int, String> {
                val url = "https://school.mos.ru/api/family/mobile/v1/homeworks/short" +
                    "?student_id=$studentId&from=$fromIso&to=$toIso&sort_column=date&sort_direction=asc"
                val baseReq = Request.Builder()
                    .url(url)
                    .get()
                    .addHeader("Authorization", "Bearer $authToken")
                    .addHeader("Auth-Token", authToken)
                    .addHeader("Profile-Id", profileId)
                    .addHeader("X-Mes-Subsystem", region.mesSubsystem)
                    .addHeader("client-type", "diary-mobile")
                    .build()
                val req = MeshNetworkClient.applyRegionAndAuthHeaders(
                    request = baseReq,
                    region = region,
                    collegeRoleId = RegionRegistry.collegeRoleId
                )
                return client.newCall(req).execute().use { resp ->
                    resp.code to resp.body?.string().orEmpty()
                }
            }

            var (code, body) = execute(currentToken)
            if (MeshAntiFraudGuard.isSuspiciousOrBlocked(code, body)) {
                MeshAntiFraudGuard.recordRateLimit(null)
                return@runCatching null
            }
            if ((code == 401 || (code == 403 && TokenUtils.isJwtExpired(currentToken))) &&
                !MeshAntiFraudGuard.isRateLimited()
            ) {
                val refreshed = kotlinx.coroutines.runBlocking {
                    OAuthManager.refreshMeshOrCookieSession(
                        sessionManager = sessionManager,
                        okHttpClient = client,
                        failedToken = currentToken,
                        force = false
                    )
                }.getOrNull()
                if (!refreshed.isNullOrBlank()) {
                    val retried = execute(refreshed)
                    code = retried.first
                    body = retried.second
                }
            }
            if (code !in 200..299 || body.isBlank()) return@runCatching null
            parseShortHomeworksJson(body)
        }.getOrNull()
    }

    fun runDailyReminder(context: Context, sessionManager: SessionManager) {
        val appContext = context.applicationContext
        if (!sessionManager.homeworkReminderEnabled) return
        if (!MarksNotificationManager.hasNotificationPermission(appContext)) return

        val todayStr = LocalDate.now().toString()
        if (sessionManager.homeworkReminderLastSentDate == todayStr) return

        val nextSchoolDay = computeNextSchoolDayInfo()
        val freshList = fetchFreshHomeworksIfPossible(sessionManager, nextSchoolDay)
        val sourceList = freshList ?: sessionManager.cachedHomeworkList.orEmpty()
        val payload = buildReminderPayload(sourceList, nextSchoolDay) ?: return

        sessionManager.homeworkReminderLastSentDate = todayStr
        showNotification(appContext, payload, NOTIFICATION_ID)
    }

    fun sendTestReminder(context: Context, sessionManager: SessionManager) {
        val appContext = context.applicationContext
        if (!MarksNotificationManager.hasNotificationPermission(appContext)) return

        val nextSchoolDay = computeNextSchoolDayInfo()
        val realPayload = buildReminderPayload(sessionManager.cachedHomeworkList.orEmpty(), nextSchoolDay)
        val payload = realPayload ?: HomeworkReminderPayload(
            title = "ДЗ на завтра",
            body = "Алгебра, Русский язык, Биология",
            subjectCount = 3
        )
        showNotification(appContext, payload, TEST_NOTIFICATION_ID)
    }

    private fun showNotification(
        context: Context,
        payload: HomeworkReminderPayload,
        notificationId: Int
    ) {
        ensureChannel(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WidgetExtras.EXTRA_TARGET_TAB, "HOMEWORK")
            putExtra("open_tab", "HOMEWORK")
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_HOMEWORK_REMINDER)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {}
    }
}
