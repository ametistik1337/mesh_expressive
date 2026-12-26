package ru.mesh.expressive.feature.wrapped

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import ru.mesh.expressive.ui.components.LocalHapticFeedbackEnabled
import kotlin.math.roundToInt

/**
 * Тактильные отклики для «Итогов года» с поддержкой богатых констант Pixel / Android 14+.
 * Автоматически уважает настройку `LocalHapticFeedbackEnabled`.
 */
class WrappedHaptics(
    private val view: View,
    private val enabled: Boolean
) {
    private fun perform(constant: Int) {
        if (!enabled) return
        runCatching { view.performHapticFeedback(constant) }
    }

    fun onOpen() {
        perform(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun onClose() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            perform(HapticFeedbackConstants.VIRTUAL_KEY_RELEASE)
        } else {
            perform(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    fun onSlideUnlock() {
        perform(HapticFeedbackConstants.CLOCK_TICK)
    }

    /** Быстрая «барабанная дробь / трещотка» во время перетягивания слайдов. */
    fun onDragTick() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            perform(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        } else {
            perform(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    /** Один более ощутимый отклик, когда слайд докрутился и зафиксировался. */
    fun onSlideSettledStrong() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            perform(HapticFeedbackConstants.CONFIRM)
        } else {
            perform(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    fun onSlideSettled() {
        onSlideSettledStrong()
    }

    fun onNextTap() {
        perform(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    fun onConfirmAction() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            perform(HapticFeedbackConstants.CONFIRM)
        } else {
            perform(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }
}

@Composable
fun rememberWrappedHaptics(): WrappedHaptics {
    val view = LocalView.current
    val enabled = LocalHapticFeedbackEnabled.current
    return remember(view, enabled) { WrappedHaptics(view, enabled) }
}

/**
 * Бесшовный контейнер-морф в стиле запуска/закрытия приложения в Pixel Launcher:
 * - при открытии раскрывается ровно из координат пилюли `YearWrappedEntryChip` на весь экран;
 * - при закрытии (кнопка X, Готово или Predictive Back) схлопывается обратно в ту же пилюлю;
 * - внутри используется `requiredSize` полного экрана + мягкий scale/fade, поэтому текст и верстка
 *   слайдов не сплющиваются и рендерятся плавно на 120 FPS.
 */
@Composable
fun YearWrappedLauncherOverlay(
    visible: Boolean,
    anchorRect: Rect?,
    year: Int,
    predictiveBackProgress: Float = 0f,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var overlayOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val progressAnim = remember { Animatable(if (visible) 1f else 0f) }
    var keepComposed by remember { mutableStateOf(visible) }

    LaunchedEffect(visible) {
        if (visible) {
            keepComposed = true
            progressAnim.snapTo(0f)
            // Даём 1 кадр на композицию экрана и шейдера, чтобы старт был строго из координат кнопки 2026
            androidx.compose.runtime.withFrameNanos { }
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 260f
                )
            )
        } else {
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 340f
                )
            )
            keepComposed = false
        }
    }

    val cs = MaterialTheme.colorScheme
    val opaqueSurface = rememberOpaqueWrappedColorScheme().surface

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootSize = coords.size
                overlayOriginInRoot = coords.boundsInRoot().topLeft
            }
            .onSizeChanged { rootSize = it }
    ) {
        if (!keepComposed && !visible) return@Box

        val rawProgress = progressAnim.value
        val backFactor = if (visible && predictiveBackProgress > 0f) {
            (1f - predictiveBackProgress * 0.28f).coerceIn(0.62f, 1f)
        } else {
            1f
        }
        val p = (rawProgress * backFactor).coerceIn(0f, 1f)

        val fullW = rootSize.width.toFloat()
        val fullH = rootSize.height.toFloat()

        // Скрим позади раскрывающегося экрана (как глубина в лаунчере Android)
        if (p > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.34f * p))
            )
        }

        if (fullW > 0f && fullH > 0f) {
            val hasAnchor = anchorRect != null && !anchorRect.isEmpty
            val startLeft = if (hasAnchor) {
                (anchorRect!!.left - overlayOriginInRoot.x).coerceIn(0f, fullW)
            } else {
                fullW * 0.72f
            }
            val startTop = if (hasAnchor) {
                (anchorRect!!.top - overlayOriginInRoot.y).coerceIn(0f, fullH)
            } else {
                with(density) { 80.dp.toPx() }
            }
            val startW = if (hasAnchor) anchorRect!!.width.coerceAtLeast(1f) else with(density) { 80.dp.toPx() }
            val startH = if (hasAnchor) anchorRect!!.height.coerceAtLeast(1f) else with(density) { 36.dp.toPx() }

            val curLeft = lerp(startLeft, 0f, p)
            val curTop = lerp(startTop, 0f, p)
            val curW = lerp(startW, fullW, p).coerceAtLeast(1f)
            val curH = lerp(startH, fullH, p).coerceAtLeast(1f)

            val startCornerPx = (startH / 2f).coerceAtLeast(with(density) { 16.dp.toPx() })
            val endCornerPx = if (predictiveBackProgress > 0f) with(density) { 28.dp.toPx() * predictiveBackProgress } else 0f
            val curCornerDp = with(density) { lerp(startCornerPx, endCornerPx, p).toDp() }
            val morphShape = RoundedCornerShape(curCornerDp)

            val containerBg = lerp(cs.primary, opaqueSurface, (p * 1.85f).coerceIn(0f, 1f))
            val shadowDp = if (p > 0.02f && p < 0.99f) 14.dp * p else 0.dp

            val contentAlpha = ((p - 0.14f) / 0.42f).coerceIn(0f, 1f)
            val contentScale = lerp(0.86f, 1f, p)
            val pillAlpha = (1f - (p / 0.28f)).coerceIn(0f, 1f)

            Box(
                modifier = Modifier
                    .offset { IntOffset(curLeft.roundToInt(), curTop.roundToInt()) }
                    .size(
                        width = with(density) { curW.toDp() },
                        height = with(density) { curH.toDp() }
                    )
                    .graphicsLayer {
                        shadowElevation = shadowDp.toPx()
                        shape = morphShape
                        clip = true
                    }
                    .background(containerBg)
            ) {
                // Полноэкранный контент «Итогов года» без пересчета верстки (только GPU scale/alpha)
                val fullWDp = with(density) { fullW.toDp() }
                val fullHDp = with(density) { fullH.toDp() }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .requiredSize(fullWDp, fullHDp)
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                ) {
                    content()
                }

                // Лёгкий слепок пилюли, плавно растворяющийся на старте раскрытия и появляющийся при схлопывании
                if (pillAlpha > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = pillAlpha },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "$year",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = cs.onPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
