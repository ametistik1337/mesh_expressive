package ru.mesh.expressive.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.viewmodel.MainTab
import ru.mesh.expressive.util.ProfileNameFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

data class NavMenuEntry(
    val tab: MainTab,
    val label: String,
    val icon: ImageVector
)

data class NavMenuSection(
    val title: String?,
    val entries: List<NavMenuEntry>
)

@Stable
class TopPullMenuState(
    initialFallbackHeightPx: Float = 1400f
) {
    val heightAnim = Animatable(0f)
    var maxPanelHeightPx by mutableFloatStateOf(initialFallbackHeightPx)
    var isDragging by mutableStateOf(false)
    var pendingOpen by mutableStateOf(false)
    var hasMeasured by mutableStateOf(false)
    var crossedThresholdHaptic by mutableStateOf(false)

    val currentHeightPx: Float
        get() = heightAnim.value.coerceAtLeast(0f)

    val progress: Float
        get() = (currentHeightPx / maxPanelHeightPx.coerceAtLeast(1f)).coerceIn(0f, 1.15f)

    val isVisible: Boolean
        get() = currentHeightPx > 1f || isDragging || pendingOpen

    val isOpen: Boolean
        get() = currentHeightPx >= maxPanelHeightPx * 0.4f || pendingOpen

    fun applyRubberBandHeight(rawHeightPx: Float, maxOverscrollPx: Float): Float {
        if (rawHeightPx <= maxPanelHeightPx) {
            return rawHeightPx.coerceAtLeast(0f)
        }
        val extra = rawHeightPx - maxPanelHeightPx
        val damped = (extra * 0.24f).coerceAtMost(maxOverscrollPx)
        return maxPanelHeightPx + damped
    }

    suspend fun open() {
        pendingOpen = true
        if (hasMeasured) {
            pendingOpen = false
            heightAnim.animateTo(
                targetValue = maxPanelHeightPx,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f)
            )
        }
    }

    suspend fun close() {
        pendingOpen = false
        isDragging = false
        heightAnim.animateTo(
            targetValue = 0f,
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 540f)
        )
    }

    suspend fun settle(velocityY: Float) {
        isDragging = false
        pendingOpen = false
        val thresholdPx = maxPanelHeightPx * 0.28f
        val shouldOpen = velocityY > 520f || (velocityY >= -360f && currentHeightPx >= thresholdPx)
        if (shouldOpen) {
            heightAnim.animateTo(
                targetValue = maxPanelHeightPx,
                initialVelocity = velocityY.coerceAtLeast(0f),
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f)
            )
        } else {
            heightAnim.animateTo(
                targetValue = 0f,
                initialVelocity = velocityY.coerceAtMost(0f),
                animationSpec = spring(dampingRatio = 0.92f, stiffness = 540f)
            )
        }
    }
}

@Composable
fun rememberTopPullMenuState(): TopPullMenuState {
    return remember { TopPullMenuState() }
}

/**
 * Вешает на хедер (TopAppBar) вертикальный жест вытягивания верхнего меню вниз,
 * сохраняя обычные тапы на кнопки в шапке.
 */
fun Modifier.pullDownTopMenuFromHeader(
    enabled: Boolean,
    state: TopPullMenuState,
    coroutineScope: CoroutineScope,
    haptic: HapticFeedback,
    rampDistancePx: Float,
    maxOverscrollPx: Float
): Modifier {
    if (!enabled) return this
    return this.pointerInput(state, enabled, rampDistancePx, maxOverscrollPx) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val startPos = down.position
            val heightAtStart = state.currentHeightPx
            var lastLocalY = startPos.y
            var lastHeight = heightAtStart
            var accumulatedDx = 0f
            var accumulatedDy = 0f
            var startedDrag = false
            var lastEventTime = down.uptimeMillis
            val velocityTracker = VelocityTracker()
            velocityTracker.addPosition(down.uptimeMillis, startPos)

            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                if (change == null || !change.pressed) {
                    if (startedDrag) {
                        val velY = velocityTracker.calculateVelocity().y
                        coroutineScope.launch { state.settle(velY) }
                    }
                    break
                }

                val curHeight = state.currentHeightPx
                val stepDy = (change.position.y - lastLocalY) + (curHeight - lastHeight)
                lastLocalY = change.position.y
                lastHeight = curHeight
                accumulatedDy += stepDy
                accumulatedDx = change.position.x - startPos.x

                if (!startedDrag) {
                    if (abs(accumulatedDx) > touchSlop && abs(accumulatedDx) > abs(accumulatedDy)) {
                        break
                    }
                    val canDragUp = heightAtStart > 1f && accumulatedDy < -touchSlop
                    val canDragDown = accumulatedDy > touchSlop
                    if (canDragDown || canDragUp) {
                        startedDrag = true
                        state.isDragging = true
                        state.crossedThresholdHaptic = false
                        change.consume()
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(
                            change.uptimeMillis,
                            Offset(change.position.x, startPos.y + accumulatedDy)
                        )
                        lastEventTime = change.uptimeMillis
                    }
                } else {
                    change.consume()
                    if (change.uptimeMillis > lastEventTime) {
                        velocityTracker.addPosition(
                            change.uptimeMillis,
                            Offset(change.position.x, startPos.y + accumulatedDy)
                        )
                        lastEventTime = change.uptimeMillis
                    }
                    val deltaAfterSlop = if (accumulatedDy >= 0f) {
                        (accumulatedDy - touchSlop).coerceAtLeast(0f)
                    } else {
                        (accumulatedDy + touchSlop).coerceAtMost(0f)
                    }
                    val rawHeight = (heightAtStart + deltaAfterSlop).coerceAtLeast(0f)
                    val targetHeight = state.applyRubberBandHeight(rawHeight, maxOverscrollPx)
                    coroutineScope.launch {
                        state.heightAnim.snapTo(targetHeight)
                    }
                    val passed = targetHeight >= state.maxPanelHeightPx * 0.28f
                    if (passed && !state.crossedThresholdHaptic) {
                        state.crossedThresholdHaptic = true
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                }
            }
        }
    }
}

@Composable
fun TopPullMenuScrim(
    state: TopPullMenuState,
    modifier: Modifier = Modifier
) {
    if (!state.isVisible) return
    val coroutineScope = rememberCoroutineScope()
    val progress = state.progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f * progress))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                coroutineScope.launch { state.close() }
            }
    )
}

@Composable
fun TopPullNavigationMenu(
    state: TopPullMenuState,
    profile: StudentProfile,
    activeGpa: Double,
    currentTab: MainTab,
    sections: List<NavMenuSection>,
    onSelectTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMenuConfig: () -> Unit,
    modifier: Modifier = Modifier,
    showScrim: Boolean = false
) {
    if (!state.isVisible) return

    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    val maxOverscrollPx = with(density) { 48.dp.toPx() }

    LaunchedEffect(state.hasMeasured, state.maxPanelHeightPx, state.pendingOpen) {
        if (state.hasMeasured && state.pendingOpen) {
            state.pendingOpen = false
            state.heightAnim.animateTo(
                targetValue = state.maxPanelHeightPx,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 460f)
            )
        }
    }

    val panelNestedScroll = remember(state, maxOverscrollPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag) return Offset.Zero
                val current = state.currentHeightPx
                val maxH = state.maxPanelHeightPx
                if (current < maxH - 1f && available.y != 0f) {
                    val next = state.applyRubberBandHeight(current + available.y, maxOverscrollPx)
                    state.isDragging = true
                    coroutineScope.launch { state.heightAnim.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag || available.y == 0f) return Offset.Zero
                // Скролл уперся вниз и пользователь тянет вверх (available.y < 0) или тянет глубже вниз (available.y > 0)
                val next = state.applyRubberBandHeight(state.currentHeightPx + available.y, maxOverscrollPx)
                state.isDragging = true
                coroutineScope.launch { state.heightAnim.snapTo(next) }
                return Offset(0f, available.y)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (state.isDragging || state.currentHeightPx < state.maxPanelHeightPx - 1f || available.y < -350f) {
                    state.settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxAllowedHeightDp = (maxHeight - 130.dp).coerceAtLeast(240.dp).coerceAtMost(maxHeight * 0.78f)
        val progress = state.progress

        if (showScrim) {
            // Тёмный scrim под верхним меню
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = (0.48f * progress.coerceIn(0f, 1f))))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        coroutineScope.launch { state.close() }
                    }
            )
        }

        val panelShape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)
        // Строго непрозрачная поверхность (copy(alpha = 1f)) вне зависимости от настроек прозрачности
        val opaqueContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .clip(panelShape),
            shape = panelShape,
            color = opaqueContainerColor,
            shadowElevation = 14.dp,
            tonalElevation = 2.dp
        ) {
            val contentRevealAlpha = (progress / 0.14f).coerceIn(0f, 1f)
            val scrollBottomModifier = Modifier.nestedScroll(panelNestedScroll)

            Box(modifier = Modifier.fillMaxWidth()) {
                // Кастомный Layout раскрывает панель физически за пальцем без сжатия внутренних элементов:
                // контент измеряется целиком в естественном размере и плавно спускается за нижней гранью.
                Layout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = contentRevealAlpha },
                    content = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxAllowedHeightDp)
                            .background(opaqueContainerColor)
                    ) {
                        val headerDragVelocityTracker = remember { VelocityTracker() }
                        // Шапка меню (зафиксирована сверху, удобна для тапов и мгновенного свайпа вверх)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp)
                                .padding(top = 12.dp, bottom = 10.dp)
                                .pointerInput(state, maxOverscrollPx) {
                                    detectVerticalDragGestures(
                                        onDragStart = {
                                            state.isDragging = true
                                            headerDragVelocityTracker.resetTracking()
                                        },
                                        onDragEnd = {
                                            val velY = headerDragVelocityTracker.calculateVelocity().y
                                            coroutineScope.launch { state.settle(velY) }
                                        },
                                        onDragCancel = {
                                            coroutineScope.launch { state.settle(0f) }
                                        },
                                        onVerticalDrag = { change, dragAmount ->
                                            change.consume()
                                            headerDragVelocityTracker.addPosition(change.uptimeMillis, change.position)
                                            val next = state.applyRubberBandHeight(
                                                state.currentHeightPx + dragAmount,
                                                maxOverscrollPx
                                            )
                                            coroutineScope.launch { state.heightAnim.snapTo(next) }
                                        }
                                    )
                                }
                        ) {
                            TopMenuProfileHeader(
                                profile = profile,
                                activeGpa = activeGpa,
                                opaqueSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                                onProfileClick = {
                                    coroutineScope.launch { state.close() }
                                    onOpenSettings()
                                },
                                onOpenConfig = {
                                    onOpenMenuConfig()
                                },
                                onCloseClick = {
                                    coroutineScope.launch { state.close() }
                                }
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .then(scrollBottomModifier)
                                .verticalScroll(scrollState)
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Сетка плиток 2 в ряд
                            sections.forEach { section ->
                                if (section.entries.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!section.title.isNullOrBlank()) {
                                            Text(
                                                text = section.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                        }
                                        section.entries.chunked(2).forEach { rowEntries ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowEntries.forEach { entry ->
                                                    TopMenuTile(
                                                        entry = entry,
                                                        isSelected = currentTab == entry.tab,
                                                        onClick = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onSelectTab(entry.tab)
                                                            coroutineScope.launch { state.close() }
                                                        },
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                                if (rowEntries.size == 1) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Фиксированная нижняя ручка для прямого подтягивания вверх
                        TopMenuDragHandleBar(
                            state = state,
                            maxOverscrollPx = maxOverscrollPx,
                            coroutineScope = coroutineScope
                        )
                    }
                }
            ) { measurables, constraints ->
                val contentMeasurable = measurables.first()
                val placeable = contentMeasurable.measure(
                    constraints.copy(minHeight = 0)
                )
                val naturalHeight = placeable.height.toFloat().coerceAtLeast(1f)
                if (abs(state.maxPanelHeightPx - naturalHeight) > 1f || !state.hasMeasured) {
                    state.maxPanelHeightPx = naturalHeight
                    state.hasMeasured = true
                }

                val targetVisibleHeight = if (state.pendingOpen && state.currentHeightPx < 2f) {
                    0
                } else {
                    state.currentHeightPx.roundToInt().coerceAtLeast(0)
                }

                layout(constraints.maxWidth, targetVisibleHeight) {
                    // Пока тянем вниз (targetVisibleHeight <= placeable.height):
                    // контент прижат низом к нижней грани панели, чтобы ручка шла прямо под пальцем.
                    // При overscroll (> placeable.height): контент остается сверху, а снизу растягивается фон.
                    val finalY = if (targetVisibleHeight <= placeable.height) {
                        targetVisibleHeight - placeable.height
                    } else {
                        ((targetVisibleHeight - placeable.height) * 0.25f).roundToInt()
                    }
                    placeable.placeRelative(0, finalY)
                }
            }
                // Защитная непрозрачная шапка под статус-бар, чтобы контент при вытягивании не залезал на часы
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsTopHeight(WindowInsets.statusBars)
                        .background(opaqueContainerColor)
                )
            }
        }
    }
}

@Composable
fun TopPullMenuPanelBody(
    profile: StudentProfile,
    activeGpa: Double,
    currentTab: MainTab,
    sections: List<NavMenuSection>,
    onSelectEntry: (NavMenuEntry) -> Unit,
    onProfileClick: () -> Unit,
    onOpenMenuConfig: () -> Unit,
    onCloseClick: () -> Unit,
    opaqueSurfaceColor: Color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(opaqueSurfaceColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 10.dp)
        ) {
            TopMenuProfileHeader(
                profile = profile,
                activeGpa = activeGpa,
                opaqueSurfaceColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
                onProfileClick = onProfileClick,
                onOpenConfig = onOpenMenuConfig,
                onCloseClick = onCloseClick
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            sections.forEach { section ->
                if (section.entries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!section.title.isNullOrBlank()) {
                            Text(
                                text = section.title,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                        section.entries.chunked(2).forEach { rowEntries ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowEntries.forEach { entry ->
                                    TopMenuTile(
                                        entry = entry,
                                        isSelected = currentTab == entry.tab,
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectEntry(entry)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowEntries.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f))
            )
        }
    }
}

@Composable
private fun TopMenuProfileHeader(
    profile: StudentProfile,
    activeGpa: Double,
    opaqueSurfaceColor: Color,
    onProfileClick: () -> Unit,
    onOpenConfig: () -> Unit,
    onCloseClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = opaqueSurfaceColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onProfileClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)),
                contentAlignment = Alignment.Center
            ) {
                if (!profile.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile.avatarUrl,
                        contentDescription = "Аватар",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    val display = ProfileNameFormatter.resolve(profile)
                    when {
                        display.initials.isNotBlank() -> Text(
                            text = display.initials,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        display.isError -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = display.name,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(24.dp)
                        )
                        else -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val display = ProfileNameFormatter.resolve(profile)
                val regionLabel = if (ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.isMoscowRegion) {
                    "МЭШ"
                } else {
                    ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.shortName
                }
                Text(
                    text = display.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (display.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (profile.className.isNotBlank()) "${profile.className} • $regionLabel" else regionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeGpa > 0.0) {
                        Surface(
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
                        ) {
                            Text(
                                text = String.format(java.util.Locale.US, "%.2f", activeGpa),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onOpenConfig,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 1f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Настроить верхнее меню",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                onClick = onCloseClick,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 1f),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Свернуть меню",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopMenuTile(
    entry: NavMenuEntry,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 100% непрозрачные тональные поверхности (без альфа-прозрачности)
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
    }
    val iconBoxColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 1f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 1f)
    }
    val iconTint = if (isSelected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val textColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 60.dp),
        shape = RoundedCornerShape(20.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconBoxColor,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = entry.label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    lineHeight = 16.sp
                ),
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = textColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TopMenuDragHandleBar(
    state: TopPullMenuState,
    maxOverscrollPx: Float,
    coroutineScope: CoroutineScope
) {
    val velocityTracker = remember { VelocityTracker() }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(state, maxOverscrollPx) {
                detectVerticalDragGestures(
                    onDragStart = {
                        state.isDragging = true
                        velocityTracker.resetTracking()
                    },
                    onDragEnd = {
                        val velY = velocityTracker.calculateVelocity().y
                        coroutineScope.launch { state.settle(velY) }
                    },
                    onDragCancel = {
                        coroutineScope.launch { state.settle(0f) }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        val next = state.applyRubberBandHeight(state.currentHeightPx + dragAmount, maxOverscrollPx)
                        coroutineScope.launch { state.heightAnim.snapTo(next) }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f))
        )
    }
}
