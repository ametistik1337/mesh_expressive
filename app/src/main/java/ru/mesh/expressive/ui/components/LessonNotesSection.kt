package ru.mesh.expressive.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ru.mesh.expressive.data.model.LessonNoteItem
import ru.mesh.expressive.data.model.LessonNoteType
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.ReminderUnit
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.ExpressiveSheetCardShape
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.util.CollegeScheduleUtils
import ru.mesh.expressive.util.MarksNotificationManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Composable
fun LessonNotesSectionCard(
    lesson: LessonScheduleItem,
    notes: List<LessonNoteItem>,
    onSaveNote: (LessonNoteItem) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editorTargetNote by remember { mutableStateOf<LessonNoteItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully */ }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = ExpressiveSheetCardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.StickyNote2,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Заметки к уроку",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                FilledTonalButton(
                    onClick = {
                        editorTargetNote = null
                        showEditor = true
                    },
                    shape = PillShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Добавить",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (notes.isEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Нет заметок. Добавьте напоминание на эту дату или постоянную заметку для всех уроков «${lesson.subject}».",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            } else {
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notes.forEach { note ->
                        LessonNoteItemRow(
                            note = note,
                            onEdit = {
                                editorTargetNote = note
                                showEditor = true
                            },
                            onDelete = { onDeleteNote(note.id) }
                        )
                    }
                }
            }
        }
    }

    if (showEditor) {
        LessonNoteEditorDialog(
            initialSubject = lesson.subject,
            initialDate = lesson.date.ifBlank { LocalDate.now().toString() },
            initialStartTime = lesson.startTime.ifBlank { "09:00" },
            existingNote = editorTargetNote,
            onDismiss = { showEditor = false },
            onSave = { savedNote ->
                if (savedNote.type != LessonNoteType.PERMANENT &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !MarksNotificationManager.hasNotificationPermission(context)
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                onSaveNote(savedNote)
                showEditor = false
            }
        )
    }
}

@Composable
private fun LessonNoteItemRow(
    note: LessonNoteItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val (badgeText, badgeIcon, containerColor, contentColor) = when (note.type) {
        LessonNoteType.REMINDER -> Quadruple(
            "С напоминанием",
            Icons.Rounded.NotificationsActive,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        LessonNoteType.PERMANENT -> Quadruple(
            "Перманентная",
            Icons.Rounded.PushPin,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        LessonNoteType.COMBINED -> Quadruple(
            "Комбинированная",
            Icons.Rounded.EventRepeat,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = PillShape,
                    color = containerColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Изменить",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = note.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            val subtitle = buildNoteSubtitle(note)
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

private fun buildNoteSubtitle(note: LessonNoteItem): String {
    val offsetLabel = CollegeScheduleUtils.formatOffsetLabel(note.reminderOffsetAmount, note.reminderOffsetUnit)
    return when (note.type) {
        LessonNoteType.PERMANENT -> "Показывается на каждом уроке предмета"
        LessonNoteType.REMINDER -> {
            val d = formatRuDate(note.targetDate)
            val t = note.lessonStartTime?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
            "На $d$t • напомнить $offsetLabel"
        }
        LessonNoteType.COMBINED -> {
            if (note.remindEveryOccurrence) {
                "На каждом уроке • напомнить $offsetLabel"
            } else {
                val d = formatRuDate(note.targetDate)
                "На каждом уроке • напомнить на $d $offsetLabel"
            }
        }
    }
}

private fun formatRuDate(isoDate: String?): String {
    if (isoDate.isNullOrBlank()) return ""
    return try {
        LocalDate.parse(isoDate.substringBefore("T").trim())
            .format(DateTimeFormatter.ofPattern("d MMMM", Locale("ru")))
    } catch (_: Exception) {
        isoDate
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonNoteEditorDialog(
    initialSubject: String,
    initialDate: String,
    initialStartTime: String,
    existingNote: LessonNoteItem? = null,
    onDismiss: () -> Unit,
    onSave: (LessonNoteItem) -> Unit
) {
    val context = LocalContext.current
    var noteText by remember(existingNote) { mutableStateOf(existingNote?.text ?: "") }
    var noteType by remember(existingNote) { mutableStateOf(existingNote?.type ?: LessonNoteType.REMINDER) }
    var targetDate by remember(existingNote, initialDate) {
        mutableStateOf(existingNote?.targetDate?.ifBlank { initialDate } ?: initialDate)
    }
    var lessonStartTime by remember(existingNote, initialStartTime) {
        mutableStateOf(existingNote?.lessonStartTime?.ifBlank { initialStartTime } ?: initialStartTime)
    }
    var remindEveryOccurrence by remember(existingNote) {
        mutableStateOf(existingNote?.remindEveryOccurrence ?: true)
    }

    val initialAmount = existingNote?.reminderOffsetAmount ?: 1
    val initialUnit = existingNote?.reminderOffsetUnit ?: ReminderUnit.HOURS
    val isPresetInitial = (initialAmount == 30 && initialUnit == ReminderUnit.MINUTES) ||
        (initialAmount == 1 && initialUnit == ReminderUnit.HOURS) ||
        (initialAmount == 2 && initialUnit == ReminderUnit.HOURS) ||
        (initialAmount == 1 && initialUnit == ReminderUnit.DAYS)

    var isCustomOffset by remember(existingNote) { mutableStateOf(existingNote != null && !isPresetInitial) }
    var offsetAmount by remember(existingNote) { mutableIntStateOf(initialAmount) }
    var offsetUnit by remember(existingNote) { mutableStateOf(initialUnit) }
    var customAmountText by remember(existingNote) { mutableStateOf(initialAmount.toString()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = ExpressiveCardShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existingNote == null) "Новая заметка" else "Редактировать заметку",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = initialSubject,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть")
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Текст заметки") },
                    placeholder = { Text("Например: принести глобус") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Вариант заметки",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                val typeOptions = remember {
                    listOf(
                        LessonNoteType.REMINDER to "С напоминанием",
                        LessonNoteType.PERMANENT to "Перманентная",
                        LessonNoteType.COMBINED to "Комбо"
                    )
                }
                val selectedTypeOption = typeOptions.find { it.first == noteType } ?: typeOptions.first()
                M3ConnectedButtonGroup(
                    items = typeOptions,
                    selectedItem = selectedTypeOption,
                    onItemSelected = { noteType = it.first },
                    label = { it.second },
                    showCheckmark = false,
                    scrollable = false
                )

                Text(
                    text = when (noteType) {
                        LessonNoteType.REMINDER -> "Покажется на выбранную дату и пришлёт напоминание."
                        LessonNoteType.PERMANENT -> "Закрепится за предметом «$initialSubject» и будет видна на каждом таком уроке."
                        LessonNoteType.COMBINED -> "Видна на каждом уроке «$initialSubject» + присылает напоминания."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (noteType == LessonNoteType.COMBINED) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Напоминать перед каждым уроком",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = remindEveryOccurrence,
                                onCheckedChange = { remindEveryOccurrence = it }
                            )
                        }
                    }
                }

                if (noteType == LessonNoteType.REMINDER || (noteType == LessonNoteType.COMBINED && !remindEveryOccurrence)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val parsed = runCatching { LocalDate.parse(targetDate) }.getOrNull() ?: LocalDate.now()
                                DatePickerDialog(
                                    context,
                                    { _, y, m, d ->
                                        targetDate = LocalDate.of(y, m + 1, d).toString()
                                    },
                                    parsed.year,
                                    parsed.monthValue - 1,
                                    parsed.dayOfMonth
                                ).show()
                            },
                            shape = PillShape,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(formatRuDate(targetDate).ifBlank { targetDate })
                        }

                        OutlinedTextField(
                            value = lessonStartTime,
                            onValueChange = { if (it.length <= 5) lessonStartTime = it },
                            label = { Text("Время урока") },
                            placeholder = { Text("09:00") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.width(120.dp)
                        )
                    }
                }

                if (noteType != LessonNoteType.PERMANENT) {
                    Text(
                        text = "Когда напомнить",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )

                    val presets = remember {
                        listOf(
                            Triple(30, ReminderUnit.MINUTES, "За 30 мин"),
                            Triple(1, ReminderUnit.HOURS, "За 1 час"),
                            Triple(2, ReminderUnit.HOURS, "За 2 часа"),
                            Triple(1, ReminderUnit.DAYS, "За 1 день")
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (amt, unit, title) ->
                            val selected = !isCustomOffset && offsetAmount == amt && offsetUnit == unit
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    isCustomOffset = false
                                    offsetAmount = amt
                                    offsetUnit = unit
                                    customAmountText = amt.toString()
                                },
                                label = { Text(title, fontSize = 12.sp) },
                                shape = PillShape
                            )
                        }
                        FilterChip(
                            selected = isCustomOffset,
                            onClick = { isCustomOffset = true },
                            label = { Text("Своё", fontSize = 12.sp) },
                            shape = PillShape
                        )
                    }

                    if (isCustomOffset) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = customAmountText,
                                onValueChange = { raw ->
                                    val digits = raw.filter { it.isDigit() }.take(3)
                                    customAmountText = digits
                                    offsetAmount = (digits.toIntOrNull() ?: 1).coerceAtLeast(1)
                                },
                                label = { Text("За сколько") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.width(110.dp)
                            )

                            val units = remember {
                                listOf(
                                    ReminderUnit.MINUTES to "мин",
                                    ReminderUnit.HOURS to "ч",
                                    ReminderUnit.DAYS to "дн"
                                )
                            }
                            val selUnit = units.find { it.first == offsetUnit } ?: units[1]
                            Box(modifier = Modifier.weight(1f)) {
                                M3ConnectedButtonGroup(
                                    items = units,
                                    selectedItem = selUnit,
                                    onItemSelected = { offsetUnit = it.first },
                                    label = { it.second },
                                    showCheckmark = false,
                                    scrollable = false
                                )
                            }
                        }
                    }

                    // Live reminder preview
                    if (noteType == LessonNoteType.REMINDER || !remindEveryOccurrence) {
                        val previewTriggerMs = CollegeScheduleUtils.computeReminderTriggerMillis(
                            targetDate = targetDate,
                            lessonStartTime = lessonStartTime,
                            amount = offsetAmount,
                            unit = offsetUnit
                        )
                        val previewText = if (previewTriggerMs != null) {
                            val dt = Instant.ofEpochMilli(previewTriggerMs)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDateTime()
                            val formatted = dt.format(DateTimeFormatter.ofPattern("d MMM в HH:mm", Locale("ru")))
                            val rel = CollegeScheduleUtils.formatDurationUntil(previewTriggerMs, System.currentTimeMillis())
                            "Напоминание: $formatted ($rel)"
                        } else {
                            "Укажите корректную дату и время урока (ЧЧ:ММ)"
                        }
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val finalAmt = if (isCustomOffset) (customAmountText.toIntOrNull() ?: 1).coerceAtLeast(1) else offsetAmount
                            val saved = LessonNoteItem(
                                id = existingNote?.id ?: UUID.randomUUID().toString(),
                                subject = initialSubject.trim(),
                                subjectKey = LessonNoteItem.normalizeSubjectKey(initialSubject),
                                targetDate = if (noteType == LessonNoteType.PERMANENT) null else targetDate,
                                lessonStartTime = if (noteType == LessonNoteType.PERMANENT) null else lessonStartTime.trim(),
                                text = noteText.trim(),
                                type = noteType,
                                reminderOffsetAmount = finalAmt,
                                reminderOffsetUnit = offsetUnit,
                                remindEveryOccurrence = if (noteType == LessonNoteType.COMBINED) remindEveryOccurrence else false,
                                createdAt = existingNote?.createdAt ?: System.currentTimeMillis()
                            )
                            onSave(saved)
                        },
                        enabled = noteText.isNotBlank(),
                        shape = PillShape
                    ) {
                        Text("Сохранить")
                    }
                }
            }
        }
    }
}
