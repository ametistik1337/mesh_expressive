package ru.mesh.expressive.data.model

import com.google.gson.annotations.SerializedName
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TournamentsPaginationRequest(
    @SerializedName("pageNumber")
    val pageNumber: Int = 1,
    @SerializedName("pageSize")
    val pageSize: Int = 20
)

data class TournamentsSortingRequest(
    @SerializedName("orderBy")
    val orderBy: String = "publishedAt",
    @SerializedName("direction")
    val direction: String = "Desc"
)

data class TournamentsFiltersRequest(
    @SerializedName("workTypeIds")
    val workTypeIds: List<Int> = listOf(WORK_TYPE_TOURNAMENTS),
    @SerializedName("parallelIds")
    val parallelIds: List<Int>? = null
) {
    companion object {
        const val WORK_TYPE_TOURNAMENTS = 3
    }
}

data class TournamentsSearchRequest(
    @SerializedName("pagination")
    val pagination: TournamentsPaginationRequest = TournamentsPaginationRequest(),
    @SerializedName("sorting")
    val sorting: TournamentsSortingRequest = TournamentsSortingRequest(),
    @SerializedName("filters")
    val filters: TournamentsFiltersRequest = TournamentsFiltersRequest()
)

data class TournamentsSearchResponse(
    @SerializedName("content")
    val content: List<TournamentDto>? = null,
    @SerializedName("items")
    val items: List<TournamentDto>? = null,
    @SerializedName("totalItems")
    val totalItems: Int = 0,
    @SerializedName("pageNumber")
    val pageNumber: Int = 1,
    @SerializedName("pageSize")
    val pageSize: Int = 20
) {
    val resolvedItems: List<TournamentDto>
        get() = content ?: items ?: emptyList()
}

data class TournamentSubjectDto(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("name")
    val name: String? = null
)

data class TournamentMaterialDto(
    @SerializedName("id")
    val id: String? = null,
    @SerializedName("workId")
    val workId: String? = null,
    @SerializedName("externalId")
    val externalId: String? = null,
    @SerializedName("name", alternate = ["title"])
    val name: String? = null,
    @SerializedName("subsequence")
    val subsequence: Int? = null,
    @SerializedName("executionResult")
    val executionResult: String? = null,
    @SerializedName("imageUrl")
    val imageUrl: String? = null
)

data class TournamentDto(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("name", alternate = ["title"])
    val name: String = "",
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("imageUrl")
    val imageUrl: String? = null,
    @SerializedName("points")
    val points: Int? = null,
    @SerializedName("pointsForSecond")
    val pointsForSecond: Int? = null,
    @SerializedName("pointsForThird")
    val pointsForThird: Int? = null,
    @SerializedName("executionStatus")
    val executionStatus: String? = null,
    @SerializedName("executionResult")
    val executionResult: String? = null,
    @SerializedName("executionScore")
    val executionScore: Int? = null,
    @SerializedName("executionStartedAt")
    val executionStartedAt: String? = null,
    @SerializedName("executionEndedAt")
    val executionEndedAt: String? = null,
    @SerializedName("isPointsAvailable")
    val isPointsAvailable: Boolean? = null,
    @SerializedName("state")
    val state: String? = null,
    @SerializedName("subjects")
    val subjects: List<TournamentSubjectDto>? = null,
    @SerializedName("materials")
    val materials: List<TournamentMaterialDto>? = null
)

data class LeagueMembersRequest(
    @SerializedName("pagination")
    val pagination: TournamentsPaginationRequest = TournamentsPaginationRequest(pageNumber = 1, pageSize = 100)
)

data class LeagueMemberDto(
    @SerializedName("profileId")
    val profileId: Long = 0L,
    @SerializedName("firstName")
    val firstName: String? = null,
    @SerializedName("lastName")
    val lastName: String? = null,
    @SerializedName("rating")
    val rating: Int? = null,
    @SerializedName("executionScore")
    val executionScore: Int? = null
)

data class LeagueMembersResponse(
    @SerializedName("content")
    val content: List<LeagueMemberDto>? = null,
    @SerializedName("items")
    val items: List<LeagueMemberDto>? = null
) {
    val resolvedMembers: List<LeagueMemberDto>
        get() = content ?: items ?: emptyList()
}

enum class TournamentTaskStatus {
    PENDING,
    COMPLETED,
    INCOMPLETE
}

data class TournamentTaskUiItem(
    val id: String,
    val title: String,
    val description: String,
    val materialId: String?,
    val workId: String?,
    val status: TournamentTaskStatus,
    val subsequence: Int
)

data class TournamentParticipantUiItem(
    val profileId: Long,
    val name: String,
    val initials: String,
    val place: Int,
    val score: Int,
    val scoreText: String,
    val isCurrentUser: Boolean
)

data class TournamentUiItem(
    val id: String,
    val name: String,
    val description: String,
    val imageUrl: String?,
    val statusLabel: String,
    val executionStatus: String,
    val executionResult: String,
    val datesText: String,
    val subjectsText: String,
    val tasksQuantityText: String,
    val pointsForFirstPlace: Int,
    val pointsForSecondPlace: Int,
    val pointsForThirdPlace: Int,
    val receivedPoints: Int,
    val score: Int,
    val place: Int,
    val isPrizePlace: Boolean,
    val hasStarted: Boolean,
    val hasEndedByDate: Boolean,
    val hasEndedByStatus: Boolean,
    val hasSignedUp: Boolean,
    val hasSuccessByResult: Boolean,
    val canClaimCoins: Boolean,
    val buttonText: String,
    val rewardBannerTitle: String,
    val rewardBannerText: String,
    val ratingTitle: String,
    val ratingDescription: String,
    val tasks: List<TournamentTaskUiItem>
) {
    val isCompleted: Boolean
        get() = hasEndedByStatus || hasEndedByDate
}

fun TournamentDto.toUiModel(
    currentUserPlace: Int? = null,
    isFemale: Boolean = false
): TournamentUiItem {
    val statusCode = executionStatus ?: "NEW"
    val resultCode = executionResult ?: "FAILED"
    val effectivePlace = currentUserPlace ?: -1

    val points1 = points ?: 0
    val points2 = pointsForSecond ?: 0
    val points3 = pointsForThird ?: 0

    val pointsForPlace = when (effectivePlace) {
        1 -> points1
        2 -> points2
        3 -> points3
        else -> 0
    }

    val canClaim = isPointsAvailable == true
    val buttonText = if (canClaim && pointsForPlace > 0) {
        "Получить $pointsForPlace"
    } else if (canClaim) {
        "Получить награду"
    } else {
        "Принять участие"
    }

    val (rewardTitle, rewardText) = when {
        statusCode == "COMPLETED" && resultCode == "SUCCESS" -> {
            "Твоя награда" to "$pointsForPlace ${pluralizeStars(pointsForPlace)}"
        }
        statusCode == "COMPLETED" -> {
            "Можно было получить" to "от $points3 ${pluralizeStars(points3)}"
        }
        else -> {
            "Лидеры рейтинга получат" to "от $points3 ${pluralizeStars(points3)}"
        }
    }

    val suffix = if (isFemale) "а" else ""
    val (ratingTitle, ratingDesc) = if (resultCode == "SUCCESS") {
        "Поздравляем!" to "Ты занял$suffix призовое место"
    } else {
        "Турнир завершен!" to "Ты принял$suffix участие в турнире"
    }

    val statusLabel = when (statusCode) {
        "COMPLETED" -> "Завершен"
        "READY" -> "Участвую"
        "NEW" -> "Новый"
        else -> statusCode
    }

    val subjectsText = subjects
        ?.mapNotNull { it.name?.takeIf { n -> n.isNotBlank() } }
        ?.joinToString(", ")
        .orEmpty()

    val mappedTasks = materials.orEmpty()
        .sortedBy { it.subsequence ?: 0 }
        .mapIndexed { index, mat ->
            val seq = mat.subsequence ?: (index + 1)
            val taskStatus = when (mat.executionResult) {
                "SUCCESS" -> TournamentTaskStatus.COMPLETED
                "FAILED" -> TournamentTaskStatus.INCOMPLETE
                else -> TournamentTaskStatus.PENDING
            }
            TournamentTaskUiItem(
                id = mat.id ?: index.toString(),
                title = "Задание $seq",
                description = mat.name.orEmpty(),
                materialId = mat.externalId?.takeIf { it.isNotBlank() },
                workId = mat.workId ?: id,
                status = taskStatus,
                subsequence = seq
            )
        }

    val taskCount = mappedTasks.size
    val tasksQtyText = if (taskCount > 0) {
        "$taskCount ${pluralizeRussian(taskCount, "задание", "задания", "заданий")}"
    } else {
        ""
    }

    return TournamentUiItem(
        id = id,
        name = name,
        description = description.orEmpty(),
        imageUrl = imageUrl,
        statusLabel = statusLabel,
        executionStatus = statusCode,
        executionResult = resultCode,
        datesText = formatDateRangeRu(executionStartedAt, executionEndedAt),
        subjectsText = subjectsText,
        tasksQuantityText = tasksQtyText,
        pointsForFirstPlace = points1,
        pointsForSecondPlace = points2,
        pointsForThirdPlace = points3,
        receivedPoints = pointsForPlace,
        score = executionScore ?: 0,
        place = if (effectivePlace > 0) effectivePlace else 0,
        isPrizePlace = effectivePlace in 1..3,
        hasStarted = isDateInPast(executionStartedAt),
        hasEndedByDate = isDateInPast(executionEndedAt),
        hasEndedByStatus = statusCode == "COMPLETED",
        hasSignedUp = statusCode != "NEW",
        hasSuccessByResult = resultCode == "SUCCESS",
        canClaimCoins = canClaim,
        buttonText = buttonText,
        rewardBannerTitle = rewardTitle,
        rewardBannerText = rewardText,
        ratingTitle = ratingTitle,
        ratingDescription = ratingDesc,
        tasks = mappedTasks
    )
}

fun List<LeagueMemberDto>.toParticipantUiItems(currentGamificationProfileId: Long?): List<TournamentParticipantUiItem> {
    return map { member ->
        val first = member.firstName.orEmpty().trim()
        val last = member.lastName.orEmpty().trim()
        val displayName = when {
            first.isNotEmpty() && last.isNotEmpty() -> "$first ${last.first()}."
            last.isNotEmpty() -> "${last.first()}."
            else -> first
        }.ifBlank { "Участник" }

        val initials = buildString {
            if (first.isNotEmpty()) append(first.first().uppercaseChar())
            if (last.isNotEmpty()) append(last.first().uppercaseChar())
        }.ifBlank { "?" }

        val score = member.executionScore ?: 0
        val place = member.rating ?: 0
        TournamentParticipantUiItem(
            profileId = member.profileId,
            name = displayName,
            initials = initials,
            place = place,
            score = score,
            scoreText = "$score ${pluralizeRussian(score, "балл", "балла", "баллов")}",
            isCurrentUser = currentGamificationProfileId != null && member.profileId == currentGamificationProfileId
        )
    }
}

private fun pluralizeStars(count: Int): String =
    pluralizeRussian(count, "звезда", "звезды", "звёзд")

private fun pluralizeRussian(count: Int, one: String, few: String, many: String): String {
    val mod100 = kotlin.math.abs(count) % 100
    val mod10 = mod100 % 10
    return when {
        mod100 in 11..19 -> many
        mod10 == 1 -> one
        mod10 in 2..4 -> few
        else -> many
    }
}

private fun parseIsoLocalDate(raw: String?): LocalDateTime? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        OffsetDateTime.parse(raw).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
    }.recoverCatching {
        Instant.parse(raw).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }.recoverCatching {
        LocalDateTime.parse(raw)
    }.recoverCatching {
        LocalDate.parse(raw.take(10)).atStartOfDay()
    }.getOrNull()
}

private fun isDateInPast(raw: String?): Boolean {
    val dt = parseIsoLocalDate(raw) ?: return false
    return dt.isBefore(LocalDateTime.now())
}

private fun formatDateRangeRu(startRaw: String?, endRaw: String?): String {
    val start = parseIsoLocalDate(startRaw)
    val end = parseIsoLocalDate(endRaw)
    if (start == null && end == null) return ""
    val ruLocale = Locale("ru")
    val monthFmt = DateTimeFormatter.ofPattern("d MMMM", ruLocale)
    val dayFmt = DateTimeFormatter.ofPattern("d", ruLocale)
    return when {
        start != null && end != null -> {
            if (start.month == end.month && start.year == end.year) {
                "${start.format(dayFmt)} - ${end.format(monthFmt)}"
            } else {
                "${start.format(monthFmt)} - ${end.format(monthFmt)}"
            }
        }
        start != null -> "с ${start.format(monthFmt)}"
        end != null -> "до ${end.format(monthFmt)}"
        else -> ""
    }
}
