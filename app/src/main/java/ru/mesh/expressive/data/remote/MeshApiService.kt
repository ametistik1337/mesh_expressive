package ru.mesh.expressive.data.remote

import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import ru.mesh.expressive.data.model.*
import java.util.concurrent.TimeUnit

data class WorksSortingDTO(
    @SerializedName("orderBy")
    val orderBy: String = "publishedAt",
    @SerializedName("direction")
    val direction: String = "DESC"
)

data class WorksSearchRequest(
    @SerializedName("pagination")
    val pagination: PaginationDTO = PaginationDTO(),
    @SerializedName("sorting")
    val sorting: WorksSortingDTO? = null,
    @SerializedName("filters")
    val filters: WorksFiltersDTO = WorksFiltersDTO()
)

data class PaginationDTO(
    @SerializedName("pageNumber")
    val pageNumber: Int = 1,
    @SerializedName("pageSize")
    val pageSize: Int = 20
)

data class WorksFiltersDTO(
    @SerializedName("states")
    val states: List<String> = listOf("ACCESSIBLE"),
    @SerializedName("workTypeIds")
    val workTypeIds: List<Int>? = listOf(0),
    @SerializedName("parallelIds")
    val parallelIds: List<Int>? = null,
    @SerializedName("executionStatuses")
    val executionStatuses: List<String>? = null
)

data class WorksSearchResponse(
    @SerializedName("content")
    val items: List<WorkItem> = emptyList()
)

data class RewardsSearchResponse(
    @SerializedName("content")
    val items: List<RewardItem> = emptyList()
)

data class RewardsSearchRequestBody(
    @SerializedName("pagination")
    val pagination: RewardsPaginationDTO = RewardsPaginationDTO(),
    @SerializedName("filters")
    val filters: RewardsFiltersDTO = RewardsFiltersDTO()
)

data class RewardsPaginationDTO(
    @SerializedName("pageNumber")
    val pageNumber: Int = 1,
    @SerializedName("pageSize")
    val pageSize: Int = 50
)

data class RewardsFiltersDTO(
    @SerializedName("rewardTypes")
    val rewardTypes: List<String> = listOf("GIFT"),
    @SerializedName("statuses")
    val statuses: List<String> = listOf("ACTIVE"),
    @SerializedName("isEmptyHidden")
    val isEmptyHidden: Boolean = true
)

data class WebProfileResponse(
    @SerializedName("profile")
    val profile: WebUserProfile? = null,
    @SerializedName("children")
    val children: List<WebChildData> = emptyList()
)

data class WebUserProfile(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("first_name")
    val firstName: String? = null,
    @SerializedName("last_name")
    val lastName: String? = null,
    @SerializedName("middle_name")
    val middleName: String? = null
)

data class WebChildData(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("first_name")
    val firstName: String? = null,
    @SerializedName("last_name")
    val lastName: String? = null,
    @SerializedName("middle_name")
    val middleName: String? = null,
    @SerializedName("class_name")
    val className: String? = null,
    @SerializedName("class_uid")
    val classUid: String? = null,
    @SerializedName("class_unit_id")
    val classUnitId: Long? = null,
    @SerializedName("class_level_id")
    val classLevelId: Int? = null,
    @SerializedName("school")
    val school: WebSchoolData? = null,
    @SerializedName("contingent_guid")
    val contingentGuid: String? = null,
    @SerializedName("grade_book_number")
    val gradeBookNumber: String? = null,
    @SerializedName("grade_book_date")
    val gradeBookDate: String? = null,
    @SerializedName("profession_specialty_name")
    val professionSpecialtyName: String? = null,
    @SerializedName("profession_specialty_code")
    val professionSpecialtyCode: String? = null
)

data class WebSchoolData(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("global_school_id")
    val globalSchoolId: Long? = null,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("short_name")
    val shortName: String? = null
)

/**
 * Дневное web-расписание `api/family/web/v1/schedule`.
 *
 * В отличие от EventCalendar, здесь у урока есть `lesson.teacher` (ФИО),
 * `lesson.replaced` (замена) и `lesson.is_cancelled` (отмена).
 */
data class WebScheduleResponse(
    @SerializedName("summary") val summary: String? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("activities") val activities: List<WebScheduleActivity>? = null,
    @SerializedName("has_homework") val hasHomework: Boolean? = null
)

data class WebScheduleActivity(
    @SerializedName("type") val type: String? = null,
    @SerializedName("info") val info: String? = null,
    @SerializedName("begin_time") val beginTime: String? = null,
    @SerializedName("end_time") val endTime: String? = null,
    @SerializedName("room_number") val roomNumber: String? = null,
    @SerializedName("room_name") val roomName: String? = null,
    @SerializedName("lesson") val lesson: WebScheduleLesson? = null
)

data class WebScheduleLesson(
    @SerializedName("schedule_item_id") val scheduleItemId: Long? = null,
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("teacher") val teacher: TeacherResponseDTO? = null,
    @SerializedName("replaced") val replaced: Boolean? = null,
    @SerializedName("is_cancelled") val isCancelled: Boolean? = null,
    @SerializedName("is_missed_lesson") val isMissedLesson: Boolean? = null,
    @SerializedName("lesson_type") val lessonType: String? = null
)

data class ClientBalanceResponse(
    @SerializedName("balance")
    val balance: Int? = null,
    @SerializedName("contractId")
    val contractId: Long? = null,
    @SerializedName("clientId")
    val clientId: Any? = null,
    @SerializedName("expenseConstraints")
    val expenseConstraints: ExpenseConstraintsDTO? = null
)

data class ExpenseConstraintsDTO(
    @SerializedName("expenseDayLimit")
    val expenseDayLimit: Double? = null,
    @SerializedName("balanceThreshold")
    val balanceThreshold: Double? = null
)

data class OrdersHistoryResponse(
    @SerializedName("hasNext")
    val hasNext: Boolean = false,
    @SerializedName("orders")
    val orders: List<OrderItemDTO> = emptyList()
)

data class OrderItemDTO(
    @SerializedName("orderId")
    val orderId: Long? = null,
    @SerializedName("orderType")
    val orderType: Int? = null,
    @SerializedName("status")
    val status: Int? = null,
    @SerializedName("onDate")
    val onDate: String? = null,
    @SerializedName("createdAt")
    val createdAt: String? = null,
    @SerializedName("deliveredAt")
    val deliveredAt: String? = null,
    @SerializedName("price")
    val price: Int? = null,
    @SerializedName("totalPrice")
    val totalPrice: Int? = null,
    @SerializedName("items")
    val items: List<OrderSubItemDTO> = emptyList()
)

data class OrderSubItemDTO(
    @SerializedName("complex")
    val complex: ComplexDTO? = null,
    @SerializedName("dish")
    val dish: DishDTO? = null
)

data class ComplexDTO(
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("price")
    val price: Int? = null,
    @SerializedName("amount")
    val amount: Int? = null,
    @SerializedName("allowSelectItems")
    val allowSelectItems: Boolean? = null,
    @SerializedName("complexItems")
    val complexItems: List<ComplexItemDTO>? = null
)

data class ComplexItemDTO(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("price")
    val price: Int? = null,
    @SerializedName("categoryName")
    val categoryName: String? = null,
    @SerializedName("amount")
    val amount: Int? = null
)

data class DishDTO(
    @SerializedName("id")
    val id: Long? = null,
    @SerializedName("name")
    val name: String? = null,
    @SerializedName("price")
    val price: Int? = null,
    @SerializedName("amount")
    val amount: Int? = null,
    @SerializedName("categoryName")
    val categoryName: String? = null
)

data class DayBalanceResponse(
    @SerializedName("items")
    val items: List<MealTransaction> = emptyList()
)

data class AttendanceResponseDTO(
    @SerializedName("attendance")
    val attendance: List<AttendanceDayItemDTO> = emptyList(),
    @SerializedName("days_count")
    val daysCount: Int? = null,
    @SerializedName("year_description")
    val yearDescription: String? = null
)

data class AttendanceDayItemDTO(
    @SerializedName("date")
    val date: String = "",
    @SerializedName("summary")
    val summary: String? = null,
    @SerializedName("notified")
    val notified: Boolean? = null,
    @SerializedName("reason_id")
    val reasonId: Int? = null,
    @SerializedName("is_system")
    val isSystem: Boolean? = null,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("parent_profile_id")
    val parentProfileId: Long? = null,
    @SerializedName("lessons")
    val lessons: List<AttendanceLessonItemDTO> = emptyList()
)

data class AttendanceLessonItemDTO(
    @SerializedName("subject_id")
    val subjectId: Long? = null,
    @SerializedName("subject_name")
    val subjectName: String? = null,
    @SerializedName("bell_id")
    val bellId: Long? = null,
    @SerializedName("notified")
    val notified: Boolean? = null,
    @SerializedName("reason_id")
    val reasonId: Int? = null,
    @SerializedName("schedule_item_id")
    val scheduleItemId: Long? = null,
    @SerializedName("description")
    val description: String? = null,
    @SerializedName("lesson_education_type")
    val lessonEducationType: String? = null,
    @SerializedName("health_status")
    val healthStatus: String? = null,
    @SerializedName("begin_time")
    val beginTime: String? = null,
    @SerializedName("end_time")
    val endTime: String? = null
)

data class EmiasMedicalRecommendationDTO(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("date")
    val date: String = "",
    @SerializedName("student_profile_id")
    val studentProfileId: Long = 0L,
    @SerializedName("subject_ids")
    val subjectIds: List<Long> = emptyList(),
    @SerializedName("type")
    val type: String = "SICK"
)

interface MeshFamilyWebApi {
    @GET("profile")
    suspend fun getProfile(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long = 0L,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Header("Authorization") bearerToken: String? = null,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null
    ): Response<WebProfileResponse>

    @GET("attendance")
    suspend fun getAttendance(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Header("Authorization") bearerToken: String? = null
    ): Response<AttendanceResponseDTO>

    @GET("homeworks/short")
    suspend fun getHomeworksShort(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("sort_column") sortColumn: String = "date",
        @Query("sort_direction") sortDirection: String = "asc",
        @Header("Authorization") bearerToken: String? = null
    ): Response<HomeworksShortResponseDTO>

    @GET("homeworks")
    suspend fun getHomeworks(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Header("Client-Type") clientType: String = "web",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Header("Authorization") bearerToken: String? = null
    ): Response<WebHomeworksResponseDTO>

    @GET("marks")
    suspend fun getMarks(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Header("Cache-Control") cacheControl: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): Response<MarksResponseDTO>

    @GET("subject_marks/short")
    suspend fun getSubjectMarksShort(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Header("Cache-Control") cacheControl: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): Response<SubjectMarksShortResponseDTO>

    @GET("subject_marks/for_subject")
    suspend fun getSubjectMarksForSubject(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Query("subject_id") subjectId: Long,
        @Header("Cache-Control") cacheControl: String? = null,
        @Header("Authorization") bearerToken: String? = null
    ): Response<SubjectMarksForSubjectResponseDTO>

    @GET("periods_schedules")
    suspend fun getPeriodsSchedules(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Header("Authorization") bearerToken: String? = null
    ): Response<List<PeriodScheduleItemDTO>>

    /**
     * Дневное web-расписание. Нужно для ФИО учителя, `replaced` и
     * `is_cancelled`: EventCalendar эти поля не отдаёт.
     */
    @GET("schedule")
    suspend fun getSchedule(
        @Header("Auth-Token") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familyweb",
        @Header("X-Mes-RoleId") roleId: String = "1",
        @Header("Profile-Type") profileType: String = "student",
        @Query("student_id") studentId: Long,
        @Query("date") date: String,
        @Header("Authorization") bearerToken: String? = null
    ): Response<WebScheduleResponse>
}

data class ProfileInfoItemDTO(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("type")
    val type: String? = null
)

interface MeshProfileInfoApi {
    @GET("api/ej/acl/v1/mod-acl/users/profile_info")
    suspend fun getProfileInfo(
        @Header("Authorization") bearerToken: String,
        @Header("Auth-Token") authToken: String,
        @Header("Partner-Source-Id") partnerSourceId: String = "MOBILE",
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<List<ProfileInfoItemDTO>>

    @GET("api/profeducation/acl/v1/mod-acl/users/profile_info")
    suspend fun getCollegeProfileInfo(
        @Header("Authorization") bearerToken: String,
        @Header("Auth-Token") authToken: String,
        @Header("Partner-Source-Id") partnerSourceId: String = "MOBILE",
        @Header("x-mes-subsystem") subsystem: String = "familypom"
    ): Response<List<ProfileInfoItemDTO>>
}

interface MeshEmiasApi {
    @GET("api/ej/core/family/v1/emias_medical_recommendations")
    suspend fun getEmiasMedicalRecommendations(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("Profile-Id") profileId: Long = 0L,
        @Query("person_ids") personIds: String? = null,
        @Query("class_unit_id") classUnitId: Long? = null,
        @Query("student_profile_id") studentProfileId: Long? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50
    ): Response<List<EmiasMedicalRecommendationDTO>>

    @GET("api/ej/core/family/v1/school_settings/rounding_limits")
    suspend fun getRoundingLimits(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("Profile-Id") profileId: Long = 0L,
        @Query("student_id") studentId: Long? = null
    ): Response<RoundingLimitsDTO>
}

data class VisitListResponseDTO(
    @SerializedName("payload")
    val payload: List<DateVisitsDTO> = emptyList()
)

data class DateVisitsDTO(
    @SerializedName("date")
    val date: String = "",
    @SerializedName("visits")
    val visits: List<VisitItemDTO> = emptyList()
)

data class VisitItemDTO(
    @SerializedName("in")
    val timeIn: String? = null,
    @SerializedName("out")
    val timeOut: String? = null,
    @SerializedName("duration")
    val duration: String? = null,
    @SerializedName("isIncomplete")
    val isIncomplete: Boolean? = false
)

interface MeshEntrancesApi {
    @GET("api/pass/entrances/v1/visit_durations")
    suspend fun getVisitDurations(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("Profile-Id") profileId: Long = 0L,
        @Query("personId") personId: String,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<VisitListResponseDTO>
}

data class MeshAvatarDTO(
    @SerializedName("id")
    val id: Long = 0L,
    @SerializedName("url")
    val url: String = "",
    @SerializedName("default")
    val isDefault: Boolean = false
)

interface MeshAvatarApi {
    @GET("api/avatarmanagement/v1/{userUuid}")
    suspend fun getAvatars(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("userUuid") userUuid: String
    ): Response<List<MeshAvatarDTO>>

    @Multipart
    @POST("api/avatarmanagement/v1/{userUuid}")
    suspend fun uploadAvatar(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("userUuid") userUuid: String,
        @Part file: MultipartBody.Part,
        @Part("is_default") isDefault: RequestBody
    ): Response<MeshAvatarDTO>

    @DELETE("api/avatarmanagement/v1/{userUuid}/{avatarId}")
    suspend fun deleteAvatar(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("userUuid") userUuid: String,
        @Path("avatarId") avatarId: Long
    ): Response<Unit>

    @PATCH("api/avatarmanagement/v1/{userUuid}/{avatarId}")
    suspend fun setDefaultAvatar(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("userUuid") userUuid: String,
        @Path("avatarId") avatarId: Long,
        @Query("is_default") isDefault: Boolean = true
    ): Response<Unit>
}

interface MeshFamilyMobileApi {
    @GET("profile")
    suspend fun getMobileProfile(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Auth-Token") forceAuthToken: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<WebProfileResponse>

    @GET("attendance")
    suspend fun getAttendance(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<AttendanceResponseDTO>

    @GET("lesson_schedule_items")
    suspend fun getLessonScheduleItems(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("person_id") personId: String,
        @Query("date") date: String,
        @Query("subject_id") subjectId: Long? = null,
        @Query("group_id") groupId: Long? = null
    ): Response<List<LessonScheduleItemResponseDTO>>

    @GET("lesson_schedule_items/{lesson_id}")
    suspend fun getLessonScheduleItemDetails(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("lesson_id") lessonId: Long,
        @Query("student_id") studentId: Long,
        @Query("person_id") personId: String,
        @Query("type") type: String = "PLAN"
    ): Response<LessonDetailDTO>

    @GET("homeworks/short")
    suspend fun getHomeworksShort(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("sort_column") sortColumn: String = "date",
        @Query("sort_direction") sortDirection: String = "asc"
    ): Response<HomeworksShortResponseDTO>

    @POST("homeworks/{homework_entry_student_id}/done")
    suspend fun markHomeworkDone(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("homework_entry_student_id") homeworkId: Long,
        @Query("type") type: String = "OO"
    ): Response<Unit>

    @DELETE("homeworks/{homework_entry_student_id}/done")
    suspend fun markHomeworkUndone(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("homework_entry_student_id") homeworkId: Long,
        @Query("type") type: String = "OO"
    ): Response<Unit>

    @GET("marks")
    suspend fun getMarks(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String,
        @Header("Cache-Control") cacheControl: String? = null,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<MarksResponseDTO>

    @GET("marks/{markId}")
    suspend fun getMarkDetails(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("markId") markId: Long,
        @Query("person_id") personId: String
    ): Response<DetailedMarkResponseDTO>

    @GET("subject_marks/short")
    suspend fun getSubjectMarksShort(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Header("Cache-Control") cacheControl: String? = null
    ): Response<SubjectMarksShortResponseDTO>

    @GET("subject_marks/for_subject")
    suspend fun getSubjectMarksForSubject(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("subject_id") subjectId: Long,
        @Header("Cache-Control") cacheControl: String? = null
    ): Response<SubjectMarksForSubjectResponseDTO>

    @GET("periods_schedules")
    suspend fun getPeriodsSchedules(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<List<PeriodScheduleItemDTO>>

    @Multipart
    @POST("homeworks/{homework_entry_student_id}/attachment")
    suspend fun uploadHomeworkAttachment(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("homework_entry_student_id") homeworkEntryStudentId: Long,
        @Query("type") lessonType: String = "lesson",
        @Part file: MultipartBody.Part
    ): Response<okhttp3.ResponseBody>

    @DELETE("homeworks/{homework_entry_student_id}/attachment")
    suspend fun deleteHomeworkAttachment(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("homework_entry_student_id") homeworkEntryStudentId: Long,
        @Query("attachment_ids") attachmentIds: Long,
        @Query("type") lessonType: String = "lesson"
    ): Response<okhttp3.ResponseBody>

    @GET("student-card")
    suspend fun getStudentCard(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long = 0L,
        @Header("x-mes-subsystem") subsystem: String = "familypom",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long
    ): Response<StudentCardDTO>

    @POST("student-card/qr")
    suspend fun createStudentCardQr(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long = 0L,
        @Header("x-mes-subsystem") subsystem: String = "familypom",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long
    ): Response<StudentCardQrDTO>

    @GET("final_marks/v2")
    suspend fun getFinalMarksV2(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("person_id") personId: String? = null,
        @Query("academic_year_id") academicYearId: Int? = null,
        @Query("is_year_marks_only") isYearMarksOnly: Boolean? = null,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<com.google.gson.JsonElement>

    @GET("notifications/search")
    suspend fun getNotificationsFeed(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long
    ): Response<com.google.gson.JsonElement>

    @GET("attestation")
    suspend fun getAttestation(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familypom",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("attestation_forms") attestationForms: List<String>,
        @Query("academic_year_id") academicYearId: Int? = null,
        @Query("is_current_year") isCurrentYear: Boolean? = null
    ): Response<AttestationResponseDTO>

    @Streaming
    @GET("attestation/file")
    suspend fun getAttestationFile(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familypom",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("person_id") personId: String,
        @Query("school_id") schoolId: Long
    ): Response<okhttp3.ResponseBody>

    @GET("schedule/short")
    suspend fun getScheduleShort(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("dates") dates: String,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<com.google.gson.JsonElement>

    @GET("school_info")
    suspend fun getSchoolInfo(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long,
        @Query("school_id") schoolId: Long,
        @Query("class_unit_id") classUnitId: Long? = null
    ): Response<com.google.gson.JsonElement>

    @POST("attendance/v2")
    suspend fun postAttendanceV2(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<com.google.gson.JsonElement>

    @GET("gia_applications")
    suspend fun getGiaApplications(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_id") studentId: Long
    ): Response<com.google.gson.JsonElement>

    @GET("settings")
    suspend fun getMobileSettings(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("person_ids") personIds: String
    ): Response<com.google.gson.JsonElement>
}

interface MeshEventCalendarApi {
    @GET("api/events")
    suspend fun getEvents(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("x-mes-role") role: String = "student",
        @Query("person_ids") personIds: String,
        @Query("begin_date") beginDate: String,
        @Query("end_date") endDate: String,
        @Query("expand") expand: String = "homework,materials,marks",
        @Query("with_replacement_groups") withReplacementGroups: Boolean = true,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<EventCalendarResponse>

    @GET("api/events/{id}")
    suspend fun getEventById(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("x-mes-role") role: String = "student",
        @Path("id") eventId: Long,
        @Query("source") source: String? = null
    ): Response<EventCalendarItemDTO>

    @GET("api/events/schedule/pdf")
    suspend fun getSchedulePdf(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("x-mes-role") role: String = "student",
        @Query("begin_date") beginDate: String,
        @Query("end_date") endDate: String,
        @Query("source_types") sourceTypes: String? = null,
        @Query("person_ids") personIds: String,
        @Query("fio") fio: String? = null
    ): Response<okhttp3.ResponseBody>
}

interface MeshRatingApi {
    @GET("rank/class")
    suspend fun getClassRank(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("personId") personId: String,
        @Query("classUnitId") classUnitId: Long?,
        @Query("date") date: String,
        @Query("subjectId") subjectId: Long? = null
    ): Response<List<ClassRankPersonItem>>

    @GET("rank/rankShort")
    suspend fun getRatingShort(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "mobile",
        @Query("personId") personId: String,
        @Query("beginDate") beginDate: String,
        @Query("endDate") endDate: String
    ): Response<RatingInfo>

    @GET("rank/subjects")
    suspend fun getSubjectsRank(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("personId") personId: String,
        @Query("date") date: String
    ): Response<com.google.gson.JsonElement>

    @GET("rank/subjectsDynamics")
    suspend fun getSubjectsDynamics(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("personId") personId: String,
        @Query("subjectId") subjectId: Long,
        @Query("date") date: String
    ): Response<com.google.gson.JsonElement>
}

interface MeshGamificationApi {
    @GET("profiles")
    suspend fun getGamificationProfile(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("personId") personId: String
    ): Response<GamificationProfile>

    @POST("rewards/system_gift")
    suspend fun claimSystemGift(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile"
    ): Response<Unit>

    @POST("profiles/{profileId}/works/search")
    suspend fun searchWorks(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Body request: WorksSearchRequest = WorksSearchRequest()
    ): Response<WorksSearchResponse>

    @GET("profiles/{profileId}/works/{workId}")
    suspend fun getWorkDetails(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<WorkItem>

    @POST("profiles/{profileId}/works/{workId}")
    suspend fun joinWork(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<Unit>

    @PATCH("profiles/{profileId}/works/{workId}/points")
    suspend fun updateWorkPoints(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") gamificationProfileId: String,
        @Path("workId") workId: String
    ): Response<Unit>

    @POST("rewards/search")
    suspend fun searchRewards(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body request: RewardsSearchRequestBody = RewardsSearchRequestBody()
    ): Response<RewardsSearchResponse>

    @POST("persons/rating")
    suspend fun getPersonsRating(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body request: PersonsRatingRequestBody
    ): Response<PersonsRatingResponse>

    @POST("persons/search")
    suspend fun getPersonsSearch(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body request: PersonsSearchFilterBody
    ): Response<List<PersonSearchItem>>

    @POST("classes/search")
    suspend fun searchClasses(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body request: ClassesSearchRequestBody
    ): Response<List<SchoolClassSearchItem>>

    @GET("persons")
    suspend fun getPersonByGamificationId(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("gamificationId") gamificationId: String
    ): Response<PersonSearchItem>

    @POST("profiles/{profileId}/rewards/{rewardId}")
    suspend fun sendRewardGift(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") senderProfileId: String,
        @Path("rewardId") rewardId: String,
        @Body request: SendRewardGiftRequest
    ): Response<Unit>

    @POST("profiles/{profileId}/rewards")
    suspend fun getProfileRewards(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("profileId") profileIdPath: String,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Body request: ProfileRewardsRequestBody = ProfileRewardsRequestBody()
    ): Response<ProfileRewardsResponse>
}

interface MeshPartnerLaunchApi {
    @GET
    suspend fun launchPartnerHomework(
        @retrofit2.http.Url url: String,
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("material_id") materialId: String,
        @Query("work_id") workId: String? = null
    ): Response<okhttp3.ResponseBody>
}

interface MeshMealsApi {
    @GET("clients/balance")
    suspend fun getBalance(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("clientIds") clientIds: String
    ): Response<List<ClientBalanceResponse>>

    @GET("orders")
    suspend fun getOrders(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("clientId") clientId: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("limit") limit: Int? = null,
        @Query("orderType") orderType: List<Int>? = null,
        @Query("status") status: List<Int>? = null
    ): Response<OrdersHistoryResponse>

    @GET("menu/complexes")
    suspend fun getComplexMenu(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("clientId") clientId: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("withPreorder") withPreorder: String = "in"
    ): Response<com.google.gson.JsonElement>

    @GET("menu/buffet")
    suspend fun getBuffetMenu(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("clientId") clientId: String,
        @Query("from") from: String,
        @Query("to") to: String,
        @Query("withFoodbox") withFoodbox: String = "in"
    ): Response<com.google.gson.JsonElement>

    @GET("/api/meals/v2/menu/complexes")
    suspend fun getComplexMenuV2(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("onDate") onDate: String,
        @Query("personId") personId: String
    ): Response<com.google.gson.JsonElement>

    @GET("/api/meals/v2/menu/buffet")
    suspend fun getBuffetMenuV2(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("onDate") onDate: String,
        @Query("personId") personId: String
    ): Response<com.google.gson.JsonElement>
}

data class AdditionalMaterialsRequest(
    @SerializedName("materials") val materials: List<MaterialRequestItem>
)

data class MaterialRequestItem(
    @SerializedName("uuid") val uuid: String,
    @SerializedName("selected_mode") val selectedMode: String = "learn",
    @SerializedName("purpose") val purpose: String = "for_lesson",
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null
)

data class AdditionalMaterialsResponse(
    @SerializedName("additional_materials") val additionalMaterials: List<AdditionalMaterialGroupWrapper>? = null
)

data class AdditionalMaterialGroupWrapper(
    @SerializedName("purpose") val purpose: String? = null,
    @SerializedName("material_groups") val materialGroups: List<MaterialGroupItem>? = null
)

data class MaterialGroupItem(
    @SerializedName("selected_mode") val selectedMode: String? = null,
    @SerializedName("homework_entry_student_id") val homeworkEntryStudentId: Long? = null,
    @SerializedName("materials") val materials: List<DetailedMaterialItem>? = null
)

data class DetailedMaterialItem(
    @SerializedName("uuid") val uuid: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("type_name") val typeName: String? = null,
    @SerializedName("urls") val urls: List<LessonMaterialUrlDTO>? = null,
    @SerializedName("action_name") val actionName: String? = null,
    @SerializedName("action_id") val actionId: Int? = null
)

interface MeshMaterialsApi {
    @POST("api/family/materials/v1/additional_materials")
    suspend fun getAdditionalMaterials(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("x-mes-globalroleid") globalRoleId: String = "2",
        @Body body: AdditionalMaterialsRequest
    ): Response<AdditionalMaterialsResponse>

    @POST("api/family/materials/v1/additional_materials/count")
    suspend fun getAdditionalMaterialsCount(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Body body: AdditionalMaterialsRequest
    ): Response<com.google.gson.JsonElement>

    @GET("api/family/materials/v1/compilations")
    suspend fun getCompilations(
        @Header("Authorization") token: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("x-mes-globalroleid") globalRoleId: String = "1",
        @Query("lesson_id") lessonId: Long,
        @Query("student_profile_id") studentProfileId: Long,
        @Query("date") date: String? = null,
        @Query("class_level_ids") classLevelIds: String? = null,
        @Query("subject_ids") subjectIds: String? = null
    ): Response<CompilationsResponseDTO>

    @GET("api/family/materials/v1/profeducation/compilations")
    suspend fun getProfeducationCompilations(
        @Header("Authorization") token: String,
        @Header("x-mes-subsystem") subsystem: String = "familypom",
        @Header("x-mes-globalroleid") globalRoleId: String = "32",
        @Query("lesson_id") lessonId: Long,
        @Query("student_profile_id") studentProfileId: Long,
        @Query("date") date: String? = null,
        @Query("class_level_ids") classLevelIds: String? = null,
        @Query("subject_ids") subjectIds: String? = null
    ): Response<CompilationsResponseDTO>

    @GET("api/family/materials/v1/material_selections")
    suspend fun getMaterialSelections(
        @Header("Authorization") token: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("x-mes-globalroleid") globalRoleId: String = "1",
        @Query("student_profile_id") studentProfileId: Long? = null,
        @Query("class_level_ids") classLevelIds: String? = null,
        @Query("subject_ids") subjectIds: String? = null
    ): Response<com.google.gson.JsonElement>
}

object MeshNetworkClient {
    private const val BASE_FAMILY_WEB = "https://school.mos.ru/api/family/web/v1/"
    private const val BASE_FAMILY_MOBILE = "https://school.mos.ru/api/family/mobile/v1/"
    private const val BASE_EVENT_CALENDAR = "https://school.mos.ru/api/eventcalendar/v1/"
    private const val BASE_GAMIFICATION = "https://school.mos.ru/api/gamification/v1/"
    private const val BASE_RATING = "https://school.mos.ru/api/ej/rating/v1/"
    private const val BASE_MEALS = "https://school.mos.ru/api/food/meals/v3/"
    private const val BASE_SOFT_SKILLS = "https://school.mos.ru/api/soft_skills/v1/"
    private const val BASE_CIRCLES = "https://school.mos.ru/api/circles/family/v1/"
    private const val BASE_ADDITIONAL_EDUCATION = "https://school.mos.ru/api/additional_education/v1/"

    private object SkipUnauthNotifyTag
    private object RetryAttemptTag

    data class TokenRefreshOutcome(
        val newToken: String?,
        val shouldNotifyUnauthorized: Boolean,
        val networkError: Boolean = false
    )

    internal const val REFRESH_403_COOLDOWN_MS = 1_800_000L

    var onUnauthorizedListener: (() -> Unit)? = null
    var currentAuthTokenProvider: (() -> String?)? = null
    var synchronousTokenRefresher: ((failedToken: String?, is403Refresh: Boolean) -> TokenRefreshOutcome)? = null

    @Volatile
    private var lastUnauthorizedNotifyMs: Long = 0L

    @Volatile
    private var last403RefreshMs: Long = 0L

    fun resetAuthState() {
        lastUnauthorizedNotifyMs = 0L
        last403RefreshMs = 0L
    }

    internal fun isAuthOrRefreshPath(path: String): Boolean {
        return path.endsWith("/v3/token/refresh") ||
            path.endsWith("/v2/token/refresh") ||
            path.contains("/v3/auth/") ||
            path.startsWith("/v1/token/") ||
            path.startsWith("/.well-known/jwks") ||
            path.contains("/sps/oauth/")
    }

    internal fun isCoreDiaryEndpoint(path: String): Boolean {
        val normalizedPath = path.removePrefix("/api/profeducation")
        return normalizedPath.startsWith("/api/family/mobile/v1/profile") ||
            normalizedPath.startsWith("/api/family/web/v1/profile") ||
            normalizedPath.startsWith("/api/family/mobile/v1/marks") ||
            normalizedPath.startsWith("/api/family/mobile/v1/schedule") ||
            normalizedPath.startsWith("/api/family/mobile/v1/homeworks") ||
            normalizedPath.startsWith("/api/family/mobile/v1/lesson_schedule_items") ||
            normalizedPath.startsWith("/api/family/mobile/v1/subject_marks") ||
            path.startsWith("/api/ej/workbook/") ||
            path.startsWith("/api/profeducation/workbook/")
    }

    internal fun is403RefreshCandidatePath(path: String): Boolean {
        return path.startsWith("/api/family/mobile/") ||
            path.startsWith("/api/profeducation/family/mobile/") ||
            path.startsWith("/api/family/web/")
    }

    internal fun shouldAttemptTokenRefreshOnResponse(
        statusCode: Int,
        path: String,
        hasAuthHeader: Boolean,
        hasSkipUnauthTag: Boolean,
        isAlreadyRetried: Boolean,
        tokenExpiredLocally: Boolean,
        last403RefreshMs: Long,
        nowMs: Long
    ): Boolean {
        if (!hasAuthHeader || hasSkipUnauthTag || isAlreadyRetried || isAuthOrRefreshPath(path)) {
            return false
        }
        return when (statusCode) {
            401 -> true
            403 -> is403RefreshCandidatePath(path) && (
                tokenExpiredLocally ||
                    last403RefreshMs == 0L ||
                    (nowMs - last403RefreshMs) >= REFRESH_403_COOLDOWN_MS
                )
            else -> false
        }
    }

    internal fun extractRequestRawToken(request: okhttp3.Request): String? {
        val raw = request.header("Authorization") ?: request.header("Auth-Token") ?: return null
        val cleaned = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(raw)
        return cleaned.takeIf { it.isNotBlank() }
    }

    internal fun rebuildRequestWithToken(
        request: okhttp3.Request,
        newToken: String,
        markRetried: Boolean
    ): okhttp3.Request {
        val clean = ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(newToken)
        val builder = request.newBuilder()
        if (request.header("Authorization") != null) {
            builder.header("Authorization", "Bearer $clean")
        }
        if (request.header("Auth-Token") != null) {
            builder.header("Auth-Token", clean)
        }
        if (markRetried) {
            builder.tag(RetryAttemptTag::class.java, RetryAttemptTag)
        }
        return builder.build()
    }

    private val regionHostInterceptor = okhttp3.Interceptor { chain ->
        val newRequest = applyRegionAndAuthHeaders(
            request = chain.request(),
            region = RegionRegistry.currentRegion,
            collegeRoleId = RegionRegistry.collegeRoleId
        )
        chain.proceed(newRequest)
    }

    internal fun computeRowLimit(profileId: Long, studentId: Long): String {
        var sum = 0
        for (ch in profileId.toString()) {
            if (ch.isDigit()) sum += ch - '0'
        }
        if (studentId > 0L) {
            for (ch in studentId.toString()) {
                if (ch.isDigit()) sum += ch - '0'
            }
        }
        return sum.toString()
    }

    internal fun applyRegionAndAuthHeaders(
        request: okhttp3.Request,
        region: RegionConfig = RegionRegistry.currentRegion,
        collegeRoleId: String = RegionRegistry.collegeRoleId
    ): okhttp3.Request {
        val url = request.url
        val targetHost = region.apiHost

        var urlChanged = false
        val urlBuilder = url.newBuilder()

        if (url.host == "school.mos.ru" && targetHost != "school.mos.ru") {
            urlBuilder.host(targetHost)
            urlChanged = true
        }

        val skipProfeducationRewrite = request.header("X-Skip-Profeducation-Rewrite") == "1" ||
            RegionRegistry.collegeUseDirectFamilyMobile

        if (region.isCollege) {
            val encodedPath = url.encodedPath
            when {
                encodedPath.startsWith("/api/ej/") && !skipProfeducationRewrite -> {
                    urlBuilder.encodedPath(encodedPath.replaceFirst("/api/ej/", "/api/profeducation/"))
                    urlChanged = true
                }
                encodedPath.startsWith("/api/family/mobile/") && !skipProfeducationRewrite -> {
                    urlBuilder.encodedPath(encodedPath.replaceFirst("/api/family/mobile/", "/api/profeducation/family/mobile/"))
                    urlChanged = true
                }
                encodedPath.startsWith("/api/eventcalendar/") && !skipProfeducationRewrite -> {
                    urlBuilder.encodedPath(encodedPath.replaceFirst("/api/eventcalendar/", "/api/profeducation/eventcalendar/"))
                    urlChanged = true
                }
                encodedPath.startsWith("/api/family/ispp/") -> {
                    urlBuilder.encodedPath(encodedPath.replaceFirst("/api/family/ispp/", "/api/profeducation/family/ispp/"))
                    urlChanged = true
                }
                encodedPath == "/api/family/materials/v1/compilations" -> {
                    urlBuilder.encodedPath("/api/family/materials/v1/profeducation/compilations")
                    urlChanged = true
                }
            }
        }

        val reqBuilder = request.newBuilder()
        var reqChanged = false
        val finalUrl = if (urlChanged) {
            urlBuilder.build().also {
                reqBuilder.url(it)
                reqChanged = true
            }
        } else {
            url
        }

        if (request.header("X-Skip-Unauth-Notify") != null) {
            reqBuilder.removeHeader("X-Skip-Unauth-Notify")
            reqBuilder.tag(SkipUnauthNotifyTag::class.java, SkipUnauthNotifyTag)
            reqChanged = true
        }

        if (request.header("X-Skip-Profeducation-Rewrite") != null) {
            reqBuilder.removeHeader("X-Skip-Profeducation-Rewrite")
            reqChanged = true
        }
        val forceAuthTokenHeader = request.header("X-Force-Auth-Token")
        val forceSubsystemHeader = request.header("X-Force-Subsystem")
        if (forceAuthTokenHeader != null) {
            reqBuilder.removeHeader("X-Force-Auth-Token")
            reqChanged = true
        }
        if (forceSubsystemHeader != null) {
            reqBuilder.removeHeader("X-Force-Subsystem")
            reqChanged = true
        }

        val path = finalUrl.encodedPath
        val isFamilyMobilePath = path.startsWith("/api/family/mobile/") ||
            path.startsWith("/api/profeducation/family/mobile/")
        val effectiveMobileSubsystem = when {
            !forceSubsystemHeader.isNullOrBlank() -> forceSubsystemHeader
            region.isCollege && isFamilyMobilePath -> RegionRegistry.collegeMobileSubsystemOverride
            else -> null
        }
        if (effectiveMobileSubsystem != null) {
            reqBuilder.removeHeader("X-Mes-Subsystem")
            reqBuilder.removeHeader("x-mes-subsystem")
            reqBuilder.addHeader("X-Mes-Subsystem", effectiveMobileSubsystem)
            reqChanged = true
        } else if (region.mesSubsystem != "familymp") {
            val currentSubsystem = request.header("X-Mes-Subsystem") ?: request.header("x-mes-subsystem")
            if (currentSubsystem == "familymp" || (currentSubsystem == "familyweb" && !path.startsWith("/api/family/web/"))) {
                reqBuilder.removeHeader("X-Mes-Subsystem")
                reqBuilder.removeHeader("x-mes-subsystem")
                reqBuilder.addHeader("X-Mes-Subsystem", region.mesSubsystem)
                reqChanged = true
            }
        }

        val isEjOrProfCore = path.startsWith("/api/ej/core/family/") || path.startsWith("/api/profeducation/core/family/")
        val isWorkbookOrAttachmentsPath = path.startsWith("/api/ej/workbook/") ||
            path.startsWith("/api/profeducation/workbook/") ||
            path.startsWith("/api/ej/attachments/") ||
            path.startsWith("/api/profeducation/attachments/")
        if (region.isCollege && !path.contains("/acl/") && !path.startsWith("/api/family/web/") && request.header("X-Mes-RoleId") == null) {
            reqBuilder.addHeader("X-Mes-RoleId", collegeRoleId)
            reqChanged = true
        } else if (region.isMoscowRegion && !region.isCollege && (isFamilyMobilePath || isEjOrProfCore || isWorkbookOrAttachmentsPath) && request.header("X-Mes-RoleId") == null) {
            reqBuilder.addHeader("X-Mes-RoleId", if (collegeRoleId == "2") "2" else "1")
            reqChanged = true
        }
        if ((isEjOrProfCore || isWorkbookOrAttachmentsPath) && request.header("Accept-Language") != "ru") {
            reqBuilder.header("Accept-Language", "ru")
            reqChanged = true
        }
        // По официальному schoolApiInstance (dnevnik_3.93.3 / college_mesh) commonHeaders всегда содержат client-type: diary-mobile
        if (isWorkbookOrAttachmentsPath && request.header("client-type") == null) {
            reqBuilder.addHeader("client-type", "diary-mobile")
            reqChanged = true
        }
        if (region.isCollege && path.startsWith("/api/family/materials/") && request.header("x-mes-globalroleid") != collegeRoleId) {
            reqBuilder.header("x-mes-globalroleid", collegeRoleId)
            reqChanged = true
        }

        if (isFamilyMobilePath) {
            val reqBody = request.body
            // Не ставим Content-Type: application/json на не-null пустой POST (например, markHomeworkDone), иначе бэкенд падает с 400/500 при разборе JSON.
            val hasJsonCandidateBody = reqBody == null ||
                (reqBody !is okhttp3.MultipartBody && reqBody.contentLength() != 0L)
            if (request.header("Content-Type") == null && hasJsonCandidateBody) {
                reqBuilder.addHeader("Content-Type", "application/json")
                reqChanged = true
            }
            if (request.header("Accept") == null) {
                reqBuilder.addHeader("Accept", "application/json")
                reqChanged = true
            }
            if (request.header("Accept-Language") != "ru") {
                reqBuilder.header("Accept-Language", "ru")
                reqChanged = true
            }
            if (request.header("x-row-limit") == null) {
                val pid = request.header("Profile-Id")?.toLongOrNull() ?: 0L
                val sid = url.queryParameter("student_id")?.toLongOrNull() ?: 0L
                val rowLimit = if (pid > 0L || sid > 0L) computeRowLimit(pid, sid) else ""
                reqBuilder.addHeader("x-row-limit", rowLimit)
                reqChanged = true
            }
        }

        if (path.startsWith("/api/portfolio/") && request.header("Cookie") == null) {
            reqBuilder.addHeader("Cookie", "aupd_current_role=4:2")
            reqChanged = true
        }

        if (path.contains("/partners/v1/homeworks/launch") && request.header("x-mes-role") == null) {
            reqBuilder.addHeader("x-mes-role", "student")
            reqChanged = true
        }

        val authHeader = request.header("Authorization")
        // В официальных бандлах (dnevnik / college_mesh) для /api/family/mobile/, /api/ej/workbook/, /api/ej/attachments/
        // и /api/profeducation/{core,eventcalendar,ispp,workbook,attachments} передаётся только Authorization: Bearer без Auth-Token.
        val needsAuthToken = path.contains("/acl/") ||
            path.startsWith("/api/family/web/") ||
            path.startsWith("/api/family/materials/") ||
            (path.startsWith("/api/ej/") && !isWorkbookOrAttachmentsPath) ||
            path.startsWith("/api/profeducation/partners/") ||
            path.startsWith("/api/avatarmanagement/") ||
            (region.isCollege && isFamilyMobilePath && (forceAuthTokenHeader == "1" || RegionRegistry.collegeForceAuthToken))
        if (needsAuthToken &&
            authHeader != null &&
            authHeader.startsWith("Bearer ", ignoreCase = true) &&
            request.header("Auth-Token") == null
        ) {
            reqBuilder.addHeader("Auth-Token", authHeader.substring(7).trim())
            reqChanged = true
        }

        return if (reqChanged) reqBuilder.build() else request
    }

    private fun notifyUnauthorizedThrottled(windowMs: Long = 5_000L) {
        val now = System.currentTimeMillis()
        if (now - lastUnauthorizedNotifyMs > windowMs) {
            lastUnauthorizedNotifyMs = now
            onUnauthorizedListener?.invoke()
        }
    }

    private val authInterceptor = okhttp3.Interceptor { chain ->
        var activeRequest = chain.request()
        val path = activeRequest.url.encodedPath
        val skipTag = activeRequest.tag(SkipUnauthNotifyTag::class.java) != null
        val isRetried = activeRequest.tag(RetryAttemptTag::class.java) != null
        var requestToken = extractRequestRawToken(activeRequest)

        if (!skipTag && !isRetried && requestToken != null && !isAuthOrRefreshPath(path)) {
            val storedToken = currentAuthTokenProvider?.invoke()
                ?.let { ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(it) }
                ?.takeIf { it.isNotBlank() }
            if (storedToken != null &&
                storedToken != requestToken &&
                !ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(storedToken)
            ) {
                activeRequest = rebuildRequestWithToken(activeRequest, storedToken, markRetried = false)
                requestToken = storedToken
            } else {
                val effectiveToken = storedToken ?: requestToken
                if (ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(effectiveToken)) {
                    val outcome = synchronousTokenRefresher?.invoke(effectiveToken, false)
                    val refreshed = outcome?.newToken
                        ?.let { ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(it) }
                        ?.takeIf { it.isNotBlank() }
                    if (refreshed != null && refreshed != requestToken) {
                        activeRequest = rebuildRequestWithToken(activeRequest, refreshed, markRetried = false)
                        requestToken = refreshed
                    } else if (outcome?.shouldNotifyUnauthorized == true &&
                        !outcome.networkError &&
                        isCoreDiaryEndpoint(path) &&
                        ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(effectiveToken, leewayMs = 0L)
                    ) {
                        notifyUnauthorizedThrottled()
                    }
                }
            }
        }

        val response = chain.proceed(activeRequest)
        if (!response.isSuccessful && response.code !in 300..399) {
            val snippet = try {
                response.peekBody(512).string().replace("\n", " ")
            } catch (_: Exception) { "" }
            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                "MESH_HTTP",
                "${activeRequest.method} $path -> ${response.code} $snippet"
            )
        }

        val now = System.currentTimeMillis()
        if (response.code == 429) {
            val pauseMs = MeshAntiFraudGuard.recordRateLimit(response.header("Retry-After"), now)
            ru.mesh.expressive.util.RegionDiagnosticsLog.log(
                "ANTIFRAUD",
                "HTTP 429 on $path, pause ${pauseMs / 1000}s (skip refresh)"
            )
            return@Interceptor response
        }
        val tokenForExpiryCheck = requestToken.orEmpty()
        val shouldRefresh = !MeshAntiFraudGuard.isRateLimited(now) && shouldAttemptTokenRefreshOnResponse(
            statusCode = response.code,
            path = path,
            hasAuthHeader = requestToken != null,
            hasSkipUnauthTag = skipTag,
            isAlreadyRetried = isRetried,
            tokenExpiredLocally = tokenForExpiryCheck.isNotEmpty() &&
                ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(tokenForExpiryCheck),
            last403RefreshMs = last403RefreshMs,
            nowMs = now
        )

        if (shouldRefresh) {
            val was403 = response.code == 403
            if (was403) {
                last403RefreshMs = now
            }
            val refresher = synchronousTokenRefresher
            if (refresher != null) {
                val outcome = refresher.invoke(requestToken, was403)
                val freshToken = outcome.newToken
                    ?.let { ru.mesh.expressive.data.local.TokenUtils.normalizeRawToken(it) }
                    ?.takeIf { it.isNotBlank() }
                if (freshToken != null && freshToken != requestToken) {
                    response.close()
                    val retriedRequest = rebuildRequestWithToken(activeRequest, freshToken, markRetried = true)
                    val retryResponse = chain.proceed(retriedRequest)
                    if (retryResponse.code == 401 && isCoreDiaryEndpoint(path)) {
                        notifyUnauthorizedThrottled()
                    }
                    return@Interceptor retryResponse
                } else if (outcome.shouldNotifyUnauthorized &&
                    !outcome.networkError &&
                    isCoreDiaryEndpoint(path) &&
                    !(was403 && !ru.mesh.expressive.data.local.TokenUtils.isJwtExpired(tokenForExpiryCheck, leewayMs = 0L))
                ) {
                    notifyUnauthorizedThrottled()
                }
            } else if (response.code == 401 && isCoreDiaryEndpoint(path)) {
                notifyUnauthorizedThrottled(windowMs = 30_000L)
            }
        }
        response
    }

    private val logging = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(regionHostInterceptor)
        .addInterceptor(authInterceptor)
        .addInterceptor(logging)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = GsonBuilder()
        .setLenient()
        .create()

    val familyWebApi: MeshFamilyWebApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_FAMILY_WEB)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshFamilyWebApi::class.java)
    }

    val familyMobileApi: MeshFamilyMobileApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_FAMILY_MOBILE)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshFamilyMobileApi::class.java)
    }

    val profileInfoApi: MeshProfileInfoApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshProfileInfoApi::class.java)
    }

    val eventCalendarApi: MeshEventCalendarApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_EVENT_CALENDAR)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshEventCalendarApi::class.java)
    }

    val gamificationApi: MeshGamificationApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_GAMIFICATION)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshGamificationApi::class.java)
    }

    val noRedirectOkHttpClient: OkHttpClient by lazy {
        okHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }

    val partnerLaunchApi: MeshPartnerLaunchApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(noRedirectOkHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshPartnerLaunchApi::class.java)
    }

    val ratingApi: MeshRatingApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_RATING)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshRatingApi::class.java)
    }

    val mealsApi: MeshMealsApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_MEALS)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshMealsApi::class.java)
    }

    val emiasApi: MeshEmiasApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshEmiasApi::class.java)
    }

    val entrancesApi: MeshEntrancesApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshEntrancesApi::class.java)
    }

    val avatarApi: MeshAvatarApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshAvatarApi::class.java)
    }

    val materialsApi: MeshMaterialsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshMaterialsApi::class.java)
    }

    val portfolioApi: MeshPortfolioApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshPortfolioApi::class.java)
    }

    val examsApi: MeshExamsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshExamsApi::class.java)
    }

    val uchebnikExamsApi: MeshUchebnikExamsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://uchebnik.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshUchebnikExamsApi::class.java)
    }

    val softSkillsApi: MeshSoftSkillsApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_SOFT_SKILLS)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshSoftSkillsApi::class.java)
    }

    val circlesApi: MeshCirclesApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_CIRCLES)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshCirclesApi::class.java)
    }

    val additionalEducationApi: MeshAdditionalEducationApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_ADDITIONAL_EDUCATION)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(MeshAdditionalEducationApi::class.java)
    }

    fun <T> createSchoolService(serviceClass: Class<T>): T =
        Retrofit.Builder()
            .baseUrl("https://school.mos.ru/")
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(serviceClass)
}

interface MeshPortfolioApi {
    @GET("api/portfolio/app/persons/{personId}/rewards/list")
    suspend fun getRewardsList(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("personId") personGuid: String,
        @Query("size") size: Int = 50
    ): Response<PortfolioRewardResponse>

    @GET("api/portfolio/app/persons/{personId}/events/list")
    suspend fun getEventsList(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("personId") personGuid: String,
        @Query("size") size: Int = 50
    ): Response<PortfolioEventResponse>

    @GET("api/portfolio/app/persons/{personId}/govexams/list")
    suspend fun getGovExamsList(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("personId") personGuid: String
    ): Response<GovExamResponse>

    @GET("api/portfolio/app/persons/{personId}/diagnostic/independent-rating")
    suspend fun getIndependentDiagnosticRating(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("personId") personGuid: String
    ): Response<PortfolioDiagnosticRatingResponse>

    @GET("api/portfolio/app/portfolio/v2/items/{entityType}/{id}")
    suspend fun getPortfolioItemDetails(
        @Header("Authorization") token: String,
        @Header("Profile-Id") profileId: Long,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Path("entityType") entityType: String,
        @Path("id") id: Long
    ): Response<PortfolioItemDetailResponse>
}

interface MeshExamsApi {
    @GET("api/nsicache/v1/egeoge")
    suspend fun getEgeOgeList(
        @Header("Authorization") token: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp"
    ): Response<com.google.gson.JsonElement>

    @GET("api/exam/v1/rest/secure/challenge/stateexam/{materialType}/{materialId}/preview")
    suspend fun getMaterialPreview(
        @Header("Authorization") token: String,
        @Header("x-mes-globalRoleId") profileRoleId: Long = 1L,
        @Path("materialType") materialType: String,
        @Path("materialId") materialId: Long
    ): Response<EgeOgePreviewResponse>
}

interface MeshUchebnikExamsApi {
    @GET("api/nsicache/v1/egeoge")
    suspend fun getEgeOgeList(
        @Header("Authorization") token: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp"
    ): Response<com.google.gson.JsonElement>

    @GET("egeoge/{examId}.json")
    suspend fun getExamTasks(
        @Header("Cache-Control") cacheControl: String = "no-cache",
        @Path("examId") examId: Long
    ): Response<EgeOgeSubjectDetailDTO>

    @GET("egeoge/{examId}/{taskId}.json")
    suspend fun getTaskMaterials(
        @Header("Cache-Control") cacheControl: String = "no-cache",
        @Path("examId") examId: Long,
        @Path("taskId") taskId: Long
    ): Response<EgeOgeTaskMaterialsDTO>
}

interface MeshSoftSkillsApi {
    @GET("periods")
    suspend fun getPeriods(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Query("student_person_id") studentPersonId: String,
        @Query("soft_skills_completed") softSkillsCompleted: Boolean = false
    ): Response<SoftSkillsPeriodsResponseDTO>

    @GET("teacherSubjects/forStudent")
    suspend fun getTeacherSubjectsForStudent(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Query("student_person_id") studentPersonId: String,
        @Query("period_id") periodId: Long
    ): Response<SoftSkillsTeacherSubjectsResponseDTO>

    @GET("survey/teacherSurvey")
    suspend fun getTeacherSurvey(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Query("student_person_id") studentPersonId: String,
        @Query("staff_id") staffId: Long,
        @Query("organization_id") organizationId: Long,
        @Query("period_id") periodId: Long
    ): Response<SoftSkillsTeacherSurveyResponseDTO>

    @GET("survey/studentSurvey")
    suspend fun getStudentSurvey(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Query("student_person_id") studentPersonId: String,
        @Query("organization_id") organizationId: Long,
        @Query("period_id") periodId: Long
    ): Response<SoftSkillsStudentSurveyResponseDTO>

    @GET("survey/questionsAnswers")
    suspend fun getQuestionsAnswers(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Query("parallel") parallel: Int? = null
    ): Response<SoftSkillsQuestionsAnswersResponseDTO>

    @POST("survey")
    suspend fun saveSurvey(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Body body: SoftSkillsSaveSurveyRequestDTO
    ): Response<okhttp3.ResponseBody>

    @DELETE("survey/{id}")
    suspend fun deleteSurvey(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("aid") aid: Long? = null,
        @Path("id") surveyId: Long
    ): Response<okhttp3.ResponseBody>
}

interface MeshCirclesApi {
    @POST("circles")
    suspend fun searchCircles(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Body body: CircleSearchRequest
    ): Response<CircleSearchResponse>

    @GET("circles/ids")
    suspend fun getCirclesByIds(
        @Header("Authorization") token: String,
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Query("ids") ids: Long,
        @Query("excludeScheduleSlots") excludeScheduleSlots: Boolean = false
    ): Response<CircleSearchResponse>
}

interface MeshAdditionalEducationApi {
    @GET("ae_groups")
    suspend fun getAeGroups(
        @Header("Auth-Token") authToken: String,
        @Header("x-mes-subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "mobile",
        @Query("student_id") studentId: Long
    ): Response<com.google.gson.JsonElement>
}
