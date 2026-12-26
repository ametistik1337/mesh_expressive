package ru.mesh.expressive.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.MainActivity
import ru.mesh.expressive.R
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.ui.viewmodel.MainTab
import java.util.Locale
import kotlin.math.roundToInt

data class CarouselSlideItem(
    val id: String,
    val badge: String,
    val title: String,
    val value: String,
    val subtitle: String,
    val targetTab: MainTab,
    val usePrimaryContainer: Boolean = false,
    val useTertiaryContainer: Boolean = false
)

fun buildCarouselSlides(snapshot: WidgetSnapshot): List<CarouselSlideItem> {
    if (!snapshot.isLoggedIn && snapshot.schedule.lessonsList.isEmpty() && snapshot.subjects.isEmpty()) {
        return List(6) {
            CarouselSlideItem(
                id = "auth_$it",
                badge = "МЭШ",
                title = "Войдите в аккаунт",
                value = "Нет данных",
                subtitle = "Откройте приложение для входа",
                targetTab = MainTab.SCHEDULE,
                usePrimaryContainer = it == 0
            )
        }
    }

    val st = snapshot.schedule
    val focusLesson = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    val balInt = snapshot.mealsBalance?.clientBalanceRub?.toInt()
    val balStr = when {
        snapshot.hideBalance -> "••• ₽"
        balInt != null -> "$balInt ₽"
        else -> "—"
    }
    val pct = snapshot.attendance?.percentage?.roundToInt() ?: 100
    val vac = snapshot.upcomingVacation

    return listOf(
        CarouselSlideItem(
            id = "lesson",
            badge = if (st.currentLesson != null) "Сейчас" else if (st.isShowingTomorrow) "Завтра" else "Урок",
            title = focusLesson?.subject ?: "Нет уроков",
            value = focusLesson?.let { "${it.startTime}–${it.endTime}" } ?: "Свободно",
            subtitle = if (snapshot.showRoom) {
                focusLesson?.room?.takeIf { it.isNotBlank() }?.let { "к. $it · ${st.phaseLabel}" } ?: st.phaseLabel
            } else {
                st.phaseLabel
            },
            targetTab = MainTab.SCHEDULE,
            usePrimaryContainer = true
        ),
        CarouselSlideItem(
            id = "marks",
            badge = snapshot.activePeriodTitle,
            title = "Средний балл",
            value = gpaStr,
            subtitle = "Последняя: ${snapshot.recentMarks.firstOrNull()?.let { "${formatWidgetMarkInlineText(it)} (${it.subject.ifBlank { "Предмет" }})" } ?: "—"}",
            targetTab = MainTab.MARKS
        ),
        CarouselSlideItem(
            id = "homework",
            badge = "ДЗ ${snapshot.tomorrowDayTitle}",
            title = if (snapshot.tomorrowPendingCount > 0) "Не выполнено" else "Выполнено",
            value = "${snapshot.tomorrowPendingCount}",
            subtitle = "Готово: ${snapshot.tomorrowDoneCount}/${snapshot.tomorrowAllHomeworks.size} · ЦДЗ: ${snapshot.digitalTestCount}",
            targetTab = MainTab.HOMEWORK,
            useTertiaryContainer = true
        ),
        CarouselSlideItem(
            id = "moskvenok",
            badge = "Питание",
            title = ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.campusCardName,
            value = balStr,
            subtitle = if (snapshot.latestVisit?.isCurrentlyInSchool == true) "В школе с ${snapshot.latestVisit.timeIn}" else "Карта питания",
            targetTab = MainTab.MOSKVENOK
        ),
        CarouselSlideItem(
            id = "attendance",
            badge = "Посещ.",
            title = "Посещаемость",
            value = "$pct%",
            subtitle = snapshot.rating?.let { "Класс: #${it.classRank}/${it.totalInClass}" } ?: "Посещаемость",
            targetTab = MainTab.ATTENDANCE
        ),
        CarouselSlideItem(
            id = "vacations",
            badge = "Каникулы",
            title = vac?.title ?: "Календарь",
            value = vac?.let { if (it.isCurrent) "Сейчас" else "${it.daysUntilStart ?: 0} дн." } ?: "—",
            subtitle = vac?.let { "Всего дней: ${it.daysTotal}" } ?: "Учебный период",
            targetTab = MainTab.SCHEDULE
        )
    )
}

class CarouselWidgetReceiver : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == CarouselWidgetUpdater.ACTION_PREV || action == CarouselWidgetUpdater.ACTION_NEXT) {
            val delta = if (action == CarouselWidgetUpdater.ACTION_PREV) -1 else 1
            val widgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            )
            CarouselWidgetUpdater.cycle(context, widgetId, delta)
        }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            CarouselWidgetUpdater.updateSingle(context, appWidgetManager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        CarouselWidgetUpdater.updateSingle(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        CarouselWidgetUpdater.clearIndices(context, appWidgetIds)
    }
}

object CarouselWidgetUpdater {
    const val ACTION_PREV = "ru.mesh.expressive.widget.CAROUSEL_PREV"
    const val ACTION_NEXT = "ru.mesh.expressive.widget.CAROUSEL_NEXT"
    private const val PREFS_NAME = "mesh_carousel_widget_state"

    private val SLIDE_CONTAINER_IDS = intArrayOf(
        R.id.slide_0, R.id.slide_1, R.id.slide_2, R.id.slide_3, R.id.slide_4, R.id.slide_5
    )
    private val SLIDE_BG_IDS = intArrayOf(
        R.id.slide_0_bg, R.id.slide_1_bg, R.id.slide_2_bg, R.id.slide_3_bg, R.id.slide_4_bg, R.id.slide_5_bg
    )
    private val SLIDE_BADGE_IDS = intArrayOf(
        R.id.slide_0_badge, R.id.slide_1_badge, R.id.slide_2_badge, R.id.slide_3_badge, R.id.slide_4_badge, R.id.slide_5_badge
    )
    private val SLIDE_VALUE_IDS = intArrayOf(
        R.id.slide_0_value, R.id.slide_1_value, R.id.slide_2_value, R.id.slide_3_value, R.id.slide_4_value, R.id.slide_5_value
    )
    private val SLIDE_TITLE_IDS = intArrayOf(
        R.id.slide_0_title, R.id.slide_1_title, R.id.slide_2_title, R.id.slide_3_title, R.id.slide_4_title, R.id.slide_5_title
    )
    private val SLIDE_SUB_IDS = intArrayOf(
        R.id.slide_0_sub, R.id.slide_1_sub, R.id.slide_2_sub, R.id.slide_3_sub, R.id.slide_4_sub, R.id.slide_5_sub
    )

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CarouselWidgetReceiver::class.java))
        for (id in ids) {
            updateSingle(context, manager, id)
        }
    }

    fun clearIndices(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            for (id in appWidgetIds) remove("idx_$id")
        }.apply()
    }

    fun cycle(context: Context, targetWidgetId: Int, delta: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = if (targetWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            intArrayOf(targetWidgetId)
        } else {
            manager.getAppWidgetIds(ComponentName(context, CarouselWidgetReceiver::class.java))
        }
        if (ids.isEmpty()) return

        val snapshot = WidgetStateReader.read(context)
        val slides = buildCarouselSlides(snapshot)
        val palette = WidgetThemeResolver.resolvePalette(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val session = runCatching { SessionManager(context) }.getOrNull()

        for (id in ids) {
            val cur = prefs.getInt("idx_$id", session?.carouselWidgetIndex ?: 0)
            val nextIdx = ((cur + delta) % slides.size + slides.size) % slides.size
            prefs.edit().putInt("idx_$id", nextIdx).commit()
            if (session != null) {
                session.carouselWidgetIndex = nextIdx
                session.carouselWidgetDirection = if (delta < 0) -1 else 1
            }

            val options = manager.getAppWidgetOptions(id)
            val mode = resolveCurrentMode(context, options)
            manager.partiallyUpdateAppWidget(
                id,
                buildPartialRemoteViews(context, mode, id, slides, nextIdx, palette)
            )
        }
    }

    fun updateSingle(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val snapshot = WidgetStateReader.read(context)
        val slides = buildCarouselSlides(snapshot)
        val palette = WidgetThemeResolver.resolvePalette(context)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val idx = ((prefs.getInt("idx_$appWidgetId", 0) % slides.size) + slides.size) % slides.size

        val options = manager.getAppWidgetOptions(appWidgetId)
        val mode = resolveCurrentMode(context, options)
        manager.updateAppWidget(
            appWidgetId,
            buildFullRemoteViews(context, mode, appWidgetId, slides, idx, palette)
        )
    }

    @Suppress("DEPRECATION")
    private fun extractSizes(options: Bundle): ArrayList<SizeF>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        } else {
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
        }
    }

    private fun resolveCurrentMode(context: Context, options: Bundle): WidgetLayoutMode {
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val sizes = extractSizes(options)
        if (!sizes.isNullOrEmpty()) {
            val picked = if (isLandscape) {
                sizes.maxByOrNull { it.width }
            } else {
                sizes.maxByOrNull { it.height }
            }
            if (picked != null && picked.width > 0f && picked.height > 0f) {
                return WidgetBreakpoints.resolveMode(DpSize(picked.width.dp, picked.height.dp))
            }
        }
        val w = options.getInt(
            if (isLandscape) AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
            220
        )
        val h = options.getInt(
            if (isLandscape) AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
            110
        )
        return WidgetBreakpoints.resolveMode(DpSize(w.dp, h.dp))
    }

    private fun layoutForMode(mode: WidgetLayoutMode): Int = when (mode) {
        WidgetLayoutMode.COMPACT_ROW -> R.layout.widget_carousel_compact
        WidgetLayoutMode.WIDE_STRIP -> R.layout.widget_carousel_strip
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> R.layout.widget_carousel_card
        WidgetLayoutMode.WIDE_SPLIT -> R.layout.widget_carousel_wide_split
        WidgetLayoutMode.EXPANDED -> R.layout.widget_carousel_expanded
    }

    private fun buildFullRemoteViews(
        context: Context,
        mode: WidgetLayoutMode,
        appWidgetId: Int,
        slides: List<CarouselSlideItem>,
        idx: Int,
        palette: WidgetPalette
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, layoutForMode(mode))
        val isCompactFlipper = mode == WidgetLayoutMode.COMPACT_ROW || mode == WidgetLayoutMode.WIDE_STRIP

        // Root surface + header + buttons
        applyRoundedBg(rv, R.id.widget_root_bg, palette.active.surfaceContainer, palette.containerAlpha)
        applyRoundedBg(rv, R.id.btn_prev_bg, palette.active.surfaceContainerHigh, palette.containerAlpha)
        applyRoundedBg(rv, R.id.btn_next_bg, palette.active.surfaceContainerHigh, palette.containerAlpha)
        rv.setInt(R.id.btn_prev_icon, "setColorFilter", palette.active.onSurface.toArgb())
        rv.setInt(R.id.btn_next_icon, "setColorFilter", palette.active.onSurface.toArgb())

        rv.setOnClickPendingIntent(R.id.btn_prev, cyclePendingIntent(context, appWidgetId, -1))
        rv.setOnClickPendingIntent(R.id.btn_next, cyclePendingIntent(context, appWidgetId, 1))

        if (mode == WidgetLayoutMode.SQUARE_OR_TALL || mode == WidgetLayoutMode.MEDIUM_WIDE || mode == WidgetLayoutMode.EXPANDED) {
            rv.setTextColor(R.id.carousel_header_title, palette.active.onSurface.toArgb())
            rv.setTextColor(R.id.carousel_counter, palette.active.onSurfaceVariant.toArgb())
        }

        // Fill all 6 slides inside ViewFlipper
        for (i in 0 until minOf(6, slides.size)) {
            val slide = slides[i]
            val (bg, fg) = slideColors(slide, palette)
            applyRoundedBg(rv, SLIDE_BG_IDS[i], bg, palette.containerAlpha)
            rv.setTextViewText(SLIDE_BADGE_IDS[i], slide.badge)
            rv.setTextColor(SLIDE_BADGE_IDS[i], fg.copy(alpha = 0.80f).toArgb())
            rv.setTextViewText(SLIDE_VALUE_IDS[i], slide.value)
            rv.setTextColor(SLIDE_VALUE_IDS[i], fg.toArgb())
            rv.setTextViewText(SLIDE_TITLE_IDS[i], slide.title)
            rv.setTextColor(SLIDE_TITLE_IDS[i], fg.copy(alpha = 0.88f).toArgb())
            if (!isCompactFlipper) {
                rv.setTextViewText(SLIDE_SUB_IDS[i], slide.subtitle)
                rv.setTextColor(SLIDE_SUB_IDS[i], fg.copy(alpha = 0.72f).toArgb())
            }
            rv.setOnClickPendingIntent(SLIDE_CONTAINER_IDS[i], openTabPendingIntent(context, slide.targetTab))
        }

        rv.setDisplayedChild(R.id.carousel_flipper, idx)
        bindDynamicSection(rv, context, mode, appWidgetId, slides, idx, palette)
        return rv
    }

    private fun buildPartialRemoteViews(
        context: Context,
        mode: WidgetLayoutMode,
        appWidgetId: Int,
        slides: List<CarouselSlideItem>,
        nextIdx: Int,
        palette: WidgetPalette
    ): RemoteViews {
        val rv = RemoteViews(context.packageName, layoutForMode(mode))
        rv.setDisplayedChild(R.id.carousel_flipper, nextIdx)
        bindDynamicSection(rv, context, mode, appWidgetId, slides, nextIdx, palette)
        return rv
    }

    private fun bindDynamicSection(
        rv: RemoteViews,
        context: Context,
        mode: WidgetLayoutMode,
        appWidgetId: Int,
        slides: List<CarouselSlideItem>,
        idx: Int,
        palette: WidgetPalette
    ) {
        val s0 = slides[idx]
        val s1 = slides[(idx + 1) % slides.size]
        val s2 = slides[(idx + 2) % slides.size]
        val (bg1, fg1) = slideColors(s1, palette)
        val (bg2, fg2) = slideColors(s2, palette)

        when (mode) {
            WidgetLayoutMode.COMPACT_ROW -> Unit
            WidgetLayoutMode.WIDE_STRIP -> {
                applyRoundedBg(rv, R.id.carousel_next_bg, bg1, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_next_badge, s1.badge)
                rv.setTextColor(R.id.carousel_next_badge, fg1.copy(alpha = 0.80f).toArgb())
                rv.setTextViewText(R.id.carousel_next_value, s1.value)
                rv.setTextColor(R.id.carousel_next_value, fg1.toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_next_tile, cyclePendingIntent(context, appWidgetId, 1))
            }
            WidgetLayoutMode.SQUARE_OR_TALL,
            WidgetLayoutMode.MEDIUM_WIDE -> {
                rv.setTextViewText(R.id.carousel_counter, "${idx + 1}/${slides.size}")
                applyRoundedBg(rv, R.id.carousel_next_bg, bg1, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_next_badge, "Далее: ${s1.badge}")
                rv.setTextColor(R.id.carousel_next_badge, fg1.copy(alpha = 0.80f).toArgb())
                rv.setTextViewText(R.id.carousel_next_value, s1.value)
                rv.setTextColor(R.id.carousel_next_value, fg1.toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_next_tile, cyclePendingIntent(context, appWidgetId, 1))
            }
            WidgetLayoutMode.WIDE_SPLIT -> {
                applyRoundedBg(rv, R.id.carousel_next_bg, bg1, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_next_badge, s1.badge)
                rv.setTextColor(R.id.carousel_next_badge, fg1.copy(alpha = 0.80f).toArgb())
                rv.setTextViewText(R.id.carousel_next_value, s1.value)
                rv.setTextColor(R.id.carousel_next_value, fg1.toArgb())
                rv.setTextViewText(R.id.carousel_next_title, s1.title)
                rv.setTextColor(R.id.carousel_next_title, fg1.copy(alpha = 0.82f).toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_next_tile, openTabPendingIntent(context, s1.targetTab))
            }
            WidgetLayoutMode.EXPANDED -> {
                rv.setTextViewText(R.id.carousel_counter, "${idx + 1} / ${slides.size}")
                applyRoundedBg(rv, R.id.carousel_next_bg, bg1, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_next_badge, s1.badge)
                rv.setTextColor(R.id.carousel_next_badge, fg1.copy(alpha = 0.80f).toArgb())
                rv.setTextViewText(R.id.carousel_next_value, s1.value)
                rv.setTextColor(R.id.carousel_next_value, fg1.toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_next_tile, openTabPendingIntent(context, s1.targetTab))

                applyRoundedBg(rv, R.id.carousel_peek_bg, bg2, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_peek_value, s2.value)
                rv.setTextColor(R.id.carousel_peek_value, fg2.toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_peek_tile, cyclePendingIntent(context, appWidgetId, 1))

                applyRoundedBg(rv, R.id.carousel_footer_bg, palette.active.surfaceContainerHigh, palette.containerAlpha)
                rv.setTextViewText(R.id.carousel_footer_title, s0.title)
                rv.setTextColor(R.id.carousel_footer_title, palette.active.onSurface.toArgb())
                rv.setTextViewText(R.id.carousel_footer_sub, s0.subtitle)
                rv.setTextColor(R.id.carousel_footer_sub, palette.active.onSurfaceVariant.toArgb())
                rv.setOnClickPendingIntent(R.id.carousel_footer, openTabPendingIntent(context, s0.targetTab))
            }
        }
    }

    private fun slideColors(slide: CarouselSlideItem, palette: WidgetPalette): Pair<Color, Color> = when {
        slide.usePrimaryContainer -> palette.active.primaryContainer to palette.active.onPrimaryContainer
        slide.useTertiaryContainer -> palette.active.tertiaryContainer to palette.active.onTertiaryContainer
        else -> palette.active.surfaceContainerHigh to palette.active.onSurface
    }

    private fun applyRoundedBg(rv: RemoteViews, viewId: Int, color: Color, alphaMultiplier: Float) {
        val opaqueRgb = color.copy(alpha = 1f).toArgb()
        val alphaInt = ((color.alpha * alphaMultiplier).coerceIn(0f, 1f) * 255f).roundToInt()
        rv.setInt(viewId, "setColorFilter", opaqueRgb)
        rv.setInt(viewId, "setImageAlpha", alphaInt)
    }

    private fun cyclePendingIntent(context: Context, appWidgetId: Int, delta: Int): PendingIntent {
        val action = if (delta < 0) ACTION_PREV else ACTION_NEXT
        val intent = Intent(context, CarouselWidgetReceiver::class.java).apply {
            this.action = action
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            data = Uri.parse("mesh://carousel/$appWidgetId/$action")
        }
        val reqCode = appWidgetId * 10 + (if (delta < 0) 1 else 2)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, reqCode, intent, flags)
    }

    private fun openTabPendingIntent(context: Context, tab: MainTab): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(WidgetExtras.EXTRA_TARGET_TAB, tab.name)
            data = Uri.parse("mesh://widget/tab/${tab.name}")
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, 5000 + tab.ordinal, intent, flags)
    }
}
