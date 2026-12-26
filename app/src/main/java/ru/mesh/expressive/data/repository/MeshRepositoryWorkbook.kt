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


// ======================== Электронная тетрадь ========================

internal data class WorkbookRequestContext(
    val bearer: String,
    val personId: String,
    val subsystem: String,
    val roleId: String,
    val profileId: String?,
    val isCollege: Boolean
)

internal fun MeshRepository.resolveWorkbookContext(): WorkbookRequestContext? {
    val rawToken = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(sessionManager.authToken)
    if (rawToken.isBlank()) return null
    val bearer = "Bearer $rawToken"
    val personId = _studentProfile.value.contingentGuid
        .ifBlank { sessionManager.cachedProfile?.contingentGuid.orEmpty() }
        .trim()
    if (personId.isBlank()) return null
    val region = RegionRegistry.currentRegion
    val roleId = if (region.isCollege) {
        RegionRegistry.collegeRoleId
    } else {
        if (RegionRegistry.collegeRoleId == "2") "2" else "1"
    }
    val profileId = sessionManager.profileId.takeIf { it.isNotBlank() }
    return WorkbookRequestContext(
        bearer = bearer,
        personId = personId,
        subsystem = region.mesSubsystem,
        roleId = roleId,
        profileId = profileId,
        isCollege = region.isCollege
    )
}

suspend fun MeshRepository.fetchWorkbookOverview(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
    if (RegionRegistry.currentRegion.isGosuslugiProvider) {
        _workbookState.value = WorkbookUiState(isUnsupportedRegion = true)
        return@withContext
    }
    val current = _workbookState.value
    if (!forceRefresh && current.subjects.isNotEmpty() && current.periods.isNotEmpty()) {
        refreshActiveWorkbookLessons()
        return@withContext
    }
    val ctx = resolveWorkbookContext()
    if (ctx == null) {
        _workbookState.value = current.copy(
            isLoading = false,
            error = "Профиль или токен авторизации не найден"
        )
        return@withContext
    }

    _workbookState.value = current.copy(
        isLoading = true,
        isUnsupportedRegion = false,
        error = null
    )

    try {
        val api = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.workbookApi
        coroutineScope {
            val periodsDeferred = async {
                runCatching { api.getPeriods(ctx.bearer, ctx.subsystem, ctx.roleId, ctx.profileId) }.getOrNull()
            }
            val subjectsDeferred = async {
                runCatching {
                    val useCollegeWorkbook = ctx.isCollege &&
                        !RegionRegistry.collegeUseDirectFamilyMobile &&
                        RegionRegistry.collegeMobileSubsystemOverride != "familymp"
                    if (useCollegeWorkbook) {
                        api.getSubjectsCollege(ctx.bearer, ctx.subsystem, ctx.roleId, ctx.profileId, ctx.personId)
                    } else {
                        api.getSubjects(ctx.bearer, ctx.subsystem, ctx.roleId, ctx.profileId, ctx.personId)
                    }
                }.getOrNull()
            }
            val latestDeferred = async {
                runCatching { api.getLatestWorks(ctx.bearer, ctx.subsystem, ctx.roleId, ctx.profileId, ctx.personId) }.getOrNull()
            }

            val periodsResp = periodsDeferred.await()
            val subjectsResp = subjectsDeferred.await()
            val latestResp = latestDeferred.await()

            val periods = if (periodsResp?.isSuccessful == true) {
                WorkbookDataMapper.mapPeriods(periodsResp.body())
            } else {
                current.periods
            }
            val subjects = if (subjectsResp?.isSuccessful == true) {
                WorkbookDataMapper.mapSubjects(subjectsResp.body())
            } else {
                current.subjects
            }
            val latest = if (latestResp?.isSuccessful == true) {
                WorkbookDataMapper.mapLatestWorks(latestResp.body())
            } else {
                current.latestWorks
            }

            val allFailed = periodsResp?.isSuccessful != true &&
                subjectsResp?.isSuccessful != true &&
                latestResp?.isSuccessful != true
            val anyUnauthorized = periodsResp?.code() == 401 ||
                subjectsResp?.code() == 401 ||
                latestResp?.code() == 401
            val firstCode = periodsResp?.code() ?: subjectsResp?.code() ?: latestResp?.code()
            if (anyUnauthorized) {
                notifyUnauthorized()
            }

            _workbookState.value = _workbookState.value.copy(
                isLoading = false,
                periods = periods,
                subjects = subjects,
                latestWorks = latest,
                error = if (allFailed) "Не удалось загрузить электронную тетрадь (HTTP ${firstCode ?: "network"})" else null
            )
        }
        refreshActiveWorkbookLessons()
    } catch (e: Exception) {
        _workbookState.value = _workbookState.value.copy(
            isLoading = false,
            error = "Ошибка загрузки электронной тетради: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
    }
}

suspend fun MeshRepository.fetchWorkbookSubjectWorks(
    subjectId: Long,
    startDate: String,
    endDate: String
): List<WorkbookSubjectWorkItem> = withContext(Dispatchers.IO) {
    if (RegionRegistry.currentRegion.isGosuslugiProvider) return@withContext emptyList()
    val ctx = resolveWorkbookContext() ?: run {
        _workbookState.value = _workbookState.value.copy(
            isLoadingWorks = false,
            error = "Профиль или токен авторизации не найден"
        )
        return@withContext emptyList()
    }

    _workbookState.value = _workbookState.value.copy(isLoadingWorks = true, error = null)
    try {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.workbookApi.getSubjectWorks(
            token = ctx.bearer,
            subsystem = ctx.subsystem,
            roleId = ctx.roleId,
            profileId = ctx.profileId,
            subjectId = subjectId,
            personId = ctx.personId,
            startDate = startDate,
            endDate = endDate
        )
        if (resp.isSuccessful) {
            val mapped = WorkbookDataMapper.mapSubjectWorks(resp.body())
            _workbookState.value = _workbookState.value.copy(
                isLoadingWorks = false,
                subjectWorks = mapped
            )
            mapped
        } else {
            if (resp.code() == 401) notifyUnauthorized()
            _workbookState.value = _workbookState.value.copy(
                isLoadingWorks = false,
                subjectWorks = emptyList(),
                error = "Не удалось загрузить работы (HTTP ${resp.code()})"
            )
            emptyList()
        }
    } catch (e: Exception) {
        _workbookState.value = _workbookState.value.copy(
            isLoadingWorks = false,
            error = "Ошибка загрузки работ: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
        emptyList()
    }
}

suspend fun MeshRepository.fetchWorkbookWorkDetail(
    lessonScheduleItemId: Long,
    workType: WorkbookWorkType
): WorkbookWorkDetail? = withContext(Dispatchers.IO) {
    if (RegionRegistry.currentRegion.isGosuslugiProvider) return@withContext null
    val ctx = resolveWorkbookContext() ?: run {
        _workbookState.value = _workbookState.value.copy(
            isLoadingDetail = false,
            error = "Профиль или токен авторизации не найден"
        )
        return@withContext null
    }

    _workbookState.value = _workbookState.value.copy(
        isLoadingDetail = true,
        isWorkNotFound = false,
        error = null
    )
    try {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.workbookApi.getWorkDetail(
            token = ctx.bearer,
            subsystem = ctx.subsystem,
            roleId = ctx.roleId,
            profileId = ctx.profileId,
            personId = ctx.personId,
            workType = workType.apiValue,
            lessonScheduleItemId = lessonScheduleItemId
        )
        when {
            resp.isSuccessful && resp.body() != null -> {
                val detail = WorkbookDataMapper.mapWorkDetail(resp.body()!!)
                _workbookState.value = _workbookState.value.copy(
                    isLoadingDetail = false,
                    selectedWorkDetail = detail,
                    isWorkNotFound = false
                )
                detail
            }
            resp.code() == 404 -> {
                _workbookState.value = _workbookState.value.copy(
                    isLoadingDetail = false,
                    selectedWorkDetail = null,
                    isWorkNotFound = true
                )
                null
            }
            else -> {
                if (resp.code() == 401) notifyUnauthorized()
                _workbookState.value = _workbookState.value.copy(
                    isLoadingDetail = false,
                    error = "Не удалось загрузить работу (HTTP ${resp.code()})"
                )
                null
            }
        }
    } catch (e: Exception) {
        _workbookState.value = _workbookState.value.copy(
            isLoadingDetail = false,
            error = "Ошибка загрузки работы: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
        null
    }
}

fun MeshRepository.clearWorkbookDetail() {
    _workbookState.value = _workbookState.value.copy(
        selectedWorkDetail = null,
        isWorkNotFound = false,
        error = null
    )
}

fun MeshRepository.clearWorkbookUploadError() {
    _workbookState.value = _workbookState.value.copy(uploadError = null)
}

fun MeshRepository.reportWorkbookUploadError(message: String) {
    _workbookState.value = _workbookState.value.copy(uploadError = message)
}

suspend fun MeshRepository.refreshActiveWorkbookLessons(nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
    if (RegionRegistry.currentRegion.isGosuslugiProvider) return@withContext
    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
    val todayLessons = _weekSchedule.value[todayStr]
        ?.takeIf { it.isNotEmpty() }
        ?: _scheduleToday.value
    val candidateLessons = WorkbookTimeUtils.selectActiveLessons(todayLessons, nowMs)
    if (candidateLessons.isEmpty()) {
        _workbookState.value = _workbookState.value.copy(
            isLoadingActiveLessons = false,
            activeLessons = emptyList()
        )
        return@withContext
    }

    _workbookState.value = _workbookState.value.copy(isLoadingActiveLessons = true)
    val existingById = _workbookState.value.activeLessons.associateBy { it.lessonScheduleItemId }
    val enriched = coroutineScope {
        candidateLessons.map { base ->
            async {
                val details = runCatching { fetchLessonDetails(base.lessonScheduleItemId) }.getOrNull()
                val sw = details?.studentWork
                val prev = existingById[base.lessonScheduleItemId]
                val beginMs = details?.beginUtcMs ?: base.beginMs
                val endMs = details?.endUtcMs ?: base.endMs
                base.copy(
                    beginMs = beginMs,
                    endMs = endMs,
                    deadlineMs = endMs + WorkbookTimeUtils.ACTIVE_EDIT_AFTER_LESSON_END_MS,
                    room = details?.room?.takeIf { it.isNotBlank() } ?: base.room,
                    teacherName = details?.teacherName?.takeIf { it.isNotBlank() } ?: base.teacherName,
                    studentWorkId = sw?.studentWorkId?.takeIf { it > 0L } ?: prev?.studentWorkId,
                    variant = sw?.variant ?: prev?.variant,
                    files = sw?.files ?: prev?.files.orEmpty()
                )
            }
        }.map { it.await() }
    }.filter { nowMs >= it.beginMs && nowMs < it.deadlineMs }

    _workbookState.value = _workbookState.value.copy(
        isLoadingActiveLessons = false,
        activeLessons = enriched
    )
}

suspend fun MeshRepository.uploadWorkbookPhotos(
    lessonScheduleItemId: Long,
    files: List<Triple<String, ByteArray, String>>,
    variant: Int? = null
): Result<List<String>> = withContext(Dispatchers.IO) {
    if (files.isEmpty()) return@withContext Result.success(emptyList())
    val existingLesson = _workbookState.value.activeLessons.firstOrNull { it.lessonScheduleItemId == lessonScheduleItemId }
    val existingFiles = existingLesson?.files.orEmpty()
    val availableSlots = (WorkbookTimeUtils.MAX_IMAGES_AMOUNT - existingFiles.size).coerceAtLeast(0)
    if (availableSlots == 0) {
        val err = "Можно прикрепить не более ${WorkbookTimeUtils.MAX_IMAGES_AMOUNT} файлов"
        _workbookState.value = _workbookState.value.copy(uploadError = err)
        return@withContext Result.failure(IllegalStateException(err))
    }
    val effectiveVariant = variant ?: existingLesson?.variant
    var nextOrder = (existingFiles.maxOfOrNull { it.ordinal } ?: 0) + 1
    existingLesson?.studentWorkId?.takeIf { it > 0L }?.let { lessonWorkIdCache[lessonScheduleItemId] = it }

    _workbookState.value = _workbookState.value.copy(
        uploadingLessonId = lessonScheduleItemId,
        uploadError = null
    )

    val uploaded = mutableListOf<String>()
    var lastError: Throwable? = null
    for ((fileName, bytes, mimeType) in files.take(availableSlots)) {
        val res = uploadStudentWorkPhoto(
            lessonScheduleItemId = lessonScheduleItemId,
            fileName = fileName,
            bytes = bytes,
            mimeType = mimeType,
            variant = effectiveVariant,
            orderNumber = nextOrder
        )
        res.onSuccess {
            uploaded.add(it)
            nextOrder += 1
        }.onFailure {
            lastError = it
        }
    }

    if (uploaded.isNotEmpty()) {
        refreshActiveWorkbookLessons()
    }
    _workbookState.value = _workbookState.value.copy(
        uploadingLessonId = null,
        uploadError = lastError?.let { it.localizedMessage ?: "Ошибка загрузки файла" }
    )
    if (uploaded.isNotEmpty()) {
        Result.success(uploaded)
    } else {
        Result.failure(lastError ?: IllegalStateException("Ошибка загрузки файла"))
    }
}

suspend fun MeshRepository.uploadWorkbookPhoto(
    lessonScheduleItemId: Long,
    fileName: String,
    bytes: ByteArray,
    mimeType: String = "image/jpeg",
    variant: Int? = null
): Result<String> {
    return uploadWorkbookPhotos(
        lessonScheduleItemId = lessonScheduleItemId,
        files = listOf(Triple(fileName, bytes, mimeType)),
        variant = variant
    ).map { it.firstOrNull() ?: fileName }
}

suspend fun MeshRepository.updateWorkbookVariant(
    lessonScheduleItemId: Long,
    studentWorkId: Long?,
    variant: Int?
): Result<Unit> = withContext(Dispatchers.IO) {
    val prevVariant = _workbookState.value.activeLessons
        .firstOrNull { it.lessonScheduleItemId == lessonScheduleItemId }
        ?.variant
    _workbookState.value = _workbookState.value.copy(
        activeLessons = _workbookState.value.activeLessons.map { item ->
            if (item.lessonScheduleItemId == lessonScheduleItemId) item.copy(variant = variant) else item
        },
        uploadError = null
    )
    val effectiveWorkId = studentWorkId?.takeIf { it > 0L } ?: lessonWorkIdCache[lessonScheduleItemId]
    if (effectiveWorkId == null || effectiveWorkId <= 0L) {
        return@withContext Result.success(Unit)
    }
    val token = sessionManager.authToken
        ?: return@withContext Result.failure(IllegalStateException("Не выполнена авторизация"))
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val bodyJson = com.google.gson.JsonObject().apply {
        if (variant != null && variant > 0) {
            addProperty("variant", variant)
        } else {
            add("variant", com.google.gson.JsonNull.INSTANCE)
        }
    }
    return@withContext try {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.studentWorkApi.updateStudentWorkVariant(
            ejPrefix = RegionRegistry.currentRegion.ejApiPrefix,
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentWorkId = effectiveWorkId,
            body = bodyJson
        )
        if (resp.isSuccessful) {
            Result.success(Unit)
        } else {
            val err = "Не удалось обновить вариант (HTTP ${resp.code()})"
            _workbookState.value = _workbookState.value.copy(
                activeLessons = _workbookState.value.activeLessons.map { item ->
                    if (item.lessonScheduleItemId == lessonScheduleItemId) item.copy(variant = prevVariant) else item
                },
                uploadError = err
            )
            Result.failure(IllegalStateException(err))
        }
    } catch (e: Exception) {
        val err = e.localizedMessage ?: "Ошибка обновления варианта"
        _workbookState.value = _workbookState.value.copy(
            activeLessons = _workbookState.value.activeLessons.map { item ->
                if (item.lessonScheduleItemId == lessonScheduleItemId) item.copy(variant = prevVariant) else item
            },
            uploadError = err
        )
        Result.failure(e)
    }
}

suspend fun MeshRepository.replaceWorkbookFile(
    lessonScheduleItemId: Long,
    studentWorkId: Long,
    oldFileUuid: String,
    oldOrderNumber: Int,
    fileName: String,
    bytes: ByteArray,
    mimeType: String = "image/jpeg"
): Result<String> = withContext(Dispatchers.IO) {
    if (bytes.size > WorkbookTimeUtils.MAX_FILE_SIZE_BYTES) {
        val err = "Размер файла превышает 5 МБ"
        _workbookState.value = _workbookState.value.copy(uploadError = err)
        return@withContext Result.failure(IllegalStateException(err))
    }
    val effectiveWorkId = studentWorkId.takeIf { it > 0L } ?: lessonWorkIdCache[lessonScheduleItemId] ?: 0L
    if (effectiveWorkId <= 0L || oldFileUuid.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Некорректный файл или работа"))
    }
    val token = sessionManager.authToken
        ?: return@withContext Result.failure(IllegalStateException("Не выполнена авторизация"))
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L

    _workbookState.value = _workbookState.value.copy(
        uploadingLessonId = lessonScheduleItemId,
        uploadError = null
    )

    workbookUploadMutex.lock()
    return@withContext try {
        val newUuid = uploadBytesToStudentWorkStorage(effectiveWorkId, fileName, bytes, mimeType)
            .getOrElse { err ->
                _workbookState.value = _workbookState.value.copy(
                    uploadingLessonId = null,
                    uploadError = err.localizedMessage ?: "Ошибка загрузки файла"
                )
                return@withContext Result.failure(err)
            }

        val ext = fileName.substringAfterLast('.', "jpeg").lowercase()
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.studentWorkApi.attachStudentWorkFiles(
            ejPrefix = RegionRegistry.currentRegion.ejApiPrefix,
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentWorkId = effectiveWorkId,
            body = ru.mesh.expressive.data.remote.StudentWorkFilesAttachRequest(
                files = listOf(
                    ru.mesh.expressive.data.remote.StudentWorkFileItem(
                        fileUuid = newUuid,
                        fileName = fileName,
                        orderNumber = oldOrderNumber.coerceAtLeast(1),
                        size = bytes.size.toLong(),
                        extension = ext
                    ),
                    ru.mesh.expressive.data.remote.StudentWorkFileItem(
                        fileUuid = oldFileUuid,
                        deleted = true
                    )
                )
            )
        )
        if (resp.isSuccessful) {
            refreshActiveWorkbookLessons()
            _workbookState.value = _workbookState.value.copy(uploadingLessonId = null)
            Result.success(fileName)
        } else {
            val err = "Не удалось заменить файл (HTTP ${resp.code()})"
            _workbookState.value = _workbookState.value.copy(
                uploadingLessonId = null,
                uploadError = err
            )
            Result.failure(IllegalStateException(err))
        }
    } catch (e: Exception) {
        val err = e.localizedMessage ?: "Ошибка замены файла"
        _workbookState.value = _workbookState.value.copy(
            uploadingLessonId = null,
            uploadError = err
        )
        Result.failure(e)
    } finally {
        workbookUploadMutex.unlock()
    }
}

suspend fun MeshRepository.reorderWorkbookFiles(
    lessonScheduleItemId: Long,
    studentWorkId: Long,
    orderedFileUuids: List<String>
): Result<Unit> = withContext(Dispatchers.IO) {
    val effectiveWorkId = studentWorkId.takeIf { it > 0L } ?: lessonWorkIdCache[lessonScheduleItemId] ?: 0L
    if (effectiveWorkId <= 0L || orderedFileUuids.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("Некорректные файлы или работа"))
    }
    val token = sessionManager.authToken
        ?: return@withContext Result.failure(IllegalStateException("Не выполнена авторизация"))
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L

    _workbookState.value = _workbookState.value.copy(
        uploadingLessonId = lessonScheduleItemId,
        uploadError = null
    )
    return@withContext try {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.studentWorkApi.attachStudentWorkFiles(
            ejPrefix = RegionRegistry.currentRegion.ejApiPrefix,
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentWorkId = effectiveWorkId,
            body = ru.mesh.expressive.data.remote.StudentWorkFilesAttachRequest(
                files = orderedFileUuids.mapIndexed { idx, uuid ->
                    ru.mesh.expressive.data.remote.StudentWorkFileItem(
                        fileUuid = uuid,
                        orderNumber = idx + 1
                    )
                }
            )
        )
        if (resp.isSuccessful) {
            refreshActiveWorkbookLessons()
            _workbookState.value = _workbookState.value.copy(uploadingLessonId = null)
            Result.success(Unit)
        } else {
            val err = "Не удалось изменить порядок (HTTP ${resp.code()})"
            _workbookState.value = _workbookState.value.copy(
                uploadingLessonId = null,
                uploadError = err
            )
            Result.failure(IllegalStateException(err))
        }
    } catch (e: Exception) {
        val err = e.localizedMessage ?: "Ошибка изменения порядка"
        _workbookState.value = _workbookState.value.copy(
            uploadingLessonId = null,
            uploadError = err
        )
        Result.failure(e)
    }
}

suspend fun MeshRepository.deleteWorkbookFile(
    lessonScheduleItemId: Long,
    studentWorkId: Long,
    fileUuid: String
): Result<Unit> = withContext(Dispatchers.IO) {
    val effectiveWorkId = studentWorkId.takeIf { it > 0L } ?: lessonWorkIdCache[lessonScheduleItemId] ?: 0L
    if (effectiveWorkId <= 0L || fileUuid.isBlank()) {
        return@withContext Result.failure(IllegalArgumentException("Некорректный файл или работа"))
    }
    val token = sessionManager.authToken
        ?: return@withContext Result.failure(IllegalStateException("Не выполнена авторизация"))
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L

    _workbookState.value = _workbookState.value.copy(
        uploadingLessonId = lessonScheduleItemId,
        uploadError = null
    )
    return@withContext try {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.studentWorkApi.attachStudentWorkFiles(
            ejPrefix = RegionRegistry.currentRegion.ejApiPrefix,
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentWorkId = effectiveWorkId,
            body = ru.mesh.expressive.data.remote.StudentWorkFilesAttachRequest(
                files = listOf(
                    ru.mesh.expressive.data.remote.StudentWorkFileItem(
                        fileUuid = fileUuid,
                        deleted = true
                    )
                )
            )
        )
        if (resp.isSuccessful) {
            _workbookState.value = _workbookState.value.copy(
                uploadingLessonId = null,
                activeLessons = _workbookState.value.activeLessons.map { item ->
                    if (item.lessonScheduleItemId == lessonScheduleItemId) {
                        item.copy(files = item.files.filterNot { it.id == fileUuid })
                    } else item
                }
            )
            refreshActiveWorkbookLessons()
            Result.success(Unit)
        } else {
            val err = "Не удалось удалить файл (HTTP ${resp.code()})"
            _workbookState.value = _workbookState.value.copy(
                uploadingLessonId = null,
                uploadError = err
            )
            Result.failure(IllegalStateException(err))
        }
    } catch (e: Exception) {
        val err = e.localizedMessage ?: "Ошибка удаления файла"
        _workbookState.value = _workbookState.value.copy(
            uploadingLessonId = null,
            uploadError = err
        )
        Result.failure(e)
    }
}
