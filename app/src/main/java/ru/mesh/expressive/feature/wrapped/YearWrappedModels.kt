package ru.mesh.expressive.feature.wrapped

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month

/**
 * Доступность календарных «Итогов года».
 *
 * Показывается с 15 декабря года Y и автоматически скрывается 14 января года Y+1 в 00:00.
 */
object YearWrappedAvailability {
    private const val START_DAY_DECEMBER = 15
    private const val HIDE_DAY_JANUARY = 14

    fun isAvailable(today: LocalDate = LocalDate.now()): Boolean {
        return when (today.month) {
            Month.DECEMBER -> today.dayOfMonth >= START_DAY_DECEMBER
            Month.JANUARY -> today.dayOfMonth < HIDE_DAY_JANUARY
            else -> false
        }
    }

    fun targetCalendarYear(today: LocalDate = LocalDate.now()): Int {
        return if (today.month == Month.JANUARY) today.year - 1 else today.year
    }

    fun millisUntilAutoHide(now: LocalDateTime = LocalDateTime.now()): Long? {
        val today = now.toLocalDate()
        if (!isAvailable(today)) return null
        val hideDate = if (today.month == Month.DECEMBER) {
            LocalDate.of(today.year + 1, Month.JANUARY, HIDE_DAY_JANUARY)
        } else {
            LocalDate.of(today.year, Month.JANUARY, HIDE_DAY_JANUARY)
        }
        val hideAt = hideDate.atStartOfDay()
        val diffMs = Duration.between(now, hideAt).toMillis()
        return diffMs.coerceAtLeast(0L)
    }
}

/**
 * Реактивный Compose-таймер автоскрытия кнопки «Итоги года» ровно 14 января в 00:00,
 * даже если приложение не перезапускалось.
 */
@Composable
fun rememberYearWrappedAvailability(): Pair<Boolean, Int> {
    var available by remember { mutableStateOf(YearWrappedAvailability.isAvailable()) }
    var year by remember { mutableStateOf(YearWrappedAvailability.targetCalendarYear()) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            val currentlyAvailable = YearWrappedAvailability.isAvailable(now.toLocalDate())
            available = currentlyAvailable
            year = YearWrappedAvailability.targetCalendarYear(now.toLocalDate())
            if (!currentlyAvailable) break

            val remainingMs = YearWrappedAvailability.millisUntilAutoHide(now) ?: break
            if (remainingMs <= 0L) {
                available = false
                break
            }
            // Просыпаемся не реже раза в час на случай смены системного времени, и точно в момент скрытия.
            delay(minOf(remainingMs, 3_600_000L))
        }
    }
    return available to year
}

enum class WrappedArchetype(
    val title: String,
    val badgeTag: String,
    val description: String,
    val bookGenre: String
) {
    FIVE_ARCHITECT(
        title = "Архитектор пятёрок",
        badgeTag = "ТОП-КАТЕГОРИЯ",
        description = "Ты строил этот год с ювелирной точностью: пятёрки стали твоей базовой настройкой.",
        bookGenre = "ДОКУМЕНТАЛЬНЫЙ ТРИУМФ"
    ),
    COMEBACK_MASTER(
        title = "Мастер камбэков",
        badgeTag = "СТАЛЬНОЙ ХАРАКТЕР",
        description = "Точки и сложные контрольные тебя не ломали — ты методично закрывал их и шёл вверх.",
        bookGenre = "СПОРТИВНАЯ ДРАМА"
    ),
    IRON_STRATEGIST(
        title = "Железный стратег",
        badgeTag = "СТАБИЛЬНОСТЬ",
        description = "Ровный темп весь календарный год, сильное второе полугодие и минимум лишних просадок.",
        bookGenre = "ИНТЕЛЛЕКТУАЛЬНЫЙ РОМАН"
    ),
    EARLY_BIRD(
        title = "Ранняя пташка",
        badgeTag = "ПЕРВЫЙ У ТУРНИКЕТА",
        description = "Пока город ещё просыпался, ты уже проходил школьный турникет и задавал ритм дню.",
        bookGenre = "УТРЕННЯЯ ХРОНИКА"
    ),
    HOMEWORK_TITAN(
        title = "Титан домашек",
        badgeTag = "ЖЕЛЕЗНАЯ ДИСЦИПЛИНА",
        description = "Сотни заданий, тестов и параграфов — ты закрывал учебный бэклог без пощады.",
        bookGenre = "ЭПИЧЕСКАЯ САГА"
    ),
    ALL_ROUNDER(
        title = "Универсальный боец",
        badgeTag = "БАЛАНС ГОДА",
        description = "Ты прошёл через все предметы, контрольные и четверти года, сохранив свой собственный темп.",
        bookGenre = "ПРИКЛЮЧЕНЧЕСКИЙ РОМАН"
    )
}

data class WrappedFirstMark(
    val subject: String,
    val value: String,
    val dateFormatted: String,
    val controlForm: String
)

data class WrappedSubjectStat(
    val subject: String,
    val averageGpa: Double,
    val marksCount: Int,
    val fivesCount: Int,
    val foursCount: Int,
    val threesCount: Int,
    val twosCount: Int,
    val correctedPointsCount: Int
)

data class WrappedMonthStat(
    val monthNumber: Int, // 1..12
    val shortLabel: String, // Я, Ф, М...
    val fullName: String,
    val marksCount: Int,
    val averageGpa: Double
)

data class WrappedStreakMark(
    val subject: String,
    val dateFormatted: String,
    val controlForm: String
)

data class WrappedStreakInfo(
    val bestFivesStreak: Int,
    val bestGoodStreak: Int, // 4 и 5 подряд
    val fivesStreakRange: String,
    val fivesStreakMarks: List<WrappedStreakMark> = emptyList()
)

data class WrappedHalfYearComparison(
    val springMarksCount: Int,
    val springGpa: Double,
    val autumnMarksCount: Int,
    val autumnGpa: Double
) {
    val gpaDelta: Double get() = if (springGpa > 0.0 && autumnGpa > 0.0) autumnGpa - springGpa else 0.0
}

data class WrappedSchoolTimeStats(
    val totalMinutes: Int,
    val totalDaysVisited: Int,
    val averageMinutesPerDay: Int,
    val earliestArrivalTime: String,
    val earliestArrivalDate: String,
    val latestExitTime: String,
    val latestExitDate: String,
    val averageArrivalTime: String,
    val longestDayMinutes: Int,
    val longestDayDate: String,
    val hasTurnstileData: Boolean,
    val estimatedDaysCount: Int = 0
) {
    val totalHours: Int get() = totalMinutes / 60
}

data class WrappedAttendanceStats(
    val visitedDays: Int,
    val missedDays: Int,
    val missedLessons: Int,
    val attendanceRatePercent: Int
)

data class WrappedHomeworkStats(
    val totalAssigned: Int,
    val completedCount: Int,
    val digitalTestsCount: Int,
    val topHomeworkSubject: String,
    val topHomeworkSubjectCount: Int
) {
    val completionPercent: Int
        get() = if (totalAssigned > 0) ((completedCount * 100.0) / totalAssigned).toInt().coerceIn(0, 100) else 0
}

data class WrappedCanteenAndWeekdayStats(
    val totalSpentRub: Int,
    val ordersCount: Int,
    val favoriteDish: String,
    val hasCanteenData: Boolean,
    val luckiestWeekday: String,
    val luckiestWeekdayGpa: Double,
    val busiestWeekday: String,
    val busiestWeekdayMarks: Int
)

data class WrappedBookSummary(
    val title: String,
    val subtitle: String,
    val blurb: String,
    val pagesCount: Int
)

data class YearWrappedData(
    val year: Int,
    val studentName: String,
    val className: String,
    val schoolName: String,
    val isDemo: Boolean = false,
    val firstMark: WrappedFirstMark,
    val totalMarks: Int,
    val avgMarksPerSchoolWeek: Double,
    val fivesCount: Int,
    val foursCount: Int,
    val threesCount: Int,
    val twosCount: Int,
    val pointsCount: Int,
    val correctedPointsCount: Int,
    val yearWeightedGpa: Double,
    val totalWeightSum: Double,
    val topSubject: WrappedSubjectStat,
    val topSubjectRarity: String,
    val top5Subjects: List<WrappedSubjectStat>,
    val mostActiveSubject: WrappedSubjectStat,
    val hardestSubject: WrappedSubjectStat?,
    val monthlyStats: List<WrappedMonthStat>,
    val peakMonth: WrappedMonthStat,
    val bestGpaMonth: WrappedMonthStat,
    val halvesComparison: WrappedHalfYearComparison,
    val streakInfo: WrappedStreakInfo,
    val controlWorksCount: Int,
    val maxMarkWeight: Double,
    val maxWeightSubject: String,
    val schoolTime: WrappedSchoolTimeStats,
    val attendance: WrappedAttendanceStats,
    val homework: WrappedHomeworkStats,
    val canteenAndWeekday: WrappedCanteenAndWeekdayStats,
    val archetype: WrappedArchetype,
    val book: WrappedBookSummary
) {
    val fivesPercent: Int
        get() {
            val graded = fivesCount + foursCount + threesCount + twosCount
            return if (graded > 0) ((fivesCount * 100.0) / graded).toInt() else 0
        }
}

sealed interface YearWrappedUiState {
    data object Idle : YearWrappedUiState
    data class Loading(
        val progress: Float,
        val stageLabel: String
    ) : YearWrappedUiState
    data class Ready(val data: YearWrappedData) : YearWrappedUiState
    data class Error(val message: String) : YearWrappedUiState
}

object YearWrappedDemoFactory {
    fun create(
        year: Int = YearWrappedAvailability.targetCalendarYear(),
        studentName: String = "Алексей",
        className: String = "9-А",
        schoolName: String = "ГБОУ Лицей № 1580"
    ): YearWrappedData {
        val top5 = listOf(
            WrappedSubjectStat("Информатика", 4.94, 42, 39, 3, 0, 0, 2),
            WrappedSubjectStat("Алгебра", 4.82, 68, 56, 11, 1, 0, 4),
            WrappedSubjectStat("Английский язык", 4.78, 54, 43, 10, 1, 0, 1),
            WrappedSubjectStat("Физика", 4.66, 47, 33, 12, 2, 0, 3),
            WrappedSubjectStat("История", 4.59, 36, 23, 11, 2, 0, 1)
        )
        val months = listOf(
            WrappedMonthStat(1, "Я", "Январь", 38, 4.62),
            WrappedMonthStat(2, "Ф", "Февраль", 56, 4.70),
            WrappedMonthStat(3, "М", "Март", 64, 4.68),
            WrappedMonthStat(4, "А", "Апрель", 72, 4.75),
            WrappedMonthStat(5, "М", "Май", 58, 4.84),
            WrappedMonthStat(6, "И", "Июнь", 4, 5.00),
            WrappedMonthStat(7, "И", "Июль", 0, 0.0),
            WrappedMonthStat(8, "А", "Август", 0, 0.0),
            WrappedMonthStat(9, "С", "Сентябрь", 61, 4.65),
            WrappedMonthStat(10, "О", "Октябрь", 84, 4.79),
            WrappedMonthStat(11, "Н", "Ноябрь", 69, 4.74),
            WrappedMonthStat(12, "Д", "Декабрь", 52, 4.86)
        )
        return YearWrappedData(
            year = year,
            studentName = studentName.ifBlank { "Ученик" },
            className = className.ifBlank { "Класс" },
            schoolName = schoolName.ifBlank { "Московская электронная школа" },
            isDemo = true,
            firstMark = WrappedFirstMark(
                subject = "Алгебра",
                value = "5",
                dateFormatted = "12 января $year",
                controlForm = "Самостоятельная работа"
            ),
            totalMarks = 558,
            avgMarksPerSchoolWeek = 15.5,
            fivesCount = 382,
            foursCount = 148,
            threesCount = 24,
            twosCount = 4,
            pointsCount = 19,
            correctedPointsCount = 17,
            yearWeightedGpa = 4.74,
            totalWeightSum = 642.5,
            topSubject = top5.first(),
            topSubjectRarity = "ЛЕГЕНДАРНЫЙ",
            top5Subjects = top5,
            mostActiveSubject = top5[1],
            hardestSubject = WrappedSubjectStat("Химия", 4.18, 28, 10, 13, 5, 0, 2),
            monthlyStats = months,
            peakMonth = months[9],
            bestGpaMonth = months[11],
            halvesComparison = WrappedHalfYearComparison(
                springMarksCount = 292,
                springGpa = 4.71,
                autumnMarksCount = 266,
                autumnGpa = 4.78
            ),
            streakInfo = WrappedStreakInfo(
                bestFivesStreak = 18,
                bestGoodStreak = 46,
                fivesStreakRange = "14 октября — 29 октября",
                fivesStreakMarks = listOf(
                    WrappedStreakMark("Информатика", "14 октября", "Практическая работа"),
                    WrappedStreakMark("Алгебра", "15 октября", "Ответ на уроке"),
                    WrappedStreakMark("Английский язык", "16 октября", "Аудирование"),
                    WrappedStreakMark("Физика", "17 октября", "Лабораторная работа"),
                    WrappedStreakMark("История", "18 октября", "Работа на уроке"),
                    WrappedStreakMark("Геометрия", "20 октября", "Самостоятельная работа"),
                    WrappedStreakMark("Информатика", "21 октября", "Тест"),
                    WrappedStreakMark("Литература", "22 октября", "Устный ответ"),
                    WrappedStreakMark("Алгебра", "23 октября", "Домашняя работа"),
                    WrappedStreakMark("Русский язык", "24 октября", "Словарный диктант"),
                    WrappedStreakMark("Английский язык", "25 октября", "Проект"),
                    WrappedStreakMark("Биология", "27 октября", "Ответ на уроке"),
                    WrappedStreakMark("Физика", "28 октября", "Решение задач"),
                    WrappedStreakMark("Информатика", "29 октября", "Контрольная работа")
                )
            ),
            controlWorksCount = 64,
            maxMarkWeight = 3.0,
            maxWeightSubject = "Алгебра",
            schoolTime = WrappedSchoolTimeStats(
                totalMinutes = 62_480,
                totalDaysVisited = 168,
                averageMinutesPerDay = 372,
                earliestArrivalTime = "07:42",
                earliestArrivalDate = "19 ноября",
                latestExitTime = "17:48",
                latestExitDate = "8 октября",
                averageArrivalTime = "08:16",
                longestDayMinutes = 535,
                longestDayDate = "8 октября",
                hasTurnstileData = true
            ),
            attendance = WrappedAttendanceStats(
                visitedDays = 168,
                missedDays = 9,
                missedLessons = 42,
                attendanceRatePercent = 95
            ),
            homework = WrappedHomeworkStats(
                totalAssigned = 742,
                completedCount = 638,
                digitalTestsCount = 86,
                topHomeworkSubject = "Алгебра",
                topHomeworkSubjectCount = 128
            ),
            canteenAndWeekday = WrappedCanteenAndWeekdayStats(
                totalSpentRub = 18_450,
                ordersCount = 124,
                favoriteDish = "Слойка с сыром и горячий обед",
                hasCanteenData = true,
                luckiestWeekday = "Четверг",
                luckiestWeekdayGpa = 4.83,
                busiestWeekday = "Вторник",
                busiestWeekdayMarks = 132
            ),
            archetype = WrappedArchetype.FIVE_ARCHITECT,
            book = WrappedBookSummary(
                title = "Алгоритм года: 558 шагов",
                subtitle = "Издание $year • $studentName",
                blurb = "История о том, как $studentName покорил предмет «Информатика» на 4.94, выдержал 64 контрольные и превратил октябрь в свой главный рывок года.",
                pagesCount = 558
            )
        )
    }
}
