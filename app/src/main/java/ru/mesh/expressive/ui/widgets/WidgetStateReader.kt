package ru.mesh.expressive.ui.widgets

import android.content.Context
import android.os.SystemClock
import ru.mesh.expressive.data.local.SessionManager
import ru.mesh.expressive.data.model.AttendanceSummary
import ru.mesh.expressive.data.model.FeedEventItem
import ru.mesh.expressive.data.model.GovExamItem
import ru.mesh.expressive.data.model.HomeworkItem
import ru.mesh.expressive.data.model.LessonScheduleItem
import ru.mesh.expressive.data.model.MarkItem
import ru.mesh.expressive.data.model.MealsBalance
import ru.mesh.expressive.data.model.PeriodScheduleItemDTO
import ru.mesh.expressive.data.model.RatingInfo
import ru.mesh.expressive.data.model.SchoolVisitRecord
import ru.mesh.expressive.data.model.StudentProfile
import ru.mesh.expressive.data.model.StudyPeriodOption
import ru.mesh.expressive.data.model.SubjectSummary
import ru.mesh.expressive.data.model.VacationPeriodInfo
import ru.mesh.expressive.ui.components.computeNextSchoolDayInfo
import ru.mesh.expressive.ui.components.matchesNextSchoolDay
import ru.mesh.expressive.util.DateUtils
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

data class ActiveLessonStatus(
    val currentLesson: LessonScheduleItem?,
    val nextLesson: LessonScheduleItem?,
    val isBreak: Boolean,
    val isFinishedForDay: Boolean,
    val isShowingTomorrow: Boolean,
    val progress: Float,
    val minutesLeft: Int,
    val phaseLabel: String,
    val lessonsList: List<LessonScheduleItem>
)

data class WidgetSnapshot(
    val isLoggedIn: Boolean,
    val studentName: String,
    val className: String,
    val schedule: ActiveLessonStatus,
    val gpa: Double,
    val showWeightedGpa: Boolean,
    val activePeriodTitle: String,
    val recentMarks: List<MarkItem>,
    val subjects: List<SubjectSummary>,
    val activePointsCount: Int,
    val tomorrowDayTitle: String,
    val tomorrowAllHomeworks: List<HomeworkItem>,
    val tomorrowPendingHomeworks: List<HomeworkItem>,
    val tomorrowPendingCount: Int,
    val tomorrowDoneCount: Int,
    val digitalTestCount: Int,
    val mealsBalance: MealsBalance?,
    val latestVisit: SchoolVisitRecord?,
    val attendance: AttendanceSummary?,
    val rating: RatingInfo?,
    val eventsFeed: List<FeedEventItem>,
    val upcomingVacation: VacationPeriodInfo?,
    val nextExam: GovExamItem?,
    val updatedAtTime: String,
    val wavyProgress: Boolean = true,
    val liveProgressBg: Boolean = true,
    val showRoom: Boolean = true,
    val hideBalance: Boolean = false,
    val widgetFontId: String = ru.mesh.expressive.ui.theme.APP_FONT_SYSTEM,
    val widgetFontScale: Float = 1.0f,
    val widgetFontWeightDelta: Int = 0,
    val fiveColorThreshold: Double = 4.50,
    val expiredPointsCount: Int = 0,
    val widgetTickIntervalSec: Int = 60
) {
    // Compatibility helpers for previews
    val pendingHomeworks: List<HomeworkItem> get() = tomorrowPendingHomeworks
    val totalPendingHomeworkCount: Int get() = tomorrowPendingCount
    val tomorrowHomeworkCount: Int get() = tomorrowPendingCount

    companion object {
        fun demo(): WidgetSnapshot {
            val demoLessons = listOf(
                LessonScheduleItem(
                    id = "1",
                    subject = "Алгебра",
                    lessonNumber = 1,
                    startTime = "08:30",
                    endTime = "09:15",
                    room = "304",
                    teacherName = "Иванова Е.А.",
                    mark = 5,
                    rawMark = "5"
                ),
                LessonScheduleItem(
                    id = "2",
                    subject = "Физика",
                    lessonNumber = 2,
                    startTime = "09:25",
                    endTime = "10:10",
                    room = "212",
                    teacherName = "Петров В.С.",
                    isOngoing = true
                ),
                LessonScheduleItem(
                    id = "3",
                    subject = "История",
                    lessonNumber = 3,
                    startTime = "10:25",
                    endTime = "11:10",
                    room = "118",
                    teacherName = "Смирнова О.И."
                ),
                LessonScheduleItem(
                    id = "4",
                    subject = "Английский язык",
                    lessonNumber = 4,
                    startTime = "11:25",
                    endTime = "12:10",
                    room = "405",
                    teacherName = "Кузнецова М.Д."
                ),
                LessonScheduleItem(
                    id = "5",
                    subject = "Информатика",
                    lessonNumber = 5,
                    startTime = "12:20",
                    endTime = "13:05",
                    room = "201",
                    teacherName = "Соколов А.Н."
                )
            )
            val demoMarks = listOf(
                MarkItem(id = "m1", subject = "Физика", value = 5, rawValue = "5", weight = 2.0, date = "2026-12-02"),
                MarkItem(id = "m2", subject = "Алгебра", value = 4, rawValue = "4", weight = 1.5, date = "2026-12-01"),
                MarkItem(id = "m3", subject = "История", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-30"),
                MarkItem(id = "m4", subject = "Русский язык", value = 5, rawValue = "5", weight = 1.0, date = "2026-11-29")
            )
            val demoSubjects = listOf(
                SubjectSummary(subject = "Физика", averageMark = 4.85, marks = listOf(demoMarks[0])),
                SubjectSummary(subject = "Алгебра", averageMark = 4.58, marks = listOf(demoMarks[1])),
                SubjectSummary(subject = "История", averageMark = 4.92, marks = listOf(demoMarks[2])),
                SubjectSummary(subject = "Русский язык", averageMark = 4.75, marks = listOf(demoMarks[3]))
            )
            val demoHw = listOf(
                HomeworkItem(id = "h1", subject = "Алгебра", description = "№ 412 (а, б), № 415 письменно в тетради", dueDate = "Завтра", hasDigitalTest = false),
                HomeworkItem(id = "h2", subject = "Физика", description = "ЦДЗ: Законы сохранения импульса", dueDate = "Завтра", hasDigitalTest = true),
                HomeworkItem(id = "h3", subject = "История", description = "Параграф 14, конспект дат", dueDate = "Завтра", hasDigitalTest = false)
            )
            return WidgetSnapshot(
                isLoggedIn = true,
                studentName = "Алексей",
                className = "10А",
                schedule = ActiveLessonStatus(
                    currentLesson = demoLessons[1],
                    nextLesson = demoLessons[2],
                    isBreak = false,
                    isFinishedForDay = false,
                    isShowingTomorrow = false,
                    progress = 0.64f,
                    minutesLeft = 16,
                    phaseLabel = "Идёт 2 урок · 16 мин",
                    lessonsList = demoLessons
                ),
                gpa = 4.78,
                showWeightedGpa = true,
                activePeriodTitle = "2 четверть",
                recentMarks = demoMarks,
                subjects = demoSubjects,
                activePointsCount = 0,
                tomorrowDayTitle = "на завтра",
                tomorrowAllHomeworks = demoHw,
                tomorrowPendingHomeworks = demoHw,
                tomorrowPendingCount = 3,
                tomorrowDoneCount = 0,
                digitalTestCount = 1,
                mealsBalance = MealsBalance(
                    clientBalanceRub = 645.50,
                    dailyLimitRub = 350.0,
                    hotMealSubscribed = true
                ),
                latestVisit = SchoolVisitRecord(date = "Сегодня", timeIn = "08:19", timeOut = "", isCurrentlyInSchool = true),
                attendance = AttendanceSummary(totalLessons = 140, attendedLessons = 132, excusedAbsences = 6, unexcusedAbsences = 2, percentage = 94.3),
                rating = RatingInfo(classRank = 4, totalInClass = 28, parallelRank = 11, totalInParallel = 112, score = 468, rankChange = 2),
                eventsFeed = listOf(
                    FeedEventItem(id = "e1", category = "Оценка", actionLabel = "Добавлено", subjectName = "Физика", formattedTime = "11:40", markValue = "5", markWeight = 2.0),
                    FeedEventItem(id = "e2", category = "Задание", actionLabel = "Добавлено", subjectName = "Алгебра", formattedTime = "10:05", description = "№ 412 (а, б)"),
                    FeedEventItem(id = "e3", category = "Посещение", actionLabel = "Вход", subjectName = "Турникет", formattedTime = "08:19")
                ),
                upcomingVacation = VacationPeriodInfo(title = "Зимние каникулы", startDate = "2026-12-28", endDate = "2027-01-10", daysTotal = 14, isCurrent = false, isUpcoming = true, daysUntilStart = 26),
                nextExam = GovExamItem(name = "ЕГЭ · Профильная математика", date = "2027-05-27", formaGia = "ЕГЭ"),
                updatedAtTime = "23:00"
            )
        }
    }
}

object WidgetStateReader {

    private const val CACHE_TTL_MS = 1_500L
    private const val BATCH_MAX_WALL_DRIFT_MS = 15_000L

    private val ISO_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)

    private data class CachedSnapshot(
        val snapshot: WidgetSnapshot,
        val elapsedMs: Long,
        val wallMs: Long,
        val dateIso: String
    )

    private val cacheLock = Any()
    private val batchDepth = AtomicInteger(0)

    @Volatile
    private var cachedSnapshot: CachedSnapshot? = null

    fun invalidateCache() {
        synchronized(cacheLock) {
            cachedSnapshot = null
        }
    }

    internal fun beginBatch() {
        invalidateCache()
        batchDepth.incrementAndGet()
    }

    internal fun endBatch() {
        if (batchDepth.decrementAndGet() <= 0) {
            batchDepth.set(0)
            invalidateCache()
        }
    }

    private fun isCacheValid(
        entry: CachedSnapshot,
        elapsedNow: Long,
        nowMs: Long,
        todayIso: String
    ): Boolean {
        if (entry.dateIso != todayIso) return false
        val inBatch = batchDepth.get() > 0
        val maxAgeMs = if (inBatch) BATCH_MAX_WALL_DRIFT_MS else CACHE_TTL_MS
        return (inBatch || (elapsedNow - entry.elapsedMs in 0L..CACHE_TTL_MS)) &&
            kotlin.math.abs(nowMs - entry.wallMs) <= maxAgeMs
    }

    fun read(context: Context, nowMs: Long = System.currentTimeMillis()): WidgetSnapshot {
        val todayIso = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate().format(ISO_DATE_FORMATTER)
        val elapsedNow = SystemClock.elapsedRealtime()
        cachedSnapshot?.let { entry ->
            if (isCacheValid(entry, elapsedNow, nowMs, todayIso)) {
                return entry.snapshot
            }
        }
        synchronized(cacheLock) {
            val elapsedCheck = SystemClock.elapsedRealtime()
            cachedSnapshot?.let { entry ->
                if (isCacheValid(entry, elapsedCheck, nowMs, todayIso)) {
                    return entry.snapshot
                }
            }
            val fresh = readFresh(context, nowMs)
            cachedSnapshot = CachedSnapshot(
                snapshot = fresh,
                elapsedMs = SystemClock.elapsedRealtime(),
                wallMs = nowMs,
                dateIso = todayIso
            )
            return fresh
        }
    }

    private fun readFresh(context: Context, nowMs: Long): WidgetSnapshot {
        val session = SessionManager(context)
        val profile: StudentProfile? = runCatching { session.cachedProfile }.getOrNull()
        val nowZoned = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault())
        val todayDate = nowZoned.toLocalDate()
        val todayStr = todayDate.format(ISO_DATE_FORMATTER)
        val tomorrowStr = todayDate.plusDays(1).format(ISO_DATE_FORMATTER)

        val weekSchedule = runCatching { session.cachedWeekSchedule }.getOrNull().orEmpty()
        val rawToday = weekSchedule[todayStr]
            ?: runCatching { session.cachedScheduleToday }.getOrNull().orEmpty()
                .filter { it.date.isBlank() || it.date == todayStr }
        val rawTomorrow = weekSchedule[tomorrowStr]
            ?: runCatching { session.cachedScheduleTomorrow }.getOrNull().orEmpty()
                .filter { it.date.isBlank() || it.date == tomorrowStr }

        val todayList = filterLessons(rawToday, session.hideExtraActivities)
        val tomorrowList = if (session.widgetAutoTomorrow) {
            filterLessons(rawTomorrow, session.hideExtraActivities)
        } else {
            emptyList()
        }

        val scheduleStatus = computeScheduleStatus(todayList, tomorrowList, nowMs)

        // Resolve active study period exactly like MarksScreen
        val rawSubjects = runCatching { session.cachedSubjectSummaries }.getOrNull().orEmpty()
        val periodsSchedules = runCatching { session.cachedPeriodsSchedules }.getOrNull().orEmpty()
        val corePeriods = runCatching { session.cachedCorePeriods }.getOrNull().orEmpty()
        val showWeighted = session.showWeightedGpa

        val studyPeriods = runCatching {
            DateUtils.resolveStudyPeriods(
                periodsSchedules = periodsSchedules,
                subjectSummaries = rawSubjects,
                periodMode = session.studyPeriodMode,
                className = profile?.className.orEmpty(),
                todayOverride = todayStr,
                corePeriods = corePeriods
            )
        }.getOrDefault(emptyList())

        val latestCompletedPeriod = studyPeriods
            .filter { it.endDate.isNotBlank() && it.endDate < todayStr }
            .maxByOrNull { it.endDate }

        val currentPeriod = studyPeriods.firstOrNull { it.isCurrent }
        val isCurrentActiveToday = currentPeriod != null &&
            currentPeriod.startDate.isNotBlank() &&
            currentPeriod.endDate.isNotBlank() &&
            todayStr in currentPeriod.startDate..currentPeriod.endDate
        val currentHasMarks = currentPeriod != null && rawSubjects.any { subj ->
            val hasPeriodData = subj.periods.any { p ->
                (p.title.contains(currentPeriod.title, ignoreCase = true) ||
                    currentPeriod.title.contains(p.title, ignoreCase = true)) &&
                    (p.marks.isNotEmpty() || p.average > 0.0 || !p.fixedValue.isNullOrBlank())
            }
            val hasDateMarks = currentPeriod.startDate.isNotBlank() && currentPeriod.endDate.isNotBlank() &&
                subj.marks.any { m ->
                    val d = m.date.substringBefore("T").trim()
                    d.isNotBlank() && d in currentPeriod.startDate..currentPeriod.endDate
                }
            hasPeriodData || hasDateMarks
        }
        val activePeriod = if (currentPeriod != null && (currentHasMarks || isCurrentActiveToday)) {
            currentPeriod
        } else {
            latestCompletedPeriod ?: currentPeriod ?: studyPeriods.firstOrNull()
        }

        val scopedSubjects = if (activePeriod != null) {
            rawSubjects.map { subj ->
                DateUtils.scopeSubjectToPeriod(
                    subj = subj,
                    period = activePeriod,
                    showWeighted = showWeighted,
                    latestCompletedPeriod = latestCompletedPeriod,
                    today = todayStr
                )
            }
        } else {
            rawSubjects
        }

        // Put subjects that actually have marks/averages first, then sort alphabetically/by average
        val orderedSubjects = scopedSubjects.sortedWith(
            compareByDescending<SubjectSummary> { it.getEffectiveAverage(showWeighted) > 0.0 || it.marks.isNotEmpty() || !it.finalMark.isNullOrBlank() }
                .thenByDescending { it.getEffectiveAverage(showWeighted) }
                .thenBy { it.subject }
        )

        val gpa = computeGpa(profile, orderedSubjects, showWeighted)
        val recentMarks = collectUniqueMarks(rawSubjects)
            .sortedWith(
                compareByDescending<MarkItem> {
                    it.date.substringBefore("T").trim().ifBlank { it.createdAt?.substringBefore("T")?.trim().orEmpty() }
                }.thenByDescending {
                    it.createdAt.orEmpty()
                }.thenByDescending {
                    it.id.toLongOrNull() ?: 0L
                }
            )
            .take(15)
        val periodMarks = collectUniqueMarks(orderedSubjects)
        val activePoints = periodMarks.count { mark ->
            val hasPoint = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
            hasPoint && !mark.isPointExpired && !mark.isPointCorrected
        }
        val expiredPoints = periodMarks.count { mark ->
            val hasPoint = mark.isPoint || !mark.pointDate.isNullOrBlank() || mark.rawValue.endsWith(".") || mark.rawValue == "."
            hasPoint && mark.isPointExpired && !mark.isPointCorrected
        }

        // Homework STRICTLY for tomorrow / next school day (matches HomeworkScreen & DashboardScreen)
        val nextSchoolDayInfo = computeNextSchoolDayInfo()
        val allHw = session.cachedHomeworkList.orEmpty()
        val tomorrowAllHw = allHw.filter { it.matchesNextSchoolDay(nextSchoolDayInfo) }
        val tomorrowPendingHw = tomorrowAllHw.filter { !it.isDone }
        val tomorrowDoneCount = (tomorrowAllHw.size - tomorrowPendingHw.size).coerceAtLeast(0)
        val digitalTests = tomorrowPendingHw.count { it.hasDigitalTest || it.testMaterials.isNotEmpty() }

        val attendance = session.cachedAttendance
        val latestVisit = attendance?.visits?.firstOrNull()
            ?: attendance?.days?.firstNotNullOfOrNull { it.visits.lastOrNull() }

        val vacation = computeUpcomingVacation(periodsSchedules, nowMs)
        val nextExam = session.cachedGovExams.orEmpty().firstOrNull()
        val timeFmt = nowZoned.toLocalTime().format(TIME_FORMATTER)

        return WidgetSnapshot(
            isLoggedIn = session.isLoggedIn,
            studentName = profile?.firstName?.ifBlank { "Ученик" } ?: "Ученик",
            className = profile?.className.orEmpty(),
            schedule = scheduleStatus,
            gpa = gpa,
            showWeightedGpa = showWeighted,
            activePeriodTitle = activePeriod?.shortTitle?.ifBlank { activePeriod.title } ?: "Оценки",
            recentMarks = recentMarks,
            subjects = orderedSubjects,
            activePointsCount = activePoints,
            tomorrowDayTitle = nextSchoolDayInfo.dayTitle,
            tomorrowAllHomeworks = tomorrowAllHw,
            tomorrowPendingHomeworks = tomorrowPendingHw,
            tomorrowPendingCount = tomorrowPendingHw.size,
            tomorrowDoneCount = tomorrowDoneCount,
            digitalTestCount = digitalTests,
            mealsBalance = session.cachedMealsBalance,
            latestVisit = latestVisit,
            attendance = attendance,
            rating = session.cachedRatingInfo,
            eventsFeed = session.cachedEventsFeed.orEmpty().take(20),
            upcomingVacation = vacation,
            nextExam = nextExam,
            updatedAtTime = timeFmt,
            wavyProgress = session.widgetWavyProgress,
            liveProgressBg = session.widgetLiveProgressBg,
            showRoom = session.widgetShowRoom,
            hideBalance = session.widgetHideBalance,
            widgetFontId = session.widgetFontId,
            widgetFontScale = session.widgetFontScale,
            widgetFontWeightDelta = session.widgetFontWeightDelta,
            fiveColorThreshold = session.fiveColorThreshold.toDouble(),
            expiredPointsCount = expiredPoints,
            widgetTickIntervalSec = session.widgetTickIntervalSec
        )
    }

    private fun filterLessons(list: List<LessonScheduleItem>, hideExtra: Boolean): List<LessonScheduleItem> {
        val processed = list
            .filter { !hideExtra || !it.isExtraActivity }
            .map { item ->
                val cleanRoom = item.room.trim()
                    .removePrefix("Каб. ")
                    .removePrefix("каб. ")
                    .removePrefix("к. ")
                    .removePrefix("к.")
                    .trim()
                    .let { raw ->
                        if (raw.equals("Колледж", ignoreCase = true) ||
                            raw.equals("Кабинет", ignoreCase = true) ||
                            raw == "—" ||
                            raw == "-"
                        ) "" else raw
                    }
                if (cleanRoom == item.room) item else item.copy(room = cleanRoom)
            }
            .sortedBy { parseMinutesOfDay(it.startTime) ?: (it.lessonNumber * 60) }

        return if (hideExtra) {
            processed.mapIndexed { index, item -> item.copy(lessonNumber = index + 1) }
        } else {
            processed
        }
    }

    private fun collectUniqueMarks(subjects: List<SubjectSummary>): List<MarkItem> =
        subjects
            .flatMap { subj ->
                subj.marks.map { m ->
                    if (m.subject.isBlank()) m.copy(subject = subj.subject, subjectId = subj.subjectId)
                    else m
                }
            }
            .distinctBy { m ->
                if (m.id.isNotBlank()) m.id
                else "${m.subject}_${m.date}_${m.rawValue}_${m.createdAt}"
            }

    private fun computeGpa(
        profile: StudentProfile?,
        subjects: List<SubjectSummary>,
        showWeighted: Boolean
    ): Double {
        val valid = subjects.map { it.getEffectiveAverage(showWeighted) }.filter { it > 0.0 }
        if (valid.isNotEmpty()) return valid.average()
        return profile?.gpa ?: 0.0
    }

    fun computeScheduleStatus(
        todayList: List<LessonScheduleItem>,
        tomorrowList: List<LessonScheduleItem>,
        nowMs: Long
    ): ActiveLessonStatus {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        if (todayList.isEmpty()) {
            val firstTomorrow = tomorrowList.firstOrNull()
            return ActiveLessonStatus(
                currentLesson = null,
                nextLesson = firstTomorrow,
                isBreak = false,
                isFinishedForDay = true,
                isShowingTomorrow = tomorrowList.isNotEmpty(),
                progress = 0f,
                minutesLeft = 0,
                phaseLabel = if (tomorrowList.isNotEmpty()) "Завтра · ${tomorrowList.size} ур." else "Нет уроков",
                lessonsList = tomorrowList
            )
        }

        for (i in todayList.indices) {
            val lesson = todayList[i]
            val startMin = parseMinutesOfDay(lesson.startTime)
            val endMin = parseMinutesOfDay(lesson.endTime)
            if (startMin != null && endMin != null && endMin > startMin) {
                if (nowMinutes in startMin until endMin) {
                    val total = (endMin - startMin).coerceAtLeast(1)
                    val elapsed = (nowMinutes - startMin).coerceIn(0, total)
                    val progress = elapsed.toFloat() / total.toFloat()
                    val left = (endMin - nowMinutes).coerceAtLeast(1)
                    val next = todayList.getOrNull(i + 1)
                    return ActiveLessonStatus(
                        currentLesson = lesson,
                        nextLesson = next,
                        isBreak = false,
                        isFinishedForDay = false,
                        isShowingTomorrow = false,
                        progress = progress,
                        minutesLeft = left,
                        phaseLabel = "Идёт ${lesson.lessonNumber} ур. · $left мин",
                        lessonsList = todayList
                    )
                }
            }
        }

        for (i in todayList.indices) {
            val lesson = todayList[i]
            val startMin = parseMinutesOfDay(lesson.startTime) ?: continue
            if (nowMinutes < startMin) {
                val prevLesson = todayList.getOrNull(i - 1)
                val prevEndMin = prevLesson?.let { parseMinutesOfDay(it.endTime) }
                val isBreak = prevEndMin != null && nowMinutes >= prevEndMin
                val left = (startMin - nowMinutes).coerceAtLeast(1)
                val breakProgress = if (isBreak && prevEndMin != null) {
                    val breakLen = (startMin - prevEndMin).coerceAtLeast(1)
                    ((nowMinutes - prevEndMin).toFloat() / breakLen.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val timeText = formatMinutesReadable(left)
                val label = if (isBreak) {
                    "Перемена · $timeText"
                } else {
                    "Через $timeText · ${lesson.startTime}"
                }
                return ActiveLessonStatus(
                    currentLesson = null,
                    nextLesson = lesson,
                    isBreak = isBreak,
                    isFinishedForDay = false,
                    isShowingTomorrow = false,
                    progress = breakProgress,
                    minutesLeft = left,
                    phaseLabel = label,
                    lessonsList = todayList
                )
            }
        }

        val showTomorrow = tomorrowList.isNotEmpty()
        return ActiveLessonStatus(
            currentLesson = null,
            nextLesson = tomorrowList.firstOrNull(),
            isBreak = false,
            isFinishedForDay = true,
            isShowingTomorrow = showTomorrow,
            progress = 1f,
            minutesLeft = 0,
            phaseLabel = if (showTomorrow) "Завтра · ${tomorrowList.size} ур." else "Уроки окончены",
            lessonsList = if (showTomorrow) tomorrowList else todayList
        )
    }

    fun formatMinutesCompact(minutes: Int): String {
        if (minutes <= 0) return "—"
        if (minutes < 60) return "${minutes}м"
        val hours = minutes / 60
        return "${hours}ч"
    }

    fun formatMinutesReadable(minutes: Int): String {
        if (minutes <= 0) return "0 мин"
        if (minutes < 60) return "$minutes мин"
        val hours = minutes / 60
        val rem = minutes % 60
        return if (rem == 0) "$hours ч" else "$hours ч $rem мин"
    }

    private fun parseMinutesOfDay(timeStr: String?): Int? {
        if (timeStr.isNullOrBlank()) return null
        val clean = timeStr.trim().substringBefore(" ")
        val parts = clean.split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return h * 60 + m
    }

    private fun computeUpcomingVacation(
        periods: List<PeriodScheduleItemDTO>,
        nowMs: Long
    ): VacationPeriodInfo? {
        if (periods.isEmpty()) return null
        val todayDate = Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()
        val todayStr = todayDate.format(ISO_DATE_FORMATTER)

        val vacationDays = periods
            .filter {
                (it.type.equals("vacation", ignoreCase = true) ||
                    it.title.contains("каникул", ignoreCase = true)) &&
                    it.date >= todayStr
            }
            .sortedBy { it.date }

        val firstDay = vacationDays.firstOrNull() ?: return null
        val startDate = runCatching { LocalDate.parse(firstDay.date, ISO_DATE_FORMATTER) }.getOrNull() ?: return null
        val diffDays = ChronoUnit.DAYS.between(todayDate, startDate).toInt()
        val isCurrent = diffDays <= 0

        var count = 1
        var prevDate = startDate
        for (i in 1 until vacationDays.size) {
            val d = runCatching { LocalDate.parse(vacationDays[i].date, ISO_DATE_FORMATTER) }.getOrNull() ?: break
            val gap = ChronoUnit.DAYS.between(prevDate, d)
            if (gap <= 2L) {
                count += gap.toInt().coerceAtLeast(1)
                prevDate = d
            } else {
                break
            }
        }

        return VacationPeriodInfo(
            title = firstDay.title.ifBlank { "Каникулы" },
            startDate = firstDay.date,
            endDate = prevDate.format(ISO_DATE_FORMATTER),
            daysTotal = count,
            isCurrent = isCurrent,
            isUpcoming = !isCurrent,
            daysUntilStart = diffDays.coerceAtLeast(0)
        )
    }
}
