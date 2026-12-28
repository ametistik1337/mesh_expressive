package ru.mesh.expressive.ui.screens

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MeetingRoom
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Waves
import ru.mesh.expressive.ui.components.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.ui.components.M3ExpandingIconToolbar
import ru.mesh.expressive.ui.components.M3SplitFilterButton
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.widgets.CarouselWidgetReceiver
import ru.mesh.expressive.ui.widgets.CountdownWidgetReceiver
import ru.mesh.expressive.ui.widgets.DashboardWidgetReceiver
import ru.mesh.expressive.ui.widgets.EventsAttendanceWidgetReceiver
import ru.mesh.expressive.ui.widgets.HomeworkWidgetReceiver
import ru.mesh.expressive.ui.widgets.MarksWidgetReceiver
import ru.mesh.expressive.ui.widgets.ScheduleWidgetReceiver
import ru.mesh.expressive.ui.widgets.WidgetTickReceiver
import kotlin.math.roundToInt
import ru.mesh.expressive.ui.widgets.WidgetUpdateManager

private data class WidgetCatalogEntry(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val receiverClass: Class<*>
)

private val WIDGET_CATALOG = listOf(
    WidgetCatalogEntry(
        title = "Расписание уроков",
        description = "Фон-прогрессбар урока в S/L и полное расписание (S/M/L/XL)",
        icon = Icons.Rounded.Schedule,
        receiverClass = ScheduleWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "Оценки и GPA",
        description = "Средний балл, просроченные точки и свежие оценки",
        icon = Icons.Rounded.Grade,
        receiverClass = MarksWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "Домашние задания",
        description = "Счётчик невыполненных ДЗ, ЦДЗ и отметка в один тап",
        icon = Icons.Rounded.Assignment,
        receiverClass = HomeworkWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "Карусель МЭШ",
        description = "M3 карусель: урок, оценки, ДЗ, карта питания, каникулы",
        icon = Icons.Rounded.ViewCarousel,
        receiverClass = CarouselWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "Звонки и каникулы",
        description = "Таймер до звонка, отсчёт до каникул и расписание звонков",
        icon = Icons.Rounded.Alarm,
        receiverClass = CountdownWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "Сводка дня",
        description = "Bento 2x2 и комбинированный хаб всех показателей",
        icon = Icons.Rounded.Dashboard,
        receiverClass = DashboardWidgetReceiver::class.java
    ),
    WidgetCatalogEntry(
        title = "События и посещаемость",
        description = "Процент посещаемости, рейтинг в классе и лента событий",
        icon = Icons.Rounded.Notifications,
        receiverClass = EventsAttendanceWidgetReceiver::class.java
    )
)

private fun requestPinWidget(context: Context, entry: WidgetCatalogEntry) {
    val manager = AppWidgetManager.getInstance(context)
    val provider = ComponentName(context, entry.receiverClass)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported) {
        val callbackIntent = Intent(context, WidgetTickReceiver::class.java)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val successCallback = PendingIntent.getBroadcast(context, entry.receiverClass.hashCode(), callbackIntent, flags)
        val ok = manager.requestPinAppWidget(provider, null, successCallback)
        if (!ok) {
            Toast.makeText(context, "Добавьте виджет «${entry.title}» через меню лаунчера", Toast.LENGTH_SHORT).show()
        }
    } else {
        Toast.makeText(context, "Ваш лаунчер не поддерживает быстрое закрепление", Toast.LENGTH_SHORT).show()
    }
}

fun LazyListScope.widgetsSettingsItems(
    context: Context,
    sessionManager: SessionManager
) {
    // 1. Быстрое добавление на рабочий стол
    item {
        val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
        var refreshTrigger by remember { mutableIntStateOf(0) }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsSectionHeader("Быстрое добавление на рабочий стол")
            WIDGET_CATALOG.forEachIndexed { idx, entry ->
                val placedCount = remember(refreshTrigger) {
                    runCatching {
                        appWidgetManager.getAppWidgetIds(ComponentName(context, entry.receiverClass)).size
                    }.getOrDefault(0)
                }
                ExpressiveSegmentedCard(index = idx, count = WIDGET_CATALOG.size) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (placedCount > 0) "На экране: $placedCount · ${entry.description}" else entry.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (placedCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                requestPinWidget(context, entry)
                                refreshTrigger++
                            },
                            shape = PillShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Добавить", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // 2. Внешний вид и поведение виджетов
    item {
        var liveProgressBg by remember { mutableStateOf(sessionManager.widgetLiveProgressBg) }
        var wavyProgress by remember { mutableStateOf(sessionManager.widgetWavyProgress) }
        var showRoom by remember { mutableStateOf(sessionManager.widgetShowRoom) }
        var hideBalance by remember { mutableStateOf(sessionManager.widgetHideBalance) }
        var autoTomorrow by remember { mutableStateOf(sessionManager.widgetAutoTomorrow) }
        var useAppTheme by remember { mutableStateOf(sessionManager.widgetUseAppTheme) }
        var widgetFontId by remember { mutableStateOf(sessionManager.widgetFontId) }
        var widgetFontScale by remember { mutableStateOf(sessionManager.widgetFontScale) }
        var widgetFontWeightDelta by remember { mutableIntStateOf(sessionManager.widgetFontWeightDelta) }
        var showWidgetFontDialog by remember { mutableStateOf(false) }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsSectionHeader("Оформление и приватность виджетов")
            ExpressiveSegmentedCard(index = 0, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Живой фон-прогрессбар урока",
                    subtitle = "Заполнять фон карточки пропорционально времени до звонка",
                    isChecked = liveProgressBg,
                    accentIcon = true,
                    onCheckedChange = {
                        liveProgressBg = it
                        sessionManager.widgetLiveProgressBg = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 1, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.Waves,
                    title = "Волнистый край и трек M3",
                    subtitle = "Органическая волна на прогрессе урока (иначе ровный срез)",
                    isChecked = wavyProgress,
                    onCheckedChange = {
                        wavyProgress = it
                        sessionManager.widgetWavyProgress = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 2, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.MeetingRoom,
                    title = "Показывать номер кабинета",
                    subtitle = "Отображать «· к. 212» в компактном расписании и карусели",
                    isChecked = showRoom,
                    onCheckedChange = {
                        showRoom = it
                        sessionManager.widgetShowRoom = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 3, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Скрывать баланс карты",
                    subtitle = "Маскировать сумму (••• ₽) в карусели и сводке дня",
                    isChecked = hideBalance,
                    onCheckedChange = {
                        hideBalance = it
                        sessionManager.widgetHideBalance = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 4, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.CalendarToday,
                    title = "Автопереход на завтра",
                    subtitle = "Показывать уроки на завтра, когда занятия сегодня закончены",
                    isChecked = autoTomorrow,
                    onCheckedChange = {
                        autoTomorrow = it
                        sessionManager.widgetAutoTomorrow = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 5, count = 7) {
                SettingsToggleRow(
                    icon = Icons.Rounded.Palette,
                    title = "Палитра из темы приложения",
                    subtitle = "Использовать выбранный акцент и AMOLED вместо системного Monet",
                    isChecked = useAppTheme,
                    onCheckedChange = {
                        useAppTheme = it
                        sessionManager.widgetUseAppTheme = it
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    }
                )
            }
            ExpressiveSegmentedCard(index = 6, count = 7) {
                val customFontVersion by ru.mesh.expressive.ui.theme.CustomFontManager.fontVersion.collectAsState()
                LaunchedEffect(context) {
                    ru.mesh.expressive.ui.theme.CustomFontManager.init(context)
                }
                val currentFont = remember(widgetFontId, customFontVersion) {
                    ru.mesh.expressive.ui.theme.findFontOption(widgetFontId)
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsActionRow(
                        icon = Icons.Rounded.TextFields,
                        title = "Шрифт виджетов",
                        subtitle = "${currentFont.displayName} · ${currentFont.subtitle}",
                        onClick = { showWidgetFontDialog = true }
                    )
                    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Размер шрифта виджетов",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${(widgetFontScale * 100f).roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        ru.mesh.expressive.ui.components.M3ExpressiveSlider(
                            value = widgetFontScale.coerceIn(0.85f, 1.25f),
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.85f, 1.25f)
                                widgetFontScale = snapped
                                sessionManager.widgetFontScale = snapped
                            },
                            onValueChangeFinished = {
                                WidgetUpdateManager.triggerAsyncUpdate(context)
                            },
                            valueRange = 0.85f..1.25f,
                            steps = 7,
                            valueLabel = { "${(it * 100f).roundToInt()}%" }
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val weightLabel = when {
                            widgetFontWeightDelta <= -50 -> "Тонкий (-100)"
                            widgetFontWeightDelta < 50 -> "Обычный (0)"
                            widgetFontWeightDelta < 150 -> "Средний (+100)"
                            else -> "Жирный (+200)"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Жирность шрифта виджетов",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = weightLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        ru.mesh.expressive.ui.components.M3ExpressiveSlider(
                            value = widgetFontWeightDelta.toFloat().coerceIn(-100f, 200f),
                            onValueChange = { raw ->
                                val snapped = ((raw / 100f).roundToInt() * 100).coerceIn(-100, 200)
                                widgetFontWeightDelta = snapped
                                sessionManager.widgetFontWeightDelta = snapped
                            },
                            onValueChangeFinished = {
                                WidgetUpdateManager.triggerAsyncUpdate(context)
                            },
                            valueRange = -100f..200f,
                            steps = 2,
                            valueLabel = { v ->
                                when {
                                    v <= -50f -> "Тонкий"
                                    v < 50f -> "Обычный"
                                    v < 150f -> "Средний"
                                    else -> "Жирный"
                                }
                            }
                        )
                    }
                }
            }
        }
        if (showWidgetFontDialog) {
            ru.mesh.expressive.ui.components.FontPickerDialog(
                title = "Шрифт виджетов",
                selectedFontId = widgetFontId,
                fontScale = widgetFontScale,
                fontWeightDelta = widgetFontWeightDelta,
                onSelect = { id ->
                    widgetFontId = id
                    sessionManager.widgetFontId = id
                    WidgetUpdateManager.triggerAsyncUpdate(context)
                },
                onDismiss = { showWidgetFontDialog = false }
            )
        }
    }

    // 3. Прозрачность и частота обновления
    item {
        var tickSec by remember { mutableIntStateOf(sessionManager.widgetTickIntervalSec) }
        var alphaPct by remember { mutableIntStateOf(sessionManager.widgetAlphaPercent) }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsSectionHeader("Обновление и фон")
            ExpressiveSegmentedCard(index = 0, count = 3) {
                Text(
                    text = "Частота тика прогресса во время урока",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val tickOptions = remember {
                    listOf(30 to "30 с", 60 to "1 м", 180 to "3 м", 300 to "5 м")
                }
                val selectedTick = tickOptions.find { it.first == tickSec } ?: tickOptions[1]
                M3SplitFilterButton(
                    items = tickOptions,
                    selectedItem = selectedTick,
                    onItemSelected = { opt ->
                        tickSec = opt.first
                        sessionManager.widgetTickIntervalSec = opt.first
                        WidgetUpdateManager.scheduleNextTick(context)
                    },
                    label = { it.second },
                    leadingIcon = Icons.Rounded.Schedule
                )
            }
            ExpressiveSegmentedCard(index = 1, count = 3) {
                Text(
                    text = "Непрозрачность фона виджетов",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                val alphaOptions = remember {
                    listOf(100 to "100%", 90 to "90%", 75 to "75%")
                }
                val selectedAlpha = alphaOptions.find { it.first == alphaPct } ?: alphaOptions[0]
                M3ExpandingIconToolbar(
                    items = alphaOptions,
                    selectedItem = selectedAlpha,
                    onItemSelected = { opt ->
                        alphaPct = opt.first
                        sessionManager.widgetAlphaPercent = opt.first
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                    },
                    label = { it.second },
                    icon = { Icons.Rounded.Layers },
                    expandAllIfFits = true
                )
            }
            ExpressiveSegmentedCard(index = 2, count = 3) {
                FilledTonalButton(
                    onClick = {
                        WidgetUpdateManager.triggerAsyncUpdate(context)
                        Toast.makeText(context, "Виджеты обновлены", Toast.LENGTH_SHORT).show()
                    },
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Обновить все виджеты сейчас")
                }
            }
        }
    }
}
