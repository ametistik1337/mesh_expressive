package ru.mesh.expressive.data.remote

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.*
import ru.mesh.expressive.data.model.CorePeriodsScheduleWrapperDTO
import ru.mesh.expressive.data.model.WorkbookLatestWorkDto
import ru.mesh.expressive.data.model.WorkbookPeriodDto
import ru.mesh.expressive.data.model.WorkbookSubjectDto
import ru.mesh.expressive.data.model.WorkbookSubjectWorkDto
import ru.mesh.expressive.data.model.WorkbookWorkDetailDto

// ======================== Колледж МЭШ (СПО) DTOs ========================

data class StudentCardSchoolDTO(
    @SerializedName("name") val name: String? = null,
    @SerializedName("founder_name") val founderName: String? = null
)

data class StudentCardDTO(
    @SerializedName("last_name") val lastName: String? = null,
    @SerializedName("first_name") val firstName: String? = null,
    @SerializedName("middle_name") val middleName: String? = null,
    @SerializedName("student_card_number") val studentCardNumber: String? = null,
    @SerializedName("student_card_issue_date") val studentCardIssueDate: String? = null,
    @SerializedName("student_card_valid_until") val studentCardValidUntil: String? = null,
    @SerializedName("education_form_name") val educationFormName: String? = null,
    @SerializedName("education_level_name") val educationLevelName: String? = null,
    @SerializedName("class_level_name") val classLevelName: String? = null,
    @SerializedName("profession_specialty_name") val professionSpecialtyName: String? = null,
    @SerializedName("enrollment_order_number") val enrollmentOrderNumber: String? = null,
    @SerializedName("enrollment_order_date") val enrollmentOrderDate: String? = null,
    @SerializedName("school") val school: StudentCardSchoolDTO? = null
)

data class StudentCardQrDTO(
    @SerializedName("qr_code") val qrCode: String? = null,
    @SerializedName("qr_url") val qrUrl: String? = null,
    @SerializedName("expires_at") val expiresAt: String? = null,
    @SerializedName("ttl_seconds") val ttlSeconds: Int? = null
)

data class AttestationMarkDTO(
    @SerializedName("final_mark_id") val finalMarkId: Long? = null,
    @SerializedName("value") val value: Int? = null,
    @SerializedName("attested") val attested: Boolean? = null,
    @SerializedName("grade_system_type") val gradeSystemType: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("academic_debt") val academicDebt: Boolean? = null,
    @SerializedName("academic_debt_final_mark_id") val academicDebtFinalMarkId: Long? = null,
    @SerializedName("is_good_reason") val isGoodReason: Boolean? = null
)

data class AttestationSubjectDTO(
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("hours") val hours: Int? = null,
    @SerializedName("mark") val mark: AttestationMarkDTO? = null,
    @SerializedName("date") val date: String? = null,
    @SerializedName("teachers") val teachers: List<String>? = null,
    @SerializedName("theme") val theme: String? = null
)

data class AttestationFormDTO(
    @SerializedName("attestation_form_name") val attestationFormName: String? = null,
    @SerializedName("subjects") val subjects: List<AttestationSubjectDTO>? = null
)

data class AttestationSemesterDTO(
    @SerializedName("academic_year_id") val academicYearId: Int? = null,
    @SerializedName("attestation_periods_id") val attestationPeriodsId: Long? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("attestation_forms") val attestationForms: List<AttestationFormDTO>? = null
)

data class AttestationYearDTO(
    @SerializedName("academic_year_name") val academicYearName: String? = null,
    @SerializedName("class_level_name") val classLevelName: String? = null,
    @SerializedName("class_level_id") val classLevelId: Int? = null,
    @SerializedName("academic_year_id") val academicYearId: Int? = null,
    @SerializedName("is_current_year") val isCurrentYear: Boolean? = null
)

data class AttestationGiaFormDTO(
    @SerializedName("subject_id") val subjectId: Long? = null,
    @SerializedName("subject_name") val subjectName: String? = null,
    @SerializedName("mark") val mark: AttestationMarkDTO? = null,
    @SerializedName("exam_commission_chairman_name") val examCommissionChairmanName: String? = null,
    @SerializedName("supervisor_name") val supervisorName: String? = null,
    @SerializedName("theme") val theme: String? = null,
    @SerializedName("defense_date") val defenseDate: String? = null,
    @SerializedName("exam_date") val examDate: String? = null,
    @SerializedName("order_date") val orderDate: String? = null,
    @SerializedName("exam_protocol_id") val examProtocolId: Long? = null
)

data class AttestationDiplomaDTO(
    @SerializedName("commission_decision_date") val commissionDecisionDate: String? = null,
    @SerializedName("issue_date") val issueDate: String? = null,
    @SerializedName("qualification_name") val qualificationName: String? = null,
    @SerializedName("registration_number") val registrationNumber: String? = null
)

data class AttestationGiaDTO(
    @SerializedName("academic_year_id") val academicYearId: Int? = null,
    @SerializedName("gia_forms") val giaForms: List<AttestationGiaFormDTO>? = null,
    @SerializedName("diploma") val diploma: AttestationDiplomaDTO? = null
)

data class AttestationResponseDTO(
    @SerializedName("semesters") val semesters: List<AttestationSemesterDTO>? = null,
    @SerializedName("years") val years: List<AttestationYearDTO>? = null,
    @SerializedName("gia") val gia: AttestationGiaDTO? = null
)

data class CompilationMaterialDTO(
    @SerializedName("id") val id: Long? = null,
    @SerializedName("uuid") val uuid: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("business_type") val businessType: String? = null,
    @SerializedName("business_type_name") val businessTypeName: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("author") val author: String? = null,
    @SerializedName("rating") val rating: Double? = null,
    @SerializedName("view_count") val viewCount: Int? = null,
    @SerializedName("icon_url") val iconUrl: String? = null,
    @SerializedName("full_cover_url") val fullCoverUrl: String? = null,
    @SerializedName("launch_url") val launchUrl: String? = null
)

data class CompilationGroupDTO(
    @SerializedName("groupValue") val groupValue: String? = null,
    @SerializedName("materials") val materials: List<CompilationMaterialDTO>? = null
)

data class CompilationsResponseDTO(
    @SerializedName("data") val data: List<CompilationGroupDTO>? = null,
    @SerializedName("meta") val meta: JsonElement? = null
)

// ======================== Москва и ФГИС (Общие расширенные DTOs) ========================

data class StudentWorkCreateRequest(
    @SerializedName("lesson_schedule_item_id") val lessonScheduleItemId: Long,
    @SerializedName("student_profile_id") val studentProfileId: Long,
    @SerializedName("work_type") val workType: String = "INDEPENDENT_WORK",
    @SerializedName("variant") val variant: Int? = null
)

data class StudentWorkVariantRequest(
    @SerializedName("variant") val variant: Int? = null
)

data class StudentWorkTokenDTO(
    @SerializedName("token") val token: String? = null,
    @SerializedName("file_link") val fileLink: String? = null,
    @SerializedName("file_uuid") val fileUuid: String? = null
)

data class StudentWorkFileItem(
    @SerializedName("file_uuid") val fileUuid: String,
    @SerializedName("file_name") val fileName: String? = null,
    @SerializedName("order_number") val orderNumber: Int? = null,
    @SerializedName("size") val size: Long? = null,
    @SerializedName("extension") val extension: String? = null,
    @SerializedName("deleted") val deleted: Boolean? = null
)

data class StudentWorkFilesAttachRequest(
    @SerializedName("files") val files: List<StudentWorkFileItem>
)

data class AeLeaveGroupNotificationRequest(
    @SerializedName("id") val id: Long,
    @SerializedName("student_profile_id") val studentProfileId: Long,
    @SerializedName("author_id") val authorId: Long,
    @SerializedName("reason_id") val reasonId: Int
)

data class AeStorageAccessRequest(
    @SerializedName("student_profile_id") val studentProfileId: Long,
    @SerializedName("parent_profile_id") val parentProfileId: Long,
    @SerializedName("file_uuid") val fileUuid: String? = null
)

data class CertificateCreateRequest(
    @SerializedName("organizationId") val organizationId: Long,
    @SerializedName("studentId") val studentId: String,
    @SerializedName("isAcadem") val isAcadem: Boolean = false
)

// ======================== Retrofit-сервисы ========================

interface MeshCollegeIsppApi {
    @GET("api/profeducation/family/ispp/v1/visits")
    suspend fun getCollegeVisits(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familypom",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("contract_id") contractId: String,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<VisitListResponseDTO>
}

interface MeshEjCoreExtendedApi {
    @GET("{ejPrefix}/core/family/v1/periods_schedules")
    suspend fun getCorePeriodsSchedules(
        @Path("ejPrefix", encoded = true) ejPrefix: String = "api/ej",
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Query("student_profile_id") studentProfileId: Long
    ): Response<List<CorePeriodsScheduleWrapperDTO>>

    @GET("api/ej/core/family/v1/academic_years")
    suspend fun getAcademicYears(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("Accept-Language") acceptLanguage: String = "ru",
        @Header("X-Mes-RoleId") roleId: String? = null,
        @Header("X-Skip-Unauth-Notify") skipUnauthNotify: String? = null,
        @Header("X-Force-Subsystem") forceSubsystem: String? = null,
        @Header("X-Skip-Profeducation-Rewrite") skipProfeducationRewrite: String? = null
    ): Response<JsonElement>

    @GET("api/ej/core/family/v1/academic_years")
    suspend fun getAcademicYearsByProfileStr(
        @Header("Authorization") token: String,
        @Header("profile-id") profileId: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile",
        @Header("Accept-Language") acceptLanguage: String = "ru",
        @Header("X-Mes-RoleId") roleId: String? = null
    ): Response<JsonElement>

    @GET("api/ej/core/family/v1/training_camp")
    suspend fun getTrainingCamp(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("client-type") clientType: String = "diary-mobile"
    ): Response<JsonElement>

    @GET("api/ej/core/family/v1/nonattendance_reasons")
    suspend fun getNonattendanceReasons(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("ae_only") aeOnly: Boolean = false
    ): Response<JsonElement>

    @GET("api/ej/core/family/v1/teacher_profiles")
    suspend fun getTeacherProfiles(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("school_id") schoolId: Long? = null,
        @Query("class_unit_id") classUnitId: Long? = null,
        @Query("academic_year_id") academicYearId: Long? = null,
        @Query("types") types: String = "teacher",
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 50
    ): Response<JsonElement>

    @GET("api/ej/psychology/v1/studentPsychologist")
    suspend fun getStudentPsychologist(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("schoolIntegrationId") schoolIntegrationId: String? = null
    ): Response<JsonElement>

    @POST("api/ej/psychology/v1/psychologistRequests")
    suspend fun createPsychologistRequest(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("schoolIntegrationId") schoolIntegrationId: String? = null,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<JsonElement>
}

interface MeshStudentWorkApi {
    @POST("{ejPrefix}/attachments/v1/student_work")
    suspend fun createStudentWork(
        @Path("ejPrefix", encoded = true) ejPrefix: String = "api/ej",
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Body body: StudentWorkCreateRequest
    ): Response<JsonElement>

    @PUT("{ejPrefix}/attachments/v1/student_work/{student_work_id}/variant")
    suspend fun updateStudentWorkVariant(
        @Path("ejPrefix", encoded = true) ejPrefix: String = "api/ej",
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Path("student_work_id") studentWorkId: Long,
        @Body body: JsonObject
    ): Response<Unit>

    @POST("{ejPrefix}/attachments/v1/files/by_student_work/{student_work_id}/storage_access")
    suspend fun getStudentWorkStorageAccess(
        @Path("ejPrefix", encoded = true) ejPrefix: String = "api/ej",
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Path("student_work_id") studentWorkId: Long
    ): Response<StudentWorkTokenDTO>

    @POST("{ejPrefix}/attachments/v1/files/by_student_work/{student_work_id}")
    suspend fun attachStudentWorkFiles(
        @Path("ejPrefix", encoded = true) ejPrefix: String = "api/ej",
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Path("student_work_id") studentWorkId: Long,
        @Body body: StudentWorkFilesAttachRequest
    ): Response<JsonElement>
}

interface MeshAdditionalServicesApi {
    @GET("api/additional_education/v1/ae_groups")
    suspend fun getAdditionalEducationGroups(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("student_ids") studentIds: String,
        @Query("include_fake_group") includeFakeGroup: Boolean = false
    ): Response<JsonElement>

    @POST("api/additional_education/v1/ae_leave_group_notifications")
    suspend fun sendAeLeaveNotification(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Body body: AeLeaveGroupNotificationRequest
    ): Response<Unit>

    @POST("api/additional_education/v1/ae_attachments/storage_access")
    suspend fun getAeStorageAccess(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("method") method: String,
        @Query("storage") storage: String,
        @Body body: AeStorageAccessRequest
    ): Response<JsonElement>

    @GET("api/education_books/v1/issued_materials")
    suspend fun getIssuedBooks(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("personId") personId: String
    ): Response<JsonElement>

    @GET("api/certificates/family/v1/certificates")
    suspend fun getCertificates(
        @Header("Authorization") token: String,
        @Query("studentId") studentId: String,
        @Query("limit") limit: Int = 20,
        @Query("offset") offset: Int = 0,
        @Query("requestDateFrom") requestDateFrom: String? = null
    ): Response<JsonElement>

    @GET("api/certificates/family/v1/certificates/{certificateId}")
    suspend fun getCertificateDetails(
        @Header("Authorization") token: String,
        @Path("certificateId") certificateId: String
    ): Response<JsonElement>

    @GET("api/certificates/family/v1/certificates/statuses")
    suspend fun getCertificateStatuses(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @POST("api/certificates/family/v1/certificates")
    suspend fun createCertificate(
        @Header("Authorization") token: String,
        @Body body: CertificateCreateRequest
    ): Response<JsonElement>

    @PATCH("api/certificates/family/v1/certificates/{certificateId}/hardcopy")
    suspend fun requestCertificateHardcopy(
        @Header("Authorization") token: String,
        @Path("certificateId") certificateId: String
    ): Response<Unit>

    @GET("api/pass/entrances/v1/status")
    suspend fun getEntrancesStatus(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("personId") personId: String
    ): Response<JsonElement>

    @GET("api/claims/v1/violation/last")
    suspend fun getLastClaimViolation(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp"
    ): Response<JsonElement>

    @Multipart
    @POST("api/claims/v1/violation")
    suspend fun sendClaimViolation(
        @Header("Authorization") token: String,
        @Header("Profile-id") profileId: Long,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Part parts: List<MultipartBody.Part>
    ): Response<JsonElement>

    @GET("api/consents/consents")
    suspend fun getConsents(
        @Header("Authorization") token: String,
        @Query("person_ids") personIds: String,
        @Query("offset") offset: Int = 0,
        @Query("limit") limit: Int = 50
    ): Response<JsonElement>

    @GET("api/consents/permission_status")
    suspend fun getConsentsPermissionStatus(
        @Header("Authorization") token: String,
        @Query("person_ids") personIds: String
    ): Response<JsonElement>

    @POST("api/consents/parent_consent_status")
    suspend fun updateParentConsentStatus(
        @Header("Authorization") token: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>

    @GET("api/persondata/v1/persons/{personId}")
    suspend fun getPersonData(
        @Header("Authorization") token: String,
        @Path("personId") personId: String,
        @Header("X-Mes-Subsystem") subsystem: String? = null
    ): Response<JsonElement>

    @GET("api/fos/v1/url")
    suspend fun getFosUrl(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @GET("api/aupd/v2/external-partners/check-for-max-user")
    suspend fun checkMaxPartnerUser(
        @Header("Authorization") token: String,
        @Query("person_id") personId: String
    ): Response<JsonElement>

    @GET("api/aupd/v2/external-partners/check-for-vk-user")
    suspend fun checkVkPartnerUser(
        @Header("Authorization") token: String,
        @Query("person_id") personId: String
    ): Response<JsonElement>

    @GET("api/nsi/dictionaries/v1/credit_organizations")
    suspend fun getCreditOrganizations(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @GET("api/nsi/dictionaries/v1/GAMIFICATION_PARTNER")
    suspend fun getGamificationPartners(
        @Header("Authorization") token: String
    ): Response<JsonElement>
}

interface MeshMessagesAndKnowledgeApi {
    @GET("api/instantmessages/v1/feed")
    suspend fun getMessagesFeed(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("page") page: Int = 1,
        @Query("npp") npp: Int = 20,
        @Query("filter") filterJson: String? = null
    ): Response<JsonElement>

    @GET("api/instantmessages/v1/count_new")
    suspend fun getMessagesNewCount(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("role_id") roleId: Int = 1,
        @Query("filter") filterJson: String? = null
    ): Response<JsonElement>

    @GET("api/instantmessages/v1/count_new_important")
    suspend fun getMessagesNewImportantCount(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("filter") filterJson: String? = null
    ): Response<JsonElement>

    @GET("api/knowledge_skill/v1/mastery")
    suspend fun getKnowledgeMastery(
        @Header("Authorization") token: String,
        @Query("personId") personId: String,
        @Query("groupId") groupId: String
    ): Response<JsonElement>

    @GET("api/knowledge_skill/v1/subjects")
    suspend fun getKnowledgeSubjects(
        @Header("Authorization") token: String
    ): Response<JsonElement>

    @GET("api/lrs/v2/results")
    suspend fun getLrsResults(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("context") context: String,
        @Query("size") size: Int = 50,
        @Query("page") page: Int = 0
    ): Response<JsonElement>

    @GET("api/sfp/service/v1/summaries")
    suspend fun getSfpSummaries(
        @Header("Authorization") token: String,
        @Query("studentId") studentId: String,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<JsonElement>

    @GET("api/sfp/service/v1/summaries/{summaryId}")
    suspend fun getSfpSummaryDetails(
        @Header("Authorization") token: String,
        @Path("summaryId") summaryId: String
    ): Response<JsonElement>

    @GET("api/notifications/usersettings/v1/user/setting")
    suspend fun getNotificationSettings(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("mail_target_id") mailTargetId: String = "6"
    ): Response<JsonElement>

    @PUT("api/notifications/usersettings/v1/user/setting/{user_setting_id}")
    suspend fun updateNotificationSetting(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Path("user_setting_id") userSettingId: Long,
        @Query("is_subscribed") isSubscribed: Boolean,
        @Query("time_to") timeTo: String? = null
    ): Response<Unit>

    @GET("api/usersettings/v1")
    suspend fun getUserSettings(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("name") name: String,
        @Query("subsystem_id") subsystemId: Int = 1,
        @Query("client_id") clientId: String? = null
    ): Response<JsonElement>

    @PUT("api/usersettings/v1")
    suspend fun updateUserSettings(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Query("name") name: String,
        @Query("subsystem_id") subsystemId: Int = 1,
        @Query("client_id") clientId: String? = null,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): Response<Unit>
}

interface MeshWorkbookApi {
    @GET("api/ej/workbook/v1/workBook/latest")
    suspend fun getLatestWorks(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null,
        @Query("personId") personId: String
    ): Response<List<WorkbookLatestWorkDto>>

    @GET("api/ej/workbook/v1/workBook/periods")
    suspend fun getPeriods(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null
    ): Response<List<WorkbookPeriodDto>>

    @GET("api/ej/workbook/v1/workBook/subjects/all")
    suspend fun getSubjects(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null,
        @Query("personId") personId: String
    ): Response<List<WorkbookSubjectDto>>

    @GET("api/ej/workbook/v1/workbook/subjects/all")
    suspend fun getSubjectsCollege(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familypom",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null,
        @Query("personId") personId: String
    ): Response<List<WorkbookSubjectDto>>

    @GET("api/ej/workbook/v1/workBook/subjects/{subject_id}")
    suspend fun getSubjectWorks(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null,
        @Path("subject_id") subjectId: Long,
        @Query("personId") personId: String,
        @Query("startDate") startDate: String,
        @Query("endDate") endDate: String
    ): Response<List<WorkbookSubjectWorkDto>>

    @GET("api/ej/workbook/v1/workBook/work")
    suspend fun getWorkDetail(
        @Header("Authorization") token: String,
        @Header("X-Mes-Subsystem") subsystem: String = "familymp",
        @Header("x-mes-roleid") roleId: String? = null,
        @Header("Profile-id") profileId: String? = null,
        @Query("personId") personId: String,
        @Query("workType") workType: String,
        @Query("lessonScheduleItemId") lessonScheduleItemId: Long
    ): Response<WorkbookWorkDetailDto>
}

object MeshExtendedNetworkClient {
    val collegeIsppApi: MeshCollegeIsppApi by lazy {
        MeshNetworkClient.createSchoolService(MeshCollegeIsppApi::class.java)
    }

    val ejCoreExtendedApi: MeshEjCoreExtendedApi by lazy {
        MeshNetworkClient.createSchoolService(MeshEjCoreExtendedApi::class.java)
    }

    val studentWorkApi: MeshStudentWorkApi by lazy {
        MeshNetworkClient.createSchoolService(MeshStudentWorkApi::class.java)
    }

    val additionalServicesApi: MeshAdditionalServicesApi by lazy {
        MeshNetworkClient.createSchoolService(MeshAdditionalServicesApi::class.java)
    }

    val messagesAndKnowledgeApi: MeshMessagesAndKnowledgeApi by lazy {
        MeshNetworkClient.createSchoolService(MeshMessagesAndKnowledgeApi::class.java)
    }

    val workbookApi: MeshWorkbookApi by lazy {
        MeshNetworkClient.createSchoolService(MeshWorkbookApi::class.java)
    }
}
