package ru.mesh.expressive.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.AttendanceDayRecord
import ru.mesh.expressive.data.model.AttendanceSummary
import ru.mesh.expressive.data.model.EmiasRecord
import ru.mesh.expressive.data.model.MissedLessonItem
import ru.mesh.expressive.data.model.PlannedAbsenceItem
import ru.mesh.expressive.data.model.SchoolVisitRecord
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.ui.components.ExpressiveEmptyState
import ru.mesh.expressive.ui.components.LinkifiedText
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.theme.ExpressiveBottomSheetShape
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.ScoreGreenContainerDark
import ru.mesh.expressive.ui.theme.ScoreGreenContainerLight
import ru.mesh.expressive.ui.theme.ScoreGreenDark
import ru.mesh.expressive.ui.theme.ScoreGreenLight
import ru.mesh.expressive.ui.theme.ScoreOrangeContainerDark
import ru.mesh.expressive.ui.theme.ScoreOrangeContainerLight
import ru.mesh.expressive.ui.theme.ScoreOrangeDark
import ru.mesh.expressive.ui.theme.ScoreOrangeLight
import ru.mesh.expressive.ui.theme.ScoreRedContainerDark
import ru.mesh.expressive.ui.theme.ScoreRedContainerLight
import ru.mesh.expressive.ui.theme.ScoreRedDark
import ru.mesh.expressive.ui.theme.ScoreRedLight
import ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import ru.mesh.expressive.util.DateUtils

enum class AttendanceFilter(val label: String) {
    ALL("Все"),
    EXCUSED("Уваж."),
    UNEXCUSED("Без увед."),
    PLANNED("План")
}

@Composable
fun AttendanceScreen(viewModel: MeshMainViewModel) {
    val attendance by viewModel.attendance.collectAsState()
    AttendanceContent(attendance = attendance)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceContent(
    attendance: AttendanceSummary,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptic = LocalHapticFeedback.current
    var showPlannedSheet by remember { mutableStateOf(false) }
    var activeFilter by remember { mutableStateOf(AttendanceFilter.ALL) }

    val filteredDays = remember(attendance.days, activeFilter) {
        when (activeFilter) {
            AttendanceFilter.ALL -> attendance.days
            AttendanceFilter.EXCUSED -> attendance.days.mapNotNull { day ->
                val matching = day.missedLessons.filter { it.isExcused && !it.isPlanned }
                when {
                    matching.isNotEmpty() -> day.copy(missedLessons = matching)
                    day.hasIllness || day.isExcused -> day
                    else -> null
                }
            }
            AttendanceFilter.UNEXCUSED -> attendance.days.mapNotNull { day ->
                val matching = day.missedLessons.filter { !it.isExcused && !it.isPlanned }
                if (matching.isNotEmpty()) day.copy(missedLessons = matching) else null
            }
            AttendanceFilter.PLANNED -> attendance.days.mapNotNull { day ->
                val matching = day.missedLessons.filter { it.isPlanned }
                when {
                    matching.isNotEmpty() -> day.copy(missedLessons = matching)
                    day.plannedAbsence != null -> day
                    else -> null
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp)
    ) {
        // 1. Summary Hero Card + optional planned banner (2dp gap when both present)
        item(key = "attendance_hero") {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val hasPlanned = attendance.plannedAbsences.isNotEmpty()
                val heroShape = if (hasPlanned) {
                    RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                } else {
                    RoundedCornerShape(28.dp)
                }

                AttendanceSummaryCard(
                    attendance = attendance,
                    activeFilter = activeFilter,
                    isDark = isDark,
                    shape = heroShape,
                    onSelectFilter = { filter ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        activeFilter = if (activeFilter == filter && filter != AttendanceFilter.ALL) {
                            AttendanceFilter.ALL
                        } else {
                            filter
                        }
                    }
                )

                if (hasPlanned) {
                    val bannerShape = RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 8.dp,
                        bottomStart = 28.dp,
                        bottomEnd = 28.dp
                    )
                    PlannedAbsencesBanner(
                        count = attendance.plannedAbsences.size,
                        shape = bannerShape,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showPlannedSheet = true
                        }
                    )
                }
            }
        }

        // 2. Full-width M3 Connected Filter Bar (2dp gap, flush with cards)
        item(key = "attendance_filter") {
            AttendanceFilterRow(
                activeFilter = activeFilter,
                onSelectFilter = { filter ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    activeFilter = filter
                }
            )
        }

        // 3. EMIAS Certificates (segmented list, 2dp gap)
        if (attendance.emiasCertificates.isNotEmpty()) {
            item(key = "emias_section") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AttendanceSectionLabel("Справки ЕМИАС")
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        attendance.emiasCertificates.forEachIndexed { idx, cert ->
                            EmiasCertificateCard(
                                cert = cert,
                                shape = expressiveSheetSegmentShape(idx, attendance.emiasCertificates.size)
                            )
                        }
                    }
                }
            }
        }

        // 4. Pass log & absences by day (segmented list, 2dp gap)
        item(key = "timeline_section") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AttendanceSectionLabel("Проходы и пропуски")

                if (filteredDays.isEmpty()) {
                    val emptySubtitle = when (activeFilter) {
                        AttendanceFilter.ALL ->
                            "Отметки турникетов «${RegionRegistry.currentRegion.campusCardName}» и пропуски появятся здесь"
                        AttendanceFilter.EXCUSED -> "Пропусков по уважительной причине нет"
                        AttendanceFilter.UNEXCUSED -> "Пропусков без уведомления нет"
                        AttendanceFilter.PLANNED -> "Запланированных пропусков нет"
                    }
                    ExpressiveEmptyState(
                        title = "Нет записей",
                        subtitle = emptySubtitle,
                        icon = Icons.Rounded.Schedule
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        filteredDays.forEachIndexed { idx, dayRecord ->
                            DailyAttendanceTimelineCard(
                                record = dayRecord,
                                shape = expressiveSheetSegmentShape(idx, filteredDays.size)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPlannedSheet) {
        PlannedAbsencesBottomSheet(
            items = attendance.plannedAbsences,
            isDark = isDark,
            onDismiss = { showPlannedSheet = false }
        )
    }
}

@Composable
private fun AttendanceSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp)
    )
}

@Composable
private fun AttendanceFilterRow(
    activeFilter: AttendanceFilter,
    onSelectFilter: (AttendanceFilter) -> Unit
) {
    val items = AttendanceFilter.entries
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEachIndexed { index, filter ->
            val isSelected = filter == activeFilter
            val isFirst = index == 0
            val isLast = index == items.lastIndex
            val shape: Shape = when {
                isFirst -> RoundedCornerShape(
                    topStart = CornerSize(50),
                    bottomStart = CornerSize(50),
                    topEnd = CornerSize(8.dp),
                    bottomEnd = CornerSize(8.dp)
                )
                isLast -> RoundedCornerShape(
                    topStart = CornerSize(8.dp),
                    bottomStart = CornerSize(8.dp),
                    topEnd = CornerSize(50),
                    bottomEnd = CornerSize(50)
                )
                else -> RoundedCornerShape(8.dp)
            }
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
                label = "filterBg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
                label = "filterFg"
            )

            Surface(
                onClick = { onSelectFilter(filter) },
                shape = shape,
                color = bgColor,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fgColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AttendanceSummaryCard(
    attendance: AttendanceSummary,
    activeFilter: AttendanceFilter,
    isDark: Boolean,
    shape: Shape,
    onSelectFilter: (AttendanceFilter) -> Unit
) {
    val (greenBg, greenFg) = attendanceGreen(isDark)
    val (redBg, redFg) = attendanceRed(isDark)
    val (orangeBg, orangeFg) = attendanceOrange(isDark)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${attendance.totalAbsenceLessons}",
                            fontSize = 42.sp,
                            lineHeight = 42.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = lessonsPlural(attendance.totalAbsenceLessons),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Text(
                        text = if (attendance.totalAbsenceLessons == 0) "Без пропусков" else "пропущено за год",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = DateUtils.getAcademicYearLabel(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Connected 3-segment stat strip (2dp gap)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AttendanceMetricTile(
                    label = "Уваж.",
                    value = "${attendance.excusedAbsences} ур.",
                    bgColor = greenBg,
                    fgColor = greenFg,
                    selected = activeFilter == AttendanceFilter.EXCUSED,
                    shape = RoundedCornerShape(
                        topStart = CornerSize(16.dp),
                        bottomStart = CornerSize(16.dp),
                        topEnd = CornerSize(6.dp),
                        bottomEnd = CornerSize(6.dp)
                    ),
                    onClick = { onSelectFilter(AttendanceFilter.EXCUSED) },
                    modifier = Modifier.weight(1f)
                )
                AttendanceMetricTile(
                    label = "Без увед.",
                    value = "${attendance.unexcusedAbsences} ур.",
                    bgColor = if (attendance.unexcusedAbsences > 0) redBg else MaterialTheme.colorScheme.surfaceContainerHighest,
                    fgColor = if (attendance.unexcusedAbsences > 0) redFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = activeFilter == AttendanceFilter.UNEXCUSED,
                    shape = RoundedCornerShape(6.dp),
                    onClick = { onSelectFilter(AttendanceFilter.UNEXCUSED) },
                    modifier = Modifier.weight(1f)
                )
                AttendanceMetricTile(
                    label = "Запланир.",
                    value = "${attendance.plannedAbsencesCount} дн.",
                    bgColor = if (attendance.plannedAbsencesCount > 0) orangeBg else MaterialTheme.colorScheme.surfaceContainerHighest,
                    fgColor = if (attendance.plannedAbsencesCount > 0) orangeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    selected = activeFilter == AttendanceFilter.PLANNED,
                    shape = RoundedCornerShape(
                        topStart = CornerSize(6.dp),
                        bottomStart = CornerSize(6.dp),
                        topEnd = CornerSize(16.dp),
                        bottomEnd = CornerSize(16.dp)
                    ),
                    onClick = { onSelectFilter(AttendanceFilter.PLANNED) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AttendanceMetricTile(
    label: String,
    value: String,
    bgColor: Color,
    fgColor: Color,
    selected: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container by animateColorAsState(
        targetValue = if (selected) fgColor else bgColor,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
        label = "metricBg"
    )
    val content by animateColorAsState(
        targetValue = if (selected) bgColor else fgColor,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
        label = "metricFg"
    )

    Surface(
        onClick = onClick,
        shape = shape,
        color = container,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = content,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = content.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PlannedAbsencesBanner(
    count: Int,
    shape: Shape,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Запланированные пропуски",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = plannedCountLabel(count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }

            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "$count",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun EmiasCertificateCard(
    cert: EmiasRecord,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    val isDark = LocalIsDarkTheme.current
    val (greenBg, greenFg) = attendanceGreen(isDark)
    val isActive = cert.status == "Действительна" || cert.status == "Активна"
    var expanded by remember { mutableStateOf(false) }

    Surface(
        onClick = { expanded = !expanded },
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) greenBg else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = null,
                            tint = if (isActive) greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = cert.certificateNumber.ifBlank { "Справка ЕМИАС" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${cert.startDate} – ${cert.endDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                Surface(
                    shape = PillShape,
                    color = if (isActive) greenBg else MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = cert.status,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            if (cert.physicalCultureExemptionUntil.isNotBlank()) {
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = "Осв. от физкультуры до ${cert.physicalCultureExemptionUntil}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                    expandVertically(spring(dampingRatio = 0.9f, stiffness = 700f)),
                exit = fadeOut(spring(dampingRatio = 1.0f, stiffness = 1600f)) +
                    shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 700f))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    if (cert.diagnosis.isNotBlank()) {
                        EmiasDetailRow("Диагноз", cert.diagnosis)
                    }
                    if (cert.clinicName.isNotBlank()) {
                        EmiasDetailRow("Поликлиника", cert.clinicName)
                    }
                }
            }
        }
    }
}

@Composable
private fun EmiasDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(88.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun DailyAttendanceTimelineCard(
    record: AttendanceDayRecord,
    shape: Shape = RoundedCornerShape(20.dp)
) {
    val isDark = LocalIsDarkTheme.current
    val (greenBg, greenFg) = attendanceGreen(isDark)
    val (redBg, redFg) = attendanceRed(isDark)
    val (orangeBg, orangeFg) = attendanceOrange(isDark)

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: date + day + single concise status pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = record.dateFormatted,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = PillShape,
                        color = if (record.isToday) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        }
                    ) {
                        Text(
                            text = record.dayOfWeek,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (record.isToday) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                when {
                    record.plannedAbsence != null -> {
                        DayStatusPill(
                            text = "План · ${record.plannedAbsence.lessonsCount}",
                            bg = orangeBg,
                            fg = orangeFg
                        )
                    }
                    record.hasIllness -> {
                        DayStatusPill(
                            text = "ЕМИАС",
                            bg = greenBg,
                            fg = greenFg
                        )
                    }
                    record.missedLessons.isNotEmpty() -> {
                        val allExcused = record.isExcused
                        DayStatusPill(
                            text = "Пропуск · ${record.missedLessons.size}",
                            bg = if (allExcused) MaterialTheme.colorScheme.surfaceContainerHighest else redBg,
                            fg = if (allExcused) MaterialTheme.colorScheme.onSurfaceVariant else redFg
                        )
                    }
                    record.visits.any { it.isCurrentlyInSchool } -> {
                        DayStatusPill(
                            text = "В школе",
                            bg = greenBg,
                            fg = greenFg
                        )
                    }
                }
            }

            // Pass timeline (clean horizontal bar instead of 3 noisy boxes)
            if (record.visits.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    record.visits.forEach { visit ->
                        MoskvenokTurnstileRow(visit = visit)
                    }
                }
            }

            // Optional reason note
            val desc = record.plannedAbsence?.description?.takeIf { it.isNotBlank() }
                ?: record.missedLessons.firstNotNullOfOrNull { it.description.takeIf { d -> d.isNotBlank() } }
            if (!desc.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Missed lessons segmented mini-list (2dp gap)
            if (record.missedLessons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    record.missedLessons.forEachIndexed { idx, lesson ->
                        MissedLessonRow(
                            lesson = lesson,
                            isDark = isDark,
                            shape = innerSegmentShape(idx, record.missedLessons.size)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayStatusPill(text: String, bg: Color, fg: Color) {
    Surface(shape = PillShape, color = bg) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
fun MoskvenokTurnstileRow(visit: SchoolVisitRecord) {
    val isDark = LocalIsDarkTheme.current
    val (_, greenFg) = attendanceGreen(isDark)
    val inSchool = visit.isCurrentlyInSchool
    val accentColor = if (inSchool) greenFg else MaterialTheme.colorScheme.outline

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Entry
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Login,
                    contentDescription = "Вход",
                    tint = greenFg,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = visit.timeIn.ifBlank { "—" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Вход",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Connector line with centered duration pill
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(accentColor.copy(alpha = 0.45f), CircleShape)
                )
                if (visit.duration.isNotBlank() && visit.duration != "-") {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = visit.duration,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (inSchool) greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }

            // Exit
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = if (inSchool && visit.timeOut.isBlank()) "Сейчас" else visit.timeOut.ifBlank { "—" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (inSchool) greenFg else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (inSchool) "На месте" else "Выход",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inSchool) greenFg.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                    contentDescription = "Выход",
                    tint = if (inSchool) greenFg else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MissedLessonRow(
    lesson: MissedLessonItem,
    isDark: Boolean,
    shape: Shape
) {
    val (greenBg, greenFg) = attendanceGreen(isDark)
    val (redBg, redFg) = attendanceRed(isDark)
    val (orangeBg, orangeFg) = attendanceOrange(isDark)

    val (pillBg, pillFg) = when {
        lesson.isPlanned -> orangeBg to orangeFg
        lesson.isExcused -> greenBg to greenFg
        else -> redBg to redFg
    }
    val pillText = when {
        lesson.isPlanned -> "План"
        lesson.reason.isNotBlank() -> lesson.reason
        lesson.isExcused -> "Уваж."
        else -> "Без увед."
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = lesson.subjectName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    lesson.timeStr.takeIf { it.isNotBlank() },
                    lesson.theme.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(shape = PillShape, color = pillBg) {
                Text(
                    text = pillText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = pillFg,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlannedAbsencesBottomSheet(
    items: List<PlannedAbsenceItem>,
    isDark: Boolean,
    onDismiss: () -> Unit
) {
    val (orangeBg, orangeFg) = attendanceOrange(isDark)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        windowInsets = WindowInsets(0, 0, 0, 0),
        shape = ExpressiveBottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                width = 32.dp,
                height = 4.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.EventBusy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Запланированные пропуски",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Уведомления об отсутствии",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items.forEachIndexed { idx, planned ->
                    val itemShape = expressiveSheetSegmentShape(idx, items.size)
                    Surface(
                        shape = itemShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = planned.dateFormatted,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = planned.lessonsCountFormatted,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Surface(shape = PillShape, color = orangeBg) {
                                    Text(
                                        text = "Согласован",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = orangeFg
                                    )
                                }
                            }

                            if (planned.description.isNotBlank()) {
                                LinkifiedText(
                                    text = planned.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (planned.lessons.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    planned.lessons.forEach { l ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = l.subjectName,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (l.timeStr.isNotBlank()) {
                                                Text(
                                                    text = l.timeStr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
        }
    }
}

private fun innerSegmentShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(14.dp)
    index == 0 -> RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 14.dp, bottomEnd = 14.dp)
    else -> RoundedCornerShape(5.dp)
}

private fun attendanceGreen(isDark: Boolean): Pair<Color, Color> =
    if (isDark) ScoreGreenContainerDark to ScoreGreenDark
    else ScoreGreenContainerLight to ScoreGreenLight

private fun attendanceRed(isDark: Boolean): Pair<Color, Color> =
    if (isDark) ScoreRedContainerDark to ScoreRedDark
    else ScoreRedContainerLight to ScoreRedLight

private fun attendanceOrange(isDark: Boolean): Pair<Color, Color> =
    if (isDark) ScoreOrangeContainerDark to ScoreOrangeDark
    else ScoreOrangeContainerLight to ScoreOrangeLight

private fun lessonsPlural(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "уроков"
        mod10 == 1 -> "урок"
        mod10 in 2..4 -> "урока"
        else -> "уроков"
    }
}

private fun plannedCountLabel(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "$count пропусков на согласовании"
        mod10 == 1 -> "$count пропуск на согласовании"
        mod10 in 2..4 -> "$count пропуска на согласовании"
        else -> "$count пропусков на согласовании"
    }
}

private fun sampleAttendanceSummary() = AttendanceSummary(
    totalAbsenceLessons = 9,
    excusedAbsences = 6,
    unexcusedAbsences = 1,
    plannedAbsencesCount = 1,
    plannedAbsences = listOf(
        PlannedAbsenceItem(
            id = "p1",
            date = "2026-12-28",
            dateFormatted = "28 дек.",
            lessonsCount = 2,
            lessonsCountFormatted = "2 урока",
            description = "Заявление от родителей: визит к стоматологу",
            lessons = listOf(
                MissedLessonItem(subjectName = "Алгебра", timeStr = "10:15–11:00", isPlanned = true),
                MissedLessonItem(subjectName = "Физика", timeStr = "11:15–12:00", isPlanned = true)
            )
        )
    ),
    emiasCertificates = listOf(
        EmiasRecord(
            id = "c1",
            certificateNumber = "Справка № 095/у-4821",
            clinicName = "Детская поликлиника № 118",
            startDate = "10.12.2026",
            endDate = "14.12.2026",
            diagnosis = "Острая респираторная вирусная инфекция",
            physicalCultureExemptionUntil = "21.12.2026",
            status = "Действительна"
        ),
        EmiasRecord(
            id = "c2",
            certificateNumber = "Справка № 095/у-4103",
            clinicName = "Детская поликлиника № 118",
            startDate = "02.10.2026",
            endDate = "06.10.2026",
            diagnosis = "ОРВИ лёгкого течения",
            status = "Закрыта"
        )
    ),
    days = listOf(
        AttendanceDayRecord(
            rawDate = "2026-12-26",
            dateFormatted = "26 декабря",
            dayOfWeek = "Сегодня",
            isToday = true,
            visits = listOf(
                SchoolVisitRecord(
                    timeIn = "08:14",
                    timeOut = "Сейчас",
                    duration = "4 ч 12 мин",
                    isCurrentlyInSchool = true
                )
            )
        ),
        AttendanceDayRecord(
            rawDate = "2026-12-25",
            dateFormatted = "25 декабря",
            dayOfWeek = "Пт",
            visits = listOf(
                SchoolVisitRecord(timeIn = "08:18", timeOut = "12:05", duration = "3 ч 47 мин"),
                SchoolVisitRecord(timeIn = "13:10", timeOut = "15:40", duration = "2 ч 30 мин")
            ),
            missedLessons = listOf(
                MissedLessonItem(
                    subjectName = "Информатика",
                    timeStr = "12:15",
                    theme = "Алгоритмы сортировки",
                    reason = "Без увед.",
                    isExcused = false
                )
            ),
            isExcused = false
        ),
        AttendanceDayRecord(
            rawDate = "2026-12-12",
            dateFormatted = "12 декабря",
            dayOfWeek = "Сб",
            hasIllness = true,
            isExcused = true,
            missedLessons = listOf(
                MissedLessonItem(
                    subjectName = "Алгебра",
                    timeStr = "09:20",
                    theme = "Квадратичные неравенства",
                    reason = "Болезнь",
                    isExcused = true
                ),
                MissedLessonItem(
                    subjectName = "История",
                    timeStr = "10:15",
                    theme = "Реформы XIX века",
                    reason = "Болезнь",
                    isExcused = true
                )
            )
        )
    )
)

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun AttendanceScreenDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AttendanceContent(attendance = sampleAttendanceSummary())
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun AttendanceScreenLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surface) {
            AttendanceContent(attendance = sampleAttendanceSummary())
        }
    }
}
