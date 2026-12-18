package ru.mesh.expressive.ui.components

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.*
import ru.mesh.expressive.ui.components.Button
import ru.mesh.expressive.ui.components.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import ru.mesh.expressive.data.remote.GitHubReleaseInfo
import ru.mesh.expressive.data.remote.GitHubUpdateManager
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.PillShape
import java.io.File
import java.security.MessageDigest

private fun signatureDigests(signatures: Array<Signature>?): Set<String> {
    if (signatures.isNullOrEmpty()) return emptySet()
    val md = MessageDigest.getInstance("SHA-256")
    return signatures.map { sig ->
        md.digest(sig.toByteArray()).joinToString("") { "%02x".format(it) }
    }.toSet()
}

@Suppress("DEPRECATION")
private fun extractPackageSignatureDigests(packageInfo: android.content.pm.PackageInfo): Set<String> {
    val result = mutableSetOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val signingInfo = packageInfo.signingInfo
        if (signingInfo != null) {
            result += signatureDigests(signingInfo.apkContentsSigners)
            result += signatureDigests(signingInfo.signingCertificateHistory)
        }
    }
    result += signatureDigests(packageInfo.signatures)
    return result
}

@Suppress("DEPRECATION")
private fun verifyDownloadedApkSignature(context: Context, apkFile: File): Boolean {
    return try {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val currentInfo = pm.getPackageInfo(context.packageName, flags)
        val archiveInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, flags) ?: return false
        if (archiveInfo.packageName != context.packageName) return false

        val currentDigests = extractPackageSignatureDigests(currentInfo)
        val archiveDigests = extractPackageSignatureDigests(archiveInfo)
        if (currentDigests.isEmpty() || archiveDigests.isEmpty()) {
            true
        } else {
            archiveDigests.any { it in currentDigests }
        }
    } catch (_: Exception) {
        false
    }
}

private fun installApkFile(context: Context, apkFile: File): Boolean {
    return try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: Exception) {
        false
    }
}

@Composable
fun UpdateAvailableDialog(
    releaseInfo: GitHubReleaseInfo,
    onDismiss: () -> Unit,
    onFallbackOpenBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val updateManager = remember { GitHubUpdateManager() }

    var isDownloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var needsPermission by remember { mutableStateOf(false) }
    var downloadedApk by remember { mutableStateOf<File?>(null) }

    fun startDownloadAndInstall() {
        val apkUrl = releaseInfo.apkDownloadUrl
        if (apkUrl.isNullOrBlank()) {
            onFallbackOpenBrowser(releaseInfo.htmlUrl)
            return
        }
        val alreadyDownloaded = downloadedApk
        if (alreadyDownloaded != null && alreadyDownloaded.exists()) {
            if (!verifyDownloadedApkSignature(context, alreadyDownloaded)) {
                alreadyDownloaded.delete()
                downloadedApk = null
                errorText = "Подпись скачанного APK не совпадает с текущим приложением"
                return
            }
            if (!installApkFile(context, alreadyDownloaded)) {
                errorText = "Не удалось открыть установщик"
            }
            return
        }
        isDownloading = true
        errorText = null
        progress = 0f
        scope.launch {
            val res = updateManager.downloadApk(
                context = context,
                downloadUrl = apkUrl,
                tagName = releaseInfo.tagName,
                onProgress = { p -> progress = p }
            )
            isDownloading = false
            res.onSuccess { file ->
                if (!verifyDownloadedApkSignature(context, file)) {
                    file.delete()
                    downloadedApk = null
                    errorText = "Подпись скачанного APK не совпадает с текущим приложением"
                    return@onSuccess
                }
                downloadedApk = file
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                    needsPermission = true
                } else {
                    if (!installApkFile(context, file)) {
                        errorText = "Не удалось запустить установку APK"
                    }
                }
            }.onFailure { err ->
                errorText = "Ошибка скачивания: ${err.localizedMessage ?: "неизвестная ошибка"}"
            }
        }
    }

    val installPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
        if (canInstall) {
            needsPermission = false
            startDownloadAndInstall()
        } else {
            needsPermission = true
            errorText = "Разрешите установку из этого источника для автообновления"
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isDownloading) onDismiss() },
        shape = ExpressiveCardShape,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 1f),
        icon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Доступно обновление",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = releaseInfo.tagName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                if (releaseInfo.name.isNotBlank() && releaseInfo.name != releaseInfo.tagName) {
                    Text(
                        text = releaseInfo.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }

                if (releaseInfo.body.isNotBlank()) {
                    Surface(
                        shape = ExpressiveCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                    ) {
                        Text(
                            text = releaseInfo.body.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                } else {
                    Text(
                        text = "Свежая сборка с улучшениями и исправлениями ошибок доступна на GitHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isDownloading) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (progress > 0f) "Скачивание APK: ${(progress * 100).toInt()}%" else "Подготовка к скачиванию...",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (progress > 0f) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(PillShape)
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

                if (needsPermission) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = ExpressiveCardShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Для автообновления нужно разрешить установку приложений из этого источника.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                if (!errorText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
                        needsPermission = true
                        val permIntent = Intent(
                            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")
                        )
                        installPermLauncher.launch(permIntent)
                    } else {
                        startDownloadAndInstall()
                    }
                },
                enabled = !isDownloading,
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = when {
                        needsPermission -> Icons.Rounded.Security
                        !releaseInfo.apkDownloadUrl.isNullOrBlank() -> Icons.Rounded.Download
                        else -> Icons.AutoMirrored.Rounded.ArrowForward
                    },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isDownloading -> "Скачивание..."
                        needsPermission -> "Разрешить"
                        downloadedApk != null -> "Установить"
                        else -> "Обновить"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isDownloading,
                shape = PillShape
            ) {
                Text("Позже", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}
