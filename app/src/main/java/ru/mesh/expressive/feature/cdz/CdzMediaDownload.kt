package ru.mesh.expressive.feature.cdz

import org.json.JSONObject

private val MEDIA_UUID = Regex(
    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-" +
        "[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
)

private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mov", "webm", "m3u8")

/**
 * Прямой файл видео из блока условия.
 *
 * В ЦДЗ обычно приходит `atomic_id`, а настоящий MP4 лежит в метаданных
 * материала. Поэтому прямой URL отсюда — только быстрый путь; если его нет,
 * вызывающий код запрашивает `cms/api/v5/materials/{id}`.
 */
internal fun cdzDirectVideoUrl(block: JSONObject): String {
    val file = block.optString("file_url")
        .ifBlank { block.optString("video_url") }
        .trim()
    if (file.isNotBlank()) return cdzAbsoluteUrl(file)
    for (key in listOf("url", "relative_url", "preview_url")) {
        val value = block.optString(key).trim()
        if (cdzLooksLikeVideoUrl(value)) return cdzAbsoluteUrl(value)
    }
    return ""
}

internal fun cdzDirectAudioUrl(block: JSONObject): String {
    val file = block.optString("file_url")
        .ifBlank { block.optString("audio_url") }
        .trim()
    if (file.isNotBlank()) return cdzAbsoluteUrl(file)
    for (key in listOf("url", "relative_url", "preview_url")) {
        val value = block.optString(key).trim()
        if (cdzLooksLikeAudioUrl(value)) return cdzAbsoluteUrl(value)
    }
    return ""
}

internal fun cdzLooksLikeAudioUrl(value: String): Boolean {
    val lower = value.substringBefore('?').lowercase()
    return lower.endsWith(".mp3") ||
        lower.endsWith(".m4a") ||
        lower.endsWith(".aac") ||
        lower.endsWith(".ogg") ||
        lower.endsWith(".opus") ||
        lower.endsWith(".wav") ||
        lower.endsWith(".flac") ||
        lower.contains("/audio/") ||
        lower.contains("/sound/")
}

internal fun cdzAudioUrlFromMetadata(json: JSONObject): String? {
    val meta = json.optJSONObject("custom_meta") ?: JSONObject()
    val url = cdzAbsoluteUrl(
        meta.optString("file_url").ifBlank { json.optString("file_url") }
    )
    if (url.isBlank()) return null
    val contentType = meta.optString("content_type")
        .ifBlank { json.optString("content_type") }
        .trim()
        .lowercase()
    if (contentType.startsWith("image") || cdzLooksLikeImageUrl(url)) return null
    if (contentType.startsWith("audio") || contentType == "sound" || cdzLooksLikeAudioUrl(url)) return url
    return null
}

internal fun cdzLooksLikeVideoUrl(value: String): Boolean {
    val lower = value.substringBefore('?').lowercase()
    return lower.endsWith(".mp4") ||
        lower.endsWith(".m4v") ||
        lower.endsWith(".mov") ||
        lower.endsWith(".webm") ||
        lower.endsWith(".m3u8") ||
        lower.contains("/video/")
}

/** Идентификаторы для `cms/api/v5/materials/{id}`: atomic_id, material_id, UUID из ссылок. */
internal fun cdzMediaIdCandidates(block: JSONObject): List<String> {
    val candidates = linkedSetOf<String>()
    listOf("atomic_id", "material_id", "uuid").forEach { key ->
        block.optString(key).trim()
            .takeIf { it.isNotBlank() }
            ?.let(candidates::add)
    }
    listOf(
        "relative_url",
        "url",
        "launch_url",
        "card_url",
        "file_url",
        "video_url",
        "audio_url",
    ).forEach { key ->
        MEDIA_UUID.find(block.optString(key))?.value?.let(candidates::add)
    }
    return candidates.toList()
}

/** Прямая ссылка из ответа CMS; `null`, если сервер отдал не видео. */
internal fun cdzVideoUrlFromMetadata(json: JSONObject): String? {
    val meta = json.optJSONObject("custom_meta") ?: JSONObject()
    val url = cdzAbsoluteUrl(
        meta.optString("file_url").ifBlank { json.optString("file_url") }
    )
    if (url.isBlank()) return null
    val contentType = meta.optString("content_type")
        .ifBlank { json.optString("content_type") }
        .trim()
        .lowercase()
    if (contentType.startsWith("image") || cdzLooksLikeImageUrl(url)) return null
    if (contentType.startsWith("video") || cdzLooksLikeVideoUrl(url)) return url
    return null
}

internal fun cdzVideoDownloadName(block: JSONObject, resolvedUrl: String): String {
    val lastSegment = resolvedUrl.substringBefore('?').substringAfterLast('/')
    val extension = lastSegment.substringAfterLast('.', "")
        .lowercase()
        .takeIf { it in VIDEO_EXTENSIONS }
        ?: "mp4"
    val base = block.optString("description")
        .ifBlank { block.optString("title") }
        .trim()
        .ifBlank { lastSegment.substringBeforeLast('.').trim() }
        .ifBlank { "video" }
        .removeSuffix(".$extension")
        .replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_")
        .trim()
        .take(72)
        .ifBlank { "video" }
    return "$base.$extension"
}

private fun cdzLooksLikeImageUrl(value: String): Boolean {
    val lower = value.substringBefore('?').lowercase()
    return lower.endsWith(".png") ||
        lower.endsWith(".jpg") ||
        lower.endsWith(".jpeg") ||
        lower.endsWith(".webp") ||
        lower.endsWith(".gif") ||
        lower.endsWith(".bmp") ||
        lower.endsWith(".svg")
}
