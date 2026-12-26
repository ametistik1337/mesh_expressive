package ru.mesh.expressive.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.model.VacationPeriodInfo
import ru.mesh.expressive.ui.theme.ExpressiveBottomSheetShape
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val ruLocale = Locale("ru")
private val vacationDayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", ruLocale)
private val vacationDayMonthYearFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", ruLocale)

@Composable
fun VacationsCard(
    viewModel: MeshMainViewModel,
    modifier: Modifier = Modifier,
    showPlaceholderWhenEmpty: Boolean = false
) {
    val upcomingVacation by viewModel.upcomingVacation.collectAsState()
    val allVacations by viewModel.vacationPeriods.collectAsState()
    var showAllVacationsSheet by remember { mutableStateOf(false) }

    if (upcomingVacation == null && allVacations.isEmpty() && showPlaceholderWhenEmpty) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .cardBackdropBlur(ExpressiveCardShape),
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Каникулы",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Расписание каникул появится после синхронизации",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }
        return
    }

    if (upcomingVacation != null || allVacations.isNotEmpty()) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .cardBackdropBlur(ExpressiveCardShape)
                .clip(ExpressiveCardShape)
                .clickable { showAllVacationsSheet = true },
            shape = ExpressiveCardShape,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            )
        ) {
            val today = remember { LocalDate.now() }
            val activeVac = remember(allVacations, upcomingVacation, today) {
                allVacations.firstOrNull { v ->
                    try {
                        !today.isAfter(LocalDate.parse(v.endDate.take(10)))
                    } catch (_: Exception) {
                        v.isCurrent || v.isUpcoming
                    }
                } ?: upcomingVacation ?: allVacations.firstOrNull()
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        top = 16.dp,
                        bottom = 16.dp,
                        end = if (showPlaceholderWhenEmpty) 48.dp else 16.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column {
                        val vac = activeVac
                        val title = vac?.title ?: "Каникулы"
                        val dateRange = remember(vac?.startDate, vac?.endDate) {
                            if (vac != null) formatVacationDates(vac.startDate, vac.endDate) else ""
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (dateRange.isNotBlank()) dateRange else "Расписание четвертей и каникул",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                val (isVacCurrent, daysLeft) = remember(activeVac, today) {
                    if (activeVac != null) {
                        try {
                            val dStart = LocalDate.parse(activeVac.startDate.take(10))
                            val dEnd = LocalDate.parse(activeVac.endDate.take(10))
                            val current = !today.isBefore(dStart) && !today.isAfter(dEnd)
                            val left = if (today.isBefore(dStart)) {
                                ChronoUnit.DAYS.between(today, dStart).toInt()
                            } else null
                            current to left
                        } catch (_: Exception) {
                            activeVac.isCurrent to activeVac.daysUntilStart
                        }
                    } else {
                        false to null
                    }
                }

                if (daysLeft != null && daysLeft > 0) {
                    Surface(
                        shape = PillShape,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Text(
                            text = "$daysLeft дн.",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else if (isVacCurrent) {
                    Surface(
                        shape = PillShape,
                        color = Color(0xFF2E7D32)
                    ) {
                        Text(
                            text = "Сейчас",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.6f)
                    )
                }
            }
        }
    }

    if (showAllVacationsSheet) {
        VacationsBottomSheet(
            vacations = allVacations,
            onDismiss = { showAllVacationsSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VacationsBottomSheet(
    vacations: List<VacationPeriodInfo>,
    onDismiss: () -> Unit
) {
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
                .padding(bottom = 28.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Text(
                    text = "Каникулы учебного года",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (vacations.isEmpty()) {
                Text(
                    text = "Расписание каникул загружается...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val today = remember { LocalDate.now() }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                vacations.forEachIndexed { idx, vac ->
                    val dateRange = remember(vac.startDate, vac.endDate) {
                        formatVacationDates(vac.startDate, vac.endDate)
                    }
                    val (isVacCurrent, daysUntilLocal) = remember(vac, today) {
                        try {
                            val dStart = LocalDate.parse(vac.startDate.take(10))
                            val dEnd = LocalDate.parse(vac.endDate.take(10))
                            val cur = !today.isBefore(dStart) && !today.isAfter(dEnd)
                            val left = if (today.isBefore(dStart)) {
                                ChronoUnit.DAYS.between(today, dStart).toInt()
                            } else null
                            cur to left
                        } catch (_: Exception) {
                            vac.isCurrent to vac.daysUntilStart
                        }
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = expressiveSheetSegmentShape(idx, vacations.size),
                        color = if (isVacCurrent)
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        else
                            MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = vac.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = dateRange,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                if (isVacCurrent) {
                                    Surface(shape = PillShape, color = Color(0xFF2E7D32)) {
                                        Text(
                                            text = "Сейчас",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                } else if (daysUntilLocal != null) {
                                    Text(
                                        text = "через $daysUntilLocal дн.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${vac.daysTotal} дн.",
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

private fun formatVacationDates(startIso: String, endIso: String): String {
    return try {
        val d1 = LocalDate.parse(startIso.take(10))
        val d2 = LocalDate.parse(endIso.take(10))
        "${d1.format(vacationDayMonthFormatter)} — ${d2.format(vacationDayMonthYearFormatter)}"
    } catch (_: Exception) {
        "$startIso — $endIso"
    }
}
