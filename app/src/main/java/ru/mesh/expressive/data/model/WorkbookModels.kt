package ru.mesh.expressive.data.model

import com.google.gson.annotations.SerializedName
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class WorkbookWorkType(val apiValue: String, val displayTitle: String) {
    INDEPENDENT_WORK("INDEPENDENT_WORK", "Проверочная работа"),
    CONTROL_WORK("CONTROL_WORK", "Контрольная работа");

    companion object {
        fun fromRaw(raw: String?): WorkbookWorkType {
            return when (raw?.trim()?.uppercase()) {
                "CONTROL_WORK" -> CONTROL_WORK
                else -> INDEPENDENT_WORK
            }
        }
    }
}

data class WorkbookSubjectDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = ""
)

data class WorkbookPeriodDto(
    @SerializedName("id") val id: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("startDate") val startDate: String = "",
    @SerializedName("endDate") val endDate: String = ""
)

data class WorkbookMarkValueDto(
    @SerializedName("gradeOrigin") val gradeOrigin: String = "",
    @SerializedName("criterionName") val criterionName: String? = null
)

data class WorkbookMarkDto(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("gradeSystemType") val gradeSystemType: String = "",
    @SerializedName("isPoint") val isPoint: Boolean = false,
    @SerializedName("pointDate") val pointDate: String? = null,
    @SerializedName("values") val values: List<WorkbookMarkValueDto>? = null
)

data class WorkbookLatestWorkDto(
    @SerializedName("studentWorkId") val studentWorkId: Long = 0L,
    @SerializedName("lessonScheduleItemId") val lessonScheduleItemId: Long = 0L,
    @SerializedName("lessonDate") val lessonDate: String = "",
    @SerializedName("subject") val subject: WorkbookSubjectDto? = null,
    @SerializedName("workType") val workType: String? = null,
    @SerializedName("marks") val marks: List<WorkbookMarkDto>? = null
)

data class WorkbookSubjectWorkDto(
    @SerializedName("studentWorkId") val studentWorkId: Long = 0L,
    @SerializedName("lessonScheduleItemId") val lessonScheduleItemId: Long = 0L,
    @SerializedName("lessonDate") val lessonDate: String = "",
    @SerializedName("lessonTopic") val lessonTopic: String? = null,
    @SerializedName("workType") val workType: String? = null,
    @SerializedName("marks") val marks: List<WorkbookMarkDto>? = null
)

data class WorkbookFileDto(
    @SerializedName("fileUuid") val fileUuid: String = "",
    @SerializedName("fileName") val fileName: String = "",
    @SerializedName("size") val size: Long = 0L,
    @SerializedName("extension") val extension: String = "",
    @SerializedName("orderNumber") val orderNumber: Int = 0,
    @SerializedName("fileLink") val fileLink: String = "",
    @SerializedName("createdAt") val createdAt: String = "",
    @SerializedName("isArchived") val isArchived: Boolean = false
)

data class WorkbookWorkDetailDto(
    @SerializedName("studentWorkId") val studentWorkId: Long = 0L,
    @SerializedName("lessonScheduleItemId") val lessonScheduleItemId: Long = 0L,
    @SerializedName("lessonDate") val lessonDate: String = "",
    @SerializedName("lessonTopic") val lessonTopic: String? = null,
    @SerializedName("subjectName") val subjectName: String = "",
    @SerializedName("workType") val workType: String? = null,
    @SerializedName("marks") val marks: List<WorkbookMarkDto>? = null,
    @SerializedName("workFiles") val workFiles: List<WorkbookFileDto>? = null,
    @SerializedName("taskFiles") val taskFiles: List<WorkbookFileDto>? = null
)

data class WorkbookMarkValueItem(
    val gradeOrigin: String,
    val criterionName: String? = null
)

data class WorkbookMarkItem(
    val id: Long,
    val gradeSystemType: String,
    val isPoint: Boolean,
    val pointDate: String? = null,
    val values: List<WorkbookMarkValueItem> = emptyList()
)

data class WorkbookLatestWorkItem(
    val studentWorkId: Long,
    val lessonScheduleItemId: Long,
    val lessonDate: String,
    val subjectId: Long,
    val subjectName: String,
    val workType: WorkbookWorkType,
    val marks: List<WorkbookMarkItem> = emptyList()
)

data class WorkbookSubjectItem(
    val id: Long,
    val name: String
)

data class WorkbookPeriodItem(
    val id: String,
    val name: String,
    val startDate: String,
    val endDate: String
)

data class WorkbookSubjectWorkItem(
    val studentWorkId: Long,
    val lessonScheduleItemId: Long,
    val lessonDate: String,
    val lessonTopic: String? = null,
    val workType: WorkbookWorkType,
    val marks: List<WorkbookMarkItem> = emptyList()
)

data class WorkbookFileItem(
    val fileUuid: String,
    val fileName: String,
    val size: Long,
    val extension: String,
    val orderNumber: Int,
    val fileLink: String,
    val createdAt: String,
    val isArchived: Boolean
) {
    val isImage: Boolean
        get() = extension.lowercase() in WorkbookTimeUtils.IMAGE_EXTENSIONS ||
            fileName.substringAfterLast('.', "").lowercase() in WorkbookTimeUtils.IMAGE_EXTENSIONS
}

enum class WorkbookTimerStatus {
    IN_PROGRESS,
    GRACE_PERIOD,
    EXPIRED
}

data class WorkbookActiveLessonItem(
    val lessonScheduleItemId: Long,
    val subjectName: String,
    val date: String,
    val startTime: String,
    val endTime: String,
    val beginMs: Long,
    val endMs: Long,
    val deadlineMs: Long,
    val room: String = "",
    val teacherName: String = "",
    val studentWorkId: Long? = null,
    val variant: Int? = null,
    val files: List<StudentWorkAttachmentInfo> = emptyList()
) {
    val removableFilesCount: Int get() = files.count { it.isRemovable }

    fun timerStatus(nowMs: Long): WorkbookTimerStatus = when {
        nowMs >= deadlineMs -> WorkbookTimerStatus.EXPIRED
        nowMs >= endMs -> WorkbookTimerStatus.GRACE_PERIOD
        else -> WorkbookTimerStatus.IN_PROGRESS
    }

    fun remainingMs(nowMs: Long): Long = (deadlineMs - nowMs).coerceAtLeast(0L)

    fun remainingProgress(nowMs: Long): Float {
        val total = (deadlineMs - beginMs).coerceAtLeast(1L)
        return ((deadlineMs - nowMs).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

data class WorkbookWorkDetail(
    val studentWorkId: Long,
    val lessonScheduleItemId: Long,
    val lessonDate: String,
    val lessonTopic: String? = null,
    val subjectName: String,
    val workType: WorkbookWorkType,
    val isArchived: Boolean,
    val marks: List<WorkbookMarkItem> = emptyList(),
    val workFiles: List<WorkbookFileItem> = emptyList(),
    val taskFiles: List<WorkbookFileItem> = emptyList()
)

data class WorkbookUiState(
    val isLoading: Boolean = false,
    val isLoadingActiveLessons: Boolean = false,
    val isLoadingWorks: Boolean = false,
    val isLoadingDetail: Boolean = false,
    val isUnsupportedRegion: Boolean = false,
    val error: String? = null,
    val uploadError: String? = null,
    val uploadingLessonId: Long? = null,
    val activeLessons: List<WorkbookActiveLessonItem> = emptyList(),
    val periods: List<WorkbookPeriodItem> = emptyList(),
    val subjects: List<WorkbookSubjectItem> = emptyList(),
    val latestWorks: List<WorkbookLatestWorkItem> = emptyList(),
    val subjectWorks: List<WorkbookSubjectWorkItem> = emptyList(),
    val selectedWorkDetail: WorkbookWorkDetail? = null,
    val isWorkNotFound: Boolean = false
)

object WorkbookTimeUtils {
    const val ACTIVE_EDIT_AFTER_LESSON_END_MS: Long = 5L * 60L * 1000L
    const val MAX_IMAGES_AMOUNT: Int = 10
    const val MAX_FILE_SIZE_BYTES: Long = 5L * 1024L * 1024L
    const val VARIANTS_COUNT: Int = 10
    const val MAX_VARIANT_NUMBER: Int = 99
    val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif")

    fun parseScheduleLessonId(rawId: String): Long? {
        val cleaned = rawId.trim()
        cleaned.toLongOrNull()?.let { return it }
        if (cleaned.startsWith("ev_")) {
            return cleaned.removePrefix("ev_").substringBefore("_").toLongOrNull()
        }
        return null
    }

    fun resolveLessonWindowMs(
        lesson: LessonScheduleItem,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long, Long>? {
        val utcBegin = lesson.beginUtcMs
        val utcEnd = lesson.endUtcMs
        if (utcBegin != null && utcEnd != null && utcBegin > 0L && utcEnd > utcBegin) {
            return utcBegin to utcEnd
        }
        if (lesson.date.isBlank() || lesson.startTime.isBlank() || lesson.endTime.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                this.timeZone = timeZone
            }
            val start = sdf.parse("${lesson.date.take(10)} ${lesson.startTime.take(5)}")?.time ?: return null
            val end = sdf.parse("${lesson.date.take(10)} ${lesson.endTime.take(5)}")?.time ?: return null
            if (end <= start) return null
            start to end
        } catch (_: Exception) {
            null
        }
    }

    fun selectActiveLessons(
        lessons: List<LessonScheduleItem>,
        nowMs: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<WorkbookActiveLessonItem> {
        return lessons.mapNotNull { lesson ->
            if (lesson.isCanceled || lesson.isExtraActivity) return@mapNotNull null
            val lessonId = parseScheduleLessonId(lesson.id) ?: return@mapNotNull null
            val (beginMs, endMs) = resolveLessonWindowMs(lesson, timeZone) ?: return@mapNotNull null
            val deadlineMs = endMs + ACTIVE_EDIT_AFTER_LESSON_END_MS
            if (nowMs < beginMs || nowMs >= deadlineMs) return@mapNotNull null

            val sw = lesson.studentWork
            WorkbookActiveLessonItem(
                lessonScheduleItemId = lessonId,
                subjectName = lesson.subject,
                date = lesson.date,
                startTime = lesson.startTime,
                endTime = lesson.endTime,
                beginMs = beginMs,
                endMs = endMs,
                deadlineMs = deadlineMs,
                room = lesson.room,
                teacherName = lesson.teacherName,
                studentWorkId = sw?.studentWorkId,
                variant = sw?.variant,
                files = sw?.files.orEmpty()
            )
        }.sortedWith(
            compareBy<WorkbookActiveLessonItem> { it.timerStatus(nowMs) != WorkbookTimerStatus.IN_PROGRESS }
                .thenByDescending { it.endMs }
        )
    }

    fun formatRemainingTimer(remainingMs: Long): String {
        val totalSec = (remainingMs.coerceAtLeast(0L) + 999L) / 1000L
        val hours = totalSec / 3600L
        val minutes = (totalSec % 3600L) / 60L
        val seconds = totalSec % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}

object WorkbookDataMapper {

    fun mapMarks(dtos: List<WorkbookMarkDto>?): List<WorkbookMarkItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos.map { dto ->
            WorkbookMarkItem(
                id = dto.id,
                gradeSystemType = dto.gradeSystemType,
                isPoint = dto.isPoint,
                pointDate = dto.pointDate?.takeIf { it.isNotBlank() },
                values = dto.values.orEmpty()
                    .filter { it.gradeOrigin.isNotBlank() }
                    .map { WorkbookMarkValueItem(it.gradeOrigin, it.criterionName?.takeIf { c -> c.isNotBlank() }) }
            )
        }
    }

    fun mapLatestWorks(dtos: List<WorkbookLatestWorkDto>?): List<WorkbookLatestWorkItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos.mapNotNull { dto ->
            val subjectDto = dto.subject ?: return@mapNotNull null
            WorkbookLatestWorkItem(
                studentWorkId = dto.studentWorkId,
                lessonScheduleItemId = dto.lessonScheduleItemId,
                lessonDate = dto.lessonDate,
                subjectId = subjectDto.id,
                subjectName = subjectDto.name.trim(),
                workType = WorkbookWorkType.fromRaw(dto.workType),
                marks = mapMarks(dto.marks)
            )
        }.sortedByDescending { it.lessonDate }
    }

    fun mapSubjects(dtos: List<WorkbookSubjectDto>?): List<WorkbookSubjectItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos
            .filter { it.id > 0L && it.name.isNotBlank() }
            .map { WorkbookSubjectItem(id = it.id, name = it.name.trim()) }
    }

    fun mapPeriods(dtos: List<WorkbookPeriodDto>?): List<WorkbookPeriodItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos
            .filter { it.id.isNotBlank() }
            .map {
                WorkbookPeriodItem(
                    id = it.id,
                    name = it.name.trim(),
                    startDate = it.startDate,
                    endDate = it.endDate
                )
            }
    }

    fun mapSubjectWorks(dtos: List<WorkbookSubjectWorkDto>?): List<WorkbookSubjectWorkItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos.map { dto ->
            WorkbookSubjectWorkItem(
                studentWorkId = dto.studentWorkId,
                lessonScheduleItemId = dto.lessonScheduleItemId,
                lessonDate = dto.lessonDate,
                lessonTopic = dto.lessonTopic?.trim()?.takeIf { it.isNotEmpty() },
                workType = WorkbookWorkType.fromRaw(dto.workType),
                marks = mapMarks(dto.marks)
            )
        }.sortedByDescending { it.lessonDate }
    }

    private fun mapFiles(dtos: List<WorkbookFileDto>?): List<WorkbookFileItem> {
        if (dtos.isNullOrEmpty()) return emptyList()
        return dtos
            .sortedBy { it.orderNumber }
            .map {
                WorkbookFileItem(
                    fileUuid = it.fileUuid,
                    fileName = it.fileName,
                    size = it.size,
                    extension = it.extension,
                    orderNumber = it.orderNumber,
                    fileLink = it.fileLink,
                    createdAt = it.createdAt,
                    isArchived = it.isArchived
                )
            }
    }

    fun mapWorkDetail(dto: WorkbookWorkDetailDto): WorkbookWorkDetail {
        val rawTaskFiles = dto.taskFiles.orEmpty()
        val rawWorkFiles = dto.workFiles.orEmpty()
        val isArchived = rawTaskFiles.any { it.isArchived } || rawWorkFiles.any { it.isArchived }

        return WorkbookWorkDetail(
            studentWorkId = dto.studentWorkId,
            lessonScheduleItemId = dto.lessonScheduleItemId,
            lessonDate = dto.lessonDate,
            lessonTopic = dto.lessonTopic?.trim()?.takeIf { it.isNotEmpty() },
            subjectName = dto.subjectName.trim(),
            workType = WorkbookWorkType.fromRaw(dto.workType),
            isArchived = isArchived,
            marks = mapMarks(dto.marks),
            workFiles = if (isArchived) emptyList() else mapFiles(rawWorkFiles),
            taskFiles = if (isArchived) emptyList() else mapFiles(rawTaskFiles)
        )
    }
}
