package ru.mesh.expressive.ui.widgets

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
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

class HomeworkWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateReader.read(context)
        val palette = WidgetThemeResolver.resolvePalette(context)
        provideContent {
            MeshGlanceTheme(palette) {
                HomeworkWidgetContent(snapshot = snapshot, palette = palette)
            }
        }
    }
}

class HomeworkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HomeworkWidget()
}

@Composable
fun HomeworkWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette
) {
    if (!snapshot.isLoggedIn && snapshot.tomorrowAllHomeworks.isEmpty()) {
        WidgetAuthRequiredContent(title = "Домашние задания", palette = palette)
        return
    }
    when (WidgetBreakpoints.resolveMode(LocalSize.current)) {
        WidgetLayoutMode.COMPACT_ROW -> HomeworkCompactRow(snapshot, palette)
        WidgetLayoutMode.WIDE_STRIP -> HomeworkWideStrip(snapshot, palette)
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> HomeworkTomorrowList(snapshot, palette, compact = true)
        WidgetLayoutMode.WIDE_SPLIT -> HomeworkWideSplit(snapshot, palette)
        WidgetLayoutMode.EXPANDED -> HomeworkTomorrowList(snapshot, palette, compact = false)
    }
}

@Composable
private fun HomeworkCompactRow(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val count = snapshot.tomorrowPendingCount
    val hasTasks = count > 0
    ExpressiveWidgetScaffold(
        targetTab = MainTab.HOMEWORK,
        palette = palette,
        outerPadding = 10.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier
                    .size(34.dp)
                    .cornerRadius(11.dp)
                    .background(ColorProvider(if (hasTasks) palette.active.tertiaryContainer else palette.active.primaryContainer)),
                contentAlignment = Alignment.Center
            ) {
                WidgetFontText(
                    text = if (hasTasks) "$count" else "✓",
                    color = if (hasTasks) palette.active.onTertiaryContainer else palette.active.onPrimaryContainer,
                    fontSizeSp = 15f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 30f
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = if (hasTasks) "ДЗ ${snapshot.tomorrowDayTitle}" else "Всё выполнено",
                    color = palette.active.onSurface,
                    fontSizeSp = 12f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 150f
                )
                val sub = when {
                    snapshot.tomorrowAllHomeworks.isEmpty() -> "Заданий ${snapshot.tomorrowDayTitle} нет"
                    snapshot.digitalTestCount > 0 -> "ЦДЗ: ${snapshot.digitalTestCount} · Выполнено: ${snapshot.tomorrowDoneCount}/${snapshot.tomorrowAllHomeworks.size}"
                    else -> "Выполнено: ${snapshot.tomorrowDoneCount}/${snapshot.tomorrowAllHomeworks.size}"
                }
                WidgetFontText(
                    text = sub,
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    maxWidthDp = 150f
                )
            }
        }
    }
}

@Composable
private fun HomeworkWideStrip(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val list = snapshot.tomorrowPendingHomeworks
    ExpressiveWidgetScaffold(
        targetTab = MainTab.HOMEWORK,
        palette = palette,
        outerPadding = 8.dp,
        cornerRadius = WidgetTokens.CompactRadius,
        clickableRoot = false
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.tertiaryContainer,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.HOMEWORK),
                modifier = GlanceModifier.width(102.dp).fillMaxHeight()
            ) {
                WidgetFontText(
                    text = "ДЗ ${snapshot.tomorrowDayTitle}",
                    color = palette.active.onTertiaryContainer.copy(alpha = 0.8f),
                    fontSizeSp = 9f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 86f
                )
                Spacer(GlanceModifier.defaultWeight())
                WidgetFontText(
                    text = "${snapshot.tomorrowPendingCount}",
                    color = palette.active.onTertiaryContainer,
                    fontSizeSp = 20f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 86f
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            if (list.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.HOMEWORK)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText(
                        text = if (snapshot.tomorrowAllHomeworks.isEmpty()) "На завтра ДЗ нет" else "На завтра всё выполнено",
                        color = palette.active.primary,
                        fontSizeSp = 11f,
                        fontWeight = FontWeight.Bold,
                        maxWidthDp = 160f
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(list, itemId = { idx, hw -> (hw.id.ifBlank { "$idx" }).hashCode().toLong() }) { _, hw ->
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .cornerRadius(8.dp)
                                    .background(ColorProvider(palette.active.surfaceContainerHigh))
                                    .clickable(openAppTabAction(MainTab.HOMEWORK))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    WidgetFontText(
                                        text = hw.subject,
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        maxWidthDp = 150f
                                    )
                                }
                                if (hw.hasDigitalTest) {
                                    WidgetFontText(
                                        text = "ЦДЗ",
                                        color = palette.active.tertiary,
                                        fontSizeSp = 10f,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        maxWidthDp = 36f
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkWideSplit(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val list = snapshot.tomorrowPendingHomeworks
    ExpressiveWidgetScaffold(targetTab = MainTab.HOMEWORK, palette = palette, clickableRoot = false) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.tertiaryContainer,
                radius = WidgetTokens.InnerRadius,
                onClick = openAppTabAction(MainTab.HOMEWORK),
                modifier = GlanceModifier.width(104.dp).fillMaxHeight()
            ) {
                WidgetFontText(
                    text = "ДЗ ${snapshot.tomorrowDayTitle}",
                    color = palette.active.onTertiaryContainer,
                    fontSizeSp = 11f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 88f
                )
                Spacer(GlanceModifier.defaultWeight())
                WidgetFontText(
                    text = "${snapshot.tomorrowPendingCount}",
                    color = palette.active.onTertiaryContainer,
                    fontSizeSp = 26f,
                    fontWeight = FontWeight.Bold,
                    maxWidthDp = 88f
                )
                Spacer(GlanceModifier.defaultWeight())
                WidgetFontText(
                    text = "ЦДЗ: ${snapshot.digitalTestCount} · Готово: ${snapshot.tomorrowDoneCount}/${snapshot.tomorrowAllHomeworks.size}",
                    color = palette.active.onTertiaryContainer.copy(alpha = 0.85f),
                    fontSizeSp = 9.5f,
                    maxLines = 2,
                    maxWidthDp = 88f
                )
            }
            Spacer(GlanceModifier.width(10.dp))
            if (list.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.HOMEWORK)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText(
                        text = if (snapshot.tomorrowAllHomeworks.isEmpty()) "Заданий ${snapshot.tomorrowDayTitle} нет" else "Всё выполнено",
                        color = palette.active.primary,
                        fontSizeSp = 12f,
                        fontWeight = FontWeight.Bold,
                        maxWidthDp = 160f
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(list, itemId = { idx, hw -> (hw.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, hw ->
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            ExpressiveSegmentedRow(
                                index = idx,
                                count = list.size,
                                palette = palette,
                                horizontalPadding = 8.dp,
                                verticalPadding = 5.dp,
                                onClick = openAppTabAction(MainTab.HOMEWORK)
                            ) {
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    WidgetFontText(
                                        text = hw.subject,
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        maxWidthDp = 140f
                                    )
                                    WidgetFontText(
                                        text = hw.description.ifBlank { "Без описания" },
                                        color = palette.active.onSurfaceVariant,
                                        fontSizeSp = 10f,
                                        maxLines = 1,
                                        maxWidthDp = 140f
                                    )
                                }
                                if (hw.hasDigitalTest) {
                                    Spacer(GlanceModifier.width(4.dp))
                                    WidgetFontText("ЦДЗ", color = palette.active.tertiary, fontSizeSp = 10f, fontWeight = FontWeight.Bold, maxWidthDp = 36f)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeworkTomorrowList(snapshot: WidgetSnapshot, palette: WidgetPalette, compact: Boolean) {
    val list = snapshot.tomorrowPendingHomeworks
    ExpressiveWidgetScaffold(
        targetTab = MainTab.HOMEWORK,
        palette = palette,
        outerPadding = if (compact) 10.dp else 12.dp,
        clickableRoot = false
    ) {
        ExpressiveWidgetHeader(
            title = if (compact) "ДЗ ${snapshot.tomorrowDayTitle}" else "Домашка ${snapshot.tomorrowDayTitle}",
            subtitle = if (compact) null else "ЦДЗ: ${snapshot.digitalTestCount} · Выполнено ${snapshot.tomorrowDoneCount} из ${snapshot.tomorrowAllHomeworks.size}",
            palette = palette,
            badgeText = "${snapshot.tomorrowPendingCount}",
            showRefresh = !compact,
            onClick = openAppTabAction(MainTab.HOMEWORK)
        )
        Spacer(GlanceModifier.height(if (compact) 6.dp else 8.dp))
        if (list.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(openAppTabAction(MainTab.HOMEWORK)),
                contentAlignment = Alignment.Center
            ) {
                WidgetFontText(
                    text = if (snapshot.tomorrowAllHomeworks.isEmpty()) "Заданий ${snapshot.tomorrowDayTitle} нет" else "Всё на завтра выполнено",
                    color = palette.active.primary,
                    fontSizeSp = 12f,
                    fontWeight = FontWeight.Bold,
                    maxWidthDp = 180f
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(list, itemId = { idx, hw -> (hw.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, hw ->
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        ExpressiveSegmentedRow(
                            index = idx,
                            count = list.size,
                            palette = palette,
                            horizontalPadding = if (compact) 8.dp else 10.dp,
                            verticalPadding = if (compact) 6.dp else 8.dp,
                            onClick = openAppTabAction(MainTab.HOMEWORK)
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(20.dp)
                                    .cornerRadius(6.dp)
                                    .background(ColorProvider(palette.active.surfaceContainerHighest))
                                    .clickable(
                                        actionRunCallback<ToggleHomeworkDoneAction>(
                                            actionParametersOf(WidgetExtras.PARAM_HOMEWORK_ID to hw.id)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                WidgetFontText(
                                    text = if (hw.isDone) "✓" else "",
                                    color = palette.active.primary,
                                    fontSizeSp = 11f,
                                    fontWeight = FontWeight.Bold,
                                    maxWidthDp = 18f
                                )
                            }
                            Spacer(GlanceModifier.width(8.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = GlanceModifier.defaultWeight(),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        WidgetFontText(
                                            text = hw.subject,
                                            color = palette.active.onSurface,
                                            fontSizeSp = if (compact) 11f else 12f,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            maxWidthDp = 150f
                                        )
                                    }
                                    if (hw.hasDigitalTest) {
                                        WidgetFontText(
                                            text = "ЦДЗ",
                                            color = palette.active.tertiary,
                                            fontSizeSp = 10f,
                                            fontWeight = FontWeight.Bold,
                                            maxWidthDp = 36f
                                        )
                                    }
                                }
                                WidgetFontText(
                                    text = hw.description.ifBlank { "Задание в карточке" },
                                    color = palette.active.onSurfaceVariant,
                                    fontSizeSp = 10f,
                                    maxLines = if (compact) 1 else 2,
                                    maxWidthDp = 180f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
