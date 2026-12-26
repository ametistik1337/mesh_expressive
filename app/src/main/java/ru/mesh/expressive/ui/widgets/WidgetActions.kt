package ru.mesh.expressive.ui.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.GlanceId
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import ru.mesh.expressive.MainActivity
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.repository.MeshRepository
import ru.mesh.expressive.ui.viewmodel.MainTab
import java.util.Calendar

object WidgetExtras {
    const val EXTRA_TARGET_TAB = "widget_target_tab"
    val PARAM_HOMEWORK_ID = ActionParameters.Key<String>("homework_id")
}

fun openAppTabAction(tab: MainTab): Action {
    return actionStartActivity<MainActivity>(
        parameters = actionParametersOf(
            ActionParameters.Key<String>(WidgetExtras.EXTRA_TARGET_TAB) to tab.name
        )
    )
}

class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val session = SessionManager(context)
        if (session.isLoggedIn) {
            runCatching {
                val repo = MeshRepository(session)
                repo.fetchRemoteData(forceRefresh = true)
            }
        }
        WidgetUpdateManager.updateAllWidgets(context)
    }
}

class ToggleHomeworkDoneAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val hwId = parameters[WidgetExtras.PARAM_HOMEWORK_ID] ?: return
        val session = SessionManager(context)
        if (session.isLoggedIn) {
            runCatching {
                MeshRepository(session).toggleHomework(hwId)
            }
        } else {
            val current = session.cachedHomeworkList.orEmpty()
            val updated = current.map { item ->
                if (item.id == hwId) item.copy(isDone = !item.isDone) else item
            }
            session.cachedHomeworkList = updated
        }
        WidgetUpdateManager.updateAllWidgets(context)
    }
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            runCatching { ru.mesh.expressive.util.AppIconManager.ensureValidLauncherIcon(context) }
        }
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                runCatching {
                    if (WidgetUpdateManager.hasAnyWidgetsPlaced(context)) {
                        WidgetUpdateManager.updateAllWidgets(context)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

object WidgetUpdateManager {
    private const val TICK_REQUEST_CODE = 44019

    suspend fun updateAllWidgets(context: Context) {
        if (!runCatching { hasAnyWidgetsPlaced(context) }.getOrDefault(false)) return
        WidgetStateReader.beginBatch()
        try {
            runCatching { ScheduleWidget().updateAll(context) }
            runCatching { MarksWidget().updateAll(context) }
            runCatching { HomeworkWidget().updateAll(context) }
            runCatching { CarouselWidgetUpdater.updateAll(context) }
            runCatching { CountdownWidget().updateAll(context) }
            runCatching { DashboardWidget().updateAll(context) }
            runCatching { EventsAttendanceWidget().updateAll(context) }
            runCatching { scheduleNextTick(context) }
        } finally {
            WidgetStateReader.endBatch()
        }
    }

    fun triggerAsyncUpdate(context: Context) {
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            updateAllWidgets(appContext)
        }
    }

    suspend fun hasAnyWidgetsPlaced(context: Context): Boolean {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val hasCarousel = runCatching {
            appWidgetManager.getAppWidgetIds(ComponentName(context, CarouselWidgetReceiver::class.java)).isNotEmpty()
        }.getOrDefault(false)
        if (hasCarousel) return true
        val manager = GlanceAppWidgetManager(context)
        val classes = listOf(
            ScheduleWidget::class.java,
            MarksWidget::class.java,
            HomeworkWidget::class.java,
            CountdownWidget::class.java,
            DashboardWidget::class.java,
            EventsAttendanceWidget::class.java
        )
        return classes.any { manager.getGlanceIds(it).isNotEmpty() }
    }

    fun scheduleNextTick(context: Context) {
        val appContext = context.applicationContext
        val nowMs = System.currentTimeMillis()
        val snapshot = WidgetStateReader.read(appContext, nowMs)
        val tickMs = (snapshot.widgetTickIntervalSec.coerceIn(30, 300)) * 1000L
        val intervalMs = when {
            snapshot.schedule.currentLesson != null -> {
                val endMs = parseTodayTimeMs(snapshot.schedule.currentLesson.endTime, nowMs)
                val untilEnd = if (endMs != null && endMs > nowMs) {
                    (endMs - nowMs + 1_500L).coerceAtLeast(15_000L)
                } else tickMs
                minOf(tickMs, untilEnd)
            }
            snapshot.schedule.isBreak -> {
                val nextStartMs = snapshot.schedule.nextLesson
                    ?.takeIf { !snapshot.schedule.isShowingTomorrow }
                    ?.let { parseTodayTimeMs(it.startTime, nowMs) }
                val untilNext = if (nextStartMs != null && nextStartMs > nowMs) {
                    (nextStartMs - nowMs + 1_500L).coerceAtLeast(15_000L)
                } else tickMs
                minOf(tickMs, untilNext)
            }
            else -> {
                val nextStartMs = snapshot.schedule.nextLesson
                    ?.takeIf { !snapshot.schedule.isShowingTomorrow }
                    ?.let { parseTodayTimeMs(it.startTime, nowMs) }
                val untilNext = if (nextStartMs != null && nextStartMs > nowMs) {
                    (nextStartMs - nowMs + 1_500L).coerceAtLeast(30_000L)
                } else {
                    15 * 60_000L
                }
                minOf(15 * 60_000L, untilNext)
            }
        }
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, WidgetTickReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val pi = PendingIntent.getBroadcast(appContext, TICK_REQUEST_CODE, intent, flags)
        val triggerAt = nowMs + intervalMs
        runCatching {
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms() -> {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M -> {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
                else -> {
                    alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
                }
            }
        }.onFailure {
            alarmManager.set(AlarmManager.RTC, triggerAt, pi)
        }
    }

    private fun parseTodayTimeMs(hhMm: String, nowMs: Long): Long? {
        val parts = hhMm.trim().split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: return null
        val m = parts.getOrNull(1)?.take(2)?.toIntOrNull() ?: return null
        return Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
