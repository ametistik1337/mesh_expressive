package ru.mesh.expressive.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.RoundingLimits
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.ui.components.ExpressiveIconButton
import ru.mesh.expressive.ui.components.OutlinedButton
import ru.mesh.expressive.ui.components.TextButton
import ru.mesh.expressive.ui.components.cardBackdropBlur
import ru.mesh.expressive.ui.components.formatWeightSuperscript
import ru.mesh.expressive.ui.theme.LocalIsDarkTheme
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import ru.mesh.expressive.util.MarkCalculatorEngine
import ru.mesh.expressive.util.MarkCombinationHint
import ru.mesh.expressive.util.SafetyMargin
import ru.mesh.expressive.util.SimulatedExistingMark
import ru.mesh.expressive.util.SimulationResult
import ru.mesh.expressive.util.VirtualMark
import java.util.Locale
import kotlin.math.abs

@Composable
fun MarkCalculatorScreen(
    subject: SubjectSummary,
    viewModel: MeshMainViewModel,
    onBack: () -> Unit
) {
    val roundingLimits by viewModel.roundingLimits.collectAsState()
    val fiveColorThreshold by viewModel.fiveColorThreshold.collectAsState()
    val effectiveLimits = remember(roundingLimits, fiveColorThreshold) {
        roundingLimits.copy(five = fiveColorThreshold.toDouble())
    }

    MarkCalculatorContent(
        subject = subject,
        roundingLimits = effectiveLimits,
        onBack = onBack
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarkCalculatorContent(
    subject: SubjectSummary,
    roundingLimits: RoundingLimits,
    onBack: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val isDark = LocalIsDarkTheme.current

    var selectedWeight by remember { mutableDoubleStateOf(1.0) }
    var nextVirtualId by remember { mutableLongStateOf(1L) }

    var existingMarks by remember(subject) {
        mutableStateOf(MarkCalculatorEngine.buildInitialExistingMarks(subject))
    }
    var virtualMarks by remember(subject) {
        mutableStateOf<List<VirtualMark>>(emptyList())
    }
    var editingExistingMark by remember { mutableStateOf<SimulatedExistingMark?>(null) }

    val simResult = remember(subject, existingMarks, virtualMarks, roundingLimits) {
        MarkCalculatorEngine.calculate(
            subject = subject,
            existingMarks = existingMarks,
            virtualMarks = virtualMarks,
            showWeighted = true,
            limits = roundingLimits
        )
    }

    val hasChanges = virtualMarks.isNotEmpty() || existingMarks.any { it.isModified }

    val resetAll = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        existingMarks = MarkCalculatorEngine.buildInitialExistingMarks(subject)
        virtualMarks = emptyList()
    }

    val compactGoals = remember(simResult.goalHints, selectedWeight) {
        buildCompactGoalRows(simResult.goalHints, selectedWeight)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    ExpressiveIconButton(tooltipText = "Назад", onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад"
                        )
                    }
                },
                title = {
                    Text(
                        text = subject.subject,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                actions = {
                    if (hasChanges) {
                        ExpressiveIconButton(tooltipText = "Сбросить", onClick = resetAll) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Сбросить",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Score Summary Card (always weighted)
            CalculatorHeroCard(
                simResult = simResult,
                limits = roundingLimits,
                isDark = isDark
            )

            // 2. Add Marks Pad
            val padShape = RoundedCornerShape(24.dp)
            Surface(
                shape = padShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .cardBackdropBlur(padShape)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WeightConnectedRow(
                        weights = listOf(1.0, 2.0, 3.0, 4.0, 5.0),
                        selectedWeight = selectedWeight,
                        onSelect = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedWeight = it
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(5, 4, 3, 2).forEach { value ->
                            val (bg, fg) = gradeColors(value, isDark)
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    virtualMarks = virtualMarks + VirtualMark(
                                        id = nextVirtualId++,
                                        value = value,
                                        weight = selectedWeight
                                    )
                                },
                                shape = RoundedCornerShape(18.dp),
                                color = bg,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (selectedWeight > 1.0) {
                                            "$value${formatWeightSuperscript(selectedWeight)}"
                                        } else {
                                            value.toString()
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = virtualMarks.isNotEmpty(),
                        enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) +
                            fadeIn(spring(dampingRatio = 1.0f, stiffness = 1600f)),
                        exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = 700f)) +
                            fadeOut(spring(dampingRatio = 1.0f, stiffness = 1600f))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    virtualMarks.forEach { vm ->
                                        val (bg, fg) = gradeColors(vm.value, isDark)
                                        Surface(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                virtualMarks = virtualMarks.filterNot { it.id == vm.id }
                                            },
                                            shape = PillShape,
                                            color = bg
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = if (vm.weight > 1.0) {
                                                        "${vm.value}${formatWeightSuperscript(vm.weight)}"
                                                    } else {
                                                        vm.value.toString()
                                                    },
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = fg
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Удалить",
                                                    tint = fg.copy(alpha = 0.72f),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                TextButton(onClick = { virtualMarks = emptyList() }) {
                                    Text("Очистить")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Goals & Margin (segmented M3 list, 2dp gap)
            val totalGoalRows = compactGoals.size + if (simResult.safetyMargin != null) 1 else 0
            if (totalGoalRows > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "До оценки",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        var rowIdx = 0
                        compactGoals.forEach { hint ->
                            GoalSuggestionRow(
                                hint = hint,
                                shape = expressiveSheetSegmentShape(rowIdx++, totalGoalRows),
                                isDark = isDark,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    val added = mutableListOf<VirtualMark>()
                                    repeat(hint.fivesCount) {
                                        added.add(VirtualMark(id = nextVirtualId++, value = 5, weight = hint.weight))
                                    }
                                    repeat(hint.foursCount) {
                                        added.add(VirtualMark(id = nextVirtualId++, value = 4, weight = hint.weight))
                                    }
                                    virtualMarks = virtualMarks + added
                                }
                            )
                        }
                        simResult.safetyMargin?.let { margin ->
                            SafetyMarginRow(
                                margin = margin,
                                shape = expressiveSheetSegmentShape(rowIdx, totalGoalRows)
                            )
                        }
                    }
                }
            }

            // 4. Existing Marks (compact, tappable)
            if (existingMarks.isNotEmpty()) {
                val marksCardShape = RoundedCornerShape(22.dp)
                Surface(
                    shape = marksCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .cardBackdropBlur(marksCardShape)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Оценки · ${existingMarks.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val pointSummary = buildString {
                                if (simResult.activePointsCount > 0) append("Точек: ${simResult.activePointsCount}")
                                if (simResult.expiredPointsCount > 0) {
                                    if (isNotEmpty()) append(" · ")
                                    append("Просрочено: ${simResult.expiredPointsCount}")
                                }
                            }
                            if (pointSummary.isNotEmpty()) {
                                Text(
                                    text = pointSummary,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            existingMarks.forEach { item ->
                                ExistingSimMarkTile(
                                    item = item,
                                    isDark = isDark,
                                    onClick = { editingExistingMark = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingExistingMark?.let { target ->
        ExistingMarkEditDialog(
            item = target,
            onDismiss = { editingExistingMark = null },
            onSelectOverride = { newVal ->
                existingMarks = existingMarks.map {
                    if (it.index == target.index) it.copy(overrideValue = newVal, isExcluded = false) else it
                }
                editingExistingMark = null
            },
            onToggleExclude = {
                existingMarks = existingMarks.map {
                    if (it.index == target.index) it.copy(isExcluded = !it.isExcluded, overrideValue = null) else it
                }
                editingExistingMark = null
            },
            onRestore = {
                existingMarks = existingMarks.map {
                    if (it.index == target.index) it.copy(overrideValue = null, isExcluded = false) else it
                }
                editingExistingMark = null
            }
        )
    }
}

@Composable
private fun CalculatorHeroCard(
    simResult: SimulationResult,
    limits: RoundingLimits,
    isDark: Boolean
) {
    val animatedAvg by animateFloatAsState(
        targetValue = simResult.simAverage.toFloat(),
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 520f),
        label = "simAvg"
    )
    val finalMark = simResult.simFinalMark
    val (gradeBg, gradeFg) = if (finalMark in 2..5) {
        gradeColors(finalMark, isDark)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
    }
    val animGradeBg by animateColorAsState(
        targetValue = gradeBg,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
        label = "gradeBg"
    )
    val animGradeFg by animateColorAsState(
        targetValue = gradeFg,
        animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
        label = "gradeFg"
    )

    val heroShape = RoundedCornerShape(28.dp)
    Surface(
        shape = heroShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(heroShape)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (simResult.simAverage > 0.0) formatScore(animatedAvg.toDouble()) else "—",
                            fontSize = 48.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (abs(simResult.delta) >= 0.005) {
                            val isPositive = simResult.delta > 0
                            val deltaColor = if (isPositive) {
                                if (isDark) Color(0xFF81C784) else Color(0xFF2E7D32)
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                            Surface(
                                shape = PillShape,
                                color = deltaColor.copy(alpha = 0.16f),
                                modifier = Modifier.padding(bottom = 8.dp)
                            ) {
                                Text(
                                    text = (if (isPositive) "+" else "") + formatScore(simResult.delta),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = deltaColor
                                )
                            }
                        }
                    }

                    if (abs(simResult.delta) >= 0.005 && simResult.baseAverage > 0.0) {
                        Text(
                            text = "было ${formatScore(simResult.baseAverage)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = animGradeBg,
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (finalMark in 2..5) finalMark.toString() else "—",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                            color = animGradeFg
                        )
                    }
                }
            }

            ThresholdLinearBar(
                average = animatedAvg.toDouble(),
                limits = limits,
                barColor = animGradeFg,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
    }
}

@Composable
private fun ThresholdLinearBar(
    average: Double,
    limits: RoundingLimits,
    barColor: Color,
    trackColor: Color
) {
    val tickColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val thresholds = listOf(limits.three, limits.four, limits.five)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val h = size.height
            val r = CornerRadius(h / 2f, h / 2f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset.Zero,
                size = Size(size.width, h),
                cornerRadius = r
            )

            val norm = ((average - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat()
            if (norm > 0.005f) {
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset.Zero,
                    size = Size((size.width * norm).coerceAtLeast(h), h),
                    cornerRadius = r
                )
            }

            val cutW = 2.5.dp.toPx()
            thresholds.forEach { t ->
                val tx = (((t - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat()) * size.width
                drawRect(
                    color = tickColor,
                    topLeft = Offset(tx - cutW / 2f, 0f),
                    size = Size(cutW, h)
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val totalW = maxWidth
            val labelW = 36.dp
            thresholds.forEach { t ->
                val frac = ((t - 2.0) / 3.0).coerceIn(0.0, 1.0).toFloat()
                val x = (totalW * frac - labelW / 2f).coerceIn(0.dp, (totalW - labelW).coerceAtLeast(0.dp))
                Text(
                    text = formatScore(t),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.offset(x = x)
                )
            }
        }
    }
}

@Composable
private fun WeightConnectedRow(
    weights: List<Double>,
    selectedWeight: Double,
    onSelect: (Double) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        weights.forEachIndexed { index, w ->
            val isSelected = w == selectedWeight
            val isFirst = index == 0
            val isLast = index == weights.lastIndex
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
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
                label = "weightBg"
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 1600f),
                label = "weightFg"
            )

            Surface(
                onClick = { onSelect(w) },
                shape = shape,
                color = bgColor,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "×${w.toInt()}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = fgColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun GoalSuggestionRow(
    hint: MarkCombinationHint,
    shape: Shape,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val (bg, fg) = gradeColors(hint.targetGrade, isDark)
    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = bg,
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = hint.targetGrade.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = fg
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatHintText(hint),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "станет ${formatScore(hint.resultingAverage)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = PillShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Добавить",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun SafetyMarginRow(
    margin: SafetyMargin,
    shape: Shape
) {
    val twos = if (margin.safeTwosX1 == Int.MAX_VALUE) "∞" else "${margin.safeTwosX1}"
    val threes = if (margin.safeThreesX1 == Int.MAX_VALUE) "∞" else "${margin.safeThreesX1}"
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .cardBackdropBlur(shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Запас для «${margin.currentGrade}» (×1)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "двоек: $twos · троек: $threes",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ExistingSimMarkTile(
    item: SimulatedExistingMark,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val displayText = when {
        item.isExcluded -> item.original.rawValue.ifBlank { item.original.effectiveValue.toString() }
        item.overrideValue != null -> "${item.overrideValue}"
        item.isPointLike && item.original.isPointExpired -> "2"
        item.isPointLike -> "•"
        else -> item.original.rawValue.ifBlank { item.original.value.toString() }
    }

    val (bg, fg) = when {
        item.isExcluded -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurfaceVariant
        item.overrideValue != null -> gradeColors(item.overrideValue, isDark)
        item.isPointLike && item.original.isPointExpired -> gradeColors(2, isDark)
        item.isPointLike -> {
            val amberBg = if (isDark) Color(0xFF4E342E) else Color(0xFFFFF3E0)
            val amberFg = if (isDark) Color(0xFFFFB74D) else Color(0xFFE65100)
            amberBg to amberFg
        }
        item.original.value in 2..5 -> gradeColors(item.original.value, isDark)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
    }

    val border = when {
        item.overrideValue != null -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        item.isPointLike && !item.isExcluded -> BorderStroke(1.dp, fg.copy(alpha = 0.5f))
        else -> null
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = border,
        modifier = Modifier
            .size(width = 44.dp, height = 42.dp)
            .alpha(if (item.isExcluded) 0.42f else 1f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = if (item.original.weight > 1.0) {
                    "$displayText${formatWeightSuperscript(item.original.weight)}"
                } else {
                    displayText
                },
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                textDecoration = if (item.isExcluded) TextDecoration.LineThrough else null
            )
            if (item.overrideValue != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(6.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun ExistingMarkEditDialog(
    item: SimulatedExistingMark,
    onDismiss: () -> Unit,
    onSelectOverride: (Int) -> Unit,
    onToggleExclude: () -> Unit,
    onRestore: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val title = when {
        item.isPointLike && item.original.isPointExpired -> "Просроченная точка ×${item.original.weight.toInt()}"
        item.isPointLike -> "Точка ×${item.original.weight.toInt()}"
        else -> "Оценка ${item.original.rawValue} ×${item.original.weight.toInt()}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5, 4, 3, 2).forEach { v ->
                        val (bg, fg) = gradeColors(v, isDark)
                        Surface(
                            onClick = { onSelectOverride(v) },
                            shape = RoundedCornerShape(14.dp),
                            color = bg,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(v.toString(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = fg)
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = onToggleExclude,
                    shape = PillShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (item.isExcluded) "Вернуть" else "Исключить")
                }
                if (item.isModified) {
                    TextButton(
                        onClick = onRestore,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Сбросить")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Закрыть") }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
    )
}

private fun buildCompactGoalRows(
    goalHints: Map<Int, List<MarkCombinationHint>>,
    selectedWeight: Double
): List<MarkCombinationHint> = buildList {
    for (grade in listOf(5, 4, 3)) {
        val list = goalHints[grade].orEmpty()
        if (list.isEmpty()) continue
        val preferred = list.firstOrNull { abs(it.weight - selectedWeight) < 0.01 && it.fivesCount > 0 }
            ?: list.firstOrNull { it.weight == 1.0 && it.fivesCount > 0 }
            ?: list.first()
        add(preferred)
        val altFours = list.firstOrNull { it.foursCount > 0 && it.fivesCount == 0 && it != preferred }
        if (altFours != null && altFours.foursCount <= 8) {
            add(altFours)
        }
    }
}

private fun formatHintText(hint: MarkCombinationHint): String {
    val weightSuffix = if (hint.weight > 1.0) " ×${hint.weight.toInt()}" else ""
    return when {
        hint.fivesCount > 0 && hint.foursCount == 0 ->
            "${hint.fivesCount} ${pluralRu(hint.fivesCount, "пятёрка", "пятёрки", "пятёрок")}$weightSuffix"
        hint.foursCount > 0 && hint.fivesCount == 0 ->
            "${hint.foursCount} ${pluralRu(hint.foursCount, "четвёрка", "четвёрки", "четвёрок")}$weightSuffix"
        else ->
            "${hint.fivesCount}×5 + ${hint.foursCount}×4$weightSuffix"
    }
}

private fun pluralRu(n: Int, one: String, few: String, many: String): String {
    val mod100 = n % 100
    val mod10 = n % 10
    return when {
        mod100 in 11..14 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

private fun gradeColors(value: Int, isDark: Boolean): Pair<Color, Color> = when (value) {
    5 -> if (isDark) Color(0xFF1B3B22) to Color(0xFF81C784) else Color(0xFFE8F5E9) to Color(0xFF2E7D32)
    4 -> if (isDark) Color(0xFF1A3248) to Color(0xFF64B5F6) else Color(0xFFE3F2FD) to Color(0xFF1565C0)
    3 -> if (isDark) Color(0xFF423015) to Color(0xFFFFB74D) else Color(0xFFFFF8E1) to Color(0xFFEF6C00)
    else -> if (isDark) Color(0xFF4A1E21) to Color(0xFFE57373) else Color(0xFFFFEBEE) to Color(0xFFC62828)
}

private fun formatScore(value: Double): String = String.format(Locale.US, "%.2f", value)

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun MarkCalculatorPreviewLight() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        MarkCalculatorContent(
            subject = SubjectSummary(
                subject = "Алгебра",
                averageMark = 4.25,
                marks = listOf(
                    MarkItem(id = "1", value = 5, rawValue = "5", weight = 1.0),
                    MarkItem(id = "2", value = 4, rawValue = "4", weight = 2.0),
                    MarkItem(id = "3", value = 0, rawValue = ".", isPoint = true, pointDate = "2099-01-01", weight = 2.0),
                    MarkItem(id = "4", value = 4, rawValue = "4", weight = 1.0)
                )
            ),
            roundingLimits = RoundingLimits(three = 2.60, four = 3.60, five = 4.50, isFromServer = true)
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915)
@Composable
private fun MarkCalculatorPreviewDark() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        MarkCalculatorContent(
            subject = SubjectSummary(
                subject = "Физика",
                averageMark = 3.50,
                marks = listOf(
                    MarkItem(id = "1", value = 3, rawValue = "3", weight = 1.0),
                    MarkItem(id = "2", value = 4, rawValue = "4", weight = 1.0),
                    MarkItem(id = "3", value = 0, rawValue = ".", isPoint = true, pointDate = "2020-01-01", weight = 1.0)
                )
            ),
            roundingLimits = RoundingLimits(three = 2.60, four = 3.60, five = 4.50, isFromServer = false)
        )
    }
}
