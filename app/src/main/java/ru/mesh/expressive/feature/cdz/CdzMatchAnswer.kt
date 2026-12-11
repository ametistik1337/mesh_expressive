package ru.mesh.expressive.feature.cdz

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class MatchDrag(val id: String, val finger: Offset)

/**
 * `answer/match`: две колонки M3 Expressive карточек с пинами на внутреннем ребре
 * и чистыми кривыми Безье между колонками.
 */
@Composable
fun CdzMatchAnswer(
    taskId: Long,
    options: List<CdzOption>,
    initialMatch: Map<String, String>,
    onChanged: (Map<String, String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sources = remember(options) { options.filter { it.source } }
    val targets = remember(options) { options.filterNot { it.source } }
    val sourceIds = remember(sources) { sources.map { it.id }.toSet() }
    val targetIds = remember(targets) { targets.map { it.id }.toSet() }
    val initial = remember(taskId, initialMatch) {
        initialMatch.filterKeys { it in sourceIds }.filterValues { it in targetIds }
    }

    var links by remember(taskId) { mutableStateOf(LinkedHashMap(initial)) }
    var selected by remember(taskId) { mutableStateOf<String?>(null) }
    var dragging by remember(taskId) { mutableStateOf<MatchDrag?>(null) }
    val portAnchors = remember(taskId) { mutableStateMapOf<String, Offset>() }
    val rootTops = remember(taskId) { mutableStateMapOf<String, Offset>() }
    var containerOrigin by remember(taskId) { mutableStateOf(Offset.Zero) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(initial) {
        if (links != initial) links = LinkedHashMap(initial)
    }

    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.78f),
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f),
    )
    val dragColor = MaterialTheme.colorScheme.primary
    val hitRadius = with(LocalDensity.current) { 64.dp.toPx() }

    fun anchorOf(id: String): Offset? = portAnchors[id]?.minus(containerOrigin)

    fun colorOf(sourceId: String): Color {
        val index = sources.indexOfFirst { it.id == sourceId }
        return palette[(if (index < 0) 0 else index) % palette.size]
    }

    fun pairIndexForNode(id: String): Int? {
        val sourceId = links.entries.firstOrNull { it.key == id || it.value == id }?.key ?: return null
        val linkedOrdered = sources.map { it.id }.filter { it in links }
        val idx = linkedOrdered.indexOf(sourceId)
        return if (idx >= 0) idx + 1 else null
    }

    fun colorForNode(id: String): Color? {
        val source = links.entries.firstOrNull { it.key == id || it.value == id } ?: return null
        return colorOf(source.key)
    }

    fun applyLinks(next: Map<String, String>) {
        links = LinkedHashMap(next)
        selected = null
        dragging = null
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onChanged(links)
    }

    fun link(first: String, second: String) {
        val firstIsSource = first in sourceIds
        val sourceId = if (firstIsSource) first else second
        val targetId = if (firstIsSource) second else first
        if (sourceId !in sourceIds || targetId !in targetIds) return
        val next = LinkedHashMap(links)
        next.entries.removeIf { it.value == targetId }
        next[sourceId] = targetId
        applyLinks(next)
    }

    fun removeLink(nodeId: String) {
        val sourceId = links.entries
            .firstOrNull { it.key == nodeId || it.value == nodeId }
            ?.key
            ?: return
        val next = LinkedHashMap(links)
        next.remove(sourceId)
        applyLinks(next)
    }

    fun tap(id: String) {
        val current = selected
        when {
            current == null -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selected = id
            }
            current == id -> selected = null
            (current in sourceIds) == (id in sourceIds) -> {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selected = id
            }
            else -> link(current, id)
        }
    }

    fun startDrag(id: String) {
        dragging = anchorOf(id)?.let { MatchDrag(id, it) }
    }

    fun moveDrag(id: String, fingerInCard: Offset) {
        val top = rootTops[id] ?: return
        val fingerRoot = top + fingerInCard
        dragging = MatchDrag(id, fingerRoot - containerOrigin)
    }

    fun endDrag() {
        val current = dragging ?: return
        dragging = null
        val fromSource = current.id in sourceIds
        val candidates = if (fromSource) targets else sources
        val nearest = candidates.minByOrNull { option ->
            val center = anchorOf(option.id) ?: return@minByOrNull Float.MAX_VALUE
            (center - current.finger).getDistance()
        }
        val center = nearest?.let { anchorOf(it.id) }
        if (nearest != null && center != null &&
            (center - current.finger).getDistance() <= hitRadius
        ) {
            link(current.id, nearest.id)
        } else {
            selected = current.id
        }
    }

    val currentTap by rememberUpdatedState<(String) -> Unit> { id -> tap(id) }
    val currentStartDrag by rememberUpdatedState<(String) -> Unit> { id -> startDrag(id) }
    val currentMoveDrag by rememberUpdatedState<(String, Offset) -> Unit> { id, offset ->
        moveDrag(id, offset)
    }
    val currentEndDrag by rememberUpdatedState<() -> Unit> { endDrag() }
    val currentCancelDrag by rememberUpdatedState<() -> Unit> { dragging = null }

    Column(modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordinates ->
                    val position = coordinates.positionInRoot()
                    if (containerOrigin != position) containerOrigin = position
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                MatchColumn(
                    options = sources,
                    selected = selected,
                    isSource = true,
                    portAnchors = portAnchors,
                    rootTops = rootTops,
                    colorForNode = { id -> colorForNode(id) },
                    pairIndexForNode = { id -> pairIndexForNode(id) },
                    currentTap = { currentTap(it) },
                    onRemove = { id -> removeLink(id) },
                    dragStart = { currentStartDrag(it) },
                    dragMove = { id, offset -> currentMoveDrag(id, offset) },
                    dragEnd = { currentEndDrag() },
                    dragCancel = { currentCancelDrag() },
                    modifier = Modifier.weight(1f),
                )
                MatchColumn(
                    options = targets,
                    selected = selected,
                    isSource = false,
                    portAnchors = portAnchors,
                    rootTops = rootTops,
                    colorForNode = { id -> colorForNode(id) },
                    pairIndexForNode = { id -> pairIndexForNode(id) },
                    currentTap = { currentTap(it) },
                    onRemove = { id -> removeLink(id) },
                    dragStart = { currentStartDrag(it) },
                    dragMove = { id, offset -> currentMoveDrag(id, offset) },
                    dragEnd = { currentEndDrag() },
                    dragCancel = { currentCancelDrag() },
                    modifier = Modifier.weight(1f),
                )
            }
            Canvas(Modifier.matchParentSize()) {
                links.forEach { (sourceId, targetId) ->
                    val from = anchorOf(sourceId) ?: return@forEach
                    val to = anchorOf(targetId) ?: return@forEach
                    drawConnector(
                        from = from,
                        to = to,
                        color = colorOf(sourceId),
                        width = 3.dp.toPx(),
                    )
                }
                dragging?.let { current ->
                    val from = anchorOf(current.id) ?: return@let
                    drawConnector(
                        from = from,
                        to = current.finger,
                        color = dragColor,
                        width = 3.dp.toPx(),
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchColumn(
    options: List<CdzOption>,
    selected: String?,
    isSource: Boolean,
    portAnchors: MutableMap<String, Offset>,
    rootTops: MutableMap<String, Offset>,
    colorForNode: (String) -> Color?,
    pairIndexForNode: (String) -> Int?,
    currentTap: (String) -> Unit,
    onRemove: (String) -> Unit,
    dragStart: (String) -> Unit,
    dragMove: (String, Offset) -> Unit,
    dragEnd: () -> Unit,
    dragCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { index, option ->
            val pairColor = colorForNode(option.id)
            val pairNumber = pairIndexForNode(option.id)
            val isSelected = selected == option.id
            val linked = isSelected || pairColor != null
            val shape = rememberSegmentedItemShape(
                index = index,
                count = options.size,
                selected = isSelected,
                outerCorner = 18.dp,
                innerCorner = 8.dp,
                selectedCorner = 20.dp,
            )
            val container by animateColorAsState(
                targetValue = when {
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    pairColor != null -> MaterialTheme.colorScheme.surfaceContainerHighest
                    else -> MaterialTheme.colorScheme.surfaceContainer
                },
                animationSpec = CdzMotion.effectsFastColor(),
                label = "matchContainer",
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                animationSpec = CdzMotion.effectsFastColor(),
                label = "matchText",
            )
            val subtleBorder = if (isSelected) {
                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            }
            val pinColor = pairColor
                ?: if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant

            // Внешний Box позволяет пину 20.dp ровно сидеть на внутреннем ребре карточки,
            // не съедая пространство у текста и не перекрывая линии.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        rootTops[option.id] = coordinates.positionInRoot()
                    },
            ) {
                Surface(
                    shape = shape,
                    color = container,
                    border = subtleBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            end = if (isSource) 10.dp else 0.dp,
                            start = if (!isSource) 10.dp else 0.dp,
                        )
                        .clip(shape)
                        .clickable { currentTap(option.id) }
                        .pointerInput(option.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { dragStart(option.id) },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragMove(option.id, change.position)
                                },
                                onDragEnd = { dragEnd() },
                                onDragCancel = { dragCancel() },
                            )
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 40.dp)
                            .padding(
                                start = if (isSource) 12.dp else 16.dp,
                                end = if (isSource) 16.dp else 8.dp,
                                top = 8.dp,
                                bottom = 8.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            CdzOptionMedia(option)
                            val label = option.label()
                            if (label.isNotBlank()) {
                                CdzRichText(
                                    text = label,
                                    spans = if (option.text.isNotBlank()) {
                                        option.textSpans
                                    } else {
                                        emptyList()
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        lineHeight = 18.sp,
                                        fontWeight = if (linked) FontWeight.Medium else FontWeight.Normal,
                                    ),
                                    color = textColor,
                                )
                            }
                        }
                        if (!isSource && pairColor != null) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable(onClickLabel = "Удалить связь") {
                                        onRemove(option.id)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Удалить связь",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }

                EdgePin(
                    color = pinColor,
                    pairNumber = pairNumber,
                    highlighted = linked,
                    onClick = { currentTap(option.id) },
                    modifier = Modifier
                        .align(if (isSource) Alignment.CenterEnd else Alignment.CenterStart)
                        .onGloballyPositioned { coordinates ->
                            val edgeX = if (isSource) {
                                coordinates.size.width.toFloat()
                            } else {
                                0f
                            }
                            portAnchors[option.id] = coordinates.positionInRoot() +
                                Offset(edgeX, coordinates.size.height / 2f)
                        },
                )
            }
        }
    }
}

@Composable
private fun EdgePin(
    color: Color,
    pairNumber: Int?,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (highlighted) color else MaterialTheme.colorScheme.surfaceContainerHighest,
        animationSpec = CdzMotion.effectsFastColor(),
        label = "edgePinBg",
    )
    Box(
        modifier = modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(bg)
            .border(
                width = 2.dp,
                color = MaterialTheme.colorScheme.background,
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (pairNumber != null) {
            Text(
                text = pairNumber.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (highlighted) MaterialTheme.colorScheme.onPrimary else color),
            )
        }
    }
}

private fun DrawScope.drawConnector(
    from: Offset,
    to: Offset,
    color: Color,
    width: Float,
) {
    val middleX = (from.x + to.x) / 2f
    val path = Path().apply {
        moveTo(from.x, from.y)
        cubicTo(middleX, from.y, middleX, to.y, to.x, to.y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = width, cap = StrokeCap.Round),
    )
}
