package ru.mesh.expressive.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.CorePeriodItemDTO
import ru.mesh.expressive.data.model.SubjectPeriodInfo
import ru.mesh.expressive.data.model.SubjectSummary

class DateUtilsTest {

    @Test
    fun `resolveStudyPeriods handles 3 quarters plus intermediate attestation without falling back to 4 quarters`() {
        val summaries = listOf(
            SubjectSummary(
                subject = "Математика",
                periods = listOf(
                    SubjectPeriodInfo(
                        title = "1 четверть",
                        startDate = "2025-09-01",
                        endDate = "2025-11-23"
                    ),
                    SubjectPeriodInfo(
                        title = "2 четверть",
                        startDate = "2025-12-01",
                        endDate = "2026-02-22"
                    ),
                    SubjectPeriodInfo(
                        title = "3 четверть",
                        startDate = "2026-03-02",
                        endDate = "2026-05-17"
                    ),
                    SubjectPeriodInfo(
                        title = "Промежуточная аттестация",
                        startDate = "2026-05-18",
                        endDate = "2026-05-31"
                    )
                )
            )
        )

        val resolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            className = "7А",
            todayOverride = "2026-04-10"
        )

        assertEquals(4, resolved.size)
        assertEquals(
            listOf("1 четверть", "2 четверть", "3 четверть", "Промежуточная аттестация"),
            resolved.map { it.title }
        )
        assertEquals("ПА", resolved[3].shortTitle)
        assertFalse(resolved[1].isCurrent)
        assertTrue(resolved[2].isCurrent)
        assertEquals("2026-03-02", resolved[2].startDate)
        assertEquals("2026-05-17", resolved[2].endDate)
    }

    @Test
    fun `resolveStudyPeriods recognizes numbered periods and PA without quarter keyword`() {
        val summaries = listOf(
            SubjectSummary(
                subject = "История",
                periods = listOf(
                    SubjectPeriodInfo(title = "1 период", startDate = "2025-09-01", endDate = "2025-11-23"),
                    SubjectPeriodInfo(title = "2 период", startDate = "2025-12-01", endDate = "2026-02-22"),
                    SubjectPeriodInfo(title = "3 период", startDate = "2026-03-02", endDate = "2026-05-17"),
                    SubjectPeriodInfo(title = "ПА", startDate = "", endDate = "")
                )
            )
        )

        val resolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            className = "8Б",
            todayOverride = "2026-05-20"
        )

        assertEquals(4, resolved.size)
        assertEquals(listOf("1 пер.", "2 пер.", "3 пер.", "ПА"), resolved.map { it.shortTitle })
        assertTrue(resolved[2].isCurrent)
    }

    @Test
    fun `normalizePeriodDate converts ru short and full dates to iso`() {
        assertEquals("2025-11-28", DateUtils.normalizePeriodDate("28.11", 2025))
        assertEquals("2026-02-19", DateUtils.normalizePeriodDate("19.02", 2025))
        assertEquals("2026-03-02", DateUtils.normalizePeriodDate("02.03.2026", 2025))
        assertEquals("2026-05-17", DateUtils.normalizePeriodDate("2026-05-17T00:00:00", 2025))
    }

    @Test
    fun `resolveStudyPeriods separates mixed trimesters and quarters in AUTO and manual modes`() {
        val summaries = listOf(
            SubjectSummary(
                subject = "Математика",
                periods = listOf(
                    SubjectPeriodInfo(title = "1 триместр", startDate = "2025-09-01", endDate = "2025-11-23"),
                    SubjectPeriodInfo(title = "2 триместр", startDate = "2025-12-01", endDate = "2026-02-22"),
                    SubjectPeriodInfo(title = "3 триместр", startDate = "2026-03-02", endDate = "2026-05-25")
                )
            ),
            SubjectSummary(
                subject = "Физика",
                periods = listOf(
                    SubjectPeriodInfo(title = "1 триместр", startDate = "2025-09-01", endDate = "2025-11-23"),
                    SubjectPeriodInfo(title = "2 триместр", startDate = "2025-12-01", endDate = "2026-02-22"),
                    SubjectPeriodInfo(title = "3 триместр", startDate = "2026-03-02", endDate = "2026-05-25")
                )
            ),
            SubjectSummary(
                subject = "Физкультура",
                periods = listOf(
                    SubjectPeriodInfo(title = "1 четверть", startDate = "2025-09-01", endDate = "2025-10-25"),
                    SubjectPeriodInfo(title = "2 четверть", startDate = "2025-11-05", endDate = "2025-12-28")
                )
            )
        )

        val autoResolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            todayOverride = "2026-04-10"
        )
        assertEquals(listOf("1 триместр", "2 триместр", "3 триместр"), autoResolved.map { it.title })

        val quartersResolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "QUARTERS",
            todayOverride = "2025-11-20"
        )
        assertEquals(listOf("1 четверть", "2 четверть"), quartersResolved.map { it.title })
    }

    @Test
    fun `resolveStudyPeriods uses corePeriods real school boundaries over hardcoded fallback`() {
        val core = listOf(
            CorePeriodItemDTO(id = 1L, name = "1 триместр", beginDate = "2026-09-01", endDate = "2026-11-27", isVacation = false),
            CorePeriodItemDTO(id = 2L, name = "Каникулы", beginDate = "2026-11-28", endDate = "2026-12-06", isVacation = true),
            CorePeriodItemDTO(id = 3L, name = "2 триместр", beginDate = "2026-12-07", endDate = "2027-02-28", isVacation = false),
            CorePeriodItemDTO(id = 4L, name = "3 триместр", beginDate = "2027-03-01", endDate = "2027-05-31", isVacation = false)
        )

        val resolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = emptyList(),
            periodMode = "TRIMESTERS",
            todayOverride = "2026-11-25",
            corePeriods = core
        )

        assertEquals(3, resolved.size)
        assertEquals("2026-11-27", resolved[0].endDate)
        assertTrue(resolved[0].isCurrent)
        assertFalse(resolved[1].isCurrent)
    }

    @Test
    fun `normalizePeriodDate handles single digit day or numeric october`() {
        assertEquals("2026-09-01", DateUtils.normalizePeriodDate("1.09", 2026))
        assertEquals("2026-10-28", DateUtils.normalizePeriodDate("28.1", 2026))
    }

    @Test
    fun `markCurrentPeriod picks closest period by endDate during vacation`() {
        val core = listOf(
            CorePeriodItemDTO(id = 1L, name = "1 триместр", beginDate = "2026-09-01", endDate = "2026-11-27", isVacation = false),
            CorePeriodItemDTO(id = 2L, name = "2 триместр", beginDate = "2026-12-07", endDate = "2027-02-28", isVacation = false)
        )

        val resolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = emptyList(),
            periodMode = "AUTO",
            todayOverride = "2026-11-29",
            corePeriods = core
        )

        assertTrue(resolved[0].isCurrent)
        assertFalse(resolved[1].isCurrent)
    }

    @Test
    fun `resolveStudyPeriods keeps semesters from subjectSummaries even when corePeriods has 5 school periods`() {
        val core = listOf(
            CorePeriodItemDTO(id = 1L, name = "1 четверть", beginDate = "2025-09-01", endDate = "2025-10-25", isVacation = false),
            CorePeriodItemDTO(id = 2L, name = "2 четверть", beginDate = "2025-11-05", endDate = "2025-12-28", isVacation = false),
            CorePeriodItemDTO(id = 3L, name = "3 четверть", beginDate = "2026-01-12", endDate = "2026-03-20", isVacation = false),
            CorePeriodItemDTO(id = 4L, name = "4 четверть", beginDate = "2026-03-30", endDate = "2026-05-25", isVacation = false),
            CorePeriodItemDTO(id = 5L, name = "Промежуточная аттестация", beginDate = "2026-05-26", endDate = "2026-05-31", isVacation = false)
        )
        val summaries = listOf(
            SubjectSummary(
                subject = "Алгебра",
                periods = listOf(
                    SubjectPeriodInfo(title = "1 полугодие", startDate = "2025-09-01", endDate = "2025-12-28"),
                    SubjectPeriodInfo(title = "2 полугодие", startDate = "2026-01-12", endDate = "2026-05-31")
                )
            )
        )

        val resolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            className = "10А",
            todayOverride = "2025-11-28",
            corePeriods = core
        )

        assertEquals(listOf("1 полугодие", "2 полугодие"), resolved.map { it.title })
        assertTrue(resolved[0].isCurrent)
        assertFalse(resolved[1].isCurrent)
    }

    @Test
    fun `quarters mode does not falsely match ordinal Chetvertyi period`() {
        val core = listOf(
            CorePeriodItemDTO(id = 1L, name = "Первый период", beginDate = "2026-09-01", endDate = "2026-10-16", isVacation = false),
            CorePeriodItemDTO(id = 2L, name = "Второй период", beginDate = "2026-10-26", endDate = "2026-12-04", isVacation = false),
            CorePeriodItemDTO(id = 3L, name = "Третий период", beginDate = "2026-12-14", endDate = "2027-02-19", isVacation = false),
            CorePeriodItemDTO(id = 4L, name = "Четвертый период", beginDate = "2027-03-01", endDate = "2027-04-02", isVacation = false),
            CorePeriodItemDTO(id = 5L, name = "Пятый период", beginDate = "2027-04-12", endDate = "2027-05-26", isVacation = false)
        )
        val summaries = listOf(
            SubjectSummary(
                subject = "Алгебра",
                periods = listOf(
                    SubjectPeriodInfo(title = "Первый период", startDate = "2026-09-01", endDate = "2026-10-16", average = 4.20),
                    SubjectPeriodInfo(title = "Второй период", startDate = "2026-10-26", endDate = "2026-12-04", average = 4.10),
                    SubjectPeriodInfo(title = "Третий период", startDate = "2026-12-14", endDate = "2027-02-19", average = 4.30),
                    SubjectPeriodInfo(title = "Четвертый период", startDate = "2027-03-01", endDate = "2027-04-02", average = 0.0),
                    SubjectPeriodInfo(title = "Пятый период", startDate = "2027-04-12", endDate = "2027-05-26", average = 0.0)
                )
            )
        )

        val quartersResolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "QUARTERS",
            todayOverride = "2026-12-30",
            corePeriods = core
        )

        assertEquals(listOf("1 четверть", "2 четверть", "3 четверть", "4 четверть"), quartersResolved.map { it.title })
        assertTrue(quartersResolved[1].isCurrent)

        val autoResolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            todayOverride = "2026-12-30",
            corePeriods = core
        )
        assertEquals(
            listOf("Первый период", "Второй период", "Третий период", "Четвертый период", "Пятый период"),
            autoResolved.map { it.title }
        )
        assertTrue(autoResolved[2].isCurrent)
    }

    @Test
    fun `auto mode keeps Chetvertyi modul and does not mistake it for quarter`() {
        val summaries = listOf(
            SubjectSummary(
                subject = "Физика",
                periods = listOf(
                    SubjectPeriodInfo(title = "Первый модуль", startDate = "2026-09-01", endDate = "2026-10-04"),
                    SubjectPeriodInfo(title = "Второй модуль", startDate = "2026-10-12", endDate = "2026-11-15"),
                    SubjectPeriodInfo(title = "Третий модуль", startDate = "2026-11-23", endDate = "2026-12-30"),
                    SubjectPeriodInfo(title = "Четвёртый модуль", startDate = "2027-01-11", endDate = "2027-02-21"),
                    SubjectPeriodInfo(title = "Пятый модуль", startDate = "2027-03-01", endDate = "2027-04-11")
                )
            )
        )

        val autoResolved = DateUtils.resolveStudyPeriods(
            periodsSchedules = emptyList(),
            subjectSummaries = summaries,
            periodMode = "AUTO",
            todayOverride = "2026-12-30"
        )
        assertEquals(5, autoResolved.size)
        assertTrue(autoResolved.any { it.title == "Четвёртый модуль" })
        assertTrue(DateUtils.periodTitlesMatch("Четвёртый модуль", "4 модуль"))
        assertTrue(DateUtils.periodTitlesMatch("Четвертый период", "4 период"))
        assertTrue(DateUtils.periodTitlesMatch("Четвертая четверть", "4 четверть"))
        assertFalse(DateUtils.isQuarterTitle("Четвертый период"))
        assertFalse(DateUtils.isQuarterTitle("Четвёртый модуль"))
        assertTrue(DateUtils.isQuarterTitle("Четвертая четверть"))
        assertTrue(DateUtils.isQuarterTitle("4 четв."))
    }
}
