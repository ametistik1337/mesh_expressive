package ru.mesh.expressive.ui.widgets

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive Compose Previews showcasing all 7 widgets (including M3 Carousel) across S, M, L, XL sizes
 * over an Earth-from-space backdrop to highlight widget borders, concentric corners, and typography.
 */

private fun segmentedShape(
    index: Int,
    count: Int,
    outerCorner: Dp = 12.dp,
    innerCorner: Dp = 4.dp
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outerCorner)
    index == 0 -> RoundedCornerShape(topStart = outerCorner, topEnd = outerCorner, bottomStart = innerCorner, bottomEnd = innerCorner)
    index == count - 1 -> RoundedCornerShape(topStart = innerCorner, topEnd = innerCorner, bottomStart = outerCorner, bottomEnd = outerCorner)
    else -> RoundedCornerShape(innerCorner)
}

@Composable
private fun EarthFromSpaceWallpaper(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF02040C),
                    Color(0xFF061024),
                    Color(0xFF091B3A),
                    Color(0xFF030816)
                )
            )
        )

        var seed = 42197L
        for (i in 0 until 240) {
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            val sx = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f * w
            seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
            val sy = ((seed ushr 16) and 0xFFFF).toFloat() / 65535f * h
            val r = if (i % 7 == 0) 2.2f else if (i % 3 == 0) 1.5f else 1.0f
            val alpha = if (i % 5 == 0) 0.88f else 0.45f
            drawCircle(
                color = if (i % 11 == 0) Color(0xFFB3E5FC).copy(alpha = alpha) else Color.White.copy(alpha = alpha),
                radius = r,
                center = Offset(sx, sy)
            )
        }

        val earthRadius = w * 1.45f
        val earthCenter = Offset(w * 0.92f, h * 0.58f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF4FC3F7).copy(alpha = 0.65f),
                    Color(0xFF29B6F6).copy(alpha = 0.28f),
                    Color(0xFF0288D1).copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = earthCenter,
                radius = earthRadius * 1.08f
            ),
            radius = earthRadius * 1.08f,
            center = earthCenter
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1E88E5),
                    Color(0xFF1565C0),
                    Color(0xFF0D47A1),
                    Color(0xFF071D49)
                ),
                center = Offset(earthCenter.x - earthRadius * 0.35f, earthCenter.y - earthRadius * 0.35f),
                radius = earthRadius * 1.1f
            ),
            radius = earthRadius,
            center = earthCenter
        )

        drawOval(
            color = Color(0xFF2E7D32).copy(alpha = 0.55f),
            topLeft = Offset(w * 0.14f, h * 0.24f),
            size = Size(w * 0.52f, h * 0.24f)
        )
        drawOval(
            color = Color(0xFF8D6E63).copy(alpha = 0.42f),
            topLeft = Offset(w * 0.32f, h * 0.31f),
            size = Size(w * 0.38f, h * 0.13f)
        )
        drawOval(
            color = Color(0xFF2E7D32).copy(alpha = 0.55f),
            topLeft = Offset(w * 0.45f, h * 0.53f),
            size = Size(w * 0.46f, h * 0.26f)
        )

        val cloudPaint = Color.White.copy(alpha = 0.22f)
        for (band in 0..5) {
            val yOff = h * (0.18f + band * 0.12f)
            val path = Path().apply {
                moveTo(w * 0.05f, yOff)
                cubicTo(
                    w * 0.35f, yOff - 55f,
                    w * 0.65f, yOff + 65f,
                    w * 0.98f, yOff - 20f
                )
            }
            drawPath(
                path = path,
                color = cloudPaint,
                style = Stroke(width = 26f - band * 2f, cap = StrokeCap.Round)
            )
        }

        drawCircle(
            color = Color(0xFF81D4FA).copy(alpha = 0.55f),
            radius = earthRadius,
            center = earthCenter,
            style = Stroke(width = 6f)
        )
    }
}

@Composable
private fun WidgetPreviewShell(
    width: Dp,
    height: Dp,
    cornerRadius: Dp = WidgetTokens.OuterRadius,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    padding: Dp = WidgetTokens.OuterPadding,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.size(width, height),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            content()
        }
    }
}

@Composable
private fun PreviewHeader(
    title: String,
    subtitle: String? = null,
    badge: String? = null,
    badgeBg: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeFg: Color = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(99.dp))
                    .background(badgeBg)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badge,
                    color = badgeFg,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.sp
                )
            }
        }
    }
}

@Composable
private fun PreviewMarkPill(
    text: String,
    value: Int,
    isDark: Boolean,
    size: Dp = 24.dp,
    cornerRadius: Dp = 7.dp
) {
    val (bg, fg) = WidgetThemeResolver.scoreColors(value, isDark)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PreviewSectionLabel(text: String) {
    Box(
        modifier = Modifier
            .padding(top = 10.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(Color.Black.copy(alpha = 0.52f))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun SchedulePreviewGroup(snapshot: WidgetSnapshot, scheme: ColorScheme, isDark: Boolean) {
    val st = snapshot.schedule
    val current = st.currentLesson ?: st.nextLesson

    PreviewSectionLabel("1. Расписание уроков (S / M / L / XL)")

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // S: Background itself serves as live progressbar
        val bgBmp = remember(scheme, st.progress) {
            WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                widthPx = 560,
                heightPx = 168,
                cornerRadiusPx = 48f,
                progress = st.progress,
                trackColor = scheme.surfaceContainerLow,
                fillColor = scheme.primaryContainer,
                outlineColor = scheme.outline,
                wavyEdge = true
            ).asImageBitmap()
        }
        Box(
            modifier = Modifier
                .size(164.dp, 62.dp)
                .clip(RoundedCornerShape(WidgetTokens.CompactRadius))
        ) {
            Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = current?.subject ?: "Физика",
                    color = scheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "${st.minutesLeft} мин до ${current?.endTime ?: "10:10"} · к. ${current?.room ?: "212"}",
                    color = scheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }

        // M
        WidgetPreviewShell(width = 186.dp, height = 124.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader(title = "Расписание", badge = "${st.minutesLeft} мин")
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(WidgetTokens.InnerRadius))
                        .background(scheme.primaryContainer)
                        .padding(9.dp)
                ) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(current?.subject ?: "Физика", color = scheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("${current?.startTime}–${current?.endTime} · к. ${current?.room}", color = scheme.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 10.sp)
                        }
                        val waveBmp = remember(scheme, st.progress) {
                            WidgetBackgroundRenderer.renderWavyProgressBitmap(
                                widthPx = 340,
                                heightPx = 18,
                                progress = st.progress,
                                trackColor = scheme.onPrimaryContainer.copy(alpha = 0.18f),
                                indicatorColor = scheme.primary
                            ).asImageBitmap()
                        }
                        Image(bitmap = waveBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxWidth().height(9.dp))
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // L (M3 Segmented List on right, concentric 12dp inner corners)
    WidgetPreviewShell(width = 360.dp, height = 140.dp) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val bgBmp = remember(scheme, st.progress) {
                WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                    widthPx = 320,
                    heightPx = 220,
                    cornerRadiusPx = 36f,
                    progress = st.progress,
                    trackColor = scheme.surfaceContainerHigh,
                    fillColor = scheme.primaryContainer,
                    outlineColor = scheme.outline,
                    wavyEdge = true
                ).asImageBitmap()
            }
            Box(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))) {
                Image(bitmap = bgBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                Column(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("Сейчас", color = scheme.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp)
                    Column {
                        Text(current?.subject ?: "Физика", color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp)
                        Text("${current?.startTime}–${current?.endTime} · к. ${current?.room}", color = scheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp)
                    }
                    Text(st.phaseLabel, color = scheme.onSurfaceVariant, fontSize = 9.5.sp, lineHeight = 11.sp, maxLines = 1)
                }
            }
            val rightLessons = st.lessonsList.drop(2).take(3)
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                rightLessons.forEachIndexed { idx, l ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(segmentedShape(idx, rightLessons.size, outerCorner = 12.dp, innerCorner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${l.lessonNumber}.", color = scheme.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(6.dp))
                        Text(l.subject, color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(4.dp))
                        Text(l.startTime, color = scheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // XL (Exact 3 complete M3 Two-Line List rows, 60dp+ each with comfortable vertical breathing room)
    val xlLessons = st.lessonsList.take(3)
    WidgetPreviewShell(width = 360.dp, height = 248.dp) {
        Column(modifier = Modifier.fillMaxSize()) {
            PreviewHeader(title = "Расписание уроков", subtitle = st.phaseLabel, badge = "5 ур.")
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                xlLessons.forEachIndexed { idx, l ->
                    val isCurrent = st.currentLesson?.id == l.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(segmentedShape(idx, xlLessons.size, outerCorner = 12.dp, innerCorner = 4.dp))
                            .background(if (isCurrent) scheme.primaryContainer else scheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${l.lessonNumber}", color = if (isCurrent) scheme.onPrimaryContainer else scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(l.subject, color = if (isCurrent) scheme.onPrimaryContainer else scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp, maxLines = 1)
                            Text("${l.startTime}–${l.endTime} · к. ${l.room}", color = if (isCurrent) scheme.onPrimaryContainer.copy(alpha = 0.8f) else scheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
                        }
                        if (l.mark != null) {
                            PreviewMarkPill(text = l.rawMark ?: "5", value = l.mark, isDark = isDark, size = 24.dp, cornerRadius = 7.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MarksAndHomeworkPreviewGroup(snapshot: WidgetSnapshot, scheme: ColorScheme, isDark: Boolean) {
    val (gpaBg, gpaFg) = WidgetThemeResolver.gpaColors(snapshot.gpa, isDark, snapshot.fiveColorThreshold)
    val gpaStr = String.format(Locale.US, "%.2f", snapshot.gpa)

    PreviewSectionLabel("2. Оценки и GPA (S / M / L / XL)")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Marks S
        WidgetPreviewShell(width = 164.dp, height = 62.dp, padding = 10.dp, cornerRadius = WidgetTokens.CompactRadius) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(gpaBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(gpaStr, color = gpaFg, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("Средний балл", color = scheme.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("${snapshot.activePeriodTitle} · ${snapshot.subjects.size} предм.", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                }
            }
        }

        // Marks M (Fixed per M3 guidelines: full subject names in M3 segmented rows, crisp pill badge)
        WidgetPreviewShell(width = 186.dp, height = 124.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader(title = "Оценки", badge = gpaStr, badgeBg = gpaBg, badgeFg = gpaFg)
                Spacer(Modifier.height(8.dp))
                val mMarks = snapshot.recentMarks.take(2)
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    mMarks.forEachIndexed { idx, m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(segmentedShape(idx, mMarks.size, outerCorner = 12.dp, innerCorner = 4.dp))
                                .background(scheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PreviewMarkPill(m.rawValue, m.value, isDark, size = 22.dp, cornerRadius = 6.dp)
                            Spacer(Modifier.width(7.dp))
                            Text(m.subject, color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("x${m.weight}", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Marks L (Fixed M3 segmented rows + concentric corners)
    WidgetPreviewShell(width = 360.dp, height = 122.dp) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                modifier = Modifier
                    .width(104.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .background(gpaBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(snapshot.activePeriodTitle, color = gpaFg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(gpaStr, color = gpaFg, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("${snapshot.subjects.size} предм.", color = gpaFg.copy(alpha = 0.85f), fontSize = 10.sp)
            }
            val lSubj = snapshot.subjects.take(3)
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                lSubj.forEachIndexed { idx, subj ->
                    val avg = subj.averageMark
                    val (sBg, sFg) = WidgetThemeResolver.gpaColors(avg, isDark, snapshot.fiveColorThreshold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(segmentedShape(idx, lSubj.size, outerCorner = 12.dp, innerCorner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(subj.subject, color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f), maxLines = 1)
                        Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(sBg).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text(String.format(Locale.US, "%.2f", avg), color = sFg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Marks XL (Exact 3 complete rows without bottom stub)
    val xlSubjects = snapshot.subjects.take(3)
    WidgetPreviewShell(width = 360.dp, height = 200.dp) {
        Column(modifier = Modifier.fillMaxSize()) {
            PreviewHeader(title = "Успеваемость", subtitle = snapshot.activePeriodTitle, badge = "GPA $gpaStr", badgeBg = gpaBg, badgeFg = gpaFg)
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                xlSubjects.forEachIndexed { idx, subj ->
                    val avg = subj.averageMark
                    val (sBg, sFg) = WidgetThemeResolver.gpaColors(avg, isDark, snapshot.fiveColorThreshold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(segmentedShape(idx, xlSubjects.size, outerCorner = 12.dp, innerCorner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(subj.subject, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box(modifier = Modifier.clip(RoundedCornerShape(7.dp)).background(sBg).padding(horizontal = 8.dp, vertical = 3.dp)) {
                            Text(String.format(Locale.US, "%.2f", avg), color = sFg, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    PreviewSectionLabel("3. Домашние задания (S / M)")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // HW S
        WidgetPreviewShell(width = 164.dp, height = 62.dp, padding = 10.dp, cornerRadius = WidgetTokens.CompactRadius) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(scheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${snapshot.totalPendingHomeworkCount}", color = scheme.onTertiaryContainer, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("ДЗ ${snapshot.tomorrowDayTitle}", color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("ЦДЗ: ${snapshot.digitalTestCount} · Готово: ${snapshot.tomorrowDoneCount}/${snapshot.tomorrowAllHomeworks.size}", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                }
            }
        }
        // HW M (Segmented 2 rows)
        WidgetPreviewShell(width = 186.dp, height = 116.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                PreviewHeader(title = "Домашка", badge = "${snapshot.totalPendingHomeworkCount}")
                Spacer(Modifier.height(6.dp))
                val hwItems = snapshot.pendingHomeworks.take(2)
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    hwItems.forEachIndexed { idx, hw ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(segmentedShape(idx, hwItems.size, outerCorner = 12.dp, innerCorner = 4.dp))
                                .background(scheme.surfaceContainerHigh)
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(hw.subject, color = scheme.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                            if (hw.hasDigitalTest) {
                                Text("ЦДЗ", color = scheme.tertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselPreviewGroup(snapshot: WidgetSnapshot, scheme: ColorScheme) {
    val slides = remember(snapshot) { buildCarouselSlides(snapshot) }
    val s0 = slides[0]
    val s1 = slides[1]
    val s2 = slides[2]

    PreviewSectionLabel("4. M3 Карусель всего (S / M / L / XL)")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Carousel S
        WidgetPreviewShell(
            width = 164.dp,
            height = 62.dp,
            padding = 10.dp,
            cornerRadius = WidgetTokens.CompactRadius,
            containerColor = scheme.primaryContainer
        ) {
            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${s0.badge} · ${s0.title}", color = scheme.onPrimaryContainer.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(s0.value, color = scheme.onPrimaryContainer, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Box(
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(14.dp)).background(scheme.onPrimaryContainer.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = scheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Carousel M (Multi-browse: Hero + Medium peek, crisp M3 vector chevrons)
        WidgetPreviewShell(width = 186.dp, height = 132.dp, padding = 10.dp) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Карусель", color = scheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Box(modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer).padding(9.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s0.badge, color = scheme.onPrimaryContainer.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp)
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(s0.value, color = scheme.onPrimaryContainer, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 15.sp, maxLines = 1)
                            Text(s0.title, color = scheme.onPrimaryContainer.copy(alpha = 0.85f), fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
                        }
                    }
                    Column(
                        modifier = Modifier.width(56.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainerHigh).padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(s1.badge, color = scheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(s1.value, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Carousel L (Hero + Medium + Small 44dp M3 pill)
    WidgetPreviewShell(width = 360.dp, height = 114.dp, padding = 10.dp) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(scheme.primaryContainer).padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s0.badge, color = scheme.onPrimaryContainer.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Column {
                    Text(s0.value, color = scheme.onPrimaryContainer, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(s0.subtitle, color = scheme.onPrimaryContainer.copy(alpha = 0.8f), fontSize = 10.sp, maxLines = 1)
                }
            }
            Column(
                modifier = Modifier.width(98.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainerHigh).padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(s1.badge, color = scheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Column {
                    Text(s1.value, color = scheme.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(s1.title, color = scheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
                }
            }
            Box(
                modifier = Modifier.width(44.dp).fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(scheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s2.value, color = scheme.onTertiaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = scheme.onTertiaryContainer.copy(alpha = 0.8f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Carousel XL
    WidgetPreviewShell(width = 360.dp, height = 206.dp) {
        Column(modifier = Modifier.fillMaxSize()) {
            PreviewHeader(title = "Карусель МЭШ", badge = "1 / ${slides.size}")
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth().height(86.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer).padding(10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(s0.badge, color = scheme.onPrimaryContainer.copy(alpha = 0.78f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Column {
                        Text(s0.value, color = scheme.onPrimaryContainer, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(s0.title, color = scheme.onPrimaryContainer.copy(alpha = 0.85f), fontSize = 10.sp)
                    }
                }
                Column(
                    modifier = Modifier.width(88.dp).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh).padding(9.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(s1.badge, color = scheme.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(s1.value, color = scheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier.width(44.dp).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(s2.value, color = scheme.onTertiaryContainer, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(s0.title, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
                Text(s0.subtitle, color = scheme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun RemainingWidgetsPreviewGroup(snapshot: WidgetSnapshot, scheme: ColorScheme, isDark: Boolean) {
    val st = snapshot.schedule
    val vac = snapshot.upcomingVacation

    PreviewSectionLabel("5. Таймер и каникулы (M) + 6. Сводка дня (M: Bento 2x2)")
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Countdown M
        WidgetPreviewShell(width = 164.dp, height = 122.dp, padding = 10.dp) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val ringBmp = remember(scheme, st.progress) {
                        WidgetBackgroundRenderer.renderCircularProgressBitmap(
                            sizePx = 96,
                            progress = st.progress,
                            trackColor = scheme.surfaceContainerHighest,
                            indicatorColor = scheme.primary
                        ).asImageBitmap()
                    }
                    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        Image(bitmap = ringBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                        Text("${st.minutesLeft}м", color = scheme.onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(7.dp))
                    Column {
                        Text(st.currentLesson?.subject ?: "Физика", color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("${st.minutesLeft} мин", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(scheme.secondaryContainer).padding(horizontal = 8.dp, vertical = 7.dp)
                ) {
                    Text("${vac?.title} · ${vac?.daysUntilStart ?: 0} дн.", color = scheme.onSecondaryContainer, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        // Dashboard M (Fixed M3 Bento 2x2: outer 14dp = 24 - 10, inner seams 6dp, gap 4dp)
        WidgetPreviewShell(width = 186.dp, height = 122.dp, padding = 10.dp) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 6.dp))
                            .background(scheme.primaryContainer)
                            .padding(horizontal = 9.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Урок", color = scheme.onPrimaryContainer.copy(alpha = 0.72f), fontSize = 9.sp, lineHeight = 10.sp)
                        Text(st.currentLesson?.subject ?: "Физика", color = scheme.onPrimaryContainer, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp, maxLines = 1)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 14.dp, bottomEnd = 6.dp, bottomStart = 6.dp))
                            .background(scheme.tertiaryContainer)
                            .padding(horizontal = 9.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("ДЗ", color = scheme.onTertiaryContainer.copy(alpha = 0.72f), fontSize = 9.sp, lineHeight = 10.sp)
                        Text("${snapshot.totalPendingHomeworkCount} ост.", color = scheme.onTertiaryContainer, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp, maxLines = 1)
                    }
                }
                Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomEnd = 6.dp, bottomStart = 14.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 9.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("GPA", color = scheme.onSurfaceVariant, fontSize = 9.sp, lineHeight = 10.sp)
                        Text(String.format(Locale.US, "%.2f", snapshot.gpa), color = scheme.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp, maxLines = 1)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomEnd = 14.dp, bottomStart = 6.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 9.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Питание", color = scheme.onSurfaceVariant, fontSize = 9.sp, lineHeight = 10.sp)
                        Text("${snapshot.mealsBalance?.clientBalanceRub?.toInt() ?: 0} ₽", color = scheme.onSurface, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp, maxLines = 1)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    PreviewSectionLabel("6. Сводка дня (XL) + 7. События и посещаемость (L)")
    // Events & Attendance L
    WidgetPreviewShell(width = 360.dp, height = 122.dp) {
        val pct = snapshot.attendance?.percentage?.roundToInt() ?: 94
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(
                modifier = Modifier.width(106.dp).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer).padding(10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val cookieBmp = remember(scheme) {
                        WidgetBackgroundRenderer.renderScallopedBadgeBitmap(sizePx = 72, fillColor = scheme.tertiary).asImageBitmap()
                    }
                    Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        Image(bitmap = cookieBmp, contentDescription = null, modifier = Modifier.fillMaxSize())
                        Text("#${snapshot.rating?.classRank ?: 4}", color = scheme.onTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("$pct%", color = scheme.onSecondaryContainer, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text("Класс: ${snapshot.rating?.classRank}/${snapshot.rating?.totalInClass}", color = scheme.onSecondaryContainer.copy(alpha = 0.85f), fontSize = 10.sp)
            }
            val evList = snapshot.eventsFeed.take(3)
            Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                evList.forEachIndexed { idx, ev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(segmentedShape(idx, evList.size, outerCorner = 12.dp, innerCorner = 4.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${ev.actionLabel}: ${ev.subjectName}", color = scheme.onSurface, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.width(4.dp))
                        Text(ev.formattedTime, color = scheme.onSurfaceVariant, fontSize = 10.sp)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(10.dp))

    // Dashboard XL
    WidgetPreviewShell(width = 360.dp, height = 212.dp) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewHeader(
                title = "${snapshot.studentName} · ${snapshot.className}",
                subtitle = "Обновлено в ${snapshot.updatedAtTime}",
                badge = "GPA ${String.format(Locale.US, "%.2f", snapshot.gpa)}"
            )
            val heroBmp = remember(scheme, st.progress) {
                WidgetBackgroundRenderer.renderProgressBackgroundBitmap(
                    widthPx = 560,
                    heightPx = 140,
                    cornerRadiusPx = 36f,
                    progress = st.progress,
                    trackColor = scheme.surfaceContainerHigh,
                    fillColor = scheme.primaryContainer,
                    outlineColor = scheme.outline,
                    wavyEdge = true
                ).asImageBitmap()
            }
            Box(modifier = Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(12.dp))) {
                Image(bitmap = heroBmp, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
                Row(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(st.currentLesson?.subject ?: "Физика", color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(st.phaseLabel, color = scheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    Text("к. ${st.currentLesson?.room ?: "212"}", color = scheme.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh).padding(9.dp)) {
                    Text("ДЗ (${snapshot.totalPendingHomeworkCount})", color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    snapshot.pendingHomeworks.take(2).forEach { hw ->
                        Text("• ${hw.subject}", color = scheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1)
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(scheme.surfaceContainerHigh).padding(9.dp)) {
                    Text("Оценки", color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        snapshot.recentMarks.take(3).forEach { m ->
                            PreviewMarkPill(m.rawValue, m.value, isDark, size = 24.dp, cornerRadius = 7.dp)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.campusCardName}: ${snapshot.mealsBalance?.clientBalanceRub?.toInt() ?: 0} ₽", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                }
            }
        }
    }
}

@Preview(
    name = "Widgets Gallery Light",
    showBackground = true,
    widthDp = 400,
    heightDp = 2480,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
fun WidgetsGalleryLightPreview() {
    val snapshot = remember { WidgetSnapshot.demo() }
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "MONOCHROME") {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize()) {
            EarthFromSpaceWallpaper(modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                SchedulePreviewGroup(snapshot = snapshot, scheme = scheme, isDark = false)
                MarksAndHomeworkPreviewGroup(snapshot = snapshot, scheme = scheme, isDark = false)
                CarouselPreviewGroup(snapshot = snapshot, scheme = scheme)
                RemainingWidgetsPreviewGroup(snapshot = snapshot, scheme = scheme, isDark = false)
            }
        }
    }
}

@Preview(
    name = "Widgets Gallery Dark",
    showBackground = true,
    widthDp = 400,
    heightDp = 2480,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
fun WidgetsGalleryDarkPreview() {
    val snapshot = remember { WidgetSnapshot.demo() }
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "INDIGO") {
        val scheme = MaterialTheme.colorScheme
        Box(modifier = Modifier.fillMaxSize()) {
            EarthFromSpaceWallpaper(modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                SchedulePreviewGroup(snapshot = snapshot, scheme = scheme, isDark = true)
                MarksAndHomeworkPreviewGroup(snapshot = snapshot, scheme = scheme, isDark = true)
                CarouselPreviewGroup(snapshot = snapshot, scheme = scheme)
                RemainingWidgetsPreviewGroup(snapshot = snapshot, scheme = scheme, isDark = true)
            }
        }
    }
}
