package ru.mesh.expressive.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.util.HomeworkReminderManager
import ru.mesh.expressive.util.MarksNotificationManager

class HomeworkReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val sessionManager = SessionManager(appContext)
        val action = intent?.action

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            if (sessionManager.homeworkReminderEnabled) {
                HomeworkReminderManager.scheduleDailyReminder(appContext, sessionManager)
            }
            if (sessionManager.marksNotifyEnabled) {
                MarksNotificationManager.schedulePeriodicSync(appContext, sessionManager)
            }
            return
        }

        if (!sessionManager.homeworkReminderEnabled) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                HomeworkReminderManager.runDailyReminder(appContext, sessionManager)
                HomeworkReminderManager.scheduleDailyReminder(appContext, sessionManager)
            } catch (_: Throwable) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
