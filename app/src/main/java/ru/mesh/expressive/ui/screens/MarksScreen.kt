package ru.mesh.expressive.ui.screens

import ru.mesh.expressive.ui.components.ExpressiveIconButton
import ru.mesh.expressive.ui.components.cardBackdropBlur

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Subject
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.material3.*
import androidx.compose.ui.graphics.graphicsLayer
import ru.mesh.expressive.ui.components.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.PrivacyMaskCategory
import ru.mesh.expressive.data.model.StudyPeriodOption
import ru.mesh.expressive.data.model.SubjectPeriodInfo
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.ui.components.ExpressiveChipSegmentedToggle
import ru.mesh.expressive.ui.components.ExpressiveMarkPlaque
import ru.mesh.expressive.ui.components.ExpressivePullToRefreshBox
import ru.mesh.expressive.ui.components.M3ConnectedButtonGroup
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.components.getMarkPlaqueColors
import ru.mesh.expressive.ui.components.privacyCategoryBlur
import ru.mesh.expressive.ui.components.searchHighlight
import ru.mesh.expressive.ui.theme.*
import ru.mesh.expressive.ui.viewmodel.MarksViewMode
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import kotlin.math.ceil

private val FILTER_GRADES = listOf(5, 4, 3, 2)
private const val ALL_GRADES_MASK = 0b1111

private fun gradeFilterBit(grade: Int): Int = when (grade) {
    5 -> 1
    4 -> 2
    3 -> 4
    2 -> 8
    else -> 0
}

private fun isGradeSelected(mask: Int, grade: Int): Boolean =
    (mask and gradeFilterBit(grade)) != 0

private fun toggleGradeFilter(mask: Int, grade: Int): Int =
    mask xor gradeFilterBit(grade)

private fun gradeFilterColors(
    grade: Int,
    materialColors: ru.mesh.expressive.ui.theme.MaterialColorPalette,
    isDark: Boolean
): Pair<Color, Color> {
    val useMaterial = materialColors.hasScope(
        ru.mesh.expressive.data.local.MaterialColorScope.GRADES
    )
    return if (useMaterial) {
        materialColors.gradeContainer(grade) to materialColors.gradeContent(grade)
    } else {
        val (bg, fg, _) = getMarkPlaqueColors(
            rawValue = null,
            numericValue = grade,
            isPoint = false,
            isExpired = false,
            isDark = isDark
        )
        bg to fg
    }
}

@Composable
fun MarksScreen(viewModel: MeshMainViewModel) {
    val subjectSummaries by viewModel.subjectSummaries.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val viewMode by viewModel.marksViewMode.collectAsState()
    val showWeightedGpa by viewModel.showWeightedGpa.collectAsState()
    val fiveColorThreshold by viewModel.fiveColorThreshold.collectAsState()

    val periodsSchedules by viewModel.periodsSchedules.collectAsState()
    val corePeriods by viewModel.corePeriods.collectAsState()
    val studyPeriodMode by viewModel.studyPeriodMode.collectAsState()
    val studentProfile by viewModel.studentProfile.collectAsState()

    // 1. Вычисляем список учебных периодов (четверти / триместры / полугодия / модули) из API или настройки
    val studyPeriods = remember(periodsSchedules, corePeriods, subjectSummaries, studyPeriodMode, studentProfile.className) {
        ru.mesh.expressive.util.DateUtils.resolveStudyPeriods(
            periodsSchedules = periodsSchedules,
            subjectSummaries = subjectSummaries,
            periodMode = studyPeriodMode,
            className = studentProfile.className,
            corePeriods = corePeriods
        )
    }

    val allPeriodsOption = remember {
        StudyPeriodOption(id = "all", title = "Весь год", shortTitle = "Все", startDate = "", endDate = "", isCurrent = false)
    }

    val periodOptions = remember(studyPeriods) {
        studyPeriods + allPeriodsOption
    }

    val todayDateStr = remember {
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    }
    val latestCompletedPeriod = remember(studyPeriods, todayDateStr) {
        studyPeriods.filter { it.endDate.isNotBlank() && it.endDate < todayDateStr }.maxByOrNull { it.endDate }
    }

    // Автоопределение активного периода при запуске или загрузке расписания:
    // если текущая четверть еще не началась (и в ней 0 оценок), открываем последнюю завершенную
    var selectedPeriod by remember(studyPeriods, subjectSummaries) {
        val current = studyPeriods.firstOrNull { it.isCurrent }
        val isCurrentActiveToday = current != null &&
            current.startDate.isNotBlank() &&
            current.endDate.isNotBlank() &&
            todayDateStr in current.startDate..current.endDate
        val currentHasMarks = current != null && subjectSummaries.any { subj ->
            val hasPeriodData = subj.periods.any { p ->
                (p.title.contains(current.title, ignoreCase = true) ||
                    current.title.contains(p.title, ignoreCase = true)) &&
                    (p.marks.isNotEmpty() || p.average > 0.0 || !p.fixedValue.isNullOrBlank())
            }
            val hasDateMarks = current.startDate.isNotBlank() && current.endDate.isNotBlank() &&
                subj.marks.any { m ->
                    val d = m.date.substringBefore("T").trim()
                    d.isNotBlank() && d in current.startDate..current.endDate
                }
            hasPeriodData || hasDateMarks
        }
        val initial = if (current != null && (currentHasMarks || isCurrentActiveToday)) {
            current
        } else {
            latestCompletedPeriod ?: current ?: studyPeriods.firstOrNull() ?: allPeriodsOption
        }
        mutableStateOf(initial)
    }

    // Фильтрация предметов и пересчет среднего балла и итоговых оценок под выбранный период
    val displaySubjectSummaries = remember(subjectSummaries, selectedPeriod, showWeightedGpa, latestCompletedPeriod, todayDateStr) {
        subjectSummaries.map { subj ->
            ru.mesh.expressive.util.DateUtils.scopeSubjectToPeriod(
                subj = subj,
                period = selectedPeriod,
                showWeighted = showWeightedGpa,
                latestCompletedPeriod = latestCompletedPeriod,
                today = todayDateStr
            )
        }
    }

    var selectedControlForm by remember { mutableStateOf<String?>(null) }
    var gradeFilterMask by rememberSaveable { mutableIntStateOf(ALL_GRADES_MASK) }
    var showGradeFilterDialog by remember { mutableStateOf(false) }
    var gradeFilterStripVisible by rememberSaveable { mutableStateOf(false) }

    val availableControlForms = remember(displaySubjectSummaries) {
        displaySubjectSummaries
            .flatMap { it.marks }
            .mapNotNull { it.controlFormName?.trim()?.takeIf(String::isNotBlank) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    val activeControlForm = selectedControlForm?.takeIf { sel ->
        availableControlForms.any { it.first.equals(sel, ignoreCase = true) }
    }

    val filteredSubjectSummaries = remember(displaySubjectSummaries, activeControlForm, gradeFilterMask, showWeightedGpa) {
        val filterForm = activeControlForm
        val filterByGrade = gradeFilterMask != ALL_GRADES_MASK
        if (filterForm == null && !filterByGrade) return@remember displaySubjectSummaries
        displaySubjectSummaries.mapNotNull { subj ->
            val matchedMarks = subj.marks.filter { mark ->
                (filterForm == null || mark.controlFormName?.trim().equals(filterForm, ignoreCase = true)) &&
                    (!filterByGrade || isGradeSelected(gradeFilterMask, mark.effectiveValue))
            }
            if (matchedMarks.isEmpty()) return@mapNotNull null
            val valid = matchedMarks.filter { (!it.isPoint || it.isPointExpired) && it.effectiveValue in 2..5 }
            val avg = if (valid.isNotEmpty()) {
                if (showWeightedGpa) {
                    val wTotal = valid.sumOf { it.weight }
                    if (wTotal > 0.0) valid.sumOf { it.effectiveValue * it.weight } / wTotal else 0.0
                } else {
                    valid.map { it.effectiveValue }.average()
                }
            } else 0.0
            subj.copy(marks = matchedMarks, averageMark = avg)
        }
    }

    // Все оценки текущего выбранного периода (и фильтра формы контроля), сгруппированные по датам
    val allMarksGroupedByDate = remember(filteredSubjectSummaries) {
        filteredSubjectSummaries.flatMap { it.marks }
            .groupBy { it.date.substringBefore("T").trim() }
            .toList()
            .sortedByDescending { it.first }
    }

    // Оценки, требующие исправления (только активные точки с неистекшим сроком сдачи)
    val fixableMarks = remember(filteredSubjectSummaries) {
        filteredSubjectSummaries.flatMap { it.marks }
            .filter { mark ->
                val hasPoint = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
                hasPoint && !mark.isPointExpired
            }
            .distinctBy { if (it.id.isNotBlank()) it.id else "${it.subject}_${it.date}_${it.value}" }
            .sortedWith(
                compareBy<MarkItem> { it.pointDate ?: "9999-99-99" }
                    .thenByDescending { it.date }
            )
    }

    var showGpaInfoDialog by remember { mutableStateOf(false) }
    var showFiveThresholdDialog by remember { mutableStateOf(false) }
    val activeGpa by viewModel.activeGpa.collectAsState()
    val materialColors = ru.mesh.expressive.ui.theme.rememberMaterialColorPalette()

    // Серверный средний балл за выбранный период:
    // для конкретной четверти — среднее официальных средних баллов предметов за этот период;
    // для "Весь год" (или если у предметов нет периодного average) — общий activeGpa с сервера МЭШ.
    val serverPeriodGpa = remember(displaySubjectSummaries, selectedPeriod, activeGpa) {
        if (selectedPeriod.id == "all") {
            activeGpa
        } else {
            val avgs = displaySubjectSummaries.map { it.averageMark }.filter { it > 0.0 }
            if (avgs.isNotEmpty()) avgs.average() else activeGpa
        }
    }

    // Локальный расчёт строго по оценкам выбранного периода (четверти / всего года)
    val localGpa = remember(displaySubjectSummaries, showWeightedGpa) {
        val subjAverages = displaySubjectSummaries.mapNotNull { subj ->
            val validMarks = subj.marks.filter { (!it.isPoint || it.isPointExpired) && it.effectiveValue in 2..5 }
            if (validMarks.isEmpty()) null
            else if (showWeightedGpa) {
                val wTotal = validMarks.sumOf { it.weight }
                if (wTotal > 0.0) validMarks.sumOf { it.effectiveValue * it.weight } / wTotal else null
            } else {
                validMarks.map { it.effectiveValue }.average()
            }
        }.filter { it > 0.0 }
        if (subjAverages.isNotEmpty()) subjAverages.average() else 0.0
    }

    val periodSubtitle = remember(selectedPeriod) {
        if (selectedPeriod.id == "all") {
            "Все учебные периоды ${ru.mesh.expressive.util.DateUtils.getAcademicYearLabel()} учебного года"
        } else {
            val startFormatted = ru.mesh.expressive.util.DateUtils.formatPointDate(selectedPeriod.startDate)
            val endFormatted = ru.mesh.expressive.util.DateUtils.formatPointDate(selectedPeriod.endDate)
            if (startFormatted.isNotBlank() && endFormatted.isNotBlank()) {
                "${selectedPeriod.title} ($startFormatted — $endFormatted)"
            } else {
                selectedPeriod.title
            }
        }
    }

    val gpaLabel = if (showWeightedGpa) "Средневзвешенный балл" else "Средний балл (арифм.)"
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val pendingMarkSubjectScroll by viewModel.pendingMarkSubjectScroll.collectAsState()
    var highlightedSubject by remember { mutableStateOf<String?>(null) }
    var expandedSearchSubject by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(pendingMarkSubjectScroll, filteredSubjectSummaries, viewMode) {
        val targetSubject = pendingMarkSubjectScroll ?: return@LaunchedEffect
        if (viewMode != MarksViewMode.BY_SUBJECT) {
            viewModel.setMarksViewMode(MarksViewMode.BY_SUBJECT)
            return@LaunchedEffect
        }
        val idx = filteredSubjectSummaries.indexOfFirst {
            it.subject.equals(targetSubject, ignoreCase = true)
        }
        if (idx >= 0) {
            expandedSearchSubject = filteredSubjectSummaries[idx].subject
            highlightedSubject = filteredSubjectSummaries[idx].subject
            val subjectStartIndex = 4 + if (availableControlForms.size >= 2) 1 else 0
            listState.animateScrollToItem(subjectStartIndex + idx)
            viewModel.clearPendingMarkSubjectScroll()
        } else if (activeControlForm != null) {
            selectedControlForm = null
        } else if (gradeFilterMask != ALL_GRADES_MASK) {
            gradeFilterMask = ALL_GRADES_MASK
        } else if (selectedPeriod.id != "all") {
            selectedPeriod = allPeriodsOption
        } else {
            viewModel.clearPendingMarkSubjectScroll()
        }
    }

    LaunchedEffect(highlightedSubject) {
        if (highlightedSubject != null) {
            kotlinx.coroutines.delay(1600)
            highlightedSubject = null
        }
    }

    ExpressivePullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { viewModel.refreshData() },
        modifier = Modifier.fillMaxSize()
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp)
            ) {
                // 1. GPA Hero Card (динамический средний балл за выбранный период)
                item(key = "gpa_hero_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .cardBackdropBlur(ExpressiveHeroShape),
                        shape = ExpressiveHeroShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val periodTag = if (selectedPeriod.id == "all") "Весь год" else selectedPeriod.title
                                    Text(
                                        text = if (localGpa > 0.0) {
                                            "Локальный расчёт ($periodTag): ${String.format(java.util.Locale.US, "%.2f", localGpa)}"
                                        } else {
                                            "Средний балл (МЭШ • $periodTag)"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                                        modifier = if (localGpa > 0.0) {
                                            Modifier.privacyCategoryBlur(
                                                category = PrivacyMaskCategory.MARKS,
                                                shape = RoundedCornerShape(6.dp),
                                                blurRadius = 9.dp
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (serverPeriodGpa > 0.0) "Средний балл: ${String.format(java.util.Locale.US, "%.2f", serverPeriodGpa)}" else "Средний балл: —",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (serverPeriodGpa > 0.0 &&
                                                materialColors.hasScope(
                                                    ru.mesh.expressive.data.local.MaterialColorScope.AVERAGE_TAB
                                                )
                                            ) {
                                                materialColors.averageAccent(serverPeriodGpa)
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier.privacyCategoryBlur(
                                                category = PrivacyMaskCategory.MARKS,
                                                shape = RoundedCornerShape(10.dp),
                                                blurRadius = 11.dp
                                            )
                                        )
                                        ExpressiveIconButton(tooltipText = "Информация об обновлении балла", onClick = { showGpaInfoDialog = true },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Info,
                                                contentDescription = "Информация об обновлении балла",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            var showPeriodModeMenu by remember { mutableStateOf(false) }
                            val periodModeOptions = remember {
                                listOf(
                                    "AUTO" to "Авто",
                                    "SEMESTERS" to "Полугодия",
                                    "QUARTERS" to "Четверти",
                                    "TRIMESTERS" to "Триместры",
                                    "MODULES" to "Модули"
                                )
                            }
                            val currentModeLabel = periodModeOptions.firstOrNull { it.first == studyPeriodMode }?.second ?: "Авто"

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = periodSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                )
                                val fiveInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val (fiveShape, fivePress) = ru.mesh.expressive.ui.components.rememberM3PressMorphShape(fiveInteraction, CircleShape)
                                Surface(
                                    onClick = { showFiveThresholdDialog = true },
                                    interactionSource = fiveInteraction,
                                    shape = fiveShape,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .graphicsLayer {
                                            val s = 1f - 0.03f * fivePress.value.coerceIn(0f, 1.15f)
                                            scaleX = s
                                            scaleY = s
                                        }
                                ) {
                                    Text(
                                        text = "5 от ${String.format(java.util.Locale.US, "%.2f", fiveColorThreshold)}",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box {
                                    val periodModeInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                    val (periodModeShape, periodModePress) = ru.mesh.expressive.ui.components.rememberM3PressMorphShape(periodModeInteraction, CircleShape)
                                    Surface(
                                        onClick = { showPeriodModeMenu = true },
                                        interactionSource = periodModeInteraction,
                                        shape = periodModeShape,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f),
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.graphicsLayer {
                                            val s = 1f - 0.03f * periodModePress.value.coerceIn(0f, 1.15f)
                                            scaleX = s
                                            scaleY = s
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Tune,
                                                contentDescription = "Система периодов",
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = currentModeLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    val popupItems = remember(periodModeOptions, studyPeriodMode) {
                                        periodModeOptions.map { (modeKey, modeLabel) ->
                                            val icon = when (modeKey) {
                                                "AUTO" -> Icons.Rounded.AutoAwesome
                                                "SEMESTERS" -> Icons.Rounded.ViewAgenda
                                                "QUARTERS" -> Icons.Rounded.GridView
                                                "TRIMESTERS" -> Icons.Rounded.ViewWeek
                                                else -> Icons.Rounded.ViewModule
                                            }
                                            ru.mesh.expressive.ui.components.ExpressivePopupMenuItem(
                                                key = modeKey,
                                                title = modeLabel,
                                                icon = icon,
                                                selected = modeKey == studyPeriodMode
                                            )
                                        }
                                    }
                                    ru.mesh.expressive.ui.components.ExpressiveContextMenuPopup(
                                        expanded = showPeriodModeMenu,
                                        onDismiss = { showPeriodModeMenu = false },
                                        items = popupItems,
                                        onItemClick = { item ->
                                            viewModel.setStudyPeriodMode(item.key)
                                            showPeriodModeMenu = false
                                        },
                                        alignment = Alignment.TopEnd,
                                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0f),
                                        menuWidth = 228.dp
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Плашка выбора четверти / семестра (Material 3 Expressive Chips с автоопределением)
                item(key = "study_period_selector") {
                    StudyPeriodSelectorRow(
                        periods = periodOptions,
                        selectedPeriod = selectedPeriod,
                        onPeriodSelected = { selectedPeriod = it }
                    )
                }

                // 3. Mode Header with Segmented Selector (Предметы / Даты)
                item(key = "mode_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = "Оценки",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    activeControlForm != null -> "${filteredSubjectSummaries.size} предм. • ${filteredSubjectSummaries.sumOf { it.marks.size }} оц."
                                    viewMode == MarksViewMode.BY_SUBJECT -> "${filteredSubjectSummaries.size} предметов"
                                    else -> "${allMarksGroupedByDate.sumOf { it.second.size }} оценок"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Expressive Chip Segmented Selector (Чипсины)
                        ExpressiveChipSegmentedToggle(
                            items = listOf(MarksViewMode.BY_SUBJECT, MarksViewMode.BY_DATE),
                            selectedItem = viewMode,
                            onItemSelected = { viewModel.setMarksViewMode(it) },
                            label = { when (it) { MarksViewMode.BY_SUBJECT -> "Предметы"; MarksViewMode.BY_DATE -> "Даты" } },
                            icon = { when (it) { MarksViewMode.BY_SUBJECT -> Icons.AutoMirrored.Rounded.Subject; MarksViewMode.BY_DATE -> Icons.Rounded.CalendarMonth } }
                        )
                    }
                }

                // 3b. Кнопка фильтра по оценкам (5 / 4 / 3 / 2): открывает полоску, полоска — диалог
                item(key = "grade_filter_button") {
                    val filterActive = gradeFilterMask != ALL_GRADES_MASK
                    val selectedGrades = FILTER_GRADES.filter { isGradeSelected(gradeFilterMask, it) }
                    val buttonInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val (buttonShape, buttonPress) = ru.mesh.expressive.ui.components.rememberM3PressMorphShape(
                        interactionSource = buttonInteraction,
                        baseShape = RoundedCornerShape(22.dp)
                    )
                    val stripInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    val (stripShape, stripPress) = ru.mesh.expressive.ui.components.rememberM3PressMorphShape(
                        interactionSource = stripInteraction,
                        baseShape = RoundedCornerShape(22.dp)
                    )
                    val isDark = LocalIsDarkTheme.current
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { gradeFilterStripVisible = !gradeFilterStripVisible },
                            interactionSource = buttonInteraction,
                            shape = buttonShape,
                            color = if (filterActive || gradeFilterStripVisible) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            contentColor = if (filterActive || gradeFilterStripVisible) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .wrapContentWidth()
                                .cardBackdropBlur(buttonShape)
                                .graphicsLayer {
                                    val s = 1f - 0.02f * buttonPress.value.coerceIn(0f, 1.15f)
                                    scaleX = s
                                    scaleY = s
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FilterList,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Фильтр оценок",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (filterActive) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        FILTER_GRADES.forEach { grade ->
                                            val selected = isGradeSelected(gradeFilterMask, grade)
                                            val (container, content) = gradeFilterColors(grade, materialColors, isDark)
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) container
                                                        else MaterialTheme.colorScheme.surfaceContainerHighest
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = grade.toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                )
                                            }
                                        }
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = if (gradeFilterStripVisible) "Свернуть фильтр" else "Развернуть фильтр",
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(if (gradeFilterStripVisible) 180f else 0f)
                                )
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = gradeFilterStripVisible,
                            enter = androidx.compose.animation.expandVertically() + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.shrinkVertically() + androidx.compose.animation.fadeOut()
                        ) {
                            Surface(
                                onClick = { showGradeFilterDialog = true },
                                interactionSource = stripInteraction,
                                shape = stripShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .cardBackdropBlur(stripShape)
                                    .graphicsLayer {
                                        val s = 1f - 0.02f * stripPress.value.coerceIn(0f, 1.15f)
                                        scaleX = s
                                        scaleY = s
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = null,
                                        tint = if (filterActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Фильтр оценок",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = when {
                                                filterActive && selectedGrades.isEmpty() -> "Ничего не выбрано"
                                                filterActive -> "Показаны: ${selectedGrades.joinToString(", ")}"
                                                else -> "Показаны все оценки"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    if (filterActive) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            FILTER_GRADES.forEach { grade ->
                                                val selected = isGradeSelected(gradeFilterMask, grade)
                                                val (container, content) = gradeFilterColors(grade, materialColors, isDark)
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (selected) container
                                                            else MaterialTheme.colorScheme.surfaceContainerHighest
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = grade.toString(),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selected) content else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        Text(
                                            text = "Все",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (availableControlForms.size >= 2) {
                    item(key = "control_form_filter") {
                        androidx.compose.foundation.lazy.LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item(key = "cf_all") {
                                FilterChip(
                                    selected = activeControlForm == null,
                                    onClick = { selectedControlForm = null },
                                    label = { Text("Все") },
                                    shape = PillShape
                                )
                            }
                            items(
                                items = availableControlForms,
                                key = { "cf_${it.first}" }
                            ) { (formName, count) ->
                                val isSel = activeControlForm.equals(formName, ignoreCase = true)
                                FilterChip(
                                    selected = isSel,
                                    onClick = {
                                        selectedControlForm = if (isSel) null else formName
                                    },
                                    label = { Text("$formName • $count") },
                                    shape = PillShape
                                )
                            }
                        }
                    }
                }

                // 4. Content by Mode
                if (filteredSubjectSummaries.isEmpty()) {
                    item(key = "marks_empty") {
                        ru.mesh.expressive.ui.components.ExpressiveEmptyState(
                            title = "Здесь ничего нет",
                            subtitle = when {
                                activeControlForm != null && gradeFilterMask != ALL_GRADES_MASK ->
                                    "Нет оценок по выбранным фильтрам"
                                activeControlForm != null ->
                                    "Оценок с типом «$activeControlForm» в этом периоде нет"
                                gradeFilterMask != ALL_GRADES_MASK ->
                                    "Нет оценок по выбранному фильтру"
                                else ->
                                    "В выбранном учебном периоде выставленных оценок нет"
                            },
                            icon = Icons.Rounded.Inbox
                        )
                    }
                } else if (viewMode == MarksViewMode.BY_SUBJECT) {
                    itemsIndexed(
                        items = filteredSubjectSummaries,
                        key = { index, it -> "${index}_${it.subjectId}_${it.subject}" },
                        contentType = { _, _ -> "subject" }
                    ) { _, subject ->
                        SubjectMarksCard(
                            subjectSummary = subject,
                            selectedPeriod = selectedPeriod,
                            showWeightedGpa = showWeightedGpa,
                            fiveColorThreshold = fiveColorThreshold.toDouble(),
                            forceExpanded = expandedSearchSubject == subject.subject,
                            isHighlighted = highlightedSubject == subject.subject,
                            onOpenCalculator = {
                                viewModel.openMarkCalculator(subject)
                            },
                            onMarkClick = { viewModel.openMarkDetails(it) }
                        )
                    }
                } else {
                    // 1. Сверху отображаем карточку оценок, которые можно исправить (точки и задолженности)
                    if (fixableMarks.isNotEmpty()) {
                        item(key = "fixable_marks_top") {
                            FixableMarksGroupCard(
                                fixableMarks = fixableMarks,
                                onMarkClick = { viewModel.openMarkDetails(it) }
                            )
                        }
                    }

                    // 2. Grouped by Date (по числу)
                    items(
                        items = allMarksGroupedByDate,
                        key = { it.first },
                        contentType = { "dateGroup" }
                    ) { (date, marks) ->
                        // Внутри дня также поднимаем наверх оценки, требующие исправления
                        val sortedDayMarks = remember(marks) {
                            marks.sortedWith(
                                compareByDescending<MarkItem> { it.isPoint || !it.pointDate.isNullOrBlank() || it.rawValue.endsWith(".") }
                                    .thenByDescending { it.createdAt ?: it.id }
                            )
                        }
                        DateMarksGroupCard(
                            date = date,
                            marks = sortedDayMarks,
                            onMarkClick = { viewModel.openMarkDetails(it) }
                        )
                    }
                }
            }
        }
    }

    if (showGpaInfoDialog) {
        AlertDialog(
            onDismissRequest = { showGpaInfoDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Обновление данных МЭШ",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Локальный расчёт",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (localGpa > 0.0) {
                            "Мелкий балл сверху (${String.format(java.util.Locale.US, "%.2f", localGpa)}) рассчитывается локально по выставленным оценкам за выбранный период в реальном времени."
                        } else {
                            "Мелкий балл сверху рассчитывается локально по выставленным оценкам за выбранный период в реальном времени."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "Основной средний балл и рейтинг учащегося подтягиваются напрямую с серверов МЭШ.\n\nИз-за особенностей инфраструктуры МЭШ эти данные обновляются централизованно достаточно редко и нестабильно (как правило, один раз в сутки ночью). Свежие оценки, выставленные учителями в течение дня, учитываются сервером с задержкой.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showGpaInfoDialog = false },
                    shape = PillShape
                ) {
                    Text("Понятно")
                }
            },
            shape = ExpressiveCardShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
        )
    }

    if (showFiveThresholdDialog) {
        val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
        var tempThreshold by remember(fiveColorThreshold) { mutableStateOf(fiveColorThreshold) }
        val previewGreenFg = if (isDark) ScoreGreenDark else ScoreGreenLight
        val previewGreenBg = if (isDark) ScoreGreenContainerDark else ScoreGreenContainerLight
        val presets = remember { listOf(4.50f, 4.60f, 4.65f, 4.70f) }

        AlertDialog(
            onDismissRequest = { showFiveThresholdDialog = false },
            title = {
                Text(
                    text = "Порог цвета пятёрки",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Средний балл предмета будет окрашиваться в зелёный цвет, начиная с указанного значения.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Текущий порог",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = PillShape,
                            color = previewGreenBg
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.2f", tempThreshold),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = previewGreenFg
                            )
                        }
                    }
                    Slider(
                        value = tempThreshold,
                        onValueChange = { raw ->
                            tempThreshold = (kotlin.math.round(raw * 100f) / 100f).coerceIn(4.00f, 5.00f)
                        },
                        valueRange = 4.00f..5.00f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { preset ->
                            val isSelected = kotlin.math.abs(tempThreshold - preset) < 0.005f
                            FilterChip(
                                selected = isSelected,
                                onClick = { tempThreshold = preset },
                                label = {
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.2f", preset),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = PillShape
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.setFiveColorThreshold(4.50f)
                        showFiveThresholdDialog = false
                    },
                    shape = PillShape
                ) {
                    Text("Сбросить")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.setFiveColorThreshold(tempThreshold)
                        showFiveThresholdDialog = false
                    },
                    shape = PillShape
                ) {
                    Text("Сохранить")
                }
            },
            shape = ExpressiveCardShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
        )
    }

    if (showGradeFilterDialog) {
        val isDark = LocalIsDarkTheme.current
        AlertDialog(
            onDismissRequest = { showGradeFilterDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text(
                    text = "Фильтр оценок",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Отметьте оценки, которые нужно показывать в списке.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    FILTER_GRADES.forEach { grade ->
                        val selected = isGradeSelected(gradeFilterMask, grade)
                        val (container, content) = gradeFilterColors(grade, materialColors, isDark)
                        val label = when (grade) {
                            5 -> "Отлично"
                            4 -> "Хорошо"
                            3 -> "Удовлетворительно"
                            else -> "Плохо"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (selected) {
                                        container.copy(alpha = if (isDark) 0.35f else 0.55f)
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable {
                                    gradeFilterMask = toggleGradeFilter(gradeFilterMask, grade)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(container),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = grade.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = content
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Text(
                                    text = "Оценка $grade",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Checkbox(
                                checked = selected,
                                onCheckedChange = {
                                    gradeFilterMask = toggleGradeFilter(gradeFilterMask, grade)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = content,
                                    checkmarkColor = container,
                                    uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { gradeFilterMask = ALL_GRADES_MASK },
                    shape = PillShape
                ) {
                    Text("Сбросить")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showGradeFilterDialog = false },
                    shape = PillShape
                ) {
                    Text("Готово")
                }
            },
            shape = ExpressiveCardShape,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
        )
    }
}

/**
 * Селектор учебных периодов (четвертей/семестров)
 * на базе официальной спецификации Material 3 Connected Button Groups (https://m3.material.io/components/button-groups/overview)
 */
@Composable
fun StudyPeriodSelectorRow(
    periods: List<StudyPeriodOption>,
    selectedPeriod: StudyPeriodOption,
    onPeriodSelected: (StudyPeriodOption) -> Unit,
    modifier: Modifier = Modifier
) {
    M3ConnectedButtonGroup(
        items = periods,
        selectedItem = selectedPeriod,
        onItemSelected = onPeriodSelected,
        label = { it.title },
        showCheckmark = true,
        showIndicatorDot = { it.isCurrent },
        scrollable = true,
        modifier = modifier
    )
}

@Composable
fun FixableMarksGroupCard(
    fixableMarks: List<MarkItem>,
    onMarkClick: ((MarkItem) -> Unit)? = null
) {
    var isExpanded by remember { mutableStateOf(true) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
        label = "fixable_arrow_rotation"
    )

    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow
    val itemBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface
    val redContent = if (isDark) Color(0xFFFF7C83) else Color(0xFFC62828)
    val redPillBg = if (isDark) Color(0xFFE94255).copy(alpha = 0.22f) else Color(0xFFFFEBEE)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        ),
        border = BorderStroke(1.dp, redContent.copy(alpha = if (isDark) 0.3f else 0.2f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { isExpanded = !isExpanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.PriorityHigh,
                        contentDescription = null,
                        tint = redContent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Можно исправить",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = PillShape,
                        color = redPillBg
                    ) {
                        Text(
                            text = "${fixableMarks.size} ${if (fixableMarks.size == 1) "оценка" else "оценок"}",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = redContent
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    ExpressiveIconButton(tooltipText = if (isExpanded) "Свернуть подробности" else "Развернуть подробности", onClick = { isExpanded = !isExpanded },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.rotate(arrowRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier.padding(top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fixableMarks.forEach { mark ->
                        val formattedPointDate = if (!mark.pointDate.isNullOrBlank()) ru.mesh.expressive.util.DateUtils.formatPointDate(mark.pointDate) else null
                        val markRelativeDate = ru.mesh.expressive.util.DateUtils.formatRelativeDate(mark.date)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(itemBg)
                                .then(if (onMarkClick != null) Modifier.clickable { onMarkClick(mark) } else Modifier)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = mark.subject,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (mark.topic.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = mark.topic,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val pointBadgeBg = if (isDark) Color(0xFF2C2218) else Color(0xFFFFF3E0)
                                    val pointBadgeFg = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                                    val pointBadgeText = if (!formattedPointDate.isNullOrBlank()) "Точка до $formattedPointDate" else "Точка"
                                    Surface(
                                        shape = PillShape,
                                        color = pointBadgeBg
                                    ) {
                                        Text(
                                            text = pointBadgeText,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = pointBadgeFg
                                        )
                                    }
                                    if (markRelativeDate.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = markRelativeDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (mark.weight > 1.0 && mark.weight != 2.0) {
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        Text(
                                            text = "×${mark.weight}",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }

                                ExpressiveMarkPlaque(
                                    mark = mark,
                                    size = 40.dp,
                                    fontSize = 16.sp,
                                    cornerRadius = 12.dp,
                                    onClick = if (onMarkClick != null) { { onMarkClick(mark) } } else null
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
fun DateMarksGroupCard(
    date: String,
    marks: List<MarkItem>,
    onMarkClick: ((MarkItem) -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(ExpressiveCardShape),
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = ru.mesh.expressive.util.DateUtils.formatRelativeDate(date),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${marks.size} ${if (marks.size == 1) "оценка" else "оценки"}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                marks.forEach { mark ->
                    val isPoint = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
                    val isExpired = mark.isPointExpired
                    val formattedPointDate = if (isPoint && !mark.pointDate.isNullOrBlank()) ru.mesh.expressive.util.DateUtils.formatPointDate(mark.pointDate) else null
                    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .then(if (onMarkClick != null) Modifier.clickable { onMarkClick(mark) } else Modifier)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = mark.subject,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (mark.isExam) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.errorContainer
                                    ) {
                                        Text(
                                            text = "КР",
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                            if (mark.topic.isNotBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = mark.topic,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2
                                )
                            }
                            if (isPoint) {
                                Spacer(modifier = Modifier.height(4.dp))
                                val badgeBg = if (isExpired) {
                                    if (isDark) Color(0xFF3E1E22) else Color(0xFFFFEBEE)
                                } else {
                                    if (isDark) Color(0xFF2C2218) else Color(0xFFFFF3E0)
                                }
                                val badgeFg = if (isExpired) {
                                    if (isDark) Color(0xFFFF7C83) else Color(0xFFC62828)
                                } else {
                                    if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
                                }
                                val badgeText = when {
                                    isExpired -> "Точка истекла"
                                    !formattedPointDate.isNullOrBlank() -> "Точка до $formattedPointDate"
                                    else -> "Точка"
                                }
                                Surface(
                                    shape = PillShape,
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = badgeText,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeFg
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!mark.comment.isNullOrBlank()) {
                                MarkCommentIndicator(modifier = Modifier.padding(end = 8.dp))
                            }
                            if (mark.weight > 1.0 && mark.weight != 2.0) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = "×${mark.weight}",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }

                            // Expressive M3 Plaque с пружинным откликом и суперскриптом веса
                            ExpressiveMarkPlaque(
                                mark = mark,
                                size = 40.dp,
                                fontSize = 16.sp,
                                cornerRadius = 12.dp,
                                onClick = if (onMarkClick != null) { { onMarkClick(mark) } } else null
                            )
                        }
                    }
                }
            }
        }
    }
}

fun getAttestationColors(value: String?, isDark: Boolean): Pair<Color, Color> {
    val clean = value?.trim()?.uppercase()?.replace('Ё', 'Е') ?: return (Color.Transparent to Color.Unspecified)
    val num = clean.toIntOrNull()
    return when {
        clean in listOf("5", "А", "З", "ЗАЧ", "ЗАЧ.", "ЗАЧЕТ", "ЗАЧТЕНО", "АТТЕСТОВАН", "АТТЕСТОВАНА", "АТТ", "АТТ.") || (num != null && num >= 5) ->
            (if (isDark) ScoreGreenContainerDark else ScoreGreenContainerLight) to (if (isDark) ScoreGreenDark else ScoreGreenLight)
        clean == "4" || (num == 4) ->
            (if (isDark) ScoreBlueContainerDark else ScoreBlueContainerLight) to (if (isDark) ScoreBlueDark else ScoreBlueLight)
        clean == "3" || (num == 3) ->
            (if (isDark) ScoreOrangeContainerDark else ScoreOrangeContainerLight) to (if (isDark) ScoreOrangeDark else ScoreOrangeLight)
        clean in listOf("2", "1", "Н/А", "Н/З", "НЗ", "НЕЗАЧ", "НЕЗАЧ.", "НЕАТТЕСТОВАН", "НЕЗАЧЕТ", "НЕ ЗАЧЕТ", "НЕ АТТЕСТОВАН", "НЕ ЗАЧТЕНО") || (num != null && num <= 2) ->
            (if (isDark) ScoreRedContainerDark else ScoreRedContainerLight) to (if (isDark) ScoreRedDark else ScoreRedLight)
        clean in listOf("ОСВ", "ОСВОБОЖДЕН", "ОСВОБОЖДЕНА", "ОСВ.") ->
            (if (isDark) Color(0xFF33383F) else Color(0xFFE0E3E8)) to (if (isDark) Color(0xFFB0B8C4) else Color(0xFF5A606A))
        else ->
            (if (isDark) ScoreBlueContainerDark else ScoreBlueContainerLight) to (if (isDark) ScoreBlueDark else ScoreBlueLight)
    }
}

@Composable
fun SubjectMarksCard(
    subjectSummary: SubjectSummary,
    selectedPeriod: StudyPeriodOption? = null,
    showWeightedGpa: Boolean = true,
    fiveColorThreshold: Double = 4.50,
    forceExpanded: Boolean = false,
    isHighlighted: Boolean = false,
    onOpenCalculator: () -> Unit,
    onMarkClick: ((MarkItem) -> Unit)? = null
) {
    var isExpanded by remember { mutableStateOf(forceExpanded) }
    LaunchedEffect(forceExpanded) {
        if (forceExpanded) {
            isExpanded = true
        }
    }

    val effAvg = subjectSummary.getEffectiveAverage(showWeightedGpa)
    val validMarks = subjectSummary.marks.filter { (!it.isPoint || it.isPointExpired) && it.effectiveValue in 2..5 }
    val localAvg = if (validMarks.isNotEmpty()) {
        if (showWeightedGpa) {
            val wSum = validMarks.sumOf { it.effectiveValue * it.weight }
            val wTotal = validMarks.sumOf { it.weight }
            if (wTotal > 0.0) wSum / wTotal else 0.0
        } else {
            validMarks.map { it.effectiveValue }.average()
        }
    } else 0.0
    val hasFinalMark = !subjectSummary.finalMark.isNullOrBlank()
    val finalVal = subjectSummary.finalMark.orEmpty()

    val isDark = ru.mesh.expressive.ui.theme.LocalIsDarkTheme.current
    val materialColors = ru.mesh.expressive.ui.theme.rememberMaterialColorPalette()
    val useMaterialAverage = effAvg > 0.0 && materialColors.hasScope(
        ru.mesh.expressive.data.local.MaterialColorScope.AVERAGE_TAB
    )

    val markColor = when {
        effAvg <= 0.0 -> MaterialTheme.colorScheme.onSurfaceVariant
        useMaterialAverage -> materialColors.averageContent(effAvg)
        effAvg >= fiveColorThreshold -> if (isDark) ScoreGreenDark else ScoreGreenLight
        effAvg >= 3.6 -> if (isDark) ScoreBlueDark else ScoreBlueLight
        effAvg >= 2.7 -> if (isDark) ScoreOrangeDark else ScoreOrangeLight
        else -> if (isDark) ScoreRedDark else ScoreRedLight
    }

    val markBgColor = when {
        effAvg <= 0.0 -> MaterialTheme.colorScheme.surfaceVariant
        useMaterialAverage -> materialColors.averageContainer(effAvg)
        effAvg >= fiveColorThreshold -> if (isDark) ScoreGreenContainerDark else ScoreGreenContainerLight
        effAvg >= 3.6 -> if (isDark) ScoreBlueContainerDark else ScoreBlueContainerLight
        effAvg >= 2.7 -> if (isDark) ScoreOrangeContainerDark else ScoreOrangeContainerLight
        else -> if (isDark) ScoreRedContainerDark else ScoreRedContainerLight
    }

    val (finalBgColor, finalFgColor) = finalVal.trim().toIntOrNull()
        ?.takeIf {
            it in 2..5 && materialColors.hasScope(
                ru.mesh.expressive.data.local.MaterialColorScope.GRADES
            )
        }
        ?.let { materialColors.gradeContainer(it) to materialColors.gradeContent(it) }
        ?: getAttestationColors(finalVal, isDark)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(ExpressiveCardShape)
            .searchHighlight(isHighlighted, cornerRadius = 20.dp)
            .clip(ExpressiveCardShape)
            .clickable { isExpanded = !isExpanded },
        shape = ExpressiveCardShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = subjectSummary.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val predictedMark = if (effAvg >= 4.60) 5 else if (effAvg >= 3.60) 4 else if (effAvg >= 2.60) 3 else 2
                    val finalMarkLabel = remember(selectedPeriod) {
                        val t = selectedPeriod?.title?.lowercase().orEmpty()
                        val id = selectedPeriod?.id?.lowercase().orEmpty()
                        when {
                            id == "all" || t.contains("год") || t.contains("весь") -> "Годовая оценка выставлена"
                            t.contains("па") || t.contains("аттест") || t.contains("итог") || t.contains("экз") -> "Итоговая оценка выставлена"
                            t.contains("полугод") || t.contains("семестр") -> "Полугодовая оценка выставлена"
                            t.contains("триместр") -> "Триместровая оценка выставлена"
                            t.contains("модул") -> "Модульная оценка выставлена"
                            t.contains("четверт") -> "Четвертная оценка выставлена"
                            else -> "Итоговая оценка выставлена"
                        }
                    }
                    val subtitleText = when {
                        hasFinalMark -> "${subjectSummary.marks.size} оценок • $finalMarkLabel"
                        effAvg > 0.0 -> "${subjectSummary.marks.size} оценок • Прогноз: $predictedMark"
                        else -> "Оценок пока нет"
                    }
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.privacyCategoryBlur(
                            category = PrivacyMaskCategory.MARKS,
                            shape = RoundedCornerShape(6.dp),
                            blurRadius = 8.dp
                        )
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasFinalMark) {
                        // Механика итоговой аттестационной оценки с иконкой Verified
                        Surface(
                            shape = PillShape,
                            color = finalBgColor,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .privacyCategoryBlur(
                                    category = PrivacyMaskCategory.MARKS,
                                    shape = PillShape,
                                    blurRadius = 9.dp
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = finalFgColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Итог: $finalVal",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = finalFgColor
                                )
                            }
                        }

                        if (effAvg > 0.0) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .privacyCategoryBlur(
                                        category = PrivacyMaskCategory.MARKS,
                                        shape = PillShape,
                                        blurRadius = 9.dp
                                    )
                            ) {
                                if (localAvg > 0.0) {
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.2f", localAvg),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    )
                                }
                                Surface(
                                    shape = PillShape,
                                    color = if (useMaterialAverage) {
                                        materialColors.averageContainer(effAvg)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.2f", effAvg),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (useMaterialAverage) {
                                            materialColors.averageContent(effAvg)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        // Текущий средний балл + локально рассчитанный балл сверху
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .privacyCategoryBlur(
                                    category = PrivacyMaskCategory.MARKS,
                                    shape = PillShape,
                                    blurRadius = 9.dp
                                )
                        ) {
                            if (localAvg > 0.0) {
                                Text(
                                    text = String.format(java.util.Locale.US, "%.2f", localAvg),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            }
                            Surface(
                                shape = PillShape,
                                color = markBgColor
                            ) {
                                Text(
                                    text = if (effAvg > 0.0) String.format(java.util.Locale.US, "%.2f", effAvg) else "—",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = markColor
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "История оценок",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )

                        TextButton(
                            onClick = onOpenCalculator,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.Calculate, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Калькулятор")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val sortedSubjectMarks = remember(subjectSummary.marks) {
                            subjectSummary.marks.sortedWith(
                                compareByDescending<MarkItem> { it.isPoint || !it.pointDate.isNullOrBlank() || it.rawValue.endsWith(".") }
                                    .thenByDescending { it.createdAt ?: it.date }
                            )
                        }
                        sortedSubjectMarks.forEach { mark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .then(if (onMarkClick != null) Modifier.clickable { onMarkClick(mark) } else Modifier)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val isPoint = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
                                val isExpired = mark.isPointExpired
                                val formattedPointDate = if (isPoint && !mark.pointDate.isNullOrBlank()) ru.mesh.expressive.util.DateUtils.formatPointDate(mark.pointDate) else null

                                val redPillBg = if (isDark) Color(0xFFE94255).copy(alpha = 0.22f) else Color(0xFFFFEBEE)
                                val redContent = if (isDark) Color(0xFFFF7C83) else Color(0xFFC62828)

                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = mark.topic.ifBlank { if (mark.isExam) "Контрольная работа" else "Оценка за урок" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    val markTimeStr = if (!mark.createdAt.isNullOrBlank()) ru.mesh.expressive.util.DateUtils.formatRelativeDateTime(mark.createdAt) else ru.mesh.expressive.util.DateUtils.formatRelativeDate(mark.date)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (isPoint) {
                                            val ptBg = if (isExpired) redPillBg else (if (isDark) Color(0xFF2C2218) else Color(0xFFFFF3E0))
                                            val ptFg = if (isExpired) redContent else (if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100))
                                            val ptText = when {
                                                isExpired -> "Точка истекла"
                                                !formattedPointDate.isNullOrBlank() -> "Точка до $formattedPointDate"
                                                else -> "Точка"
                                            }
                                            Surface(
                                                shape = PillShape,
                                                color = ptBg,
                                                modifier = Modifier.padding(end = 6.dp)
                                            ) {
                                                Text(
                                                    text = ptText,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ptFg
                                                )
                                            }
                                        }
                                        Text(
                                            text = "$markTimeStr${if (mark.weight > 1.0) " • Вес ${mark.weight}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!mark.comment.isNullOrBlank()) {
                                        MarkCommentIndicator(modifier = Modifier.padding(end = 8.dp))
                                    }
                                    ExpressiveMarkPlaque(
                                        mark = mark,
                                        size = 36.dp,
                                        fontSize = 15.sp,
                                        cornerRadius = 10.dp,
                                        onClick = if (onMarkClick != null) { { onMarkClick(mark) } } else null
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
private fun MarkCommentIndicator(modifier: Modifier = Modifier) {
    val iconColor = MaterialTheme.colorScheme.onSecondaryContainer
    Surface(
        modifier = modifier.size(28.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Material Symbols Rounded "comment" (контурное облачко со скруглёнными линиями)
            androidx.compose.foundation.Canvas(modifier = Modifier.size(16.dp)) {
                val w = size.width
                val h = size.height
                val strokeWidth = w * 0.115f
                val stroke = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val path = androidx.compose.ui.graphics.Path().apply {
                    val left = w * 0.10f
                    val top = h * 0.12f
                    val right = w * 0.90f
                    val bottom = h * 0.74f
                    val r = w * 0.12f
                    moveTo(left + r, top)
                    lineTo(right - r, top)
                    quadraticBezierTo(right, top, right, top + r)
                    lineTo(right, h * 0.87f)
                    lineTo(w * 0.75f, bottom)
                    lineTo(left + r, bottom)
                    quadraticBezierTo(left, bottom, left, bottom - r)
                    lineTo(left, top + r)
                    quadraticBezierTo(left, top, left + r, top)
                    close()
                }
                drawPath(path = path, color = iconColor, style = stroke)
                // Три скруглённые линии комментария
                drawLine(
                    color = iconColor,
                    start = androidx.compose.ui.geometry.Offset(w * 0.28f, h * 0.33f),
                    end = androidx.compose.ui.geometry.Offset(w * 0.72f, h * 0.33f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = iconColor,
                    start = androidx.compose.ui.geometry.Offset(w * 0.28f, h * 0.50f),
                    end = androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.50f),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun MarksCommentPreviewContent() {
    val sampleMarks = listOf(
        MarkItem(
            id = "m1",
            subject = "История",
            value = 4,
            rawValue = "4",
            weight = 1.0,
            date = "2026-11-27",
            topic = "Тест",
            comment = "Хорошая работа, но пересмотри даты."
        ),
        MarkItem(
            id = "m2",
            subject = "Обществознание",
            value = 3,
            rawValue = "3",
            weight = 1.0,
            date = "2026-11-27",
            topic = "Практическая работа",
            comment = "Не дописан второй пункт."
        ),
        MarkItem(
            id = "m3",
            subject = "Физическая культура",
            value = 5,
            rawValue = "5",
            weight = 1.0,
            date = "2026-11-27",
            topic = "Зачет"
        ),
        MarkItem(
            id = "m4",
            subject = "Алгебра",
            value = 0,
            rawValue = ".",
            isPoint = true,
            pointDate = "2026-12-03",
            weight = 2.0,
            date = "2026-11-27",
            topic = "Контрольная работа",
            comment = "Сдать пересдачу до четверга"
        )
    )
    Surface(color = MaterialTheme.colorScheme.surface) {
        Box(modifier = Modifier.padding(16.dp)) {
            DateMarksGroupCard(
                date = "2026-11-27",
                marks = sampleMarks,
                onMarkClick = {}
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 412, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_NO)
@Composable
fun MarksCommentIndicatorLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        MarksCommentPreviewContent()
    }
}

@Preview(showBackground = true, widthDp = 412, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
fun MarksCommentIndicatorDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        MarksCommentPreviewContent()
    }
}
