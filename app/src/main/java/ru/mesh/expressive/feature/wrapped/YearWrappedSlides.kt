package ru.mesh.expressive.feature.wrapped

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.mesh.expressive.ui.components.expressiveBounceClick
import ru.mesh.expressive.ui.theme.M3Cookie7Shape
import ru.mesh.expressive.ui.theme.PillShape
import java.text.NumberFormat
import java.util.Locale

const val WRAPPED_TOTAL_SLIDES = 20

fun wrappedSlideRole(index: Int): WrappedTonalRole = when (index) {
    0, 5, 13, 19 -> WrappedTonalRole.PRIMARY_HERO
    1, 6, 11, 18 -> WrappedTonalRole.TERTIARY_STORY
    2, 4, 8, 12, 16 -> WrappedTonalRole.SURFACE_EDITORIAL
    else -> WrappedTonalRole.SECONDARY_RHYTHM
}

fun wrappedSlideChapter(index: Int): String = when (index) {
    0 -> "ОТКРЫТИЕ"
    1 -> "ПЕРВЫЙ ШАГ"
    2, 3, 4 -> "ОЦЕНКИ"
    5, 6, 7, 8 -> "ПРЕДМЕТЫ"
    9, 10 -> "РИТМ ГОДА"
    11, 12 -> "РЕКОРДЫ"
    13, 14, 15 -> "ШКОЛА И ВРЕМЯ"
    16, 17 -> "ПОВСЕДНЕВНОСТЬ"
    18 -> "АРХЕТИП И КНИГА"
    else -> "ИТОГОВАЯ КАРТА"
}

fun wrappedSlideShowsSoftRings(index: Int): Boolean =
    index in setOf(0, 4, 13, 18)

private val RU_LOCALE: Locale = Locale.forLanguageTag("ru")
private val RU_INTEGER_FORMAT: ThreadLocal<NumberFormat> =
    ThreadLocal.withInitial { NumberFormat.getIntegerInstance(RU_LOCALE) }

private fun formatIntRu(n: Int): String =
    RU_INTEGER_FORMAT.get()?.format(n) ?: n.toString()

private fun formatTwoDecimals(value: Double): String {
    if (!value.isFinite()) return "0.00"
    val absValue = kotlin.math.abs(value)
    val scaledDouble = kotlin.math.floor(absValue * 100.0 + 0.5)
    val absScaled = if (!scaledDouble.isFinite() || scaledDouble >= Long.MAX_VALUE.toDouble()) {
        Long.MAX_VALUE
    } else {
        scaledDouble.toLong()
    }
    val negative = value < 0.0 && absScaled > 0L
    val whole = absScaled / 100L
    val frac = absScaled % 100L
    val sign = if (negative) "-" else ""
    return if (frac < 10L) "$sign$whole.0$frac" else "$sign$whole.$frac"
}

private fun formatGpa(v: Double): String =
    if (v > 0.0) formatTwoDecimals(v) else "—"

private fun ruPlural(count: Int, one: String, few: String, many: String): String {
    val mod100 = kotlin.math.abs(count) % 100
    val mod10 = mod100 % 10
    return when {
        mod100 in 11..19 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

private fun formatDaysLabel(totalMinutes: Int): String {
    val days = totalMinutes / 1440.0
    return if (days >= 10.0) {
        val rounded = kotlin.math.round(days).toInt()
        "$rounded ${ruPlural(rounded, "сутки", "суток", "суток")}"
    } else {
        String.format(RU_LOCALE, "%.1f суток", days)
    }
}

@Composable
private fun StaggeredReveal(
    visible: Boolean,
    delayMs: Long = 0L,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalInspectionMode.current) {
        Box(modifier = modifier) { content() }
        return
    }
    var triggered by remember(visible) { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            if (delayMs > 0L) delay(delayMs)
            triggered = true
        } else {
            triggered = false
        }
    }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(triggered) {
        if (triggered) {
            // M3 Expressive smooth spatial spring (dampingRatio = 0.9f, stiffness = 700f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f)
            )
        } else {
            progress.snapTo(0f)
        }
    }
    Box(
        modifier = modifier.graphicsLayer {
            val p = progress.value
            alpha = p.coerceIn(0f, 1f)
            translationY = (1f - p) * 32f
        }
    ) {
        content()
    }
}

@Composable
fun WrappedSlideContent(
    index: Int,
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    onRestart: () -> Unit,
    onClose: () -> Unit
) {
    val contentModifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 24.dp)
        .padding(top = 92.dp, bottom = 104.dp)

    when (index) {
        0 -> Slide01IntroHero(data, palette, isActive, contentModifier)
        1 -> Slide02FirstMark(data, palette, isActive, contentModifier)
        2 -> Slide03TotalMarks(data, palette, isActive, contentModifier)
        3 -> Slide04MarksBreakdown(data, palette, isActive, contentModifier)
        4 -> Slide05YearGpa(data, palette, isActive, contentModifier)
        5 -> Slide06TopSubjectCard(data, palette, isActive, contentModifier)
        6 -> Slide07Top5Subjects(data, palette, isActive, contentModifier)
        7 -> Slide08MostActiveSubject(data, palette, isActive, contentModifier)
        8 -> Slide09HardestSubject(data, palette, isActive, contentModifier)
        9 -> Slide10MonthlyChart(data, palette, isActive, contentModifier)
        10 -> Slide11HalvesComparison(data, palette, isActive, contentModifier)
        11 -> Slide12BestStreak(data, palette, isActive, contentModifier)
        12 -> Slide13ComebacksAndWeights(data, palette, isActive, contentModifier)
        13 -> Slide14SchoolTime(data, palette, isActive, contentModifier)
        14 -> Slide15TurnstileRecords(data, palette, isActive, contentModifier)
        15 -> Slide16AttendanceStats(data, palette, isActive, contentModifier)
        16 -> Slide17HomeworkStats(data, palette, isActive, contentModifier)
        17 -> Slide18CanteenAndWeekday(data, palette, isActive, contentModifier)
        18 -> Slide19ArchetypeAndBook(data, palette, isActive, contentModifier)
        else -> Slide20SummaryCard(data, palette, isActive, onRestart, onClose, contentModifier)
    }
}

@Composable
private fun SlideEyebrow(text: String, palette: WrappedM3Palette) {
    Surface(
        shape = PillShape,
        color = palette.badgeContainer.copy(alpha = 0.14f)
    ) {
        Text(
            text = text.uppercase(RU_LOCALE),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = palette.accent
        )
    }
}

/**
 * Концентрическая M3 Expressive карточка:
 * R_outer = 32.dp (ExtraLargeIncreased), padding = 20.dp -> вложенные элементы используют 12.dp (32 - 20 = 12).
 */
@Composable
private fun M3HeroContainer(
    containerColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = containerColor,
        modifier = modifier
    ) {
        content()
    }
}

@Composable
private fun M3MetricRow(
    title: String,
    value: String,
    containerColor: Color,
    titleColor: Color,
    valueColor: Color
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = titleColor,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = valueColor
            )
        }
    }
}

@Composable
private fun M3StatColumn(label: String, value: String, labelColor: Color, valueColor: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            letterSpacing = 0.8.sp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

// ======================= СЛАЙД 1: ОБЛОЖКА =======================
@Composable
private fun Slide01IntroHero(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ДНЕВНИК МЭШ EXPRESSIVE", palette)
        }
        Spacer(Modifier.height(20.dp))
        StaggeredReveal(isActive, 140L) {
            Text(
                text = "${data.year}",
                fontSize = 92.sp,
                lineHeight = 90.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp,
                color = palette.accent,
                textAlign = TextAlign.Center
            )
        }
        StaggeredReveal(isActive, 240L) {
            Text(
                text = "Итоги года",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        StaggeredReveal(isActive, 380L) {
            M3HeroContainer(
                containerColor = palette.cardContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = data.studentName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard
                    )
                    Text(
                        text = "${data.className} • ${data.schoolName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCard.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (data.isDemo) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            shape = PillShape,
                            color = palette.innerTileContainer
                        ) {
                            Text(
                                text = "ДЕМО-РЕЖИМ",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        StaggeredReveal(isActive, 520L) {
            Text(
                text = "Сентябрь — январь: твой путь к ${data.year + 1}.\nЛистай вниз в своём темпе.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCanvasMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ======================= СЛАЙД 2: ПЕРВАЯ ОЦЕНКА ГОДА =======================
@Composable
private fun Slide02FirstMark(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("С ЧЕГО ВСЁ НАЧАЛОСЬ", palette)
        }
        Spacer(Modifier.height(14.dp))
        StaggeredReveal(isActive, 140L) {
            Text(
                text = "Первая оценка\nв ${data.year} году",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(28.dp))
        StaggeredReveal(isActive, 300L) {
            M3HeroContainer(
                containerColor = palette.cardContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = PillShape,
                        color = palette.innerTileContainer
                    ) {
                        Text(
                            text = data.firstMark.dateFormatted,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = data.firstMark.value,
                        fontSize = 84.sp,
                        lineHeight = 84.sp,
                        fontWeight = FontWeight.Black,
                        color = palette.onCard
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = data.firstMark.subject,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCard,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = data.firstMark.controlForm,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCard.copy(alpha = 0.78f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

// ======================= СЛАЙД 3: ВСЕГО ОЦЕНОК ЗА ГОД =======================
@Composable
private fun Slide03TotalMarks(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val animatedTotal by animateIntAsState(
        targetValue = if (isActive || isPreview) data.totalMarks else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "total_marks_counter"
    )
    val displayTotal = if (isPreview) data.totalMarks else animatedTotal
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("МАСШТАБ ГОДА", palette)
        }
        Spacer(Modifier.height(16.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "За весь ${data.year} год\nты получил",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.onCanvas,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(20.dp))
        StaggeredReveal(isActive, 220L) {
            Text(
                text = formatIntRu(displayTotal),
                fontSize = 92.sp,
                lineHeight = 92.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp,
                color = palette.accent
            )
        }
        StaggeredReveal(isActive, 320L) {
            Text(
                text = "оценок в дневнике",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(28.dp))
        StaggeredReveal(isActive, 460L) {
            Surface(
                shape = PillShape,
                color = palette.cardContainer
            ) {
                Text(
                    text = String.format(RU_LOCALE, "В среднем %.1f оценок в учебную неделю", data.avgMarksPerSchoolWeek),
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onCard
                )
            }
        }
    }
}

// ======================= СЛАЙД 4: СПЕКТР ОЦЕНОК =======================
@Composable
private fun Slide04MarksBreakdown(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val maxCount = maxOf(data.fivesCount, data.foursCount, data.threesCount, data.twosCount, 1)
    val rows = listOf(
        Triple("5", data.fivesCount, cs.primary),
        Triple("4", data.foursCount, cs.secondary),
        Triple("3", data.threesCount, cs.tertiary),
        Triple("2", data.twosCount, cs.error)
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("СПЕКТР ОЦЕНОК", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "${data.fivesPercent}% всех оценок —\nэто пятёрки",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(26.dp))
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                rows.forEachIndexed { idx, (label, count, barColor) ->
                    val targetFraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0.06f, 1f)
                    val animFraction by animateFloatAsState(
                        targetValue = if (isActive || isPreview) targetFraction else 0.04f,
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 500f),
                        label = "bar_$label"
                    )
                    val shownFraction = if (isPreview) targetFraction else animFraction
                    StaggeredReveal(isActive, 200L + idx * 80L) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = "Оценка $label",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = cs.onSurface
                                )
                                Text(
                                    text = formatIntRu(count),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = barColor
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(PillShape)
                                    .background(cs.surfaceContainerLowest)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(shownFraction)
                                        .clip(PillShape)
                                        .background(barColor)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ======================= СЛАЙД 5: СРЕДНИЙ БАЛЛ ГОДА =======================
@Composable
private fun Slide05YearGpa(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val animGpa by animateFloatAsState(
        targetValue = if (isActive || isPreview) data.yearWeightedGpa.toFloat() else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "gpa_anim"
    )
    val shownGpa = if (isPreview) data.yearWeightedGpa.toFloat() else animGpa
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("КАЛЕНДАРНЫЙ СРЕДНИЙ БАЛЛ", palette)
        }
        Spacer(Modifier.height(22.dp))
        StaggeredReveal(isActive, 160L) {
            Text(
                text = formatTwoDecimals(shownGpa.toDouble()),
                fontSize = 96.sp,
                lineHeight = 96.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-3).sp,
                color = palette.accent
            )
        }
        Spacer(Modifier.height(10.dp))
        StaggeredReveal(isActive, 300L) {
            Text(
                text = "Средневзвешенный балл за весь ${data.year}",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCanvas,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(24.dp))
        StaggeredReveal(isActive, 460L) {
            val verdict = when {
                data.yearWeightedGpa >= 4.75 -> "Уровень отличника. Высшая лига."
                data.yearWeightedGpa >= 4.40 -> "Уверенный и сильный темп весь год."
                data.yearWeightedGpa >= 3.80 -> "Стабильный результат с потенциалом роста."
                else -> "Главное — опыт и движение вперёд."
            }
            Text(
                text = "$verdict\nСуммарный вес оценок: ${String.format(Locale.US, "%.1f", data.totalWeightSum)}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCanvasMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ======================= СЛАЙД 6: ГЛАВНЫЙ ПРЕДМЕТ (COLLECTIBLE CARD) =======================
@Composable
private fun Slide06TopSubjectCard(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ГЛАВНЫЙ ПРЕДМЕТ ${data.year}", palette)
        }
        Spacer(Modifier.height(20.dp))
        StaggeredReveal(isActive, 160L) {
            M3HeroContainer(
                containerColor = palette.cardContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = PillShape,
                            color = palette.badgeContainer
                        ) {
                            Text(
                                text = data.topSubjectRarity,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBadge
                            )
                        }
                        Text(
                            text = "#01 • ${data.year}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = palette.onCard.copy(alpha = 0.72f)
                        )
                    }

                    Text(
                        text = data.topSubject.subject,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Black,
                        color = palette.onCard,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Внутренняя концентрическая карточка (R_inner = 32 - 24 = 8 -> 12.dp для баланса)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.innerTileContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            M3StatColumn("СРЕДНИЙ БАЛЛ", formatGpa(data.topSubject.averageGpa), palette.onCanvasMuted, palette.accent)
                            M3StatColumn("ОЦЕНОК", "${data.topSubject.marksCount}", palette.onCanvasMuted, palette.onCanvas)
                            M3StatColumn("ПЯТЁРОК", "${data.topSubject.fivesCount}", palette.onCanvasMuted, MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        StaggeredReveal(isActive, 400L) {
            Text(
                text = "Коллекционная карточка твоего лучшего предмета года",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onCanvasMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ======================= СЛАЙД 7: ТОП-5 ПРЕДМЕТОВ =======================
@Composable
private fun Slide07Top5Subjects(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SlideEyebrow("РЕЙТИНГ ГОДА", palette)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Твои топ-5 предметов",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onCanvas,
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            data.top5Subjects.forEachIndexed { idx, subj ->
                val isFirst = idx == 0
                val shape = ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape(idx, data.top5Subjects.size)
                StaggeredReveal(isActive, 120L + idx * 80L) {
                    Surface(
                        shape = shape,
                        color = if (isFirst) palette.cardContainer else cs.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = if (isFirst) 18.dp else 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = PillShape,
                                color = if (isFirst) palette.badgeContainer else cs.surfaceContainerLowest,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFirst) palette.onBadge else cs.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subj.subject,
                                    style = if (isFirst) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFirst) palette.onCard else cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${subj.fivesCount} пятёрок из ${subj.marksCount} оценок",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isFirst) palette.onCard.copy(alpha = 0.78f) else cs.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = formatGpa(subj.averageGpa),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = if (isFirst) palette.onCard else palette.accent
                            )
                        }
                    }
                }
            }
        }
    }
}

// ======================= СЛАЙД 8: САМЫЙ АКТИВНЫЙ ПРЕДМЕТ =======================
@Composable
private fun Slide08MostActiveSubject(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val sharePct = if (data.totalMarks > 0) {
        ((data.mostActiveSubject.marksCount * 100.0) / data.totalMarks).toInt()
    } else 0
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("САМЫЙ ЧАСТЫЙ В ДНЕВНИКЕ", palette)
        }
        Spacer(Modifier.height(16.dp))
        StaggeredReveal(isActive, 140L) {
            Text(
                text = data.mostActiveSubject.subject,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                color = palette.onCanvas,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(22.dp))
        StaggeredReveal(isActive, 280L) {
            Text(
                text = "${data.mostActiveSubject.marksCount}",
                fontSize = 86.sp,
                lineHeight = 86.sp,
                fontWeight = FontWeight.Black,
                color = palette.accent
            )
        }
        StaggeredReveal(isActive, 380L) {
            Text(
                text = "оценок за ${data.year} год ($sharePct% от всех оценок)",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCanvasMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

// ======================= СЛАЙД 9: ГЛАВНЫЙ ЧЕЛЛЕНДЖ ГОДА =======================
@Composable
private fun Slide09HardestSubject(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val challenge = data.hardestSubject
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ГЛАВНЫЙ ЧЕЛЛЕНДЖ ГОДА", palette)
        }
        Spacer(Modifier.height(18.dp))
        if (challenge != null) {
            StaggeredReveal(isActive, 140L) {
                Text(
                    text = challenge.subject,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = palette.onCanvas,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            StaggeredReveal(isActive, 280L) {
                M3HeroContainer(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = formatGpa(challenge.averageGpa),
                            fontSize = 64.sp,
                            fontWeight = FontWeight.Black,
                            color = palette.accent
                        )
                        Text(
                            text = "Средний балл за ${challenge.marksCount} оценок",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.onCanvasMuted
                        )
                        Text(
                            text = "Сложные предметы закаляют сильнее всего. В ${data.year + 1} ты уже знаешь, где жать на газ.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onCanvas,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            StaggeredReveal(isActive, 140L) {
                Text(
                    text = "Никаких слабых мест",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Black,
                    color = palette.onCanvas,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(12.dp))
            StaggeredReveal(isActive, 280L) {
                Text(
                    text = "Все твои предметы держатся ровно. Отличная база для следующего года.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.onCanvasMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ======================= СЛАЙД 10: 12 МЕСЯЦЕВ =======================
@Composable
private fun Slide10MonthlyChart(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val displayedMonths = remember(data.monthlyStats) {
        // Показываем только осенне-зимний сезон (сентябрь — январь)
        val order = listOf(9, 10, 11, 12, 1)
        order.mapNotNull { mn ->
            data.monthlyStats.firstOrNull { it.monthNumber == mn }
        }.filter { it.monthNumber != 1 || it.marksCount > 0 }
    }
    val maxMonthMarks = displayedMonths.maxOfOrNull { it.marksCount }?.coerceAtLeast(1) ?: 1
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("РИТМ ПОЛУГОДИЯ", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "${data.peakMonth.fullName} стал самым\nнасыщенным месяцем",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(24.dp))
        StaggeredReveal(isActive, 240L) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    displayedMonths.forEach { m ->
                        val isPeak = m.monthNumber == data.peakMonth.monthNumber && m.marksCount > 0
                        val ratio = (m.marksCount.toFloat() / maxMonthMarks.toFloat()).coerceIn(0f, 1f)
                        val targetH = if (m.marksCount == 0) 0.08f else (0.18f + ratio * 0.82f)
                        val animHeight by animateFloatAsState(
                            targetValue = if (isActive || isPreview) targetH else 0.08f,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = 460f),
                            label = "m_${m.monthNumber}"
                        )
                        val shownH = if (isPreview) targetH else animHeight
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (isPeak) {
                                Text(
                                    text = "${m.marksCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = cs.primary
                                )
                                Spacer(Modifier.height(4.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height((132f * shownH).dp)
                                    .clip(PillShape)
                                    .background(
                                        when {
                                            isPeak -> cs.primary
                                            m.marksCount > 0 -> cs.primary.copy(alpha = 0.28f)
                                            else -> cs.surfaceContainerLowest
                                        }
                                    )
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = m.fullName,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isPeak) FontWeight.Bold else FontWeight.Medium,
                                color = if (isPeak) cs.primary else cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        StaggeredReveal(isActive, 420L) {
            Text(
                text = "Лучший месяц по среднему баллу: ${data.bestGpaMonth.fullName} (${formatGpa(data.bestGpaMonth.averageGpa)})",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCanvasMuted
            )
        }
    }
}

// ======================= СЛАЙД 11: ВЕСНА VS ОСЕНЬ 2026 =======================
@Composable
private fun Slide11HalvesComparison(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    val halves = data.halvesComparison
    val delta = halves.gpaDelta
    val deltaText = when {
        delta > 0.01 -> String.format(Locale.US, "+%.2f к финишу", delta)
        delta < -0.01 -> String.format(Locale.US, "%.2f к финишу", delta)
        else -> "Стабильный уровень"
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("СТАРТ И ФИНИШ", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "Сентябрь — Октябрь\nvs Ноябрь — Январь",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StaggeredReveal(isActive, 220L, modifier = Modifier.weight(1f)) {
                HalfYearTile(
                    title = "Сентябрь —\nОктябрь",
                    gpa = formatGpa(halves.springGpa),
                    marks = "${halves.springMarksCount} оценок",
                    containerColor = cs.surfaceContainerHigh,
                    accentColor = cs.secondary,
                    onContainer = cs.onSurface
                )
            }
            StaggeredReveal(isActive, 340L, modifier = Modifier.weight(1f)) {
                HalfYearTile(
                    title = "Ноябрь —\nЯнварь",
                    gpa = formatGpa(halves.autumnGpa),
                    marks = "${halves.autumnMarksCount} оценок",
                    containerColor = cs.primaryContainer,
                    accentColor = cs.primary,
                    onContainer = cs.onPrimaryContainer
                )
            }
        }
        Spacer(Modifier.height(22.dp))
        StaggeredReveal(isActive, 460L) {
            Surface(
                shape = PillShape,
                color = cs.surfaceContainerHigh,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = if (delta >= 0.0) cs.primary else cs.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun HalfYearTile(
    title: String,
    gpa: String,
    marks: String,
    containerColor: Color,
    accentColor: Color,
    onContainer: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = gpa,
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                color = onContainer
            )
            Text(
                text = marks,
                style = MaterialTheme.typography.bodySmall,
                color = onContainer.copy(alpha = 0.78f)
            )
        }
    }
}

// ======================= СЛАЙД 12: СЕРИЯ УСПЕХА =======================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Slide12BestStreak(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    var showStreakSheet by remember { mutableStateOf(false) }
    val streakMarks = data.streakInfo.fivesStreakMarks
    val hasDetails = streakMarks.isNotEmpty()

    val animStreak by animateIntAsState(
        targetValue = if (isActive || isPreview) data.streakInfo.bestFivesStreak else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "streak_anim"
    )
    val shownStreak = if (isPreview) data.streakInfo.bestFivesStreak else animStreak

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("СЕРИЯ БЕЗ ПРОМАХОВ", palette)
        }
        Spacer(Modifier.height(16.dp))
        StaggeredReveal(isActive, 160L) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = cs.surfaceContainerHigh.copy(alpha = 0f),
                modifier = Modifier.expressiveBounceClick(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showStreakSheet = true
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "$shownStreak",
                        fontSize = 104.sp,
                        lineHeight = 100.sp,
                        fontWeight = FontWeight.Black,
                        color = palette.accent
                    )
                    Text(
                        text = "${ruPlural(data.streakInfo.bestFivesStreak, "пятёрка", "пятёрки", "пятёрок")} подряд",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCanvas
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        StaggeredReveal(isActive, 340L) {
            Surface(
                shape = PillShape,
                color = cs.surfaceContainerHigh,
                modifier = Modifier.expressiveBounceClick(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showStreakSheet = true
                    }
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (hasDetails) "${data.streakInfo.fivesStreakRange} • Подробнее" else data.streakInfo.fivesStreakRange,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Открыть серию пятёрок",
                        tint = cs.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        StaggeredReveal(isActive, 460L) {
            Surface(
                shape = PillShape,
                color = palette.cardContainer,
                modifier = Modifier.expressiveBounceClick(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showStreakSheet = true
                    }
                )
            ) {
                Text(
                    text = "Рекорд без троек (4 и 5): ${data.streakInfo.bestGoodStreak} подряд",
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.onCard
                )
            }
        }
    }

    if (showStreakSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showStreakSheet = false },
            sheetState = sheetState,
            windowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = cs.surfaceContainerHigh.copy(alpha = 1f),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "Серия из ${data.streakInfo.bestFivesStreak} пятёрок подряд",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = data.streakInfo.fivesStreakRange,
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                if (streakMarks.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(streakMarks) { idx, mark ->
                            val segShape = ru.mesh.expressive.ui.theme.expressiveSheetSegmentShape(idx, streakMarks.size)
                            Surface(
                                shape = segShape,
                                color = cs.surfaceContainerLow.copy(alpha = 1f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = PillShape,
                                        color = cs.primaryContainer.copy(alpha = 1f),
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "5",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Black,
                                                color = cs.onPrimaryContainer
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mark.subject,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = mark.controlForm,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = mark.dateFormatted,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = cs.primary
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cs.surfaceContainerLow.copy(alpha = 1f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Подробный список оценок появится после загрузки данных дневника. Рекорд без троек (4 и 5): ${data.streakInfo.bestGoodStreak} подряд.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ======================= СЛАЙД 13: КОНТРОЛЬНЫЕ И КАМБЭКИ =======================
@Composable
private fun Slide13ComebacksAndWeights(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("БОЛЬШИЕ РАБОТЫ И КАМБЭКИ", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "Когда ставки были\nмаксимальными",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StaggeredReveal(isActive, 220L) {
                M3MetricRow("Контрольных и проверочных", "${data.controlWorksCount}", cs.surfaceContainerHigh, cs.onSurface, cs.primary)
            }
            StaggeredReveal(isActive, 320L) {
                M3MetricRow("Закрытых точек (камбэков *)", "${data.correctedPointsCount}", cs.primaryContainer, cs.onPrimaryContainer, cs.onPrimaryContainer)
            }
            StaggeredReveal(isActive, 420L) {
                M3MetricRow("Макс. вес (${data.maxWeightSubject})", "x${String.format(Locale.US, "%.1f", data.maxMarkWeight)}", cs.surfaceContainerHigh, cs.onSurface, cs.tertiary)
            }
        }
    }
}

// ======================= СЛАЙД 14: ВРЕМЯ В ШКОЛЕ =======================
@Composable
private fun Slide14SchoolTime(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val st = data.schoolTime
    val animHours by animateIntAsState(
        targetValue = if (isActive || isPreview) st.totalHours else 0,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "school_hours"
    )
    val shownHours = if (isPreview) st.totalHours else animHours
    val daysEquivalent = remember(st.totalMinutes) { formatDaysLabel(st.totalMinutes) }
    val totalSeconds = st.totalMinutes.toLong() * 60L
    val formattedSeconds = remember(totalSeconds) {
        RU_INTEGER_FORMAT.get()?.format(totalSeconds) ?: totalSeconds.toString()
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ВРЕМЯ В СТЕНАХ ШКОЛЫ", palette)
        }
        Spacer(Modifier.height(20.dp))
        if (st.hasTurnstileData) {
            StaggeredReveal(isActive, 140L) {
                Text(
                    text = formatIntRu(shownHours),
                    fontSize = 84.sp,
                    lineHeight = 84.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-3).sp,
                    color = palette.accent,
                    textAlign = TextAlign.Center
                )
            }
            StaggeredReveal(isActive, 220L) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${ruPlural(st.totalHours, "час", "часа", "часов")} в школе",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = palette.onCanvas,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "≈ $daysEquivalent • ${formatIntRu(st.totalMinutes)} ${ruPlural(st.totalMinutes, "минута", "минуты", "минут")}\n$formattedSeconds секунд",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onCanvasMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            StaggeredReveal(isActive, 360L) {
                // Концентрическая M3 Expressive карточка: R_outer = 32dp, padding = 16dp -> R_inner = 16dp
                M3HeroContainer(
                    containerColor = cs.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = palette.cardContainer,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "СУТОК ВСЕГО",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.onCard.copy(alpha = 0.72f),
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(
                                        text = "≈ ${kotlin.math.round(st.totalMinutes / 1440.0).toInt()}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Black,
                                        color = palette.onCard
                                    )
                                    Text(
                                        text = "полных дней",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.onCard.copy(alpha = 0.78f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = cs.surfaceContainerLow,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "УЧЕБНЫХ ДНЕЙ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        letterSpacing = 0.8.sp
                                    )
                                    Text(
                                        text = "${st.totalDaysVisited}",
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Black,
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = "по турникету",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "В среднем за день",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                                Text(
                                    text = "${st.averageMinutesPerDay / 60} ч ${st.averageMinutesPerDay % 60} мин",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            StaggeredReveal(isActive, 460L) {
                val footerText = if (st.estimatedDaysCount > 0) {
                    "по данным турникета (${st.estimatedDaysCount} ${ruPlural(st.estimatedDaysCount, "день", "дня", "дней")} без скана выхода — по среднему)"
                } else {
                    "по данным турникета"
                }
                Text(
                    text = footerText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onCanvasMuted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            StaggeredReveal(isActive, 160L) {
                Text(
                    text = "${data.attendance.visitedDays}",
                    fontSize = 88.sp,
                    fontWeight = FontWeight.Black,
                    color = palette.accent
                )
            }
            StaggeredReveal(isActive, 280L) {
                Text(
                    text = "активных учебных дней в ${data.year}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.onCanvas,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ======================= СЛАЙД 15: РЕКОРДЫ ТУРНИКЕТА =======================
@Composable
private fun Slide15TurnstileRecords(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    val st = data.schoolTime
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ХРОНИКА ТУРНИКЕТА", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "Твои главные\nвременные рекорды",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(24.dp))
        if (st.hasTurnstileData) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StaggeredReveal(isActive, 220L) {
                    M3MetricRow("Самый ранний приход (${st.earliestArrivalDate})", st.earliestArrivalTime, cs.primaryContainer, cs.onPrimaryContainer, cs.onPrimaryContainer)
                }
                StaggeredReveal(isActive, 320L) {
                    M3MetricRow("Самый поздний уход (${st.latestExitDate})", st.latestExitTime, cs.surfaceContainerHigh, cs.onSurface, cs.tertiary)
                }
                StaggeredReveal(isActive, 420L) {
                    M3MetricRow("Среднее время прихода", st.averageArrivalTime, cs.surfaceContainerHigh, cs.onSurface, cs.primary)
                }
                if (st.longestDayMinutes > 0) {
                    StaggeredReveal(isActive, 520L) {
                        M3MetricRow("Самый длинный день (${st.longestDayDate})", "${st.longestDayMinutes / 60}ч ${st.longestDayMinutes % 60}м", cs.surfaceContainerHigh, cs.onSurface, cs.secondary)
                    }
                }
            }
        } else {
            StaggeredReveal(isActive, 240L) {
                M3HeroContainer(containerColor = cs.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Турникеты не передают время входа в этом регионе, но мы учли все твои учебные дни по дневнику.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface
                        )
                    }
                }
            }
        }
    }
}

// ======================= СЛАЙД 16: ПОСЕЩАЕМОСТЬ =======================
@Composable
private fun Slide16AttendanceStats(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val att = data.attendance
    val animPct by animateIntAsState(
        targetValue = if (isActive || isPreview) att.attendanceRatePercent else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "att_pct"
    )
    val shownPct = if (isPreview) att.attendanceRatePercent else animPct
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ПОСЕЩАЕМОСТЬ ${data.year}", palette)
        }
        Spacer(Modifier.height(16.dp))
        StaggeredReveal(isActive, 160L) {
            Text(
                text = "$shownPct%",
                fontSize = 96.sp,
                lineHeight = 96.sp,
                fontWeight = FontWeight.Black,
                color = cs.primary
            )
        }
        StaggeredReveal(isActive, 280L) {
            Text(
                text = "присутствия в школе",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(26.dp))
        StaggeredReveal(isActive, 400L) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HalfYearTile("ПОСЕЩЕНО", "${att.visitedDays}", "учебных дней", cs.primaryContainer, cs.primary, cs.onPrimaryContainer, Modifier.weight(1f))
                HalfYearTile("ПРОПУЩЕНО", "${att.missedDays}", "${att.missedLessons} уроков", cs.surfaceContainerHigh, cs.tertiary, cs.onSurface, Modifier.weight(1f))
            }
        }
    }
}

// ======================= СЛАЙД 17: ДОМАШНИЕ ЗАДАНИЯ =======================
@Composable
private fun Slide17HomeworkStats(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val isPreview = LocalInspectionMode.current
    val cs = MaterialTheme.colorScheme
    val hw = data.homework
    val animTotal by animateIntAsState(
        targetValue = if (isActive || isPreview) hw.totalAssigned else 0,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "hw_total"
    )
    val shownTotal = if (isPreview) hw.totalAssigned else animTotal
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ДОМАШНИЕ ЗАДАНИЯ", palette)
        }
        Spacer(Modifier.height(14.dp))
        StaggeredReveal(isActive, 140L) {
            Text(
                text = formatIntRu(shownTotal),
                fontSize = 82.sp,
                lineHeight = 82.sp,
                fontWeight = FontWeight.Black,
                color = palette.accent
            )
        }
        StaggeredReveal(isActive, 240L) {
            Text(
                text = "заданий выдано за ${data.year} год",
                style = MaterialTheme.typography.titleMedium,
                color = palette.onCanvas,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StaggeredReveal(isActive, 340L) {
                M3MetricRow("Отмечено выполненными", "${hw.completedCount} (${hw.completionPercent}%)", cs.primaryContainer, cs.onPrimaryContainer, cs.onPrimaryContainer)
            }
            StaggeredReveal(isActive, 440L) {
                M3MetricRow("Цифровых тестов (ЦДЗ)", "${hw.digitalTestsCount}", cs.surfaceContainerHigh, cs.onSurface, cs.secondary)
            }
            StaggeredReveal(isActive, 540L) {
                M3MetricRow("Король домашки", hw.topHomeworkSubject, cs.surfaceContainerHigh, cs.onSurface, cs.tertiary)
            }
        }
    }
}

// ======================= СЛАЙД 18: СТОЛОВАЯ И ДЕНЬ НЕДЕЛИ =======================
@Composable
private fun Slide18CanteenAndWeekday(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    val cw = data.canteenAndWeekday
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ТВОЙ РИТМ И ПРИВЫЧКИ", palette)
        }
        Spacer(Modifier.height(12.dp))
        StaggeredReveal(isActive, 120L) {
            Text(
                text = "Самый удачный день —\n${cw.luckiestWeekday}",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = palette.onCanvas
            )
        }
        Spacer(Modifier.height(22.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StaggeredReveal(isActive, 220L) {
                M3MetricRow("Средний балл в этот день", formatGpa(cw.luckiestWeekdayGpa), cs.primaryContainer, cs.onPrimaryContainer, cs.onPrimaryContainer)
            }
            StaggeredReveal(isActive, 320L) {
                M3MetricRow("Самый насыщенный день (${cw.busiestWeekday})", "${cw.busiestWeekdayMarks} оц.", cs.surfaceContainerHigh, cs.onSurface, cs.secondary)
            }
            if (cw.hasCanteenData) {
                StaggeredReveal(isActive, 420L) {
                    M3MetricRow("Столовая (${cw.ordersCount} заказов)", "${formatIntRu(cw.totalSpentRub)} ₽", cs.surfaceContainerHigh, cs.onSurface, cs.tertiary)
                }
                StaggeredReveal(isActive, 520L) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cs.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                            Text(
                                text = "ЛЮБИМОЕ БЛЮДО ГОДА",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onTertiaryContainer.copy(alpha = 0.72f),
                                letterSpacing = 1.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = cw.favoriteDish,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = cs.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}

// ======================= СЛАЙД 19: АРХЕТИП + КНИГА 2026 =======================
@Composable
private fun Slide19ArchetypeAndBook(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            SlideEyebrow("ТВОЙ АРХЕТИП ${data.year}", palette)
        }
        Spacer(Modifier.height(16.dp))
        // Единственный M3Cookie7Shape бейдж достижения (строго по anti-cookie-spam правилу)
        StaggeredReveal(isActive, 120L) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(M3Cookie7Shape(7))
                    .background(cs.tertiary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WorkspacePremium,
                    contentDescription = null,
                    tint = cs.onTertiary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        StaggeredReveal(isActive, 220L) {
            Text(
                text = data.archetype.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black,
                color = palette.onCanvas,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(6.dp))
        StaggeredReveal(isActive, 300L) {
            Text(
                text = data.archetype.description,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onCanvasMuted,
                textAlign = TextAlign.Center
            )
        }
        Spacer(Modifier.height(22.dp))
        StaggeredReveal(isActive, 420L) {
            M3HeroContainer(
                containerColor = cs.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ТВОЙ ${data.year} КАК КНИГА",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                    }
                    Text(
                        text = data.book.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface
                    )
                    Text(
                        text = data.book.blurb,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Text(
                        text = "${data.book.subtitle} • ${data.book.pagesCount} стр.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.tertiary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ======================= СЛАЙД 20: ИТОГОВАЯ КАРТОЧКА 2026 =======================
@Composable
private fun Slide20SummaryCard(
    data: YearWrappedData,
    palette: WrappedM3Palette,
    isActive: Boolean,
    onRestart: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StaggeredReveal(isActive, 0L) {
            M3HeroContainer(
                containerColor = palette.cardContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Итоги ${data.year}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = palette.onCard
                            )
                            Text(
                                text = "${data.studentName} • ${data.className}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.onCard.copy(alpha = 0.78f)
                            )
                        }
                        Surface(
                            shape = PillShape,
                            color = palette.badgeContainer,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = palette.onBadge,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Концентрическая внутренняя панель ключевых цифр
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.innerTileContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            M3StatColumn("СРЕДНИЙ БАЛЛ", formatGpa(data.yearWeightedGpa), cs.onSurfaceVariant, cs.primary)
                            M3StatColumn("ОЦЕНОК", formatIntRu(data.totalMarks), cs.onSurfaceVariant, cs.onSurface)
                            M3StatColumn("ПЯТЁРОК", "${data.fivesPercent}%", cs.onSurfaceVariant, cs.tertiary)
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ТОП-3 ПРЕДМЕТА",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onCard.copy(alpha = 0.72f),
                            letterSpacing = 1.sp
                        )
                        data.top5Subjects.take(3).forEachIndexed { idx, s ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${idx + 1}. ${s.subject}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.onCard,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatGpa(s.averageGpa),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onCard
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = palette.onCard.copy(alpha = 0.14f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "АРХЕТИП ГОДА",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.onCard.copy(alpha = 0.72f)
                            )
                            Text(
                                text = data.archetype.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.onCard
                            )
                        }
                        if (data.schoolTime.hasTurnstileData) {
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "В ШКОЛЕ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.onCard.copy(alpha = 0.72f)
                                )
                                Text(
                                    text = "${formatIntRu(data.schoolTime.totalHours)} ч • ≈ ${kotlin.math.round(data.schoolTime.totalMinutes / 1440.0).toInt()} сут",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.onCard
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(22.dp))

        StaggeredReveal(isActive, 240L) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = PillShape,
                    color = cs.surfaceContainerHigh,
                    modifier = Modifier.expressiveBounceClick(onClick = onRestart)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = "Заново",
                            tint = cs.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Заново",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface
                        )
                    }
                }
                Surface(
                    shape = PillShape,
                    color = cs.primary,
                    modifier = Modifier.expressiveBounceClick(onClick = onClose)
                ) {
                    Text(
                        text = "Готово",
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onPrimary
                    )
                }
            }
        }
    }
}
