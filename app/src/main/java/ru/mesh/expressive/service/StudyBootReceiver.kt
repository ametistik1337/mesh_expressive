package ru.mesh.expressive.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.util.MarksNotificationManager
import ru.mesh.expressive.util.StudyNotificationManager

class StudyBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (
            action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
        ) {
            val appContext = context.applicationContext
            val sessionManager = SessionManager(appContext)
            StudyNotificationManager.scheduleDailyCdzAlarm(appContext, sessionManager)
            StudyNotificationManager.rescheduleAllNoteReminders(appContext, sessionManager)
            MarksNotificationManager.schedulePeriodicSync(appContext, sessionManager)
        }
    }
}
