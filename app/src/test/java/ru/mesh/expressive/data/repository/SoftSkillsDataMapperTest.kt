package ru.mesh.expressive.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.data.model.SoftSkillsGroupResultDTO
import ru.mesh.expressive.data.model.SoftSkillsQuestionGroupTemplateDTO
import ru.mesh.expressive.data.model.SoftSkillsQuestionTemplateDTO
import ru.mesh.expressive.data.model.SoftSkillsQuestionsAnswersResponseDTO
import ru.mesh.expressive.data.model.SoftSkillsResultItemDTO
import ru.mesh.expressive.data.model.SoftSkillsStudentSurveyResponseDTO
import ru.mesh.expressive.data.model.SoftSkillsTeacherInfo
import ru.mesh.expressive.data.model.SoftSkillsUiState
import java.time.LocalDate

class SoftSkillsDataMapperTest {

    private val template = SoftSkillsQuestionsAnswersResponseDTO(
        questionGroups = listOf(
            SoftSkillsQuestionGroupTemplateDTO(
                questionGroupId = 1L,
                questionGroupNumber = 1,
                questionGroupName = "Группа",
                questions = listOf(
                    SoftSkillsQuestionTemplateDTO(1L, "Вопрос 1", 1),
                    SoftSkillsQuestionTemplateDTO(2L, "Вопрос 2", 2)
                )
            )
        ),
        totalQuestionsCount = 2,
        answers = emptyList()
    )

    private fun result(
        questionId: Long,
        weight: Int,
        recordId: Long
    ) = SoftSkillsResultItemDTO(
        id = recordId,
        questionId = questionId,
        question = "Вопрос $questionId",
        questionNumber = questionId.toInt(),
        answerId = if (weight > 0) 3L else 5L,
        answer = if (weight > 0) "Оценка $weight" else "Пока оценки нет",
        answerWeight = weight
    )

    private fun teacher(
        staffId: Long,
        weight: Int,
        secondWeight: Int = weight
    ) = SoftSkillsTeacherInfo(
        staffId = staffId,
        organizationId = 20L,
        teacherFio = "Учитель $staffId",
        subjects = emptyList(),
        surveyId = 100L + staffId,
        results = listOf(
            SoftSkillsGroupResultDTO(
                questionGroupId = 1L,
                questionGroupNumber = 1,
                questionGroupName = "Группа",
                questions = listOf(
                    result(questionId = 1L, weight = weight, recordId = staffId * 10 + 1),
                    result(questionId = 2L, weight = secondWeight, recordId = staffId * 10 + 2)
                )
            )
        )
    )

    @Test
    fun `difficult to answer is not a grade`() {
        assertTrue(SoftSkillsDataMapper.hasAnswer(result(1L, 25, 1L)))
        assertTrue(SoftSkillsDataMapper.isGraded(result(1L, 25, 2L)))
        assertTrue(SoftSkillsDataMapper.isGraded(result(1L, 100, 3L)))

        // «Затрудняюсь ответить» / «Пока оценки нет» — это не оценка в 0%.
        val noGrade = result(1L, 0, 4L)
        assertTrue(SoftSkillsDataMapper.hasAnswer(noGrade))
        assertFalse(SoftSkillsDataMapper.isGraded(noGrade))

        assertFalse(
            SoftSkillsDataMapper.hasAnswer(
                SoftSkillsResultItemDTO(answerId = 0L, answer = null, answerWeight = 0)
            )
        )
        assertFalse(SoftSkillsDataMapper.isGraded(null))
    }

    @Test
    fun `difficult to answer stays visible but is not averaged`() {
        val student = SoftSkillsStudentSurveyResponseDTO(
            studentResults = listOf(
                SoftSkillsGroupResultDTO(
                    questionGroupId = 1L,
                    questionGroupNumber = 1,
                    questionGroupName = "Группа",
                    questions = listOf(
                        SoftSkillsResultItemDTO(
                            id = 11L,
                            questionId = 1L,
                            question = "Вопрос 1",
                            questionNumber = 1,
                            answerId = 1L,
                            answer = "Мне сложно так делать",
                            answerWeight = 25
                        ),
                        result(questionId = 2L, weight = 0, recordId = 12L)
                    )
                )
            )
        )

        val groups = SoftSkillsDataMapper.buildGroups(
            template = template,
            studentSurvey = student,
            teachers = listOf(teacher(staffId = 10L, weight = 100, secondWeight = 0))
        )
        val group = groups.single()
        val first = group.questions.first { it.questionId == 1L }
        val second = group.questions.first { it.questionId == 2L }

        assertEquals(100, first.teacherWeightFor(10L) ?: -1)
        assertEquals(25, first.studentWeight ?: -1)
        assertEquals("Мне сложно так делать", first.studentAnswerText)

        assertNull(second.teacherWeightFor(10L))
        assertNull(second.studentWeight)
        assertEquals("Пока оценки нет", second.studentAnswerText)
        assertEquals(1, second.teacherEntries.size)
        assertEquals(0, second.teacherEntries.single().answerWeight)

        assertEquals(100.0, group.averageTeacherWeight(10L) ?: -1.0, 0.001)
        assertEquals(25.0, group.averageStudentWeight() ?: -1.0, 0.001)

        val state = SoftSkillsUiState(groups = groups)
        assertEquals(100.0, state.overallTeacherAverage ?: -1.0, 0.001)
        assertEquals(25.0, state.overallStudentAverage ?: -1.0, 0.001)
    }

    @Test
    fun `difficult to answer teacher does not lower summary average`() {
        val teachers = listOf(
            teacher(staffId = 1L, weight = 75),
            teacher(staffId = 2L, weight = 100),
            teacher(staffId = 3L, weight = 100),
            teacher(staffId = 4L, weight = 100),
            teacher(staffId = 5L, weight = 100),
            teacher(staffId = 6L, weight = 0)
        )

        val groups = SoftSkillsDataMapper.buildGroups(
            template = template,
            studentSurvey = null,
            teachers = teachers
        )
        val group = groups.single()
        val first = group.questions.first { it.questionId == 1L }

        // Пять оценок: 75 + 100 + 100 + 100 + 100 = 475 / 5 = 95.
        assertEquals(95, first.teacherWeightFor(null) ?: -1)
        assertEquals("Среднее по 5 учит. (95%)", first.teacherAnswerTextFor(null))
        assertEquals(6, first.teacherEntries.size)
        assertEquals(1, first.teacherEntries.count { it.answerWeight == 0 })
        assertNull(first.teacherWeightFor(6L))
        assertEquals("Пока оценки нет", first.teacherAnswerTextFor(6L))

        assertEquals(95.0, group.averageTeacherWeight(null) ?: -1.0, 0.001)
        assertEquals(95.0, SoftSkillsUiState(groups = groups).overallTeacherAverage ?: -1.0, 0.001)
    }

    @Test
    fun `demo state starts from the current academic year`() {
        val today = LocalDate.now()
        val startYear = if (today.monthValue >= 9) today.year else today.year - 1
        val expectedName = "$startYear-${startYear + 1}"

        val state = SoftSkillsDataMapper.buildDemoState()
        val selected = state.academicYears.first { it.id == state.selectedAcademicYearId }

        assertEquals(expectedName, state.academicYearName)
        assertEquals(expectedName, selected.name)
        assertTrue(selected.isCurrent)
        assertEquals(state.selectedPeriodId, state.periods.first { it.isCurrent }.periodId)
    }
}
