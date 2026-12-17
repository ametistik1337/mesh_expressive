package ru.mesh.expressive.data.repository

import okhttp3.MediaType.Companion.toMediaType

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import ru.mesh.expressive.core.SoftSkillsPeriods
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.*
import ru.mesh.expressive.data.remote.*
import ru.mesh.expressive.util.groupVisitsByDate
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale


suspend fun MeshRepository.fetchHomeworkMaterials(
    homework: HomeworkItem
): Pair<List<LessonMaterialItem>, List<LessonMaterialItem>> = withContext(Dispatchers.IO) {
    val empty = emptyList<LessonMaterialItem>() to emptyList<LessonMaterialItem>()
    if (sessionManager.authToken.isNullOrBlank()) return@withContext empty
    val refs = homework.materialRefs.orEmpty()
    if (refs.isEmpty()) return@withContext empty

    val token = sessionManager.authToken ?: return@withContext empty
    val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val region = RegionRegistry.currentRegion
    if (region.isGosuslugiProvider) return@withContext empty

    val reqItems = refs.map { ref ->
        MaterialRequestItem(
            uuid = ref.uuid,
            selectedMode = ref.selectedMode,
            purpose = "for_home",
            homeworkEntryStudentId = ref.homeworkEntryStudentId ?: homework.homeworkEntryStudentId
        )
    }

    val testMaterials = mutableListOf<LessonMaterialItem>()
    val fileMaterials = mutableListOf<LessonMaterialItem>()
    val baseSchoolUrl = region.apiSchoolUrl.trimEnd('/')
    val launcherPath = if (region.isMoscowRegion) {
        "/api/launcher/v1/launch"
    } else {
        "/api/materials/launcher/v1/launch"
    }

    val effectiveGuid = sessionManager.cachedProfile?.contingentGuid?.takeIf { it.isNotBlank() }
        ?: _studentProfile.value.contingentGuid
    val lrsWorkIds = (listOfNotNull(homework.homeworkEntryStudentId) + refs.mapNotNull { it.homeworkEntryStudentId })
        .distinct()
    val lrsResultsMap = if (lrsWorkIds.isNotEmpty() && effectiveGuid.isNotBlank()) {
        fetchLrsMaterialResults(
            workIds = lrsWorkIds,
            bearerToken = bearerToken,
            personGuid = effectiveGuid
        )
    } else {
        emptyMap()
    }

    try {
        val matResp = MeshNetworkClient.materialsApi.getAdditionalMaterials(
            token = bearerToken,
            profileId = profileId,
            subsystem = region.mesSubsystem,
            globalRoleId = resolveMaterialsGlobalRoleId(region),
            body = AdditionalMaterialsRequest(materials = reqItems)
        )
        if (matResp.isSuccessful) {
            matResp.body()?.additionalMaterials.orEmpty().forEach { wrapper ->
                val isHomeworkGroup = !wrapper.purpose.equals("for_lesson", ignoreCase = true)
                wrapper.materialGroups.orEmpty().forEach { group ->
                    val hwEntryId = homework.homeworkEntryId
                    val mode = group.selectedMode.orEmpty()
                    group.materials.orEmpty().forEach { dMat ->
                        val type = dMat.type.orEmpty().lowercase()
                        val typeName = dMat.typeName.orEmpty().lowercase()
                        val actionName = dMat.actionName.orEmpty().lowercase()
                        val title = dMat.title.orEmpty().lowercase()
                        val hasFileExtension = Regex("\\.(pdf|doc|docx|odt|xls|xlsx|ppt|pptx|png|jpg|jpeg|zip|rar|7z|txt)$", RegexOption.IGNORE_CASE)
                            .containsMatchIn(dMat.title.orEmpty())
                        val hasFileLink = dMat.urls?.any { it.type == "file_link" || it.url?.contains("/attachments/files/") == true } == true
                        val isExplicitTest = isExplicitDigitalTest(type, typeName, dMat.actionId)
                        val isExplicitFile = !isExplicitTest && (type == "attachments" || type == "attachment" || type == "file" || hasFileLink || hasFileExtension)

                        if (isExplicitFile) {
                            val directUrl = dMat.urls?.find { it.type == "file_link" }?.url
                                ?: dMat.urls?.firstOrNull { !it.url.isNullOrBlank() }?.url
                            if (!directUrl.isNullOrBlank()) {
                                fileMaterials.add(
                                    LessonMaterialItem(
                                        title = dMat.title?.takeIf { it.isNotBlank() } ?: "Файл к заданию",
                                        typeName = dMat.typeName?.takeIf { it.isNotBlank() } ?: "Файл",
                                        url = RegionRegistry.rewriteUrl(directUrl),
                                        isFile = true
                                    )
                                )
                            }
                        } else {
                            val isTest = isDigitalTestMaterial(
                                isHomeworkMaterial = isHomeworkGroup,
                                selectedMode = mode,
                                type = type,
                                typeName = typeName,
                                actionName = actionName,
                                title = title,
                                actionId = dMat.actionId
                            )

                            if (isTest) {
                                val materialUuid = dMat.uuid?.takeIf { it.isNotBlank() }
                                val rawLink = dMat.urls?.find { it.type == "launch" }?.url
                                    ?: dMat.urls?.find { it.type == "player" }?.url
                                    ?: dMat.urls?.find { it.type == "view" }?.url
                                    ?: dMat.urls?.firstOrNull { !it.url.isNullOrBlank() }?.url
                                val isGosuslugiLink = rawLink?.contains("gosuslugi.ru") == true
                                val partnerLaunchUrl = if (!isGosuslugiLink && hwEntryId != null && !materialUuid.isNullOrBlank()) {
                                    fetchHomeworkLaunchUrl(
                                        materialUuid = materialUuid,
                                        homeworkEntryId = hwEntryId,
                                        bearerToken = bearerToken,
                                        profileId = profileId
                                    )
                                } else null
                                val finalUrl = resolveMaterialLaunchUrl(
                                    region = region,
                                    baseSchoolUrl = baseSchoolUrl,
                                    launcherPath = launcherPath,
                                    partnerLaunchUrl = partnerLaunchUrl,
                                    rawLink = rawLink,
                                    materialUuid = materialUuid,
                                    materialId = null
                                )
                                val lrsStatus = dMat.uuid?.let { lrsResultsMap[it] }
                                testMaterials.add(
                                    LessonMaterialItem(
                                        title = dMat.title?.takeIf { it.isNotBlank() }
                                            ?: dMat.typeName?.takeIf { it.isNotBlank() }
                                            ?: "Тестовое задание",
                                        typeName = dMat.typeName?.takeIf { it.isNotBlank() } ?: "Тест",
                                        url = finalUrl,
                                        isFile = false,
                                        isDone = lrsStatus?.isDone == true,
                                        needsReview = lrsStatus?.needsReview == true,
                                        resultScoreText = lrsStatus?.scoreText,
                                        materialUuid = materialUuid,
                                        homeworkEntryId = hwEntryId
                                    )
                                )
                            } else {
                                val fileUrl = dMat.urls?.find { it.type == "download" || it.type == "view" || it.type == "player" }?.url
                                    ?: dMat.urls?.firstOrNull { !it.url.isNullOrBlank() }?.url
                                    ?: dMat.uuid?.let { "https://uchebnik.mos.ru/cms/materials/$it/view" }
                                if (!fileUrl.isNullOrBlank()) {
                                    fileMaterials.add(
                                        LessonMaterialItem(
                                            title = dMat.title?.takeIf { it.isNotBlank() } ?: "Материал к заданию",
                                            typeName = dMat.typeName?.takeIf { it.isNotBlank() } ?: "Материал",
                                            url = RegionRegistry.rewriteUrl(fileUrl),
                                            isFile = true
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    } catch (_: Exception) {}

    if (testMaterials.isEmpty() && fileMaterials.isEmpty()) {
        refs.filter { it.selectedMode.equals("execute", ignoreCase = true) }.forEach { ref ->
            val hwEntryId = homework.homeworkEntryId
            val partnerLaunchUrl = if (hwEntryId != null && ref.uuid.isNotBlank()) {
                fetchHomeworkLaunchUrl(
                    materialUuid = ref.uuid,
                    homeworkEntryId = hwEntryId,
                    bearerToken = bearerToken,
                    profileId = profileId
                )
            } else null
            val finalUrl = resolveMaterialLaunchUrl(
                region = region,
                baseSchoolUrl = baseSchoolUrl,
                launcherPath = launcherPath,
                partnerLaunchUrl = partnerLaunchUrl,
                rawLink = null,
                materialUuid = ref.uuid,
                materialId = null
            )
            val lrsStatus = lrsResultsMap[ref.uuid]
            if (!finalUrl.isNullOrBlank()) {
                testMaterials.add(
                    LessonMaterialItem(
                        title = "Тестовое задание",
                        typeName = "Тест",
                        url = finalUrl,
                        isFile = false,
                        isDone = lrsStatus?.isDone == true,
                        needsReview = lrsStatus?.needsReview == true,
                        resultScoreText = lrsStatus?.scoreText,
                        materialUuid = ref.uuid,
                        homeworkEntryId = hwEntryId
                    )
                )
            }
        }
    }

    fileMaterials.distinctBy { "${it.title}_${it.url}" } to testMaterials.distinctBy { "${it.title}_${it.url}" }
}

internal suspend fun MeshRepository.fetchLrsMaterialResults(
    workIds: List<Long>,
    bearerToken: String,
    personGuid: String
): Map<String, LrsMaterialStatus> {
    val merged = mutableMapOf<String, LrsMaterialStatus>()
    var currentBearer = bearerToken
    for (workId in workIds.distinct().filter { it > 0L }) {
        try {
            val contextJson = org.json.JSONObject()
                .put("person_id", personGuid)
                .put("work_id", workId.toString())
                .put("work_type", 1)
                .toString()
            var resp = MeshExtendedNetworkClient.messagesAndKnowledgeApi.getLrsResults(
                token = currentBearer,
                subsystem = RegionRegistry.currentRegion.mesSubsystem,
                context = contextJson,
                size = 20,
                page = 0
            )
            if (resp.code() == 401) {
                val freshToken = refreshAuthTokenSynchronously(failedToken = currentBearer)?.removePrefix("Bearer ")?.trim()
                if (!freshToken.isNullOrBlank()) {
                    currentBearer = "Bearer $freshToken"
                    resp = MeshExtendedNetworkClient.messagesAndKnowledgeApi.getLrsResults(
                        token = currentBearer,
                        subsystem = RegionRegistry.currentRegion.mesSubsystem,
                        context = contextJson,
                        size = 20,
                        page = 0
                    )
                }
            }
            if (resp.isSuccessful && resp.body() != null) {
                val parsed = parseLrsMaterialResultsJson(resp.body())
                parsed.forEach { (matId, status) ->
                    val prev = merged[matId]
                    if (prev == null || status.bestScore > prev.bestScore || (!prev.isDone && status.isDone)) {
                        merged[matId] = status
                    }
                }
            }
        } catch (_: Exception) {}
    }
    return merged
}

internal fun MeshRepository.parseLrsMaterialResultsJson(root: com.google.gson.JsonElement?): Map<String, LrsMaterialStatus> =
    ru.mesh.expressive.data.repository.parseLrsResultsMap(root)

fun MeshRepository.updateHomeworkWithMaterials(
    homeworkId: String,
    lessonId: Long?,
    fileMaterials: List<LessonMaterialItem>,
    testMaterials: List<LessonMaterialItem>,
    digitalTestUrl: String?,
    replaceFiles: Boolean = false
) {
    val currentList = _homeworkList.value
    val updated = currentList.map { hw ->
        if (hw.id == homeworkId) {
            val baseFiles = if (replaceFiles) {
                fileMaterials
            } else {
                fileMaterials.ifEmpty { hw.teacherFiles }
            }
            val baseTests = testMaterials.ifEmpty { hw.testMaterials }
            val (mergedFiles, mergedTests) = partitionTestAndFileMaterials(baseFiles, baseTests)
            hw.copy(
                lessonId = hw.lessonId ?: lessonId,
                teacherFiles = mergedFiles,
                testMaterials = mergedTests,
                hasDigitalTest = hw.hasDigitalTest || mergedTests.isNotEmpty(),
                digitalTestUrl = digitalTestUrl ?: mergedTests.firstOrNull { !it.url.isNullOrBlank() }?.url ?: hw.digitalTestUrl,
                materialsCount = maxOf(hw.materialsCount, mergedFiles.size + mergedTests.size)
            )
        } else hw
    }
    _homeworkList.value = updated
    sessionManager.cachedHomeworkList = updated
}

internal fun MeshRepository.resolveMaterialsGlobalRoleId(region: RegionConfig): String =
    if (region.isCollege) RegionRegistry.collegeRoleId
    else if (RegionRegistry.collegeRoleId == "2") "2"
    else "1"

internal fun MeshRepository.resolveMaterialLaunchUrl(
    region: RegionConfig,
    baseSchoolUrl: String,
    launcherPath: String,
    partnerLaunchUrl: String?,
    rawLink: String?,
    materialUuid: String?,
    materialId: Long?
): String? {
    if (!partnerLaunchUrl.isNullOrBlank()) return partnerLaunchUrl
    val normalizedRaw = rawLink?.trim()?.takeIf { it.isNotBlank() }?.let { link ->
        when {
            link.startsWith("//") -> "https:$link"
            link.startsWith("/cms/") || link.startsWith("/exam/") || link.startsWith("/catalogue") ->
                "https://uchebnik.mos.ru$link"
            region.isGosuslugiProvider -> link
            else -> RegionRegistry.rewriteUrl(link)
        }
    }
    return when {
        !normalizedRaw.isNullOrBlank() && normalizedRaw.contains("/launcher/v1/launch") -> normalizedRaw
        !normalizedRaw.isNullOrBlank() && !region.isGosuslugiProvider ->
            "$baseSchoolUrl$launcherPath?activity_url=${java.net.URLEncoder.encode(normalizedRaw, "UTF-8")}"
        !normalizedRaw.isNullOrBlank() -> normalizedRaw
        !materialUuid.isNullOrBlank() ->
            "$baseSchoolUrl$launcherPath?activity_url=${java.net.URLEncoder.encode("https://uchebnik.mos.ru/cms/materials/$materialUuid/launch", "UTF-8")}"
        materialId != null ->
            "$baseSchoolUrl$launcherPath?activity_url=${java.net.URLEncoder.encode("https://uchebnik.mos.ru/cms/materials/$materialId/launch", "UTF-8")}"
        else -> null
    }
}

internal suspend fun MeshRepository.fetchHomeworkLaunchUrl(
    materialUuid: String,
    homeworkEntryId: Long,
    bearerToken: String,
    profileId: Long,
    bypassCache: Boolean = false
): String? {
    return try {
        val region = RegionRegistry.currentRegion
        if (region.isGosuslugiProvider) return null
        val cacheKey = "${region.rgn}_${profileId}_${materialUuid}_$homeworkEntryId"
        val nowMs = System.currentTimeMillis()
        if (!bypassCache) {
            val cached = launchUrlCache[cacheKey]
            if (cached != null && nowMs - cached.second < 300_000L) {
                return cached.first
            }
        }

        val baseSchoolUrl = region.apiSchoolUrl.trimEnd('/')
        val encodedMaterialId = java.net.URLEncoder.encode(materialUuid, "UTF-8")
        val url = "$baseSchoolUrl/${region.ejApiPrefix}/partners/v1/homeworks/launch?material_id=$encodedMaterialId&homework_entry_id=$homeworkEntryId"

        suspend fun attemptWithToken(rawToken: String): Triple<String?, Int, String> {
            val pidCandidates = listOfNotNull(
                profileId.takeIf { it > 0L }?.toString(),
                sessionManager.studentId.takeIf { it > 0L }?.toString(),
                ru.mesh.expressive.data.local.TokenUtils.extractSub(rawToken)
            ).distinct().ifEmpty { listOf(profileId.toString()) }

            var lastCode = 0
            var lastBody = ""
            for (pid in pidCandidates) {
                val request = okhttp3.Request.Builder()
                    .url(url)
                    .addHeader("Accept", "application/json")
                    .addHeader("Authorization", "Bearer $rawToken")
                    .addHeader("Auth-Token", rawToken)
                    .addHeader("Profile-Id", pid)
                    .addHeader("x-mes-subsystem", region.mesSubsystem)
                    .addHeader("client-type", "diary-mobile")
                    .addHeader("x-mes-role", "student")
                    .get()
                    .build()

                MeshNetworkClient.noRedirectOkHttpClient.newCall(request).execute().use { response ->
                    lastCode = response.code
                    val location = response.header("Location")?.trim()
                    val rawBody = response.body?.string()?.trim().orEmpty()
                    lastBody = rawBody
                    val jsonUrl = if (rawBody.startsWith("{")) {
                        runCatching {
                            val obj = com.google.gson.JsonParser.parseString(rawBody).asJsonObject
                            obj.get("url")?.takeIf { !it.isJsonNull }?.asString
                                ?: obj.get("link")?.takeIf { !it.isJsonNull }?.asString
                        }.getOrNull()?.trim()
                    } else null
                    val resolvedJsonUrl = resolveLaunchUrlCandidate(jsonUrl, baseSchoolUrl)
                    val resolvedBodyUrl = if (rawBody.startsWith("{")) null else resolveLaunchUrlCandidate(rawBody, baseSchoolUrl)
                    val resolvedLocation = resolveLaunchUrlCandidate(location, baseSchoolUrl)
                    val resolved = resolvedJsonUrl ?: resolvedBodyUrl ?: resolvedLocation
                    if (!resolved.isNullOrBlank()) {
                        return Triple(resolved, lastCode, lastBody)
                    }
                    val isAuthRetryable = response.code == 401 ||
                        response.code == 403 ||
                        rawBody.contains("access_denied", ignoreCase = true)
                    if (!isAuthRetryable) {
                        return Triple(null, lastCode, lastBody)
                    }
                }
            }
            return Triple(null, lastCode, lastBody)
        }

        val initialRawToken = bearerToken.removePrefix("Bearer ").trim()
        var (resolved, lastCode, lastBody) = attemptWithToken(initialRawToken)
        if (!resolved.isNullOrBlank()) {
            launchUrlCache[cacheKey] = resolved to nowMs
            return resolved
        }

        if (lastCode == 401 || lastCode == 403) {
            val freshToken = refreshAuthTokenSynchronously(failedToken = initialRawToken, force = lastCode == 403)?.removePrefix("Bearer ")?.trim()
            if (!freshToken.isNullOrBlank() && freshToken != initialRawToken) {
                val retryRes = attemptWithToken(freshToken)
                resolved = retryRes.first
                lastCode = retryRes.second
                lastBody = retryRes.third
                if (!resolved.isNullOrBlank()) {
                    launchUrlCache[cacheKey] = resolved to nowMs
                    return resolved
                }
            }
        }

        ru.mesh.expressive.util.RegionDiagnosticsLog.log(
            "CDZ_LAUNCH",
            "HTTP $lastCode for homework_entry_id=$homeworkEntryId (${lastBody.take(160)})"
        )
        if (lastCode == 401) {
            notifyUnauthorized()
        }
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Resolves an absolute or relative launch URL candidate against [baseSchoolUrl].
 */
internal fun MeshRepository.resolveLaunchUrlCandidate(candidate: String?, baseSchoolUrl: String): String? {
    val cleaned = candidate?.trim()?.removeSurrounding("\"")?.trim()?.takeIf { it.isNotBlank() } ?: return null
    return when {
        cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true) -> cleaned
        cleaned.startsWith("//") -> "https:$cleaned"
        cleaned.startsWith("/") -> "$baseSchoolUrl$cleaned"
        else -> null
    }
}

suspend fun MeshRepository.resolveTestLaunchUrl(
    rawUrl: String,
    homeworkEntryId: Long? = null,
    materialUuid: String? = null,
    lessonId: Long? = null
): String = withContext(Dispatchers.IO) {
    if ((RegionRegistry.currentRegion.isGosuslugiProvider || rawUrl.contains("gosuslugi.ru")) &&
        rawUrl.startsWith("http") &&
        !sessionManager.epguSessionId.isNullOrBlank()
    ) {
        val mdmId = sessionManager.epguMdmId.orEmpty()
        val isParent = sessionManager.epguRole == "PARENT"
        val oidLong = sessionManager.epguUserId?.toLongOrNull()
        val studentOid = _studentProfile.value.contingentGuid.toLongOrNull() ?: oidLong
        val kidId = _studentProfile.value.personId.takeIf { it > 0L }
        val extResp = runCatching {
            executeGosuslugiWithRefresh {
                gosuslugiApi.getMarketplaceExtLink(
                    ru.mesh.expressive.data.remote.EpguMarketplaceExtLinkRequest(
                        parentOid = if (isParent && studentOid == null) oidLong else null,
                        studentOid = studentOid,
                        kidId = kidId,
                        mdmId = mdmId,
                        externalLink = rawUrl,
                        hasAgreement = true
                    )
                )
            }
        }.getOrNull()
        val signed = extResp?.body()?.externalLink?.takeIf { it.isNotBlank() }
        if (signed != null) return@withContext signed
    }
    if (!RegionRegistry.currentRegion.isGosuslugiProvider) {
        val token = sessionManager.authToken?.removePrefix("Bearer ")?.trim().orEmpty()
        val pid = sessionManager.profileId?.toLongOrNull()?.takeIf { it > 0L }
            ?: sessionManager.studentId.takeIf { it > 0L }
            ?: _studentProfile.value.id.toLongOrNull()?.takeIf { it > 0L }
            ?: 0L

        val decodedUrl = runCatching { java.net.URLDecoder.decode(rawUrl, "UTF-8") }.getOrDefault(rawUrl)
        if (!decodedUrl.contains("gosuslugi.ru")) {
            var resolvedEntryId = homeworkEntryId?.takeIf { it > 0L }
                ?: Regex("""homework_entry_id=(\d+)""").find(decodedUrl)?.groupValues?.getOrNull(1)?.toLongOrNull()
            var resolvedMaterialUuid = materialUuid?.takeIf { it.isNotBlank() }
                ?: Regex("""/cms/materials/([0-9a-fA-F-]{8,})""").find(decodedUrl)?.groupValues?.getOrNull(1)
                ?: Regex("""(?:material_id|materialId|uuid)=([0-9a-fA-F-]{8,})""").find(decodedUrl)?.groupValues?.getOrNull(1)
            if (resolvedEntryId != null && resolvedEntryId > 0L && !resolvedMaterialUuid.isNullOrBlank() && token.isNotBlank() && pid > 0L) {
                val freshUrl = fetchHomeworkLaunchUrl(
                    materialUuid = resolvedMaterialUuid,
                    homeworkEntryId = resolvedEntryId,
                    bearerToken = "Bearer $token",
                    profileId = pid,
                    bypassCache = true
                )
                if (!freshUrl.isNullOrBlank()) {
                    return@withContext freshUrl
                }
            }
            // Если передан homework_entry_student_id вместо homework_entry_id или launch вернул null —
            // подтягиваем настоящий homework_entry_id из lesson_schedule_items/{lessonId}
            if (lessonId != null && lessonId > 0L && token.isNotBlank() && pid > 0L) {
                val lessonDetails = runCatching { fetchLessonDetails(lessonId) }.getOrNull()
                val matchedMat = lessonDetails?.testMaterials?.firstOrNull { mat ->
                    resolvedMaterialUuid != null && mat.materialUuid.equals(resolvedMaterialUuid, ignoreCase = true)
                } ?: lessonDetails?.testMaterials?.firstOrNull { it.homeworkEntryId != null }
                val realEntryId = matchedMat?.homeworkEntryId?.takeIf { it > 0L }
                val realUuid = matchedMat?.materialUuid?.takeIf { it.isNotBlank() } ?: resolvedMaterialUuid
                if (realEntryId != null && !realUuid.isNullOrBlank() && realEntryId != resolvedEntryId) {
                    val freshFromLesson = fetchHomeworkLaunchUrl(
                        materialUuid = realUuid,
                        homeworkEntryId = realEntryId,
                        bearerToken = "Bearer $token",
                        profileId = pid,
                        bypassCache = true
                    )
                    if (!freshFromLesson.isNullOrBlank()) {
                        return@withContext freshFromLesson
                    }
                }
                val alreadyFreshFromLesson = matchedMat?.url?.takeIf { u ->
                    u.contains("context=") || u.contains("registration=")
                }
                if (!alreadyFreshFromLesson.isNullOrBlank()) {
                    return@withContext alreadyFreshFromLesson
                }
            }
        }
    }
    // Официальный клиент открывает /api/launcher/v1/launch и /api/materials/launcher/v1/launch
    // напрямую в WebView с cookies; эндпоинт /v1/url в API МЭШ не существует.
    rawUrl
}


suspend fun MeshRepository.uploadHomeworkAttachment(
    homeworkEntryStudentId: Long,
    fileUri: android.net.Uri,
    context: android.content.Context
): Boolean = withContext(Dispatchers.IO) {
    try {
        val rawToken = sessionManager.authToken ?: return@withContext false
        val cleanToken = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
        val contentResolver = context.contentResolver

        var fileName = "attachment_${System.currentTimeMillis()}"
        contentResolver.query(fileUri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (nameIndex != -1 && cursor.moveToFirst()) {
                val dn = cursor.getString(nameIndex)
                if (!dn.isNullOrBlank()) fileName = dn
            }
        }

        val inputStream = contentResolver.openInputStream(fileUri) ?: return@withContext false
        val bytes = inputStream.readBytes()
        inputStream.close()

        val mimeType = contentResolver.getType(fileUri) ?: "application/octet-stream"
        val requestBody = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
        val part = okhttp3.MultipartBody.Part.createFormData("multipartFile", fileName, requestBody)

        val resp = MeshNetworkClient.familyMobileApi.uploadHomeworkAttachment(
            token = cleanToken,
            profileId = profileId,
            homeworkEntryStudentId = homeworkEntryStudentId,
            file = part
        )
        if (resp.isSuccessful) {
            fetchRemoteData()
            return@withContext true
        }
    } catch (_: Exception) {}
    false
}

suspend fun MeshRepository.deleteHomeworkAttachment(
    homeworkEntryStudentId: Long,
    fileId: Long
): Boolean = withContext(Dispatchers.IO) {
    try {
        val rawToken = sessionManager.authToken ?: return@withContext false
        val cleanToken = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        val profileId = sessionManager.profileId.toLongOrNull() ?: 0L

        val resp = MeshNetworkClient.familyMobileApi.deleteHomeworkAttachment(
            token = cleanToken,
            profileId = profileId,
            homeworkEntryStudentId = homeworkEntryStudentId,
            attachmentIds = fileId
        )
        if (resp.isSuccessful) {
            fetchRemoteData()
            return@withContext true
        }
    } catch (_: Exception) {}
    false
}

