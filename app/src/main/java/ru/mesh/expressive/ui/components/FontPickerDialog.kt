package ru.mesh.expressive.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.UploadFile

import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import ru.mesh.expressive.ui.theme.APP_FONT_GOOGLE_SANS_FLEX
import ru.mesh.expressive.ui.theme.APP_FONT_IMPACT
import ru.mesh.expressive.ui.theme.APP_FONT_OPTIONS
import ru.mesh.expressive.ui.theme.APP_FONT_SF_PRO
import ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM
import ru.mesh.expressive.ui.theme.AppFontOption
import ru.mesh.expressive.ui.theme.CustomFontImportResult
import ru.mesh.expressive.ui.theme.CustomFontManager
import ru.mesh.expressive.ui.theme.DownloadableFontManager
import ru.mesh.expressive.ui.theme.FontDownloadState
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme
import ru.mesh.expressive.ui.theme.PillShape
import ru.mesh.expressive.ui.theme.fontFamilyForId
import java.io.File
import kotlin.math.roundToInt

@Composable
fun FontPickerDialog(
    title: String,
    selectedFontId: String,
    fontScale: Float = 1.0f,
    fontWeightDelta: Int = 0,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    previewStatesOverride: Map<String, FontDownloadState>? = null
) {
    Dialog(onDismissRequest = onDismiss) {
        FontPickerDialogContent(
            title = title,
            selectedFontId = selectedFontId,
            fontScale = fontScale,
            fontWeightDelta = fontWeightDelta,
            onSelect = onSelect,
            onDismiss = onDismiss,
            previewStatesOverride = previewStatesOverride
        )
    }
}

@Composable
private fun FontPickerDialogContent(
    title: String,
    selectedFontId: String,
    fontScale: Float = 1.0f,
    fontWeightDelta: Int = 0,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    previewStatesOverride: Map<String, FontDownloadState>? = null,
    previewOptionsOverride: List<AppFontOption>? = null
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val coroutineScope = rememberCoroutineScope()
    LaunchedEffect(context, isInspection) {
        if (!isInspection && previewStatesOverride == null) {
            DownloadableFontManager.init(context)
            CustomFontManager.init(context)
        }
    }
    val liveStates by DownloadableFontManager.states.collectAsState()
    val fontVersion by DownloadableFontManager.fontVersion.collectAsState()
    val customEntries by CustomFontManager.entries.collectAsState()
    val customFontVersion by CustomFontManager.fontVersion.collectAsState()
    val downloadStates = previewStatesOverride ?: liveStates

    var isImporting by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    val fontFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || isInspection || previewStatesOverride != null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            isImporting = true
            importError = null
            when (val result = CustomFontManager.importFromUri(context, uri)) {
                is CustomFontImportResult.Success -> {
                    isImporting = false
                    Toast.makeText(
                        context,
                        "Шрифт «${result.entry.displayName}» добавлен",
                        Toast.LENGTH_SHORT
                    ).show()
                    onSelect(result.entry.id)
                    onDismiss()
                }
                is CustomFontImportResult.Error -> {
                    isImporting = false
                    importError = result.message
                }
            }
        }
    }

    val totalDownloadedBytes = remember(downloadStates) {
        downloadStates.values.sumOf { (it as? FontDownloadState.Downloaded)?.sizeBytes ?: 0L }
    }

    val displayedOptions = remember(previewOptionsOverride, customEntries) {
        if (previewOptionsOverride != null) {
            previewOptionsOverride
        } else {
            val systemOpt = APP_FONT_OPTIONS.first()
            val restBuiltIn = APP_FONT_OPTIONS.drop(1)
            val customOpts = customEntries.map { it.toAppFontOption() }
            listOf(systemOpt) + customOpts + restBuiltIn
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TextFields,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FilledTonalButton(
                onClick = {
                    if (!isImporting && !isInspection && previewStatesOverride == null) {
                        importError = null
                        fontFileLauncher.launch(arrayOf("*/*"))
                    }
                },
                enabled = !isImporting,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Проверка файла шрифта...",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Загрузить шрифт из файла (.ttf / .otf)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            AnimatedVisibility(visible = importError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = importError.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { importError = null },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Скрыть",
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = totalDownloadedBytes > 0L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 1f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Скачано: ${DownloadableFontManager.formatSize(totalDownloadedBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        TextButton(
                            onClick = {
                                if (!isInspection && previewStatesOverride == null) {
                                    val selectedOpt = APP_FONT_OPTIONS.firstOrNull { it.id == selectedFontId }
                                    DownloadableFontManager.clearAllDownloadedFonts(context) {
                                        if (selectedOpt?.isDownloadable == true) {
                                            onSelect(APP_FONT_SYSTEM)
                                        }
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Освободить",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayedOptions, key = { it.id }) { option ->
                    val downloadState = if (option.isDownloadable) {
                        downloadStates[option.id] ?: FontDownloadState.NotDownloaded
                    } else {
                        null
                    }
                    val isDownloadedOrBundled = !option.isDownloadable ||
                        downloadState is FontDownloadState.Downloaded
                    val isSelected = option.id == selectedFontId && isDownloadedOrBundled

                    val previewFamily = remember(
                        option.id,
                        fontWeightDelta,
                        fontVersion,
                        customFontVersion,
                        downloadState,
                        isInspection
                    ) {
                        if (isInspection) {
                            null
                        } else if (isDownloadedOrBundled && previewStatesOverride == null) {
                            fontFamilyForId(option.id, fontWeightDelta)
                        } else if (!option.isDownloadable) {
                            fontFamilyForId(option.id, fontWeightDelta)
                        } else {
                            null
                        }
                    }

                    FontPickerRow(
                        option = option,
                        isSelected = isSelected,
                        downloadState = downloadState,
                        previewFamily = previewFamily,
                        fontScale = fontScale,
                        fontWeightDelta = fontWeightDelta,
                        onRowClick = {
                            when {
                                !option.isDownloadable || downloadState is FontDownloadState.Downloaded -> {
                                    onSelect(option.id)
                                    onDismiss()
                                }
                                downloadState is FontDownloadState.Downloading -> Unit
                                else -> {
                                    if (!isInspection && previewStatesOverride == null) {
                                        DownloadableFontManager.downloadFont(context, option) {
                                            onSelect(option.id)
                                        }
                                    }
                                }
                            }
                        },
                        onDownloadClick = {
                            if (!isInspection && previewStatesOverride == null) {
                                DownloadableFontManager.downloadFont(context, option) {
                                    onSelect(option.id)
                                }
                            }
                        },
                        onCancelClick = {
                            if (!isInspection && previewStatesOverride == null) {
                                DownloadableFontManager.cancelDownload(option.id)
                            }
                        },
                        onDeleteClick = {
                            if (!isInspection && previewStatesOverride == null) {
                                if (option.isCustom) {
                                    CustomFontManager.deleteCustomFont(context, option.id) {
                                        if (selectedFontId == option.id) {
                                            onSelect(APP_FONT_SYSTEM)
                                        }
                                    }
                                } else {
                                    DownloadableFontManager.deleteDownloadedFont(context, option) {
                                        if (selectedFontId == option.id) {
                                            onSelect(APP_FONT_SYSTEM)
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Закрыть")
                }
            }
        }
    }
}

@Composable
private fun FontPickerRow(
    option: AppFontOption,
    isSelected: Boolean,
    downloadState: FontDownloadState?,
    previewFamily: androidx.compose.ui.text.font.FontFamily?,
    fontScale: Float,
    fontWeightDelta: Int,
    onRowClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val previewTitleWeight = FontWeight((700 + fontWeightDelta).coerceIn(100, 900))
    val previewBodyWeight = FontWeight((400 + fontWeightDelta).coerceIn(100, 900))
    val scaledTitleSp = (14f * fontScale.coerceIn(0.85f, 1.25f)).sp
    val scaledBodySp = (12f * fontScale.coerceIn(0.85f, 1.25f)).sp

    val subtitleText = when (downloadState) {
        null -> "Пример: Алгебра · 5.0 · ${option.subtitle}"
        is FontDownloadState.Downloaded ->
            "Пример: Алгебра · 5.0 · ${DownloadableFontManager.formatSize(downloadState.sizeBytes)}"
        is FontDownloadState.Downloading -> {
            val loaded = DownloadableFontManager.formatSize(downloadState.downloadedBytes)
            val total = if (downloadState.totalBytes > 0L) {
                DownloadableFontManager.formatSize(downloadState.totalBytes)
            } else {
                option.approxSizeLabel ?: "?"
            }
            val pct = if (downloadState.progress >= 0f) {
                " · ${(downloadState.progress * 100f).roundToInt()}%"
            } else {
                ""
            }
            "Загрузка: $loaded / $total$pct"
        }
        is FontDownloadState.Error -> "Ошибка: ${downloadState.message}"
        FontDownloadState.NotDownloaded ->
            listOfNotNull(option.approxSizeLabel, option.subtitle).joinToString(" · ")
    }

    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
        downloadState is FontDownloadState.Downloading ->
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 1f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onRowClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = option.displayName,
                        fontSize = scaledTitleSp,
                        fontFamily = previewFamily,
                        fontWeight = previewTitleWeight,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = subtitleText,
                        fontSize = scaledBodySp,
                        fontFamily = previewFamily,
                        fontWeight = previewBodyWeight,
                        color = when {
                            downloadState is FontDownloadState.Error -> MaterialTheme.colorScheme.error
                            isSelected -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                when (downloadState) {
                    is FontDownloadState.NotDownloaded,
                    is FontDownloadState.Error -> {
                        FilledTonalButton(
                            onClick = onDownloadClick,
                            shape = PillShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Скачать",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (downloadState is FontDownloadState.Error) "Повтор" else "Скачать",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    is FontDownloadState.Downloading -> {
                        IconButton(
                            onClick = onCancelClick,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Отменить",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    is FontDownloadState.Downloaded -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Выбрано",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = onDeleteClick,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить шрифт",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Выбрано",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (option.isCustom) {
                                IconButton(
                                    onClick = onDeleteClick,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить шрифт",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (downloadState is FontDownloadState.Downloading) {
                if (downloadState.progress >= 0f) {
                    M3WavyProgressIndicator(
                        progress = downloadState.progress,
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(PillShape)
                    )
                }
            }
        }
    }
}

private val previewSampleStates: Map<String, FontDownloadState> = mapOf(
    APP_FONT_GOOGLE_SANS_FLEX to FontDownloadState.NotDownloaded,
    APP_FONT_SF_PRO to FontDownloadState.Downloading(
        progress = 0.54f,
        downloadedBytes = 3_340_000L,
        totalBytes = 6_180_000L
    ),
    APP_FONT_IMPACT to FontDownloadState.Downloaded(
        file = File("impact.ttf"),
        sizeBytes = 312_000L
    )
)

private val previewSampleOptions: List<AppFontOption> = APP_FONT_OPTIONS.filter {
    it.id in setOf(
        APP_FONT_SYSTEM,
        APP_FONT_GOOGLE_SANS_FLEX,
        APP_FONT_SF_PRO,
        APP_FONT_IMPACT
    )
}

@Preview(showBackground = true, backgroundColor = 0xFF121212)
@Composable
private fun FontPickerDialogDarkPreview() {
    MeshExpressiveTheme(darkTheme = true, accentId = "MONOCHROME") {
        FontPickerDialogContent(
            title = "Шрифт приложения",
            selectedFontId = APP_FONT_IMPACT,
            onSelect = {},
            onDismiss = {},
            previewStatesOverride = previewSampleStates,
            previewOptionsOverride = previewSampleOptions
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF5F5F5)
@Composable
private fun FontPickerDialogLightPreview() {
    MeshExpressiveTheme(darkTheme = false, accentId = "MONOCHROME") {
        FontPickerDialogContent(
            title = "Шрифт приложения",
            selectedFontId = APP_FONT_IMPACT,
            onSelect = {},
            onDismiss = {},
            previewStatesOverride = previewSampleStates,
            previewOptionsOverride = previewSampleOptions
        )
    }
}
