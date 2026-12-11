@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
)

package ru.mesh.expressive.feature.cdz

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

/**
 * `answer/inline/choice/single` и `answer/gap/match/text`:
 * в тексте задания есть пропуски, а варианты выбираются из выпадающего меню
 * прямо на месте пропуска в виде M3 Expressive inline-пилюль.
 */
@Composable
fun CdzInlineChoiceContent(
    task: CdzTask,
    answer: JSONObject,
    onChanged: (JSONObject) -> Unit,
    modifier: Modifier = Modifier,
) {
    val choices = remember(task.answer) { parseInlineChoices(task.answer) }
    if (choices.isEmpty()) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Тип «${task.type}» пока не поддерживается полностью. Можно ввести ответ текстом.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(14.dp),
            )
        }
        return
    }

    val selected = remember(answer) { inlineSelections(answer) }
    val elements = task.question
    val targetIndex = findInlineTextIndex(elements, choices)
    val choicesByText = remember(choices) { choices.groupBy { it.textId } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (index in 0 until elements.length()) {
            val block = elements.optJSONObject(index) ?: continue
            val blockChoices = choicesByText[block.optString("text_id")].orEmpty()
            when {
                blockChoices.isNotEmpty() -> {
                    CdzInlineChoiceText(
                        type = task.type,
                        block = block,
                        choices = blockChoices,
                        allChoices = choices,
                        selected = selected,
                        onChanged = onChanged,
                    )
                }
                index == targetIndex -> {
                    CdzInlineChoiceText(
                        type = task.type,
                        block = block,
                        choices = choices,
                        allChoices = choices,
                        selected = selected,
                        onChanged = onChanged,
                    )
                }
                else -> CdzQuestionBlock(block)
            }
        }
    }
}

private fun findInlineTextIndex(elements: JSONArray, choices: List<CdzInlineChoice>): Int {
    val textId = choices.firstOrNull()?.textId.orEmpty()
    if (textId.isNotBlank()) {
        for (index in 0 until elements.length()) {
            val block = elements.optJSONObject(index) ?: continue
            if (block.optString("text_id") == textId) return index
        }
    }
    for (index in 0 until elements.length()) {
        val block = elements.optJSONObject(index) ?: continue
        if (block.optString("text").isNotBlank()) return index
    }
    return -1
}

@Composable
private fun CdzInlineChoiceText(
    type: String,
    block: JSONObject,
    choices: List<CdzInlineChoice>,
    allChoices: List<CdzInlineChoice>,
    selected: Map<String, String>,
    onChanged: (JSONObject) -> Unit,
) {
    val text = block.optString("text")
    val blockStarts = remember(text, choices) {
        inlineTextBlockStarts(text.length, choices.map { it.position })
    }
    val spans = remember(block, blockStarts) {
        parseTextSpans(text, block.optJSONArray("text_styles"), blockStarts)
    }
    val haptic = LocalHapticFeedback.current

    fun choose(choice: CdzInlineChoice, optionId: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val next = LinkedHashMap(selected)
        next[choice.positionId] = optionId
        val answer = allChoices.mapNotNull { item ->
            val id = next[item.positionId] ?: return@mapNotNull null
            CdzInlineSelection(
                textId = item.textId,
                positionId = item.positionId,
                optionId = id,
            )
        }
        onChanged(inlineAnswer(type, answer))
    }

    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelMedium
    val placeholderData = choices.map { choice ->
        val selectedOption = choice.options.firstOrNull { it.id == selected[choice.positionId] }
        val label = optionLabel(selectedOption).ifBlank { "Выбрать" }
        InlinePlaceholderData(
            choice = choice,
            label = label,
            width = inlinePlaceholderWidth(
                label = label,
                style = labelStyle,
                measurer = measurer,
                density = density,
            ),
        )
    }
    val placeholders = placeholderData.mapIndexed { index, data ->
        CdzInlinePlaceholder(
            position = data.choice.position,
            id = "inline_${data.choice.positionId}_$index",
            alternateText = data.label,
        )
    }
    val inlineContent = placeholderData.mapIndexed { index, data ->
        placeholders[index].id to InlineTextContent(
            placeholder = Placeholder(
                width = data.width,
                height = 1.45.em,
                placeholderVerticalAlign = PlaceholderVerticalAlign.Center,
            ),
        ) {
            CdzInlineChoiceDropdown(
                choice = data.choice,
                selectedId = selected[data.choice.positionId],
                onSelected = { optionId -> choose(data.choice, optionId) },
            )
        }
    }.toMap()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        CdzRichText(
            text = text,
            spans = spans,
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
            color = MaterialTheme.colorScheme.onSurface,
            inlineContent = inlineContent,
            placeholders = placeholders,
            modifier = Modifier.padding(14.dp),
        )
    }
}

private data class InlinePlaceholderData(
    val choice: CdzInlineChoice,
    val label: String,
    val width: TextUnit,
)

private fun inlinePlaceholderWidth(
    label: String,
    style: TextStyle,
    measurer: TextMeasurer,
    density: Density,
): TextUnit {
    val minWidth = with(density) { 56.dp.toPx() }
    val maxWidth = with(density) { 188.dp.toPx() }
    val chromeWidth = with(density) { 32.dp.toPx() }
    val textWidth = if (label.isBlank()) {
        0f
    } else {
        measurer.measure(
            text = AnnotatedString(label),
            style = style.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            softWrap = false,
        ).size.width.toFloat()
    }
    return with(density) {
        (textWidth + chromeWidth).coerceIn(minWidth, maxWidth).toSp()
    }
}

@Composable
private fun CdzInlineChoiceDropdown(
    choice: CdzInlineChoice,
    selectedId: String?,
    onSelected: (String) -> Unit,
) {
    var expanded by remember(choice.positionId) { mutableStateOf(false) }
    val selected = choice.options.firstOrNull { it.id == selectedId }
    val isFilled = selected != null

    val corner by animateDpAsState(
        targetValue = if (isFilled) 18.dp else 8.dp,
        animationSpec = CdzMotion.spatialFastDp(),
        label = "inlineChoiceCorner",
    )
    val shape = RoundedCornerShape(corner)
    val container by animateColorAsState(
        targetValue = if (isFilled) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = CdzMotion.effectsFastColor(),
        label = "inlineChoiceContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFilled) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = CdzMotion.effectsFastColor(),
        label = "inlineChoiceContent",
    )
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = CdzMotion.spatialDefaultFloat(),
        label = "inlineArrowRotation",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = shape,
            color = container,
            contentColor = contentColor,
            border = if (isFilled) null else BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .clickable { expanded = true },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CdzRichText(
                    text = optionLabel(selected).ifBlank { "Выбрать" },
                    spans = selected?.textSpans.orEmpty(),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isFilled) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(15.dp)
                        .graphicsLayer { rotationZ = arrowRotation },
                )
            }
        }

        MaterialTheme(
            shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(16.dp)),
        ) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                choice.options.forEach { option ->
                    val isOptionSelected = option.id == selectedId
                    Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOptionSelected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                        ) {
                            DropdownMenuItem(
                                leadingIcon = if (isOptionSelected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                                text = {
                                    CdzRichText(
                                        text = optionLabel(option),
                                        spans = option.textSpans,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isOptionSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        ),
                                        color = if (isOptionSelected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onSelected(option.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun optionLabel(option: CdzOption?): String {
    if (option == null) return ""
    return option.text.ifBlank { option.description }
}
