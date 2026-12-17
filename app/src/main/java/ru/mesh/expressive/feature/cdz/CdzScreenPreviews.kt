package ru.mesh.expressive.feature.cdz

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme

@Preview(name = "0. Хедер и выбор заданий ЦДЗ", showBackground = true, widthDp = 390)
@Composable
fun CdzHeaderAndStripPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CdzHeader(
                    title = "Биология: Тест ЦДЗ",
                    showHistory = true,
                    showCopyAi = true,
                    exportingAi = false,
                    applyStatusBarPadding = false,
                    onClose = {},
                    onCopyForAi = {},
                    onHistory = {},
                    onRefresh = {},
                    onOpenInBrowser = {},
                    onOpenExternalBrowser = {},
                )
                CdzGameTopStrip(
                    total = 7,
                    current = 2,
                    isDone = { it == 0 || it == 1 },
                    isAnswered = { it == 2 || it == 4 },
                    onSelectTask = {},
                    onFinish = {},
                )
            }
        }
    }
}

@Preview(name = "1. Приветная плашка ЦДЗ", showBackground = true, widthDp = 390, heightDp = 280)
@Composable
fun CdzWelcomeChoicePreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            CdzChoicePanelContent(
                attemptCount = 2,
                hasLastAttempt = true,
                busy = false,
                error = null,
                onContinue = {},
                onStart = {},
                onHistory = {},
                onRetry = {},
            )
        }
    }
}

@Preview(name = "2. Верхний выбор заданий", showBackground = true, widthDp = 390)
@Composable
fun CdzTopTaskStripPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CdzGameTopStrip(
                    total = 7,
                    current = 2,
                    isDone = { it == 0 || it == 1 },
                    isAnswered = { it == 2 || it == 4 },
                    onSelectTask = {},
                    onFinish = {},
                )
            }
        }
    }
}

@Preview(name = "3. Нижняя листалка (Floating Toolbar)", showBackground = true, widthDp = 390)
@Composable
fun CdzBottomPagerPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            GameActions(
                busy = false,
                canPrev = true,
                canNext = true,
                isCurrentSaved = false,
                onPrev = {},
                onNext = {},
                onSave = {},
            )
        }
    }
}

@Preview(name = "4. Экран завершения попытки", showBackground = true, widthDp = 390, heightDp = 340)
@Composable
fun CdzExitDialogPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
            ) {
                CdzConfirmFinishDialog(
                    done = 3,
                    total = 7,
                    hasUnsaved = true,
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }
    }
}

@Preview(name = "5. Экран выхода с черновиком", showBackground = true, widthDp = 390, heightDp = 340)
@Composable
fun CdzConfirmLeaveDialogPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.background) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
            ) {
                CdzConfirmLeaveDialog(
                    onConfirm = {},
                    onDismiss = {},
                )
            }
        }
    }
}

@Preview(name = "6. Шторка ИИ-помощника (без фото)", showBackground = true, widthDp = 390)
@Composable
fun CdzAiAssistantNoImagesPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Box(modifier = Modifier.padding(top = 16.dp)) {
                CdzAiAssistantSheetContent(
                    taskCount = 7,
                    imageCount = 0,
                    preparedImagesCount = 0,
                    preparingImages = false,
                    promptMode = CdzPromptMode.SCRIPT,
                    onPromptModeChange = {},
                    exportFeedback = null,
                    onExport = { _, _ -> },
                    scriptText = "",
                    onScriptTextChange = {},
                    onPasteScript = {},
                    onClearScript = {},
                    applyingScript = false,
                    onApplyScript = {},
                    report = null,
                )
            }
        }
    }
}

@Preview(name = "7. Шторка ИИ-помощника (с фото + отчёт)", showBackground = true, widthDp = 390)
@Composable
fun CdzAiAssistantWithImagesPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Box(modifier = Modifier.padding(top = 16.dp)) {
                CdzAiAssistantSheetContent(
                    taskCount = 7,
                    imageCount = 3,
                    preparedImagesCount = 3,
                    preparingImages = false,
                    promptMode = CdzPromptMode.SCRIPT,
                    onPromptModeChange = {},
                    exportFeedback = "Промпт со скриптом в буфере, в галерее фото: 3",
                    onExport = { _, _ -> },
                    scriptText = "{\"answers\": [{\"task\": 1, \"answer\": \"a\"}]}",
                    onScriptTextChange = {},
                    onPasteScript = {},
                    onRegenerateAi = {},
                    onClearScript = {},
                    applyingScript = false,
                    onApplyScript = {},
                    report = CdzAiBatchSaveReport(
                        savedCount = 6,
                        totalAttempted = 7,
                        warnings = listOf("Задание 4: вариант 'z' не найден"),
                    ),
                )
            }
        }
    }
}
