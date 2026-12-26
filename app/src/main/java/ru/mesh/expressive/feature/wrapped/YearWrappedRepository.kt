package ru.mesh.expressive.feature.wrapped

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.HomeworksShortItemDTO
import ru.mesh.expressive.data.model.MarkByDateItemDTO
import ru.mesh.expressive.data.remote.AttendanceDayItemDTO
import ru.mesh.expressive.data.remote.AttendanceLessonItemDTO
import ru.mesh.expressive.data.remote.DateVisitsDTO
import ru.mesh.expressive.data.remote.EpguCollegeHomeworkDto
import ru.mesh.expressive.data.remote.EpguCollegeLessonDto
import ru.mesh.expressive.data.remote.EpguCollegeMarkDto
import ru.mesh.expressive.data.remote.EpguDatamartRequest
import ru.mesh.expressive.data.remote.EpguDatamartResponse
import ru.mesh.expressive.data.remote.EpguHomeworkDto
import ru.mesh.expressive.data.remote.EpguLessonDto
import ru.mesh.expressive.data.remote.EpguMarkDto
import ru.mesh.expressive.data.remote.GosuslugiIntervalHelper
import ru.mesh.expressive.data.remote.MeshNetworkClient
import ru.mesh.expressive.data.remote.OrderItemDTO
import ru.mesh.expressive.data.remote.RegionRegistry
import ru.mesh.expressive.data.repository.GosuslugiMapper
import ru.mesh.expressive.data.repository.MeshRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val HOURS_REGEX = Regex("(\\d+)\\s*ч")
private val MINUTES_REGEX = Regex("(\\d+)\\s*м")

/**
 * Сборщик полных итогов КАЛЕНДАРНОГО года (1 января — 31 декабря) по API МЭШ.
 *
 * Все запросы выполняются параллельно с ограничением конкурентности и безопасным fallback,
 * чтобы частичная недоступность отдельных эндпоинтов (например, столовая или турникеты в регионах)
 * не ломала генерацию слайдов.
 */
class YearWrappedRepository(
    private val meshRepository: MeshRepository,
    private val sessionManager: SessionManager
) {
    private val ruLocale = Locale("ru")
    private val isoFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", ruLocale)
    private val dayMonthShortFormatter = DateTimeFormatter.ofPattern("d MMM", ruLocale)

    private val monthShortLabels = listOf("Я", "Ф", "М", "А", "М", "И", "И", "А", "С", "О", "Н", "Д")
    private val monthFullNames = listOf(
        "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
        "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
    )

    suspend fun collectCalendarYearWrapped(
        year: Int = YearWrappedAvailability.targetCalendarYear(),
        onProgress: (progress: Float, stage: String) -> Unit = { _, _ -> }
    ): YearWrappedData = withContext(Dispatchers.IO) {
        val profile = meshRepository.studentProfile.value
        val studentName = profile.firstName.ifBlank { "Ученик" }
        val className = profile.className
        val schoolName = profile.schoolName

        val rawToken = sessionManager.authToken?.trim().orEmpty()
        val hasEpguAuth = !sessionManager.epguAccessToken.isNullOrBlank() || !sessionManager.epguSessionId.isNullOrBlank()
        if (!sessionManager.isLoggedIn || (rawToken.isBlank() && !hasEpguAuth)) {
            onProgress(1f, "Готово")
            return@withContext YearWrappedDemoFactory.create(
                year = year,
                studentName = studentName,
                className = className,
                schoolName = schoolName
            )
        }

        val today = LocalDate.now()
        val yearStart = LocalDate.of(year, 9, 1)
        val yearEnd = minOf(LocalDate.of(year + 1, 1, 13), today)

        if (RegionRegistry.currentRegion.isGosuslugiProvider) {
            return@withContext collectEpguYearWrapped(
                year = year,
                studentName = studentName,
                className = className,
                schoolName = schoolName,
                yearStart = yearStart,
                yearEnd = yearEnd,
                onProgress = onProgress
            )
        }

        val bearerToken = if (rawToken.startsWith("Bearer ", ignoreCase = true)) rawToken else "Bearer $rawToken"
        val cleanToken = rawToken.removePrefix("Bearer ").removePrefix("bearer ").trim()
        val profileId = profile.profileId.takeIf { it > 0L }
            ?: sessionManager.profileId.toLongOrNull()
            ?: 0L
        val studentId = profile.id.toLongOrNull()
            ?: profile.personId.takeIf { it > 0L }
            ?: 0L
        val personGuid = profile.contingentGuid
        val subsystem = RegionRegistry.currentRegion.mesSubsystem.ifBlank { "familymp" }
        val fromIso = yearStart.format(isoFormatter)
        val toIso = yearEnd.format(isoFormatter)

        onProgress(0.14f, "Собираем оценки с сентября...")

        val (allMarks, allAttendance, allHomeworks, allVisits, allOrders) = coroutineScope {
            val marksDeferred = async {
                if (studentId <= 0L) return@async emptyList<MarkByDateItemDTO>()
                fetchMarksRange(bearerToken, cleanToken, profileId, studentId, subsystem, fromIso, toIso)
                    .distinctBy { it.id ?: "${it.date}_${it.subjectName}_${it.value}_${it.createdAt}" }
            }

            val attendanceDeferred = async {
                if (studentId <= 0L) return@async emptyList<AttendanceDayItemDTO>()
                fetchAttendanceRange(bearerToken, cleanToken, profileId, studentId, subsystem, fromIso, toIso)
                    .distinctBy { it.date }
            }

            val homeworksDeferred = async {
                if (studentId <= 0L) return@async emptyList<HomeworksShortItemDTO>()
                val chunks = listOf(
                    "$year-09-01" to "$year-10-31",
                    "$year-11-01" to toIso
                ).filter { (from, _) -> LocalDate.parse(from) <= yearEnd }
                chunks.map { (f, t) ->
                    val clampedTo = minOf(LocalDate.parse(t), yearEnd).format(isoFormatter)
                    async { fetchHomeworksRange(bearerToken, cleanToken, profileId, studentId, subsystem, f, clampedTo) }
                }.awaitAll().flatten().distinctBy {
                    it.homeworkEntryStudentId ?: "${it.date}_${it.subjectName}_${it.description}"
                }
            }

            val visitsDeferred = async {
                if (personGuid.isBlank()) return@async emptyList<DateVisitsDTO>()
                fetchYearVisits(bearerToken, profileId, personGuid, yearStart, yearEnd)
            }

            val ordersDeferred = async {
                fetchYearCanteenOrders(bearerToken, year, yearEnd)
            }

            onProgress(0.45f, "Считаем турникеты, домашки и столовую...")
            val marks = marksDeferred.await()
            onProgress(0.75f, "Анализируем ритм и рекорды...")
            val att = attendanceDeferred.await()
            val hws = homeworksDeferred.await()
            val visits = visitsDeferred.await()
            val orders = ordersDeferred.await()
            onProgress(0.92f, "Собираем 20 слайдов твоих итогов...")
            Tuple5(marks, att, hws, visits, orders)
        }

        val effectiveMarks = if (allMarks.isNotEmpty()) {
            allMarks
        } else {
            fallbackMarksFromLoadedSubjects(year)
        }

        val built = aggregateYearWrapped(
            year = year,
            studentName = studentName,
            className = className,
            schoolName = schoolName,
            marks = effectiveMarks,
            attendanceDays = allAttendance,
            homeworks = allHomeworks,
            visits = allVisits,
            orders = allOrders
        )
        onProgress(1f, "Готово")
        built
    }

    private suspend fun fetchMarksRange(
        bearer: String,
        raw: String,
        profileId: Long,
        studentId: Long,
        subsystem: String,
        from: String,
        to: String
    ): List<MarkByDateItemDTO> {
        val mobile = runCatching {
            MeshNetworkClient.familyMobileApi.getMarks(
                token = bearer,
                profileId = profileId,
                subsystem = subsystem,
                clientType = "diary-mobile",
                studentId = studentId,
                from = from,
                to = to
            )
        }.getOrNull()
        val mobileList = mobile?.takeIf { it.isSuccessful }?.body()?.payload.orEmpty()
        android.util.Log.d("YearWrapped", "mobile/marks $from..$to code=${mobile?.code()} size=${mobileList.size}")
        if (mobileList.isNotEmpty()) return mobileList

        val web = runCatching {
            MeshNetworkClient.familyWebApi.getMarks(
                token = raw,
                profileId = profileId,
                studentId = studentId,
                from = from,
                to = to,
                bearerToken = bearer
            )
        }.getOrNull()
        val webList = web?.takeIf { it.isSuccessful }?.body()?.payload.orEmpty()
        android.util.Log.d("YearWrapped", "web/marks $from..$to code=${web?.code()} size=${webList.size}")
        return webList
    }

    /**
     * Запасной источник оценок за прошлый учебный год (янв–июн):
     * `eventCalendarApi.getEvents` фильтрует по постоянному `person_ids` (`contingent_guid`),
     * а не по `student_id` текущего учебного года.
     */
    private suspend fun fetchMarksFromEventsRange(
        bearer: String,
        profileId: Long,
        personGuid: String,
        subsystem: String,
        from: String,
        to: String,
        skipRewrite: String? = null
    ): List<MarkByDateItemDTO> = coroutineScope {
        val start = runCatching { LocalDate.parse(from) }.getOrNull() ?: return@coroutineScope emptyList()
        val end = runCatching { LocalDate.parse(to) }.getOrNull() ?: return@coroutineScope emptyList()
        val chunks = mutableListOf<Pair<LocalDate, LocalDate>>()
        var cursor = start
        while (!cursor.isAfter(end)) {
            val chunkEnd = minOf(cursor.plusDays(27), end)
            chunks.add(cursor to chunkEnd)
            cursor = chunkEnd.plusDays(1)
        }
        val semaphore = Semaphore(4)
        chunks.map { (cFrom, cTo) ->
            async {
                semaphore.withPermit {
                    runCatching {
                        val resp = MeshNetworkClient.eventCalendarApi.getEvents(
                            token = bearer,
                            profileId = profileId,
                            subsystem = subsystem,
                            clientType = "diary-mobile",
                            personIds = personGuid,
                            beginDate = cFrom.format(isoFormatter),
                            endDate = cTo.format(isoFormatter),
                            expand = "marks",
                            skipUnauthNotify = skipRewrite,
                            forceSubsystem = if (skipRewrite == "1") "familymp" else null,
                            skipProfeducationRewrite = skipRewrite
                        )
                        val events = resp.takeIf { it.isSuccessful }?.body()?.response.orEmpty()
                        val firstD = events.firstOrNull()?.startAt?.substringBefore("T")
                        val lastD = events.lastOrNull()?.startAt?.substringBefore("T")
                        android.util.Log.d(
                            "YearWrapped",
                            "events $cFrom..$cTo code=${resp.code()} events=${events.size} first=$firstD last=$lastD"
                        )
                        events.flatMap { ev ->
                            val dateStr = ev.startAt?.substringBefore("T")?.trim().orEmpty()
                            ev.marks.orEmpty().map { m ->
                                MarkByDateItemDTO(
                                    id = m.id,
                                    value = m.value,
                                    weight = m.weight ?: 1.0,
                                    date = dateStr,
                                    subjectName = ev.subjectName,
                                    subjectId = ev.subjectId,
                                    controlFormName = ev.lessonForm?.name,
                                    comment = m.comment,
                                    createdAt = ev.startAt,
                                    isExam = m.isExam,
                                    isPoint = m.isPoint,
                                    pointDate = m.pointDate
                                )
                            }
                        }
                    }.onFailure {
                        android.util.Log.e("YearWrapped", "events $cFrom..$cTo failed", it)
                    }.getOrDefault(emptyList())
                }
            }
        }.awaitAll().flatten()
    }

    /**
     * Официальный раздел «Архив» МЭШ:
     * 1. `GET api/ej/core/family/v1/academic_years` -> находим прошлый учебный год (2025/2026)
     * 2. `GET api/family/mobile/v1/final_marks/v2?academic_year_id=...&person_id=...&student_id=...&is_year_marks_only=false`
     * Из ответа извлекаем итоговые оценки периодов, приходящихся на январь–июнь календарного года.
     */
    private suspend fun fetchArchiveMarksForFirstHalf(
        bearer: String,
        profileId: Long,
        studentId: Long,
        personGuid: String,
        subsystem: String,
        year: Int
    ): List<MarkByDateItemDTO> = runCatching {
        val isCollege = RegionRegistry.currentRegion.isCollege
        val activeBearer = bearer
        val activeProfileId = profileId
        val activeSubsystem = subsystem
        val skipRewrite: String? = null
        val forceSub: String? = null

        // Если текущий регион — Колледж (СПО), сначала пробуем прямой школьный МЭШ (ученик мог быть в школе до сентября)
        if (isCollege) {
            val schoolMarks = tryFetchSchoolH1ViaDirectEj(bearer, profileId, studentId, personGuid, year)
            if (schoolMarks.isNotEmpty()) {
                android.util.Log.d("YearWrapped", "H1 school-direct SUCCESS count=${schoolMarks.size}")
                return@runCatching schoolMarks
            }
            // Также пробуем колледж `academic_years` без Auth-Token (убрали из MeshApiService)
        }

        val ayRespFirst = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.ejCoreExtendedApi.getAcademicYears(
            token = activeBearer,
            profileId = activeProfileId,
            subsystem = activeSubsystem,
            clientType = "diary-mobile",
            acceptLanguage = "ru",
            roleId = "1",
            skipUnauthNotify = "1",
            forceSubsystem = forceSub,
            skipProfeducationRewrite = skipRewrite
        )
        val ayResp = if (ayRespFirst.isSuccessful) {
            ayRespFirst
        } else {
            val err1 = ayRespFirst.errorBody()?.string()?.take(200).orEmpty()
            android.util.Log.d(
                "YearWrapped",
                "archive ay#1 FAIL url=${ayRespFirst.raw().request.url} code=${ayRespFirst.code()} region=${RegionRegistry.currentRegion.name} hdrs=${ayRespFirst.raw().request.headers.names()} err=$err1"
            )
            return@runCatching emptyList()
        }
        val body = ayResp.body() ?: return@runCatching emptyList()
        val arr = when {
            body.isJsonArray -> body.asJsonArray
            body.isJsonObject && body.asJsonObject.has("payload") && body.asJsonObject.get("payload").isJsonArray ->
                body.asJsonObject.getAsJsonArray("payload")
            else -> null
        } ?: return@runCatching emptyList()

        var targetYearId: Int? = null
        var targetYearName = ""
        for (el in arr) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val id = obj.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: continue
            val beginDate = obj.get("begin_date")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val endDate = obj.get("end_date")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val name = obj.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val isCurrent = obj.get("current_year")?.takeIf { !it.isJsonNull }?.asBoolean == true
            val matches = beginDate.startsWith("${year - 1}-") ||
                endDate.startsWith("$year-") ||
                name.contains("${year - 1}") && name.contains("$year")
            if (matches && !isCurrent) {
                targetYearId = id
                targetYearName = name
                break
            }
        }
        if (targetYearId == null) {
            android.util.Log.d("YearWrapped", "archive prev year not found in ${arr.size()} years")
            return@runCatching emptyList()
        }

        val fmResp = MeshNetworkClient.familyMobileApi.getFinalMarksV2(
            token = bearer,
            profileId = profileId,
            subsystem = subsystem,
            clientType = "diary-mobile",
            studentId = studentId,
            personId = personGuid,
            academicYearId = targetYearId,
            isYearMarksOnly = false
        )
        if (!fmResp.isSuccessful) {
            android.util.Log.d("YearWrapped", "archive final_marks/v2 failed ay=$targetYearId code=${fmResp.code()}")
            return@runCatching emptyList()
        }
        val fmObj = fmResp.body()?.takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching emptyList()
        val subjects = fmObj.getAsJsonArray("subjects") ?: return@runCatching emptyList()
        val result = mutableListOf<MarkByDateItemDTO>()
        var syntheticId = -1L

        for (subjEl in subjects) {
            if (!subjEl.isJsonObject) continue
            val subjObj = subjEl.asJsonObject
            val subjectName = subjObj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val subjectId = subjObj.get("id")?.takeIf { !it.isJsonNull }?.asLong
            if (subjectName.isBlank()) continue

            val periods = subjObj.getAsJsonArray("periods")
            var addedForSubject = false
            if (periods != null) {
                for (pEl in periods) {
                    if (!pEl.isJsonObject) continue
                    val pObj = pEl.asJsonObject
                    val finalMark = pObj.get("final_mark")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    if (finalMark.isBlank()) continue
                    val endDate = pObj.get("end_date")?.takeIf { !it.isJsonNull }?.asString?.substringBefore("T").orEmpty()
                    val startDate = pObj.get("start_date")?.takeIf { !it.isJsonNull }?.asString?.substringBefore("T").orEmpty()
                    val pName = pObj.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    val isFirstHalfOfCalendarYear = endDate.startsWith("$year-") ||
                        startDate.startsWith("$year-") ||
                        pName.contains("3") || pName.contains("4") || pName.contains("III") || pName.contains("IV") || pName.contains("2 сем") || pName.contains("2 пол")
                    if (!isFirstHalfOfCalendarYear) continue

                    val dateToUse = when {
                        endDate.startsWith("$year-") -> endDate
                        pName.contains("3") || pName.contains("III") -> "$year-03-20"
                        else -> "$year-05-25"
                    }
                    result.add(
                        MarkByDateItemDTO(
                            id = syntheticId--,
                            value = finalMark,
                            weight = 2.0,
                            date = dateToUse,
                            subjectName = subjectName,
                            subjectId = subjectId,
                            controlFormName = if (pName.isNotBlank()) "Итог ($pName, $targetYearName)" else "Итог периода ($targetYearName)",
                            createdAt = dateToUse,
                            isExam = true,
                            isPoint = false
                        )
                    )
                    addedForSubject = true
                }
            }

            if (!addedForSubject) {
                val yearMark = subjObj.get("year_mark")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                if (yearMark.isNotBlank()) {
                    result.add(
                        MarkByDateItemDTO(
                            id = syntheticId--,
                            value = yearMark,
                            weight = 2.0,
                            date = "$year-05-25",
                            subjectName = subjectName,
                            subjectId = subjectId,
                            controlFormName = "Годовая оценка ($targetYearName)",
                            createdAt = "$year-05-25",
                            isExam = true,
                            isPoint = false
                        )
                    )
                }
            }
        }
        android.util.Log.d("YearWrapped", "archive OK ay=$targetYearId ($targetYearName) marks=${result.size}")
        result
    }.onFailure {
        android.util.Log.e("YearWrapped", "archive fetch failed", it)
    }.getOrDefault(emptyList())

    /**
     * Для студента колледжа (СПО), который до сентября 2026 мог учиться в школе:
     * обходим rewrite `/api/ej/` -> `/api/profeducation/` через `X-Skip-Profeducation-Rewrite: 1`
     * и получаем школьный `profile_id` + `student_id`, затем:
     * 1) `marks` (2026-01-01..2026-06-30) — все подневные оценки из школы, если они есть;
     * 2) если пусто — `academic_years` + `final_marks/v2` из школьного Архива.
     */
    private suspend fun tryFetchSchoolH1ViaDirectEj(
        bearer: String,
        fallbackProfileId: Long,
        fallbackStudentId: Long,
        personGuid: String,
        year: Int
    ): List<MarkByDateItemDTO> = runCatching {
        val rawTok = bearer.removePrefix("Bearer ").removePrefix("bearer ").trim()
        val infoResp = MeshNetworkClient.profileInfoApi.getProfileInfo(
            bearerToken = bearer,
            authToken = rawTok,
            subsystem = "familymp",
            skipUnauthNotify = "1",
            forceSubsystem = "familymp",
            skipProfeducationRewrite = "1"
        )
        val schoolProfileId = infoResp.takeIf { it.isSuccessful }?.body()
            ?.firstOrNull { it.type.equals("student", ignoreCase = true) }?.id
            ?: infoResp.takeIf { it.isSuccessful }?.body()?.firstOrNull()?.id
            ?: fallbackProfileId
        android.util.Log.d(
            "YearWrapped",
            "school-direct profile_info code=${infoResp.code()} schoolProfileId=$schoolProfileId"
        )

        val profResp = MeshNetworkClient.familyMobileApi.getMobileProfile(
            token = bearer,
            profileId = schoolProfileId,
            subsystem = "familymp",
            skipUnauthNotify = "1",
            forceSubsystem = "familymp",
            skipProfeducationRewrite = "1"
        )
        val schoolChild = profResp.takeIf { it.isSuccessful }?.body()?.children?.firstOrNull()
        val schoolStudentId = schoolChild?.id ?: fallbackStudentId
        val schoolGuid = schoolChild?.contingentGuid?.takeIf { it.isNotBlank() } ?: personGuid
        android.util.Log.d(
            "YearWrapped",
            "school-direct profile code=${profResp.code()} schoolStudentId=$schoolStudentId class=${schoolChild?.className}"
        )

        // 1. Подневные оценки из школы за январь–июнь 2026
        if (schoolStudentId > 0L) {
            val marksResp = MeshNetworkClient.familyMobileApi.getMarks(
                token = bearer,
                profileId = schoolProfileId,
                subsystem = "familymp",
                clientType = "diary-mobile",
                studentId = schoolStudentId,
                from = "$year-01-01",
                to = "$year-06-30",
                skipUnauthNotify = "1",
                forceSubsystem = "familymp",
                skipProfeducationRewrite = "1"
            )
            val list = marksResp.takeIf { it.isSuccessful }?.body()?.payload.orEmpty()
            if (list.isNotEmpty()) return@runCatching list
        }

        // 2. Архив школы: academic_years -> final_marks/v2 (EventCalendar клампит begin_date < 01.09 на 01.09)
        val ayResp = ru.mesh.expressive.data.remote.MeshExtendedNetworkClient.ejCoreExtendedApi.getAcademicYears(
            token = bearer,
            profileId = schoolProfileId,
            subsystem = "familymp",
            clientType = "diary-mobile",
            acceptLanguage = "ru",
            roleId = "1",
            skipUnauthNotify = "1",
            forceSubsystem = "familymp",
            skipProfeducationRewrite = "1"
        )
        if (!ayResp.isSuccessful) {
            val err = ayResp.errorBody()?.string()?.take(200).orEmpty()
            android.util.Log.d("YearWrapped", "school-direct ay FAIL code=${ayResp.code()} err=$err")
            return@runCatching emptyList()
        }
        val body = ayResp.body() ?: return@runCatching emptyList()
        val arr = when {
            body.isJsonArray -> body.asJsonArray
            body.isJsonObject && body.asJsonObject.has("payload") && body.asJsonObject.get("payload").isJsonArray ->
                body.asJsonObject.getAsJsonArray("payload")
            else -> null
        } ?: return@runCatching emptyList()

        var targetYearId: Int? = null
        var targetYearName = ""
        for (el in arr) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val id = obj.get("id")?.takeIf { !it.isJsonNull }?.asInt ?: continue
            val beginDate = obj.get("begin_date")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val endDate = obj.get("end_date")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val name = obj.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
            val isCurrent = obj.get("current_year")?.takeIf { !it.isJsonNull }?.asBoolean == true
            val matches = beginDate.startsWith("${year - 1}-") ||
                endDate.startsWith("$year-") ||
                (name.contains("${year - 1}") && name.contains("$year"))
            if (matches && !isCurrent) {
                targetYearId = id
                targetYearName = name
                break
            }
        }
        if (targetYearId == null) {
            android.util.Log.d("YearWrapped", "school-direct prev year not found in ${arr.size()} years")
            return@runCatching emptyList()
        }

        val fmResp = MeshNetworkClient.familyMobileApi.getFinalMarksV2(
            token = bearer,
            profileId = schoolProfileId,
            subsystem = "familymp",
            clientType = "diary-mobile",
            studentId = schoolStudentId,
            personId = schoolGuid,
            academicYearId = targetYearId,
            isYearMarksOnly = false,
            skipUnauthNotify = "1",
            forceSubsystem = "familymp",
            skipProfeducationRewrite = "1"
        )
        android.util.Log.d(
            "YearWrapped",
            "school-direct final_marks/v2 ay=$targetYearId code=${fmResp.code()} sample=${fmResp.body()?.toString()?.take(600)}"
        )
        if (!fmResp.isSuccessful) return@runCatching emptyList()

        val fmObj = fmResp.body()?.takeIf { it.isJsonObject }?.asJsonObject ?: return@runCatching emptyList()
        val subjects = fmObj.getAsJsonArray("subjects") ?: return@runCatching emptyList()
        val result = mutableListOf<MarkByDateItemDTO>()
        var syntheticId = -10_000L
        for (subjEl in subjects) {
            if (!subjEl.isJsonObject) continue
            val subjObj = subjEl.asJsonObject
            val subjectName = subjObj.get("name")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
            val subjectId = subjObj.get("id")?.takeIf { !it.isJsonNull }?.asLong
            if (subjectName.isBlank()) continue
            val periods = subjObj.getAsJsonArray("periods")
            var added = false
            if (periods != null) {
                for (pEl in periods) {
                    if (!pEl.isJsonObject) continue
                    val pObj = pEl.asJsonObject
                    val finalMark = pObj.get("final_mark")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                    if (finalMark.isBlank()) continue
                    val endDate = pObj.get("end_date")?.takeIf { !it.isJsonNull }?.asString?.substringBefore("T").orEmpty()
                    val startDate = pObj.get("start_date")?.takeIf { !it.isJsonNull }?.asString?.substringBefore("T").orEmpty()
                    val pName = pObj.get("name")?.takeIf { !it.isJsonNull }?.asString.orEmpty()
                    val isH1 = endDate.startsWith("$year-") || startDate.startsWith("$year-") ||
                        pName.contains("3") || pName.contains("4") || pName.contains("III") || pName.contains("IV") || pName.contains("2 сем") || pName.contains("2 пол")
                    if (!isH1) continue
                    val dateToUse = when {
                        endDate.startsWith("$year-") -> endDate
                        pName.contains("3") || pName.contains("III") -> "$year-03-20"
                        else -> "$year-05-25"
                    }
                    result.add(
                        MarkByDateItemDTO(
                            id = syntheticId--,
                            value = finalMark,
                            weight = 2.0,
                            date = dateToUse,
                            subjectName = subjectName,
                            subjectId = subjectId,
                            controlFormName = if (pName.isNotBlank()) "Итог ($pName, $targetYearName)" else "Итог ($targetYearName)",
                            createdAt = dateToUse,
                            isExam = true,
                            isPoint = false
                        )
                    )
                    added = true
                }
            }
            if (!added) {
                val yearMark = subjObj.get("year_mark")?.takeIf { !it.isJsonNull }?.asString?.trim().orEmpty()
                if (yearMark.isNotBlank()) {
                    result.add(
                        MarkByDateItemDTO(
                            id = syntheticId--,
                            value = yearMark,
                            weight = 2.0,
                            date = "$year-05-25",
                            subjectName = subjectName,
                            subjectId = subjectId,
                            controlFormName = "Годовая оценка ($targetYearName)",
                            createdAt = "$year-05-25",
                            isExam = true,
                            isPoint = false
                        )
                    )
                }
            }
        }
        result
    }.onFailure {
        android.util.Log.e("YearWrapped", "school-direct failed", it)
    }.getOrDefault(emptyList())

    private suspend fun fetchAttendanceRange(
        bearer: String,
        raw: String,
        profileId: Long,
        studentId: Long,
        subsystem: String,
        from: String,
        to: String
    ): List<AttendanceDayItemDTO> {
        val mobile = runCatching {
            MeshNetworkClient.familyMobileApi.getAttendance(
                token = bearer,
                profileId = profileId,
                subsystem = subsystem,
                clientType = "diary-mobile",
                studentId = studentId,
                from = from,
                to = to
            )
        }.getOrNull()
        if (mobile != null && mobile.isSuccessful && mobile.body() != null) {
            return mobile.body()!!.attendance
        }
        val web = runCatching {
            MeshNetworkClient.familyWebApi.getAttendance(
                token = raw,
                profileId = profileId,
                studentId = studentId,
                from = from,
                to = to,
                bearerToken = bearer
            )
        }.getOrNull()
        return web?.takeIf { it.isSuccessful }?.body()?.attendance.orEmpty()
    }

    private suspend fun fetchHomeworksRange(
        bearer: String,
        raw: String,
        profileId: Long,
        studentId: Long,
        subsystem: String,
        from: String,
        to: String
    ): List<HomeworksShortItemDTO> {
        val mobile = runCatching {
            MeshNetworkClient.familyMobileApi.getHomeworksShort(
                token = bearer,
                profileId = profileId,
                subsystem = subsystem,
                clientType = "diary-mobile",
                studentId = studentId,
                from = from,
                to = to
            )
        }.getOrNull()
        if (mobile != null && mobile.isSuccessful && mobile.body()?.payload != null) {
            return mobile.body()!!.payload.orEmpty()
        }
        val web = runCatching {
            MeshNetworkClient.familyWebApi.getHomeworksShort(
                token = raw,
                profileId = profileId,
                studentId = studentId,
                from = from,
                to = to,
                bearerToken = bearer
            )
        }.getOrNull()
        return web?.takeIf { it.isSuccessful }?.body()?.payload.orEmpty()
    }

    /**
     * Сервер `/api/pass/entrances/v1/visit_durations` ограничивает запрос 7 днями.
     * Запрашиваем учебные недели календарного года (янв–май, сен–дек) параллельно с Semaphore(8).
     */
    private suspend fun fetchYearVisits(
        bearer: String,
        profileId: Long,
        personGuid: String,
        yearStart: LocalDate,
        yearEnd: LocalDate
    ): List<DateVisitsDTO> = coroutineScope {
        val chunks = mutableListOf<Pair<LocalDate, LocalDate>>()
        var cursor = yearStart
        while (!cursor.isAfter(yearEnd)) {
            val end = minOf(cursor.plusDays(6), yearEnd)
            // Пропускаем летние каникулы (июль и август) для ускорения
            if (cursor.monthValue !in 7..8 || end.monthValue !in 7..8) {
                chunks.add(cursor to end)
            }
            cursor = cursor.plusDays(7)
        }
        val semaphore = Semaphore(4)
        val result = chunks.map { (fromDate, toDate) ->
            async {
                semaphore.withPermit {
                    val f = fromDate.format(isoFormatter)
                    val t = toDate.format(isoFormatter)
                    runCatching {
                        var resp = MeshNetworkClient.entrancesApi.getVisitDurations(
                            token = bearer,
                            subsystem = "familymp",
                            clientType = "diary-mobile",
                            profileId = profileId,
                            personId = personGuid,
                            from = f,
                            to = t
                        )
                        if (resp.code() == 429 || resp.code() in 500..599) {
                            kotlinx.coroutines.delay(350)
                            resp = MeshNetworkClient.entrancesApi.getVisitDurations(
                                token = bearer,
                                subsystem = "familymp",
                                clientType = "diary-mobile",
                                profileId = profileId,
                                personId = personGuid,
                                from = f,
                                to = t
                            )
                        }
                        if (resp.isSuccessful) resp.body()?.payload.orEmpty() else emptyList()
                    }.getOrDefault(emptyList())
                }
            }
        }.awaitAll().flatten().distinctBy { it.date }
        result
    }

    private suspend fun fetchYearCanteenOrders(
        bearer: String,
        year: Int,
        yearEnd: LocalDate
    ): List<OrderItemDTO> {
        val contractId = meshRepository.mealsBalance.value.cardId.toLongOrNull() ?: return emptyList()
        val clientIdJson = "{\"contractId\":$contractId}"
        val resp = runCatching {
            MeshNetworkClient.mealsApi.getOrders(
                token = bearer,
                subsystem = "familymp",
                clientType = "diary-mobile",
                clientId = clientIdJson,
                from = "$year-09-01",
                to = yearEnd.format(isoFormatter),
                limit = 400
            )
        }.getOrNull()
        return resp?.takeIf { it.isSuccessful }?.body()?.orders.orEmpty()
    }

    private suspend fun collectEpguYearWrapped(
        year: Int,
        studentName: String,
        className: String,
        schoolName: String,
        yearStart: LocalDate,
        yearEnd: LocalDate,
        onProgress: (progress: Float, stage: String) -> Unit
    ): YearWrappedData = coroutineScope {
        onProgress(0.14f, "Собираем оценки с сентября...")
        val studentId = sessionManager.epguStudentId?.takeIf { it.isNotBlank() }
            ?: meshRepository.studentProfile.value.id.takeIf { it.isNotBlank() }
            ?: ""
        val isCollege = sessionManager.epguIsCollege
        val marksObjType = if (isCollege) "student_marks_college" else "student_marks"
        val lessonsObjType = if (isCollege) "student_lessons_college" else "student_lessons"
        val hwObjType = if (isCollege) "student_homeworks_materials_college" else "student_homeworks_materials"

        val dmList = mutableListOf<EpguDatamartResponse>()
        if (studentId.isNotBlank() && !yearStart.isAfter(yearEnd)) {
            val intervals = GosuslugiIntervalHelper.intervalIdsForRange(yearStart, yearEnd)
            val requests = buildList {
                for (wId in intervals) {
                    add(EpguDatamartRequest(marksObjType, studentId, wId))
                    add(EpguDatamartRequest(lessonsObjType, studentId, wId))
                    add(EpguDatamartRequest(hwObjType, studentId, wId))
                }
            }
            val chunks = requests.chunked(25)
            val semaphore = Semaphore(2)
            onProgress(0.35f, "Загружаем данные с Госуслуг...")
            val responses = chunks.map { chunk ->
                async {
                    semaphore.withPermit {
                        try {
                            val resp = meshRepository.fetchDatamartChunkWithPolling(chunk)
                            if (resp.isSuccessful && resp.code() != 202) {
                                resp.body().orEmpty()
                            } else {
                                emptyList()
                            }
                        } catch (cancelled: kotlinx.coroutines.CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            emptyList()
                        }
                    }
                }
            }.awaitAll()
            responses.forEach { dmList.addAll(it) }
        }

        onProgress(0.72f, "Анализируем ритм и рекорды...")
        val rawMarks = if (isCollege) {
            GosuslugiMapper.convertCollegeMarks(
                GosuslugiMapper.extractItems(dmList, marksObjType, EpguCollegeMarkDto::class.java)
            )
        } else {
            GosuslugiMapper.extractItems(dmList, marksObjType, EpguMarkDto::class.java)
        }
        val rawLessons = if (isCollege) {
            GosuslugiMapper.convertCollegeLessons(
                GosuslugiMapper.extractItems(dmList, lessonsObjType, EpguCollegeLessonDto::class.java)
            )
        } else {
            GosuslugiMapper.extractItems(dmList, lessonsObjType, EpguLessonDto::class.java)
        }
        val rawHomeworks = if (isCollege) {
            GosuslugiMapper.convertCollegeHomeworks(
                GosuslugiMapper.extractItems(dmList, hwObjType, EpguCollegeHomeworkDto::class.java)
            )
        } else {
            GosuslugiMapper.extractItems(dmList, hwObjType, EpguHomeworkDto::class.java)
        }

        val lessonSubjectById = rawLessons
            .filter { !it.lessonId.isNullOrBlank() && !it.subjectName.isNullOrBlank() }
            .associate { it.lessonId!! to it.subjectName!! }
        val subjectNameById = rawLessons
            .filter { !it.subjectId.isNullOrBlank() && !it.subjectName.isNullOrBlank() }
            .associate { it.subjectId!! to it.subjectName!! }

        val dmMarks = GosuslugiMapper.mapMarks(
            marks = rawMarks,
            targetStudentId = studentId.takeIf { it.isNotBlank() },
            lessonSubjectById = lessonSubjectById,
            subjectNameById = subjectNameById
        ).distinctBy { m ->
            m.id.ifBlank { "${m.date}_${m.subject}_${m.rawValue}_${m.createdAt}" }
        }.map { m ->
            val rawDate = m.date.ifBlank { m.createdAt.orEmpty() }
                .substringBefore("T").substringBefore(" ").trim()
            MarkByDateItemDTO(
                id = m.id.toLongOrNull(),
                value = m.rawValue.ifBlank { if (m.isPoint) "." else m.value.toString() },
                weight = m.weight,
                date = rawDate,
                subjectName = m.subject,
                controlFormName = m.controlFormName,
                comment = m.comment,
                createdAt = m.createdAt,
                isExam = m.isExam,
                isPoint = m.isPoint,
                pointDate = m.pointDate
            )
        }

        val effectiveMarks = if (dmMarks.isNotEmpty()) dmMarks else fallbackMarksFromLoadedSubjects(year)

        val attendanceSummary = if (rawLessons.isNotEmpty()) {
            GosuslugiMapper.mapAttendance(rawLessons)
        } else {
            meshRepository.attendance.value
        }
        val attendanceDays = attendanceSummary.days.map { day ->
            AttendanceDayItemDTO(
                date = day.rawDate,
                summary = day.summary,
                lessons = day.missedLessons.map { ml ->
                    AttendanceLessonItemDTO(
                        subjectName = ml.subjectName,
                        description = ml.reason
                    )
                }
            )
        }

        val mappedHomeworks = if (rawHomeworks.isNotEmpty()) {
            GosuslugiMapper.mapHomeworks(rawHomeworks)
        } else {
            meshRepository.homeworkList.value
        }
        val homeworkDtos = mappedHomeworks
            .distinctBy { hw -> hw.id.ifBlank { "${hw.date}_${hw.subject}_${hw.description}" } }
            .map { hw ->
                HomeworksShortItemDTO(
                    homeworkEntryStudentId = hw.id.toLongOrNull() ?: hw.id.hashCode().toLong(),
                    lessonId = hw.lessonId,
                    subjectId = hw.subjectId,
                    subjectName = hw.subject,
                    description = hw.description,
                    date = hw.date,
                    dateAssignedOn = hw.assignedDate,
                    isDone = hw.isDone
                )
            }

        onProgress(0.92f, "Собираем 20 слайдов твоих итогов...")
        val built = aggregateYearWrapped(
            year = year,
            studentName = studentName,
            className = className,
            schoolName = schoolName,
            marks = effectiveMarks,
            attendanceDays = attendanceDays,
            homeworks = homeworkDtos,
            visits = emptyList(),
            orders = emptyList()
        )
        onProgress(1f, "Готово")
        built
    }

    private fun fallbackMarksFromLoadedSubjects(year: Int): List<MarkByDateItemDTO> {
        val yearPrefix = "$year-"
        val nextYearJanPrefix = "${year + 1}-01-"
        return meshRepository.subjectSummaries.value.flatMap { summary ->
            summary.marks.mapNotNull { m ->
                val rawDate = m.date.ifBlank { m.createdAt.orEmpty() }
                    .substringBefore("T").substringBefore(" ").trim()
                if (rawDate.isNotBlank() && !rawDate.startsWith(yearPrefix) && !rawDate.startsWith(nextYearJanPrefix)) {
                    return@mapNotNull null
                }
                MarkByDateItemDTO(
                    id = m.id.toLongOrNull(),
                    value = m.rawValue.ifBlank { if (m.isPoint) "." else m.value.toString() },
                    weight = m.weight,
                    date = rawDate.ifBlank { "$year-10-01" },
                    subjectName = summary.subject,
                    controlFormName = m.controlFormName,
                    comment = m.comment,
                    createdAt = m.createdAt,
                    isExam = m.isExam,
                    isPoint = m.isPoint,
                    pointDate = m.pointDate
                )
            }
        }
    }

    private data class ParsedMark(
        val date: LocalDate,
        val subject: String,
        val numeric: Int?,
        val rawValue: String,
        val weight: Double,
        val controlForm: String,
        val isPoint: Boolean,
        val isCorrectedPoint: Boolean
    )

    private fun aggregateYearWrapped(
        year: Int,
        studentName: String,
        className: String,
        schoolName: String,
        marks: List<MarkByDateItemDTO>,
        attendanceDays: List<AttendanceDayItemDTO>,
        homeworks: List<HomeworksShortItemDTO>,
        visits: List<DateVisitsDTO>,
        orders: List<OrderItemDTO>
    ): YearWrappedData {
        val periodStart = LocalDate.of(year, 9, 1)
        val periodEnd = LocalDate.of(year + 1, 1, 13)
        val parsedMarks = marks.mapNotNull { dto ->
            val dateStr = (dto.date ?: dto.createdAt)?.substringBefore("T")?.trim().orEmpty()
            val date = runCatching { LocalDate.parse(dateStr) }.getOrNull() ?: return@mapNotNull null
            if (date.isBefore(periodStart) || date.isAfter(periodEnd)) return@mapNotNull null
            val raw = dto.value?.trim().orEmpty()
            val isPoint = dto.isPoint == true || raw == "." || raw == "•" || raw.endsWith(".")
            val isCorrected = raw.endsWith("*")
            val cleaned = raw.replace("*", "").replace(".", "").trim()
            val num = cleaned.toIntOrNull()?.takeIf { it in 1..5 }
            ParsedMark(
                date = date,
                subject = dto.subjectName?.trim().takeIf { !it.isNullOrBlank() } ?: "Предмет",
                numeric = if (isPoint) null else num,
                rawValue = raw.ifBlank { num?.toString() ?: "•" },
                weight = (dto.weight ?: 1.0).coerceAtLeast(0.5),
                controlForm = dto.controlFormName?.trim().orEmpty(),
                isPoint = isPoint,
                isCorrectedPoint = isCorrected
            )
        }.sortedBy { it.date }

        val gradedMarks = parsedMarks.filter { it.numeric != null && it.numeric in 2..5 }
        val totalMarks = parsedMarks.size
        val fives = gradedMarks.count { it.numeric == 5 }
        val fours = gradedMarks.count { it.numeric == 4 }
        val threes = gradedMarks.count { it.numeric == 3 }
        val twos = gradedMarks.count { it.numeric == 2 }
        val points = parsedMarks.count { it.isPoint }
        val correctedPoints = parsedMarks.count { it.isCorrectedPoint }

        val totalWeight = gradedMarks.sumOf { it.weight }
        val weightedGpa = if (totalWeight > 0.0) {
            gradedMarks.sumOf { (it.numeric ?: 0) * it.weight } / totalWeight
        } else 0.0

        val firstParsed = gradedMarks.firstOrNull() ?: parsedMarks.firstOrNull()
        val firstMark = if (firstParsed != null) {
            WrappedFirstMark(
                subject = firstParsed.subject,
                value = firstParsed.rawValue,
                dateFormatted = "${firstParsed.date.format(dayMonthFormatter)} $year",
                controlForm = firstParsed.controlForm.ifBlank { "Работа на уроке" }
            )
        } else {
            WrappedFirstMark("Новый старт", "5", "1 сентября $year", "Начало года")
        }

        // Предметы
        val subjectStats = parsedMarks.groupBy { it.subject }.map { (subj, list) ->
            val subGraded = list.filter { it.numeric != null && it.numeric in 2..5 }
            val wSum = subGraded.sumOf { it.weight }
            val gpa = if (wSum > 0.0) subGraded.sumOf { (it.numeric ?: 0) * it.weight } / wSum else 0.0
            WrappedSubjectStat(
                subject = subj,
                averageGpa = gpa,
                marksCount = list.size,
                fivesCount = subGraded.count { it.numeric == 5 },
                foursCount = subGraded.count { it.numeric == 4 },
                threesCount = subGraded.count { it.numeric == 3 },
                twosCount = subGraded.count { it.numeric == 2 },
                correctedPointsCount = list.count { it.isCorrectedPoint }
            )
        }

        val rankedByGpa = subjectStats
            .filter { it.marksCount >= 3 && it.averageGpa > 0.0 }
            .sortedWith(compareByDescending<WrappedSubjectStat> { it.averageGpa }.thenByDescending { it.marksCount })
            .ifEmpty { subjectStats.sortedByDescending { it.averageGpa } }

        val topSubject = rankedByGpa.firstOrNull()
            ?: WrappedSubjectStat("Школьная программа", weightedGpa, totalMarks, fives, fours, threes, twos, correctedPoints)

        val topSubjectRarity = when {
            topSubject.averageGpa >= 4.85 -> "ЛЕГЕНДАРНЫЙ"
            topSubject.averageGpa >= 4.50 -> "ЭПИЧЕСКИЙ"
            topSubject.averageGpa >= 4.00 -> "МАСТЕР"
            else -> "УПОРНЫЙ"
        }

        val top5Subjects = rankedByGpa.take(5)
        val mostActiveSubject = subjectStats.maxByOrNull { it.marksCount } ?: topSubject
        val hardestSubject = subjectStats
            .filter { it.marksCount >= 3 && it.averageGpa > 0.0 && it.subject != topSubject.subject }
            .minByOrNull { it.averageGpa }

        // 12 месяцев
        val monthlyStats = (1..12).map { m ->
            val inMonth = parsedMarks.filter { it.date.monthValue == m }
            val inMonthGraded = inMonth.filter { it.numeric != null && it.numeric in 2..5 }
            val wSum = inMonthGraded.sumOf { it.weight }
            val gpa = if (wSum > 0.0) inMonthGraded.sumOf { (it.numeric ?: 0) * it.weight } / wSum else 0.0
            WrappedMonthStat(
                monthNumber = m,
                shortLabel = monthShortLabels[m - 1],
                fullName = monthFullNames[m - 1],
                marksCount = inMonth.size,
                averageGpa = gpa
            )
        }
        val peakMonth = monthlyStats.maxByOrNull { it.marksCount } ?: monthlyStats[9]
        val bestGpaMonth = monthlyStats.filter { it.marksCount >= 5 }.maxByOrNull { it.averageGpa }
            ?: monthlyStats.maxByOrNull { it.averageGpa }
            ?: peakMonth

        // Старт (сен–окт) vs Финиш (ноя–янв)
        val startGraded = gradedMarks.filter { it.date.monthValue in 9..10 }
        val finishGraded = gradedMarks.filter { it.date.monthValue in 11..12 || it.date.monthValue == 1 }
        val startW = startGraded.sumOf { it.weight }
        val finishW = finishGraded.sumOf { it.weight }
        val halves = WrappedHalfYearComparison(
            springMarksCount = parsedMarks.count { it.date.monthValue in 9..10 },
            springGpa = if (startW > 0.0) startGraded.sumOf { (it.numeric ?: 0) * it.weight } / startW else 0.0,
            autumnMarksCount = parsedMarks.count { it.date.monthValue in 11..12 || it.date.monthValue == 1 },
            autumnGpa = if (finishW > 0.0) finishGraded.sumOf { (it.numeric ?: 0) * it.weight } / finishW else 0.0
        )

        // Серии (streaks)
        var curFive = 0
        var bestFive = 0
        var curFiveStart: LocalDate? = null
        var bestFiveStart: LocalDate? = null
        var bestFiveEnd: LocalDate? = null
        val curFiveMarks = mutableListOf<ParsedMark>()
        var bestFiveMarks = emptyList<ParsedMark>()
        var curGood = 0
        var bestGood = 0
        for (m in gradedMarks) {
            if (m.numeric == 5) {
                if (curFive == 0) {
                    curFiveStart = m.date
                    curFiveMarks.clear()
                }
                curFive++
                curFiveMarks.add(m)
                if (curFive > bestFive) {
                    bestFive = curFive
                    bestFiveStart = curFiveStart
                    bestFiveEnd = m.date
                    bestFiveMarks = curFiveMarks.toList()
                }
            } else {
                curFive = 0
                curFiveStart = null
                curFiveMarks.clear()
            }
            if ((m.numeric ?: 0) >= 4) {
                curGood++
                if (curGood > bestGood) bestGood = curGood
            } else {
                curGood = 0
            }
        }
        val streakRange = if (bestFiveStart != null && bestFiveEnd != null && bestFive >= 2) {
            "${bestFiveStart.format(dayMonthFormatter)} — ${bestFiveEnd.format(dayMonthFormatter)}"
        } else {
            "Весь $year год"
        }
        val streakMarks = bestFiveMarks.map { pm ->
            WrappedStreakMark(
                subject = pm.subject,
                dateFormatted = pm.date.format(dayMonthFormatter),
                controlForm = pm.controlForm.ifBlank { "Работа на уроке" }
            )
        }

        // Контрольные и максимальный вес
        val controlWorksCount = parsedMarks.count { pm ->
            val cf = pm.controlForm.lowercase(ruLocale)
            pm.weight >= 1.5 || cf.contains("контрольн") || cf.contains("самостоятельн") ||
                cf.contains("тест") || cf.contains("диагности") || cf.contains("зачёт") || cf.contains("зачет")
        }
        val maxWeightMark = gradedMarks.maxByOrNull { it.weight }
        val maxMarkWeight = maxWeightMark?.weight ?: 1.0
        val maxWeightSubject = maxWeightMark?.subject ?: topSubject.subject

        // Турникеты
        val schoolTime = computeSchoolTime(visits)

        // Посещаемость
        val missedDays = attendanceDays.count { it.lessons.isNotEmpty() || !it.summary.isNullOrBlank() }
        val missedLessons = attendanceDays.sumOf { it.lessons.size }
        val visitedDays = if (schoolTime.totalDaysVisited > 0) {
            schoolTime.totalDaysVisited
        } else {
            parsedMarks.map { it.date }.distinct().size
        }
        val denom = visitedDays + missedDays
        val attPercent = if (denom > 0) ((visitedDays * 100.0) / denom).roundToInt().coerceIn(0, 100) else 100
        val attendance = WrappedAttendanceStats(
            visitedDays = visitedDays,
            missedDays = missedDays,
            missedLessons = missedLessons,
            attendanceRatePercent = attPercent
        )

        // Домашние задания
        val hwTotal = homeworks.size
        val hwDone = homeworks.count { it.isDone == true }
        val hwCdz = homeworks.count { hw ->
            val ma = hw.materialsAmount?.toString().orEmpty().lowercase()
            ma.contains("execute") || hw.description.orEmpty().lowercase().contains("цдз")
        }
        val topHwEntry = homeworks
            .mapNotNull { it.subjectName?.trim()?.takeIf { s -> s.isNotBlank() } }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }
        val homeworkStats = WrappedHomeworkStats(
            totalAssigned = hwTotal,
            completedCount = hwDone,
            digitalTestsCount = hwCdz,
            topHomeworkSubject = topHwEntry?.key ?: mostActiveSubject.subject,
            topHomeworkSubjectCount = topHwEntry?.value ?: 0
        )

        // Столовая + Дни недели
        val canteenAndWeekday = computeCanteenAndWeekday(orders, gradedMarks)

        // Архетип
        val fivesRatio = if (gradedMarks.isNotEmpty()) fives.toDouble() / gradedMarks.size else 0.0
        val archetype = when {
            weightedGpa >= 4.65 && fivesRatio >= 0.65 -> WrappedArchetype.FIVE_ARCHITECT
            correctedPoints >= 5 -> WrappedArchetype.COMEBACK_MASTER
            schoolTime.hasTurnstileData && schoolTime.averageArrivalTime < "08:12" -> WrappedArchetype.EARLY_BIRD
            homeworkStats.totalAssigned >= 100 && homeworkStats.completionPercent >= 80 -> WrappedArchetype.HOMEWORK_TITAN
            halves.gpaDelta >= 0.12 -> WrappedArchetype.IRON_STRATEGIST
            else -> WrappedArchetype.ALL_ROUNDER
        }

        val book = buildBookSummary(
            year = year,
            studentName = studentName,
            totalMarks = totalMarks,
            topSubject = topSubject,
            peakMonth = peakMonth,
            controlWorksCount = controlWorksCount,
            archetype = archetype
        )

        val activeWeeks = parsedMarks.map { "${it.date.year}-${it.date.dayOfYear / 7}" }.distinct().size.coerceAtLeast(1)

        val defaultSchoolName = if (RegionRegistry.currentRegion.isGosuslugiProvider) {
            RegionRegistry.currentRegion.name
        } else {
            "Московская электронная школа"
        }

        return YearWrappedData(
            year = year,
            studentName = studentName,
            className = className.ifBlank { "Класс" },
            schoolName = schoolName.ifBlank { defaultSchoolName },
            isDemo = false,
            firstMark = firstMark,
            totalMarks = totalMarks,
            avgMarksPerSchoolWeek = totalMarks.toDouble() / activeWeeks,
            fivesCount = fives,
            foursCount = fours,
            threesCount = threes,
            twosCount = twos,
            pointsCount = points,
            correctedPointsCount = correctedPoints,
            yearWeightedGpa = weightedGpa,
            totalWeightSum = totalWeight,
            topSubject = topSubject,
            topSubjectRarity = topSubjectRarity,
            top5Subjects = top5Subjects,
            mostActiveSubject = mostActiveSubject,
            hardestSubject = hardestSubject,
            monthlyStats = monthlyStats,
            peakMonth = peakMonth,
            bestGpaMonth = bestGpaMonth,
            halvesComparison = halves,
            streakInfo = WrappedStreakInfo(
                bestFivesStreak = bestFive,
                bestGoodStreak = bestGood,
                fivesStreakRange = streakRange,
                fivesStreakMarks = streakMarks
            ),
            controlWorksCount = controlWorksCount,
            maxMarkWeight = maxMarkWeight,
            maxWeightSubject = maxWeightSubject,
            schoolTime = schoolTime,
            attendance = attendance,
            homework = homeworkStats,
            canteenAndWeekday = canteenAndWeekday,
            archetype = archetype,
            book = book
        )
    }

    private fun computeSchoolTime(visits: List<DateVisitsDTO>): WrappedSchoolTimeStats {
        var completeMin = 0
        var completeDays = 0
        var incompletePastDays = 0
        var daysCount = 0
        var earliestTime: LocalTime? = null
        var earliestDate = ""
        var latestTime: LocalTime? = null
        var latestDate = ""
        var arrivalSumMin = 0
        var arrivalCount = 0
        var longestDayMin = 0
        var longestDayDate = ""
        val today = LocalDate.now()

        for (dayDto in visits) {
            val date = runCatching { LocalDate.parse(dayDto.date.substringBefore("T")) }.getOrNull() ?: continue
            val prettyDate = date.format(dayMonthFormatter)
            var dayTotalMin = 0
            var dayHasValidEntry = false

            for (v in dayDto.visits) {
                val tIn = parseLocalTime(v.timeIn)
                val tOut = parseLocalTime(v.timeOut)
                if (tIn != null) {
                    dayHasValidEntry = true
                    arrivalSumMin += tIn.hour * 60 + tIn.minute
                    arrivalCount++
                    if (earliestTime == null || tIn.isBefore(earliestTime)) {
                        earliestTime = tIn
                        earliestDate = prettyDate
                    }
                }
                if (tOut != null) {
                    if (latestTime == null || tOut.isAfter(latestTime)) {
                        latestTime = tOut
                        latestDate = prettyDate
                    }
                }
                val durMin = parseDurationMinutes(v.duration)
                    ?: if (tIn != null && tOut != null && tOut.isAfter(tIn)) {
                        java.time.Duration.between(tIn, tOut).toMinutes().toInt()
                    } else 0
                if (durMin in 1..900) {
                    dayTotalMin += durMin
                }
            }
            if (dayHasValidEntry || dayTotalMin > 0) {
                daysCount++
                if (dayTotalMin > 0) {
                    completeDays++
                    completeMin += dayTotalMin
                    if (dayTotalMin > longestDayMin) {
                        longestDayMin = dayTotalMin
                        longestDayDate = prettyDate
                    }
                } else if (date.isBefore(today)) {
                    incompletePastDays++
                }
            }
        }

        // Для прошлых дней без скана выхода (isIncomplete = true) не прибавляем 0 минут,
        // а оцениваем по реальному среднему полных дней.
        val avgCompleteMin = when {
            completeDays > 0 -> completeMin / completeDays
            else -> 390
        }
        val estimatedTotalMin = completeMin + incompletePastDays * avgCompleteMin

        val avgArrival = if (arrivalCount > 0) {
            val avg = arrivalSumMin / arrivalCount
            String.format(Locale.US, "%02d:%02d", avg / 60, avg % 60)
        } else "08:15"

        return WrappedSchoolTimeStats(
            totalMinutes = estimatedTotalMin,
            totalDaysVisited = daysCount,
            averageMinutesPerDay = if (daysCount > 0) avgCompleteMin else 0,
            earliestArrivalTime = earliestTime?.let { String.format(Locale.US, "%02d:%02d", it.hour, it.minute) } ?: "—",
            earliestArrivalDate = earliestDate,
            latestExitTime = latestTime?.let { String.format(Locale.US, "%02d:%02d", it.hour, it.minute) } ?: "—",
            latestExitDate = latestDate,
            averageArrivalTime = avgArrival,
            longestDayMinutes = longestDayMin,
            longestDayDate = longestDayDate,
            hasTurnstileData = daysCount > 0 && estimatedTotalMin > 0,
            estimatedDaysCount = incompletePastDays
        )
    }

    private fun computeCanteenAndWeekday(
        orders: List<OrderItemDTO>,
        gradedMarks: List<ParsedMark>
    ): WrappedCanteenAndWeekdayStats {
        var totalRub = 0.0
        val dishCounts = mutableMapOf<String, Int>()
        for (order in orders) {
            val rub = (order.price ?: order.totalPrice ?: 0).toDouble() / 100.0
            if (rub > 0.0) totalRub += rub
            for (sub in order.items) {
                val name = sub.dish?.name?.trim()
                    ?: sub.complex?.name?.trim()
                if (!name.isNullOrBlank()) {
                    dishCounts[name] = (dishCounts[name] ?: 0) + (sub.dish?.amount ?: sub.complex?.amount ?: 1)
                }
            }
        }
        val favDish = dishCounts.maxByOrNull { it.value }?.key.orEmpty()

        val dayNames = mapOf(
            DayOfWeek.MONDAY to "Понедельник",
            DayOfWeek.TUESDAY to "Вторник",
            DayOfWeek.WEDNESDAY to "Среда",
            DayOfWeek.THURSDAY to "Четверг",
            DayOfWeek.FRIDAY to "Пятница",
            DayOfWeek.SATURDAY to "Суббота",
            DayOfWeek.SUNDAY to "Воскресенье"
        )
        val byDay = gradedMarks.groupBy { it.date.dayOfWeek }
        val luckiestEntry = byDay.entries
            .filter { it.value.size >= 3 }
            .maxByOrNull { (_, list) ->
                val w = list.sumOf { it.weight }
                if (w > 0.0) list.sumOf { (it.numeric ?: 0) * it.weight } / w else 0.0
            } ?: byDay.entries.maxByOrNull { it.value.size }

        val luckiestGpa = luckiestEntry?.value?.let { list ->
            val w = list.sumOf { it.weight }
            if (w > 0.0) list.sumOf { (it.numeric ?: 0) * it.weight } / w else 0.0
        } ?: 0.0

        val busiestEntry = byDay.entries.maxByOrNull { it.value.size }

        return WrappedCanteenAndWeekdayStats(
            totalSpentRub = totalRub.roundToInt(),
            ordersCount = orders.size,
            favoriteDish = favDish.ifBlank { "Школьный обед" },
            hasCanteenData = orders.isNotEmpty(),
            luckiestWeekday = luckiestEntry?.key?.let { dayNames[it] } ?: "Четверг",
            luckiestWeekdayGpa = luckiestGpa,
            busiestWeekday = busiestEntry?.key?.let { dayNames[it] } ?: "Вторник",
            busiestWeekdayMarks = busiestEntry?.value?.size ?: 0
        )
    }

    private fun parseLocalTime(raw: String?): LocalTime? {
        if (raw.isNullOrBlank() || raw == "-") return null
        val cleaned = raw.trim().substringBefore(".")
        val parts = cleaned.split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return runCatching { LocalTime.of(h, m) }.getOrNull()
    }

    private fun parseDurationMinutes(raw: String?): Int? {
        if (raw.isNullOrBlank() || raw == "-") return null
        val hMatch = HOURS_REGEX.find(raw)
        val mMatch = MINUTES_REGEX.find(raw)
        if (hMatch != null || mMatch != null) {
            val h = hMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val m = mMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
            return h * 60 + m
        }
        val colon = raw.trim().split(":")
        if (colon.size >= 2) {
            val h = colon[0].toIntOrNull() ?: return null
            val m = colon[1].toIntOrNull() ?: return null
            return h * 60 + m
        }
        return null
    }

    private fun buildBookSummary(
        year: Int,
        studentName: String,
        totalMarks: Int,
        topSubject: WrappedSubjectStat,
        peakMonth: WrappedMonthStat,
        controlWorksCount: Int,
        archetype: WrappedArchetype
    ): WrappedBookSummary {
        val title = when (archetype) {
            WrappedArchetype.FIVE_ARCHITECT -> "Формула $year: $totalMarks шагов"
            WrappedArchetype.COMEBACK_MASTER -> "Точка невозврата: хроника камбэка"
            WrappedArchetype.IRON_STRATEGIST -> "Второе дыхание $year"
            WrappedArchetype.EARLY_BIRD -> "Пока спит город: дневник $year"
            WrappedArchetype.HOMEWORK_TITAN -> "Кодекс дедлайнов $year"
            WrappedArchetype.ALL_ROUNDER -> "Навигация по $year году"
        }
        val gpaStr = String.format(Locale.US, "%.2f", topSubject.averageGpa)
        val blurb = "Главный герой — $studentName. За $year год пройдено $controlWorksCount контрольных, " +
            "предмет «${topSubject.subject}» взят на $gpaStr, а пик активности пришёлся на ${peakMonth.fullName.lowercase(ruLocale)}."
        return WrappedBookSummary(
            title = title,
            subtitle = "Издание $year • ${archetype.bookGenre}",
            blurb = blurb,
            pagesCount = totalMarks.coerceAtLeast(100)
        )
    }

    private data class Tuple5<A, B, C, D, E>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
        val fifth: E
    )
}
