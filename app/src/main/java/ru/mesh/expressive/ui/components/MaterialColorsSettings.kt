package ru.mesh.expressive.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.data.local.MaterialColorScope
import ru.mesh.expressive.ui.screens.SettingsToggleRow
import ru.mesh.expressive.ui.theme.rememberMaterialColorPalette
import ru.mesh.expressive.ui.viewmodel.MeshMainViewModel
import kotlin.math.roundToInt

/**
 * Настройки Material Colors во вкладке «Вид».
 */
@Composable
fun MaterialColorsSettingsContent(viewModel: MeshMainViewModel) {
    val config by viewModel.materialColors.collectAsState()
    val palette = rememberMaterialColorPalette()
    var editingGrade by remember { mutableStateOf<Int?>(null) }
    var editingAverage by remember { mutableStateOf<Int?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsToggleRow(
            icon = Icons.Rounded.Palette,
            title = "Material Colors",
            subtitle = "Цвета оценок и среднего балла на основе акцента темы",
            isChecked = config.enabled,
            accentIcon = true,
            onCheckedChange = { viewModel.setMaterialColorsEnabled(it) }
        )

        AnimatedVisibility(
            visible = config.enabled,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Text(
                    text = "Где применять",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )

                MaterialScopeRow(
                    title = "Средний балл на главной",
                    subtitle = "Виджет «Ср. балл» на дашборде",
                    checked = MaterialColorScope.AVERAGE_WIDGET in config.scopes,
                    onCheckedChange = {
                        viewModel.setMaterialColorScope(MaterialColorScope.AVERAGE_WIDGET, it)
                    }
                )
                MaterialScopeRow(
                    title = "Средний балл в оценках",
                    subtitle = "Средние баллы предметов и заголовок вкладки",
                    checked = MaterialColorScope.AVERAGE_TAB in config.scopes,
                    onCheckedChange = {
                        viewModel.setMaterialColorScope(MaterialColorScope.AVERAGE_TAB, it)
                    }
                )
                MaterialScopeRow(
                    title = "Оценки",
                    subtitle = "Плашки оценок 2–5 в дневнике и на главной",
                    checked = MaterialColorScope.GRADES in config.scopes,
                    onCheckedChange = {
                        viewModel.setMaterialColorScope(MaterialColorScope.GRADES, it)
                    }
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                SettingsToggleRow(
                    icon = Icons.Rounded.Tune,
                    title = "Свои цвета",
                    subtitle = "Выбрать свои цвета оценок и среднего балла",
                    isChecked = config.customEnabled,
                    onCheckedChange = { viewModel.setMaterialColorsCustomEnabled(it) }
                )

                if (!config.customEnabled) {
                    Text(
                        text = "Авто: оценки 5/4/3/2 и средний балл 5.00/4.00/3.00/2.00 → оттенки акцента темы.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = config.customEnabled,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Оценки",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Нажмите на цвет, чтобы выбрать свой",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(5, 4, 3, 2).forEach { grade ->
                                ColorSwatchCell(
                                    label = grade.toString(),
                                    background = palette.gradeContainer(grade),
                                    foreground = palette.gradeContent(grade),
                                    isCustom = config.gradeColors.containsKey(grade),
                                    onClick = { editingGrade = grade },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Средний балл",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Нажмите на цвет, чтобы выбрать свой",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            listOf(5, 4, 3, 2).forEach { point ->
                                val avg = point.toDouble()
                                ColorSwatchCell(
                                    label = String.format(java.util.Locale.US, "%.2f", avg),
                                    background = palette.averageContainer(avg),
                                    foreground = palette.averageContent(avg),
                                    isCustom = config.averageColors.containsKey(point),
                                    onClick = { editingAverage = point },
                                    modifier = Modifier.weight(1f),
                                    compactLabel = true
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingGrade?.let { grade ->
        GradeColorPickerDialog(
            grade = grade,
            initialColor = palette.gradeContainer(grade),
            isCustom = config.gradeColors.containsKey(grade),
            onDismiss = { editingGrade = null },
            onReset = {
                viewModel.resetMaterialGradeColor(grade)
                editingGrade = null
            },
            onConfirm = { color ->
                viewModel.setMaterialGradeColor(grade, color.toArgb())
                editingGrade = null
            }
        )
    }

    editingAverage?.let { point ->
        val avg = point.toDouble()
        GradeColorPickerDialog(
            grade = point,
            title = "Цвет среднего балла ${String.format(java.util.Locale.US, "%.2f", avg)}",
            initialColor = palette.averageContainer(avg),
            isCustom = config.averageColors.containsKey(point),
            onDismiss = { editingAverage = null },
            onReset = {
                viewModel.resetMaterialAverageColor(point)
                editingAverage = null
            },
            onConfirm = { color ->
                viewModel.setMaterialAverageColor(point, color.toArgb())
                editingAverage = null
            }
        )
    }
}

@Composable
private fun ColorSwatchCell(
    label: String,
    background: Color,
    foreground: Color,
    isCustom: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compactLabel: Boolean = false
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(14.dp),
            color = background,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = label,
                    style = if (compactLabel) {
                        MaterialTheme.typography.titleMedium
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.Bold,
                    color = foreground
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isCustom) "свой" else "авто",
            style = MaterialTheme.typography.labelSmall,
            color = if (isCustom) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun MaterialScopeRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .defaultMinSize(minHeight = 44.dp)
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Checkbox(
            checked = checked,
            onCheckedChange = { onCheckedChange(it) }
        )
    }
}


