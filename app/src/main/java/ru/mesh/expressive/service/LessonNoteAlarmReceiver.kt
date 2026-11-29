package ru.mesh.expressive.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.util.StudyNotificationManager

class LessonNoteAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val appContext = context.applicationContext
        val noteId = intent.getStringExtra("note_id").orEmpty()
        val subject = intent.getStringExtra("subject").orEmpty().ifBlank { "Урок" }
        val noteText = intent.getStringExtra("note_text").orEmpty()
        val occurrenceDate = intent.getStringExtra("occurrence_date").orEmpty()
        val occurrenceTime = intent.getStringExtra("occurrence_time").orEmpty()
        val noteType = intent.getStringExtra("note_type")

        if (noteText.isNotBlank()) {
            StudyNotificationManager.showLessonNoteNotification(
                context = appContext,
                noteId = noteId,
                subject = subject,
                noteText = noteText,
                occurrenceDate = occurrenceDate,
                occurrenceTime = occurrenceTime
            )
        }

        if (noteType == LessonNoteType.COMBINED.name) {
            val sessionManager = SessionManager(appContext)
            StudyNotificationManager.rescheduleAllNoteReminders(appContext, sessionManager)
        }
    }
}
