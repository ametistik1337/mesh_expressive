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


suspend fun MeshRepository.claimDailyGift(): String = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken
    if (token.isNullOrBlank()) {
        val current = _gamificationProfile.value
        _gamificationProfile.value = current.copy(
            coinsCount = current.coinsCount + 150,
            dailyGiftAvailable = false
        )
        return@withContext "Демо-режим: 150 звезд успешно начислены!"
    }

    val cleanToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L

    try {
        val resp = MeshNetworkClient.gamificationApi.claimSystemGift(
            cleanToken, profileId, "familymp", "diary-mobile"
        )
        if (resp.isSuccessful) {
            val current = _gamificationProfile.value
            _gamificationProfile.value = current.copy(
                coinsCount = current.coinsCount + 150,
                dailyGiftAvailable = false
            )
            return@withContext "150 звезд успешно зачислены на ваш баланс!"
        } else {
            _gamificationProfile.value = _gamificationProfile.value.copy(
                dailyGiftAvailable = false
            )
            return@withContext "Ежедневный подарок уже был получен ранее."
        }
    } catch (_: Exception) {
        _gamificationProfile.value = _gamificationProfile.value.copy(
            dailyGiftAvailable = false
        )
        return@withContext "Ежедневный подарок уже был получен ранее."
    }
}

internal suspend fun MeshRepository.fetchGamificationWorksList(
    bearerToken: String,
    profileId: Long,
    gamifProfileId: String
) = coroutineScope {
    if (profileId <= 0L || gamifProfileId.isBlank() || gamifProfileId == "0") {
        return@coroutineScope
    }
    val parallelIds = _studentProfile.value.classLevelId.takeIf { it > 0 }?.let { listOf(it) }
    val accessibleDeferred = async(Dispatchers.IO) {
        runCatching {
            MeshNetworkClient.gamificationApi.searchWorks(
                token = bearerToken,
                profileId = profileId,
                gamificationProfileId = gamifProfileId,
                request = WorksSearchRequest(
                    pagination = PaginationDTO(pageNumber = 1, pageSize = 20),
                    filters = WorksFiltersDTO(
                        states = listOf("ACCESSIBLE"),
                        workTypeIds = listOf(0),
                        parallelIds = parallelIds
                    )
                )
            )
        }.getOrNull()
    }
    val wonDeferred = async(Dispatchers.IO) {
        runCatching {
            MeshNetworkClient.gamificationApi.searchWorks(
                token = bearerToken,
                profileId = profileId,
                gamificationProfileId = gamifProfileId,
                request = WorksSearchRequest(
                    pagination = PaginationDTO(pageNumber = 1, pageSize = 20),
                    filters = WorksFiltersDTO(
                        states = listOf("WON"),
                        workTypeIds = listOf(0),
                        parallelIds = parallelIds
                    )
                )
            )
        }.getOrNull()
    }
    val accResp = accessibleDeferred.await()
    val wonResp = wonDeferred.await()
    val accItems = if (accResp?.isSuccessful == true) accResp.body()?.items.orEmpty() else null
    val wonItems = if (wonResp?.isSuccessful == true) wonResp.body()?.items.orEmpty() else emptyList()
    if (accItems != null) {
        val combined = (accItems + wonItems).distinctBy { it.id }
        _works.value = combined
        sessionManager.cachedWorks = combined
    }
}

suspend fun MeshRepository.refreshGamificationWorks() = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken ?: return@withContext
    val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val actualGamifId = (_gamificationProfile.value.id ?: profileId).toString()
    if (profileId <= 0L || actualGamifId.isBlank() || actualGamifId == "0") return@withContext
    try {
        fetchGamificationWorksList(bearerToken, profileId, actualGamifId)
    } catch (_: Exception) {}
}

suspend fun MeshRepository.launchGamificationWork(work: WorkItem): Result<String> = withContext(Dispatchers.IO) {
    val materialId = work.materialId
        ?: return@withContext Result.failure(IllegalStateException("У задания отсутствует materialId"))
    val token = sessionManager.authToken
        ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
    val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"

    try {
        val region = RegionRegistry.currentRegion
        val baseSchoolUrl = region.apiSchoolUrl.trimEnd('/')
        val launchUrl = "$baseSchoolUrl/${region.ejApiPrefix}/partners/v1/homeworks/launch"
        val profileId = sessionManager.profileId.ifBlank { _studentProfile.value.id }
        val resp = MeshNetworkClient.partnerLaunchApi.launchPartnerHomework(
            url = launchUrl,
            token = bearerToken,
            profileId = profileId,
            subsystem = region.mesSubsystem,
            clientType = "diary-mobile",
            materialId = materialId,
            workId = work.id
        )
        val code = resp.code()
        if (code in 300..399) {
            val resolvedLocation = resolveLaunchUrlCandidate(resp.headers()["Location"], baseSchoolUrl)
            if (!resolvedLocation.isNullOrBlank()) {
                return@withContext Result.success(resolvedLocation)
            }
        }
        if (resp.isSuccessful || code in 300..399) {
            val rawBody = (resp.body() ?: resp.errorBody())?.string()?.trim().orEmpty()
            val jsonUrl = if (rawBody.startsWith("{")) {
                runCatching {
                    val json = org.json.JSONObject(rawBody)
                    json.optString("url").ifBlank { json.optString("link") }
                }.getOrNull()
            } else null
            val resolvedBodyUrl = resolveLaunchUrlCandidate(jsonUrl ?: rawBody, baseSchoolUrl)
            if (!resolvedBodyUrl.isNullOrBlank()) {
                return@withContext Result.success(resolvedBodyUrl)
            }
        }
        Result.failure(IllegalStateException("Не удалось получить ссылку на задание (HTTP $code)"))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun MeshRepository.claimWorkPoints(work: WorkItem): Result<Int> = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken
    val bearerToken = if (token != null) {
        if (token.startsWith("Bearer ")) token else "Bearer $token"
    } else null

    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val gamifId = _gamificationProfile.value.id?.toString() ?: profileId.toString()

    if (bearerToken != null) {
        try {
            val resp = MeshNetworkClient.gamificationApi.updateWorkPoints(
                bearerToken,
                profileId,
                "familymp",
                "diary-mobile",
                gamifId,
                work.id
            )
            if (!resp.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException("Не удалось начислить звезды (HTTP ${resp.code()})")
                )
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
    }

    val updatedWorks = _works.value.map {
        if (it.id == work.id) it.copy(state = "WON", isPointsAvailable = false, isCompletedLegacy = true) else it
    }
    _works.value = updatedWorks
    sessionManager.cachedWorks = updatedWorks

    val updatedProfile = _gamificationProfile.value.copy(
        coinsCount = _gamificationProfile.value.coinsCount + work.rewardStars
    )
    _gamificationProfile.value = updatedProfile
    sessionManager.cachedGamificationProfile = updatedProfile

    if (bearerToken != null) {
        try {
            val personGuid = _studentProfile.value.contingentGuid
                .ifBlank { sessionManager.cachedProfile?.contingentGuid.orEmpty() }
            if (personGuid.isNotBlank()) {
                val profResp = MeshNetworkClient.gamificationApi.getGamificationProfile(
                    bearerToken, profileId, "familymp", "diary-mobile", personGuid
                )
                if (profResp.isSuccessful && profResp.body() != null) {
                    val g = profResp.body()!!
                    realCoinsCount = g.coinsCount
                    val synced = g.copy(
                        infiniteStarsOverride = sessionManager.infiniteStarsOverride,
                        coinsCount = g.coinsCount,
                        dailyGiftAvailable = false
                    )
                    _gamificationProfile.value = synced
                    sessionManager.cachedGamificationProfile = synced
                }
            }
            fetchGamificationWorksList(bearerToken, profileId, gamifId)
        } catch (_: Exception) {}
    }

    Result.success(work.rewardStars)
}

suspend fun MeshRepository.autoCompleteAllQuests(): AutoCompleteResult = withContext(Dispatchers.IO) {
    val token = sessionManager.authToken
    val bearerToken = if (token != null) {
        if (token.startsWith("Bearer ")) token else "Bearer $token"
    } else null

    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val gamifId = _gamificationProfile.value.id?.toString() ?: profileId.toString()

    var completed = 0
    var starsEarned = 0
    val claimedIds = mutableSetOf<String>()

    val currentWorks = _works.value
    val readyToClaim = currentWorks.filter { it.status == WorkExecutionStatus.PENDING }

    for (work in readyToClaim) {
        if (bearerToken != null) {
            try {
                val resp = MeshNetworkClient.gamificationApi.updateWorkPoints(
                    bearerToken,
                    profileId,
                    "familymp",
                    "diary-mobile",
                    gamifId,
                    work.id
                )
                if (resp.isSuccessful) {
                    completed++
                    starsEarned += work.rewardStars
                    claimedIds.add(work.id)
                }
            } catch (_: Exception) {}
        } else {
            completed++
            starsEarned += work.rewardStars
            claimedIds.add(work.id)
        }
    }

    if (completed > 0) {
        val updatedWorks = currentWorks.map {
            if (it.id in claimedIds) it.copy(state = "WON", isPointsAvailable = false, isCompletedLegacy = true) else it
        }
        _works.value = updatedWorks
        sessionManager.cachedWorks = updatedWorks
        val currentCoins = _gamificationProfile.value.coinsCount
        val updatedProfile = _gamificationProfile.value.copy(
            coinsCount = currentCoins + starsEarned
        )
        _gamificationProfile.value = updatedProfile
        sessionManager.cachedGamificationProfile = updatedProfile
    }

    AutoCompleteResult(
        completedCount = completed,
        totalStarsEarned = starsEarned,
        message = if (completed > 0)
            "Успешно отправлено $completed заданий! Зачислено +$starsEarned звезд."
        else
            "Нет готовых к сдаче заданий. Сначала выполните доступные задания."
    )
}


fun MeshRepository.setInfiniteStars(enabled: Boolean) {
    sessionManager.infiniteStarsOverride = enabled
    val current = _gamificationProfile.value
    val restoredCoins = if (current.coinsCount == 999999999) {
        realCoinsCount ?: 0
    } else {
        realCoinsCount = current.coinsCount
        current.coinsCount
    }
    val updated = current.copy(
        coinsCount = restoredCoins,
        infiniteStarsOverride = enabled
    )
    _gamificationProfile.value = updated
    sessionManager.cachedGamificationProfile = updated
}

fun MeshRepository.unlockReward(id: String) {
    val reward = _rewards.value.find { it.id == id } ?: return
    val profile = _gamificationProfile.value
    if (profile.coinsCount >= reward.costStars || profile.infiniteStarsOverride) {
        val newSpent = profile.coinsSpent + reward.costStars
        if (!profile.infiniteStarsOverride) {
            _gamificationProfile.value = profile.copy(
                coinsCount = profile.coinsCount - reward.costStars,
                coinsSpent = newSpent
            )
        }
        _rewards.value = _rewards.value.map {
            if (it.id == id) it.copy(isUnlocked = true) else it
        }
    }
}

suspend fun MeshRepository.fetchSchoolClasses(): List<SchoolClassSearchItem> = withContext(Dispatchers.IO) {
    if (RegionRegistry.currentRegion.isGosuslugiProvider) return@withContext emptyList()
    val token = sessionManager.authToken ?: return@withContext emptyList()
    val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    var orgId = _studentProfile.value.globalSchoolId
    if (orgId <= 0L) {
        runCatching {
            val rawToken = token.removePrefix("Bearer ").trim()
            val profResp = MeshNetworkClient.familyWebApi.getProfile(
                token = rawToken,
                profileId = profileId,
                bearerToken = bearerToken
            )
            val child = profResp.body()?.children?.firstOrNull()
            orgId = child?.school?.globalSchoolId ?: child?.school?.id ?: 0L
            if (orgId > 0L) {
                _studentProfile.value = _studentProfile.value.copy(globalSchoolId = orgId)
            }
        }
    }
    if (orgId <= 0L) return@withContext emptyList()
    runCatching {
        val resp = MeshNetworkClient.gamificationApi.searchClasses(
            token = bearerToken,
            profileId = profileId,
            request = ClassesSearchRequestBody(filters = ClassesSearchFilters(organizationId = orgId))
        )
        if (resp.isSuccessful) {
            resp.body().orEmpty()
                .filter { it.uid.isNotBlank() }
                .sortedWith(compareBy<SchoolClassSearchItem>({ it.parallelId ?: 99 }, { it.letter ?: "" }, { it.displayName }))
        } else emptyList()
    }.getOrDefault(emptyList())
}

suspend fun MeshRepository.fetchClassStudents(classUid: String): List<ClassmateItem> = withContext(Dispatchers.IO) {
    if (classUid.isBlank() || RegionRegistry.currentRegion.isGosuslugiProvider) return@withContext emptyList()
    val token = sessionManager.authToken ?: return@withContext emptyList()
    val bearerToken = if (token.startsWith("Bearer ")) token else "Bearer $token"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val myGamifId = _gamificationProfile.value.gamificationId.orEmpty()
    runCatching {
        val resp = MeshNetworkClient.gamificationApi.getPersonsSearch(
            token = bearerToken,
            profileId = profileId,
            request = PersonsSearchFilterBody(filters = ClassUidFilter(classUid = classUid))
        )
        if (resp.isSuccessful) {
            resp.body().orEmpty().mapIndexed { idx, p ->
                val fullName = "${p.firstName} ${p.lastName}".trim()
                val isMe = myGamifId.isNotBlank() && p.gamificationId.equals(myGamifId, ignoreCase = true)
                ClassmateItem(
                    profileId = idx.toLong(),
                    gamificationId = p.gamificationId,
                    firstName = p.firstName,
                    lastName = p.lastName,
                    isBirthdayToday = p.isBirthdayToday,
                    isCurrentUser = isMe
                )
            }
        } else emptyList()
    }.getOrDefault(emptyList())
}

suspend fun MeshRepository.sendGift(
    rewardId: String,
    costStars: Int,
    gamificationId: String,
    comment: String,
    isAnonymous: Boolean
): Pair<Boolean, String> = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken
    if (rawToken.isNullOrBlank()) {
        return@withContext Pair(false, "Необходимо войти в аккаунт через mos.ru")
    }
    val cleanToken = if (rawToken.startsWith("Bearer ", ignoreCase = true)) {
        rawToken.substring(7).trim()
    } else {
        rawToken.trim()
    }
    val bearerToken = "Bearer $cleanToken"
    val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
    val senderGamifId = _gamificationProfile.value.id?.toString() ?: profileId.toString()

    val currentStars = _gamificationProfile.value.coinsCount
    if (currentStars < costStars) {
        val msg = if (_gamificationProfile.value.infiniteStarsOverride) {
            "В режиме бесконечных звезд отправка подарка на сервер недоступна без реальных звезд"
        } else {
            "Недостаточно звезд на балансе"
        }
        return@withContext Pair(false, msg)
    }

    if (rawToken.isNullOrBlank()) {
        if (!_gamificationProfile.value.infiniteStarsOverride) {
            val newBalance = (_gamificationProfile.value.coinsCount - costStars).coerceAtLeast(0)
            val newSpent = _gamificationProfile.value.coinsSpent + costStars
            _gamificationProfile.value = _gamificationProfile.value.copy(
                coinsCount = newBalance,
                coinsSpent = newSpent
            )
        }
        val targetReward = _rewards.value.find { it.id == rewardId }
        val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
        val localItem = ProfileRewardItem(
            id = System.currentTimeMillis(),
            name = targetReward?.title ?: "Подарок",
            comment = comment.ifBlank { null },
            sendingMode = if (isAnonymous) "PRIVATE" else "PUBLIC",
            imageUrl = targetReward?.iconName,
            animationUrl = targetReward?.animationUrl,
            purchasedAt = nowIso,
            from = PersonSearchItem(id = 1L, firstName = _studentProfile.value.firstName.ifBlank { "Я" }),
            to = PersonSearchItem(id = 2L, firstName = if (gamificationId == "SELF") "Себе" else gamificationId)
        )
        _profileRewards.value = listOf(localItem) + _profileRewards.value
        sessionManager.cachedProfileRewards = _profileRewards.value
        return@withContext Pair(true, "Подарок успешно подарен!")
    }

    try {
        val recipientId: Long
        val recipientName: String

        val isSelf = gamificationId.trim().uppercase() in listOf("SELF", "MY_SELF") ||
                     (_gamificationProfile.value.gamificationId != null && gamificationId.trim().equals(_gamificationProfile.value.gamificationId, ignoreCase = true))

        if (isSelf) {
            recipientId = _gamificationProfile.value.id ?: profileId
            recipientName = _studentProfile.value.firstName.ifBlank { "себя" }
        } else {
            val personResp = MeshNetworkClient.gamificationApi.getPersonByGamificationId(
                bearerToken, profileId, "familymp", "diary-mobile", gamificationId.trim().uppercase()
            )
            if (!personResp.isSuccessful || personResp.body() == null) {
                return@withContext Pair(false, "Ученик с ID $gamificationId не найден")
            }

            val recipient = personResp.body()!!
            if (!recipient.isReceiveRewardsAllowed) {
                return@withContext Pair(false, "Пользователь ограничил получение подарков в настройках")
            }
            recipientId = recipient.id
            recipientName = "${recipient.firstName} ${recipient.lastName}"
        }

        val sendResp = MeshNetworkClient.gamificationApi.sendRewardGift(
            bearerToken, profileId, "familymp", "diary-mobile",
            senderGamifId,
            rewardId,
            SendRewardGiftRequest(
                comment = comment,
                recipientProfileIds = listOf(recipientId),
                sendingMode = if (isAnonymous) "PRIVATE" else "PUBLIC"
            )
        )

        if (sendResp.isSuccessful) {
            val newBalance = (_gamificationProfile.value.coinsCount - costStars).coerceAtLeast(0)
            val newSpent = _gamificationProfile.value.coinsSpent + costStars
            realCoinsCount = newBalance
            val updated = _gamificationProfile.value.copy(
                coinsCount = newBalance,
                coinsSpent = newSpent
            )
            _gamificationProfile.value = updated
            sessionManager.cachedGamificationProfile = updated

            val targetReward = _rewards.value.find { it.id == rewardId }
            val nowIso = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", java.util.Locale.US).format(java.util.Date())
            val localItem = ProfileRewardItem(
                id = System.currentTimeMillis(),
                name = targetReward?.title ?: "Подарок",
                comment = comment.ifBlank { null },
                sendingMode = if (isAnonymous) "PRIVATE" else "PUBLIC",
                imageUrl = targetReward?.iconName,
                animationUrl = targetReward?.animationUrl,
                purchasedAt = nowIso,
                from = PersonSearchItem(id = _gamificationProfile.value.id ?: profileId, firstName = _studentProfile.value.firstName, lastName = _studentProfile.value.lastName),
                to = PersonSearchItem(id = recipientId, firstName = recipientName)
            )
            _profileRewards.value = listOf(localItem) + _profileRewards.value
            sessionManager.cachedProfileRewards = _profileRewards.value

            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    val refreshed = MeshNetworkClient.gamificationApi.getProfileRewards(
                        token = bearerToken,
                        profileId = profileId,
                        subsystem = "familymp",
                        clientType = "diary-mobile",
                        profileIdPath = senderGamifId,
                        request = ProfileRewardsRequestBody()
                    )
                    if (refreshed.isSuccessful && refreshed.body() != null) {
                        val items = refreshed.body()!!.items
                        if (items.isNotEmpty()) {
                            _profileRewards.value = items
                            sessionManager.cachedProfileRewards = items
                        }
                    }
                } catch (_: Exception) {}
            }

            return@withContext Pair(true, "Подарок успешно отправлен для $recipientName!")
        } else {
            return@withContext Pair(false, "Ошибка сервера при отправке подарка (${sendResp.code()})")
        }
    } catch (e: Exception) {
        return@withContext Pair(false, "Ошибка: ${e.localizedMessage ?: "не удалось отправить"}")
    }
}

internal fun MeshRepository.normalizeAvatarToJpeg(fileBytes: ByteArray): ByteArray? {
    val raw = android.graphics.BitmapFactory.decodeByteArray(fileBytes, 0, fileBytes.size)
        ?: return null
    val maxSide = 1024
    val w = raw.width
    val h = raw.height
    val scaled = if (w > maxSide || h > maxSide) {
        val scale = maxSide.toFloat() / maxOf(w, h).toFloat()
        android.graphics.Bitmap.createScaledBitmap(
            raw,
            (w * scale).toInt().coerceAtLeast(1),
            (h * scale).toInt().coerceAtLeast(1),
            true
        )
    } else {
        raw
    }
    val out = java.io.ByteArrayOutputStream()
    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
    if (scaled !== raw) scaled.recycle()
    raw.recycle()
    return out.toByteArray()
}

internal fun MeshRepository.extractAvatarApiError(code: Int, rawBody: String?): String {
    val text = rawBody?.trim().orEmpty()
    if (text.isNotBlank()) {
        val parsed = runCatching {
            val obj = org.json.JSONObject(text)
            obj.optString("message").takeIf { it.isNotBlank() }
                ?: obj.optString("error").takeIf { it.isNotBlank() }
                ?: obj.optString("detail").takeIf { it.isNotBlank() }
        }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed
        if (text.length <= 160 && !text.startsWith("<")) return text
    }
    return "Ошибка сервера МЭШ (HTTP $code)"
}

suspend fun MeshRepository.uploadAvatar(fileBytes: ByteArray, fileName: String): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
    val activeGuid = _studentProfile.value.contingentGuid
    val token = sessionManager.authToken
    if (token.isNullOrBlank() || activeGuid.isBlank()) {
        // Демо режим: создаем локальный data URL или псевдо-ссылку
        val updated = _studentProfile.value.copy(
            avatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400",
            avatarId = 777L
        )
        _studentProfile.value = updated
        sessionManager.cachedProfile = updated
        return@withContext true to null
    }

    val jpegBytes = normalizeAvatarToJpeg(fileBytes)
        ?: return@withContext false to "Не удалось прочитать изображение"

    val bearerToken = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
    val cleanToken = token.removePrefix("Bearer ").removePrefix("bearer ").trim()

    try {
        val reqBody = jpegBytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
        val jpegName = fileName.substringBeforeLast('.').ifBlank { "avatar" } + ".jpg"
        val part = MultipartBody.Part.createFormData("file", jpegName, reqBody)
        val isDefaultBody = "true".toRequestBody("text/plain".toMediaTypeOrNull())

        val resp = MeshNetworkClient.avatarApi.uploadAvatar(
            token = bearerToken,
            authToken = cleanToken,
            subsystem = "familymp",
            clientType = "diary-mobile",
            userUuid = activeGuid,
            file = part,
            isDefault = isDefaultBody
        )
        if (resp.isSuccessful && resp.body() != null) {
            val newAvatar = resp.body()!!
            if (!newAvatar.isDefault && newAvatar.id > 0L) {
                val patchResp = runCatching {
                    MeshNetworkClient.avatarApi.setDefaultAvatar(
                        token = bearerToken,
                        authToken = cleanToken,
                        subsystem = "familymp",
                        clientType = "diary-mobile",
                        userUuid = activeGuid,
                        avatarId = newAvatar.id,
                        isDefault = true
                    )
                }.getOrNull()
                if (patchResp != null && !patchResp.isSuccessful) {
                    val err = extractAvatarApiError(patchResp.code(), runCatching { patchResp.errorBody()?.string() }.getOrNull())
                    return@withContext false to err
                }
            }
            val updated = _studentProfile.value.copy(
                avatarUrl = newAvatar.url,
                avatarId = newAvatar.id
            )
            _studentProfile.value = updated
            sessionManager.cachedProfile = updated
            true to null
        } else {
            val err = extractAvatarApiError(resp.code(), runCatching { resp.errorBody()?.string() }.getOrNull())
            false to err
        }
    } catch (e: Exception) {
        false to (e.localizedMessage ?: "Ошибка сети при загрузке аватара")
    }
}

suspend fun MeshRepository.deleteAvatar(): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
    val activeGuid = _studentProfile.value.contingentGuid
    val currentAvatarId = _studentProfile.value.avatarId
    val token = sessionManager.authToken

    if (token.isNullOrBlank() || activeGuid.isBlank() || currentAvatarId == 0L) {
        // Демо режим
        val updated = _studentProfile.value.copy(
            avatarUrl = null,
            avatarId = 0L
        )
        _studentProfile.value = updated
        sessionManager.cachedProfile = updated
        return@withContext true to null
    }

    val bearerToken = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
    val cleanToken = token.removePrefix("Bearer ").removePrefix("bearer ").trim()

    try {
        val resp = MeshNetworkClient.avatarApi.deleteAvatar(
            token = bearerToken,
            authToken = cleanToken,
            subsystem = "familymp",
            clientType = "diary-mobile",
            userUuid = activeGuid,
            avatarId = currentAvatarId
        )
        if (resp.isSuccessful) {
            val updated = _studentProfile.value.copy(
                avatarUrl = null,
                avatarId = 0L
            )
            _studentProfile.value = updated
            sessionManager.cachedProfile = updated
            true to null
        } else {
            val err = extractAvatarApiError(resp.code(), runCatching { resp.errorBody()?.string() }.getOrNull())
            false to err
        }
    } catch (e: Exception) {
        false to (e.localizedMessage ?: "Ошибка сети при удалении аватара")
    }
}

suspend fun MeshRepository.fetchFeedRewards(
    targetProfileId: Long? = null,
    from: String? = null,
    to: String? = null
): List<ProfileRewardItem> = withContext(Dispatchers.IO) {
    val rawToken = sessionManager.authToken
    val bearerToken = if (!rawToken.isNullOrBlank() && !rawToken.startsWith("Bearer ")) "Bearer $rawToken" else rawToken.orEmpty()
    val profileIdLong = sessionManager.profileId.toLongOrNull() ?: 0L
    val gamifId = _gamificationProfile.value.id ?: profileIdLong
    val actualProfileId = (targetProfileId ?: gamifId).toString()

    if (bearerToken.isBlank()) return@withContext emptyList()

    try {
        val resp = MeshNetworkClient.gamificationApi.getProfileRewards(
            token = bearerToken,
            profileId = profileIdLong,
            subsystem = "familymp",
            clientType = "diary-mobile",
            profileIdPath = actualProfileId,
            from = from,
            to = to,
            request = ProfileRewardsRequestBody(
                pagination = RewardsPaginationDTO(pageNumber = 1, pageSize = 50),
                sorting = ProfileRewardsSortingDTO(orderBy = "purchasedAt", direction = "DESC")
            )
        )
        if (resp.isSuccessful && resp.body() != null) {
            return@withContext resp.body()!!.items
        }
    } catch (_: Exception) {}
    emptyList()
}

suspend fun MeshRepository.fetchMyPersonalRewards(): List<ProfileRewardItem> = withContext(Dispatchers.IO) {
    val received = fetchFeedRewards(from = "ALL", to = "ME")
    val sent = fetchFeedRewards(from = "ME", to = "OTHERS")
    val combined = (received + sent).distinctBy { it.profileRewardId.takeIf { id -> id > 0 } ?: it.id }
        .sortedByDescending { it.purchasedAt.orEmpty() }
    combined
}

