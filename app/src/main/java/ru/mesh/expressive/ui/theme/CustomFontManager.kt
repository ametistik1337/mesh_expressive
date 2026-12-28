package ru.mesh.expressive.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import ru.mesh.expressive.ui.widgets.WidgetBackgroundRenderer
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

const val APP_FONT_CUSTOM_PREFIX = "CUSTOM_"

data class CustomFontEntry(
    val id: String,
    val displayName: String,
    val fileName: String,
    val sizeBytes: Long,
    val isVariable: Boolean,
    val addedAt: Long
) {
    fun toAppFontOption(): AppFontOption = AppFontOption(
        id = id,
        displayName = displayName,
        subtitle = "Из файла · ${DownloadableFontManager.formatSize(sizeBytes)}",
        resId = null,
        isCustom = true
    )
}

sealed interface CustomFontImportResult {
    data class Success(val entry: CustomFontEntry) : CustomFontImportResult
    data class Error(val message: String) : CustomFontImportResult
}

object CustomFontManager {

    private const val CUSTOM_FONTS_DIR = "custom_fonts"
    private const val INDEX_FILE_NAME = "index.json"
    private const val MIN_FONT_BYTES = 1024L
    private const val MAX_FONT_BYTES = 32L * 1024L * 1024L
    private const val HEADER_INSPECT_BYTES = 8192
    private const val BUFFER_SIZE = 32 * 1024

    private val _entries = MutableStateFlow<List<CustomFontEntry>>(emptyList())
    val entries: StateFlow<List<CustomFontEntry>> = _entries.asStateFlow()

    private val _fontVersion = MutableStateFlow(0)
    val fontVersion: StateFlow<Int> = _fontVersion.asStateFlow()

    @Volatile
    private var customFontsDirRef: File? = null

    @Volatile
    private var initialized = false

    fun isCustomFontId(fontId: String): Boolean = fontId.startsWith(APP_FONT_CUSTOM_PREFIX)

    private fun ensureDir(context: Context): File {
        customFontsDirRef?.let { if (it.exists() || it.mkdirs()) return it }
        return File(context.applicationContext.filesDir, CUSTOM_FONTS_DIR)
            .apply { mkdirs() }
            .also { customFontsDirRef = it }
    }

    fun init(context: Context) {
        val dir = ensureDir(context)
        if (initialized && _entries.value.all { File(dir, it.fileName).exists() }) return
        synchronized(this) {
            val indexFile = File(dir, INDEX_FILE_NAME)
            val loaded = if (indexFile.exists()) {
                runCatching { parseEntries(indexFile.readText()) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val valid = loaded.filter { entry ->
                val f = File(dir, entry.fileName)
                f.exists() && f.length() >= MIN_FONT_BYTES
            }
            if (valid.size != loaded.size) {
                persistIndexLocked(dir, valid)
            }
            _entries.value = valid
            initialized = true
        }
    }

    fun findOption(fontId: String): AppFontOption? =
        _entries.value.firstOrNull { it.id == fontId }?.toAppFontOption()

    fun resolveFontFile(fontId: String): File? {
        if (!isCustomFontId(fontId)) return null
        val entry = _entries.value.firstOrNull { it.id == fontId } ?: return null
        val dir = customFontsDirRef ?: return null
        val file = File(dir, entry.fileName)
        return if (file.exists() && file.length() >= MIN_FONT_BYTES) file else null
    }

    fun getFontFile(context: Context, fontId: String): File? {
        if (!isCustomFontId(fontId)) return null
        init(context)
        val dir = ensureDir(context)
        val entry = _entries.value.firstOrNull { it.id == fontId } ?: return null
        val file = File(dir, entry.fileName)
        return if (file.exists() && file.length() >= MIN_FONT_BYTES) file else null
    }

    fun isVariableFont(fontId: String): Boolean =
        _entries.value.firstOrNull { it.id == fontId }?.isVariable == true

    suspend fun importFromUri(context: Context, uri: Uri): CustomFontImportResult =
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            init(appContext)
            val dir = ensureDir(appContext)

            val rawName = queryDisplayName(appContext, uri)
            val tempFile = File(dir, "import_${System.nanoTime()}.tmp")

            try {
                val inputStream = appContext.contentResolver.openInputStream(uri)
                    ?: return@withContext CustomFontImportResult.Error("Не удалось открыть выбранный файл")

                var totalBytes = 0L
                val headerBuf = ByteArray(HEADER_INSPECT_BYTES)
                var headerFilled = 0

                inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            totalBytes += read
                            if (totalBytes > MAX_FONT_BYTES) {
                                return@withContext CustomFontImportResult.Error(
                                    "Файл слишком большой (максимум 32 МБ)"
                                )
                            }
                            if (headerFilled < HEADER_INSPECT_BYTES) {
                                val toCopy = minOf(read, HEADER_INSPECT_BYTES - headerFilled)
                                System.arraycopy(buffer, 0, headerBuf, headerFilled, toCopy)
                                headerFilled += toCopy
                            }
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }

                if (totalBytes < MIN_FONT_BYTES) {
                    return@withContext CustomFontImportResult.Error("Файл слишком маленький или пустой")
                }

                val header = if (headerFilled == headerBuf.size) {
                    headerBuf
                } else {
                    headerBuf.copyOf(headerFilled)
                }

                if (!isSupportedFontHeader(header)) {
                    return@withContext CustomFontImportResult.Error(
                        "Поддерживаются только файлы шрифтов .ttf, .otf и .ttc"
                    )
                }

                // Validate that Android's font engine can actually parse this file
                val parsedTypeface = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        Typeface.Builder(tempFile).build()
                    } else {
                        Typeface.createFromFile(tempFile)
                    }
                }.getOrNull()

                if (parsedTypeface == null) {
                    return@withContext CustomFontImportResult.Error(
                        "Файл шрифта повреждён или не поддерживается системой"
                    )
                }

                val ext = resolveExtension(rawName, header)
                val id = APP_FONT_CUSTOM_PREFIX +
                    UUID.randomUUID().toString().replace("-", "").take(12).uppercase(Locale.US)
                val targetFileName = "${id.lowercase(Locale.US)}.$ext"
                val targetFile = File(dir, targetFileName)

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val baseName = deriveDisplayName(rawName)
                val isVariable = hasFvarTable(header)

                val entry = synchronized(this@CustomFontManager) {
                    val existingNames = _entries.value.map { it.displayName }.toSet()
                    val uniqueName = makeUniqueDisplayName(baseName, existingNames)
                    val created = CustomFontEntry(
                        id = id,
                        displayName = uniqueName,
                        fileName = targetFileName,
                        sizeBytes = targetFile.length(),
                        isVariable = isVariable,
                        addedAt = System.currentTimeMillis()
                    )
                    val updated = listOf(created) + _entries.value
                    persistIndexLocked(dir, updated)
                    _entries.value = updated
                    created
                }

                invalidateFontCache(entry.id)
                WidgetBackgroundRenderer.invalidateTypefaceCache(entry.id)
                _fontVersion.update { it + 1 }

                CustomFontImportResult.Success(entry)
            } catch (e: Exception) {
                CustomFontImportResult.Error(
                    e.message?.takeIf { it.isNotBlank() } ?: "Не удалось загрузить шрифт"
                )
            } finally {
                if (tempFile.exists()) {
                    runCatching { tempFile.delete() }
                }
            }
        }

    fun deleteCustomFont(
        context: Context,
        fontId: String,
        onDeleted: (() -> Unit)? = null
    ) {
        if (!isCustomFontId(fontId)) return
        val dir = ensureDir(context)
        val removed = synchronized(this) {
            val target = _entries.value.firstOrNull { it.id == fontId } ?: return@synchronized null
            val remaining = _entries.value.filterNot { it.id == fontId }
            persistIndexLocked(dir, remaining)
            _entries.value = remaining
            target
        } ?: return

        runCatching { File(dir, removed.fileName).delete() }
        invalidateFontCache(fontId)
        WidgetBackgroundRenderer.invalidateTypefaceCache(fontId)
        _fontVersion.update { it + 1 }
        onDeleted?.invoke()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        }
        return uri.lastPathSegment
    }

    private fun persistIndexLocked(dir: File, list: List<CustomFontEntry>) {
        runCatching {
            val indexFile = File(dir, INDEX_FILE_NAME)
            val tmpFile = File(dir, "$INDEX_FILE_NAME.tmp")
            tmpFile.writeText(serializeEntries(list))
            if (!tmpFile.renameTo(indexFile)) {
                tmpFile.copyTo(indexFile, overwrite = true)
                tmpFile.delete()
            }
        }
    }

    internal fun isSupportedFontHeader(header: ByteArray): Boolean {
        if (header.size < 4) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isTrueType = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
        val isAppleTrueType = b0 == 't'.code && b1 == 'r'.code && b2 == 'u'.code && b3 == 'e'.code
        val isOpenTypeCff = b0 == 'O'.code && b1 == 'T'.code && b2 == 'T'.code && b3 == 'O'.code
        val isCollection = b0 == 't'.code && b1 == 't'.code && b2 == 'c'.code && b3 == 'f'.code
        return isTrueType || isAppleTrueType || isOpenTypeCff || isCollection
    }

    internal fun hasFvarTable(header: ByteArray): Boolean {
        if (header.size < 12) return false
        val b0 = header[0].toInt() and 0xFF
        val b1 = header[1].toInt() and 0xFF
        val b2 = header[2].toInt() and 0xFF
        val b3 = header[3].toInt() and 0xFF
        val isSingleSfnt = (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) ||
            (b0 == 't'.code && b1 == 'r'.code && b2 == 'u'.code && b3 == 'e'.code) ||
            (b0 == 'O'.code && b1 == 'T'.code && b2 == 'T'.code && b3 == 'O'.code)
        if (!isSingleSfnt) return false

        val numTables = ((header[4].toInt() and 0xFF) shl 8) or (header[5].toInt() and 0xFF)
        if (numTables <= 0 || numTables > 512) return false
        for (i in 0 until numTables) {
            val offset = 12 + i * 16
            if (offset + 4 > header.size) break
            if (header[offset].toInt() == 'f'.code &&
                header[offset + 1].toInt() == 'v'.code &&
                header[offset + 2].toInt() == 'a'.code &&
                header[offset + 3].toInt() == 'r'.code
            ) {
                return true
            }
        }
        return false
    }

    internal fun resolveExtension(rawFileName: String?, header: ByteArray): String {
        val extFromName = rawFileName
            ?.substringAfterLast('/', rawFileName)
            ?.substringAfterLast('\\', rawFileName)
            ?.substringAfterLast('.', "")
            ?.lowercase(Locale.US)
        if (extFromName in setOf("ttf", "otf", "ttc")) {
            return extFromName!!
        }
        if (header.size >= 4) {
            val tag = String(header, 0, 4, Charsets.US_ASCII)
            if (tag == "OTTO") return "otf"
            if (tag == "ttcf") return "ttc"
        }
        return "ttf"
    }

    internal fun deriveDisplayName(rawFileName: String?): String {
        val fileOnly = rawFileName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.trim()
            .orEmpty()
        val withoutExt = fileOnly.replace(Regex("\\.(ttf|otf|ttc)$", RegexOption.IGNORE_CASE), "")
        val cleaned = withoutExt
            .replace(Regex("[_\\-]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return "Мой шрифт"
        val normalized = if (cleaned == cleaned.lowercase(Locale.getDefault())) {
            cleaned.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        } else {
            cleaned
        }
        return normalized.take(42)
    }

    internal fun makeUniqueDisplayName(baseName: String, existingNames: Set<String>): String {
        if (baseName !in existingNames) return baseName
        var idx = 2
        while ("$baseName ($idx)" in existingNames) {
            idx++
        }
        return "$baseName ($idx)"
    }

    internal fun serializeEntries(list: List<CustomFontEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("displayName", e.displayName)
                    put("fileName", e.fileName)
                    put("sizeBytes", e.sizeBytes)
                    put("isVariable", e.isVariable)
                    put("addedAt", e.addedAt)
                }
            )
        }
        return arr.toString()
    }

    internal fun parseEntries(json: String): List<CustomFontEntry> {
        if (json.isBlank()) return emptyList()
        val arr = JSONArray(json)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { isCustomFontId(it) } ?: continue
                val fileName = obj.optString("fileName").takeIf { it.isNotBlank() } ?: continue
                val displayName = obj.optString("displayName").takeIf { it.isNotBlank() } ?: "Мой шрифт"
                val sizeBytes = obj.optLong("sizeBytes", 0L).coerceAtLeast(0L)
                val isVariable = obj.optBoolean("isVariable", false)
                val addedAt = obj.optLong("addedAt", 0L)
                add(
                    CustomFontEntry(
                        id = id,
                        displayName = displayName,
                        fileName = fileName,
                        sizeBytes = sizeBytes,
                        isVariable = isVariable,
                        addedAt = addedAt
                    )
                )
            }
        }
    }
}
