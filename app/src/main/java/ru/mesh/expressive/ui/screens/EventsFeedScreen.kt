package ru.mesh.expressive.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DynamicFeed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.FeedEventItem
import ru.mesh.expressive.ui.components.ExpressiveEmptyState
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.components.M3SplitFilterButton
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel

@Composable
fun EventsFeedScreen(viewModel: MeshMainViewModel) {
    val events by viewModel.eventsFeed.collectAsState()
    val isLoading by viewModel.isEventsFeedLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshEventsFeed()
    }

    LaunchedEffect(events) {
        viewModel.markEventsFeedAsRead(events)
    }

    EventsFeedContent(
        events = events,
        isRefreshing = isLoading || isRefreshing,
        onRefresh = { viewModel.refreshEventsFeed() }
    )
}

@Composable
fun EventsFeedContent(
    events: List<FeedEventItem>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    var selectedFilter by remember { mutableStateOf("Все") }
    val filters = remember { listOf("Все", "Оценка", "Задание", "Комментарий") }

    val filteredEvents = remember(events, selectedFilter) {
        if (selectedFilter == "Все") {
            events
        } else {
            events.filter { it.category == selectedFilter }
        }
    }

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
        ) {
            item {
                M3SplitFilterButton(
                    items = filters,
                    selectedItem = selectedFilter,
                    onItemSelected = { selectedFilter = it },
                    label = { it },
                    isActiveFilter = selectedFilter != "Все",
                    onReset = { selectedFilter = "Все" },
                    trailingInfo = "${filteredEvents.size} соб.",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp)
                )
            }

            if (filteredEvents.isEmpty()) {
                item {
                    ExpressiveEmptyState(
                        title = if (isRefreshing) "Загрузка..." else "Здесь ничего нет",
                        subtitle = if (isRefreshing) {
                            "Получаем ленту событий из МЭШ"
                        } else {
                            "События по выбранному фильтру отсутствуют"
                        },
                        icon = Icons.Rounded.DynamicFeed
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredEvents,
                    key = { idx, item -> "${item.id}_$idx" }
                ) { _, item ->
                    FeedEventCard(item = item)
                }
            }
        }
    }
}

@Composable
private fun FeedEventCard(item: FeedEventItem) {
    val actionBg = when (item.actionLabel) {
        "Добавлено" -> ScoreGreenContainer
        "Удалено" -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val actionFg = when (item.actionLabel) {
        "Добавлено" -> ScoreGreen
        "Удалено" -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = PillShape, color = actionBg) {
                        Text(
                            text = item.actionLabel,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = actionFg
                        )
                    }
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = item.category,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (item.formattedTime.isNotBlank()) {
                    Text(
                        text = item.formattedTime,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.subjectName.ifBlank { "Предмет" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val metaParts = buildList {
                        if (item.teacherName.isNotBlank()) add(item.teacherName)
                        if (!item.preparedForDate.isNullOrBlank() && item.preparedForDate.length >= 10) {
                            val d = item.preparedForDate
                            add("К ${d.substring(8, 10)}.${d.substring(5, 7)}")
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                if (!item.markValue.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(12.dp))
                    val displayMark = if (!item.oldMarkValue.isNullOrBlank() && item.eventType == "update_mark") {
                        "${item.oldMarkValue} → ${item.markValue}"
                    } else {
                        item.markValue
                    }
                    val numVal = item.markValue.removeSuffix(".").removeSuffix("*").toIntOrNull() ?: 0
                    val markBg = when {
                        item.isPoint -> MaterialTheme.colorScheme.tertiaryContainer
                        numVal >= 5 -> ScoreGreenContainer
                        numVal == 4 -> MaterialTheme.colorScheme.primaryContainer
                        numVal == 3 -> MaterialTheme.colorScheme.secondaryContainer
                        numVal in 1..2 -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val markFg = when {
                        item.isPoint -> MaterialTheme.colorScheme.onTertiaryContainer
                        numVal >= 5 -> ScoreGreen
                        numVal == 4 -> MaterialTheme.colorScheme.onPrimaryContainer
                        numVal == 3 -> MaterialTheme.colorScheme.onSecondaryContainer
                        numVal in 1..2 -> MaterialTheme.colorScheme.onErrorContainer
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = markBg
                    ) {
                        val wText = if (item.markWeight > 1.0) {
                            if (item.markWeight % 1.0 == 0.0) item.markWeight.toInt().toString()
                            else item.markWeight.toString()
                        } else if (item.markWeight == 1.0 && !item.isPoint && item.oldMarkValue.isNullOrBlank()) {
                            "1"
                        } else ""

                        Text(
                            text = buildAnnotatedString {
                                append(displayMark)
                                if (wText.isNotEmpty()) {
                                    withStyle(
                                        SpanStyle(
                                            fontSize = 11.sp,
                                            baselineShift = BaselineShift.Subscript,
                                            fontWeight = FontWeight.Medium
                                        )
                                    ) {
                                        append(wText)
                                    }
                                }
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = markFg
                        )
                    }
                }
            }
        }
    }
}

private fun sampleEventsFeed(): List<FeedEventItem> = listOf(
    FeedEventItem(
        id = "1",
        eventType = "create_mark",
        category = "Оценка",
        actionLabel = "Добавлено",
        subjectName = "Литература",
        teacherName = "Семиглазова Е.Е.",
        formattedTime = "Сегодня в 10:50",
        description = "Устный ответ. Получена новая оценка",
        markValue = "5",
        markWeight = 1.0
    ),
    FeedEventItem(
        id = "2",
        eventType = "create_homework",
        category = "Задание",
        actionLabel = "Добавлено",
        subjectName = "Алгебра",
        teacherName = "Ульянов Е.О.",
        formattedTime = "Сегодня в 10:09",
        description = "№ 273, 274 письменно",
        preparedForDate = "2026-12-02"
    ),
    FeedEventItem(
        id = "3",
        eventType = "update_mark",
        category = "Оценка",
        actionLabel = "Изменено",
        subjectName = "Информатика",
        teacherName = "Агапкина О.С.",
        formattedTime = "Вчера в 14:20",
        description = "Практическая работа. Оценка изменена",
        markValue = "5*",
        oldMarkValue = "2.",
        markWeight = 2.0
    )
)

@Preview(showBackground = true, widthDp = 412, heightDp = 820, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun EventsFeedLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            EventsFeedContent(
                events = sampleEventsFeed(),
                isRefreshing = false,
                onRefresh = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 820, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun EventsFeedDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            EventsFeedContent(
                events = sampleEventsFeed(),
                isRefreshing = false,
                onRefresh = {}
            )
        }
    }
}
