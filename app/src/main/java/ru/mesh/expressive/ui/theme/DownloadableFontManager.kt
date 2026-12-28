package ru.mesh.expressive.ui.theme

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

sealed interface FontDownloadState {
    data object NotDownloaded : FontDownloadState
    data class Downloading(
        val progress: Float, // 0f..1f или -1f если Content-Length неизвестен
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : FontDownloadState
    data class Downloaded(
        val file: File,
        val sizeBytes: Long
    ) : FontDownloadState
    data class Error(val message: String) : FontDownloadState
}

object DownloadableFontManager {

    private const val FONTS_DIR = "fonts"
    private const val MIN_VALID_FONT_BYTES = 4 * 1024L
    private const val BUFFER_SIZE = 32 * 1024
    private const val PROGRESS_EMIT_INTERVAL_MS = 60L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private val _states = MutableStateFlow<Map<String, FontDownloadState>>(emptyMap())
    val states: StateFlow<Map<String, FontDownloadState>> = _states.asStateFlow()

    private val _fontVersion = MutableStateFlow(0)
    val fontVersion: StateFlow<Int> = _fontVersion.asStateFlow()

    @Volatile
    private var fontsDirRef: File? = null

    private fun ensureFontsDir(context: Context): File {
        fontsDirRef?.let { if (it.exists() || it.mkdirs()) return it }
        return File(context.applicationContext.filesDir, FONTS_DIR).apply { mkdirs() }.also {
            fontsDirRef = it
        }
    }

    fun init(context: Context) {
        val dir = ensureFontsDir(context)
        val snapshot = buildMap<String, FontDownloadState> {
            APP_FONT_OPTIONS.filter { it.isDownloadable }.forEach { option ->
                val current = _states.value[option.id]
                if (current is FontDownloadState.Downloading) {
                    put(option.id, current)
                } else {
                    val fileName = option.downloadFileName ?: return@forEach
                    val file = File(dir, fileName)
                    if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) {
                        put(option.id, FontDownloadState.Downloaded(file, file.length()))
                    } else {
                        put(option.id, FontDownloadState.NotDownloaded)
                    }
                }
            }
        }
        _states.value = snapshot
    }

    fun resolveDownloadedFile(fontId: String): File? {
        val state = _states.value[fontId]
        if (state is FontDownloadState.Downloaded && state.file.exists() && state.file.length() >= MIN_VALID_FONT_BYTES) {
            return state.file
        }
        val dir = fontsDirRef ?: return null
        val option = APP_FONT_OPTIONS.firstOrNull { it.id == fontId } ?: return null
        val fileName = option.downloadFileName ?: return null
        val file = File(dir, fileName)
        return if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) file else null
    }

    fun getDownloadedFontFile(context: Context, option: AppFontOption): File? {
        if (!option.isDownloadable) return null
        val dir = ensureFontsDir(context)
        val fileName = option.downloadFileName ?: return null
        val file = File(dir, fileName)
        return if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) file else null
    }

    fun isFontAvailable(context: Context, fontId: String): Boolean {
        if (CustomFontManager.isCustomFontId(fontId)) {
            return CustomFontManager.getFontFile(context, fontId) != null
        }
        val option = findFontOption(fontId)
        if (!option.isDownloadable) return true
        return getDownloadedFontFile(context, option) != null
    }

    fun downloadFont(
        context: Context,
        option: AppFontOption,
        onCompleted: (() -> Unit)? = null
    ) {
        val url = option.downloadUrl ?: return
        val fileName = option.downloadFileName ?: return
        if (activeJobs[option.id]?.isActive == true) return

        val appContext = context.applicationContext
        val dir = ensureFontsDir(appContext)
        val targetFile = File(dir, fileName)
        if (targetFile.exists() && targetFile.length() >= MIN_VALID_FONT_BYTES) {
            _states.update { it + (option.id to FontDownloadState.Downloaded(targetFile, targetFile.length())) }
            onCompleted?.invoke()
            return
        }

        val partFile = File(dir, "$fileName.part")
        _states.update { it + (option.id to FontDownloadState.Downloading(0f, 0L, -1L)) }

        val job = scope.launch {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MeshExpressive-Android")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Пустой ответ сервера")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L
                    var lastEmitMs = 0L

                    if (partFile.exists()) partFile.delete()
                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= PROGRESS_EMIT_INTERVAL_MS) {
                                    lastEmitMs = now
                                    val progress = if (totalBytes > 0L) {
                                        (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                                    } else {
                                        -1f
                                    }
                                    _states.update {
                                        it + (option.id to FontDownloadState.Downloading(progress, downloaded, totalBytes))
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!partFile.exists() || partFile.length() < MIN_VALID_FONT_BYTES) {
                        throw IllegalStateException("Некорректный файл шрифта")
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                        partFile.delete()
                    }

                    invalidateFontCache(option.id)
                    _states.update {
                        it + (option.id to FontDownloadState.Downloaded(targetFile, targetFile.length()))
                    }
                    _fontVersion.update { it + 1 }

                    withContext(Dispatchers.Main) {
                        onCompleted?.invoke()
                    }
                }
            } catch (e: CancellationException) {
                partFile.delete()
                _states.update { it + (option.id to FontDownloadState.NotDownloaded) }
            } catch (e: Exception) {
                partFile.delete()
                val msg = e.message?.takeIf { it.isNotBlank() } ?: "Ошибка сети"
                _states.update { it + (option.id to FontDownloadState.Error(msg)) }
            } finally {
                activeJobs.remove(option.id)
            }
        }
        activeJobs[option.id] = job
    }

    fun cancelDownload(fontId: String) {
        activeJobs.remove(fontId)?.cancel()
    }

    fun deleteDownloadedFont(
        context: Context,
        option: AppFontOption,
        onDeleted: (() -> Unit)? = null
    ) {
        cancelDownload(option.id)
        val dir = ensureFontsDir(context)
        val fileName = option.downloadFileName ?: return
        val file = File(dir, fileName)
        if (file.exists()) {
            file.delete()
        }
        File(dir, "$fileName.part").delete()
        invalidateFontCache(option.id)
        _states.update { it + (option.id to FontDownloadState.NotDownloaded) }
        _fontVersion.update { it + 1 }
        onDeleted?.invoke()
    }

    fun totalDownloadedBytes(context: Context): Long {
        val dir = ensureFontsDir(context)
        return APP_FONT_OPTIONS
            .filter { it.isDownloadable }
            .sumOf { opt ->
                val name = opt.downloadFileName ?: return@sumOf 0L
                val file = File(dir, name)
                if (file.exists() && file.length() >= MIN_VALID_FONT_BYTES) file.length() else 0L
            }
    }

    fun clearAllDownloadedFonts(context: Context, onCleared: (() -> Unit)? = null) {
        APP_FONT_OPTIONS.filter { it.isDownloadable }.forEach { opt ->
            cancelDownload(opt.id)
            invalidateFontCache(opt.id)
        }
        val dir = ensureFontsDir(context)
        dir.listFiles()?.forEach { it.delete() }
        val resetMap = APP_FONT_OPTIONS
            .filter { it.isDownloadable }
            .associate { it.id to FontDownloadState.NotDownloaded }
        _states.value = resetMap
        _fontVersion.update { it + 1 }
        onCleared?.invoke()
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 КБ"
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.1f МБ", mb)
        } else {
            val kb = (bytes / 1024.0).coerceAtLeast(1.0)
            String.format(Locale.US, "%.0f КБ", kb)
        }
    }
}
