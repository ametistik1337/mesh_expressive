package ru.mesh.expressive.data.model

import com.google.gson.annotations.SerializedName
import ru.mesh.expressive.data.remote.RewardsPaginationDTO

/**
 * Профиль учащегося
 */
data class StudentProfile(
    val id: String = "",
    val profileId: Long = 0L,
    val personId: Long = 0L,
    val contingentGuid: String = "",
    val classUid: String = "",
    val classUnitId: Long = 0L,
    val classLevelId: Int = 0,
    val schoolId: Long = 0L,
    val globalSchoolId: Long = 0L,
    val firstName: String = "",
    val lastName: String = "",
    val middleName: String = "",
    val className: String = "",
    val schoolName: String = "",
    val gpa: Double = 0.0,
    val avatarUrl: String? = null,
    val avatarId: Long = 0L,
    val gradeBookNumber: String = "",
    val gradeBookDate: String = "",
    val professionSpecialtyName: String = "",
    val professionSpecialtyCode: String = ""
)

/**
 * Краткие данные ребёнка для переключения профилей в родительском аккаунте
 */
data class ChildProfileSummary(
    val id: String,
    val firstName: String = "",
    val lastName: String = "",
    val middleName: String = "",
    val className: String = "",
    val schoolName: String = ""
) {
    val fullName: String
        get() = listOf(lastName, firstName, middleName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Ребёнок #$id" }
}

/**
 * Элемент расписания уроков
 */
data class LessonScheduleItem(
    val id: String = "",
    val subject: String = "",
    val subjectId: Long = 0L,
    val date: String = "",
    val lessonNumber: Int = 1,
    val startTime: String = "",
    val endTime: String = "",
    val room: String = "",
    val teacherName: String = "",
    val isOngoing: Boolean = false,
    val isCanceled: Boolean = false,
    val isReplaced: Boolean = false,
    val attendanceStatus: AttendanceType = AttendanceType.PRESENT,
    val mark: Int? = null,
    val rawMark: String? = null,
    val isPoint: Boolean = false,
    val pointDate: String? = null,
    val markId: Long? = null,
    val markWeight: Double = 1.0,
    val markComment: String? = null,
    val markControlForm: String? = null,
    val markCreatedAt: String? = null,
    val marks: List<MarkItem> = emptyList(),
    val homework: String? = null,
    val topic: String? = null,
    val isPointCorrected: Boolean = false,
    val hasCorrection: Boolean = false,
    val testMaterials: List<LessonMaterialItem> = emptyList(),
    val fileMaterials: List<LessonMaterialItem> = emptyList(),
    val materialsCount: Int = 0,
    val source: String? = null,
    val lessonType: String? = null,
    val isControlWork: Boolean = false,
    val lessonFormName: String? = null,
    /** Место проведения: только адрес здания (только для региона колледжа). */
    val locationInfo: String? = null,
    val beginUtcMs: Long? = null,
    val endUtcMs: Long? = null,
    val studentWork: StudentWorkInfo? = null,
    /** Исходные уроки при объединении двух одинаковых подряд идущих уроков в пару (колледж). */
    val mergedLessons: List<LessonScheduleItem>? = null
) {
    val isExtraActivity: Boolean
        get() = source.equals("AE", ignoreCase = true) || source.equals("EC", ignoreCase = true)

    val isElectronicLesson: Boolean
        get() = lessonType.equals("ELECTRONIC", ignoreCase = true)

    val isRemoteLesson: Boolean
        get() = lessonType.equals("REMOTE", ignoreCase = true)

    val isMergedPair: Boolean
        get() = (mergedLessons?.size ?: 0) > 1

    val isPointExpired: Boolean
        get() {
            val hasPoint = isPoint || !pointDate.isNullOrBlank() || rawMark?.endsWith(".") == true || rawMark == "."
            if (!hasPoint) return false
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            val pDate = pointDate?.substringBefore("T")?.trim()
            if (!pDate.isNullOrBlank()) {
                return pDate < todayStr
            }
            val mDate = date.substringBefore("T").trim()
            if (mDate.isNotBlank()) {
                try {
                    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    val d = sdf.parse(mDate)
                    if (d != null) {
                        val cal = java.util.Calendar.getInstance()
                        cal.time = d
                        cal.add(java.util.Calendar.DAY_OF_YEAR, 14)
                        val expDateStr = sdf.format(cal.time)
                        return expDateStr < todayStr
                    }
                } catch (_: Exception) {}
            }
            return false
        }
}

data class LessonMaterialItem(
    val title: String,
    val typeName: String = "Тест",
    val url: String? = null,
    val sizeText: String? = null,
    val isFile: Boolean = false,
    val isDone: Boolean = false,
    val needsReview: Boolean = false,
    val resultScoreText: String? = null,
    val materialUuid: String? = null,
    val homeworkEntryId: Long? = null,
    val isLessonMaterial: Boolean = false,
    val isCached: Boolean = false
)

data class StudentWorkFileDTO(
    @SerializedName("id") val id: String? = null,
    @SerializedName("file_uuid") val fileUuid: String? = null,
    @SerializedName("file_url") val fileUrl: String? = null,
    @SerializedName("ordinal") val ordinal: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("size") val size: Long? = null,
    @SerializedName("uploaded_by") val uploadedBy: String? = null,
    @SerializedName("file_name") val fileName: String? = null
)

data class StudentWorkDTO(
    @SerializedName("student_work_id") val studentWorkId: Long? = null,
    @SerializedName("id") val id: Long? = null,
    @SerializedName("variant") val variant: Int? = null,
    @SerializedName("files") val files: List<StudentWorkFileDTO>? = null
)

data class StudentWorkAttachmentInfo(
    val id: String,
    val fileName: String,
    val fileUrl: String,
    val extension: String,
    val ordinal: Int,
    val size: Long,
    val uploadedBy: String
) {
    val isRemovable: Boolean get() = !uploadedBy.equals("teacher", ignoreCase = true)
    val isImage: Boolean get() = extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif")
}

data class StudentWorkInfo(
    val studentWorkId: Long,
    val variant: Int? = null,
    val files: List<StudentWorkAttachmentInfo> = emptyList()
)

data class LessonDetailDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("room_number") val roomNumber: String? = null,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("building_name") val buildingName: String? = null,
    @SerializedName("teacher") val teacher: TeacherResponseDTO? = null,
    @SerializedName("marks") val marks: List<LessonDetailMarkDTO>? = null,
    @SerializedName("lesson_homeworks") val lessonHomeworks: List<LessonDetailHomeworkDTO>? = null,
    @SerializedName("details") val details: LessonDetailInnerDTO? = null,
    @SerializedName("course_lesson_type") val courseLessonType: String? = null,
    @SerializedName("lesson_type_nsi") val lessonTypeNsi: LessonFormDTO? = null,
    @SerializedName("begin_utc") val beginUtc: Long? = null,
    @SerializedName("end_utc") val endUtc: Long? = null,
    @SerializedName("student_work") val studentWork: StudentWorkDTO? = null
)

data class LessonFormDTO(
    @SerializedName("name") val name: String? = null
)

data class LessonDetailInnerDTO(
    @SerializedName("lesson_topic") val lessonTopic: String? = null,
    @SerializedName("additional_materials") val additionalMaterials: List<LessonMaterialDTO>? = null
)

data class LessonDetailHomeworkDTO(
    @SerializedName("homework") val homework: String? = null,
    @SerializedName("homework_id") val homeworkId: Long? = null,
    @SerializedName("homework_entry_id") val homeworkEntryId: Long? = null,
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null,
    @SerializedName("homework_created_at") val createdAt: String? = null,
    @SerializedName("is_done") val isDone: Boolean? = null,
    @SerializedName("additional_materials") val additionalMaterials: List<LessonMaterialDTO>? = null
)

data class LessonDetailMarkDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = 1.0,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null
)

data class LessonMaterialDTO(
    @SerializedName("uuid") val uuid: String? = null,
    @SerializedName("id") val id: Long? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("type_name") val typeName: String? = null,
    @SerializedName("action_name") val actionName: String? = null,
    @SerializedName("action_id") val actionId: Int? = null,
    @SerializedName("selected_mode") val selectedMode: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("urls") val urls: List<LessonMaterialUrlDTO>? = null
)

data class LessonMaterialUrlDTO(
    @SerializedName("url") val url: String? = null,
    @SerializedName("type") val type: String? = null
)

// ======================== Mobile API DTOs ========================

data class LessonScheduleItemResponseDTO(
    @SerializedName("id") val id: Any? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("begin_time") val beginTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("room_number") val roomNumber: String? = null,
    @SerializedName("building_name") val buildingName: String? = null,
    @SerializedName("teacher") val teacher: TeacherResponseDTO? = null,
    @SerializedName("lesson_homeworks") val lessonHomeworks: List<LessonHomeworkResponseDTO>? = null,
    @SerializedName("marks") val marks: List<SimpleMarkResponseDTO>? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("is_missed_lesson") val isMissedLesson: Boolean? = null,
    @SerializedName("nonattendance_reason_id") val nonattendanceReasonId: Int? = null
)

data class TeacherResponseDTO(
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("middle_name") val middleName: String? = null
)

data class LessonHomeworkResponseDTO(
    @SerializedName("homework") val homework: String? = null,
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null,
    @SerializedName("is_done") val isDone: Boolean? = null,
    @SerializedName("date_assigned_on") val dateAssignedOn: String? = null,
    @SerializedName("date_prepared_for") val datePreparedFor: String? = null
)

data class SimpleMarkResponseDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("is_exam") val isExam: Boolean? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class MarksResponseDTO(
    @SerializedName("payload") val payload: List<MarkByDateItemDTO>? = null
)

data class MarkResultFileDTO(
    @SerializedName("id") val id: String? = null,
    @SerializedName("ordinal") val ordinal: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("size") val size: String? = null,
    @SerializedName("file_url") val fileUrl: String? = null,
    @SerializedName("file_name") val fileName: String? = null,
    @SerializedName("uploaded_by") val uploadedBy: String? = null,
    @SerializedName("created_at") val createdAt: String? = null
)

data class DetailedMarkResponseDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null,
    @SerializedName("is_exam") val isExam: Boolean? = null,
    @SerializedName("history") val history: List<MarkHistoryItemDTO>? = null,
    @SerializedName("class_results") val classResults: ClassResultsDTO? = null,
    @SerializedName("result_files") val resultFiles: List<MarkResultFileDTO>? = null,
    @SerializedName("student_work_result_files") val studentWorkResultFiles: List<MarkResultFileDTO>? = null
) {
    val allResultFiles: List<MarkResultFileDTO>
        get() = (studentWorkResultFiles.orEmpty() + resultFiles.orEmpty())
            .filter { !it.fileUrl.isNullOrBlank() }
            .distinctBy { it.fileUrl }
            .sortedBy { it.ordinal ?: Int.MAX_VALUE }
    val isPointCorrected: Boolean
        get() = history?.any { item ->
            val b = item.before
            b?.isPoint == true || b?.value?.contains(".") == true || !b?.pointDate.isNullOrBlank()
        } == true

    val hasCorrection: Boolean
        get() = !history.isNullOrEmpty()

    val isPointExpired: Boolean
        get() {
            val hasPoint = isPoint == true || !pointDate.isNullOrBlank() || value?.endsWith(".") == true || value == "."
            if (!hasPoint) return false
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            val pDate = pointDate?.substringBefore("T")?.trim()
            if (!pDate.isNullOrBlank()) {
                return pDate < todayStr
            }
            val mDate = date?.substringBefore("T")?.trim()
            if (!mDate.isNullOrBlank()) {
                try {
                    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    val d = sdf.parse(mDate)
                    if (d != null) {
                        val cal = java.util.Calendar.getInstance()
                        cal.time = d
                        cal.add(java.util.Calendar.DAY_OF_YEAR, 14)
                        val expDateStr = sdf.format(cal.time)
                        return expDateStr < todayStr
                    }
                } catch (_: Exception) {}
            }
            return false
        }
}

data class MarkHistoryItemDTO(
    @SerializedName("date") val date: String? = null,
    @SerializedName("before") val before: SimpleMarkDTO? = null,
    @SerializedName("after") val after: SimpleMarkDTO? = null
)

data class SimpleMarkDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null
)

data class ClassResultsDTO(
    @SerializedName("total_students") val totalStudents: Int? = null,
    @SerializedName("marks_distributions") val marksDistributions: List<ClassMarksDistributionDTO>? = null
)

data class ClassMarksDistributionDTO(
    @SerializedName("percentage_of_students") val percentageOfStudents: Int? = null,
    @SerializedName("number_of_students") val numberOfStudents: Int? = null,
    @SerializedName("mark_value") val markValue: DistributionMarkValueDTO? = null
)

data class DistributionMarkValueDTO(
    @SerializedName("five") val five: Int? = null,
    @SerializedName("origin") val origin: String? = null
)

data class HomeworksShortResponseDTO(
    @SerializedName("payload") val payload: List<HomeworksShortItemDTO>? = null
)

data class HomeworkAttachmentDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("file_id") val fileId: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("file_name") val fileName: String? = null,
    @SerializedName("link") val link: String? = null,
    @SerializedName("url") val url: String? = null
)

data class HomeworksShortItemDTO(
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null,
    @SerializedName("lesson_id") val lessonId: Long? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("date_assigned_on") val dateAssignedOn: String? = null,
    @SerializedName("lesson_date_time") val lessonDateTime: String? = null,
    @SerializedName("is_done") val isDone: Boolean? = null,
    @SerializedName("materials_amount") val materialsAmount: com.google.gson.JsonElement? = null,
    @SerializedName("has_written_answer") val hasWrittenAnswer: Boolean? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("attachments") val attachments: List<HomeworkAttachmentDTO>? = null
)

data class WebHomeworksResponseDTO(
    @SerializedName("payload") val payload: List<WebHomeworkItemDTO>? = null
)

data class WebHomeworkItemDTO(
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null,
    @SerializedName("homework_entry_id") val homeworkEntryId: Long? = null,
    @SerializedName("homework_id") val homeworkId: Long? = null,
    @SerializedName("lesson_id") val lessonId: Long? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("homework") val homework: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("date_assigned_on") val dateAssignedOn: String? = null,
    @SerializedName("is_done") val isDone: Boolean? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("materials") val materials: List<LessonMaterialDTO>? = null,
    @SerializedName("additional_materials") val additionalMaterials: List<LessonMaterialDTO>? = null
)

// ======================== EventCalendar API DTOs ========================

data class EventCalendarResponse(
    @SerializedName("total_count") val totalCount: Int = 0,
    @SerializedName("response") val response: List<EventCalendarItemDTO>? = null
)

data class EventCalendarItemDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("source_id") val sourceId: String? = null,
    @SerializedName("source") val source: String? = null,
    @SerializedName("start_at") val startAt: String? = null,
    @SerializedName("finish_at") val finishAt: String? = null,
    @SerializedName("cancelled") val cancelled: Boolean? = false,
    @SerializedName("replaced") val replaced: Boolean? = false,
    @SerializedName("is_replaced") val isReplacedField: Boolean? = null,
    @SerializedName("replacement_groups_ids") val replacementGroupsIds: List<Long>? = null,
    @SerializedName("is_missed_lesson") val isMissedLesson: Boolean? = false,
    @SerializedName("lesson_type") val lessonType: String? = null,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("room_number") val roomNumber: String? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("teacher") val teacher: TeacherResponseDTO? = null,
    @SerializedName("author") val author: TeacherResponseDTO? = null,
    @SerializedName("homework") val homework: EventHomeworkDTO? = null,
    @SerializedName("materials") val materials: EventMaterialsCountDTO? = null,
    @SerializedName("marks") val marks: List<EventMarkDTO>? = null,
    @SerializedName("lesson_theme") val lessonTheme: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("bell_id") val bellId: Long? = null,
    @SerializedName("course_lesson_type") val courseLessonType: String? = null,
    @SerializedName("lesson_form") val lessonForm: LessonFormDTO? = null
)

data class EventMaterialsCountDTO(
    @SerializedName("count_execute") val countExecute: Int? = null,
    @SerializedName("count_learn") val countLearn: Int? = null,
    @SerializedName("count_homework") val countHomework: Int? = null
)

data class EventHomeworkDTO(
    @SerializedName("presence_status_id") val presenceStatusId: Int? = null,
    @SerializedName("total_count") val totalCount: Int? = null,
    @SerializedName("execute_count") val executeCount: Int? = null,
    @SerializedName("descriptions") val descriptions: List<String>? = null,
    @SerializedName("materials") val materials: EventMaterialsCountDTO? = null
)

data class EventMarkDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = 1.0,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("is_exam") val isExam: Boolean? = false,
    @SerializedName("is_point") val isPoint: Boolean? = false,
    @SerializedName("point_date") val pointDate: String? = null
)

data class SubjectMarksShortResponseDTO(
    @SerializedName("payload") val payload: List<SubjectMarksShortItemDTO>? = null
)

data class SubjectMarksForSubjectResponseDTO(
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("average") val average: String? = null,
    @SerializedName("average_by_all") val averageByAll: String? = null,
    @SerializedName("dynamic") val dynamic: String? = null,
    @SerializedName("periods") val periods: List<SubjectMarksPeriodItemDTO>? = null
)

data class SubjectMarksShortItemDTO(
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("average") val average: String? = null,
    @SerializedName("dynamic") val dynamic: String? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("fixed_value") val fixedValue: String? = null,
    @SerializedName("period") val period: String? = null,
    @SerializedName("start") val start: String? = null,
    @SerializedName("end") val end: String? = null,
    @SerializedName("marks") val marks: List<MarkWithDateDTO>? = null,
    @SerializedName("periods") val periods: List<SubjectMarksPeriodItemDTO>? = null
)

data class MarkWithDateDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("is_exam") val isExam: Boolean? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null
)

data class SubjectMarksPeriodItemDTO(
    @SerializedName("title") val title: String? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("fixed_value") val fixedValue: String? = null,
    @SerializedName("count") val count: Int? = null,
    @SerializedName("start") val start: String? = null,
    @SerializedName("end") val end: String? = null,
    @SerializedName("start_iso") val startIso: String? = null,
    @SerializedName("end_iso") val endIso: String? = null,
    @SerializedName("dynamic") val dynamic: String? = null,
    @SerializedName("marks") val marks: List<MarkWithDateDTO>? = null
)

data class SubjectPeriodInfo(
    val title: String = "",
    val average: Double = 0.0,
    val value: String = "",
    val fixedValue: String? = null,
    val startDate: String = "",
    val endDate: String = "",
    val count: Int = 0,
    val marks: List<MarkItem> = emptyList()
)

data class MarkByDateItemDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("value") val value: String? = null,
    @SerializedName("weight") val weight: Double? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("control_form_name") val controlFormName: String? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("is_exam") val isExam: Boolean? = null,
    @SerializedName("is_point") val isPoint: Boolean? = null,
    @SerializedName("point_date") val pointDate: String? = null
)

enum class AttendanceType {
    PRESENT, ABSENT_EXCUSED, ABSENT_ILLNESS, ABSENT_UNEXCUSED, LATE
}

/**
 * Домашнее задание
 */
data class HomeworkAttachmentItem(
    val id: Long? = null,
    val fileId: Long? = null,
    val name: String = "",
    val url: String = ""
)

data class HomeworkMaterialRef(
    val uuid: String = "",
    val selectedMode: String = "execute",
    val homeworkEntryStudentId: Long? = null
)

data class HomeworkItem(
    val id: String = "",
    val homeworkEntryStudentId: Long? = null,
    val homeworkEntryId: Long? = null,
    val lessonId: Long? = null,
    val subject: String = "",
    val subjectId: Long = 0L,
    val description: String = "",
    val date: String = "",
    val dueDate: String = "",
    var isDone: Boolean = false,
    val hasDigitalTest: Boolean = false,
    val digitalTestUrl: String? = null,
    val createdAt: String? = null,
    val attachments: List<HomeworkAttachmentItem> = emptyList(),
    val teacherFiles: List<LessonMaterialItem> = emptyList(),
    val testMaterials: List<LessonMaterialItem> = emptyList(),
    val materialRefs: List<HomeworkMaterialRef>? = emptyList(),
    val materialsCount: Int = 0,
    val rawDueDate: String = "",
    val rawTargetDate: String = "",
    val targetDate: String = "",
    val assignedDate: String = "",
    val type: String? = null
)

/**
 * Оценка
 */
data class MarkItem(
    val id: String = "",
    val subject: String = "",
    val subjectId: Long = 0L,
    val value: Int = 5,
    val rawValue: String = "5",
    val isPoint: Boolean = false,
    val pointDate: String? = null,
    val weight: Double = 1.0,
    val date: String = "",
    val topic: String = "",
    val isExam: Boolean = false,
    val controlFormName: String? = null,
    val comment: String? = null,
    val createdAt: String? = null,
    val isPointCorrected: Boolean = false,
    val hasCorrection: Boolean = false
) {
    val isPointExpired: Boolean
        get() {
            val hasPoint = isPoint || !pointDate.isNullOrBlank() || rawValue.endsWith(".") || rawValue == "."
            if (!hasPoint) return false
            val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
            val pDate = pointDate?.substringBefore("T")?.trim()
            if (!pDate.isNullOrBlank()) {
                return pDate < todayStr
            }
            val mDate = date.substringBefore("T").trim()
            if (mDate.isNotBlank()) {
                try {
                    val sdf = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                    val d = sdf.parse(mDate)
                    if (d != null) {
                        val cal = java.util.Calendar.getInstance()
                        cal.time = d
                        cal.add(java.util.Calendar.DAY_OF_YEAR, 14)
                        val expDateStr = sdf.format(cal.time)
                        return expDateStr < todayStr
                    }
                } catch (_: Exception) {}
            }
            return false
        }

    val effectiveValue: Int
        get() {
            val hasPoint = isPoint || !pointDate.isNullOrBlank() || rawValue.endsWith(".") || rawValue == "."
            if (hasPoint) {
                if (isPointExpired) {
                    return if (value in 2..5) value else 2
                }
                return if (value in 2..5) value else 0
            }
            return value
        }
}

/**
 * Сводка по предмету
 */
data class SubjectSummary(
    val subject: String = "",
    val subjectId: Long = 0L,
    val averageMark: Double = 0.0,
    val finalMark: String? = null,
    val marks: List<MarkItem> = emptyList(),
    val periods: List<SubjectPeriodInfo> = emptyList(),
    val targetMark: Double = 4.60,
    val teacher: String = "Учитель предмета"
) {
    fun getEffectiveAverage(showWeighted: Boolean): Double {
        val validMarks = marks.filter { (!it.isPoint || it.isPointExpired) && it.effectiveValue in 2..5 }
        if (validMarks.isEmpty()) return averageMark
        return if (showWeighted) {
            val totalWeight = validMarks.sumOf { it.weight }
            if (totalWeight > 0.0) {
                validMarks.sumOf { it.effectiveValue * it.weight } / totalWeight
            } else averageMark
        } else {
            validMarks.map { it.effectiveValue }.average()
        }
    }
}

/**
 * Учебный период для селектора четвертей/семестров
 */
data class StudyPeriodOption(
    val id: String = "",
    val title: String = "",
    val shortTitle: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val isCurrent: Boolean = false
)

/**
 * Геймификация: Профиль и звезды
 */
data class GamificationProfile(
    @SerializedName("id")
    val id: Long? = null,

    @SerializedName("gamificationId")
    val gamificationId: String? = null,

    @SerializedName("firstName")
    val firstName: String? = null,

    @SerializedName("lastName")
    val lastName: String? = null,

    @SerializedName("balance")
    val coinsCount: Int = 0,

    @SerializedName("spentPoints")
    val coinsSpent: Int = 0,

    @SerializedName("level")
    val level: Int = 1,

    @SerializedName("points")
    val currentXp: Int = 0,

    @SerializedName("nextLevelXp")
    val nextLevelXp: Int = 1000,

    val dailyGiftAvailable: Boolean = false,

    val infiniteStarsOverride: Boolean = false
)

/**
 * Одноклассник (Мой класс)
 */
data class ClassmateItem(
    val profileId: Long = 0L,
    val gamificationId: String = "",
    val contingentGuid: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val rank: Int = 0,
    val spentStars: Int = 0,
    val averageMark: Double = 0.0,
    val isBirthdayToday: Boolean = false,
    val isCurrentUser: Boolean = false
)

/**
 * DTO для POST /persons/rating
 */
data class PersonsRatingRequestBody(
    @SerializedName("filters")
    val filters: ClassUidFilter,
    @SerializedName("pagination")
    val pagination: RewardsPaginationDTO = RewardsPaginationDTO(pageNumber = 1, pageSize = 999),
    @SerializedName("sorting")
    val sorting: ProfileRewardsSortingDTO = ProfileRewardsSortingDTO(orderBy = "rating", direction = "ASC")
)

data class ClassUidFilter(
    @SerializedName("classUid")
    val classUid: String,
    @SerializedName("startedAt")
    val startedAt: String? = null,
    @SerializedName("endedAt")
    val endedAt: String? = null
)

data class ClassesSearchRequestBody(
    @SerializedName("filters")
    val filters: ClassesSearchFilters
)

data class ClassesSearchFilters(
    @SerializedName("organizationId")
    val organizationId: Long
)

data class SchoolClassSearchItem(
    @SerializedName("uid")
    val uid: String = "",
    @SerializedName("parallelId")
    val parallelId: Int? = null,
    @SerializedName("letter")
    val letter: String? = null,
    @SerializedName("name")
    val name: String? = null
) {
    val displayName: String
        get() = name?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(parallelId?.toString(), letter?.takeIf { it.isNotBlank() }).joinToString("-")
                .ifBlank { uid }
}

data class ClassRankPersonItem(
    @SerializedName("personId")
    val personId: String? = null,
    @SerializedName("imageId")
    val imageId: Int? = null,
    @SerializedName("rank")
    val rank: ClassRankDetail? = null
)

data class AcademicClassRankItem(
    val rankPlace: Int = 0,
    val averageMark: Double = 0.0,
    val rankStatus: String = "stable",
    val rankPlace30: Int = 0,
    val averageMark30: Double = 0.0,
    val rankStatus30: String = "stable",
    val isCurrentUser: Boolean = false,
    val personId: String = "",
    val imageId: Int? = null,
    val displayName: String = "",
    val gamificationId: String = "",
    val profileId: Long = 0L,
    val lessonMark: Int? = null
)

data class ClassRankDetail(
    @SerializedName("rankPlace")
    val rankPlace: Int? = null,
    @SerializedName("rankPlace30")
    val rankPlace30: Int? = null,
    @SerializedName("averageMarkFive")
    val averageMarkFive: Double? = null,
    @SerializedName("averageMarkFive30")
    val averageMarkFive30: Double? = null,
    @SerializedName("rankStatus")
    val rankStatus: String? = null,
    @SerializedName("rankStatus30")
    val rankStatus30: String? = null
)

data class PersonsRatingResponse(
    @SerializedName("totalItems")
    val totalItems: Int = 0,
    @SerializedName("pageNumber")
    val pageNumber: Int = 1,
    @SerializedName("pageSize")
    val pageSize: Int = 50,
    @SerializedName("content")
    val content: List<PersonRatingItem> = emptyList()
)

data class PersonRatingItem(
    @SerializedName("profileId")
    val profileId: Long = 0L,
    @SerializedName("gamificationId")
    val gamificationId: String = "",
    @SerializedName("rating")
    val rating: Int = 0,
    @SerializedName("spentPoints")
    val spentPoints: Int = 0,
    @SerializedName("firstName")
    val firstName: String = "",
    @SerializedName("lastName")
    val lastName: String = "",
    @SerializedName("isReceiveRewardsAllowed")
    val isReceiveRewardsAllowed: Boolean = true,
    @SerializedName("isShowRewardsAllowed")
    val isShowRewardsAllowed: Boolean = true
)

/**
 * DTO для POST /persons/search
 */
data class PersonsSearchFilterBody(
    @SerializedName("filters")
    val filters: ClassUidFilter,
    @SerializedName("sorting")
    val sorting: PersonsSorting = PersonsSorting()
)

data class PersonsSorting(
    @SerializedName("orderBy")
    val orderBy: String = "firstName",
    @SerializedName("direction")
    val direction: String = "ASC"
)

data class PersonSearchItem(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("gamificationId")
    val gamificationId: String = "",
    @SerializedName("firstName")
    val firstName: String = "",
    @SerializedName("lastName")
    val lastName: String = "",
    @SerializedName("isReceiveRewardsAllowed")
    val isReceiveRewardsAllowed: Boolean = true,
    @SerializedName("isShowRewardsAllowed")
    val isShowRewardsAllowed: Boolean = true,
    @SerializedName("isBirthdayToday")
    val isBirthdayToday: Boolean = false
)

/**
 * Лидер в рейтинге щедрости
 */
data class StarLeaderItem(
    val rank: Int = 0,
    val name: String = "",
    val className: String = "",
    val spentStars: Int = 0,
    val gamificationId: String = "",
    val isCurrentUser: Boolean = false
)

/**
 * Награда магазина
 */
data class RewardItem(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("name")
    val title: String = "",
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("points")
    val costStars: Int = 100,
    @SerializedName("imageUrl")
    val iconName: String? = null,
    @SerializedName("animationUrl")
    val animationUrl: String? = null,
    @SerializedName("rewardType")
    val rewardType: String? = "GIFT",
    @SerializedName("balance")
    val remainingStock: Int? = null,
    @SerializedName("isUnlocked")
    val isUnlocked: Boolean = false
)

data class ProfileRewardsRequestBody(
    @SerializedName("pagination")
    val pagination: RewardsPaginationDTO = RewardsPaginationDTO(pageNumber = 1, pageSize = 50),
    @SerializedName("sorting")
    val sorting: ProfileRewardsSortingDTO = ProfileRewardsSortingDTO()
)

data class ProfileRewardsSortingDTO(
    @SerializedName("orderBy")
    val orderBy: String = "purchasedAt",
    @SerializedName("direction")
    val direction: String = "DESC"
)

data class ProfileRewardsResponse(
    @SerializedName("data")
    val data: List<ProfileRewardItem>? = null,
    @SerializedName("content")
    val content: List<ProfileRewardItem>? = null,
    @SerializedName("items")
    val rawItems: List<ProfileRewardItem>? = null,
    @SerializedName("pagination")
    val pagination: RewardsPaginationDTO? = null
) {
    val items: List<ProfileRewardItem>
        get() = data ?: content ?: rawItems ?: emptyList()
}

data class ProfileRewardItem(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("profileRewardId")
    val profileRewardId: Long = 0L,
    @SerializedName("name")
    val name: String = "",
    @SerializedName("comment")
    val comment: String? = null,
    @SerializedName("sendingMode")
    val sendingMode: String = "PUBLIC",
    @SerializedName("from")
    val from: PersonSearchItem? = null,
    @SerializedName("to")
    val to: PersonSearchItem? = null,
    @SerializedName("imageUrl")
    val imageUrl: String? = null,
    @SerializedName("animationUrl")
    val animationUrl: String? = null,
    @SerializedName("purchasedAt")
    val purchasedAt: String? = null
)

data class SendRewardGiftRequest(
    @SerializedName("comment")
    val comment: String = "",
    @SerializedName("recipientProfileIds")
    val recipientProfileIds: List<Long> = emptyList(),
    @SerializedName("sendingMode")
    val sendingMode: String = "PUBLIC"
)

/**
 * Статус выполнения задания за звезды
 */
enum class WorkExecutionStatus {
    INCOMPLETE,
    PENDING,
    COMPLETED
}

data class WorkMaterialItem(
    @SerializedName("id")
    val id: String? = null,
    @SerializedName("externalId")
    val externalId: String? = null,
    @SerializedName("title", alternate = ["name"])
    val title: String? = null,
    @SerializedName("subsequence")
    val subsequence: Int? = null,
    @SerializedName("workId")
    val workId: String? = null,
    @SerializedName("executionResult")
    val executionResult: String? = null
)

data class WorkSubTypeDTO(
    @SerializedName("id")
    val id: Int? = null,
    @SerializedName("name")
    val name: String? = null
)

/**
 * Задание за звезды
 */
data class WorkItem(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("name", alternate = ["title"])
    val title: String = "",
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("points", alternate = ["coinsCount"])
    val rewardStars: Int = 50,
    @SerializedName("imageUrl")
    val imageUrl: String? = null,
    @SerializedName("state")
    val state: String? = null,
    @SerializedName("isPointsAvailable")
    val isPointsAvailable: Boolean? = null,
    @SerializedName("executionStatus")
    val executionStatus: String? = null,
    @SerializedName("executionResult")
    val executionResult: String? = null,
    @SerializedName("materials")
    val materials: List<WorkMaterialItem>? = null,
    @SerializedName("workSubType")
    val workSubType: WorkSubTypeDTO? = null,
    @SerializedName("isCompleted")
    val isCompletedLegacy: Boolean? = null
) {
    val materialId: String?
        get() = materials?.firstOrNull()?.externalId?.takeIf { it.isNotBlank() }

    val periodLabel: String?
        get() = when (workSubType?.id) {
            1 -> "Задание дня"
            null, 0 -> null
            else -> "Задание недели"
        }

    val status: WorkExecutionStatus
        get() = when {
            state != null -> when {
                state == "ACCESSIBLE" && isPointsAvailable == true -> WorkExecutionStatus.PENDING
                state == "ACCESSIBLE" && materialId != null -> WorkExecutionStatus.INCOMPLETE
                else -> WorkExecutionStatus.COMPLETED
            }
            isCompletedLegacy == true -> WorkExecutionStatus.COMPLETED
            materialId != null -> WorkExecutionStatus.INCOMPLETE
            else -> WorkExecutionStatus.PENDING
        }

    val isCompleted: Boolean
        get() = status == WorkExecutionStatus.COMPLETED
}

/**
 * Рейтинг успеваемости
 */
data class RatingInfo(
    @SerializedName("rankPlace")
    val classRank: Int = 0,

    @SerializedName("studentsCount")
    val totalInClass: Int = 0,

    @SerializedName("parallelRank")
    val parallelRank: Int = 0,

    @SerializedName("totalInParallel")
    val totalInParallel: Int = 0,

    @SerializedName("rankFigure")
    val score: Int = 0,

    @SerializedName("rankDelta")
    val rankChange: Int = 0
)

/**
 * Москвёнок (Питание и карта)
 */
data class MealsBalance(
    val clientBalanceRub: Double = 0.0,
    val dailyLimitRub: Double? = null,
    val hotMealSubscribed: Boolean = false,
    val cardId: String = "",
    val transactions: List<MealTransaction> = emptyList(),
    val menuItems: List<MealMenuItem>? = emptyList(),
    val preorders: List<MealPreorderItem>? = emptyList()
)

data class MealPreorderItem(
    val id: String = "",
    val date: String = "",
    val title: String = "",
    val dishes: List<String> = emptyList(),
    val priceRub: Double = 0.0,
    val status: Int = 0
)

data class MealMenuItem(
    val date: String = "",
    val category: String = "",
    val title: String = "",
    val dishes: List<String> = emptyList(),
    val priceRub: Double? = null
)

data class MealTransactionItem(
    @SerializedName("name")
    val name: String = "",
    @SerializedName("amount")
    val amount: Int = 1,
    @SerializedName("price")
    val priceRub: Double? = null
)

data class MealTransaction(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("title")
    val title: String = "",
    @SerializedName("amount")
    val amountRub: Double = 0.0,
    @SerializedName("date")
    val timestamp: String = "",
    @SerializedName("isDebit")
    val isDebit: Boolean = true,
    @SerializedName("isPreferential")
    val isPreferential: Boolean = false,
    @SerializedName("items")
    val items: List<MealTransactionItem> = emptyList()
)

/**
 * Посещаемость и ЕМИАС
 */
data class AttendanceSummary(
    val totalLessons: Int = 0,
    val attendedLessons: Int = 0,
    val excusedAbsences: Int = 0,
    val unexcusedAbsences: Int = 0,
    val percentage: Double = 100.0,
    val emiasCertificates: List<EmiasRecord> = emptyList(),
    val visits: List<SchoolVisitRecord> = emptyList(),
    val plannedAbsences: List<PlannedAbsenceItem> = emptyList(),
    val plannedAbsencesCount: Int = 0,
    val totalAbsenceLessons: Int = 0,
    val illnessAbsences: Int = 0,
    val days: List<AttendanceDayRecord> = emptyList()
)

data class PlannedAbsenceItem(
    val id: String = "",
    val date: String = "",
    val dateFormatted: String = "",
    val lessonsCount: Int = 0,
    val lessonsCountFormatted: String = "",
    val description: String = "",
    val reasonName: String = "Запланированный пропуск",
    val lessons: List<MissedLessonItem> = emptyList()
)

data class MissedLessonItem(
    val lessonNumber: Int = 0,
    val subjectName: String = "",
    val timeStr: String = "",
    val theme: String = "",
    val reason: String = "",
    val description: String = "",
    val isExcused: Boolean = true,
    val isNotified: Boolean = false,
    val isPlanned: Boolean = false
)

data class AttendanceDayRecord(
    val rawDate: String = "",
    val dateFormatted: String = "",
    val dayOfWeek: String = "",
    val isToday: Boolean = false,
    val isFuture: Boolean = false,
    val visits: List<SchoolVisitRecord> = emptyList(),
    val missedLessons: List<MissedLessonItem> = emptyList(),
    val plannedAbsence: PlannedAbsenceItem? = null,
    val hasIllness: Boolean = false,
    val isExcused: Boolean = true,
    val summary: String = ""
)

data class SchoolVisitRecord(
    val date: String = "",
    val timeIn: String = "",
    val timeOut: String = "",
    val duration: String = "",
    val isCurrentlyInSchool: Boolean = false,
    val rawDate: String = ""
)

data class EmiasRecord(
    @SerializedName("id")
    val id: String = "",
    @SerializedName("certificateNumber")
    val certificateNumber: String = "",
    @SerializedName("clinicName")
    val clinicName: String = "",
    @SerializedName("startDate")
    val startDate: String = "",
    @SerializedName("endDate")
    val endDate: String = "",
    @SerializedName("diagnosis")
    val diagnosis: String = "",
    @SerializedName("physicalCultureExemptionUntil")
    val physicalCultureExemptionUntil: String = "",
    @SerializedName("status")
    val status: String = "Действительна"
)

object MarkDateFormatter {
    fun formatDateTime(isoDateStr: String?): String {
        if (isoDateStr.isNullOrBlank()) return ""
        return try {
            val clean = isoDateStr.substringBefore("+").substringBefore("Z").replace(" ", "T")
            val parts = clean.split("T")
            val datePart = parts[0]
            val timePart = if (parts.size > 1) parts[1] else "00:00:00"

            val timeSubparts = timePart.split(":")
            val hours = timeSubparts.getOrNull(0) ?: "00"
            val minutes = timeSubparts.getOrNull(1) ?: "00"
            val seconds = timeSubparts.getOrNull(2) ?: "00"

            val dateParser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
            val parsedDate = dateParser.parse(datePart)
            val dateFormatted = if (parsedDate != null) {
                java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale("ru")).format(parsedDate)
            } else datePart

            if (seconds == "00") {
                "$dateFormatted, $hours:$minutes"
            } else {
                "$dateFormatted, $hours:$minutes:$seconds"
            }
        } catch (_: Exception) {
            isoDateStr
        }
    }
}

// ======================== Periods & Vacations ========================

data class PeriodScheduleItemDTO(
    @SerializedName("date") val date: String = "",
    @SerializedName("type") val type: String = "workday", // "workday", "vacation", "holiday"
    @SerializedName("title") val title: String = ""
)

data class CorePeriodsScheduleWrapperDTO(
    @SerializedName("periods") val periods: List<CorePeriodItemDTO>? = null
)

data class CorePeriodItemDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("begin_date") val beginDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("is_vacation") val isVacation: Boolean? = false
)

data class VacationPeriodInfo(
    val title: String,
    val startDate: String,
    val endDate: String,
    val daysTotal: Int,
    val isCurrent: Boolean = false,
    val isUpcoming: Boolean = false,
    val daysUntilStart: Int? = null
)

// ======================== Portfolio & Olympiads ========================

data class PortfolioRewardResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: List<PortfolioRewardDTO>? = null
)

data class PortfolioRewardDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("rewardNumber") val rewardNumber: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("category") val category: PortfolioNamedItemDTO? = null,
    @SerializedName("subcategory") val subcategory: PortfolioNamedItemDTO? = null,
    @SerializedName("levelReward") val levelReward: PortfolioNamedItemDTO? = null,
    @SerializedName("rewardType") val rewardType: PortfolioNamedItemDTO? = null,
    @SerializedName("statusReward") val statusReward: PortfolioNamedItemDTO? = null,
    @SerializedName("source") val source: PortfolioNamedItemDTO? = null,
    @SerializedName("entityType") val entityType: String? = null,
    @SerializedName("entityId") val entityId: String? = null,
    @SerializedName("fileReferences") val fileReferences: List<PortfolioFileRefDTO>? = null
)

data class PortfolioEventResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: List<PortfolioEventDTO>? = null
)

data class PortfolioEventDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("description") val description: String? = null,
    @SerializedName("typeCode") val typeCode: Int? = null,
    @SerializedName("entityTypeCode") val entityTypeCode: Int? = null,
    @SerializedName("startDate") val startDate: String? = null,
    @SerializedName("endDate") val endDate: String? = null,
    @SerializedName("category") val category: PortfolioNamedItemDTO? = null,
    @SerializedName("subcategory") val subcategory: String? = null,
    @SerializedName("levelEvent") val levelEvent: PortfolioNamedItemDTO? = null,
    @SerializedName("levelOlympiad") val levelOlympiad: PortfolioNamedItemDTO? = null,
    @SerializedName("format") val format: PortfolioNamedItemDTO? = null,
    @SerializedName("source") val source: PortfolioNamedItemDTO? = null,
    @SerializedName("organizators") val organizators: String? = null,
    @SerializedName("profile") val profile: String? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("locationName") val locationName: String? = null,
    @SerializedName("stageEvent") val stageEvent: String? = null,
    @SerializedName("result") val result: String? = null,
    @SerializedName("maxScore") val maxScore: Int? = null,
    @SerializedName("olympiadResult") val olympiadResult: List<OlympiadResultDTO>? = null,
    @SerializedName("subjects") val subjects: List<PortfolioNamedItemDTO>? = null,
    @SerializedName("fileReferences") val fileReferences: List<PortfolioFileRefDTO>? = null
)

data class OlympiadResultDTO(
    @SerializedName("contestScoreId") val contestScoreId: Long? = null,
    @SerializedName("olympiadTypeCode") val olympiadTypeCode: Int? = null,
    @SerializedName("nameContest") val nameContest: String? = null,
    @SerializedName("contestScore") val contestScore: Double? = null,
    @SerializedName("maxContestScore") val maxContestScore: Double? = null
)

data class PortfolioFileRefDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String = "",
    @SerializedName("deleted") val deleted: Boolean? = null
)

data class PortfolioNamedItemDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("code") val code: Int? = null,
    @SerializedName("value") val value: String? = null
)

data class PortfolioFileAttachment(
    val id: Long = 0L,
    val name: String = ""
)

data class OlympiadStageResult(
    val name: String = "",
    val score: Double = 0.0,
    val maxScore: Double = 0.0
)

data class PortfolioAchievementItem(
    val id: Long = 0L,
    val title: String = "",
    val category: String = "Достижение",
    val subcategory: String = "",
    val level: String = "Школьный",
    val type: String = "Награда",
    val date: String = "",
    val endDate: String = "",
    val organization: String = "",
    val description: String = "",
    val format: String = "",
    val profile: String = "",
    val stageEvent: String = "",
    val location: String = "",
    val resultText: String = "",
    val rewardName: String = "",
    val rewardNumber: String = "",
    val statusReward: String = "",
    val isVerified: Boolean = false,
    val isOlympiad: Boolean = false,
    val entityType: String = "",
    val subjects: List<String> = emptyList(),
    val olympiadResults: List<OlympiadStageResult> = emptyList(),
    val score: Double? = null,
    val maxScore: Double? = null,
    val files: List<PortfolioFileAttachment> = emptyList()
)

data class PortfolioItemDetailResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: PortfolioItemDetailDTO? = null
)

data class PortfolioItemDetailDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("name") val name: String? = null,
    @SerializedName("entityType") val entityType: String? = null,
    @SerializedName("entityName") val entityName: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("startDate") val startDate: String? = null,
    @SerializedName("endDate") val endDate: String? = null,
    @SerializedName("creationDate") val creationDate: String? = null,
    @SerializedName("editDate") val editDate: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("rewardNumber") val rewardNumber: String? = null,
    @SerializedName("organizators") val organizators: String? = null,
    @SerializedName("location") val location: String? = null,
    @SerializedName("eventNumber") val eventNumber: String? = null,
    @SerializedName("stageEvent") val stageEvent: String? = null,
    @SerializedName("stageStartDate") val stageStartDate: String? = null,
    @SerializedName("stageEndDate") val stageEndDate: String? = null,
    @SerializedName("actionStage") val actionStage: String? = null,
    @SerializedName("actionDate") val actionDate: String? = null,
    @SerializedName("participantNumber") val participantNumber: String? = null,
    @SerializedName("subcategory") val subcategory: String? = null,
    @SerializedName("level") val level: String? = null,
    @SerializedName("levelOlympiad") val levelOlympiad: String? = null,
    @SerializedName("disciplines") val disciplines: String? = null,
    @SerializedName("format") val format: String? = null,
    @SerializedName("profile") val profile: String? = null,
    @SerializedName("result") val result: String? = null,
    @SerializedName("maxScore") val maxScore: Double? = null,
    @SerializedName("source") val source: PortfolioNamedItemDTO? = null,
    @SerializedName("olympiadResult") val olympiadResult: List<OlympiadResultDTO>? = null,
    @SerializedName("fileReferences") val fileReferences: List<PortfolioFileRefDTO>? = null
)

data class PortfolioDiagnosticGroupedResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: List<PortfolioDiagnosticGroupDTO>? = null
)

data class PortfolioDiagnosticGroupDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("subject") val subject: PortfolioNamedItemDTO? = null,
    @SerializedName("subjectName") val subjectName: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("resultValue") val resultValue: String? = null,
    @SerializedName("maxResultValue") val maxResultValue: String? = null,
    @SerializedName("percent") val percent: Int? = null,
    @SerializedName("level") val level: String? = null
)

data class PortfolioDiagnosticRatingResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: List<PortfolioDiagnosticYearDTO>? = null
)

data class PortfolioDiagnosticYearDTO(
    @SerializedName("learningYear") val learningYear: String? = null,
    @SerializedName("independentDiagnosticRating") val independentDiagnosticRating: List<IndependentDiagnosticRatingDTO>? = null
)

data class IndependentDiagnosticRatingDTO(
    @SerializedName("workId") val workId: Long? = null,
    @SerializedName("subject") val subject: String? = null,
    @SerializedName("maxResult") val maxResult: Double? = null,
    @SerializedName("ratingRegion") val ratingRegion: DiagnosticRatingScopeDTO? = null,
    @SerializedName("ratingSchool") val ratingSchool: DiagnosticRatingScopeDTO? = null,
    @SerializedName("ratingClass") val ratingClass: DiagnosticRatingScopeDTO? = null
)

data class DiagnosticRatingScopeDTO(
    @SerializedName("studentPlace") val studentPlace: Int? = null,
    @SerializedName("studentResultMarkValue") val studentResultMarkValue: Int? = null,
    @SerializedName("studentResult") val studentResult: Double? = null,
    @SerializedName("studentLevel") val studentLevel: String? = null,
    @SerializedName("diagnosticMaxResult") val diagnosticMaxResult: String? = null,
    @SerializedName("diagnosticPercentLowerOthers") val diagnosticPercentLowerOthers: Double? = null,
    @SerializedName("firstPlaceResult") val firstPlaceResult: Double? = null,
    @SerializedName("firstDiagnosticExecutionResultMarkValue") val firstPlaceMarkValue: Int? = null
)

data class PortfolioDiagnosticItem(
    val id: Long = 0L,
    val learningYear: String = "",
    val subject: String = "",
    val resultMark: Int = 0,
    val maxResult: Double = 100.0,
    val percent: Double = 0.0,
    val level: String = "",
    val classPlace: Int? = null,
    val classBetterThan: Double? = null,
    val schoolPlace: Int? = null,
    val schoolBetterThan: Double? = null,
    val regionPlace: Int? = null,
    val regionBetterThan: Double? = null,
    val firstPlacePercent: Double? = null
)

data class RoundingLimitsDTO(
    @SerializedName("rounding_limits_for_estimates_for_2") val for2: Double? = null,
    @SerializedName("rounding_limits_for_estimates_for_3") val for3: Double? = null,
    @SerializedName("rounding_limits_for_estimates_for_4") val for4: Double? = null,
    @SerializedName("rounding_limits_for_estimates_for_5") val for5: Double? = null,
    @SerializedName("rounding_limits_for_estimates_for_approve") val forApprove: Double? = null
)

data class RoundingLimits(
    val two: Double = 0.0,
    val three: Double = 2.60,
    val four: Double = 3.60,
    val five: Double = 4.60,
    val isFromServer: Boolean = false,
    val isManualOverride: Boolean = false
) {
    fun resolveFinalMark(average: Double): Int {
        if (average <= 0.0) return 0
        return when {
            average >= five -> 5
            average >= four -> 4
            average >= three -> 3
            else -> 2
        }
    }

    fun thresholdFor(mark: Int): Double = when (mark) {
        5 -> five
        4 -> four
        3 -> three
        else -> two
    }
}

// ======================== Exams & GIA (ЕГЭ / ОГЭ / ГВЭ) ========================

data class GovExamResponse(
    @SerializedName("result") val result: String? = null,
    @SerializedName("data") val data: List<GovExamDTO>? = null
)

data class GovExamDTO(
    @SerializedName("id") val id: Long = 0L,
    @SerializedName("examsId") val examsId: Long? = null,
    @SerializedName("name") val name: String = "",
    @SerializedName("date") val date: String? = null,
    @SerializedName("formaGia") val formaGia: String? = null,
    @SerializedName("approbation") val approbation: Boolean? = null,
    @SerializedName("subjectID") val subjectId: Long? = null,
    @SerializedName("normalizedMarkValue") val normalizedMarkValue: String? = null,
    @SerializedName("normalizedMarkBasis") val normalizedMarkBasis: String? = null,
    @SerializedName("primaryMarkValue") val primaryMarkValue: Int? = null,
    @SerializedName("primaryMarkBasis") val primaryMarkBasis: Int? = null,
    @SerializedName("positiveResultThreshold") val positiveResultThreshold: Int? = null,
    @SerializedName("percentMarkValue") val percentMarkValue: Int? = null,
    @SerializedName("isCredit") val isCredit: Int? = null,
    @SerializedName("timeStamp") val timeStamp: Long? = null,
    @SerializedName("examResult") val examResult: GovExamResultDTO? = null
)

data class GovExamResultDTO(
    @SerializedName("variant") val variant: Int? = null,
    @SerializedName("scoreA") val scoreA: Int? = null,
    @SerializedName("scoreB") val scoreB: Int? = null,
    @SerializedName("scoreC") val scoreC: Int? = null,
    @SerializedName("scoreD") val scoreD: Int? = null,
    @SerializedName("url") val url: String? = null
)

data class GovExamItem(
    val id: Long = 0L,
    val examsId: Long = 0L,
    val name: String = "",
    val date: String = "",
    val formaGia: String = "",
    val isApprobation: Boolean = false,
    val subjectId: Long = 0L,
    val normalizedMarkValue: String = "",
    val normalizedMarkBasis: String = "",
    val primaryMarkValue: Int? = null,
    val primaryMarkBasis: Int? = null,
    val positiveResultThreshold: Int = 0,
    val percentMarkValue: Int? = null,
    val isCredit: Boolean = false,
    val variant: Int? = null,
    val scoreA: Int? = null,
    val scoreB: Int? = null,
    val scoreC: Int? = null,
    val scoreD: Int? = null,
    val resultUrl: String? = null,
    val isMandatory: Boolean = false
) {
    val tagLabel: String
        get() = when {
            formaGia.equals("ОГЭ", ignoreCase = true) && isApprobation -> "Пробный ОГЭ"
            formaGia.equals("ЕГЭ", ignoreCase = true) && isApprobation -> "Пробный ЕГЭ"
            formaGia.isNotBlank() -> formaGia
            else -> "Другое"
        }

    val numericMark: Int?
        get() = normalizedMarkValue.toIntOrNull()

    val numericBasis: Int?
        get() = normalizedMarkBasis.toIntOrNull()
}

data class EgeOgeLevelDTO(
    @SerializedName("levelId") val levelId: Int? = null,
    @SerializedName("levelName") val levelName: String? = null,
    @SerializedName("exam") val exam: List<EgeOgeExamDTO>? = null
)

data class EgeOgeExamDTO(
    @SerializedName("examId") val examId: Long = 0L,
    @SerializedName("examName") val examName: String = "",
    @SerializedName("examRequired") val examRequired: Boolean? = null,
    @SerializedName("levelName") val levelName: String? = null,
    @SerializedName("tasks") val tasks: List<EgeOgeTaskDTO>? = null
)

data class EgeOgeSubjectDetailDTO(
    @SerializedName("examId") val examId: Long? = null,
    @SerializedName("examName") val examName: String? = null,
    @SerializedName("tasks") val tasks: List<EgeOgeTaskDTO>? = null,
    @SerializedName("materials") val materials: List<EgeOgeMaterialRefDTO>? = null
)

data class EgeOgeTaskDTO(
    @SerializedName("taskId") val taskId: Long? = null,
    @SerializedName("id") val id: Long? = null,
    @SerializedName("taskNumber") val taskNumber: Int? = null,
    @SerializedName("number") val number: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("description") val description: String? = null
) {
    val effectiveId: Long
        get() = taskId ?: id ?: 0L
    val effectiveTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: "Задание ${taskNumber ?: number ?: effectiveId}"
}

data class EgeOgeTaskMaterialsDTO(
    @SerializedName("taskNumber") val taskNumber: Int? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("videoMaterials") val videoMaterials: List<EgeOgeMaterialRefDTO>? = null,
    @SerializedName("workbookMaterial") val workbookMaterial: EgeOgeMaterialRefDTO? = null,
    @SerializedName("executionMaterial") val executionMaterial: EgeOgeMaterialRefDTO? = null,
    @SerializedName("testMaterials") val testMaterials: List<EgeOgeMaterialRefDTO>? = null
)

data class EgeOgeMaterialRefDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("materialId") val materialId: Long? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("materialType") val materialType: String? = null
) {
    val effectiveId: Long
        get() = materialId ?: id ?: 0L
    val effectiveTitle: String
        get() = title?.takeIf { it.isNotBlank() } ?: name?.takeIf { it.isNotBlank() } ?: "Материал"
}

data class EgeOgePreviewResponse(
    @SerializedName("url") val url: String? = null,
    @SerializedName("previewUrl") val previewUrl: String? = null
)

data class FeedEventItem(
    val id: String = "",
    val eventType: String = "",
    val category: String = "Событие",
    val actionLabel: String = "Добавлено",
    val subjectName: String = "",
    val teacherName: String = "",
    val datetime: String = "",
    val formattedTime: String = "",
    val description: String = "",
    val markValue: String? = null,
    val oldMarkValue: String? = null,
    val markWeight: Double = 1.0,
    val isPoint: Boolean = false,
    val controlFormName: String? = null,
    val preparedForDate: String? = null
)

data class CircleSearchLimit(
    @SerializedName("minValue") val minValue: Int = 1,
    @SerializedName("maxValue") val maxValue: Int = 25
)

data class CircleSearchRequest(
    @SerializedName("searchString") val searchString: String? = null,
    @SerializedName("searchResultLimit") val searchResultLimit: CircleSearchLimit = CircleSearchLimit(1, 25),
    @SerializedName("isOpen") val isOpen: Boolean? = null,
    @SerializedName("excludeScheduleSlots") val excludeScheduleSlots: Boolean = false
)

data class CircleSearchResponse(
    @SerializedName("searchState") val searchState: Int = 0,
    @SerializedName("searchMessage") val searchMessage: String? = null,
    @SerializedName("totalRowCount") val totalRowCount: Int = 0,
    @SerializedName("countOfMatchesToCondition") val countOfMatchesToCondition: Int = 0,
    @SerializedName("searchResItems") val searchResItems: List<CircleItem> = emptyList()
)

data class CircleAgeRange(
    @SerializedName("minValue") val minValue: Int? = null,
    @SerializedName("maxValue") val maxValue: Int? = null
)

data class CircleResourceContact(
    @SerializedName("name") val name: String? = null,
    @SerializedName("position") val position: String? = null,
    @SerializedName("phone") val phone: String? = null,
    @SerializedName("email") val email: String? = null
)

data class CircleOrganization(
    @SerializedName("name") val name: String? = null,
    @SerializedName("inn") val inn: String? = null
)

data class CircleAddress(
    @SerializedName("fullAddress") val fullAddress: String? = null
)

data class CirclePlaceService(
    @SerializedName("placeServiceId") val placeServiceId: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("address") val address: CircleAddress? = null
)

data class CircleLearnSchedule(
    @SerializedName("scheduleString") val scheduleString: String? = null
)

data class CircleServiceClass(
    @SerializedName("serviceClassId") val serviceClassId: Long? = null,
    @SerializedName("serviceClassCode") val serviceClassCode: String? = null,
    @SerializedName("serviceClassName") val serviceClassName: String? = null,
    @SerializedName("teacher") val teacher: String? = null,
    // Gson может положить null, поэтому nullable + orEmpty() на месте использования.
    @SerializedName("learnSchedule") val learnSchedule: List<CircleLearnSchedule>? = null
)

data class CircleSlot(
    @SerializedName("slotId") val slotId: String? = null,
    @SerializedName("volume") val volume: Int? = null,
    @SerializedName("volumeUsed") val volumeUsed: Int? = null,
    @SerializedName("serviceClass") val serviceClass: CircleServiceClass? = null
)

data class CirclePayment(
    @SerializedName("sumPerPeriod") val sumPerPeriod: Double? = null,
    @SerializedName("sumPerLesson") val sumPerLesson: Double? = null
)

data class CircleDuration(
    @SerializedName("years") val years: Int? = null,
    @SerializedName("months") val months: Int? = null,
    @SerializedName("weeks") val weeks: Int? = null,
    @SerializedName("days") val days: Int? = null
)

data class CircleItem(
    @SerializedName("serviceId") val serviceId: Long = 0L,
    @SerializedName("isOpen") val isOpen: Boolean = false,
    @SerializedName("classificatorName") val classificatorName: String? = null,
    @SerializedName("programmShortName") val programmShortName: String? = null,
    @SerializedName("programmService") val programmService: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("educationType") val educationType: String? = null,
    @SerializedName("programmLevel") val programmLevel: String? = null,
    @SerializedName("typeFinancing") val typeFinancing: Int = 0,
    @SerializedName("financingDescription") val financingDescription: String? = null,
    @SerializedName("scheduleOfService") val scheduleOfService: String? = null,
    @SerializedName("availablePlaces") val availablePlaces: Int = 0,
    @SerializedName("ageMale") val ageMale: CircleAgeRange? = null,
    @SerializedName("ageFemale") val ageFemale: CircleAgeRange? = null,
    // Gson не вызывает конструктор и может оставить null в этих списках,
    // поэтому делаем их nullable и используем orEmpty() на месте.
    @SerializedName("organizationResourceType") val contacts: List<CircleResourceContact>? = null,
    @SerializedName("organization") val organization: CircleOrganization? = null,
    @SerializedName("placeService") val placeService: CirclePlaceService? = null,
    @SerializedName("slots") val slots: List<CircleSlot>? = null,
    @SerializedName("payment") val payment: CirclePayment? = null,
    @SerializedName("duration") val duration: CircleDuration? = null
)

data class AeGroupItem(
    val id: Long = 0L,
    val name: String = "",
    val organizationName: String = "",
    val address: String = "",
    val teacherName: String = "",
    val scheduleText: String = ""
)

enum class DashboardBlockType(
    val title: String,
    val subtitle: String,
    val isCompact: Boolean,
    val collegeOnly: Boolean = false
) {
    PROFILE_HEADER("Профиль", "Имя, класс и учебное заведение", isCompact = false),
    GPA_CARD("Средний балл", "Текущий средний балл и переход к оценкам", isCompact = true),
    MEALS_CARD("Карта питания", "Баланс карты питания", isCompact = true),
    COLLEGE_STUDENT_CARD("Студенческий", "QR-код и номер билета", isCompact = true, collegeOnly = true),
    COLLEGE_GRADEBOOK_CARD("Зачётка", "Аттестация и ГИА", isCompact = true, collegeOnly = true),
    RECENT_MARKS("Последние оценки", "Горизонтальная лента с указанием предмета", isCompact = false),
    SCHEDULE("Расписание", "Уроки на сегодня и завтра", isCompact = false),
    HOMEWORK("Домашние задания", "Ближайшие невыполненные задания", isCompact = false),
    VACATIONS("Каникулы", "Ближайший период отдыха", isCompact = false);

    companion object {
        fun defaultOrder(isCollegeRegion: Boolean): List<DashboardBlockType> = buildList {
            add(PROFILE_HEADER)
            add(GPA_CARD)
            add(MEALS_CARD)
            if (isCollegeRegion) {
                add(COLLEGE_STUDENT_CARD)
                add(COLLEGE_GRADEBOOK_CARD)
            }
            add(SCHEDULE)
            add(HOMEWORK)
            add(VACATIONS)
        }
    }
}
