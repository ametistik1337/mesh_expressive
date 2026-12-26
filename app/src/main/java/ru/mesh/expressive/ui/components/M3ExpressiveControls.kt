package ru.mesh.expressive.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme

/**
 * M3 Expressive Expanding Icon Toolbar (Вариант A).
 * - Внешний трей: CircleShape (высота 50dp -> R_outer = 25dp), padding = 4dp
 * - Концентрические углы: R_inner = 25dp - 4dp = 21dp на внешних краях (зазор ровно 4dp по всей дуге)
 * - Плавная 120fps пружинная анимация через BoxWithConstraints + animateFloatAsState (БЕЗ animateContentSize/weight-конфликтов)
 * - Фиксированный бюджет ширины активной вкладки: крайние иконки стоят на месте при переключении
 */
@Composable
fun <T> M3ExpandingIconToolbar(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    label: (T) -> String,
    icon: (T) -> ImageVector,
    modifier: Modifier = Modifier,
    showIndicatorDot: ((T) -> Boolean)? = null,
    useBackdropBlur: Boolean = !LocalInsideBlurredContainer.current,
    expandAllIfFits: Boolean = false
) {
    if (items.isEmpty()) return

    val haptic = LocalHapticFeedback.current
    val trayShape = CircleShape
    val trayPadding = 4.dp
    val itemHeight = 42.dp
    val gap = 4.dp
    val outerCorner = 21.dp // 25dp - 4dp = 21dp (строгая концентричность)
    val innerSplitCorner = 14.dp
    val useEqualExpandedMode = expandAllIfFits && items.size <= 3

    Surface(
        shape = trayShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .then(if (useBackdropBlur) Modifier.cardBackdropBlur(trayShape) else Modifier)
    ) {
        if (useEqualExpandedMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(trayPadding),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = item == selectedItem
                    val isFirst = index == 0
                    val isLast = index == items.lastIndex
                    val itemShape = RoundedCornerShape(
                        topStart = if (isFirst) outerCorner else innerSplitCorner,
                        bottomStart = if (isFirst) outerCorner else innerSplitCorner,
                        topEnd = if (isLast) outerCorner else innerSplitCorner,
                        bottomEnd = if (isLast) outerCorner else innerSplitCorner
                    )
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                        },
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                        label = "exp_eq_bg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = 700f),
                        label = "exp_eq_fg"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    val (morphShape, pressProgress) = rememberM3PressMorphShape(
                        interactionSource = interactionSource,
                        baseShape = itemShape
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(itemHeight)
                            .graphicsLayer {
                                val p = pressProgress.value.coerceIn(0f, 1.15f)
                                val s = 1f - 0.03f * p
                                scaleX = s
                                scaleY = s
                            }
                            .clip(morphShape)
                            .background(bgColor, morphShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onItemSelected(item)
                                }
                            }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon(item),
                                contentDescription = label(item),
                                tint = fgColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = label(item),
                                style = MaterialTheme.typography.labelLarge,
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
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(trayPadding)
            ) {
                val n = items.size
                val totalGap = gap * (n - 1)
                val baseInactiveW = if (n >= 6) 40.dp else 42.dp
                val fitInactiveW = ((maxWidth - totalGap) / n).coerceAtMost(baseInactiveW)
                val extraW = (maxWidth - totalGap - fitInactiveW * n).coerceAtLeast(0.dp)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = item == selectedItem
                        val expandFrac by animateFloatAsState(
                            targetValue = if (isSelected) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f),
                            label = "exp_toolbar_frac"
                        )
                        val clampedFrac = expandFrac.coerceIn(0f, 1.06f)
                        val itemWidth = fitInactiveW + extraW * clampedFrac
                        val labelAlpha = ((expandFrac - 0.12f) / 0.58f).coerceIn(0f, 1f)

                        val itemShape = CircleShape // 42dp -> 21dp, строго концентрично трею 50dp/4dp -> 21dp
                        val bgColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f)
                            },
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = 620f),
                            label = "exp_toolbar_bg"
                        )
                        val fgColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = 620f),
                            label = "exp_toolbar_fg"
                        )

                        val interactionSource = remember { MutableInteractionSource() }
                        val (morphShape, pressProgress) = rememberM3PressMorphShape(
                            interactionSource = interactionSource,
                            baseShape = itemShape
                        )

                        Box(
                            modifier = Modifier
                                .width(itemWidth)
                                .height(itemHeight)
                                .graphicsLayer {
                                    val p = pressProgress.value.coerceIn(0f, 1.15f)
                                    val s = 1f - 0.03f * p
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(morphShape)
                                .background(bgColor, morphShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null
                                ) {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onItemSelected(item)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(horizontal = 8.dp)
                                    .clipToBounds(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon(item),
                                    contentDescription = label(item),
                                    tint = fgColor,
                                    modifier = Modifier.size(if (isSelected) 18.dp else 20.dp)
                                )
                                if (labelAlpha > 0.01f) {
                                    Spacer(modifier = Modifier.width(6.dp * clampedFrac.coerceAtMost(1f)))
                                    Text(
                                        text = label(item),
                                        style = if (n >= 5) {
                                            MaterialTheme.typography.labelMedium
                                        } else {
                                            MaterialTheme.typography.labelLarge
                                        },
                                        fontWeight = FontWeight.Bold,
                                        color = fgColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.graphicsLayer { alpha = labelAlpha }
                                    )
                                }
                            }

                            if (showIndicatorDot != null && showIndicatorDot(item) && !isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 6.dp, end = 6.dp)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private class BelowAnchorPopupPositionProvider(
    private val verticalMarginPx: Int,
    private val horizontalScreenMarginPx: Int,
    private val onFlippedAbove: (Boolean) -> Unit
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val spaceBelow = windowSize.height - anchorBounds.bottom - verticalMarginPx
        val spaceAbove = anchorBounds.top - verticalMarginPx
        val openAbove = spaceBelow < popupContentSize.height && spaceAbove > spaceBelow
        onFlippedAbove(openAbove)

        val y = if (openAbove) {
            (anchorBounds.top - popupContentSize.height - verticalMarginPx)
                .coerceAtLeast(verticalMarginPx)
        } else {
            (anchorBounds.bottom + verticalMarginPx)
                .coerceAtMost((windowSize.height - popupContentSize.height - verticalMarginPx).coerceAtLeast(0))
        }

        val maxX = (windowSize.width - popupContentSize.width - horizontalScreenMarginPx)
            .coerceAtLeast(horizontalScreenMarginPx)
        val x = anchorBounds.left.coerceIn(horizontalScreenMarginPx, maxX)
        return IntOffset(x, y)
    }
}

/**
 * M3 Expressive Split Filter Button + кастомный Popup с spring-анимацией (Фильтр 3).
 * - Полностью непрозрачный фон surfaceContainerHigh.copy(alpha = 1f) без артефактов LocalAbsoluteTonalElevation
 * - Невыбранные строки рисуются напрямую на фоне контейнера (без чужих серых плашек при hasWallpaper = true)
 * - Строгая концентричность углов: контейнер 24dp, padding 6dp, строка 18dp (24 - 6 = 18dp)
 * - Позиционирование строго под кнопкой (авто-флип вверх только если реально не хватает места снизу)
 * - Выравнивание всех названий по левому краю, галочка справа рядом со счётчиком
 */
@Composable
fun <T> M3SplitFilterButton(
    items: List<T>,
    selectedItem: T,
    onItemSelected: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    count: ((T) -> Int?)? = null,
    subtitle: ((T) -> String?)? = null,
    leadingIcon: ImageVector = Icons.Rounded.FilterList,
    isActiveFilter: Boolean = false,
    onReset: (() -> Unit)? = null,
    resetLabel: String = "Сбросить",
    trailingInfo: String? = null,
    useBackdropBlur: Boolean = !LocalInsideBlurredContainer.current,
    compact: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    var flippedAbove by remember { mutableStateOf(false) }
    val transitionState = remember { MutableTransitionState(false) }
    transitionState.targetState = expanded

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = 620f),
        label = "split_filter_arrow"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isActiveFilter) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 750f),
        label = "split_filter_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActiveFilter) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 750f),
        label = "split_filter_fg"
    )

    val btnHeight = if (compact) 34.dp else 38.dp
    val leftShape = RoundedCornerShape(
        topStart = CornerSize(50),
        bottomStart = CornerSize(50),
        topEnd = CornerSize(6.dp),
        bottomEnd = CornerSize(6.dp)
    )
    val rightShape = RoundedCornerShape(
        topStart = CornerSize(6.dp),
        bottomStart = CornerSize(6.dp),
        topEnd = CornerSize(50),
        bottomEnd = CornerSize(50)
    )

    val popupPositionProvider = remember(density) {
        val gapPx = with(density) { 8.dp.roundToPx() }
        val sidePx = with(density) { 16.dp.roundToPx() }
        BelowAnchorPopupPositionProvider(
            verticalMarginPx = gapPx,
            horizontalScreenMarginPx = sidePx,
            onFlippedAbove = { flippedAbove = it }
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                val leftInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = !expanded
                    },
                    interactionSource = leftInteraction,
                    shape = leftShape,
                    color = containerColor,
                    modifier = Modifier
                        .height(btnHeight)
                        .then(if (useBackdropBlur && !isActiveFilter) Modifier.cardBackdropBlur(leftShape) else Modifier)
                ) {
                    Row(
                        modifier = Modifier.padding(
                            start = if (compact) 11.dp else 13.dp,
                            end = if (compact) 9.dp else 11.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = contentColor,
                            modifier = Modifier.size(if (compact) 15.dp else 16.dp)
                        )
                        Text(
                            text = label(selectedItem),
                            style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                            fontWeight = if (isActiveFilter) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 185.dp)
                        )
                        val selectedCount = count?.invoke(selectedItem)
                        if (selectedCount != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(
                                        if (isActiveFilter) {
                                            contentColor.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 1f)
                                        }
                                    )
                                    .padding(horizontal = 6.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selectedCount.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActiveFilter) contentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val rightInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = !expanded
                    },
                    interactionSource = rightInteraction,
                    shape = rightShape,
                    color = containerColor,
                    modifier = Modifier
                        .height(btnHeight)
                        .width(if (compact) 30.dp else 34.dp)
                        .then(if (useBackdropBlur && !isActiveFilter) Modifier.cardBackdropBlur(rightShape) else Modifier)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Открыть фильтр",
                            tint = contentColor,
                            modifier = Modifier
                                .size(if (compact) 16.dp else 18.dp)
                                .rotate(arrowRotation)
                        )
                    }
                }
            }

            if (transitionState.currentState || transitionState.targetState) {
                Popup(
                    popupPositionProvider = popupPositionProvider,
                    onDismissRequest = { expanded = false },
                    properties = PopupProperties(
                        focusable = true,
                        clippingEnabled = true
                    )
                ) {
                    val transition = updateTransition(transitionState, label = "exp_popup_menu")
                    val alpha by transition.animateFloat(
                        transitionSpec = {
                            if (false isTransitioningTo true) tween(140) else tween(110)
                        },
                        label = "exp_popup_alpha"
                    ) { if (it) 1f else 0f }
                    val scale by transition.animateFloat(
                        transitionSpec = {
                            if (false isTransitioningTo true) {
                                spring(dampingRatio = 0.84f, stiffness = 560f)
                            } else {
                                tween(110)
                            }
                        },
                        label = "exp_popup_scale"
                    ) { if (it) 1f else 0.90f }
                    val translateY by transition.animateFloat(
                        transitionSpec = {
                            if (false isTransitioningTo true) {
                                spring(dampingRatio = 0.86f, stiffness = 560f)
                            } else {
                                tween(110)
                            }
                        },
                        label = "exp_popup_ty"
                    ) { if (it) 0f else if (flippedAbove) 14f else -14f }

                    val menuShape = RoundedCornerShape(24.dp)
                    val rowShape = RoundedCornerShape(18.dp) // 24dp - 6dp = 18dp (концентричность)
                    val menuBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
                    val selectedRowBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
                    val selectedRowFg = MaterialTheme.colorScheme.onPrimaryContainer
                    val normalRowFg = MaterialTheme.colorScheme.onSurface
                    val mutedRowFg = MaterialTheme.colorScheme.onSurfaceVariant

                    Surface(
                        shape = menuShape,
                        color = menuBg,
                        tonalElevation = 0.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .widthIn(min = 220.dp, max = 320.dp)
                            .graphicsLayer {
                                this.alpha = alpha
                                this.scaleX = 0.94f + 0.06f * scale
                                this.scaleY = scale
                                this.translationY = translateY
                                this.transformOrigin = TransformOrigin(
                                    pivotFractionX = 0.18f,
                                    pivotFractionY = if (flippedAbove) 1f else 0f
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .heightIn(max = 316.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            items.forEach { item ->
                                val isSel = item == selectedItem
                                val itemSub = subtitle?.invoke(item)
                                val itemCnt = count?.invoke(item)

                                // Box вместо Surface: исключает баг Compose tonalElevation при surface = Color.Transparent
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(if (isSel) selectedRowBg else Color.Transparent, rowShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onItemSelected(item)
                                            expanded = false
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = label(item),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSel) selectedRowFg else normalRowFg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!itemSub.isNullOrBlank()) {
                                                Text(
                                                    text = itemSub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isSel) {
                                                        selectedRowFg.copy(alpha = 0.78f)
                                                    } else {
                                                        mutedRowFg
                                                    },
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (itemCnt != null) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSel) {
                                                            selectedRowFg.copy(alpha = 0.16f)
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 1f)
                                                        }
                                                    )
                                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = itemCnt.toString(),
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isSel) selectedRowFg else mutedRowFg
                                                )
                                            }
                                        }
                                        if (isSel) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = selectedRowFg,
                                                modifier = Modifier.size(18.dp)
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

        AnimatedVisibility(
            visible = isActiveFilter && onReset != null,
            enter = fadeIn(spring(stiffness = 700f)) + expandHorizontally(),
            exit = fadeOut(spring(stiffness = 800f)) + shrinkHorizontally()
        ) {
            val resetShape = CircleShape
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReset?.invoke()
                },
                shape = resetShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .height(btnHeight)
                    .then(if (useBackdropBlur) Modifier.cardBackdropBlur(resetShape) else Modifier)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = resetLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = resetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        if (!trailingInfo.isNullOrBlank()) {
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = trailingInfo,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/**
 * M3 Expressive Tonal Morph Toggle Chip (замена рамочного FilterChip для мультивыбора).
 * Без M2-рамок: при выборе меняет форму (Pill <-> Squircle 12dp) и тональную заливку.
 */
@Composable
fun M3ExpressiveToggleChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    showCheckmark: Boolean = true,
    count: Int? = null,
    enabled: Boolean = true,
    shapeWhenSelected: Shape = RoundedCornerShape(12.dp),
    shapeWhenUnselected: Shape = CircleShape
) {
    val haptic = LocalHapticFeedback.current
    val bgColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f)
            selected -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 750f),
        label = "exp_toggle_chip_bg"
    )
    val fgColor by animateColorAsState(
        targetValue = when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            selected -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 750f),
        label = "exp_toggle_chip_fg"
    )
    val targetShape = if (selected) shapeWhenSelected else shapeWhenUnselected

    Surface(
        onClick = {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled,
        shape = targetShape,
        color = bgColor,
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected && showCheckmark) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(15.dp)
                )
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fgColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = fgColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = fgColor.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "M3 Expressive Controls Dark")
@Composable
private fun M3ExpressiveControlsDarkPreview() {
    val tabs = listOf(
        "Общее" to Icons.Rounded.Settings,
        "Вид" to Icons.Rounded.Palette,
        "Учёба" to Icons.Rounded.School,
        "ИИ" to Icons.Rounded.AutoAwesome,
        "Уведомления" to Icons.Rounded.Notifications,
        "Виджеты" to Icons.Rounded.Widgets
    )
    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                M3ExpandingIconToolbar(
                    items = tabs,
                    selectedItem = tabs[4],
                    onItemSelected = {},
                    label = { it.first },
                    icon = { it.second },
                    useBackdropBlur = false
                )
                M3SplitFilterButton(
                    items = listOf("Все" to 24, "Контрольная" to 5, "Тест" to 6),
                    selectedItem = "Контрольная" to 5,
                    onItemSelected = {},
                    label = { it.first },
                    count = { it.second },
                    isActiveFilter = true,
                    onReset = {},
                    trailingInfo = "5 оц.",
                    useBackdropBlur = false
                )
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 412, name = "M3 Expressive Controls Light")
@Composable
private fun M3ExpressiveControlsLightPreview() {
    val tabs = listOf(
        "Общее" to Icons.Rounded.Settings,
        "Вид" to Icons.Rounded.Palette,
        "Учёба" to Icons.Rounded.School,
        "ИИ" to Icons.Rounded.AutoAwesome,
        "Уведомления" to Icons.Rounded.Notifications,
        "Виджеты" to Icons.Rounded.Widgets
    )
    MeshExpressiveTheme(darkTheme = false, dynamicColor = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                M3ExpandingIconToolbar(
                    items = tabs,
                    selectedItem = tabs[1],
                    onItemSelected = {},
                    label = { it.first },
                    icon = { it.second },
                    useBackdropBlur = false
                )
                M3SplitFilterButton(
                    items = listOf("Все" to 24, "Контрольная" to 5, "Тест" to 6),
                    selectedItem = "Контрольная" to 5,
                    onItemSelected = {},
                    label = { it.first },
                    count = { it.second },
                    isActiveFilter = true,
                    onReset = {},
                    trailingInfo = "5 оц.",
                    useBackdropBlur = false
                )
            }
        }
    }
}
