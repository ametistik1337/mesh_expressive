package ru.mesh.expressive.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material.icons.rounded.ViewWeek
import androidx.compose.material.icons.rounded.VpnLock
import androidx.compose.material.icons.rounded.Wallpaper

import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator

import androidx.compose.material3.Icon

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ru.mesh.expressive.ui.theme.APP_FONT_OPTIONS
import ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM
import ru.mesh.expressive.ui.theme.M3Cookie7Shape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PRESET_ACCENTS
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.fontFamilyForId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

enum class ArrowDirection {
    TOP_LEFT, TOP_RIGHT, BOTTOM_CENTER, NONE
}

private enum class OnboardingStepId {
    MENU,
    PROFILE,
    DOCK,
    UPDATES_VPN,
    DASHBOARD_TOUR,
    ICON_PLACEMENT,
    APPEARANCE
}

private enum class DraggableHeaderTool {
    SEARCH,
    EVENTS
}

/**
 * M3 Expressive organic speech-bubble shape with dp-scaled corner radius
 * and optional smooth Bezier pointer beak.
 */
class SpeechBubbleShape(
    private val arrowDirection: ArrowDirection,
    private val arrowCenterXPx: Float = -1f,
    private val cornerRadiusDp: Dp = 28.dp,
    private val arrowWidthDp: Dp = 26.dp,
    private val arrowHeightDp: Dp = 12.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path()
        val width = size.width
        val height = size.height

        val cornerRadius = with(density) { cornerRadiusDp.toPx() }
            .coerceAtMost(minOf(width, height) / 2f)

        if (arrowDirection == ArrowDirection.NONE) {
            path.addRoundRect(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = width,
                    bottom = height,
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius)
                )
            )
            return Outline.Generic(path)
        }

        val arrowWidth = with(density) { arrowWidthDp.toPx() }
        val arrowHeight = with(density) { arrowHeightDp.toPx() }

        val minArrowX = cornerRadius + arrowWidth * 0.65f
        val maxArrowX = (width - cornerRadius - arrowWidth * 0.65f).coerceAtLeast(minArrowX)
        val computedArrowX = when {
            arrowCenterXPx > 0f -> arrowCenterXPx.coerceIn(minArrowX, maxArrowX)
            arrowDirection == ArrowDirection.TOP_LEFT -> minArrowX
            arrowDirection == ArrowDirection.TOP_RIGHT -> maxArrowX
            else -> width / 2f
        }

        val halfArrow = arrowWidth / 2f
        val tipRound = arrowWidth * 0.14f

        when (arrowDirection) {
            ArrowDirection.TOP_LEFT, ArrowDirection.TOP_RIGHT -> {
                path.moveTo(cornerRadius, arrowHeight)
                path.lineTo(computedArrowX - halfArrow, arrowHeight)
                path.quadraticBezierTo(computedArrowX - tipRound, 0f, computedArrowX, 0f)
                path.quadraticBezierTo(computedArrowX + tipRound, 0f, computedArrowX + halfArrow, arrowHeight)
                path.lineTo(width - cornerRadius, arrowHeight)
                path.arcTo(
                    Rect(width - 2 * cornerRadius, arrowHeight, width, arrowHeight + 2 * cornerRadius),
                    270f, 90f, false
                )
                path.lineTo(width, height - cornerRadius)
                path.arcTo(
                    Rect(width - 2 * cornerRadius, height - 2 * cornerRadius, width, height),
                    0f, 90f, false
                )
                path.lineTo(cornerRadius, height)
                path.arcTo(
                    Rect(0f, height - 2 * cornerRadius, 2 * cornerRadius, height),
                    90f, 90f, false
                )
                path.lineTo(0f, arrowHeight + cornerRadius)
                path.arcTo(
                    Rect(0f, arrowHeight, 2 * cornerRadius, arrowHeight + 2 * cornerRadius),
                    180f, 90f, false
                )
                path.close()
            }
            ArrowDirection.BOTTOM_CENTER -> {
                val bodyHeight = height - arrowHeight
                path.moveTo(cornerRadius, 0f)
                path.lineTo(width - cornerRadius, 0f)
                path.arcTo(
                    Rect(width - 2 * cornerRadius, 0f, width, 2 * cornerRadius),
                    270f, 90f, false
                )
                path.lineTo(width, bodyHeight - cornerRadius)
                path.arcTo(
                    Rect(width - 2 * cornerRadius, bodyHeight - 2 * cornerRadius, width, bodyHeight),
                    0f, 90f, false
                )
                path.lineTo(computedArrowX + halfArrow, bodyHeight)
                path.quadraticBezierTo(computedArrowX + tipRound, height, computedArrowX, height)
                path.quadraticBezierTo(computedArrowX - tipRound, height, computedArrowX - halfArrow, bodyHeight)
                path.lineTo(cornerRadius, bodyHeight)
                path.arcTo(
                    Rect(0f, bodyHeight - 2 * cornerRadius, 2 * cornerRadius, bodyHeight),
                    90f, 90f, false
                )
                path.lineTo(0f, cornerRadius)
                path.arcTo(
                    Rect(0f, 0f, 2 * cornerRadius, 2 * cornerRadius),
                    180f, 90f, false
                )
                path.close()
            }
            ArrowDirection.NONE -> Unit
        }
        return Outline.Generic(path)
    }
}

private data class GuideStepMeta(
    val id: OnboardingStepId,
    val title: String,
    val icon: ImageVector,
    val arrowDirection: ArrowDirection
)

private data class DissolveDot(
    val normX: Float,
    val normY: Float,
    val radiusDp: Float,
    val vxDp: Float,
    val vyDp: Float,
    val delayFraction: Float,
    val swirlPhase: Float,
    val colorSlot: Int
)

private fun buildCardDissolveDots(count: Int = 120): List<DissolveDot> {
    val rng = Random(2026)
    return List(count) { idx ->
        val normX = rng.nextFloat()
        val normY = rng.nextFloat()
        val dx = normX - 0.5f
        val dy = normY - 0.5f
        val angle = kotlin.math.atan2(dy, dx) + (rng.nextFloat() - 0.5f) * 0.9f
        val speed = 48f + rng.nextFloat() * 130f
        // Edge-first organic erosion (outer pixels peel slightly earlier than center)
        val distFromCenter = kotlin.math.hypot(dx, dy).coerceIn(0f, 0.72f)
        val edgePriority = (1f - distFromCenter / 0.72f) * 0.18f
        DissolveDot(
            normX = normX,
            normY = normY,
            radiusDp = 2.6f + rng.nextFloat() * 4.8f,
            vxDp = cos(angle) * speed,
            vyDp = sin(angle) * speed - (24f + rng.nextFloat() * 52f),
            delayFraction = (edgePriority + rng.nextFloat() * 0.08f).coerceIn(0f, 0.28f),
            swirlPhase = (idx * 0.618f) * (2f * PI.toFloat()),
            colorSlot = idx % 4
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingGuideOverlay(
    menuRect: Rect? = null,
    profileRect: Rect? = null,
    dockRect: Rect? = null,
    isTopMenu: Boolean = true,
    menuStyle: String = "NEW",
    onSelectMenuStyle: (String) -> Unit = {},
    dockStyle: String = "CAPSULE",
    onSelectDockStyle: (String) -> Unit = {},
    dockRightAction: String = "SETTINGS",
    onSelectDockRightAction: (String) -> Unit = {},
    initialUpdatesEnabled: Boolean = true,
    onUpdatesEnabledChange: (Boolean) -> Unit = {},
    bypassVpnEnabled: Boolean = false,
    onBypassVpnChange: (Boolean) -> Unit = {},
    searchPlacement: String = "DOCK",
    onSelectSearchPlacement: (String) -> Unit = {},
    eventsFeedPlacement: String = "HEADER_PROFILE_LEFT",
    onSelectEventsFeedPlacement: (String) -> Unit = {},
    wallpaperPath: String? = null,
    onPickWallpaper: () -> Unit = {},
    onRemoveWallpaper: () -> Unit = {},
    selectedAccentId: String = "MONET",
    wallpaperAccentArgb: Int? = null,
    onSelectAccent: (String, Int?) -> Unit = { _, _ -> },
    selectedFontId: String = APP_FONT_SYSTEM,
    onSelectFont: (String) -> Unit = {},
    onTriggerMenuClick: () -> Unit = {},
    onTriggerMenuLongClick: () -> Unit = {},
    onTriggerProfileClick: () -> Unit = {},
    onEnsureDashboardTab: () -> Unit = {},
    onOpenDashboardEditor: () -> Unit = {},
    initialStepIndex: Int = 0,
    liquidGlassEnabled: Boolean = false,
    onToggleLiquidGlass: (Boolean) -> Unit = {},
    externalStepIndex: Int? = null,
    onStepIndexChange: ((Int) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val steps = remember(isTopMenu) {
        listOf(
            GuideStepMeta(
                id = OnboardingStepId.MENU,
                title = if (isTopMenu) "Верхнее меню" else "Боковое меню",
                icon = Icons.Rounded.Menu,
                arrowDirection = ArrowDirection.TOP_LEFT
            ),
            GuideStepMeta(
                id = OnboardingStepId.PROFILE,
                title = "Профиль и настройки",
                icon = Icons.Rounded.AccountCircle,
                arrowDirection = ArrowDirection.TOP_RIGHT
            ),
            GuideStepMeta(
                id = OnboardingStepId.DOCK,
                title = "Нижний док",
                icon = Icons.Rounded.ViewCarousel,
                arrowDirection = ArrowDirection.BOTTOM_CENTER
            ),
            GuideStepMeta(
                id = OnboardingStepId.UPDATES_VPN,
                title = "Обновления и VPN",
                icon = Icons.Rounded.SystemUpdate,
                arrowDirection = ArrowDirection.NONE
            ),
            GuideStepMeta(
                id = OnboardingStepId.DASHBOARD_TOUR,
                title = "Экскурсия по Главной",
                icon = Icons.Rounded.SpaceDashboard,
                arrowDirection = ArrowDirection.NONE
            ),
            GuideStepMeta(
                id = OnboardingStepId.ICON_PLACEMENT,
                title = "Иконки шапки и дока",
                icon = Icons.Rounded.DragIndicator,
                arrowDirection = ArrowDirection.NONE
            ),
            GuideStepMeta(
                id = OnboardingStepId.APPEARANCE,
                title = "Обои, шрифт и акцент",
                icon = Icons.Rounded.Palette,
                arrowDirection = ArrowDirection.NONE
            )
        )
    }

    var internalStepIndex by remember { mutableIntStateOf(initialStepIndex.coerceIn(0, steps.lastIndex)) }
    val currentStepIndex = (externalStepIndex ?: internalStepIndex).coerceIn(0, steps.lastIndex)
    val setStepIndex: (Int) -> Unit = { next ->
        val clamped = next.coerceIn(0, steps.lastIndex)
        internalStepIndex = clamped
        onStepIndexChange?.invoke(clamped)
    }
    val currentStep = steps[currentStepIndex]
    val isLastStep = currentStepIndex == steps.lastIndex
    val isExpressiveSkipStep = currentStepIndex >= 3

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant
    val themeReveal = LocalThemeReveal.current

    // Particle dissolve animation for the final hint
    var isDissolving by remember { mutableStateOf(false) }
    var bubbleBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    val dissolveDots = remember { buildCardDissolveDots(120) }
    val dissolveProgressAnim = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(isDissolving) {
        if (isDissolving) {
            dissolveProgressAnim.snapTo(0f)
            dissolveProgressAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing)
            )
            onDismiss()
        }
    }

    val finishWithDissolve: () -> Unit = {
        if (!isDissolving) {
            if (isLastStep && bubbleBoundsInRoot != Rect.Zero) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                isDissolving = true
            } else {
                onDismiss()
            }
        }
    }

    LaunchedEffect(currentStep.id) {
        if (currentStep.id == OnboardingStepId.DASHBOARD_TOUR ||
            currentStep.id == OnboardingStepId.ICON_PLACEMENT ||
            currentStep.id == OnboardingStepId.APPEARANCE
        ) {
            onEnsureDashboardTab()
        }
    }

    BackHandler {
        if (isDissolving) return@BackHandler
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (currentStepIndex > 0) {
            setStepIndex(currentStepIndex - 1)
        } else {
            onDismiss()
        }
    }

    // Soft breathing glow transition (no sharp wireframe border)
    val infiniteTransition = rememberInfiniteTransition(label = "spotlightGlowPulse")
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulseFactor"
    )

    // Smooth M3 Expressive spatial spring for spotlight morphing
    val spotlightSpring = spring<Float>(dampingRatio = 0.88f, stiffness = 360f)

    // Drag-and-drop state for Step 6 (ICON_PLACEMENT)
    var rootOriginInRoot by remember { mutableStateOf(Offset.Zero) }
    var draggedTool by remember { mutableStateOf<DraggableHeaderTool?>(null) }
    var dragFingerRoot by remember { mutableStateOf(Offset.Zero) }
    var hoveredZoneKey by remember { mutableStateOf<String?>(null) }
    val dropZoneBounds = remember { mutableStateMapOf<String, Rect>() }

    LaunchedEffect(currentStep.id) {
        if (currentStep.id != OnboardingStepId.ICON_PLACEMENT) {
            draggedTool = null
            hoveredZoneKey = null
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOriginInRoot = it.boundsInRoot().topLeft }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (draggedTool == null && !isDissolving) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isLastStep) finishWithDissolve() else setStepIndex(currentStepIndex + 1)
                    }
                }
            )
    ) {
        val screenWidthPx = with(density) { maxWidth.toPx() }
        val screenHeightPx = with(density) { maxHeight.toPx() }

        val hasSpotlightTarget = currentStep.id == OnboardingStepId.MENU ||
            currentStep.id == OnboardingStepId.PROFILE ||
            currentStep.id == OnboardingStepId.DOCK

        val spotlightStrength by animateFloatAsState(
            targetValue = if (hasSpotlightTarget) 1f else 0f,
            animationSpec = spring(dampingRatio = 1f, stiffness = 900f),
            label = "spotlightStrength"
        )

        val targetSpotlight: Pair<Rect, Float> = remember(
            currentStep.id, menuRect, profileRect, dockRect, screenWidthPx, screenHeightPx
        ) {
            with(density) {
                when (currentStep.id) {
                    OnboardingStepId.MENU -> {
                        val center = menuRect?.center ?: Offset(36.dp.toPx(), 68.dp.toPx())
                        val r = menuRect?.let { maxOf(it.width, it.height) / 2f + 10.dp.toPx() }
                            ?: 28.dp.toPx()
                        Rect(center.x - r, center.y - r, center.x + r, center.y + r) to r
                    }
                    OnboardingStepId.PROFILE -> {
                        val center = profileRect?.center ?: Offset(screenWidthPx - 36.dp.toPx(), 68.dp.toPx())
                        val r = profileRect?.let { maxOf(it.width, it.height) / 2f + 10.dp.toPx() }
                            ?: 28.dp.toPx()
                        Rect(center.x - r, center.y - r, center.x + r, center.y + r) to r
                    }
                    OnboardingStepId.DOCK -> {
                        val pad = 8.dp.toPx()
                        val left = (dockRect?.left ?: 16.dp.toPx()) - pad
                        val top = (dockRect?.top ?: (screenHeightPx - 110.dp.toPx())) - pad
                        val right = left + (dockRect?.width ?: (screenWidthPx - 32.dp.toPx())) + pad * 2f
                        val bottom = top + (dockRect?.height ?: 64.dp.toPx()) + pad * 2f
                        val corner = (bottom - top) / 2f
                        Rect(left, top, right, bottom) to corner
                    }
                    else -> {
                        val cx = screenWidthPx / 2f
                        val cy = screenHeightPx / 2f
                        Rect(cx - 2f, cy - 2f, cx + 2f, cy + 2f) to 2f
                    }
                }
            }
        }

        val animLeft by animateFloatAsState(targetSpotlight.first.left, spotlightSpring, label = "spotLeft")
        val animTop by animateFloatAsState(targetSpotlight.first.top, spotlightSpring, label = "spotTop")
        val animRight by animateFloatAsState(targetSpotlight.first.right, spotlightSpring, label = "spotRight")
        val animBottom by animateFloatAsState(targetSpotlight.first.bottom, spotlightSpring, label = "spotBottom")
        val animCorner by animateFloatAsState(targetSpotlight.second, spotlightSpring, label = "spotCorner")

        val dissolveVal = dissolveProgressAnim.value
        val backdropAlpha by animateFloatAsState(
            targetValue = when {
                isDissolving -> 0f
                currentStep.id == OnboardingStepId.APPEARANCE -> 0.42f
                currentStep.id == OnboardingStepId.DASHBOARD_TOUR -> 0.64f
                else -> 0.78f
            },
            animationSpec = tween(if (isDissolving) 420 else 320),
            label = "backdropAlpha"
        )

        // Spotlight Dim + Smooth Soft Multi-Tier Glow (no sharp wireframe border)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(alpha = 0.99f)
        ) {
            drawRect(color = Color(0xFF060911).copy(alpha = backdropAlpha))

            val spotWidth = (animRight - animLeft).coerceAtLeast(1f)
            val spotHeight = (animBottom - animTop).coerceAtLeast(1f)
            val spotCenter = Offset(animLeft + spotWidth / 2f, animTop + spotHeight / 2f)

            if (spotlightStrength > 0.01f) {
                val maxSpread = with(density) { (26f + 8f * pulseFactor).dp.toPx() }
                val layers = 14
                for (i in layers downTo 1) {
                    val t = i.toFloat() / layers.toFloat()
                    val expand = maxSpread * t
                    // Smooth Gaussian-like falloff outward from the spotlight edge
                    val falloff = exp(-t * t * 3.1f)
                    val layerAlpha = (0.14f + 0.08f * pulseFactor) * falloff * spotlightStrength
                    val blendColor = if (i % 2 == 0) primaryColor else tertiaryColor
                    drawRoundRect(
                        color = blendColor.copy(alpha = layerAlpha.coerceIn(0f, 0.32f)),
                        topLeft = Offset(animLeft - expand, animTop - expand),
                        size = Size(spotWidth + expand * 2f, spotHeight + expand * 2f),
                        cornerRadius = CornerRadius(animCorner + expand, animCorner + expand)
                    )
                }

                // Ambient radial bloom around the target center
                val haloRadius = (maxOf(spotWidth, spotHeight) * 0.85f + maxSpread * 1.4f).coerceAtLeast(1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = (0.28f + 0.10f * pulseFactor) * spotlightStrength),
                            tertiaryColor.copy(alpha = (0.12f + 0.05f * pulseFactor) * spotlightStrength),
                            Color.Transparent
                        ),
                        center = spotCenter,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = spotCenter
                )

                // Clear the cutout cleanly so the highlighted UI element shines natively with zero border clutter
                val clearW = spotWidth * spotlightStrength
                val clearH = spotHeight * spotlightStrength
                val clearLeft = spotCenter.x - clearW / 2f
                val clearTop = spotCenter.y - clearH / 2f
                val clearCorner = animCorner * spotlightStrength
                drawRoundRect(
                    color = Color.Transparent,
                    topLeft = Offset(clearLeft, clearTop),
                    size = Size(clearW, clearH),
                    cornerRadius = CornerRadius(clearCorner, clearCorner),
                    blendMode = BlendMode.Clear
                )
            }
        }

        // Interactive hit-target right over the spotlight cutout on Step 1 (Menu) and Step 2 (Profile)
        if (currentStep.id == OnboardingStepId.MENU || currentStep.id == OnboardingStepId.PROFILE) {
            val hitLeftDp = with(density) { animLeft.toDp() }
            val hitTopDp = with(density) { animTop.toDp() }
            val hitWidthDp = with(density) { (animRight - animLeft).coerceAtLeast(48f).toDp() }
            val hitHeightDp = with(density) { (animBottom - animTop).coerceAtLeast(48f).toDp() }
            Box(
                modifier = Modifier
                    .offset(x = hitLeftDp, y = hitTopDp)
                    .size(width = hitWidthDp, height = hitHeightDp)
                    .clip(CircleShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (currentStep.id == OnboardingStepId.MENU) {
                                onTriggerMenuClick()
                            } else {
                                onTriggerProfileClick()
                            }
                        },
                        onLongClick = {
                            if (currentStep.id == OnboardingStepId.MENU) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTriggerMenuLongClick()
                            }
                        }
                    )
            )
        }

        // Interactive Drop Zones for Step 6 (ICON_PLACEMENT)
        AnimatedVisibility(
            visible = currentStep.id == OnboardingStepId.ICON_PLACEMENT,
            enter = fadeIn(tween(240)),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Top drop zones (header left, menu, header right)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconPlacementDropZone(
                        zoneKey = "HEADER_LEFT",
                        title = "Влево",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        isDragging = draggedTool != null,
                        isHovered = hoveredZoneKey == "HEADER_LEFT",
                        hasSearch = searchPlacement == "HEADER_LEFT",
                        hasEvents = eventsFeedPlacement == "HEADER_LEFT",
                        onBoundsChanged = { dropZoneBounds["HEADER_LEFT"] = it },
                        onTap = {
                            when (draggedTool) {
                                DraggableHeaderTool.SEARCH -> onSelectSearchPlacement("HEADER_LEFT")
                                DraggableHeaderTool.EVENTS -> onSelectEventsFeedPlacement("HEADER_LEFT")
                                null -> Unit
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )

                    if (draggedTool == DraggableHeaderTool.EVENTS || draggedTool == null) {
                        IconPlacementDropZone(
                            zoneKey = "DRAWER",
                            title = if (isTopMenu) "Верх. меню" else "Бок. меню",
                            icon = Icons.Rounded.Menu,
                            isDragging = draggedTool == DraggableHeaderTool.EVENTS,
                            isHovered = hoveredZoneKey == "DRAWER",
                            hasSearch = false,
                            hasEvents = eventsFeedPlacement == "DRAWER",
                            onBoundsChanged = { dropZoneBounds["DRAWER"] = it },
                            onTap = {
                                if (draggedTool == DraggableHeaderTool.EVENTS) {
                                    onSelectEventsFeedPlacement("DRAWER")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    IconPlacementDropZone(
                        zoneKey = "HEADER_RIGHT",
                        title = "Вправо",
                        icon = Icons.AutoMirrored.Rounded.ArrowForward,
                        isDragging = draggedTool != null,
                        isHovered = hoveredZoneKey == "HEADER_RIGHT",
                        hasSearch = searchPlacement == "HEADER_RIGHT",
                        hasEvents = eventsFeedPlacement == "HEADER_PROFILE_LEFT",
                        onBoundsChanged = { dropZoneBounds["HEADER_RIGHT"] = it },
                        onTap = {
                            when (draggedTool) {
                                DraggableHeaderTool.SEARCH -> onSelectSearchPlacement("HEADER_RIGHT")
                                DraggableHeaderTool.EVENTS -> onSelectEventsFeedPlacement("HEADER_PROFILE_LEFT")
                                null -> Unit
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bottom drop zones: Dock + centered Trash Can ("Скрыть")
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconPlacementDropZone(
                        zoneKey = "DOCK",
                        title = "В нижнем доке",
                        icon = Icons.Rounded.ViewCarousel,
                        isDragging = draggedTool != null,
                        isHovered = hoveredZoneKey == "DOCK",
                        hasSearch = searchPlacement == "DOCK",
                        hasEvents = eventsFeedPlacement == "DOCK",
                        onBoundsChanged = { dropZoneBounds["DOCK"] = it },
                        onTap = {
                            when (draggedTool) {
                                DraggableHeaderTool.SEARCH -> onSelectSearchPlacement("DOCK")
                                DraggableHeaderTool.EVENTS -> onSelectEventsFeedPlacement("DOCK")
                                null -> Unit
                            }
                        },
                        modifier = Modifier.fillMaxWidth(0.75f)
                    )

                    // Centered Trash Can (like DashboardEditorDock)
                    val isOverTrash = hoveredZoneKey == "TRASH"
                    val trashBg by animateColorAsState(
                        targetValue = when {
                            isOverTrash -> MaterialTheme.colorScheme.error
                            draggedTool != null -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
                        label = "guideTrashBg"
                    )
                    val trashFg by animateColorAsState(
                        targetValue = when {
                            isOverTrash -> MaterialTheme.colorScheme.onError
                            draggedTool != null -> MaterialTheme.colorScheme.onErrorContainer
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = spring(dampingRatio = 1f, stiffness = 1600f),
                        label = "guideTrashFg"
                    )
                    val trashScale by animateFloatAsState(
                        targetValue = if (isOverTrash) 1.07f else 1f,
                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
                        label = "guideTrashScale"
                    )
                    Surface(
                        modifier = Modifier
                            .height(54.dp)
                            .graphicsLayer {
                                scaleX = trashScale
                                scaleY = trashScale
                            }
                            .onGloballyPositioned { coords ->
                                val r = coords.boundsInRoot()
                                val pad = with(density) { 14.dp.toPx() }
                                dropZoneBounds["TRASH"] = Rect(r.left - pad, r.top - pad, r.right + pad, r.bottom + pad)
                            },
                        shape = PillShape,
                        color = trashBg,
                        shadowElevation = 6.dp,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (draggedTool != null) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isOverTrash) Icons.Rounded.DeleteForever else Icons.Rounded.DeleteOutline,
                                contentDescription = "Скрыть иконку",
                                tint = trashFg,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isOverTrash -> "Отпустите, чтобы скрыть"
                                    draggedTool != null -> "Скрыть иконку"
                                    else -> "Корзина — перетащите сюда, чтобы скрыть"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = trashFg,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Card positioning math (morphs cleanly between top, bottom, and centered card)
        val targetCenterX = when (currentStep.id) {
            OnboardingStepId.MENU -> menuRect?.center?.x ?: with(density) { 36.dp.toPx() }
            OnboardingStepId.PROFILE -> profileRect?.center?.x ?: (screenWidthPx - with(density) { 36.dp.toPx() })
            else -> dockRect?.center?.x ?: (screenWidthPx / 2f)
        }
        val animArrowCenterX by animateFloatAsState(
            targetValue = targetCenterX - with(density) { 20.dp.toPx() },
            animationSpec = spotlightSpring,
            label = "arrowCenterX"
        )

        val topCardPadding by animateDpAsState(
            targetValue = when (currentStep.id) {
                OnboardingStepId.MENU -> menuRect?.let { with(density) { (it.bottom + 14.dp.toPx()).toDp() } } ?: 112.dp
                OnboardingStepId.PROFILE -> profileRect?.let { with(density) { (it.bottom + 14.dp.toPx()).toDp() } } ?: 112.dp
                else -> 0.dp
            },
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
            label = "topCardPadding"
        )

        val bottomCardPadding by animateDpAsState(
            targetValue = when (currentStep.id) {
                OnboardingStepId.DOCK -> dockRect?.let { with(density) { (screenHeightPx - it.top + 14.dp.toPx()).toDp() } } ?: 132.dp
                OnboardingStepId.APPEARANCE -> 28.dp
                else -> 0.dp
            },
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
            label = "bottomCardPadding"
        )

        val zoneMode = when (currentStep.id) {
            OnboardingStepId.MENU, OnboardingStepId.PROFILE -> 0 // Top
            OnboardingStepId.DOCK, OnboardingStepId.APPEARANCE -> 1 // Bottom
            else -> 2 // Center
        }

        val cardAlpha by animateFloatAsState(
            targetValue = if (draggedTool != null) 0.25f else 1f,
            animationSpec = tween(160),
            label = "dragCardFade"
        )
        val dissolveCardAlpha = if (isDissolving) (1f - (dissolveVal / 0.36f)).coerceIn(0f, 1f) else 1f
        val dissolveCardScale = if (isDissolving) 1f - 0.06f * (dissolveVal / 0.4f).coerceIn(0f, 1f) else 1f

        AnimatedContent(
            targetState = zoneMode,
            transitionSpec = {
                val dy = if (targetState > initialState) 1 else -1
                (fadeIn(tween(260)) + slideInVertically(spring(dampingRatio = 0.88f, stiffness = 380f)) { it / 8 * dy }) togetherWith
                    (fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 10 * dy })
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .graphicsLayer {
                    alpha = cardAlpha * dissolveCardAlpha
                    scaleX = dissolveCardScale
                    scaleY = dissolveCardScale
                },
            label = "cardZoneTransition"
        ) { mode ->
            val alignment = when (mode) {
                0 -> Alignment.TopCenter
                1 -> Alignment.BottomCenter
                else -> Alignment.Center
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentAlignment = alignment
            ) {
                val bubbleShape = SpeechBubbleShape(
                    arrowDirection = currentStep.arrowDirection,
                    arrowCenterXPx = animArrowCenterX,
                    cornerRadiusDp = 28.dp
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            top = if (mode == 0) topCardPadding else 0.dp,
                            bottom = if (mode == 1) bottomCardPadding else 0.dp
                        )
                        .onGloballyPositioned { coords ->
                            if (!isDissolving) {
                                bubbleBoundsInRoot = coords.boundsInRoot()
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        ),
                    shape = bubbleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                    tonalElevation = 6.dp,
                    shadowElevation = 14.dp,
                    border = BorderStroke(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                start = 20.dp,
                                end = 20.dp,
                                top = if (currentStep.arrowDirection == ArrowDirection.TOP_LEFT || currentStep.arrowDirection == ArrowDirection.TOP_RIGHT) 28.dp else 20.dp,
                                bottom = if (currentStep.arrowDirection == ArrowDirection.BOTTOM_CENTER) 28.dp else 20.dp
                            )
                    ) {
                        // Header Row: Step Counter Pill & Skip (subtle on steps 1-3, expressive from step 4 onward)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "Шаг ${currentStepIndex + 1} из ${steps.size}",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            AnimatedContent(
                                targetState = isExpressiveSkipStep,
                                transitionSpec = {
                                    (fadeIn(tween(200)) + scaleIn(initialScale = 0.9f)) togetherWith
                                        (fadeOut(tween(150)) + scaleOut(targetScale = 0.9f))
                                },
                                label = "skipButtonMorph"
                            ) { expressiveSkip ->
                                if (expressiveSkip) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            finishWithDissolve()
                                        },
                                        shape = PillShape,
                                        modifier = Modifier.defaultMinSize(minHeight = 36.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "Пропустить",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onDismiss()
                                        },
                                        shape = PillShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Пропустить",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Shared Axis X morphing step content
                        AnimatedContent(
                            targetState = currentStepIndex,
                            transitionSpec = {
                                val forward = targetState > initialState
                                val slideIn = slideInHorizontally(
                                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                                ) { width -> if (forward) width / 5 else -width / 5 }
                                val slideOut = slideOutHorizontally(
                                    animationSpec = tween(200, easing = FastOutSlowInEasing)
                                ) { width -> if (forward) -width / 5 else width / 5 }
                                (fadeIn(tween(240, delayMillis = 40)) + slideIn) togetherWith
                                    (fadeOut(tween(160)) + slideOut)
                            },
                            label = "stepContentTransition"
                        ) { stepIdx ->
                            val step = steps[stepIdx]
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = M3Cookie7Shape(8),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = step.icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Text(
                                        text = step.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                when (step.id) {
                                    OnboardingStepId.MENU -> {
                                        Text(
                                            text = if (isTopMenu) {
                                                "Нажмите слева вверху или потяните шапку вниз — откроются все разделы."
                                            } else {
                                                "Нажмите слева вверху или смахните от края — откроется боковое меню."
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        // Mandatory callout that the menu button can be held (long-pressed)
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.TouchApp,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Кнопку меню можно удерживать",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                    Text(
                                                        text = "Долгое нажатие открывает быстрые настройки главной, дока и меню.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "Стиль меню",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            val menuStyleOptions = remember {
                                                listOf(
                                                    "NEW" to "Верхнее (новое)",
                                                    "OLD" to "Боковое (старое)"
                                                )
                                            }
                                            val selectedMenu = menuStyleOptions.find { it.first == menuStyle } ?: menuStyleOptions.first()
                                            M3ExpandingIconToolbar(
                                                items = menuStyleOptions,
                                                selectedItem = selectedMenu,
                                                onItemSelected = { onSelectMenuStyle(it.first) },
                                                label = { it.second },
                                                icon = {
                                                    if (it.first == "NEW") Icons.Rounded.ViewStream else Icons.Rounded.Menu
                                                },
                                                useBackdropBlur = false,
                                                expandAllIfFits = true
                                            )
                                        }
                                    }

                                    OnboardingStepId.PROFILE -> {
                                        Text(
                                            text = "Справа вверху — профиль и настройки. Вверху экрана 6 вкладок:",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            GuideInfoMiniRow(
                                                badge = "Общее",
                                                text = "Аккаунт, дети, регион, обновления, VPN"
                                            )
                                            GuideInfoMiniRow(
                                                badge = "Вид",
                                                text = "Обои, цвета Monet, шрифты, док и меню"
                                            )
                                            GuideInfoMiniRow(
                                                badge = "Учёба",
                                                text = "Расчёт балла, цели GPA, периоды, кружки"
                                            )
                                            GuideInfoMiniRow(
                                                badge = "ИИ · Пуши · Виджеты",
                                                text = "Помощник ЦДЗ, уведомления, виджеты"
                                            )
                                        }
                                    }

                                    OnboardingStepId.DOCK -> {
                                        Text(
                                            text = "Переключайте вкладки касанием или свайпом по панели. Выберите стиль дока:",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        val dockOptions = remember {
                                            listOf(
                                                "CAPSULE" to "Стиль 1: Капсула",
                                                "CONNECTED" to "Стиль 2: Сегменты"
                                            )
                                        }
                                        val selectedDock = dockOptions.find { it.first == dockStyle } ?: dockOptions.first()
                                        M3ExpandingIconToolbar(
                                            items = dockOptions,
                                            selectedItem = selectedDock,
                                            onItemSelected = { onSelectDockStyle(it.first) },
                                            label = { it.second },
                                            icon = {
                                                if (it.first == "CAPSULE") Icons.Rounded.ViewCarousel else Icons.Rounded.ViewWeek
                                            },
                                            useBackdropBlur = false,
                                            expandAllIfFits = true
                                        )

                                        AnimatedVisibility(
                                            visible = dockStyle == "CAPSULE",
                                            enter = fadeIn() + expandVertically(),
                                            exit = fadeOut() + shrinkVertically()
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(
                                                    text = "Быстрая кнопка справа (повтор настроек)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                val actionOptions = remember {
                                                    listOf(
                                                        "SETTINGS" to "Настройки",
                                                        "SEARCH" to "Поиск",
                                                        "DRAWER" to "Меню",
                                                        "NONE" to "Скрыть"
                                                    )
                                                }
                                                val selectedRight = actionOptions.find { it.first == dockRightAction }
                                                    ?: actionOptions.first()
                                                M3SplitFilterButton(
                                                    items = actionOptions,
                                                    selectedItem = selectedRight,
                                                    onItemSelected = { onSelectDockRightAction(it.first) },
                                                    label = { it.second },
                                                    leadingIcon = Icons.Rounded.TouchApp,
                                                    useBackdropBlur = false,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }

                                    OnboardingStepId.UPDATES_VPN -> {
                                        Text(
                                            text = "Сборки выходят на GitHub и в @expressive_mesh. Автопроверка обновляет приложение в один тап.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        var updatesChecked by remember(initialUpdatesEnabled) {
                                            mutableStateOf(initialUpdatesEnabled)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SystemUpdate,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Автопроверка обновлений",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "Релизы с GitHub при запуске",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = updatesChecked,
                                                    onCheckedChange = {
                                                        updatesChecked = it
                                                        onUpdatesEnabledChange(it)
                                                    }
                                                )
                                            }
                                        }

                                        var vpnChecked by remember(bypassVpnEnabled) {
                                            mutableStateOf(bypassVpnEnabled)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.Top) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.VpnLock,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Text(
                                                        text = "Серверы МЭШ могут блокировать иностранные IP (клиентскую блокировку мы убрали). Лучше добавьте приложение в исключения VPN — встроенный обход может не сработать из-за TUN.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                        lineHeight = 18.sp
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Обход VPN (если без TUN)",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                                    )
                                                    Switch(
                                                        checked = vpnChecked,
                                                        onCheckedChange = {
                                                            vpnChecked = it
                                                            onBypassVpnChange(it)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OnboardingStepId.DASHBOARD_TOUR -> {
                                        Text(
                                            text = "На главной — уроки, домашка, средний балл и последние оценки.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            GuideInfoMiniRow(
                                                badge = "Детали",
                                                text = "Тап — урок/ДЗ/ЦДЗ; удержание балла — смена периода."
                                            )
                                            GuideInfoMiniRow(
                                                badge = "Блоки",
                                                text = "Удерживайте блок, чтобы двигать или удалить в корзину."
                                            )
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onOpenDashboardEditor()
                                            },
                                            shape = PillShape,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DashboardCustomize,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Настроить блоки главной")
                                        }
                                    }

                                    OnboardingStepId.ICON_PLACEMENT -> {
                                        Text(
                                            text = "Перетащите иконку в нужную зону или в корзину снизу, чтобы скрыть.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            DraggableToolChip(
                                                title = "Поиск",
                                                subtitle = placementLabel(searchPlacement, isTopMenu),
                                                icon = Icons.Rounded.Search,
                                                isDragging = draggedTool == DraggableHeaderTool.SEARCH,
                                                onDragStart = { startPos ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggedTool = DraggableHeaderTool.SEARCH
                                                    dragFingerRoot = startPos
                                                },
                                                onDragDelta = { delta ->
                                                    dragFingerRoot += delta
                                                    val hit = findHoveredZone(
                                                        posRoot = dragFingerRoot,
                                                        tool = DraggableHeaderTool.SEARCH,
                                                        bounds = dropZoneBounds
                                                    )
                                                    if (hit != hoveredZoneKey) {
                                                        hoveredZoneKey = hit
                                                        if (hit != null) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    when (hoveredZoneKey) {
                                                        "HEADER_LEFT" -> onSelectSearchPlacement("HEADER_LEFT")
                                                        "HEADER_RIGHT" -> onSelectSearchPlacement("HEADER_RIGHT")
                                                        "DOCK" -> onSelectSearchPlacement("DOCK")
                                                        "TRASH" -> onSelectSearchPlacement("HIDDEN")
                                                    }
                                                    if (hoveredZoneKey != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                    draggedTool = null
                                                    hoveredZoneKey = null
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )

                                            DraggableToolChip(
                                                title = "Лента событий",
                                                subtitle = placementLabel(eventsFeedPlacement, isTopMenu),
                                                icon = Icons.Rounded.Notifications,
                                                isDragging = draggedTool == DraggableHeaderTool.EVENTS,
                                                onDragStart = { startPos ->
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggedTool = DraggableHeaderTool.EVENTS
                                                    dragFingerRoot = startPos
                                                },
                                                onDragDelta = { delta ->
                                                    dragFingerRoot += delta
                                                    val hit = findHoveredZone(
                                                        posRoot = dragFingerRoot,
                                                        tool = DraggableHeaderTool.EVENTS,
                                                        bounds = dropZoneBounds
                                                    )
                                                    if (hit != hoveredZoneKey) {
                                                        hoveredZoneKey = hit
                                                        if (hit != null) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                },
                                                onDragEnd = {
                                                    when (hoveredZoneKey) {
                                                        "HEADER_LEFT" -> onSelectEventsFeedPlacement("HEADER_LEFT")
                                                        "HEADER_RIGHT" -> onSelectEventsFeedPlacement("HEADER_PROFILE_LEFT")
                                                        "DRAWER" -> onSelectEventsFeedPlacement("DRAWER")
                                                        "DOCK" -> onSelectEventsFeedPlacement("DOCK")
                                                        "TRASH" -> onSelectEventsFeedPlacement("HIDDEN")
                                                    }
                                                    if (hoveredZoneKey != null) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                    draggedTool = null
                                                    hoveredZoneKey = null
                                                },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }

                                    OnboardingStepId.APPEARANCE -> {
                                        Text(
                                            text = "Выберите обои, шрифт и акцентный цвет — изменения видны сразу.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            lineHeight = 20.sp
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FilledTonalButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onPickWallpaper()
                                                },
                                                shape = PillShape,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Wallpaper,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(if (wallpaperPath.isNullOrBlank()) "Выбрать обои" else "Сменить обои")
                                            }
                                            if (!wallpaperPath.isNullOrBlank()) {
                                                IconButton(onClick = onRemoveWallpaper) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Убрать обои",
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val fontContext = androidx.compose.ui.platform.LocalContext.current
                                            LaunchedEffect(fontContext) {
                                                ru.mesh.expressive.ui.theme.DownloadableFontManager.init(fontContext)
                                            }
                                            val fontDownloadStates by ru.mesh.expressive.ui.theme.DownloadableFontManager.states.collectAsState()
                                            val fontVersion by ru.mesh.expressive.ui.theme.DownloadableFontManager.fontVersion.collectAsState()
                                            Text(
                                                text = "Шрифт",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                items(APP_FONT_OPTIONS, key = { it.id }) { fontOpt ->
                                                    val dlState = if (fontOpt.isDownloadable) {
                                                        fontDownloadStates[fontOpt.id]
                                                            ?: ru.mesh.expressive.ui.theme.FontDownloadState.NotDownloaded
                                                    } else null
                                                    val isReady = !fontOpt.isDownloadable ||
                                                        dlState is ru.mesh.expressive.ui.theme.FontDownloadState.Downloaded
                                                    val isFontSelected = selectedFontId == fontOpt.id && isReady
                                                    val previewFamily = remember(fontOpt.id, fontVersion, dlState) {
                                                        if (isReady) fontFamilyForId(fontOpt.id) else null
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            if (isReady) {
                                                                onSelectFont(fontOpt.id)
                                                            } else if (dlState !is ru.mesh.expressive.ui.theme.FontDownloadState.Downloading) {
                                                                ru.mesh.expressive.ui.theme.DownloadableFontManager.downloadFont(
                                                                    fontContext,
                                                                    fontOpt
                                                                ) {
                                                                    onSelectFont(fontOpt.id)
                                                                }
                                                            }
                                                        },
                                                        shape = PillShape,
                                                        color = if (isFontSelected) {
                                                            MaterialTheme.colorScheme.primaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerLow
                                                        },
                                                        border = BorderStroke(
                                                            width = 1.dp,
                                                            color = if (isFontSelected) {
                                                                MaterialTheme.colorScheme.primary
                                                            } else {
                                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                                            }
                                                        )
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            when {
                                                                isFontSelected -> {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Check,
                                                                        contentDescription = null,
                                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                                dlState is ru.mesh.expressive.ui.theme.FontDownloadState.Downloading -> {
                                                                    CircularProgressIndicator(
                                                                        modifier = Modifier.size(14.dp),
                                                                        strokeWidth = 2.dp
                                                                    )
                                                                }
                                                                !isReady -> {
                                                                    Icon(
                                                                        imageVector = Icons.Rounded.Download,
                                                                        contentDescription = null,
                                                                        tint = MaterialTheme.colorScheme.primary,
                                                                        modifier = Modifier.size(14.dp)
                                                                    )
                                                                }
                                                            }
                                                            Text(
                                                                text = if (!isReady && fontOpt.approxSizeLabel != null) {
                                                                    "${fontOpt.displayName} (${fontOpt.approxSizeLabel})"
                                                                } else {
                                                                    fontOpt.displayName
                                                                },
                                                                style = MaterialTheme.typography.labelMedium.copy(
                                                                    fontFamily = previewFamily
                                                                ),
                                                                fontWeight = if (isFontSelected) FontWeight.Bold else FontWeight.Medium,
                                                                color = if (isFontSelected) {
                                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                                } else {
                                                                    MaterialTheme.colorScheme.onSurface
                                                                },
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                text = "Акцентный цвет",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            LazyRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                contentPadding = PaddingValues(vertical = 4.dp)
                                            ) {
                                                item(key = "MONET") {
                                                    OnboardingAccentSwatch(
                                                        label = "Monet",
                                                        selected = selectedAccentId == "MONET",
                                                        color = MaterialTheme.colorScheme.primary,
                                                        isMonet = true,
                                                        onClick = { origin ->
                                                            if (themeReveal != null) {
                                                                themeReveal.reveal(origin) { onSelectAccent("MONET", null) }
                                                            } else {
                                                                onSelectAccent("MONET", null)
                                                            }
                                                        }
                                                    )
                                                }
                                                if (wallpaperAccentArgb != null && !wallpaperPath.isNullOrBlank()) {
                                                    item(key = "WALLPAPER") {
                                                        OnboardingAccentSwatch(
                                                            label = "Обои",
                                                            selected = selectedAccentId == "WALLPAPER",
                                                            color = Color(wallpaperAccentArgb),
                                                            wallpaperPath = wallpaperPath,
                                                            onClick = { origin ->
                                                                if (themeReveal != null) {
                                                                    themeReveal.reveal(origin) { onSelectAccent("WALLPAPER", null) }
                                                                } else {
                                                                    onSelectAccent("WALLPAPER", null)
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                                items(PRESET_ACCENTS, key = { it.id }) { preset ->
                                                    OnboardingAccentSwatch(
                                                        label = preset.name,
                                                        selected = selectedAccentId == preset.id,
                                                        color = preset.seedColor,
                                                        onClick = { origin ->
                                                            if (themeReveal != null) {
                                                                themeReveal.reveal(origin) { onSelectAccent(preset.id, null) }
                                                            } else {
                                                                onSelectAccent(preset.id, null)
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable { onToggleLiquidGlass(!liquidGlassEnabled) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Liquid Glass",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Оптическое преломление по краям карточек и дока на обоях",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(12.dp))
                                                ExpressiveSwitch(
                                                    checked = liquidGlassEnabled,
                                                    onCheckedChange = onToggleLiquidGlass
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Step Pill Dots Indicator & Navigation Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                steps.indices.forEach { idx ->
                                    val isSelected = idx == currentStepIndex
                                    val dotWidth by animateDpAsState(
                                        targetValue = if (isSelected) 20.dp else 6.dp,
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 500f),
                                        label = "stepDotWidth_$idx"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(6.dp)
                                            .width(dotWidth)
                                            .clip(PillShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant
                                            )
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedVisibility(
                                    visible = currentStepIndex > 0,
                                    enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.9f),
                                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.9f)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (currentStepIndex > 0) setStepIndex(currentStepIndex - 1)
                                        },
                                        shape = PillShape,
                                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Назад", style = MaterialTheme.typography.labelLarge)
                                    }
                                }

                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(
                                            if (isLastStep) HapticFeedbackType.LongPress
                                            else HapticFeedbackType.TextHandleMove
                                        )
                                        if (isLastStep) {
                                            finishWithDissolve()
                                        } else {
                                            setStepIndex(currentStepIndex + 1)
                                        }
                                    },
                                    shape = PillShape,
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = if (isLastStep) "Готово" else "Далее",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = if (isLastStep) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating dragged tool ghost under user's finger in Step 6
        val activeDragTool = draggedTool
        if (currentStep.id == OnboardingStepId.ICON_PLACEMENT && activeDragTool != null) {
            val ghostWidthPx = with(density) { 128.dp.toPx() }
            val ghostHeightPx = with(density) { 48.dp.toPx() }
            val localOffset = IntOffset(
                x = (dragFingerRoot.x - rootOriginInRoot.x - ghostWidthPx / 2f).roundToInt(),
                y = (dragFingerRoot.y - rootOriginInRoot.y - ghostHeightPx / 2f).roundToInt()
            )
            val isTrash = hoveredZoneKey == "TRASH"
            val ghostBg by animateColorAsState(
                targetValue = if (isTrash) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                animationSpec = spring(dampingRatio = 1f, stiffness = 1400f),
                label = "ghostToolBg"
            )
            val ghostFg by animateColorAsState(
                targetValue = if (isTrash) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                animationSpec = spring(dampingRatio = 1f, stiffness = 1400f),
                label = "ghostToolFg"
            )
            Surface(
                modifier = Modifier
                    .offset { localOffset }
                    .size(width = 128.dp, height = 48.dp)
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                    },
                shape = PillShape,
                color = ghostBg,
                shadowElevation = 12.dp,
                border = BorderStroke(1.5.dp, ghostFg.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (activeDragTool == DraggableHeaderTool.SEARCH) Icons.Rounded.Search else Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = ghostFg,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (activeDragTool == DraggableHeaderTool.SEARCH) "Поиск" else "Лента",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ghostFg,
                        maxLines = 1
                    )
                }
            }
        }

        // Dissolve-into-dots particle layer when closing the final hint
        if (isDissolving && bubbleBoundsInRoot != Rect.Zero) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val rectLeft = bubbleBoundsInRoot.left - rootOriginInRoot.x
                val rectTop = bubbleBoundsInRoot.top - rootOriginInRoot.y
                val rectW = bubbleBoundsInRoot.width
                val rectH = bubbleBoundsInRoot.height
                val p = dissolveVal
                dissolveDots.forEach { dot ->
                    val localT = ((p - dot.delayFraction) / (1f - dot.delayFraction)).coerceIn(0f, 1f)
                    if (localT > 0f && localT < 1f) {
                        val easeOut = 1f - (1f - localT) * (1f - localT)
                        val fadeInDot = (localT / 0.14f).coerceIn(0f, 1f)
                        val fadeOutDot = (1f - ((localT - 0.35f) / 0.65f).coerceIn(0f, 1f))
                        val alpha = fadeInDot * fadeOutDot
                        if (alpha > 0.01f) {
                            val swirlX = sin(localT * 4f + dot.swirlPhase) * with(density) { 10.dp.toPx() } * localT
                            val x = rectLeft + dot.normX * rectW + with(density) { dot.vxDp.dp.toPx() } * easeOut + swirlX
                            val y = rectTop + dot.normY * rectH + with(density) { dot.vyDp.dp.toPx() } * easeOut
                            val r = with(density) { dot.radiusDp.dp.toPx() } * (1f - 0.55f * localT)
                            val dotColor = when (dot.colorSlot) {
                                0 -> primaryColor
                                1 -> primaryContainerColor
                                2 -> tertiaryColor
                                else -> surfaceVariantColor
                            }
                            drawCircle(
                                color = dotColor.copy(alpha = alpha * 0.92f),
                                radius = r.coerceAtLeast(1f),
                                center = Offset(x, y)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideInfoMiniRow(
    badge: String,
    text: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = PillShape,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun IconPlacementDropZone(
    @Suppress("UNUSED_PARAMETER") zoneKey: String,
    title: String,
    icon: ImageVector,
    isDragging: Boolean,
    isHovered: Boolean,
    hasSearch: Boolean,
    hasEvents: Boolean,
    onBoundsChanged: (Rect) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = when {
            isHovered -> MaterialTheme.colorScheme.primaryContainer
            isDragging -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 1200f),
        label = "dropZoneBg"
    )
    val fg by animateColorAsState(
        targetValue = when {
            isHovered -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(dampingRatio = 1f, stiffness = 1200f),
        label = "dropZoneFg"
    )
    val scale by animateFloatAsState(
        targetValue = if (isHovered) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 600f),
        label = "dropZoneScale"
    )

    Surface(
        modifier = modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onGloballyPositioned { coords ->
                onBoundsChanged(coords.boundsInRoot())
            }
            .clip(PillShape)
            .clickable(onClick = onTap),
        shape = PillShape,
        color = bg,
        shadowElevation = if (isHovered) 6.dp else 2.dp,
        border = BorderStroke(
            width = if (isHovered) 2.dp else 1.dp,
            color = when {
                isHovered -> MaterialTheme.colorScheme.primary
                isDragging -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasSearch) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (hasEvents) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun DraggableToolChip(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isDragging: Boolean,
    onDragStart: (Offset) -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var chipOriginRoot by remember { mutableStateOf(Offset.Zero) }
    val alphaVal by animateFloatAsState(
        targetValue = if (isDragging) 0.35f else 1f,
        animationSpec = tween(150),
        label = "toolChipAlpha"
    )
    Surface(
        modifier = modifier
            .graphicsLayer { alpha = alphaVal }
            .onGloballyPositioned { chipOriginRoot = it.boundsInRoot().topLeft }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { localPos ->
                        onDragStart(chipOriginRoot + localPos)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                )
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun OnboardingAccentSwatch(
    label: String,
    selected: Boolean,
    color: Color,
    isMonet: Boolean = false,
    wallpaperPath: String? = null,
    onClick: (Offset?) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var centerInRoot by remember { mutableStateOf<Offset?>(null) }
    val cornerRadius by animateDpAsState(
        targetValue = if (selected) 13.dp else 21.dp,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
        label = "onboardingSwatchCorner"
    )
    val ringColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
        label = "onboardingSwatchRing"
    )
    val innerShape = RoundedCornerShape(cornerRadius)
    val ringShape = RoundedCornerShape(cornerRadius + 3.dp)
    val checkTint = if (color.luminance() > 0.5f) Color.Black else Color.White

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .border(2.dp, ringColor, ringShape)
                .padding(3.dp)
                .onGloballyPositioned { centerInRoot = it.boundsInRoot().center }
                .clip(innerShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick(centerInRoot)
                },
            contentAlignment = Alignment.Center
        ) {
            if (isMonet) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.sweepGradient(
                                listOf(
                                    Color(0xFF8AB4F8),
                                    Color(0xFFC58AF9),
                                    Color(0xFFF28B82),
                                    Color(0xFFFDD663),
                                    Color(0xFF81C995),
                                    Color(0xFF8AB4F8)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.AutoAwesome,
                        contentDescription = label,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (!wallpaperPath.isNullOrBlank()) {
                AsyncImage(
                    model = java.io.File(wallpaperPath),
                    contentDescription = label,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = label,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(color),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = label,
                            tint = checkTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun findHoveredZone(
    posRoot: Offset,
    tool: DraggableHeaderTool,
    bounds: Map<String, Rect>
): String? {
    val allowedKeys = if (tool == DraggableHeaderTool.SEARCH) {
        listOf("TRASH", "HEADER_LEFT", "HEADER_RIGHT", "DOCK")
    } else {
        listOf("TRASH", "HEADER_LEFT", "DRAWER", "HEADER_RIGHT", "DOCK")
    }
    return allowedKeys.firstOrNull { key ->
        bounds[key]?.contains(posRoot) == true
    }
}

private fun placementLabel(placement: String, isTopMenu: Boolean): String = when (placement) {
    "DOCK" -> "В доке"
    "HEADER_LEFT" -> "Слева в шапке"
    "HEADER_RIGHT", "HEADER_PROFILE_LEFT" -> "Справа в шапке"
    "DRAWER" -> if (isTopMenu) "Верхнее меню" else "Боковое меню"
    "HIDDEN" -> "Скрыта"
    else -> "В шапке"
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step1 Light")
@Composable
private fun OnboardingGuideLightPreview() {
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            menuRect = Rect(16f, 110f, 128f, 222f),
            initialStepIndex = 0,
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step1 Dark")
@Composable
private fun OnboardingGuideDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            menuRect = Rect(16f, 110f, 128f, 222f),
            initialStepIndex = 0,
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step3 Dock Dark")
@Composable
private fun OnboardingGuideStep3DarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            dockRect = Rect(32f, 1800f, 1048f, 1980f),
            initialStepIndex = 2,
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step4 UpdatesVPN Dark")
@Composable
private fun OnboardingGuideStep4DarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            initialStepIndex = 3,
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step6 Icons Dark")
@Composable
private fun OnboardingGuideStep6DarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            initialStepIndex = 5,
            onDismiss = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 915, name = "Onboarding Step7 Appearance Dark")
@Composable
private fun OnboardingGuideStep7DarkPreview() {
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        OnboardingGuideOverlay(
            initialStepIndex = 6,
            onDismiss = {}
        )
    }
}
