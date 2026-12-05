package ru.mesh.expressive.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.SoftSkillsAcademicYear
import ru.mesh.expressive.data.model.SoftSkillsPeriod
import java.time.LocalDate

class SoftSkillsPeriodsTest {

    private fun period(
        id: Long,
        name: String,
        teacherAnswers: Boolean,
        studentAnswers: Boolean,
        current: Boolean,
        begin: String,
        end: String
    ) = SoftSkillsPeriod(
        periodId = id,
        periodName = name,
        existTeacherAnswer = teacherAnswers,
        existStudentAnswer = studentAnswers,
        isCurrent = current,
        beginDate = begin,
        endDate = end
    )

    private val quarters = listOf(
        period(1L, "Первая четверть", true, false, false, "2026-10-27", "2026-11-01"),
        period(2L, "Вторая четверть", false, false, true, "2026-11-02", "2027-01-10"),
        period(3L, "Третья четверть", false, false, false, "2027-01-11", "2027-03-21"),
        period(4L, "Четвертая четверть", false, false, false, "2027-03-22", "2027-07-06")
    )

    @Test
    fun `default period is the latest one with teacher answers instead of empty current`() {
        val selected = SoftSkillsPeriods.defaultPeriodId(quarters, LocalDate.of(2026, 12, 3))

        assertEquals(1L, selected)
    }

    @Test
    fun `default period is the current one when it already has answers`() {
        val withCurrentAnswers = quarters.map {
            if (it.periodId == 2L) it.copy(existTeacherAnswer = true) else it
        }

        val selected = SoftSkillsPeriods.defaultPeriodId(withCurrentAnswers, LocalDate.of(2026, 12, 3))

        assertEquals(2L, selected)
    }

    @Test
    fun `default period falls back to current when nothing was graded`() {
        val empty = quarters.map { it.copy(existTeacherAnswer = false, existStudentAnswer = false) }

        val selected = SoftSkillsPeriods.defaultPeriodId(empty, LocalDate.of(2026, 12, 3))

        assertEquals(2L, selected)
    }

    @Test
    fun `future quarter with answers does not win over started periods`() {
        val withFutureAnswers = quarters.map {
            if (it.periodId == 3L) it.copy(existTeacherAnswer = true) else it
        }

        val selected = SoftSkillsPeriods.defaultPeriodId(withFutureAnswers, LocalDate.of(2026, 12, 3))

        assertEquals(1L, selected)
    }

    @Test
    fun `first load prefers current academic year over stale demo selection`() {
        val years = listOf(
            SoftSkillsAcademicYear(
                id = 13L,
                name = "2025-2026",
                beginDate = "2025-09-01",
                endDate = "2026-08-31",
                isCurrent = false
            ),
            SoftSkillsAcademicYear(
                id = 14L,
                name = "2026-2027",
                beginDate = "2026-09-01",
                endDate = "2027-08-31",
                isCurrent = true
            )
        )

        val selected = SoftSkillsPeriods.selectAcademicYearId(
            years = years,
            requestedId = null,
            previousId = 13L,
            today = LocalDate.of(2026, 12, 5)
        )

        assertEquals(14L, selected)
    }

    @Test
    fun `explicit academic year selection wins`() {
        val years = listOf(
            SoftSkillsAcademicYear(13L, "2025-2026", "2025-09-01", "2026-08-31", false),
            SoftSkillsAcademicYear(14L, "2026-2027", "2026-09-01", "2027-08-31", true)
        )

        val selected = SoftSkillsPeriods.selectAcademicYearId(
            years = years,
            requestedId = 13L,
            previousId = 14L,
            today = LocalDate.of(2026, 12, 5)
        )

        assertEquals(13L, selected)
    }

    @Test
    fun `stale current flag does not hide the new academic year`() {
        val years = listOf(
            SoftSkillsAcademicYear(13L, "2025-2026", "2025-09-01", "2026-08-31", true),
            SoftSkillsAcademicYear(14L, "2026-2027", "2026-09-01", "2027-08-31", false)
        )

        val selected = SoftSkillsPeriods.selectAcademicYearId(
            years = years,
            previousId = 13L,
            today = LocalDate.of(2026, 12, 5)
        )

        assertEquals(14L, selected)
    }

    @Test
    fun `current academic year is derived from dates when server flag is missing`() {
        val years = listOf(
            SoftSkillsAcademicYear(13L, "2025-2026", "2025-09-01", "2026-08-31", false),
            SoftSkillsAcademicYear(14L, "2026-2027", "2026-09-01", "2027-08-31", false)
        )

        val selected = SoftSkillsPeriods.selectAcademicYearId(
            years = years,
            today = LocalDate.of(2026, 12, 5)
        )

        assertEquals(14L, selected)
    }

    @Test
    fun `period cache is fresh until the next quarter begins`() {
        assertTrue(SoftSkillsPeriods.isCacheFresh(quarters, LocalDate.of(2026, 12, 3)))
        assertTrue(SoftSkillsPeriods.isCacheFresh(quarters, LocalDate.of(2027, 1, 10)))
        assertFalse(SoftSkillsPeriods.isCacheFresh(quarters, LocalDate.of(2027, 1, 11)))
    }

    @Test
    fun `period cache without current period is always stale`() {
        val noCurrent = quarters.map { it.copy(isCurrent = false) }

        assertFalse(SoftSkillsPeriods.isCacheFresh(noCurrent, LocalDate.of(2026, 12, 3)))
    }
}
