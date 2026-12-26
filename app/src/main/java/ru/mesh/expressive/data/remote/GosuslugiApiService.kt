package ru.mesh.expressive.data.remote

import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import ru.mesh.expressive.data.local.SessionManager
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.concurrent.TimeUnit

data class EpguStudentInfoDto(
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("kid_id") val kidId: String? = null,
    @SerializedName("student_oid") val studentOid: String? = null,
    @SerializedName("student_last_name") val lastName: String? = null,
    @SerializedName("student_first_name") val firstName: String? = null,
    @SerializedName("student_middle_name") val middleName: String? = null,
    @SerializedName("student_gender") val gender: String? = null,
    @SerializedName("student_birth_date") val birthDate: String? = null,
    @SerializedName("permission_mark") val permissionMark: Boolean? = null,
    @SerializedName("trusted") val trusted: Boolean? = null,
    @SerializedName("disabled") val disabled: Boolean? = null,
    @SerializedName("student_region") val region: String? = null,
    @SerializedName("student_region_active") val regionActive: Boolean? = null,
    @SerializedName("mdm_id") val mdmId: String? = null,
    @SerializedName("vk_id") val vkId: String? = null,
    @SerializedName("student_college_region") val collegeRegion: String? = null,
    @SerializedName("student_college_region_active") val collegeRegionActive: Boolean? = null,
    @SerializedName("mdm_universal_id") val mdmUniversalId: String? = null,
    @SerializedName("empty_snils") val emptySnils: Boolean? = null
)

data class EpguWelcomeRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("region") val region: String,
    @SerializedName("student_type") val studentType: String = "school"
)

data class EpguWelcomeResponse(
    @SerializedName("mdm_id") val mdmId: String? = null,
    @SerializedName("mdm_universal_id") val mdmUniversalId: String? = null
)

data class EpguRegionModelDto(
    @SerializedName("regionname") val regionName: String? = null,
    @SerializedName("regioncode") val regionCode: String? = null,
    @SerializedName("mdmcode") val mdmCode: String? = null,
    @SerializedName("enabled") val enabled: Boolean? = null,
    @SerializedName("collegeEnabled") val collegeEnabled: Boolean? = null
)

data class EpguDetectRegionResponse(
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("path") val path: String? = null,
    @SerializedName("codes") val codes: List<String>? = null,
    @SerializedName("timeZone") val timeZone: String? = null,
    @SerializedName("detectedBy") val detectedBy: String? = null
)

data class EpguEsiaAvatarResponse(
    @SerializedName("url") val url: String? = null
)

data class EpguEsiaProfileResponse(
    @SerializedName("avatarUuid") val avatarUuid: String? = null,
    @SerializedName("birthDate") val birthDate: String? = null,
    @SerializedName("birthPlace") val birthPlace: String? = null,
    @SerializedName("firstName") val firstName: String? = null,
    @SerializedName("gender") val gender: String? = null,
    @SerializedName("lastName") val lastName: String? = null,
    @SerializedName("middleName") val middleName: String? = null,
    @SerializedName("regCtxCfmSte") val regCtxCfmSte: String? = null,
    @SerializedName("trusted") val trusted: Boolean? = null
)

data class EpguCurrentYearDto(
    @SerializedName("current_year") val currentYear: Int = 2026
)

data class EpguDatamartRequest(
    @SerializedName("obj_type") val objType: String,
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String? = null,
    @SerializedName("hash") val hash: String? = null
)

data class EpguDatamartResponse(
    @SerializedName("obj_type") val objType: String = "",
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("interval_id") val intervalId: String = "",
    @SerializedName("hash") val hash: String? = null,
    @SerializedName("prev_hash") val prevHash: String? = null,
    @SerializedName("data_status") val dataStatus: String? = null,
    @SerializedName("data") val data: List<JsonObject>? = null
)

data class EpguClassDto(
    @SerializedName("class_id") val classId: String? = null,
    @SerializedName("academ_year") val academYear: Int? = null,
    @SerializedName("class_num") val classNum: Int? = null,
    @SerializedName("class_letter") val classLetter: String? = null,
    @SerializedName("school_id") val schoolId: String? = null,
    @SerializedName("diary_id") val diaryId: String? = null,
    @SerializedName("periods") val periods: List<EpguPeriodDto>? = null
)

data class EpguPeriodDto(
    @SerializedName("period_id") val periodId: String? = null,
    @SerializedName("period_num") val periodNum: Int? = null,
    @SerializedName("period_type_value") val periodTypeValue: String? = null,
    @SerializedName("period_start_date") val periodStartDate: String? = null,
    @SerializedName("period_end_date") val periodEndDate: String? = null,
    @SerializedName("period_is_study") val periodIsStudy: Boolean? = null
)

data class EpguLessonDto(
    @SerializedName("lesson_id") val lessonId: String? = null,
    @SerializedName("theme") val theme: String? = null,
    @SerializedName("subject_id") val subjectId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("room") val room: String? = null,
    @SerializedName("start_datetime") val startDatetime: String? = null,
    @SerializedName("end_datetime") val endDatetime: String? = null,
    @SerializedName("is_distant") val isDistant: Boolean? = null,
    @SerializedName("link") val link: String? = null,
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("teacher_id") val teacherId: String? = null,
    @SerializedName("lesson_type") val lessonType: Int? = null,
    @SerializedName("skipping_id") val skippingId: String? = null,
    @SerializedName("skip_date") val skipDate: String? = null,
    @SerializedName("type_value") val typeValue: Int? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null,
    @SerializedName("active") val active: Boolean? = null
)

data class EpguNestedMarkDto(
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("mark_value1") val markValue1: String? = null,
    @SerializedName("mark_value2") val markValue2: String? = null,
    @SerializedName("weight") val weight: String? = null
)

data class EpguMarkDto(
    @SerializedName("marks_id") val marksId: String? = null,
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("period_id") val periodId: String? = null,
    @SerializedName("lesson_id") val lessonId: String? = null,
    @SerializedName("subject_id") val subjectId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("mark_date") val markDate: String? = null,
    @SerializedName("correction_maybe") val correctionMaybe: Int? = null,
    @SerializedName("correction_date") val correctionDate: String? = null,
    @SerializedName("work_kind") val workKind: String? = null,
    @SerializedName("work_name") val workName: String? = null,
    @SerializedName("students_test") val studentsTest: List<EpguNestedMarkDto>? = null,
    @SerializedName("mark_value1") val markValue1: String? = null,
    @SerializedName("mark_value2") val markValue2: String? = null,
    @SerializedName("weight") val weight: String? = null,
    @SerializedName("work_type_value") val workTypeValue: Int? = null,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null
)

data class EpguPeriodMarkDto(
    @SerializedName("class_id") val classId: String? = null,
    @SerializedName("academ_year") val academYear: Int? = null,
    @SerializedName("periods") val periods: List<EpguPeriodMarkItemDto>? = null
)

data class EpguPeriodMarkItemDto(
    @SerializedName("period_id") val periodId: String? = null,
    @SerializedName("period_num") val periodNum: Int? = null,
    @SerializedName("period_type_value") val periodTypeValue: String? = null,
    @SerializedName("period_start_date") val periodStartDate: String? = null,
    @SerializedName("period_end_date") val periodEndDate: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("fact") val fact: String? = null,
    @SerializedName("recent_plan") val recentPlan: String? = null,
    @SerializedName("class_num") val classNum: Int? = null
)

data class EpguYearMarkDto(
    @SerializedName("class_id") val classId: String? = null,
    @SerializedName("academ_year") val academYear: Int? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("fact") val fact: String? = null,
    @SerializedName("recent_plan") val recentPlan: String? = null,
    @SerializedName("final_fact") val finalFact: String? = null
)

data class EpguHomeworkAttachmentDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("size") val size: Double? = null,
    @SerializedName("link") val link: String? = null
)

data class EpguHomeworkMaterialDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("material_name") val materialName: String? = null,
    @SerializedName("active") val active: Boolean? = null,
    @SerializedName("material_url") val materialUrl: String? = null
)

data class EpguHomeworkDto(
    @SerializedName("homeworks_id") val homeworksId: String? = null,
    @SerializedName("subject_id") val subjectId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("plan_ready_date") val planReadyDate: String? = null,
    @SerializedName("issue_lesson_id") val issueLessonId: String? = null,
    @SerializedName("ready_lesson_id") val readyLessonId: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null,
    @SerializedName("additional_content") val additionalContent: List<EpguHomeworkMaterialDto>? = null,
    @SerializedName("materials") val materials: List<EpguHomeworkAttachmentDto>? = null
)

data class EpguAgreeParticipationRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("prn_mark") val prnMark: Boolean = true
)

data class EpguHomeworkCompleteItem(
    @SerializedName("homework_id") val homeworkId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("completed") val completed: Boolean? = null,
    @SerializedName("complete_datetime") val completeDatetime: String? = null
)

data class EpguHomeworkCompleteRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("homeworks") val homeworks: List<Any>
)

// --- Дополнительные Datamart DTO (Школа / Колледж / Статистика / Питание / События / Достижения) ---

data class EpguCollegeLessonDto(
    @SerializedName("lesson_id") val lessonId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("room") val room: String? = null,
    @SerializedName("start_datetime") val startDatetime: String? = null,
    @SerializedName("end_datetime") val endDatetime: String? = null,
    @SerializedName("is_distant") val isDistant: Boolean? = null,
    @SerializedName("link") val link: String? = null,
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("lesson_type") val lessonType: Int? = null,
    @SerializedName("skipping_id") val skippingId: String? = null,
    @SerializedName("skip_date") val skipDate: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null,
    @SerializedName("active") val active: Boolean? = null,
    @SerializedName("room_id") val roomId: String? = null,
    @SerializedName("campus_id") val campusId: String? = null,
    @SerializedName("campus_name") val campusName: String? = null,
    @SerializedName("campus_address") val campusAddress: String? = null,
    @SerializedName("participants_type") val participantsType: String? = null,
    @SerializedName("skip_lesson") val skipLesson: Boolean? = null,
    @SerializedName("skip_respectful") val skipRespectful: Boolean? = null
)

data class EpguCollegeHomeworkDto(
    @SerializedName("homeworks_id") val homeworksId: String? = null,
    @SerializedName("issue_lesson_id") val issueLessonId: String? = null,
    @SerializedName("ready_lesson_id") val readyLessonId: String? = null,
    @SerializedName("issue_date") val issueDate: String? = null,
    @SerializedName("plan_ready_date") val planReadyDate: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("subject_id") val subjectId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("teacher_id") val teacherId: String? = null,
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("lesson_type") val lessonType: Int? = null,
    @SerializedName("materials") val materials: List<EpguHomeworkAttachmentDto>? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null
)

data class EpguCollegeMarkDto(
    @SerializedName("marks_id") val marksId: String? = null,
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("period_id") val periodId: String? = null,
    @SerializedName("lesson_id") val lessonId: String? = null,
    @SerializedName("teacher_id") val teacherId: String? = null,
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("mark_date") val markDate: String? = null,
    @SerializedName("mark_value1") val markValue1: String? = null,
    @SerializedName("work_type_value") val workTypeValue: Int? = null,
    @SerializedName("practic_type") val practicType: String? = null,
    @SerializedName("work_name") val workName: String? = null,
    @SerializedName("work_kind") val workKind: String? = null,
    @SerializedName("correction_maybe") val correctionMaybe: Int? = null,
    @SerializedName("correction_date") val correctionDate: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null
)

data class EpguEventDto(
    @SerializedName("event_id") val eventId: String? = null,
    @SerializedName("college_id") val collegeId: String? = null,
    @SerializedName("group_id") val groupId: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("place") val place: String? = null,
    @SerializedName("start_datetime") val startDatetime: String? = null,
    @SerializedName("end_datetime") val endDatetime: String? = null,
    @SerializedName("link") val link: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("type_value") val typeValue: String? = null,
    @SerializedName("status_code") val statusCode: String? = null,
    @SerializedName("is_mandatory") val isMandatory: Boolean? = null,
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null
)

data class EpguMenuItemDto(
    @SerializedName("id") val id: String? = null,
    @SerializedName("menu_section") val menuSection: String? = null,
    @SerializedName("dish_name") val dishName: String? = null,
    @SerializedName("total_weight") val totalWeight: String? = null,
    @SerializedName("recipe") val recipe: String? = null,
    @SerializedName("price") val price: Double? = null,
    @SerializedName("fat_weight") val fatWeight: Double? = null,
    @SerializedName("protein_weight") val proteinWeight: Double? = null,
    @SerializedName("carbohydrate_weight") val carbohydrateWeight: Double? = null,
    @SerializedName("calories") val calories: Double? = null
)

data class EpguMenuDto(
    @SerializedName("menu_id") val menuId: String? = null,
    @SerializedName("school_id") val schoolId: String? = null,
    @SerializedName("class_id") val classId: String? = null,
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("eating_num") val eatingNum: Int? = null,
    @SerializedName("eating_type") val eatingType: String? = null,
    @SerializedName("discount_type") val discountType: String? = null,
    @SerializedName("items") val items: List<EpguMenuItemDto>? = null
)

data class EpguStatSubjectItemDto(
    @SerializedName("subject_id") val subjectId: String? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("total") val total: String? = null,
    @SerializedName("fivepoint_total") val fivepointTotal: Double? = null
)

data class EpguStatSubjectDto(
    @SerializedName("period_id") val periodId: String? = null,
    @SerializedName("fivepoint_total") val fivepointTotal: Double? = null,
    @SerializedName("student") val student: List<EpguStatSubjectItemDto>? = null
)

data class EpguTeachingStaffItemDto(
    @SerializedName("firstname") val firstName: String? = null,
    @SerializedName("lastname") val lastName: String? = null,
    @SerializedName("patronymic") val patronymic: String? = null,
    @SerializedName("teacher_id") val teacherId: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val name: String? = null
)

data class EpguTeachingStaffDto(
    @SerializedName("teaching_staff") val teachingStaff: List<EpguTeachingStaffItemDto>? = null
)

data class EpguGtoEventDto(
    @SerializedName("uuid_gto") val uuidGto: String? = null,
    @SerializedName("gto_type") val gtoType: String? = null,
    @SerializedName("gto_pass_year") val gtoPassYear: Int? = null,
    @SerializedName("gto_license") val gtoLicense: String? = null,
    @SerializedName("gto_age_level") val gtoAgeLevel: String? = null,
    @SerializedName("gto_pass_organization") val gtoPassOrganization: String? = null
)

data class EpguGtoDto(
    @SerializedName("uin_sp") val uinSp: String? = null,
    @SerializedName("events") val events: List<EpguGtoEventDto>? = null
)

data class EpguVolunteerEventDto(
    @SerializedName("event_id") val eventId: String? = null,
    @SerializedName("event_name") val eventName: String? = null,
    @SerializedName("event_type") val eventType: String? = null,
    @SerializedName("event_verified_hours") val verifiedHours: Double? = null,
    @SerializedName("event_worked_hours") val workedHours: Double? = null,
    @SerializedName("event_date_start") val dateStart: String? = null,
    @SerializedName("event_date_end") val dateEnd: String? = null
)

data class EpguVolunteerDto(
    @SerializedName("event_count") val eventCount: Int? = null,
    @SerializedName("verified_hours") val verifiedHours: Double? = null,
    @SerializedName("worked_hours") val workedHours: Double? = null,
    @SerializedName("events") val events: List<EpguVolunteerEventDto>? = null
)

data class EpguOlympiadEventDto(
    @SerializedName("event_name") val eventName: String? = null,
    @SerializedName("event_achievement") val eventAchievement: String? = null,
    @SerializedName("event_class") val eventClass: String? = null,
    @SerializedName("study_year") val studyYear: String? = null,
    @SerializedName("event_level") val eventLevel: String? = null,
    @SerializedName("event_subject") val eventSubject: String? = null,
    @SerializedName("event_result_id") val eventResultId: String? = null,
    @SerializedName("event_type") val eventType: String? = null
)

data class EpguOlympiadDto(
    @SerializedName("events") val events: List<EpguOlympiadEventDto>? = null
)

// --- REST & CustomServices DTOs ---

data class EpguMarketplaceExtLinkRequest(
    @SerializedName("teacher_oid") val teacherOid: Long? = null,
    @SerializedName("parent_oid") val parentOid: Long? = null,
    @SerializedName("student_oid") val studentOid: Long? = null,
    @SerializedName("kid_id") val kidId: Long? = null,
    @SerializedName("mdm_id") val mdmId: String,
    @SerializedName("external_link") val externalLink: String,
    @SerializedName("has_agreement") val hasAgreement: Boolean? = true
)

data class EpguMarketplaceExtLinkResponse(
    @SerializedName("externalLink") val externalLink: String? = null,
    @SerializedName("errorComment") val errorComment: String? = null
)

data class EpguMarketplaceQrRequest(
    @SerializedName("parent_oid") val parentOid: Long? = null,
    @SerializedName("student_oid") val studentOid: Long? = null,
    @SerializedName("mdm_id") val mdmId: String,
    @SerializedName("kid_id") val kidId: Long? = null,
    @SerializedName("order_link") val orderLink: String,
    @SerializedName("has_agreement") val hasAgreement: Boolean? = true
)

data class EpguMarketplaceQrIdResponse(
    @SerializedName("requestId") val requestId: String? = null
)

data class EpguCustomEventRequest(
    @SerializedName("event_id") val eventId: String? = null,
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("new_interval_id") val newIntervalId: String? = null,
    @SerializedName("create_datetime") val createDatetime: String,
    @SerializedName("start_date") val startDate: String,
    @SerializedName("end_date") val endDate: String,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("name") val name: String,
    @SerializedName("place") val place: String = "",
    @SerializedName("important") val important: Boolean = false,
    @SerializedName("all_day") val allDay: Boolean = false,
    @SerializedName("repeat") val repeat: String? = null,
    @SerializedName("series_id") val seriesId: String? = null,
    @SerializedName("series_edit_type") val seriesEditType: String? = null,
    @SerializedName("original_date") val originalDate: String? = null
)

data class EpguCustomEventDto(
    @SerializedName("event_id") val eventId: String? = null,
    @SerializedName("event_type") val eventType: String? = null,
    @SerializedName("interval_id") val intervalId: String? = null,
    @SerializedName("create_datetime") val createDatetime: String? = null,
    @SerializedName("start_date") val startDate: String? = null,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("place") val place: String? = null,
    @SerializedName("important") val important: Boolean = false,
    @SerializedName("all_day") val allDay: Boolean = false,
    @SerializedName("repeat") val repeat: String? = null,
    @SerializedName("series_id") val seriesId: String? = null
)

data class EpguImportantEventRequest(
    @SerializedName("event_id") val eventId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("event_type") val eventType: String = "custom"
)

data class EpguGeoPermissionStatusDto(
    @SerializedName("code") val code: Int? = null
)

data class EpguGeoDataDto(
    @SerializedName("permission_status") val permissionStatus: EpguGeoPermissionStatusDto? = null,
    @SerializedName("lat") val lat: Double? = null,
    @SerializedName("lon") val lon: Double? = null,
    @SerializedName("address") val address: String? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("actual") val actual: Boolean? = null
)

data class EpguGeoStudentDto(
    @SerializedName("student_id") val studentId: String = "",
    @SerializedName("geo_data") val geoData: EpguGeoDataDto? = null
)

data class EpguGeoTransactionRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("device_id") val deviceId: String
)

data class EpguGeoTransactionResponse(
    @SerializedName("transaction_id") val transactionId: String? = null
)

data class EpguGeoPostRequest(
    @SerializedName("transaction_id") val transactionId: String,
    @SerializedName("timestamp") val timestamp: Long,
    @SerializedName("permission_status") val permissionStatus: Int,
    @SerializedName("lat") val lat: Double? = null,
    @SerializedName("lon") val lon: Double? = null
)

data class EpguTeacherVotingGetResponse(
    @SerializedName("ids") val ids: List<String> = emptyList()
)

data class EpguTeacherVotingPostRequest(
    @SerializedName("teacher_id") val teacherId: String,
    @SerializedName("mdmcode") val mdmCode: String,
    @SerializedName("response_1") val response1: Int,
    @SerializedName("response_2") val response2: Int,
    @SerializedName("response_3") val response3: Int,
    @SerializedName("response_4") val response4: Int,
    @SerializedName("response_5") val response5: Int
)

data class EpguChecklistTaskDto(
    @SerializedName("task_id") val taskId: String? = null,
    @SerializedName("order") val order: Int = 0,
    @SerializedName("task_name") val taskName: String = "",
    @SerializedName("completed") val completed: Boolean = false
)

data class EpguChecklistDto(
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("interval_id") val intervalId: String? = null,
    @SerializedName("checklist_id") val checklistId: String? = null,
    @SerializedName("checklist_name") val checklistName: String? = null,
    @SerializedName("completed") val completed: Boolean = false,
    @SerializedName("private") val isPrivate: Boolean = false,
    @SerializedName("end_date") val endDate: String? = null,
    @SerializedName("tasks") val tasks: List<EpguChecklistTaskDto>? = null
)

data class EpguChecklistRequest(
    @SerializedName("checklist_id") val checklistId: String? = null,
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String? = null,
    @SerializedName("checklist_name") val checklistName: String,
    @SerializedName("private") val isPrivate: Boolean = false,
    @SerializedName("end_date") val endDate: String,
    @SerializedName("tasks") val tasks: List<EpguChecklistTaskDto> = emptyList()
)

data class EpguChecklistCheckRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("checklist_id") val checklistId: String,
    @SerializedName("task_id") val taskId: String? = null,
    @SerializedName("completed") val completed: Boolean
)

data class EpguPushConfigItem(
    @SerializedName("mnemonic") val mnemonic: String = "",
    @SerializedName("name") val name: String = "",
    @SerializedName("group") val group: String? = null,
    @SerializedName("send") val send: Boolean = false
)

data class EpguPushSettingsResponse(
    @SerializedName("UTC_offset") val utcOffset: String? = null,
    @SerializedName("start_time") val startTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("push_config") val pushConfig: List<EpguPushConfigItem>? = null
)

data class EpguPushTimeRequest(
    @SerializedName("UTC_offset") val utcOffset: String,
    @SerializedName("start_time") val startTime: String,
    @SerializedName("end_time") val endTime: String
)

data class EpguPushMnemonicRequest(
    @SerializedName("role") val role: String,
    @SerializedName("mnemonic") val mnemonic: String,
    @SerializedName("send") val send: Boolean
)

data class EpguFeedbackRequest(
    @SerializedName("text") val text: String
)

data class EpguHomeworkReminderRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("plan_ready_date") val planReadyDate: String,
    @SerializedName("reminder_date") val reminderDate: String
)

data class EpguFavoriteSubjectRequest(
    @SerializedName("subject_id") val subjectId: String,
    @SerializedName("student_id") val studentId: String
)

data class EpguLikeRequest(
    @SerializedName("student_id") val studentId: String,
    @SerializedName("interval_id") val intervalId: String,
    @SerializedName("obj_interval_id") val objIntervalId: String,
    @SerializedName("like_datetime") val likeDatetime: String,
    @SerializedName("type") val type: String,
    @SerializedName("ids") val ids: List<String>,
    @SerializedName("chips") val chips: String = "",
    @SerializedName("comment") val comment: String = ""
)

data class EpguCodeFutureResponse(
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("code_future_status") val codeFutureStatus: JsonElement? = null
)

data class EpguDspStatusResponse(
    @SerializedName("student_id") val studentId: String? = null,
    @SerializedName("dsp_register_status") val dspRegisterStatus: Boolean? = null,
    @SerializedName("no_career_guidance") val noCareerGuidance: Boolean? = null
)

interface GosuslugiApiService {
    @GET("api/myschool/v2/auth/student")
    suspend fun getStudents(
        @Query("role") role: String
    ): Response<List<EpguStudentInfoDto>>

    @POST("api/myschool/v1/auth/prn")
    suspend fun agreeParticipation(
        @Body request: EpguAgreeParticipationRequest
    ): Response<Unit>

    @GET("api/myschool/v1/regions")
    suspend fun getRegions(): Response<List<EpguRegionModelDto>>

    @GET("api/nsi/v1/epgu/detectRegion")
    suspend fun detectRegion(): Response<EpguDetectRegionResponse>

    @GET("api/myschool/v1/current_year")
    suspend fun getCurrentYear(): Response<EpguCurrentYearDto>

    @POST("api/myschool/v1/datamart/welcome")
    suspend fun sendWelcome(
        @Body body: EpguWelcomeRequest
    ): Response<okhttp3.ResponseBody>

    @POST("api/myschool/v1/datamart")
    suspend fun fetchDatamart(
        @Body requests: List<EpguDatamartRequest>
    ): Response<List<EpguDatamartResponse>>

    @POST("api/myschool/dsp/v1/achievements")
    suspend fun fetchDspAchievements(
        @Body requests: List<EpguDatamartRequest>
    ): Response<List<EpguDatamartResponse>>

    @GET("api/myschool/dsp/v1/code-future")
    suspend fun getCodeFutureStatus(
        @Query("studentId") studentId: String
    ): Response<EpguCodeFutureResponse>

    @GET("api/myschool/dsp/v1/dsp-status")
    suspend fun getDspStatus(
        @Query("student_id") studentId: String
    ): Response<EpguDspStatusResponse>

    @GET("api/myschool/v2/customservices/{studentId}")
    suspend fun getCustomServices(
        @Path("studentId") studentId: String,
        @Query("intervalId") intervalId: Set<String>,
        @Query("object") obj: List<String>
    ): Response<JsonElement>

    @POST("api/myschool/v1/homework")
    suspend fun completeHomework(
        @Body request: EpguHomeworkCompleteRequest
    ): Response<Unit>

    @POST("api/myschool/v1/marketplace/mobile-ext-link")
    suspend fun getMarketplaceExtLink(
        @Body request: EpguMarketplaceExtLinkRequest
    ): Response<EpguMarketplaceExtLinkResponse>

    @POST("api/myschool/v1/marketplace/qr")
    suspend fun requestMarketplaceQr(
        @Body request: EpguMarketplaceQrRequest
    ): Response<EpguMarketplaceQrIdResponse>

    @GET("api/myschool/v1/marketplace/qr")
    suspend fun pollMarketplaceQr(
        @Query("requestId") requestId: String
    ): Response<ResponseBody>

    @POST("api/myschool/v2/calendar")
    suspend fun createCalendarEvent(
        @Body request: EpguCustomEventRequest
    ): Response<List<EpguCustomEventDto>>

    @PUT("api/myschool/v2/calendar/{eventId}")
    suspend fun updateCalendarEvent(
        @Path("eventId") eventId: String,
        @Body request: EpguCustomEventRequest
    ): Response<List<EpguCustomEventDto>>

    @DELETE("api/myschool/v1/calendar/{studentId}/{intervalId}/{eventId}")
    suspend fun deleteCalendarEvent(
        @Path("studentId") studentId: String,
        @Path("intervalId") intervalId: String,
        @Path("eventId") eventId: String
    ): Response<Unit>

    @DELETE("api/myschool/v2/calendar/{studentId}/{seriesId}/{seriesEditType}/{date}")
    suspend fun deleteCalendarSeries(
        @Path("studentId") studentId: String,
        @Path("seriesId") seriesId: String,
        @Path("seriesEditType") seriesEditType: String,
        @Path("date") date: String
    ): Response<Unit>

    @POST("api/myschool/v1/calendar/important")
    suspend fun markImportantEvent(
        @Body request: EpguImportantEventRequest
    ): Response<Unit>

    @DELETE("api/myschool/v1/calendar/important/{studentId}/{intervalId}/{eventType}/{eventId}")
    suspend fun unmarkImportantEvent(
        @Path("studentId") studentId: String,
        @Path("intervalId") intervalId: String,
        @Path("eventType") eventType: String,
        @Path("eventId") eventId: String
    ): Response<Unit>

    @GET("api/myschool/v1/geolocation")
    suspend fun getGeolocation(
        @Query("studentIds") studentIds: List<String>
    ): Response<List<EpguGeoStudentDto>>

    @POST("api/myschool/v1/geolocation")
    suspend fun postGeolocation(
        @Body request: EpguGeoPostRequest
    ): Response<Unit>

    @POST("api/myschool/v1/geolocation/transaction")
    suspend fun requestGeoTransaction(
        @Body request: EpguGeoTransactionRequest
    ): Response<EpguGeoTransactionResponse>

    @POST("api/myschool/v1/geolocation/{student_id}")
    suspend fun requestGeoStudent(
        @Path("student_id") studentId: String
    ): Response<EpguGeoStudentDto>

    @POST("api/myschool/v1/geolocation/all")
    suspend fun requestGeoAll(): Response<List<EpguGeoStudentDto>>

    @GET("api/myschool/v1/teacher-voting")
    suspend fun getTeacherVoting(): Response<EpguTeacherVotingGetResponse>

    @POST("api/myschool/v1/teacher-voting")
    suspend fun submitTeacherVoting(
        @Body request: EpguTeacherVotingPostRequest
    ): Response<Unit>

    @GET("api/myschool/v1/checklist/{student_id}")
    suspend fun getChecklists(
        @Path("student_id") studentId: String
    ): Response<List<EpguChecklistDto>>

    @POST("api/myschool/v1/checklist")
    suspend fun createChecklist(
        @Body request: EpguChecklistRequest
    ): Response<EpguChecklistDto>

    @PUT("api/myschool/v1/checklist")
    suspend fun updateChecklist(
        @Body request: EpguChecklistRequest
    ): Response<EpguChecklistDto>

    @DELETE("api/myschool/v1/checklist/{studentId}/{intervalId}/{checklistId}")
    suspend fun deleteChecklist(
        @Path("studentId") studentId: String,
        @Path("intervalId") intervalId: String,
        @Path("checklistId") checklistId: String
    ): Response<Unit>

    @PUT("api/myschool/v1/checklist/check")
    suspend fun checkChecklistTask(
        @Body request: EpguChecklistCheckRequest
    ): Response<EpguChecklistDto>

    @GET("api/myschool/v1/push-settings")
    suspend fun getPushSettings(
        @Query("role") role: String
    ): Response<EpguPushSettingsResponse>

    @POST("api/myschool/v1/push-settings/time")
    suspend fun updatePushTime(
        @Body request: EpguPushTimeRequest
    ): Response<Unit>

    @POST("api/myschool/v1/push-settings/mnemonic")
    suspend fun updatePushMnemonic(
        @Body request: EpguPushMnemonicRequest
    ): Response<Unit>

    @POST("api/myschool/v1/feedback")
    suspend fun sendFeedback(
        @Body request: EpguFeedbackRequest
    ): Response<Unit>

    @POST("api/myschool/v1/homework-reminder")
    suspend fun createHomeworkReminder(
        @Body request: EpguHomeworkReminderRequest
    ): Response<JsonElement>

    @POST("api/myschool/v1/favorite_subject")
    suspend fun addFavoriteSubject(
        @Body request: EpguFavoriteSubjectRequest
    ): Response<JsonElement>

    @DELETE("api/myschool/v1/favorite_subject/{studentId}/{subjectId}")
    suspend fun removeFavoriteSubject(
        @Path("studentId") studentId: String,
        @Path("subjectId") subjectId: String
    ): Response<Unit>

    @POST("api/myschool/v1/like")
    suspend fun sendLike(
        @Body request: EpguLikeRequest
    ): Response<JsonElement>
}

interface EsiaProfileApiService {
    @GET("esia-rs/api/public/v3/prns/{oid}")
    suspend fun getPersonProfile(
        @Path("oid", encoded = true) oid: String,
        @Query("embed", encoded = true) embed: String = "(contacts.elements)"
    ): Response<EpguEsiaProfileResponse>

    @GET("esia-rs/api/public/v1/pso/{oid}/avt/square")
    suspend fun getAvatarUrl(
        @Path("oid", encoded = true) oid: String
    ): Response<EpguEsiaAvatarResponse>
}

object GosuslugiApiClient {
    private const val BASE_URL = "https://www.gosuslugi.ru/"
    private const val USER_AGENT = "mp_gosuslugi_android_school/5.3.0.486"
    private val dynamicCookies = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun clearCookies() {
        dynamicCookies.clear()
    }

    fun create(sessionManager: SessionManager): GosuslugiApiService {
        val okHttpClient = OkHttpClient.Builder()
            .connectionPool(MeshNetworkClient.okHttpClient.connectionPool)
            .dispatcher(MeshNetworkClient.okHttpClient.dispatcher)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val userId = sessionManager.epguUserId?.trim().orEmpty()
                val sessionId = sessionManager.epguSessionId?.trim().orEmpty()
                val accessToken = sessionManager.epguAccessToken?.trim().orEmpty()

                val cookieMap = LinkedHashMap<String, String>(dynamicCookies)
                // Строго передаём только актуальные u, sp_session, acc_t из SessionManager (как EpguCookieJar в ru.gosuslugi.school)
                if (userId.isNotBlank()) cookieMap["u"] = userId else cookieMap.remove("u")
                if (sessionId.isNotBlank()) cookieMap["sp_session"] = sessionId else cookieMap.remove("sp_session")
                if (accessToken.isNotBlank()) cookieMap["acc_t"] = accessToken else cookieMap.remove("acc_t")

                val origReq = chain.request()
                val builder = origReq.newBuilder()
                    .header("User-Agent", USER_AGENT)

                if (origReq.body != null) {
                    builder.header("Content-Type", "application/json")
                }

                if (cookieMap.isNotEmpty()) {
                    builder.header("Cookie", cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" })
                }

                val req = builder.build()
                val resp = chain.proceed(req)
                for (setCookie in resp.headers("Set-Cookie")) {
                    val pair = setCookie.substringBefore(';').trim()
                    val eqIdx = pair.indexOf('=')
                    if (eqIdx > 0) {
                        val cName = pair.substring(0, eqIdx).trim()
                        val cVal = pair.substring(eqIdx + 1).trim().removeSurrounding("\"")
                        val isDeleted = cVal.isEmpty() || cVal.equals("deleted", ignoreCase = true) || cVal.equals("null", ignoreCase = true)
                        // Никогда не затираем sp_session и acc_t из Set-Cookie (балансировщик при 401/редиректе шлёт пустой sp_session="")
                        if (cName.isNotEmpty() && cName != "sp_session" && cName != "acc_t" && !isDeleted) {
                            dynamicCookies[cName] = cVal
                        }
                    }
                }
                if (!resp.isSuccessful) {
                    val snippet = try {
                        resp.peekBody(512).string().replace("\n", " ")
                    } catch (_: Exception) { "" }
                    ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                        "EPGU_HTTP",
                        "${req.method} ${req.url.encodedPath} -> ${resp.code} $snippet"
                    )
                }
                resp
            }
            .build()

        val gson = GsonBuilder()
            .serializeNulls()
            .setLenient()
            .registerTypeAdapter(
                EpguDatamartRequest::class.java,
                com.google.gson.JsonSerializer<EpguDatamartRequest> { src, _, _ ->
                    com.google.gson.JsonObject().apply {
                        addProperty("obj_type", src.objType)
                        addProperty("student_id", src.studentId)
                        src.intervalId?.takeIf { it.isNotBlank() }?.let { addProperty("interval_id", it) }
                        if (src.hash != null) addProperty("hash", src.hash)
                        else add("hash", com.google.gson.JsonNull.INSTANCE)
                    }
                }
            )
            .create()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(GosuslugiApiService::class.java)
    }

    fun createEsiaProfileApi(sessionManager: SessionManager): EsiaProfileApiService {
        val okHttpClient = OkHttpClient.Builder()
            .connectionPool(MeshNetworkClient.okHttpClient.connectionPool)
            .dispatcher(MeshNetworkClient.okHttpClient.dispatcher)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val accessToken = sessionManager.epguAccessToken.orEmpty()
                val reqBuilder = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                if (accessToken.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $accessToken")
                }
                chain.proceed(reqBuilder.build())
            }
            .build()

        val gson = GsonBuilder().setLenient().create()
        return Retrofit.Builder()
            .baseUrl("https://esia.gosuslugi.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(EsiaProfileApiService::class.java)
    }
}

object GosuslugiIntervalHelper {
    private val ruLocale = Locale("ru", "RU")

    fun intervalIdForDate(date: LocalDate): String {
        val wf = WeekFields.of(ruLocale)
        val week = date.get(wf.weekOfWeekBasedYear())
        val year = date.get(wf.weekBasedYear())
        return "${if (week < 10) "0" else ""}$week$year"
    }

    fun intervalIdsForRange(startDate: LocalDate, endDate: LocalDate): List<String> {
        if (endDate.isBefore(startDate)) return listOf(intervalIdForDate(startDate))
        val result = LinkedHashSet<String>()
        var cursor = startDate
        while (!cursor.isAfter(endDate)) {
            result.add(intervalIdForDate(cursor))
            cursor = cursor.plusDays(1)
        }
        return result.toList()
    }
}

/**
 * Выбор роли (STUDENT / PARENT) и активного обучающегося ЕПГУ по правилам официального клиента.
 */
object EpguStudentSelector {

    fun isLinkedToMdm(s: EpguStudentInfoDto): Boolean =
        !s.mdmId.isNullOrBlank() || !s.mdmUniversalId.isNullOrBlank()

    fun ageYears(s: EpguStudentInfoDto, today: LocalDate = LocalDate.now()): Int? {
        val birth = s.birthDate?.take(10)?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        } ?: return null
        return java.time.Period.between(birth, today).years
    }

    fun isUsableStudent(s: EpguStudentInfoDto, today: LocalDate = LocalDate.now()): Boolean {
        if (s.studentId.isBlank() || s.disabled == true) return false
        val age = ageYears(s, today)
        if (age != null && age < 6) return false
        return isLinkedToMdm(s) ||
            s.regionActive == true ||
            s.collegeRegionActive == true ||
            !s.region.isNullOrBlank() ||
            !s.collegeRegion.isNullOrBlank()
    }

    fun scoreStudent(s: EpguStudentInfoDto, today: LocalDate = LocalDate.now()): Int {
        var score = 0
        if (isLinkedToMdm(s)) score += 16
        if (s.regionActive == true || s.collegeRegionActive == true) score += 8
        val age = ageYears(s, today)
        if (!s.kidId.isNullOrBlank() || (age != null && age < 18)) score += 4
        if (!s.region.isNullOrBlank() || !s.collegeRegion.isNullOrBlank()) score += 2
        if (s.trusted != false) score += 1
        return score
    }

    fun pickBestStudent(
        students: List<EpguStudentInfoDto>,
        savedStudentId: String?,
        today: LocalDate = LocalDate.now()
    ): EpguStudentInfoDto? {
        val usable = students.filter { isUsableStudent(it, today) }
        val bestOverall = usable.maxByOrNull { scoreStudent(it, today) }
        if (!savedStudentId.isNullOrBlank()) {
            val saved = usable.firstOrNull { it.studentId == savedStudentId }
            if (saved != null && (bestOverall == null || isLinkedToMdm(saved) || !isLinkedToMdm(bestOverall))) {
                return saved
            }
        }
        return bestOverall ?: students.firstOrNull { it.disabled != true } ?: students.firstOrNull()
    }

    fun shouldProbeAlternateRole(
        primaryRole: String,
        primarySuccess: Boolean,
        primaryList: List<EpguStudentInfoDto>,
        hadSavedRole: String?,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (!primarySuccess || primaryList.isEmpty()) return true
        if (hadSavedRole == null) return true
        if (primaryList.none { isUsableStudent(it, today) }) return true
        // Если для STUDENT нет mdm_id/mdm_universal_id (в т.ч. родитель, сохранённый в старом билде),
        // обязательно проверяем PARENT, чтобы не застрять на взрослом профиле.
        return primaryRole == "STUDENT" && primaryList.none(::isLinkedToMdm)
    }

    fun shouldSwitchToAlternateRole(
        primaryRole: String,
        primarySuccess: Boolean,
        primaryList: List<EpguStudentInfoDto>,
        altSuccess: Boolean,
        altList: List<EpguStudentInfoDto>,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (!altSuccess || altList.isEmpty()) return false
        if (!primarySuccess || primaryList.isEmpty()) return true
        val primaryUsable = primaryList.filter { isUsableStudent(it, today) }
        val altUsable = altList.filter { isUsableStudent(it, today) }
        if (primaryUsable.isEmpty()) {
            return altUsable.isNotEmpty() || altList.any { it.disabled != true }
        }
        if (primaryRole == "STUDENT") {
            val primaryHasMdm = primaryUsable.any(::isLinkedToMdm)
            if (primaryHasMdm) return false
            if (altUsable.any(::isLinkedToMdm)) return true
            val allPrimaryAdults = primaryList.all { (ageYears(it, today) ?: 0) >= 18 }
            if (allPrimaryAdults && altList.any { it.disabled != true }) return true
            val primaryHasActiveRegion = primaryUsable.any { it.regionActive == true || it.collegeRegionActive == true }
            if (!primaryHasActiveRegion && altUsable.isNotEmpty()) return true
        }
        return false
    }
}
