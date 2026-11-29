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
import kotlinx.coroutines.withTimeoutOrNull
import ru.mesh.expressive.MainActivity
import ru.mesh.expressive.R
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.repository.MeshRepository
import ru.mesh.expressive.service.DailyCdzAlarmReceiver
import ru.mesh.expressive.service.LessonNoteAlarmReceiver
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object StudyNotificationManager {

    private const val CHANNEL_LESSON_NOTES = "lesson_notes"
    private const val CHANNEL_DAILY_CDZ = "daily_cdz"
    private const val DAILY_CDZ_REQUEST_CODE = 7401
    private const val DAILY_CDZ_NOTIFICATION_ID = 7402

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val notesChannel = NotificationChannel(
                CHANNEL_LESSON_NOTES,
                "Заметки к урокам",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Напоминания по заметкам к урокам и парам"
            }
            val cdzChannel = NotificationChannel(
                CHANNEL_DAILY_CDZ,
                "Список ЦДЗ на завтра",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Ежедневная сводка ЦДЗ на завтра в 20:00"
            }
            nm.createNotificationChannel(notesChannel)
            nm.createNotificationChannel(cdzChannel)
        }
    }

    private fun scheduleExactOrIdleAlarm(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        }
    }

    fun rescheduleAllNoteReminders(context: Context, sessionManager: SessionManager) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // Cancel previously scheduled alarms
        sessionManager.scheduledNoteAlarmIds.forEach { oldId ->
            val cancelIntent = Intent(context, LessonNoteAlarmReceiver::class.java).apply {
                action = "ru.mesh.expressive.ACTION_LESSON_NOTE_REMINDER_$oldId"
            }
            val pi = PendingIntent.getBroadcast(
                context,
                oldId.hashCode(),
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }

        val combinedSchedule = buildCombinedScheduleMap(sessionManager)
        val nowMillis = System.currentTimeMillis()
        val newScheduledIds = mutableSetOf<String>()

        sessionManager.lessonNotes.forEach { note ->
            if (note.type == LessonNoteType.PERMANENT) return@forEach
            val next = CollegeScheduleUtils.findNextReminderForNote(note, combinedSchedule, nowMillis)
                ?: return@forEach

            val intent = Intent(context, LessonNoteAlarmReceiver::class.java).apply {
                action = "ru.mesh.expressive.ACTION_LESSON_NOTE_REMINDER_${note.id}"
                putExtra("note_id", note.id)
                putExtra("subject", note.subject)
                putExtra("note_text", note.text)
                putExtra("occurrence_date", next.occurrenceDate)
                putExtra("occurrence_time", next.occurrenceStartTime)
                putExtra("note_type", note.type.name)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                note.id.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrIdleAlarm(alarmManager, next.triggerAtMillis, pi)
            newScheduledIds.add(note.id)
        }

        sessionManager.scheduledNoteAlarmIds = newScheduledIds
    }

    private fun buildCombinedScheduleMap(sessionManager: SessionManager): Map<String, List<LessonScheduleItem>> {
        val map = sessionManager.cachedWeekSchedule?.toMutableMap() ?: mutableMapOf()
        val todayStr = LocalDate.now().toString()
        val tomorrowStr = LocalDate.now().plusDays(1).toString()
        if (!map.containsKey(todayStr)) {
            sessionManager.cachedScheduleToday?.takeIf { it.isNotEmpty() }?.let { map[todayStr] = it }
        }
        if (!map.containsKey(tomorrowStr)) {
            sessionManager.cachedScheduleTomorrow?.takeIf { it.isNotEmpty() }?.let { map[tomorrowStr] = it }
        }
        return map
    }

    fun showLessonNoteNotification(
        context: Context,
        noteId: String,
        subject: String,
        noteText: String,
        occurrenceDate: String,
        occurrenceTime: String
    ) {
        if (!MarksNotificationManager.hasNotificationPermission(context)) return
        ensureChannels(context)

        val dateLabel = formatShortRussianDate(occurrenceDate)
        val timePart = occurrenceTime.takeIf { it.isNotBlank() }?.let { " в $it" } ?: ""
        val subtitle = buildString {
            if (dateLabel.isNotBlank()) append("Урок $dateLabel$timePart\n")
            append(noteText)
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "SCHEDULE")
            putExtra("open_lesson_date", occurrenceDate)
            putExtra("open_lesson_subject", subject)
        }
        val pi = PendingIntent.getActivity(
            context,
            noteId.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_LESSON_NOTES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Заметка: $subject")
            .setContentText(noteText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(8000 + (noteId.hashCode() and 0x0FFF), notif)
        } catch (_: SecurityException) {}
    }

    fun scheduleDailyCdzAlarm(context: Context, sessionManager: SessionManager) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyCdzAlarmReceiver::class.java).apply {
            action = "ru.mesh.expressive.ACTION_DAILY_CDZ_REMINDER"
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_CDZ_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!sessionManager.dailyCdzNotifyEnabled) {
            alarmManager.cancel(pi)
            return
        }

        val now = LocalDateTime.now()
        val targetTime = LocalTime.of(
            sessionManager.dailyCdzNotifyHour.coerceIn(0, 23),
            sessionManager.dailyCdzNotifyMinute.coerceIn(0, 59)
        )
        val todayStr = now.toLocalDate().toString()
        var nextTrigger = LocalDateTime.of(now.toLocalDate(), targetTime)
        if (!nextTrigger.isAfter(now) || sessionManager.dailyCdzLastSentDate == todayStr) {
            nextTrigger = nextTrigger.plusDays(1)
        }
        val triggerMillis = nextTrigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        scheduleExactOrIdleAlarm(alarmManager, triggerMillis, pi)
    }

    suspend fun deliverDailyCdzSummary(
        context: Context,
        sessionManager: SessionManager,
        forceShowForTest: Boolean = false
    ) {
        if (!MarksNotificationManager.hasNotificationPermission(context)) return
        if (!forceShowForTest && !sessionManager.dailyCdzNotifyEnabled) return

        val todayStr = LocalDate.now().toString()
        if (!forceShowForTest && sessionManager.dailyCdzLastSentDate == todayStr) return

        // Try refreshing data in background if logged in so tomorrow's ЦДЗ list is up-to-date
        if (sessionManager.isLoggedIn) {
            runCatching {
                withTimeoutOrNull(15_000L) {
                    val repo = MeshRepository(sessionManager)
                    repo.fetchRemoteData(forceRefresh = true)
                }
            }
        }

        val tomorrowIso = LocalDate.now().plusDays(1).toString()
        val hwList = sessionManager.cachedHomeworkList.orEmpty()
        val weekSchedule = buildCombinedScheduleMap(sessionManager)

        val entries = CollegeScheduleUtils.collectTomorrowCdzItems(
            homeworkList = hwList,
            weekSchedule = weekSchedule,
            tomorrowIso = tomorrowIso,
            includeDone = false
        )

        if (!forceShowForTest) {
            sessionManager.dailyCdzLastSentDate = todayStr
        }

        if (entries.isEmpty() && !forceShowForTest && !sessionManager.dailyCdzNotifyIfEmpty) {
            return
        }

        ensureChannels(context)
        val tomorrowLabel = formatShortRussianDate(tomorrowIso)
        val title: String
        val lines: List<String>

        if (entries.isNotEmpty()) {
            title = "ЦДЗ на завтра ($tomorrowLabel): ${entries.size}"
            lines = entries.map { "• ${it.subject}: ${it.title}" }
        } else if (forceShowForTest) {
            title = "ЦДЗ на завтра ($tomorrowLabel)"
            lines = listOf(
                "На завтра невыполненных ЦДЗ нет.",
                "Пример: • Алгебра: Тест по логарифмам"
            )
        } else {
            title = "ЦДЗ на завтра ($tomorrowLabel)"
            lines = listOf("На завтра невыполненных ЦДЗ нет!")
        }

        val bodyText = lines.joinToString("\n")
        val inboxStyle = NotificationCompat.InboxStyle().setBigContentTitle(title)
        lines.take(7).forEach { inboxStyle.addLine(it) }
        if (lines.size > 7) {
            inboxStyle.setSummaryText("И ещё ${lines.size - 7}…")
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_tab", "HOMEWORK")
        }
        val pi = PendingIntent.getActivity(
            context,
            DAILY_CDZ_REQUEST_CODE,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CHANNEL_DAILY_CDZ)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(lines.firstOrNull().orEmpty())
            .setStyle(if (lines.size > 1) inboxStyle else NotificationCompat.BigTextStyle().bigText(bodyText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(DAILY_CDZ_NOTIFICATION_ID, notif)
        } catch (_: SecurityException) {}
    }

    private fun formatShortRussianDate(isoDate: String): String {
        return try {
            val date = LocalDate.parse(isoDate.substringBefore("T").trim())
            date.format(DateTimeFormatter.ofPattern("d MMMM", Locale("ru")))
        } catch (_: Exception) {
            isoDate
        }
    }
}
