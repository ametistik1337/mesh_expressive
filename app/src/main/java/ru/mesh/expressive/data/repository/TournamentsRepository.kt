package ru.mesh.expressive.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.LeagueMembersRequest
import ru.mesh.expressive.data.model.TournamentParticipantUiItem
import ru.mesh.expressive.data.model.TournamentTaskUiItem
import ru.mesh.expressive.data.model.TournamentUiItem
import ru.mesh.expressive.data.model.TournamentsFiltersRequest
import ru.mesh.expressive.data.model.TournamentsPaginationRequest
import ru.mesh.expressive.data.model.TournamentsSearchRequest
import ru.mesh.expressive.data.model.toParticipantUiItems
import ru.mesh.expressive.data.model.toUiModel
import ru.mesh.expressive.data.remote.MeshNetworkClient
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.data.remote.TournamentsApi
import ru.mesh.expressive.data.remote.TournamentsNetworkProvider

data class TournamentDetailPayload(
    val tournament: TournamentUiItem,
    val participants: List<TournamentParticipantUiItem>
)

class TournamentsRepository(
    private val sessionManager: SessionManager,
    private val api: TournamentsApi = TournamentsNetworkProvider.api
) {
    private fun authContext(): Triple<String, Long, Long?>? {
        val rawToken = sessionManager.authToken?.takeIf { it.isNotBlank() } ?: return null
        val bearer = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        val profileId = sessionManager.profileId.toLongOrNull() ?: 0L
        if (profileId <= 0L) return null
        val cachedGamifId = sessionManager.cachedGamificationProfile?.id
        return Triple(bearer, profileId, cachedGamifId)
    }

    private suspend fun resolveGamificationProfileId(
        bearer: String,
        profileId: Long,
        cachedGamifId: Long?
    ): Long {
        if (cachedGamifId != null && cachedGamifId > 0L) return cachedGamifId
        val personId = sessionManager.cachedProfile?.personId ?: sessionManager.personId
        if (personId > 0L) {
            val resp = runCatching {
                MeshNetworkClient.gamificationApi.getGamificationProfile(
                    token = bearer,
                    profileId = profileId,
                    personId = personId.toString()
                )
            }.getOrNull()
            val fetchedId = resp?.body()?.id
            if (fetchedId != null && fetchedId > 0L) {
                resp.body()?.let { sessionManager.cachedGamificationProfile = it }
                return fetchedId
            }
        }
        return profileId
    }

    suspend fun loadTournaments(
        classLevelId: Int,
        isFemale: Boolean
    ): Result<List<TournamentUiItem>> = withContext(Dispatchers.IO) {
        val (bearer, profileId, cachedGamifId) = authContext()
            ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
        try {
            val gamifId = resolveGamificationProfileId(bearer, profileId, cachedGamifId)
            val parallelIds = classLevelId.takeIf { it > 0 }?.let { listOf(it) }
            val resp = api.searchTournaments(
                token = bearer,
                profileId = profileId,
                gamificationProfileId = gamifId.toString(),
                request = TournamentsSearchRequest(
                    pagination = TournamentsPaginationRequest(pageNumber = 1, pageSize = 50),
                    filters = TournamentsFiltersRequest(
                        workTypeIds = listOf(TournamentsFiltersRequest.WORK_TYPE_TOURNAMENTS),
                        parallelIds = parallelIds
                    )
                )
            )
            if (!resp.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException("Не удалось загрузить турниры (HTTP ${resp.code()})")
                )
            }
            val items = resp.body()?.resolvedItems.orEmpty().map { dto ->
                dto.toUiModel(currentUserPlace = null, isFemale = isFemale)
            }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loadTournamentDetail(
        workId: String,
        isFemale: Boolean
    ): Result<TournamentDetailPayload> = withContext(Dispatchers.IO) {
        val (bearer, profileId, cachedGamifId) = authContext()
            ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
        try {
            val gamifId = resolveGamificationProfileId(bearer, profileId, cachedGamifId)
            val detailResp = api.getTournamentDetails(
                token = bearer,
                profileId = profileId,
                gamificationProfileId = gamifId.toString(),
                workId = workId
            )
            if (!detailResp.isSuccessful) {
                return@withContext Result.failure(
                    IllegalStateException("Не удалось загрузить турнир (HTTP ${detailResp.code()})")
                )
            }
            val dto = detailResp.body()
                ?: return@withContext Result.failure(IllegalStateException("Пустой ответ сервера"))

            val preliminary = dto.toUiModel(currentUserPlace = null, isFemale = isFemale)
            val participants = if (preliminary.hasStarted && preliminary.hasSignedUp) {
                val membersResp = runCatching {
                    api.getTournamentParticipants(
                        token = bearer,
                        profileId = profileId,
                        gamificationProfileId = gamifId.toString(),
                        workId = workId,
                        request = LeagueMembersRequest()
                    )
                }.getOrNull()
                if (membersResp?.isSuccessful == true) {
                    membersResp.body()?.resolvedMembers.orEmpty().toParticipantUiItems(gamifId)
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }

            val myPlace = participants.firstOrNull { it.isCurrentUser }?.place
            val mappedTournament = dto.toUiModel(currentUserPlace = myPlace, isFemale = isFemale)
            Result.success(TournamentDetailPayload(mappedTournament, participants))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signUpTournament(workId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val (bearer, profileId, cachedGamifId) = authContext()
            ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
        try {
            val gamifId = resolveGamificationProfileId(bearer, profileId, cachedGamifId)
            val resp = api.signUpTournament(
                token = bearer,
                profileId = profileId,
                gamificationProfileId = gamifId.toString(),
                workId = workId
            )
            if (resp.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Не удалось принять участие в турнире (HTTP ${resp.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun claimTournamentPoints(workId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val (bearer, profileId, cachedGamifId) = authContext()
            ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
        try {
            val gamifId = resolveGamificationProfileId(bearer, profileId, cachedGamifId)
            val resp = api.claimTournamentPoints(
                token = bearer,
                profileId = profileId,
                gamificationProfileId = gamifId.toString(),
                workId = workId
            )
            if (resp.isSuccessful) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Не удалось начислить звёзды (HTTP ${resp.code()})"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun launchTournamentTask(
        task: TournamentTaskUiItem,
        tournamentId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val materialId = task.materialId
            ?: return@withContext Result.failure(IllegalStateException("У задания отсутствует materialId"))
        val (bearer, _, _) = authContext()
            ?: return@withContext Result.failure(IllegalStateException("Требуется авторизация"))
        try {
            val region = RegionRegistry.currentRegion
            val baseSchoolUrl = region.apiSchoolUrl.trimEnd('/')
            val launchUrl = "$baseSchoolUrl/${region.ejApiPrefix}/partners/v1/homeworks/launch"
            val profileId = sessionManager.profileId
            val resp = MeshNetworkClient.partnerLaunchApi.launchPartnerHomework(
                url = launchUrl,
                token = bearer,
                profileId = profileId,
                subsystem = region.mesSubsystem,
                clientType = "diary-mobile",
                materialId = materialId,
                workId = task.workId ?: tournamentId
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
                        val json = JSONObject(rawBody)
                        json.optString("url").ifBlank { json.optString("link") }
                    }.getOrNull()
                } else null
                val resolvedBodyUrl = resolveLaunchUrlCandidate(jsonUrl ?: rawBody, baseSchoolUrl)
                if (!resolvedBodyUrl.isNullOrBlank()) {
                    return@withContext Result.success(resolvedBodyUrl)
                }
            }
            Result.failure(IllegalStateException("Не удалось открыть задание (HTTP $code)"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveLaunchUrlCandidate(candidate: String?, baseSchoolUrl: String): String? {
        val cleaned = candidate?.trim()?.removeSurrounding("\"")?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return when {
            cleaned.startsWith("http://", ignoreCase = true) ||
                cleaned.startsWith("https://", ignoreCase = true) -> cleaned
            cleaned.startsWith("//") -> "https:$cleaned"
            cleaned.startsWith("/") -> "$baseSchoolUrl$cleaned"
            else -> null
        }
    }
}
