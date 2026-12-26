package ru.mesh.expressive.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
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
import java.util.Locale

class DashboardWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateReader.read(context)
        val palette = WidgetThemeResolver.resolvePalette(context)
        provideContent {
            MeshGlanceTheme(palette) {
                DashboardWidgetContent(snapshot = snapshot, palette = palette)
            }
        }
    }
}

class DashboardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DashboardWidget()
}

@Composable
fun DashboardWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette
) {
    if (!snapshot.isLoggedIn && snapshot.schedule.lessonsList.isEmpty() && snapshot.subjects.isEmpty()) {
        WidgetAuthRequiredContent(title = "Дневник МЭШ", palette = palette)
        return
    }
    when (WidgetBreakpoints.resolveMode(LocalSize.current)) {
        WidgetLayoutMode.COMPACT_ROW -> DashboardCompactRow(snapshot, palette)
        WidgetLayoutMode.WIDE_STRIP -> DashboardWideStrip(snapshot, palette)
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> DashboardBento(snapshot, palette)
        WidgetLayoutMode.WIDE_SPLIT -> DashboardWideSplit(snapshot, palette)
        WidgetLayoutMode.EXPANDED -> DashboardExpanded(snapshot, palette)
    }
}

@Composable
private fun DashboardCompactRow(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    ExpressiveWidgetScaffold(
        targetTab = MainTab.DASHBOARD,
        palette = palette,
        outerPadding = 10.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = focus?.subject ?: "Нет уроков",
                    color = palette.active.onSurface,
                    fontSizeSp = 13f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
                WidgetFontText(
                    text = "ДЗ: ${snapshot.tomorrowPendingCount} · ${focus?.startTime ?: "Свободно"}",
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
            }
            Box(
                modifier = GlanceModifier
                    .cornerRadius(10.dp)
                    .background(ColorProvider(palette.active.primaryContainer))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            ) {
                WidgetFontText(
                    text = gpaStr,
                    color = palette.active.onPrimaryContainer,
                    fontSizeSp = 13f,
                    fontWeight = FontWeight.Bold,
                    maxWidthDp = 42f
                )
            }
        }
    }
}

@Composable
private fun DashboardWideStrip(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    val bal = if (snapshot.hideBalance) "••• ₽" else snapshot.mealsBalance?.clientBalanceRub?.toInt()?.let { "$it ₽" } ?: "—"

    ExpressiveWidgetScaffold(
        targetTab = MainTab.DASHBOARD,
        palette = palette,
        outerPadding = 8.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.primaryContainer,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.SCHEDULE),
                modifier = GlanceModifier.defaultWeight().fillMaxHeight()
            ) {
                WidgetFontText("Урок", color = palette.active.onPrimaryContainer.copy(alpha = 0.75f), fontSizeSp = 9f, maxLines = 1, maxWidthDp = 90f)
                WidgetFontText(focus?.subject ?: "Нет", color = palette.active.onPrimaryContainer, fontSizeSp = 12f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 90f)
            }
            Spacer(GlanceModifier.width(4.dp))
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.tertiaryContainer,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.HOMEWORK),
                modifier = GlanceModifier.width(74.dp).fillMaxHeight()
            ) {
                WidgetFontText("ДЗ", color = palette.active.onTertiaryContainer.copy(alpha = 0.75f), fontSizeSp = 9f, maxLines = 1, maxWidthDp = 58f)
                WidgetFontText("${snapshot.tomorrowPendingCount}", color = palette.active.onTertiaryContainer, fontSizeSp = 13f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 58f)
            }
            Spacer(GlanceModifier.width(4.dp))
            ExpressiveInnerCard(
                palette = palette,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.MARKS),
                modifier = GlanceModifier.width(74.dp).fillMaxHeight()
            ) {
                WidgetFontText("GPA", color = palette.active.onSurfaceVariant, fontSizeSp = 9f, maxLines = 1, maxWidthDp = 58f)
                WidgetFontText(gpaStr, color = palette.active.onSurface, fontSizeSp = 13f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 58f)
            }
            Spacer(GlanceModifier.width(4.dp))
            ExpressiveInnerCard(
                palette = palette,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.MOSKVENOK),
                modifier = GlanceModifier.width(74.dp).fillMaxHeight()
            ) {
                WidgetFontText("Питание", color = palette.active.onSurfaceVariant, fontSizeSp = 9f, maxLines = 1, maxWidthDp = 58f)
                WidgetFontText(bal, color = palette.active.onSurface, fontSizeSp = 12f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 58f)
            }
        }
    }
}

@Composable
private fun BentoTile(
    label: String,
    value: String,
    bgColor: Color,
    labelColor: Color,
    valueColor: Color,
    topLeftPx: Float,
    topRightPx: Float,
    bottomRightPx: Float,
    bottomLeftPx: Float,
    targetTab: MainTab,
    modifier: GlanceModifier = GlanceModifier
) {
    val bmp = WidgetBackgroundRenderer.renderAsymmetricCardBitmap(
        widthPx = 280,
        heightPx = 140,
        fillColor = bgColor,
        topLeftPx = topLeftPx,
        topRightPx = topRightPx,
        bottomRightPx = bottomRightPx,
        bottomLeftPx = bottomLeftPx
    )
    Box(
        modifier = modifier.fillMaxHeight().clickable(openAppTabAction(targetTab)),
        contentAlignment = Alignment.CenterStart
    ) {
        Image(
            provider = ImageProvider(bmp),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = GlanceModifier.fillMaxSize()
        )
        Column(
            modifier = GlanceModifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WidgetFontText(
                text = label,
                color = labelColor,
                fontSizeSp = 9f,
                maxLines = 1,
                maxWidthDp = 120f
            )
            WidgetFontText(
                text = value,
                color = valueColor,
                fontSizeSp = 12f,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                maxWidthDp = 120f
            )
        }
    }
}

@Composable
private fun DashboardBento(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    val bal = if (snapshot.hideBalance) "••• ₽" else snapshot.mealsBalance?.clientBalanceRub?.toInt()?.let { "$it ₽" } ?: "—"
    val rOut = 42f
    val rIn = 18f

    ExpressiveWidgetScaffold(targetTab = MainTab.DASHBOARD, palette = palette, outerPadding = 10.dp) {
        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            BentoTile(
                label = "Урок",
                value = focus?.subject ?: "Нет",
                bgColor = palette.active.primaryContainer,
                labelColor = palette.active.onPrimaryContainer.copy(alpha = 0.75f),
                valueColor = palette.active.onPrimaryContainer,
                topLeftPx = rOut, topRightPx = rIn, bottomRightPx = rIn, bottomLeftPx = rIn,
                targetTab = MainTab.SCHEDULE,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(GlanceModifier.width(4.dp))
            BentoTile(
                label = "ДЗ ${snapshot.tomorrowDayTitle}",
                value = "${snapshot.tomorrowPendingCount} ост.",
                bgColor = palette.active.tertiaryContainer,
                labelColor = palette.active.onTertiaryContainer.copy(alpha = 0.75f),
                valueColor = palette.active.onTertiaryContainer,
                topLeftPx = rIn, topRightPx = rOut, bottomRightPx = rIn, bottomLeftPx = rIn,
                targetTab = MainTab.HOMEWORK,
                modifier = GlanceModifier.defaultWeight()
            )
        }
        Spacer(GlanceModifier.height(4.dp))
        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            BentoTile(
                label = "GPA",
                value = gpaStr,
                bgColor = palette.active.surfaceContainerHigh,
                labelColor = palette.active.onSurfaceVariant,
                valueColor = palette.active.onSurface,
                topLeftPx = rIn, topRightPx = rIn, bottomRightPx = rIn, bottomLeftPx = rOut,
                targetTab = MainTab.MARKS,
                modifier = GlanceModifier.defaultWeight()
            )
            Spacer(GlanceModifier.width(4.dp))
            BentoTile(
                label = "Питание",
                value = bal,
                bgColor = palette.active.surfaceContainerHigh,
                labelColor = palette.active.onSurfaceVariant,
                valueColor = palette.active.onSurface,
                topLeftPx = rIn, topRightPx = rIn, bottomRightPx = rOut, bottomLeftPx = rIn,
                targetTab = MainTab.MOSKVENOK,
                modifier = GlanceModifier.defaultWeight()
            )
        }
    }
}

@Composable
private fun DashboardWideSplit(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    ExpressiveWidgetScaffold(targetTab = MainTab.DASHBOARD, palette = palette) {
        Row(modifier = GlanceModifier.fillMaxSize()) {
            val bgBmp = WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                widthPx = 300,
                heightPx = 220,
                cornerRadiusPx = 32f,
                progress = if (snapshot.liveProgressBg && (st.currentLesson != null || st.isBreak)) st.progress else 0f,
                trackColor = palette.active.surfaceContainerHigh,
                fillColor = palette.active.primaryContainer,
                outlineColor = palette.active.outline,
                wavyEdge = st.currentLesson != null && snapshot.wavyProgress && snapshot.liveProgressBg
            )
            Box(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                Image(provider = ImageProvider(bgBmp), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
                Column(modifier = GlanceModifier.fillMaxSize().padding(10.dp)) {
                    WidgetFontText(
                        text = if (st.currentLesson != null) "Сейчас" else if (st.isShowingTomorrow) "Завтра" else "Далее",
                        color = palette.active.primary,
                        fontSizeSp = 11f,
                        fontWeight = FontWeight.Bold,
                        maxWidthDp = 120f
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    WidgetFontText(
                        text = focus?.subject ?: "Уроки окончены",
                        color = palette.active.onSurface,
                        fontSizeSp = 14f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        maxWidthDp = 120f
                    )
                    Spacer(GlanceModifier.defaultWeight())
                    WidgetFontText(
                        text = st.phaseLabel,
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 10f,
                        maxLines = 1,
                        maxWidthDp = 120f
                    )
                }
            }
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                ExpressiveInnerCard(
                    palette = palette,
                    containerColor = palette.active.tertiaryContainer,
                    padding = 8.dp,
                    onClick = openAppTabAction(MainTab.HOMEWORK),
                    modifier = GlanceModifier.fillMaxWidth()
                ) {
                    WidgetFontText(
                        text = "ДЗ ${snapshot.tomorrowDayTitle}: ${snapshot.tomorrowPendingCount}",
                        color = palette.active.onTertiaryContainer,
                        fontSizeSp = 11f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 120f
                    )
                }
                Spacer(GlanceModifier.height(6.dp))
                ExpressiveInnerCard(
                    palette = palette,
                    padding = 8.dp,
                    onClick = openAppTabAction(MainTab.MARKS),
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                ) {
                    val (gpaBg, gpaFg) = WidgetThemeResolver.gpaColors(snapshot.gpa, palette.isDarkActive, snapshot.fiveColorThreshold)
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier.defaultWeight(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            WidgetFontText(
                                text = "Оценки",
                                color = palette.active.onSurface,
                                fontSizeSp = 11f,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                maxWidthDp = 80f
                            )
                        }
                        Box(
                            modifier = GlanceModifier
                                .cornerRadius(99.dp)
                                .background(ColorProvider(if (snapshot.gpa > 0.0) gpaBg else palette.active.surfaceContainerHighest))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            WidgetFontText(
                                text = gpaStr,
                                color = if (snapshot.gpa > 0.0) gpaFg else palette.active.onSurfaceVariant,
                                fontSizeSp = 10f,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                maxWidthDp = 44f
                            )
                        }
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    val maxRows = if (LocalSize.current.height >= 150.dp) 3 else 2
                    val marksToShow = snapshot.recentMarks.take(maxRows)
                    if (marksToShow.isEmpty()) {
                        WidgetFontText(
                            text = "Оценок пока нет",
                            color = palette.active.onSurfaceVariant,
                            fontSizeSp = 10f,
                            maxLines = 1,
                            maxWidthDp = 120f
                        )
                    } else {
                        marksToShow.forEachIndexed { idx, m ->
                            if (idx > 0) Spacer(GlanceModifier.height(3.dp))
                            Row(
                                modifier = GlanceModifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    WidgetFontText(
                                        text = m.subject.ifBlank { "Предмет" },
                                        color = palette.active.onSurfaceVariant,
                                        fontSizeSp = 10f,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        maxWidthDp = 96f
                                    )
                                }
                                if (m.weight > 1.0) {
                                    Spacer(GlanceModifier.width(4.dp))
                                    val weightLabel = if (m.weight % 1.0 == 0.0) "×${m.weight.toInt()}" else "×${m.weight}"
                                    WidgetFontText(
                                        text = weightLabel,
                                        color = palette.active.onSurfaceVariant,
                                        fontSizeSp = 9f,
                                        maxLines = 1,
                                        maxWidthDp = 28f
                                    )
                                }
                                Spacer(GlanceModifier.width(4.dp))
                                ExpressiveMarkPill(
                                    mark = m,
                                    isDark = palette.isDarkActive,
                                    size = 20.dp,
                                    cornerRadius = 6.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardExpanded(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val st = snapshot.schedule
    val focus = st.currentLesson ?: st.nextLesson
    val gpaStr = if (snapshot.gpa > 0.0) String.format(Locale.US, "%.2f", snapshot.gpa) else "—"
    val bal = if (snapshot.hideBalance) "••• ₽" else snapshot.mealsBalance?.clientBalanceRub?.toInt()?.let { "$it ₽" } ?: "—"

    ExpressiveWidgetScaffold(targetTab = MainTab.DASHBOARD, palette = palette) {
        ExpressiveWidgetHeader(
            title = "${snapshot.studentName}${snapshot.className.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}",
            subtitle = "Обновлено в ${snapshot.updatedAtTime}",
            palette = palette,
            badgeText = "GPA $gpaStr",
            showRefresh = true
        )
        Spacer(GlanceModifier.height(8.dp))

        val bgBmp = WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
            widthPx = 560,
            heightPx = 140,
            cornerRadiusPx = 32f,
            progress = if (snapshot.liveProgressBg && (st.currentLesson != null || st.isBreak)) st.progress else 0f,
            trackColor = palette.active.surfaceContainerHigh,
            fillColor = palette.active.primaryContainer,
            outlineColor = palette.active.outline,
            wavyEdge = st.currentLesson != null && snapshot.wavyProgress && snapshot.liveProgressBg
        )
        Box(modifier = GlanceModifier.fillMaxWidth().height(58.dp)) {
            Image(provider = ImageProvider(bgBmp), contentDescription = null, contentScale = ContentScale.FillBounds, modifier = GlanceModifier.fillMaxSize())
            Row(modifier = GlanceModifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    WidgetFontText(
                        text = focus?.subject ?: "Уроки окончены",
                        color = palette.active.onSurface,
                        fontSizeSp = 14f,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        maxWidthDp = 190f
                    )
                    WidgetFontText(
                        text = st.phaseLabel,
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 11f,
                        maxLines = 1,
                        maxWidthDp = 190f
                    )
                }
                if (snapshot.showRoom) {
                    focus?.room?.takeIf { it.isNotBlank() }?.let { r ->
                        WidgetFontText(
                            text = "к. $r",
                            color = palette.active.primary,
                            fontSizeSp = 12f,
                            fontWeight = FontWeight.Bold,
                            maxWidthDp = 56f
                        )
                    }
                }
            }
        }

        Spacer(GlanceModifier.height(8.dp))

        Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
            ExpressiveInnerCard(
                palette = palette,
                onClick = openAppTabAction(MainTab.HOMEWORK),
                modifier = GlanceModifier.defaultWeight().fillMaxHeight()
            ) {
                WidgetFontText(
                    text = "ДЗ ${snapshot.tomorrowDayTitle} (${snapshot.tomorrowPendingCount})",
                    color = palette.active.onSurface,
                    fontSizeSp = 12f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
                Spacer(GlanceModifier.height(4.dp))
                snapshot.tomorrowPendingHomeworks.take(3).forEach { hw ->
                    WidgetFontText(
                        text = "• ${hw.subject}",
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 11f,
                        maxLines = 1,
                        maxWidthDp = 120f
                    )
                }
                if (snapshot.tomorrowPendingHomeworks.isEmpty()) {
                    WidgetFontText(
                        text = if (snapshot.tomorrowAllHomeworks.isEmpty()) "Заданий нет" else "Всё готово",
                        color = palette.active.primary,
                        fontSizeSp = 11f,
                        maxWidthDp = 120f
                    )
                }
            }
            Spacer(GlanceModifier.width(8.dp))
            ExpressiveInnerCard(
                palette = palette,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.MARKS),
                modifier = GlanceModifier.defaultWeight().fillMaxHeight()
            ) {
                WidgetFontText(
                    text = "Оценки",
                    color = palette.active.onSurface,
                    fontSizeSp = 12f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
                Spacer(GlanceModifier.height(4.dp))
                val latestMarks = snapshot.recentMarks.take(3)
                if (latestMarks.isEmpty()) {
                    WidgetFontText(
                        text = "Оценок пока нет",
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 10f,
                        maxLines = 1,
                        maxWidthDp = 120f
                    )
                } else {
                    latestMarks.forEachIndexed { idx, m ->
                        if (idx > 0) Spacer(GlanceModifier.height(3.dp))
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExpressiveMarkPill(
                                mark = m,
                                isDark = palette.isDarkActive,
                                size = 18.dp,
                                cornerRadius = 5.dp
                            )
                            Spacer(GlanceModifier.width(5.dp))
                            Box(
                                modifier = GlanceModifier.defaultWeight(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                WidgetFontText(
                                    text = m.subject.ifBlank { "Предмет" },
                                    color = palette.active.onSurface,
                                    fontSizeSp = 10f,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    maxWidthDp = 82f
                                )
                            }
                            val dateStr = formatWidgetMarkDateShort(m.date.ifBlank { m.createdAt })
                            if (dateStr.isNotBlank()) {
                                Spacer(GlanceModifier.width(4.dp))
                                WidgetFontText(
                                    text = dateStr,
                                    color = palette.active.onSurfaceVariant,
                                    fontSizeSp = 9f,
                                    maxLines = 1,
                                    maxWidthDp = 34f
                                )
                            }
                        }
                    }
                }
                Spacer(GlanceModifier.defaultWeight())
                WidgetFontText(
                    text = "${ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.campusCardName}: $bal",
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
            }
        }
    }
}
