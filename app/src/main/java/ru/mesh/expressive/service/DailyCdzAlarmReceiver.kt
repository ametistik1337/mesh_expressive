package ru.mesh.expressive.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.util.StudyNotificationManager

class DailyCdzAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val sessionManager = SessionManager(appContext)
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                StudyNotificationManager.deliverDailyCdzSummary(appContext, sessionManager)
            } finally {
                StudyNotificationManager.scheduleDailyCdzAlarm(appContext, sessionManager)
                pendingResult.finish()
            }
        }
    }
}
