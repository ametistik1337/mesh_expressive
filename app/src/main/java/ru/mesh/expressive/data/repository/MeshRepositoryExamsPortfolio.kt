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


internal suspend fun MeshRepository.fetchExamsInternal(
    bearerToken: String,
    profileId: Long,
    contingentGuid: String
) = kotlinx.coroutines.coroutineScope {
    val activeGuid = contingentGuid.trim()
    val mandatorySubjects = setOf(
        "русский язык",
        "математика",
        "математика базовая",
        "математика (базовый уровень)",
        "итоговое сочинение",
        "итоговое изложение",
        "итоговое собеседование"
    )

    val govJob = if (activeGuid.isNotBlank() && !RegionRegistry.currentRegion.isCollege) launch {
        try {
            val govResp = MeshNetworkClient.portfolioApi.getGovExamsList(
                token = bearerToken,
                profileId = profileId,
                personGuid = activeGuid
            )
            android.util.Log.d("MeshExams", "govexams/list code=${govResp.code()} guid=$activeGuid size=${govResp.body()?.data?.size}")
            if (govResp.isSuccessful && govResp.body() != null) {
                val list = govResp.body()!!.data.orEmpty().map { dto ->
                    val subjLower = dto.name.trim().lowercase()
                    GovExamItem(
                        id = dto.id,
                        examsId = dto.examsId ?: dto.id,
                        name = dto.name.ifBlank { "Экзамен" },
                        date = dto.date.orEmpty(),
                        formaGia = dto.formaGia.orEmpty(),
                        isApprobation = dto.approbation == true,
                        subjectId = dto.subjectId ?: 0L,
                        normalizedMarkValue = dto.normalizedMarkValue.orEmpty(),
                        normalizedMarkBasis = dto.normalizedMarkBasis.orEmpty(),
                        primaryMarkValue = dto.primaryMarkValue,
                        primaryMarkBasis = dto.primaryMarkBasis,
                        positiveResultThreshold = dto.positiveResultThreshold ?: 0,
                        percentMarkValue = dto.percentMarkValue,
                        isCredit = (dto.isCredit ?: 0) == 1,
                        variant = dto.examResult?.variant,
                        scoreA = dto.examResult?.scoreA,
                        scoreB = dto.examResult?.scoreB,
                        scoreC = dto.examResult?.scoreC,
                        scoreD = dto.examResult?.scoreD,
                        resultUrl = dto.examResult?.url?.takeIf { it.isNotBlank() },
                        isMandatory = mandatorySubjects.any { subjLower.contains(it) }
                    )
                }.sortedByDescending { it.date }
                _govExams.value = list
                sessionManager.cachedGovExams = list
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("MeshExams", "govexams/list error", e)
        }
    } else null

    val prepJob = launch {
        try {
            var egeOgeResp = MeshNetworkClient.uchebnikExamsApi.getEgeOgeList(token = bearerToken)
            android.util.Log.d("MeshExams", "uchebnik egeoge code=${egeOgeResp.code()}")
            if (!egeOgeResp.isSuccessful) {
                egeOgeResp = MeshNetworkClient.examsApi.getEgeOgeList(token = bearerToken)
                android.util.Log.d("MeshExams", "school egeoge code=${egeOgeResp.code()}")
            }
            if (egeOgeResp.isSuccessful && egeOgeResp.body() != null) {
                val root = egeOgeResp.body()!!
                val gson = sharedGson
                val levels: List<EgeOgeLevelDTO> = when {
                    root.isJsonArray -> root.asJsonArray.mapNotNull { el ->
                        try { gson.fromJson(el, EgeOgeLevelDTO::class.java) } catch (_: Exception) { null }
                    }
                    root.isJsonObject -> listOfNotNull(
                        try { gson.fromJson(root, EgeOgeLevelDTO::class.java) } catch (_: Exception) { null }
                    )
                    else -> emptyList()
                }
                val flattened = levels.flatMap { lvl ->
                    val lvlName = lvl.levelName
                    lvl.exam.orEmpty().map { ex ->
                        if (ex.levelName.isNullOrBlank() && !lvlName.isNullOrBlank()) {
                            ex.copy(levelName = lvlName)
                        } else ex
                    }
                }
                android.util.Log.d("MeshExams", "egeoge parsed count=${flattened.size}")
                if (flattened.isNotEmpty()) {
                    _egeOgeExams.value = flattened
                    sessionManager.cachedEgeOgeExams = flattened
                }
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("MeshExams", "egeoge error", e)
        }
    }

    govJob?.join()
    prepJob.join()
}

suspend fun MeshRepository.refreshExams() = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    if (!rawToken.isNullOrBlank() && profileId > 0L) {
        val bearer = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        fetchExamsInternal(bearer, profileId, _studentProfile.value.contingentGuid)
    }
}

suspend fun MeshRepository.fetchExamTasks(examId: Long): EgeOgeSubjectDetailDTO? = withContext(Dispatchers.IO) {
    try {
        val resp = MeshNetworkClient.uchebnikExamsApi.getExamTasks(examId = examId)
        if (resp.isSuccessful) resp.body() else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

suspend fun MeshRepository.fetchTaskMaterials(examId: Long, taskId: Long): EgeOgeTaskMaterialsDTO? = withContext(Dispatchers.IO) {
    try {
        val resp = MeshNetworkClient.uchebnikExamsApi.getTaskMaterials(examId = examId, taskId = taskId)
        if (resp.isSuccessful) resp.body() else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

suspend fun MeshRepository.resolveExamMaterialUrl(materialType: String, materialId: Long): String? = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken ?: return@withContext null
    val bearer = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
    try {
        val resp = MeshNetworkClient.examsApi.getMaterialPreview(
            token = bearer,
            materialType = materialType,
            materialId = materialId
        )
        if (resp.isSuccessful) {
            resp.body()?.url?.takeIf { it.isNotBlank() } ?: resp.body()?.previewUrl?.takeIf { it.isNotBlank() }
        } else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

internal suspend fun MeshRepository.fetchPortfolioInternal(
    bearerToken: String,
    profileId: Long,
    contingentGuid: String
) = kotlinx.coroutines.coroutineScope {
    if (RegionRegistry.currentRegion.isCollege) {
        return@coroutineScope
    }
    val activeGuid = contingentGuid.trim()
    if (activeGuid.isBlank()) {
        return@coroutineScope
    }

    val rewardsDeferred = async {
        try {
            MeshNetworkClient.portfolioApi.getRewardsList(
                token = bearerToken,
                profileId = profileId,
                personGuid = activeGuid,
                size = 9999
            ).body()?.data.orEmpty()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { emptyList() }
    }

    val eventsDeferred = async {
        try {
            MeshNetworkClient.portfolioApi.getEventsList(
                token = bearerToken,
                profileId = profileId,
                personGuid = activeGuid,
                size = 200
            ).body()?.data.orEmpty()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { emptyList() }
    }

    val diagDeferred = async {
        try {
            val resp = MeshNetworkClient.portfolioApi.getIndependentDiagnosticRating(
                token = bearerToken,
                profileId = profileId,
                personGuid = activeGuid
            )
            android.util.Log.d("MeshPortfolio", "diagRating code=${resp.code()} years=${resp.body()?.data?.size}")
            resp.body()?.data.orEmpty()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) { emptyList() }
    }

    val rewards = rewardsDeferred.await()
    val events = eventsDeferred.await()
    val diagYears = diagDeferred.await()

    val rewardsByEntityId = rewards
        .filter { !it.entityId.isNullOrBlank() }
        .associateBy { it.entityId!!.trim() }
    val matchedRewardIds = mutableSetOf<Long>()

    val achievements = mutableListOf<PortfolioAchievementItem>()

    events.forEach { ev ->
        val linkedReward = rewardsByEntityId[ev.id.toString()]
        if (linkedReward != null) matchedRewardIds.add(linkedReward.id)

        val stages = ev.olympiadResult.orEmpty().map { res ->
            OlympiadStageResult(
                name = res.nameContest?.takeIf { it.isNotBlank() } ?: "Этап",
                score = res.contestScore ?: 0.0,
                maxScore = res.maxContestScore ?: 0.0
            )
        }
        val totalScore = stages.lastOrNull()?.score
        val maxScore = stages.lastOrNull()?.maxScore?.takeIf { it > 0.0 } ?: ev.maxScore?.toDouble()
        val isOlympiad = ev.typeCode == 8 ||
            ev.name.contains("олимпиад", ignoreCase = true) ||
            ev.name.contains("всош", ignoreCase = true) ||
            ev.name.contains("мош", ignoreCase = true) ||
            stages.isNotEmpty()

        val evFiles = (ev.fileReferences.orEmpty() + linkedReward?.fileReferences.orEmpty())
            .filter { it.deleted != true && it.id > 0L }
            .distinctBy { it.id }
            .map { PortfolioFileAttachment(id = it.id, name = it.name.ifBlank { "Документ_${it.id}.pdf" }) }

        achievements.add(
            PortfolioAchievementItem(
                id = ev.id,
                title = ev.name.ifBlank { "Мероприятие" },
                category = ev.category?.value ?: if (isOlympiad) "Наука" else "Мероприятие",
                subcategory = ev.subcategory.orEmpty(),
                level = ev.levelOlympiad?.value ?: ev.levelEvent?.value ?: linkedReward?.levelReward?.value ?: "Школьный",
                type = if (isOlympiad) "Олимпиада" else "Мероприятие",
                date = ev.startDate.orEmpty(),
                endDate = ev.endDate.orEmpty(),
                organization = ev.organizators.orEmpty(),
                description = ev.description.orEmpty(),
                format = ev.format?.value.orEmpty(),
                profile = ev.profile.orEmpty(),
                stageEvent = ev.stageEvent.orEmpty(),
                location = ev.locationName ?: ev.location.orEmpty(),
                resultText = ev.result.orEmpty(),
                rewardName = linkedReward?.rewardType?.value ?: linkedReward?.name.orEmpty(),
                rewardNumber = linkedReward?.rewardNumber.orEmpty(),
                statusReward = linkedReward?.statusReward?.value.orEmpty(),
                isVerified = ev.source?.code == 12 || linkedReward?.source?.code == 12,
                isOlympiad = isOlympiad,
                entityType = linkedReward?.entityType ?: if (isOlympiad) "study" else "event",
                subjects = ev.subjects.orEmpty().mapNotNull { it.value?.takeIf { s -> s.isNotBlank() } },
                olympiadResults = stages,
                score = totalScore,
                maxScore = maxScore,
                files = evFiles
            )
        )
    }

    rewards.filter { it.id !in matchedRewardIds }.forEach { r ->
        val isOlympiad = r.name.contains("олимпиад", ignoreCase = true) ||
            r.name.contains("всош", ignoreCase = true) ||
            r.name.contains("мош", ignoreCase = true)
        val rFiles = r.fileReferences.orEmpty()
            .filter { it.deleted != true && it.id > 0L }
            .map { PortfolioFileAttachment(id = it.id, name = it.name.ifBlank { "Награда_${it.id}.pdf" }) }

        achievements.add(
            PortfolioAchievementItem(
                id = r.id + 10_000_000L,
                title = r.name.ifBlank { "Награда" },
                category = r.category?.value ?: "Достижение",
                subcategory = r.subcategory?.value.orEmpty(),
                level = r.levelReward?.value ?: "Школьный",
                type = r.rewardType?.value ?: "Награда",
                date = r.date.orEmpty(),
                organization = "",
                description = r.description.orEmpty(),
                rewardName = r.rewardType?.value ?: r.name,
                rewardNumber = r.rewardNumber.orEmpty(),
                statusReward = r.statusReward?.value.orEmpty(),
                isVerified = r.source?.code == 12,
                isOlympiad = isOlympiad,
                entityType = r.entityType ?: "reward",
                files = rFiles
            )
        )
    }

    if (achievements.isNotEmpty()) {
        val sorted = achievements.sortedByDescending { it.date }
        _portfolioAchievements.value = sorted
        sessionManager.cachedPortfolioAchievements = sorted
    }

    val diags = diagYears.flatMap { y ->
        val yearLabel = y.learningYear.orEmpty()
        y.independentDiagnosticRating.orEmpty().map { d ->
            val primaryScope = d.ratingClass ?: d.ratingSchool ?: d.ratingRegion
            val mark = primaryScope?.studentResultMarkValue ?: 0
            val maxRes = d.maxResult?.takeIf { it > 0.0 }
                ?: primaryScope?.diagnosticMaxResult?.toDoubleOrNull()?.takeIf { it > 0.0 }
                ?: 100.0
            val pct = primaryScope?.studentResult ?: if (maxRes > 0.0 && mark > 0) (mark / maxRes) * 100.0 else 0.0
            PortfolioDiagnosticItem(
                id = d.workId ?: 0L,
                learningYear = yearLabel,
                subject = d.subject.orEmpty().ifBlank { "Диагностика МЦКО" },
                resultMark = mark,
                maxResult = maxRes,
                percent = pct,
                level = primaryScope?.studentLevel.orEmpty(),
                classPlace = d.ratingClass?.studentPlace,
                classBetterThan = d.ratingClass?.diagnosticPercentLowerOthers,
                schoolPlace = d.ratingSchool?.studentPlace,
                schoolBetterThan = d.ratingSchool?.diagnosticPercentLowerOthers,
                regionPlace = d.ratingRegion?.studentPlace,
                regionBetterThan = d.ratingRegion?.diagnosticPercentLowerOthers,
                firstPlacePercent = primaryScope?.firstPlaceResult
            )
        }
    }.filter { it.subject.isNotBlank() && (it.id > 0L || it.percent > 0.0 || it.resultMark > 0) }
    if (diags.isNotEmpty()) {
        _portfolioDiagnostics.value = diags
        sessionManager.cachedPortfolioDiagnostics = diags
    }
}

suspend fun MeshRepository.refreshPortfolio() = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    if (!rawToken.isNullOrBlank() && profileId > 0L) {
        val bearer = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        fetchPortfolioInternal(bearer, profileId, _studentProfile.value.contingentGuid)
    }
}

suspend fun MeshRepository.fetchPortfolioItemDetail(entityType: String, id: Long): PortfolioItemDetailDTO? = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken ?: return@withContext null
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    if (profileId <= 0L) return@withContext null
    val bearer = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
    try {
        val resp = MeshNetworkClient.portfolioApi.getPortfolioItemDetails(
            token = bearer,
            profileId = profileId,
            entityType = entityType.ifBlank { "study" },
            id = id
        )
        if (resp.isSuccessful) resp.body()?.data else null
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

// ======================== Расширенные региональные / СПО / МЭШ / ЕПГУ API ========================

suspend fun MeshRepository.fetchCollegeStudentCard(forceRefresh: Boolean = true): StudentCardDTO? = withContext(Dispatchers.IO) {
    if (!RegionRegistry.currentRegion.isCollege) return@withContext null
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return@withContext null
    if (!forceRefresh && _collegeStudentCard.value != null) {
        return@withContext _collegeStudentCard.value
    }
    _isCollegeStudentCardLoading.value = true
    _collegeStudentCardError.value = null
    try {
        val resp = MeshNetworkClient.familyMobileApi.getStudentCard(
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentId = studentId
        )
        when {
            resp.isSuccessful && resp.body() != null -> {
                val card = resp.body()!!
                _collegeStudentCardNotFound.value = false
                _collegeStudentCard.value = card
                sessionManager.cachedCollegeStudentCard = card
                card
            }
            resp.code() == 404 -> {
                _collegeStudentCardNotFound.value = true
                _collegeStudentCard.value = null
                sessionManager.cachedCollegeStudentCard = null
                null
            }
            else -> {
                _collegeStudentCardError.value = "Ошибка загрузки билета (HTTP ${resp.code()})"
                _collegeStudentCard.value
            }
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _collegeStudentCardError.value = e.localizedMessage ?: "Сетевая ошибка"
        _collegeStudentCard.value
    } finally {
        _isCollegeStudentCardLoading.value = false
    }
}

suspend fun MeshRepository.createCollegeStudentCardQr(): StudentCardQrDTO? = withContext(Dispatchers.IO) {
    if (!RegionRegistry.currentRegion.isCollege) return@withContext null
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return@withContext null
    try {
        val resp = MeshNetworkClient.familyMobileApi.createStudentCardQr(
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentId = studentId
        )
        if (resp.isSuccessful && resp.body() != null) {
            val qr = resp.body()!!
            _collegeStudentCardQr.value = qr
            sessionManager.cachedCollegeStudentCardQr = qr
            qr
        } else {
            null
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

suspend fun MeshRepository.fetchCollegeAttestation(
    cacheKey: String,
    attestationForms: List<String>,
    academicYearId: Int? = null,
    isCurrentYear: Boolean? = null,
    forceRefresh: Boolean = true
): AttestationResponseDTO? = withContext(Dispatchers.IO) {
    if (!RegionRegistry.currentRegion.isCollege) return@withContext null
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return@withContext null
    val existing = _collegeAttestations.value[cacheKey]
    if (!forceRefresh && existing != null) {
        return@withContext existing
    }
    _isCollegeAttestationLoading.value = true
    _collegeAttestationError.value = null
    try {
        val resp = MeshNetworkClient.familyMobileApi.getAttestation(
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentId = studentId,
            attestationForms = attestationForms,
            academicYearId = academicYearId,
            isCurrentYear = isCurrentYear
        )
        if (resp.isSuccessful && resp.body() != null) {
            val body = resp.body()!!
            val updated = _collegeAttestations.value.toMutableMap().apply {
                put(cacheKey, body)
            }
            _collegeAttestations.value = updated
            sessionManager.cachedCollegeAttestations = updated
            body
        } else {
            _collegeAttestationError.value = "Ошибка загрузки зачетной книжки (HTTP ${resp.code()})"
            existing
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _collegeAttestationError.value = e.localizedMessage ?: "Сетевая ошибка"
        existing
    } finally {
        _isCollegeAttestationLoading.value = false
    }
}

suspend fun MeshRepository.downloadCollegeAttestationPdf(context: android.content.Context): ru.mesh.expressive.util.DownloadResult = withContext(Dispatchers.IO) {
    if (!RegionRegistry.currentRegion.isCollege) {
        return@withContext ru.mesh.expressive.util.DownloadResult.Error("Доступно только для колледжа")
    }
    val token = sessionManager.authToken
        ?: return@withContext ru.mesh.expressive.util.DownloadResult.Error("Требуется авторизация")
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val studentId = sessionManager.studentId.takeIf { it > 0L }
        ?: return@withContext ru.mesh.expressive.util.DownloadResult.Error("Не определен ID студента")
    val personGuid = _studentProfile.value.contingentGuid.ifBlank {
        ru.mesh.expressive.data.local.TokenUtils.extractPersonGuid(token).orEmpty()
    }
    if (personGuid.isBlank()) {
        return@withContext ru.mesh.expressive.util.DownloadResult.Error("Не определен GUID студента")
    }
    val schoolId = (_studentProfile.value.schoolId.takeIf { it > 0L }
        ?: _studentProfile.value.globalSchoolId.takeIf { it > 0L })
        ?: return@withContext ru.mesh.expressive.util.DownloadResult.Error("Не определен ID колледжа")
    try {
        val resp = MeshNetworkClient.familyMobileApi.getAttestationFile(
            token = bearer,
            profileId = profileId,
            subsystem = RegionRegistry.currentRegion.mesSubsystem,
            studentId = studentId,
            personId = personGuid,
            schoolId = schoolId
        )
        if (!resp.isSuccessful) {
            return@withContext ru.mesh.expressive.util.DownloadResult.Error("Ошибка выгрузки PDF (HTTP ${resp.code()})")
        }
        val body = resp.body()
            ?: return@withContext ru.mesh.expressive.util.DownloadResult.Error("Пустой ответ от сервера")
        val gbNum = _studentProfile.value.gradeBookNumber.takeIf { it.isNotBlank() }?.let { "_$it" }.orEmpty()
        val fileName = "Зачетная_книжка${gbNum}.pdf"
        ru.mesh.expressive.util.MeshFileDownloader.saveResponseBody(context, body, fileName)
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        ru.mesh.expressive.util.DownloadResult.Error(e.localizedMessage ?: "Ошибка выгрузки PDF")
    }
}

suspend fun MeshRepository.fetchLessonCompilations(
    lessonId: Long,
    date: String? = null
): ru.mesh.expressive.data.remote.CompilationsResponseDTO? = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val region = RegionRegistry.currentRegion
    runCatching {
        val resp = if (region.isCollege) {
            MeshNetworkClient.materialsApi.getProfeducationCompilations(
                token = bearer,
                subsystem = region.mesSubsystem,
                lessonId = lessonId,
                studentProfileId = profileId,
                date = date
            )
        } else {
            MeshNetworkClient.materialsApi.getCompilations(
                token = bearer,
                subsystem = region.mesSubsystem,
                lessonId = lessonId,
                studentProfileId = profileId,
                date = date
            )
        }
        if (resp.isSuccessful) resp.body() else null
    }.getOrNull()
}

suspend fun MeshRepository.fetchAdditionalEducationGroups(): com.google.gson.JsonElement? = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val studentId = sessionManager.studentId.takeIf { it > 0L } ?: return@withContext null
    runCatching {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.additionalServicesApi
            .getAdditionalEducationGroups(bearer, profileId, RegionRegistry.currentRegion.mesSubsystem, studentId.toString())
        if (resp.isSuccessful) resp.body() else null
    }.getOrNull()
}

suspend fun MeshRepository.fetchIssuedBooks(): com.google.gson.JsonElement? = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val guid = _studentProfile.value.contingentGuid.takeIf { it.isNotBlank() } ?: return@withContext null
    runCatching {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.additionalServicesApi
            .getIssuedBooks(bearer, RegionRegistry.currentRegion.mesSubsystem, guid)
        if (resp.isSuccessful) resp.body() else null
    }.getOrNull()
}

suspend fun MeshRepository.fetchCertificates(limit: Int = 20, offset: Int = 0): com.google.gson.JsonElement? = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val guid = _studentProfile.value.contingentGuid.takeIf { it.isNotBlank() } ?: return@withContext null
    runCatching {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.additionalServicesApi
            .getCertificates(bearer, guid, limit, offset)
        if (resp.isSuccessful) resp.body() else null
    }.getOrNull()
}

suspend fun MeshRepository.fetchMessagesFeed(page: Int = 1, npp: Int = 20): com.google.gson.JsonElement? = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext null
    val bearer = if (token.startsWith("Bearer ")) token else "Bearer $token"
    runCatching {
        val resp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.messagesAndKnowledgeApi
            .getMessagesFeed(bearer, RegionRegistry.currentRegion.mesSubsystem, page, npp)
        if (resp.isSuccessful) resp.body() else null
    }.getOrNull()
}

suspend fun MeshRepository.fetchEpguRegions(): List<ru.mesh.expressive.data.remote.EpguRegionModelDto> = withContext(Dispatchers.IO) {
    val resp = runCatching { executeGosuslugiWithRefresh { gosuslugiApi.getRegions() } }.getOrNull()
    val list = resp?.body().orEmpty()
    if (list.isNotEmpty()) _epguRegions.value = list
    list
}

suspend fun MeshRepository.fetchEpguChecklists(): List<ru.mesh.expressive.data.remote.EpguChecklistDto> = withContext(Dispatchers.IO) {
    val sid = sessionManager.epguStudentId?.takeIf { it.isNotBlank() } ?: return@withContext emptyList()
    runCatching {
        val resp = executeGosuslugiWithRefresh { gosuslugiApi.getChecklists(sid) }
        if (resp.isSuccessful) resp.body().orEmpty() else emptyList()
    }.getOrDefault(emptyList())
}

suspend fun MeshRepository.toggleEpguChecklistTask(
    intervalId: String,
    checklistId: String,
    taskId: String?,
    completed: Boolean
): Boolean = withContext(Dispatchers.IO) {
    val sid = sessionManager.epguStudentId?.takeIf { it.isNotBlank() } ?: return@withContext false
    runCatching {
        executeGosuslugiWithRefresh {
            gosuslugiApi.checkChecklistTask(
                ru.mesh.expressive.data.remote.EpguChecklistCheckRequest(
                    studentId = sid,
                    intervalId = intervalId,
                    checklistId = checklistId,
                    taskId = taskId,
                    completed = completed
                )
            )
        }.isSuccessful
    }.getOrDefault(false)
}

suspend fun MeshRepository.sendEpguFeedback(text: String): Boolean = withContext(Dispatchers.IO) {
    if (text.isBlank()) return@withContext false
    runCatching {
        executeGosuslugiWithRefresh {
            gosuslugiApi.sendFeedback(ru.mesh.expressive.data.remote.EpguFeedbackRequest(text = text))
        }.isSuccessful
    }.getOrDefault(false)
}

fun MeshRepository.selectSoftSkillsTeacher(staffId: Long?) {
    _softSkillsState.value = _softSkillsState.value.copy(selectedStaffId = staffId)
}

fun MeshRepository.clearSoftSkillsActionMessage() {
    _softSkillsState.value = _softSkillsState.value.copy(actionMessage = null)
}

suspend fun MeshRepository.fetchSoftSkills(
    requestedAcademicYearId: Long? = null,
    requestedPeriodId: Long? = null
) = withContext(Dispatchers.IO) {
    if (!sessionManager.isLoggedIn) {
        _softSkillsState.value = SoftSkillsDataMapper.buildDemoState()
        return@withContext
    }
    if (ru.mesh.expressive.data.remote.RegionRegistry.currentRegion.isGosuslugiProvider) {
        _softSkillsState.value = _softSkillsState.value.copy(
            isLoading = false,
            error = "Раздел недоступен для провайдера Госуслуги Моя школа"
        )
        return@withContext
    }
    val rawToken = sessionManager.authToken?.trim().orEmpty()
    if (rawToken.isBlank()) return@withContext
    val cleanToken = if (rawToken.startsWith("Bearer ", ignoreCase = true)) {
        rawToken.substring(7).trim()
    } else rawToken
    val bearer = "Bearer $cleanToken"
    val profileId = sessionManager.profileId.toLongOrNull() ?: _studentProfile.value.profileId

    val cachedProf = sessionManager.cachedProfile
    val personGuid = _studentProfile.value.contingentGuid.ifBlank { cachedProf?.contingentGuid.orEmpty() }.trim()
    var orgId = _studentProfile.value.globalSchoolId.takeIf { it > 0L }
        ?: cachedProf?.globalSchoolId?.takeIf { it > 0L }
        ?: 0L
    val classLevel = _studentProfile.value.classLevelId.takeIf { it > 0 }
        ?: cachedProf?.classLevelId?.takeIf { it > 0 }
        ?: Regex("^\\d+").find(_studentProfile.value.className.ifBlank { cachedProf?.className.orEmpty() }.trim())
            ?.value?.toIntOrNull()

    if (personGuid.isBlank()) {
        _softSkillsState.value = _softSkillsState.value.copy(
            isLoading = false,
            error = "Идентификатор ученика (contingentGuid) ещё не загружен"
        )
        return@withContext
    }

    val prev = _softSkillsState.value
    _softSkillsState.value = prev.copy(
        isLoading = true,
        error = null,
        studentPersonId = personGuid,
        organizationId = orgId,
        parallel = classLevel
    )

    try {
        // 1. Учебные годы (для заголовка aid и переключателя годов)
        var academicYears = prev.academicYears
        if (academicYears.isEmpty() || requestedAcademicYearId == null) {
            val ayResp = runCatching {
                MeshExtendedNetworkClient.ejCoreExtendedApi.getAcademicYears(
                    token = bearer,
                    profileId = profileId
                )
            }.getOrNull()
            if (ayResp != null && ayResp.isSuccessful) {
                val parsed = SoftSkillsDataMapper.parseAcademicYears(ayResp.body())
                if (parsed.isNotEmpty()) academicYears = parsed
            }
        }

        val today = LocalDate.now()
        val selectedAyId = SoftSkillsPeriods.selectAcademicYearId(
            years = academicYears,
            requestedId = requestedAcademicYearId,
            previousId = prev.selectedAcademicYearId,
            today = today
        )

        // 2. Периоды SoftSkills: кэш обновляем только при смене периода
        val cachedPeriods = sessionManager.cachedSoftSkillsPeriods
            ?.takeIf { it.studentPersonId == personGuid }
            ?.takeIf { selectedAyId == null || it.academicYearId == null || it.academicYearId == selectedAyId }

        var periodsStudentId: String? = personGuid
        var resolvedAyId: Long? = selectedAyId
        var resolvedAyName: String = academicYears.firstOrNull { it.id == selectedAyId }?.name.orEmpty()
        var periods: List<SoftSkillsPeriod> = emptyList()

        val freshCache = cachedPeriods?.takeIf { SoftSkillsPeriods.isCacheFresh(it.periods, today) }
        if (freshCache != null) {
            periods = freshCache.periods
            resolvedAyId = freshCache.academicYearId ?: selectedAyId
            resolvedAyName = freshCache.academicYearName.ifBlank {
                academicYears.firstOrNull { it.id == resolvedAyId }?.name.orEmpty()
            }
            periodsStudentId = freshCache.studentPersonId
        } else {
            val periodsResp = runCatching {
                MeshNetworkClient.softSkillsApi.getPeriods(
                    token = bearer,
                    profileId = profileId,
                    aid = selectedAyId,
                    studentPersonId = personGuid
                )
            }.getOrNull()

            if (periodsResp == null || !periodsResp.isSuccessful) {
                if (cachedPeriods != null) {
                    periods = cachedPeriods.periods
                    resolvedAyId = cachedPeriods.academicYearId ?: selectedAyId
                    resolvedAyName = cachedPeriods.academicYearName.ifBlank {
                        academicYears.firstOrNull { it.id == resolvedAyId }?.name.orEmpty()
                    }
                    periodsStudentId = cachedPeriods.studentPersonId
                } else {
                    val code = periodsResp?.code()
                    if (code == 401) notifyUnauthorized()
                    val errBody = runCatching { periodsResp?.errorBody()?.string()?.take(180) }.getOrNull()
                    _softSkillsState.value = _softSkillsState.value.copy(
                        isLoading = false,
                        academicYears = academicYears,
                        selectedAcademicYearId = selectedAyId,
                        error = "Не удалось загрузить периоды SoftSkills (HTTP ${code ?: "network"}${if (!errBody.isNullOrBlank()) ": $errBody" else ""})"
                    )
                    return@withContext
                }
            } else {
                val periodsDto = periodsResp.body()
                resolvedAyId = periodsDto?.academicYearId ?: selectedAyId
                resolvedAyName = periodsDto?.academicYearName
                    ?: academicYears.firstOrNull { it.id == resolvedAyId }?.name
                    ?: ""
                periodsStudentId = periodsDto?.studentPersonId ?: personGuid
                periods = periodsDto?.periods.orEmpty().map { p ->
                    SoftSkillsPeriod(
                        periodId = p.periodId,
                        periodName = p.periodName?.takeIf { it.isNotBlank() } ?: "Период #${p.periodId}",
                        existTeacherAnswer = p.existTeacherAnswer,
                        existStudentAnswer = p.existStudentAnswer,
                        isCurrent = p.isCurrent,
                        beginDate = p.beginDate.orEmpty(),
                        endDate = p.endDate.orEmpty()
                    )
                }
                if (periods.isNotEmpty()) {
                    sessionManager.cachedSoftSkillsPeriods = SoftSkillsPeriodsCache(
                        studentPersonId = periodsStudentId ?: personGuid,
                        academicYearId = resolvedAyId,
                        academicYearName = resolvedAyName,
                        periods = periods
                    )
                }
            }
        }

        val targetPeriodId = requestedPeriodId?.takeIf { id -> periods.any { it.periodId == id } }
            ?: prev.selectedPeriodId?.takeIf { id -> periods.any { it.periodId == id } }
            ?: SoftSkillsPeriods.defaultPeriodId(periods, today)

        // 3. Параллельно: учителя + шаблон вопросов + анкета ученика
        coroutineScope {
            val teachersDeferred = async {
                if (targetPeriodId == null) null
                else runCatching {
                    MeshNetworkClient.softSkillsApi.getTeacherSubjectsForStudent(
                        token = bearer,
                        profileId = profileId,
                        aid = resolvedAyId,
                        studentPersonId = personGuid,
                        periodId = targetPeriodId
                    )
                }.getOrNull()
            }
            val qaDeferred = async {
                val primary = runCatching {
                    MeshNetworkClient.softSkillsApi.getQuestionsAnswers(
                        token = bearer,
                        profileId = profileId,
                        aid = resolvedAyId,
                        parallel = null
                    )
                }.getOrNull()
                if (primary != null && primary.isSuccessful && primary.body()?.questionGroups?.isNotEmpty() == true) {
                    primary
                } else if (classLevel != null) {
                    runCatching {
                        MeshNetworkClient.softSkillsApi.getQuestionsAnswers(
                            token = bearer,
                            profileId = profileId,
                            aid = resolvedAyId,
                            parallel = classLevel
                        )
                    }.getOrNull() ?: primary
                } else {
                    primary
                }
            }
            val studentDeferred = async {
                if (targetPeriodId == null || orgId <= 0L) null
                else runCatching {
                    MeshNetworkClient.softSkillsApi.getStudentSurvey(
                        token = bearer,
                        profileId = profileId,
                        aid = resolvedAyId,
                        studentPersonId = personGuid,
                        organizationId = orgId,
                        periodId = targetPeriodId
                    )
                }.getOrNull()
            }

            val teachersDto = teachersDeferred.await()?.takeIf { it.isSuccessful }?.body()
            val qaDto = qaDeferred.await()?.takeIf { it.isSuccessful }?.body()
            var studentDto = studentDeferred.await()?.takeIf { it.isSuccessful }?.body()

            val rawTeachers = teachersDto?.teachers.orEmpty()
            if (orgId <= 0L) {
                orgId = rawTeachers.firstOrNull { it.organizationId > 0L }?.organizationId ?: 0L
                if (orgId > 0L && targetPeriodId != null && studentDto == null) {
                    studentDto = runCatching {
                        MeshNetworkClient.softSkillsApi.getStudentSurvey(
                            token = bearer,
                            profileId = profileId,
                            aid = resolvedAyId,
                            studentPersonId = personGuid,
                            organizationId = orgId,
                            periodId = targetPeriodId
                        )
                    }.getOrNull()?.takeIf { it.isSuccessful }?.body()
                }
            }

            // 4. Загружаем анкету КАЖДОГО учителя параллельно
            val teacherInfos = if (targetPeriodId != null && rawTeachers.isNotEmpty()) {
                rawTeachers.map { t ->
                    async {
                        val effectiveOrgId = t.organizationId.takeIf { it > 0L } ?: orgId
                        val surveyResp = if (effectiveOrgId > 0L) {
                            runCatching {
                                MeshNetworkClient.softSkillsApi.getTeacherSurvey(
                                    token = bearer,
                                    profileId = profileId,
                                    aid = resolvedAyId,
                                    studentPersonId = personGuid,
                                    staffId = t.staffId,
                                    organizationId = effectiveOrgId,
                                    periodId = targetPeriodId
                                )
                            }.getOrNull()
                        } else null

                        val body = surveyResp?.takeIf { it.isSuccessful }?.body()
                        val results = body?.teacherResults.orEmpty()
                        val allQ = results.flatMap { it.questions.orEmpty() }
                        val gradedQ = allQ.filter { SoftSkillsDataMapper.isGraded(it) }
                        val avgWeight = gradedQ
                            .takeIf { it.isNotEmpty() }
                            ?.map { it.answerWeight }
                            ?.average()
                        val err = if (surveyResp != null && !surveyResp.isSuccessful) {
                            "HTTP ${surveyResp.code()}"
                        } else null

                        SoftSkillsTeacherInfo(
                            staffId = t.staffId,
                            organizationId = effectiveOrgId,
                            teacherFio = t.teacherFio?.takeIf { it.isNotBlank() } ?: "Учитель #${t.staffId}",
                            subjects = t.subjects.orEmpty().map { s ->
                                SoftSkillsSubject(
                                    subjectId = s.subjectId,
                                    subjectName = s.subjectName.orEmpty()
                                )
                            },
                            surveyId = body?.surveyId,
                            results = results,
                            averageWeight = avgWeight,
                            answeredCount = gradedQ.size,
                            error = err
                        )
                    }
                }.awaitAll()
            } else emptyList()

            val selectedStaff = prev.selectedStaffId?.takeIf { id -> teacherInfos.any { it.staffId == id } }
            val mergedGroups = SoftSkillsDataMapper.buildGroups(
                template = qaDto,
                studentSurvey = studentDto,
                teachers = teacherInfos
            )

            _softSkillsState.value = _softSkillsState.value.copy(
                isLoading = false,
                error = null,
                studentPersonId = periodsStudentId ?: personGuid,
                organizationId = studentDto?.organizationId ?: orgId,
                parallel = classLevel,
                academicYears = academicYears,
                selectedAcademicYearId = resolvedAyId,
                academicYearName = resolvedAyName,
                periods = periods,
                selectedPeriodId = targetPeriodId,
                teachers = teacherInfos,
                selectedStaffId = selectedStaff,
                studentSurveyId = studentDto?.surveyId,
                studentSurveyOrgId = studentDto?.organizationId,
                groups = mergedGroups,
                questionTemplateGroups = qaDto?.questionGroups.orEmpty(),
                answerOptions = qaDto?.answers.orEmpty(),
                totalQuestionsCount = qaDto?.totalQuestionsCount ?: mergedGroups.sumOf { it.questions.size }
            )
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _softSkillsState.value = _softSkillsState.value.copy(
            isLoading = false,
            error = e.localizedMessage ?: e.javaClass.simpleName
        )
    }
}

suspend fun MeshRepository.saveSoftSkillsSurvey(answers: Map<Long, Long>): Boolean = withContext(Dispatchers.IO) {
    val state = _softSkillsState.value
    val periodId = state.selectedPeriodId ?: return@withContext false
    if (!sessionManager.isLoggedIn) {
        _softSkillsState.value = state.copy(actionMessage = "Демо-режим: отправка анкеты недоступна")
        return@withContext false
    }
    val rawToken = sessionManager.authToken?.trim().orEmpty()
    if (rawToken.isBlank()) return@withContext false
    val cleanToken = if (rawToken.startsWith("Bearer ", ignoreCase = true)) rawToken.substring(7).trim() else rawToken
    val bearer = "Bearer $cleanToken"
    val profileId = sessionManager.profileId.toLongOrNull() ?: _studentProfile.value.profileId
    val personGuid = state.studentPersonId.ifBlank {
        _studentProfile.value.contingentGuid.ifBlank { sessionManager.cachedProfile?.contingentGuid.orEmpty() }
    }.trim()

    if (personGuid.isBlank()) {
        _softSkillsState.value = state.copy(actionMessage = "Ошибка: не найден student_person_id")
        return@withContext false
    }

    // Официальный клиент в режиме редактирования шлет только изменённые ответы (getAnswersDiff)
    val existingAnswersMap = state.groups
        .flatMap { it.questions }
        .mapNotNull { q -> q.studentAnswerId?.let { ansId -> q.questionId to ansId } }
        .toMap()
    val isEdit = state.studentSurveyId != null && existingAnswersMap.isNotEmpty()
    val answersToSend = if (isEdit) {
        answers.filter { (qId, ansId) -> existingAnswersMap[qId] != ansId }
    } else {
        answers
    }

    if (answersToSend.isEmpty()) {
        _softSkillsState.value = state.copy(actionMessage = "Изменений в ответах нет")
        return@withContext true
    }

    _softSkillsState.value = state.copy(isSaving = true, actionMessage = null)
    return@withContext try {
        val payload = SoftSkillsSaveSurveyRequestDTO(
            studentPersonId = personGuid,
            periodId = periodId,
            answers = answersToSend.entries.map { (qId, aId) ->
                SoftSkillsAnswerInputDTO(questionId = qId, answerId = aId)
            }
        )
        val resp = MeshNetworkClient.softSkillsApi.saveSurvey(
            token = bearer,
            profileId = profileId,
            aid = state.selectedAcademicYearId,
            body = payload
        )
        if (resp.isSuccessful) {
            val rawBody = runCatching { resp.body()?.string() }.getOrNull().orEmpty()
            val parsedSurveyId = runCatching {
                if (rawBody.isNotBlank()) {
                    sharedGson.fromJson(rawBody, SoftSkillsSaveSurveyResponseDTO::class.java)?.surveyId
                } else null
            }.getOrNull()
            fetchSoftSkills(state.selectedAcademicYearId, periodId)
            _softSkillsState.value = _softSkillsState.value.copy(
                isSaving = false,
                actionMessage = "Самооценка сохранена${parsedSurveyId?.let { " (survey_id=$it)" } ?: ""}"
            )
            true
        } else {
            val err = runCatching { resp.errorBody()?.string()?.take(240) }.getOrNull()
            _softSkillsState.value = _softSkillsState.value.copy(
                isSaving = false,
                actionMessage = "Ошибка сохранения HTTP ${resp.code()}${if (!err.isNullOrBlank()) ": $err" else ""}"
            )
            false
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _softSkillsState.value = _softSkillsState.value.copy(
            isSaving = false,
            actionMessage = "Ошибка: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
        false
    }
}

suspend fun MeshRepository.deleteSoftSkillsSurvey(): Boolean = withContext(Dispatchers.IO) {
    val state = _softSkillsState.value
    val surveyId = state.studentSurveyId ?: return@withContext false
    if (!sessionManager.isLoggedIn) {
        _softSkillsState.value = state.copy(actionMessage = "Демо-режим: удаление недоступно")
        return@withContext false
    }
    val rawToken = sessionManager.authToken?.trim().orEmpty()
    if (rawToken.isBlank()) return@withContext false
    val cleanToken = if (rawToken.startsWith("Bearer ", ignoreCase = true)) rawToken.substring(7).trim() else rawToken
    val bearer = "Bearer $cleanToken"
    val profileId = sessionManager.profileId.toLongOrNull() ?: _studentProfile.value.profileId

    _softSkillsState.value = state.copy(isSaving = true, actionMessage = null)
    return@withContext try {
        val resp = MeshNetworkClient.softSkillsApi.deleteSurvey(
            token = bearer,
            profileId = profileId,
            aid = state.selectedAcademicYearId,
            surveyId = surveyId
        )
        if (resp.isSuccessful) {
            fetchSoftSkills(state.selectedAcademicYearId, state.selectedPeriodId)
            _softSkillsState.value = _softSkillsState.value.copy(
                isSaving = false,
                actionMessage = "Самооценка удалена"
            )
            true
        } else {
            _softSkillsState.value = _softSkillsState.value.copy(
                isSaving = false,
                actionMessage = "Ошибка удаления (HTTP ${resp.code()})"
            )
            false
        }
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        _softSkillsState.value = _softSkillsState.value.copy(
            isSaving = false,
            actionMessage = "Ошибка: ${e.localizedMessage ?: e.javaClass.simpleName}"
        )
        false
    }
}

