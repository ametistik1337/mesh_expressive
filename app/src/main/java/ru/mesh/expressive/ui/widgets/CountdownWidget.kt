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
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ru.mesh.expressive.ui.viewmodel.MainTab

class CountdownWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateReader.read(context)
        val palette = WidgetThemeResolver.resolvePalette(context)
        provideContent {
            MeshGlanceTheme(palette) {
                CountdownWidgetContent(snapshot = snapshot, palette = palette)
            }
        }
    }
}

class CountdownWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownWidget()
}

@Composable
fun CountdownWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette
) {
    if (!snapshot.isLoggedIn && snapshot.schedule.lessonsList.isEmpty() && snapshot.upcomingVacation == null) {
        WidgetAuthRequiredContent(title = "Звонки и каникулы", palette = palette)
        return
    }
    when (WidgetBreakpoints.resolveMode(LocalSize.current)) {
        WidgetLayoutMode.COMPACT_ROW -> CountdownCompactRow(snapshot, palette)
        WidgetLayoutMode.WIDE_STRIP -> CountdownWideStrip(snapshot, palette)
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> CountdownCompactCard(snapshot, palette)
        WidgetLayoutMode.WIDE_SPLIT -> CountdownWideSplit(snapshot, palette)
        WidgetLayoutMode.EXPANDED -> CountdownExpanded(snapshot, palette)
    }
}

@Composable
private fun CountdownCompactRow(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation
    val isLiveLesson = st.currentLesson != null || st.isBreak
    val headline = when {
        st.currentLesson != null -> "${st.minutesLeft} мин"
        st.isBreak -> "${st.minutesLeft} мин"
        vac != null -> if (vac.isCurrent) "Каникулы!" else "${vac.daysUntilStart ?: 0} дн."
        else -> "Звонки"
    }
    val sub = when {
        st.currentLesson != null -> "до конца ${st.currentLesson.lessonNumber} ур."
        st.isBreak -> "перемена до ${st.nextLesson?.startTime ?: ""}"
        vac != null -> vac.title
        else -> st.phaseLabel
    }

    ExpressiveWidgetScaffold(
        targetTab = MainTab.SCHEDULE,
        palette = palette,
        outerPadding = 10.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (isLiveLesson) {
                val ringBmp = WidgetBackgroundRenderer.renderCircularProgressBitmap(
                    sizePx = 96,
                    progress = st.progress,
                    trackColor = palette.active.surfaceContainerHighest,
                    indicatorColor = palette.active.primary
                )
                Box(modifier = GlanceModifier.size(34.dp), contentAlignment = Alignment.Center) {
                    Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                }
                Spacer(GlanceModifier.width(8.dp))
            }
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = headline,
                    color = palette.active.primary,
                    fontSizeSp = 16f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 150f
                )
                WidgetFontText(
                    text = sub,
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    maxLines = 1,
                    maxWidthDp = 150f
                )
            }
        }
    }
}

@Composable
private fun CountdownWideStrip(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation
    ExpressiveWidgetScaffold(
        targetTab = MainTab.SCHEDULE,
        palette = palette,
        outerPadding = 8.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val ringBmp = WidgetBackgroundRenderer.renderCircularProgressBitmap(
                sizePx = 104,
                progress = if (st.currentLesson != null || st.isBreak) st.progress else 0.15f,
                trackColor = palette.active.surfaceContainerHighest,
                indicatorColor = palette.active.primary
            )
            Box(modifier = GlanceModifier.size(40.dp), contentAlignment = Alignment.Center) {
                Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                WidgetFontText(
                    text = WidgetStateReader.formatMinutesCompact(st.minutesLeft),
                    color = palette.active.onSurface,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 36f
                )
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = st.currentLesson?.subject ?: st.nextLesson?.subject ?: "Уроки окончены",
                    color = palette.active.onSurface,
                    fontSizeSp = 13f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 170f
                )
                WidgetFontText(
                    text = st.phaseLabel,
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    maxWidthDp = 170f
                )
            }
            if (vac != null) {
                Spacer(GlanceModifier.width(8.dp))
                Box(
                    modifier = GlanceModifier
                        .cornerRadius(12.dp)
                        .background(ColorProvider(palette.active.secondaryContainer))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    WidgetFontText(
                        text = if (vac.isCurrent) "Каникулы" else "${vac.daysUntilStart ?: 0} дн. до кан.",
                        color = palette.active.onSecondaryContainer,
                        fontSizeSp = 10f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 95f
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownCompactCard(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation
    ExpressiveWidgetScaffold(targetTab = MainTab.SCHEDULE, palette = palette, outerPadding = 10.dp, clickableRoot = false) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().clickable(openAppTabAction(MainTab.SCHEDULE)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val ringBmp = WidgetBackgroundRenderer.renderCircularProgressBitmap(
                sizePx = 112,
                progress = if (st.currentLesson != null || st.isBreak) st.progress else 0.15f,
                trackColor = palette.active.surfaceContainerHighest,
                indicatorColor = palette.active.primary
            )
            Box(modifier = GlanceModifier.size(40.dp), contentAlignment = Alignment.Center) {
                Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                WidgetFontText(
                    text = WidgetStateReader.formatMinutesCompact(st.minutesLeft),
                    color = palette.active.onSurface,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 36f
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = st.currentLesson?.subject ?: st.nextLesson?.subject ?: "Свободно",
                    color = palette.active.onSurface,
                    fontSizeSp = 12f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
                WidgetFontText(
                    text = st.phaseLabel,
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
            }
        }
        Spacer(GlanceModifier.height(6.dp))
        ExpressiveInnerCard(
            palette = palette,
            containerColor = palette.active.secondaryContainer,
            padding = 7.dp,
            onClick = openAppTabAction(MainTab.SCHEDULE),
            modifier = GlanceModifier.fillMaxWidth()
        ) {
            val vacText = when {
                vac == null -> "Нет данных о каникулах"
                vac.isCurrent -> "${vac.title} · сейчас"
                else -> "${vac.title} · ${vac.daysUntilStart ?: 0} дн."
            }
            WidgetFontText(
                text = vacText,
                color = palette.active.onSecondaryContainer,
                fontSizeSp = 9.5f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                maxWidthDp = 180f
            )
        }
        if (st.lessonsList.isNotEmpty()) {
            Spacer(GlanceModifier.height(6.dp))
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(st.lessonsList, itemId = { idx, it -> (it.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, lesson ->
                    val isCurrent = st.currentLesson?.id == lesson.id
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        ExpressiveSegmentedRow(
                            index = idx,
                            count = st.lessonsList.size,
                            palette = palette,
                            containerColor = if (isCurrent) palette.active.primaryContainer else palette.active.surfaceContainerHigh,
                            horizontalPadding = 8.dp,
                            verticalPadding = 4.dp,
                            onClick = openAppTabAction(MainTab.SCHEDULE)
                        ) {
                            Box(
                                modifier = GlanceModifier.defaultWeight(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                WidgetFontText(
                                    text = "${lesson.lessonNumber}. ${lesson.subject}",
                                    color = palette.active.onSurface,
                                    fontSizeSp = 10f,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    maxWidthDp = 120f
                                )
                            }
                            WidgetFontText(
                                text = "${lesson.startTime}–${lesson.endTime}",
                                color = palette.active.onSurfaceVariant,
                                fontSizeSp = 9.5f,
                                maxWidthDp = 70f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownWideSplit(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation
    val exam = snapshot.nextExam
    ExpressiveWidgetScaffold(targetTab = MainTab.SCHEDULE, palette = palette) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.primaryContainer,
                modifier = GlanceModifier.defaultWeight().fillMaxHeight()
            ) {
                WidgetFontText(
                    text = if (st.currentLesson != null) "До звонка" else "Следующий звонок",
                    color = palette.active.onPrimaryContainer,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Bold,
                    maxWidthDp = 130f
                )
                Spacer(GlanceModifier.height(4.dp))
                WidgetFontText(
                    text = if (st.minutesLeft > 0) "${st.minutesLeft} мин" else "Окончены",
                    color = palette.active.onPrimaryContainer,
                    fontSizeSp = 22f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 130f
                )
                Spacer(GlanceModifier.height(6.dp))
                val waveBmp = WidgetBackgroundRenderer.renderWavyProgressBitmap(
                    widthPx = 300,
                    heightPx = 22,
                    progress = if (st.currentLesson != null || st.isBreak) st.progress else 0f,
                    trackColor = palette.active.onPrimaryContainer.copy(alpha = 0.18f),
                    indicatorColor = palette.active.primary
                )
                Image(
                    provider = ImageProvider(waveBmp),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = GlanceModifier.fillMaxWidth().height(11.dp)
                )
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                ExpressiveInnerCard(
                    palette = palette,
                    containerColor = palette.active.secondaryContainer,
                    padding = 8.dp,
                    modifier = GlanceModifier.fillMaxWidth()
                ) {
                    WidgetFontText(
                        text = vac?.title ?: "Каникулы",
                        color = palette.active.onSecondaryContainer,
                        fontSizeSp = 11f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 130f
                    )
                    WidgetFontText(
                        text = when {
                            vac == null -> "Нет расписания"
                            vac.isCurrent -> "Идут сейчас (${vac.daysTotal} дн.)"
                            else -> "Через ${vac.daysUntilStart ?: 0} дн."
                        },
                        color = palette.active.onSecondaryContainer.copy(alpha = 0.85f),
                        fontSizeSp = 10f,
                        maxLines = 1,
                        maxWidthDp = 130f
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                ExpressiveInnerCard(
                    palette = palette,
                    padding = 8.dp,
                    onClick = openAppTabAction(MainTab.EXAMS),
                    modifier = GlanceModifier.fillMaxWidth()
                ) {
                    WidgetFontText(
                        text = exam?.name ?: "Экзамены",
                        color = palette.active.onSurface,
                        fontSizeSp = 11f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 130f
                    )
                    WidgetFontText(
                        text = exam?.date?.takeIf { it.isNotBlank() } ?: "Нет назначенных дат",
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 10f,
                        maxLines = 1,
                        maxWidthDp = 130f
                    )
                }
            }
        }
    }
}

@Composable
private fun CountdownExpanded(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation
    ExpressiveWidgetScaffold(targetTab = MainTab.SCHEDULE, palette = palette, clickableRoot = false) {
        ExpressiveWidgetHeader(
            title = "Звонки и каникулы",
            subtitle = st.phaseLabel,
            palette = palette,
            badgeText = vac?.daysUntilStart?.let { if (vac.isCurrent) "Каникулы" else "${it}д до кан." },
            showRefresh = true,
            onClick = openAppTabAction(MainTab.SCHEDULE)
        )
        Spacer(GlanceModifier.height(8.dp))
        LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            itemsIndexed(st.lessonsList, itemId = { idx, it -> (it.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, lesson ->
                val isCurrent = st.currentLesson?.id == lesson.id
                Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                    ExpressiveSegmentedRow(
                        index = idx,
                        count = st.lessonsList.size,
                        palette = palette,
                        containerColor = if (isCurrent) palette.active.primaryContainer else palette.active.surfaceContainerHigh,
                        horizontalPadding = 10.dp,
                        verticalPadding = 7.dp,
                        onClick = openAppTabAction(MainTab.SCHEDULE)
                    ) {
                        WidgetFontText(
                            text = "${lesson.lessonNumber}.",
                            color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.primary,
                            fontSizeSp = 12f,
                            fontWeight = FontWeight.Bold,
                            maxWidthDp = 24f
                        )
                        Spacer(GlanceModifier.width(6.dp))
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            WidgetFontText(
                                text = lesson.subject,
                                color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.onSurface,
                                fontSizeSp = 12f,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                maxWidthDp = 150f
                            )
                        }
                        WidgetFontText(
                            text = "${lesson.startTime}–${lesson.endTime}",
                            color = if (isCurrent) palette.active.onPrimaryContainer else palette.active.onSurfaceVariant,
                            fontSizeSp = 11f,
                            fontWeight = FontWeight.Bold,
                            maxWidthDp = 76f
                        )
                    }
                }
            }
        }
    }
}
