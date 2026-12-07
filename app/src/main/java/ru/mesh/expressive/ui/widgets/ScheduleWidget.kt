package ru.mesh.expressive.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.mesh.expressive.ui.viewmodel.MainTab

class ScheduleWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateReader.read(context)
        val palette = WidgetThemeResolver.resolvePalette(context)
        provideContent {
            MeshGlanceTheme(palette) {
                ScheduleWidgetContent(snapshot = snapshot, palette = palette)
            }
        }
    }
}

class ScheduleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ScheduleWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        runCatching { WidgetUpdateManager.scheduleNextTick(context) }
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: android.appwidget.AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        runCatching { WidgetUpdateManager.scheduleNextTick(context) }
    }
}

@Composable
fun ScheduleWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette
) {
    if (!snapshot.isLoggedIn && snapshot.schedule.lessonsList.isEmpty()) {
        WidgetAuthRequiredContent(title = "Расписание", palette = palette)
        return
    }

    when (WidgetBreakpoints.resolveMode(LocalSize.current)) {
        WidgetLayoutMode.COMPACT_ROW -> ScheduleCompactRow(snapshot, palette)
        WidgetLayoutMode.WIDE_STRIP -> ScheduleWideStrip(snapshot, palette)
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> ScheduleScrollList(snapshot, palette, compact = true)
        WidgetLayoutMode.WIDE_SPLIT -> ScheduleWideSplit(snapshot, palette)
        WidgetLayoutMode.EXPANDED -> ScheduleScrollList(snapshot, palette, compact = false)
    }
}

/**
 * 2x1: Background itself serves as the live lesson/break progress bar.
 */
@Composable
private fun ScheduleCompactRow(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focusLesson = st.currentLesson ?: st.nextLesson
    val isLive = st.currentLesson != null || st.isBreak
    val fillColor = when {
        st.currentLesson != null -> palette.active.primaryContainer
        st.isBreak -> palette.active.secondaryContainer
        else -> palette.active.surfaceContainerHighest
    }
    val progressRatio = when {
        !snapshot.liveProgressBg -> 0f
        st.currentLesson != null -> st.progress
        st.isBreak -> st.progress
        else -> 0f
    }
    val bgBitmap = WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
        widthPx = 560,
        heightPx = 168,
        cornerRadiusPx = 48f,
        progress = progressRatio,
        trackColor = palette.active.surfaceContainerLow.copy(alpha = palette.containerAlpha),
        fillColor = fillColor.copy(alpha = palette.containerAlpha),
        outlineColor = palette.active.outline,
        wavyEdge = isLive && snapshot.wavyProgress && snapshot.liveProgressBg
    )

    val title = focusLesson?.subject ?: if (st.isFinishedForDay) "Уроки окончены" else "Нет уроков"
    val roomStr = if (snapshot.showRoom) {
        focusLesson?.room?.takeIf { it.isNotBlank() }?.let { " · к. $it" }.orEmpty()
    } else ""
    val subtitle = when {
        st.currentLesson != null -> "${st.minutesLeft} мин до ${st.currentLesson.endTime}$roomStr"
        st.isBreak && st.nextLesson != null -> "Перемена · ${st.nextLesson.startTime}$roomStr"
        focusLesson != null -> "${focusLesson.startTime}$roomStr"
        else -> st.phaseLabel
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(WidgetTokens.CompactRadius)
            .clickable(openAppTabAction(MainTab.SCHEDULE)),
        contentAlignment = Alignment.CenterStart
    ) {
        Image(
            provider = ImageProvider(bgBitmap),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetFontText(
                text = title,
                color = palette.active.onSurface,
                fontSizeSp = 14f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                maxWidthDp = 210f
            )
            Spacer(GlanceModifier.height(2.dp))
            WidgetFontText(
                text = subtitle,
                color = palette.active.onSurfaceVariant,
                fontSizeSp = 11f,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                maxWidthDp = 210f
            )
        }
    }
}

/**
 * 3x1 / 4x1 strip: Left live focus pill + Right scrollable LazyColumn of all lessons.
 */
@Composable
private fun ScheduleWideStrip(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson ?: st.lessonsList.firstOrNull()
    val list = st.lessonsList

    ExpressiveWidgetScaffold(
        targetTab = MainTab.SCHEDULE,
        palette = palette,
        outerPadding = 8.dp,
        cornerRadius = WidgetTokens.CompactRadius,
        clickableRoot = false
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val focusProgress = if (snapshot.liveProgressBg && (st.currentLesson != null || st.isBreak)) st.progress else 0f
            val bgBmp = WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                widthPx = 300,
                heightPx = 140,
                cornerRadiusPx = 32f,
                progress = focusProgress,
                trackColor = palette.active.surfaceContainerHigh,
                fillColor = palette.active.primaryContainer,
                outlineColor = palette.active.outline,
                wavyEdge = st.currentLesson != null && snapshot.wavyProgress && snapshot.liveProgressBg
            )
            Box(
                modifier = GlanceModifier
                    .width(126.dp)
                    .fillMaxHeight()
                    .clickable(openAppTabAction(MainTab.SCHEDULE)),
                contentAlignment = Alignment.CenterStart
            ) {
                Image(provider = ImageProvider(bgBmp), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetFontText(
                        text = if (st.isShowingTomorrow) "Завтра" else if (st.currentLesson != null) "Сейчас · ${WidgetStateReader.formatMinutesCompact(st.minutesLeft)}" else "Расписание",
                        color = palette.active.primary,
                        fontSizeSp = 10f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 106f
                    )
                    WidgetFontText(
                        text = focus?.subject ?: "Нет уроков",
                        color = palette.active.onSurface,
                        fontSizeSp = 12f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 106f
                    )
                    if (focus != null) {
                        val room = if (snapshot.showRoom) focus.room.takeIf { it.isNotBlank() }?.let { " · к.$it" }.orEmpty() else ""
                        WidgetFontText(
                            text = "${focus.startTime}$room",
                            color = palette.active.onSurfaceVariant,
                            fontSizeSp = 10f,
                            fontWeight = FontWeight.Normal,
                            maxLines = 1,
                            maxWidthDp = 106f
                        )
                    }
                }
            }
            Spacer(GlanceModifier.width(8.dp))
            if (list.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.SCHEDULE)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText("Нет уроков", color = palette.active.onSurfaceVariant, fontSizeSp = 11f, maxWidthDp = 160f)
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(list, itemId = { idx, it -> (it.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, item ->
                        val isCurrent = st.currentLesson?.id == item.id
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .cornerRadius(8.dp)
                                    .background(ColorProvider(if (isCurrent) palette.active.primaryContainer else palette.active.surfaceContainerHigh))
                                    .clickable(openAppTabAction(MainTab.SCHEDULE))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                WidgetFontText(
                                    text = "${item.lessonNumber}.",
                                    color = palette.active.primary,
                                    fontSizeSp = 10f,
                                    fontWeight = FontWeight.Bold,
                                    maxWidthDp = 24f
                                )
                                Spacer(GlanceModifier.width(4.dp))
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    WidgetFontText(
                                        text = item.subject,
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        maxWidthDp = 120f
                                    )
                                }
                                Spacer(GlanceModifier.width(4.dp))
                                val room = if (snapshot.showRoom) item.room.takeIf { it.isNotBlank() }?.let { " · к.$it" }.orEmpty() else ""
                                WidgetFontText(
                                    text = "${item.startTime}$room",
                                    color = palette.active.onSurfaceVariant,
                                    fontSizeSp = 10f,
                                    maxWidthDp = 72f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 4x2 split: Left live progress card + Right scrollable LazyColumn of ALL remaining/day lessons.
 */
@Composable
private fun ScheduleWideSplit(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson ?: st.lessonsList.firstOrNull()
    val list = st.lessonsList

    ExpressiveWidgetScaffold(targetTab = MainTab.SCHEDULE, palette = palette, clickableRoot = false) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val focusProgress = if (snapshot.liveProgressBg && (st.currentLesson != null || st.isBreak)) st.progress else 0f
            val bgBmp = WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                widthPx = 320,
                heightPx = 240,
                cornerRadiusPx = 36f,
                progress = focusProgress,
                trackColor = palette.active.surfaceContainerHigh,
                fillColor = palette.active.primaryContainer,
                outlineColor = palette.active.outline,
                wavyEdge = st.currentLesson != null && snapshot.wavyProgress && snapshot.liveProgressBg
            )
            Box(
                modifier = GlanceModifier
                    .width(126.dp)
                    .fillMaxHeight()
                    .clickable(openAppTabAction(MainTab.SCHEDULE)),
                contentAlignment = Alignment.CenterStart
            ) {
                Image(provider = ImageProvider(bgBmp), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
                Column(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 9.dp)) {
                    WidgetFontText(
                        text = if (st.currentLesson != null) "Сейчас" else if (st.isShowingTomorrow) "Завтра" else "Далее",
                        color = palette.active.primary,
                        fontSizeSp = 10f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 106f
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    Column {
                        WidgetFontText(
                            text = focus?.subject ?: "Уроки окончены",
                            color = palette.active.onSurface,
                            fontSizeSp = 13f,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            maxWidthDp = 106f
                        )
                        if (focus != null) {
                            Spacer(GlanceModifier.height(2.dp))
                            val room = if (snapshot.showRoom) focus.room.takeIf { it.isNotBlank() }?.let { " · к. $it" }.orEmpty() else ""
                            WidgetFontText(
                                text = "${focus.startTime}–${focus.endTime}$room",
                                color = palette.active.onSurfaceVariant,
                                fontSizeSp = 10f,
                                maxLines = 1,
                                maxWidthDp = 106f
                            )
                        }
                    }
                    Spacer(GlanceModifier.defaultWeight())
                    WidgetFontText(
                        text = st.phaseLabel,
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 10f,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        maxWidthDp = 106f
                    )
                }
            }

            Spacer(GlanceModifier.width(10.dp))

            if (list.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.SCHEDULE)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText("Уроков нет", color = palette.active.onSurfaceVariant, fontSizeSp = 12f, maxWidthDp = 160f)
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(list, itemId = { idx, it -> (it.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, item ->
                        val isCurrent = st.currentLesson?.id == item.id
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            ExpressiveSegmentedRow(
                                index = idx,
                                count = list.size,
                                palette = palette,
                                containerColor = if (isCurrent) palette.active.primaryContainer else palette.active.surfaceContainerHigh,
                                horizontalPadding = 9.dp,
                                verticalPadding = 5.dp,
                                onClick = openAppTabAction(MainTab.SCHEDULE)
                            ) {
                                WidgetFontText(
                                    text = "${item.lessonNumber}.",
                                    color = palette.active.primary,
                                    fontSizeSp = 11f,
                                    fontWeight = FontWeight.Bold,
                                    maxWidthDp = 24f
                                )
                                Spacer(GlanceModifier.width(5.dp))
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    WidgetFontText(
                                        text = item.subject,
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        maxWidthDp = 120f
                                    )
                                }
                                Spacer(GlanceModifier.width(4.dp))
                                val room = if (snapshot.showRoom) item.room.takeIf { it.isNotBlank() }?.let { " · к.$it" }.orEmpty() else ""
                                WidgetFontText(
                                    text = "${item.startTime}$room",
                                    color = palette.active.onSurfaceVariant,
                                    fontSizeSp = 10f,
                                    maxWidthDp = 72f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 2x2 / 2x3 / 3x2 / 3x3 / 4x3 / 4x4: Header + full scrollable LazyColumn of ALL lessons.
 */
@Composable
private fun ScheduleScrollList(snapshot: WidgetSnapshot, palette: WidgetPalette, compact: Boolean) {
    val st = snapshot.schedule
    val list = st.lessonsList
    ExpressiveWidgetScaffold(
        targetTab = MainTab.SCHEDULE,
        palette = palette,
        outerPadding = if (compact) 10.dp else 12.dp,
        clickableRoot = false
    ) {
        ExpressiveWidgetHeader(
            title = if (st.isShowingTomorrow) "Завтра" else "Расписание",
            subtitle = if (compact) null else st.phaseLabel,
            palette = palette,
            badgeText = if (st.currentLesson != null) WidgetStateReader.formatMinutesCompact(st.minutesLeft) else "${list.size} ур.",
            showRefresh = !compact,
            onClick = openAppTabAction(MainTab.SCHEDULE)
        )
        Spacer(GlanceModifier.height(if (compact) 6.dp else 8.dp))

        if (list.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(openAppTabAction(MainTab.SCHEDULE)),
                contentAlignment = Alignment.Center
            ) {
                WidgetFontText(
                    text = "Уроков нет",
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 12f,
                    maxWidthDp = 160f
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(list, itemId = { idx, it -> (it.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, item ->
                    val isCurrent = st.currentLesson?.id == item.id
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        ExpressiveSegmentedRow(
                            index = idx,
                            count = list.size,
                            palette = palette,
                            containerColor = if (isCurrent) palette.active.primaryContainer else palette.active.surfaceContainerHigh,
                            horizontalPadding = if (compact) 8.dp else 12.dp,
                            verticalPadding = if (compact) 6.dp else 8.dp,
                            onClick = openAppTabAction(MainTab.SCHEDULE)
                        ) {
                            WidgetFontText(
                                text = "${item.lessonNumber}",
                                color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.primary,
                                fontSizeSp = 11f,
                                fontWeight = FontWeight.Bold,
                                maxWidthDp = 24f
                            )
                            Spacer(GlanceModifier.width(if (compact) 6.dp else 10.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                WidgetFontText(
                                    text = item.subject,
                                    color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.onSurface,
                                    fontSizeSp = if (compact) 11f else 13f,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    maxWidthDp = 170f
                                )
                                val room = if (snapshot.showRoom) item.room.takeIf { it.isNotBlank() }?.let { " · к. $it" }.orEmpty() else ""
                                WidgetFontText(
                                    text = "${item.startTime}–${item.endTime}$room",
                                    color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.onSurfaceVariant,
                                    fontSizeSp = 10f,
                                    maxLines = 1,
                                    maxWidthDp = 170f
                                )
                            }
                            val markVal = item.mark
                            if (markVal != null || !item.rawMark.isNullOrBlank()) {
                                ExpressiveMarkPill(
                                    text = item.rawMark ?: markVal.toString(),
                                    markValue = markVal ?: 5,
                                    isDark = palette.isDarkActive,
                                    size = if (compact) 22.dp else 24.dp,
                                    cornerRadius = 7.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
