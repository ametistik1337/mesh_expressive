package ru.mesh.expressive.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.util.Locale

private fun Modifier.pickerInput(
    size: IntSize,
    onPosition: (Offset) -> Unit
): Modifier = pointerInput(size) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (size.width > 0 && size.height > 0) onPosition(down.position)
        down.consume()
        drag(down.id) { change ->
            if (size.width > 0 && size.height > 0) onPosition(change.position)
            change.consume()
        }
    }
}

/**
 * Небольшой HSV-пикер для ручного выбора цвета плашки оценки.
 * Позволяет задать именно цвет, а не процент яркости.
 */
@Composable
fun GradeColorPickerDialog(
    grade: Int,
    title: String = "Цвет оценки $grade",
    initialColor: Color,
    isCustom: Boolean,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onConfirm: (Color) -> Unit
) {
    val initialHsv = remember(initialColor) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
    }
    var hue by remember(initialColor) { mutableStateOf(initialHsv[0]) }
    var saturation by remember(initialColor) { mutableStateOf(initialHsv[1]) }
    var value by remember(initialColor) { mutableStateOf(initialHsv[2]) }

    val pickedColor = Color(
        android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value))
    )
    val hex = String.format(Locale.US, "#%06X", pickedColor.toArgb() and 0xFFFFFF)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.98f),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(pickedColor)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Выбранный цвет",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = hex,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                val hueOnly = Color(
                    android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f))
                )
                var svSize by remember { mutableStateOf(IntSize.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .onSizeChanged { svSize = it }
                        .pickerInput(svSize) { position ->
                            if (svSize.width > 0 && svSize.height > 0) {
                                saturation = (position.x / svSize.width).coerceIn(0f, 1f)
                                value = 1f - (position.y / svSize.height).coerceIn(0f, 1f)
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(Color.White, hueOnly)
                            )
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black)
                            )
                        )
                        val center = Offset(
                            x = saturation * size.width,
                            y = (1f - value) * size.height
                        )
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.45f),
                            radius = 9.dp.toPx(),
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 7.dp.toPx(),
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                Text(
                    text = "Оттенок",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                var hueSize by remember { mutableStateOf(IntSize.Zero) }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                (0..6).map { index ->
                                    Color(
                                        android.graphics.Color.HSVToColor(
                                            floatArrayOf(index * 60f, 1f, 1f)
                                        )
                                    )
                                }
                            )
                        )
                        .onSizeChanged { hueSize = it }
                        .pickerInput(hueSize) { position ->
                            if (hueSize.width > 0) {
                                hue = (position.x / hueSize.width).coerceIn(0f, 1f) * 360f
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val x = (hue / 360f) * size.width
                        val center = Offset(x, size.height / 2f)
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.35f),
                            radius = 10.dp.toPx(),
                            center = center,
                            style = Stroke(width = 4.dp.toPx())
                        )
                        drawCircle(
                            color = Color.White,
                            radius = 8.dp.toPx(),
                            center = center,
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
                }

                if (isCustom) {
                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Сбросить к авто")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickedColor) }) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
