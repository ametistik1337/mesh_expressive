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
import ru.mesh.expressive.data.model.FeedEventItem
import ru.mesh.expressive.ui.viewmodel.MainTab
import kotlin.math.roundToInt

class EventsAttendanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateReader.read(context)
        val palette = WidgetThemeResolver.resolvePalette(context)
        provideContent {
            MeshGlanceTheme(palette) {
                EventsAttendanceWidgetContent(snapshot = snapshot, palette = palette)
            }
        }
    }
}

class EventsAttendanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = EventsAttendanceWidget()
}

@Composable
fun EventsAttendanceWidgetContent(
    snapshot: WidgetSnapshot,
    palette: WidgetPalette
) {
    if (!snapshot.isLoggedIn && snapshot.attendance == null && snapshot.eventsFeed.isEmpty()) {
        WidgetAuthRequiredContent(title = "Лента и посещаемость", palette = palette)
        return
    }
    when (WidgetBreakpoints.resolveMode(LocalSize.current)) {
        WidgetLayoutMode.COMPACT_ROW -> EventsCompactRow(snapshot, palette)
        WidgetLayoutMode.WIDE_STRIP -> EventsWideStrip(snapshot, palette)
        WidgetLayoutMode.SQUARE_OR_TALL,
        WidgetLayoutMode.MEDIUM_WIDE -> EventsScrollList(snapshot, palette, compact = true)
        WidgetLayoutMode.WIDE_SPLIT -> EventsWideSplit(snapshot, palette)
        WidgetLayoutMode.EXPANDED -> EventsScrollList(snapshot, palette, compact = false)
    }
}

private fun formatEventHeadline(ev: FeedEventItem): String {
    return when {
        !ev.markValue.isNullOrBlank() && ev.subjectName.isNotBlank() ->
            "${ev.subjectName}: ${ev.markValue}"
        ev.subjectName.isNotBlank() ->
            ev.subjectName
        ev.description.isNotBlank() ->
            ev.description
        else ->
            ev.category.ifBlank { "Событие" }
    }
}

private fun formatEventSubline(ev: FeedEventItem): String {
    val parts = listOfNotNull(
        ev.category.takeIf { it.isNotBlank() },
        ev.actionLabel.takeIf { it.isNotBlank() },
        ev.description.takeIf { it.isNotBlank() && it != ev.subjectName }
    )
    return parts.joinToString(" · ")
}

@Composable
private fun EventsCompactRow(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val pct = snapshot.attendance?.percentage?.roundToInt() ?: 100
    val evCount = snapshot.eventsFeed.size
    ExpressiveWidgetScaffold(
        targetTab = MainTab.EVENTS_FEED,
        palette = palette,
        outerPadding = 10.dp,
        cornerRadius = WidgetTokens.CompactRadius
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            val ringBmp = WidgetBackgroundRenderer.renderCircularProgressBitmap(
                sizePx = 96,
                progress = (pct / 100f).coerceIn(0f, 1f),
                trackColor = palette.active.surfaceContainerHighest,
                indicatorColor = palette.active.primary
            )
            Box(modifier = GlanceModifier.size(34.dp), contentAlignment = Alignment.Center) {
                Image(provider = ImageProvider(ringBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
            }
            Spacer(GlanceModifier.width(8.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                WidgetFontText(
                    text = "Посещ. $pct%",
                    color = palette.active.onSurface,
                    fontSizeSp = 13f,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
                WidgetFontText(
                    text = if (evCount > 0) "Событий: $evCount" else "Лента пуста",
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 10f,
                    maxLines = 1,
                    maxWidthDp = 120f
                )
            }
        }
    }
}

@Composable
private fun EventsWideStrip(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val pct = snapshot.attendance?.percentage?.roundToInt() ?: 100
    val events = snapshot.eventsFeed
    ExpressiveWidgetScaffold(
        targetTab = MainTab.EVENTS_FEED,
        palette = palette,
        outerPadding = 8.dp,
        cornerRadius = WidgetTokens.CompactRadius,
        clickableRoot = false
    ) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.secondaryContainer,
                radius = 12.dp,
                padding = 8.dp,
                onClick = openAppTabAction(MainTab.ATTENDANCE),
                modifier = GlanceModifier.width(84.dp).fillMaxHeight()
            ) {
                WidgetFontText("Посещ.", color = palette.active.onSecondaryContainer.copy(alpha = 0.8f), fontSizeSp = 9f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 68f)
                Spacer(GlanceModifier.defaultWeight())
                WidgetFontText("$pct%", color = palette.active.onSecondaryContainer, fontSizeSp = 17f, fontWeight = FontWeight.Bold, maxLines = 1, maxWidthDp = 68f)
            }
            Spacer(GlanceModifier.width(8.dp))
            if (events.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.EVENTS_FEED)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText("Событий пока нет", color = palette.active.onSurfaceVariant, fontSizeSp = 11f, maxWidthDp = 150f)
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(events, itemId = { idx, ev -> (ev.id.ifBlank { "$idx" }).hashCode().toLong() }) { _, ev ->
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .cornerRadius(8.dp)
                                    .background(ColorProvider(palette.active.surfaceContainerHigh))
                                    .clickable(openAppTabAction(MainTab.EVENTS_FEED))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = GlanceModifier.defaultWeight(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    WidgetFontText(
                                        text = formatEventHeadline(ev),
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        maxWidthDp = 140f
                                    )
                                }
                                if (ev.formattedTime.isNotBlank()) {
                                    Spacer(GlanceModifier.width(4.dp))
                                    WidgetFontText(ev.formattedTime, color = palette.active.onSurfaceVariant, fontSizeSp = 10f, maxWidthDp = 48f)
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
private fun EventsWideSplit(snapshot: WidgetSnapshot, palette: WidgetPalette) {
    val pct = snapshot.attendance?.percentage?.roundToInt() ?: 100
    val rank = snapshot.rating
    val events = snapshot.eventsFeed
    ExpressiveWidgetScaffold(targetTab = MainTab.ATTENDANCE, palette = palette, clickableRoot = false) {
        Row(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveInnerCard(
                palette = palette,
                containerColor = palette.active.secondaryContainer,
                onClick = openAppTabAction(MainTab.ATTENDANCE),
                modifier = GlanceModifier.width(106.dp).fillMaxHeight()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val cookieBmp = WidgetBackgroundRenderer.renderScallopedBadgeBitmap(
                        sizePx = 72,
                        fillColor = palette.active.tertiary
                    )
                    Box(modifier = GlanceModifier.size(28.dp), contentAlignment = Alignment.Center) {
                        Image(provider = ImageProvider(cookieBmp), contentDescription = null, modifier = GlanceModifier.fillMaxSize())
                        WidgetFontText(
                            text = if (rank != null && rank.classRank > 0) "#${rank.classRank}" else "$pct%",
                            color = palette.active.onTertiary,
                            fontSizeSp = 10f,
                            fontWeight = FontWeight.Bold,
                            maxWidthDp = 26f
                        )
                    }
                    Spacer(GlanceModifier.width(6.dp))
                    WidgetFontText(
                        text = "$pct%",
                        color = palette.active.onSecondaryContainer,
                        fontSizeSp = 16f,
                        fontWeight = FontWeight.Bold,
                        maxWidthDp = 56f
                    )
                }
                Spacer(GlanceModifier.defaultWeight())
                val missed = (snapshot.attendance?.unexcusedAbsences ?: 0) + (snapshot.attendance?.excusedAbsences ?: 0)
                WidgetFontText(
                    text = "Пропусков: $missed\n${rank?.let { "Класс: ${it.classRank}/${it.totalInClass}" } ?: "Посещаемость"}",
                    color = palette.active.onSecondaryContainer.copy(alpha = 0.85f),
                    fontSizeSp = 10f,
                    maxLines = 2,
                    maxWidthDp = 90f
                )
            }
            Spacer(GlanceModifier.width(10.dp))
            if (events.isEmpty()) {
                Box(
                    modifier = GlanceModifier.defaultWeight().fillMaxHeight().clickable(openAppTabAction(MainTab.EVENTS_FEED)),
                    contentAlignment = Alignment.Center
                ) {
                    WidgetFontText(
                        text = "Лента событий пуста",
                        color = palette.active.onSurfaceVariant,
                        fontSizeSp = 11f,
                        maxWidthDp = 150f
                    )
                }
            } else {
                LazyColumn(modifier = GlanceModifier.defaultWeight().fillMaxHeight()) {
                    itemsIndexed(events, itemId = { idx, ev -> (ev.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, ev ->
                        Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                            ExpressiveSegmentedRow(
                                index = idx,
                                count = events.size,
                                palette = palette,
                                horizontalPadding = 8.dp,
                                verticalPadding = 5.dp,
                                onClick = openAppTabAction(MainTab.EVENTS_FEED)
                            ) {
                                Column(modifier = GlanceModifier.defaultWeight()) {
                                    WidgetFontText(
                                        text = formatEventHeadline(ev),
                                        color = palette.active.onSurface,
                                        fontSizeSp = 11f,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        maxWidthDp = 140f
                                    )
                                    val sub = formatEventSubline(ev)
                                    if (sub.isNotBlank()) {
                                        WidgetFontText(
                                            text = sub,
                                            color = palette.active.onSurfaceVariant,
                                            fontSizeSp = 9.5f,
                                            maxLines = 1,
                                            maxWidthDp = 140f
                                        )
                                    }
                                }
                                if (ev.formattedTime.isNotBlank()) {
                                    Spacer(GlanceModifier.width(4.dp))
                                    WidgetFontText(
                                        text = ev.formattedTime,
                                        color = palette.active.onSurfaceVariant,
                                        fontSizeSp = 10f,
                                        maxWidthDp = 48f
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
private fun EventsScrollList(snapshot: WidgetSnapshot, palette: WidgetPalette, compact: Boolean) {
    val pct = snapshot.attendance?.percentage?.roundToInt() ?: 100
    val rank = snapshot.rating
    val events = snapshot.eventsFeed

    ExpressiveWidgetScaffold(
        targetTab = MainTab.EVENTS_FEED,
        palette = palette,
        outerPadding = if (compact) 10.dp else 12.dp,
        clickableRoot = false
    ) {
        ExpressiveWidgetHeader(
            title = if (compact) "Лента" else "Лента и посещаемость",
            subtitle = if (compact) null else rank?.let { "Рейтинг в классе: ${it.classRank} из ${it.totalInClass}" } ?: "Посещаемость $pct%",
            palette = palette,
            badgeText = "$pct%",
            showRefresh = !compact,
            onClick = openAppTabAction(MainTab.EVENTS_FEED)
        )
        Spacer(GlanceModifier.height(if (compact) 6.dp else 8.dp))
        if (events.isEmpty()) {
            Box(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight().clickable(openAppTabAction(MainTab.EVENTS_FEED)),
                contentAlignment = Alignment.Center
            ) {
                WidgetFontText(
                    text = "Событий пока нет",
                    color = palette.active.onSurfaceVariant,
                    fontSizeSp = 12f,
                    maxWidthDp = 160f
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                itemsIndexed(events, itemId = { idx, ev -> (ev.id.ifBlank { "$idx" }).hashCode().toLong() }) { idx, ev ->
                    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 3.dp)) {
                        ExpressiveSegmentedRow(
                            index = idx,
                            count = events.size,
                            palette = palette,
                            horizontalPadding = if (compact) 8.dp else 10.dp,
                            verticalPadding = if (compact) 6.dp else 8.dp,
                            onClick = openAppTabAction(MainTab.EVENTS_FEED)
                        ) {
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                WidgetFontText(
                                    text = formatEventHeadline(ev),
                                    color = palette.active.onSurface,
                                    fontSizeSp = if (compact) 11f else 12f,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    maxWidthDp = 180f
                                )
                                val sub = formatEventSubline(ev)
                                if (sub.isNotBlank()) {
                                    WidgetFontText(
                                        text = sub,
                                        color = palette.active.onSurfaceVariant,
                                        fontSizeSp = 10f,
                                        maxLines = 1,
                                        maxWidthDp = 180f
                                    )
                                }
                            }
                            if (ev.formattedTime.isNotBlank()) {
                                Spacer(GlanceModifier.width(6.dp))
                                WidgetFontText(
                                    text = ev.formattedTime,
                                    color = palette.active.onSurfaceVariant,
                                    fontSizeSp = 10f,
                                    maxWidthDp = 48f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
