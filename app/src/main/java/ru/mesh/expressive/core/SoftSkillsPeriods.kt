package ru.mesh.expressive.core

import ru.mesh.expressive.data.model.SoftSkillsAcademicYear
import ru.mesh.expressive.data.model.SoftSkillsPeriod
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Выбор периода «Учебных навыков» по данным /api/soft_skills/v1/periods.
 *
 * Нельзя по умолчанию открывать текущую четверть, если в ней ещё нет ни одной
 * оценки: пользователь видит пустой экран. По умолчанию берём последний период,
 * где уже есть оценки учителя (или самооценка), и только если оценок нет нигде —
 * текущий период.
 */
object SoftSkillsPeriods {

    /**
     * Выбирает учебный год для первого открытия раздела.
     *
     * Явный выбор пользователя ([requestedId]) всегда главнее. Если его нет,
     * сначала берём серверный `current_year`, затем год, в который попадает
     * текущая дата. Старый `previousId` нужен только как последний fallback:
     * иначе состояние демо-режима/прошлого года навсегда перекрывает новый
     * учебный год, даже когда API уже отдал актуальный.
     */
    fun selectAcademicYearId(
        years: List<SoftSkillsAcademicYear>,
        requestedId: Long? = null,
        previousId: Long? = null,
        today: LocalDate = LocalDate.now()
    ): Long? {
        if (years.isEmpty()) return requestedId ?: previousId

        requestedId?.takeIf { id -> years.any { it.id == id } }?.let { return it }
        currentAcademicYearId(years, today)?.let { return it }
        previousId?.takeIf { id -> years.any { it.id == id } }?.let { return it }
        return years.firstOrNull()?.id
    }

    fun currentAcademicYearId(
        years: List<SoftSkillsAcademicYear>,
        today: LocalDate = LocalDate.now()
    ): Long? {
        val flagged = years.firstOrNull { it.isCurrent }
        if (flagged != null) {
            val begin = parseDate(flagged.beginDate)
            val end = parseDate(flagged.endDate)
            val flagFitsToday = begin == null || (!today.isBefore(begin) && (end == null || !today.isAfter(end)))
            if (flagFitsToday) return flagged.id
        }

        val byDate = years.filter { year ->
            val begin = parseDate(year.beginDate) ?: return@filter false
            val end = parseDate(year.endDate)
            !today.isBefore(begin) && (end == null || !today.isAfter(end))
        }.maxByOrNull { it.beginDate }
        if (byDate != null) return byDate.id

        return years
            .filter { year ->
                val begin = parseDate(year.beginDate) ?: return@filter false
                !today.isBefore(begin)
            }
            .maxByOrNull { it.beginDate }
            ?.id
    }

    fun defaultPeriodId(
        periods: List<SoftSkillsPeriod>,
        today: LocalDate = LocalDate.now()
    ): Long? {
        if (periods.isEmpty()) return null

        val ordered = periods.sortedBy { it.beginDate.ifBlank { "9999-12-31" } }
        val started = ordered.filter { period ->
            val begin = parseDate(period.beginDate)
            begin == null || !begin.isAfter(today)
        }
        val source = started.ifEmpty { ordered }
        return source.lastOrNull { it.existTeacherAnswer }?.periodId
            ?: source.lastOrNull { it.existStudentAnswer }?.periodId
            ?: source.lastOrNull { it.isCurrent }?.periodId
            ?: source.lastOrNull()?.periodId
    }

    /**
     * Кэш периодов валиден, пока не наступил следующий период. Так мы не дёргаем
     * /periods на каждый вход в раздел, но и не показываем старую четверть после
     * её окончания.
     */
    fun isCacheFresh(
        periods: List<SoftSkillsPeriod>,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        if (periods.isEmpty()) return false

        val ordered = periods.sortedBy { it.beginDate.ifBlank { "9999-12-31" } }
        val currentIndex = ordered.indexOfFirst { it.isCurrent }
        if (currentIndex < 0) return false

        val current = ordered[currentIndex]
        val currentBegin = parseDate(current.beginDate) ?: return false
        if (today.isBefore(currentBegin)) return false

        val nextBegin = ordered.drop(currentIndex + 1)
            .mapNotNull { parseDate(it.beginDate) }
            .minOrNull()
        if (nextBegin != null) return today.isBefore(nextBegin)

        val currentEnd = parseDate(current.endDate) ?: return false
        return !today.isAfter(currentEnd)
    }

    fun parseDate(raw: String?): LocalDate? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return try {
            LocalDate.parse(value.take(10))
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
