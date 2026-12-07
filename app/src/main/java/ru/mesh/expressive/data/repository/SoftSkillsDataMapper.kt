package ru.mesh.expressive.data.repository

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import ru.mesh.expressive.data.model.*
import java.time.LocalDate

internal object SoftSkillsDataMapper {

    private val gson = Gson()

    /**
     * В анкете есть отдельный вариант «Затрудняюсь ответить»: сервер отдаёт его
     * как answer_id=5, answer_weight=0 и текст «Пока оценки нет». Это не оценка
     * в 0%, а отсутствие оценки, поэтому такие ответы нельзя подмешивать в
     * средние. Реальные варианты имеют вес 25..100.
     */
    fun hasAnswer(item: SoftSkillsResultItemDTO?): Boolean =
        item != null && (item.answerId > 0L || !item.answer.isNullOrBlank())

    fun isGraded(item: SoftSkillsResultItemDTO?): Boolean =
        item != null && hasAnswer(item) && item.answerWeight > 0

    fun parseAcademicYears(root: JsonElement?): List<SoftSkillsAcademicYear> {
        if (root == null || root.isJsonNull) return emptyList()
        val arrayEl = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject -> root.asJsonObject.getAsJsonArray("items")
                ?: root.asJsonObject.getAsJsonArray("data")
                ?: return emptyList()
            else -> return emptyList()
        }
        val listType = object : TypeToken<List<AcademicYearItemDTO>>() {}.type
        val parsed: List<AcademicYearItemDTO> = runCatching {
            gson.fromJson<List<AcademicYearItemDTO>>(arrayEl, listType)
        }.getOrNull().orEmpty()

        val today = LocalDate.now()
        return parsed
            .filter { it.id > 0L }
            .map { dto ->
                SoftSkillsAcademicYear(
                    id = dto.id,
                    name = dto.name?.takeIf { it.isNotBlank() } ?: "Год #${dto.id}",
                    beginDate = dto.beginDate.orEmpty(),
                    endDate = dto.endDate.orEmpty(),
                    isCurrent = dto.currentYear == true,
                    calendarId = dto.calendarId
                )
            }
            .filter { ay ->
                if (ay.isCurrent) return@filter true
                val begin = runCatching { LocalDate.parse(ay.beginDate.take(10)) }.getOrNull()
                begin == null || !begin.isAfter(today)
            }
            .sortedWith(
                compareByDescending<SoftSkillsAcademicYear> { it.isCurrent }
                    .thenByDescending { it.beginDate }
                    .thenByDescending { it.id }
            )
    }

    fun buildGroups(
        template: SoftSkillsQuestionsAnswersResponseDTO?,
        studentSurvey: SoftSkillsStudentSurveyResponseDTO?,
        teachers: List<SoftSkillsTeacherInfo>
    ): List<SoftSkillsGroupComparison> {
        data class MutableGroupMeta(
            val groupId: Long,
            var groupNumber: Int,
            var groupName: String
        )

        data class MutableQuestionAcc(
            val questionId: Long,
            var questionNumber: Int,
            var questionText: String,
            var studentRecordId: Long? = null,
            var studentAnswerId: Long? = null,
            var studentAnswerText: String? = null,
            var studentWeight: Int? = null,
            val teacherEntries: MutableList<SoftSkillsTeacherAnswerEntry> = mutableListOf()
        )

        val groupsMeta = linkedMapOf<Long, MutableGroupMeta>()
        val questionsByGroup = linkedMapOf<Long, LinkedHashMap<Long, MutableQuestionAcc>>()

        fun ensureGroup(groupId: Long, groupNumber: Int, groupName: String) {
            val existing = groupsMeta[groupId]
            if (existing == null) {
                groupsMeta[groupId] = MutableGroupMeta(
                    groupId = groupId,
                    groupNumber = groupNumber,
                    groupName = groupName
                )
            } else {
                if (existing.groupName.isBlank() && groupName.isNotBlank()) existing.groupName = groupName
                if (existing.groupNumber <= 0 && groupNumber > 0) existing.groupNumber = groupNumber
            }
            questionsByGroup.getOrPut(groupId) { linkedMapOf() }
        }

        fun ensureQuestion(
            groupId: Long,
            questionId: Long,
            questionNumber: Int,
            questionText: String
        ): MutableQuestionAcc {
            val map = questionsByGroup.getOrPut(groupId) { linkedMapOf() }
            val existing = map[questionId]
            return if (existing == null) {
                MutableQuestionAcc(
                    questionId = questionId,
                    questionNumber = questionNumber,
                    questionText = questionText
                ).also { map[questionId] = it }
            } else {
                if (existing.questionText.isBlank() && questionText.isNotBlank()) existing.questionText = questionText
                if (existing.questionNumber <= 0 && questionNumber > 0) existing.questionNumber = questionNumber
                existing
            }
        }

        // 1. Шаблон вопросов (гарантирует полный порядок групп и вопросов)
        template?.questionGroups.orEmpty()
            .sortedBy { it.questionGroupNumber }
            .forEach { grp ->
                ensureGroup(
                    groupId = grp.questionGroupId,
                    groupNumber = grp.questionGroupNumber,
                    groupName = grp.questionGroupName.orEmpty()
                )
                grp.questions.orEmpty()
                    .sortedBy { it.questionNumber }
                    .forEach { q ->
                        ensureQuestion(
                            groupId = grp.questionGroupId,
                            questionId = q.questionId,
                            questionNumber = q.questionNumber,
                            questionText = q.question.orEmpty()
                        )
                    }
            }

        // 2. Самооценка ученика
        studentSurvey?.studentResults.orEmpty()
            .sortedBy { it.questionGroupNumber }
            .forEach { grp ->
                ensureGroup(
                    groupId = grp.questionGroupId,
                    groupNumber = grp.questionGroupNumber,
                    groupName = grp.questionGroupName.orEmpty()
                )
                grp.questions.orEmpty()
                    .sortedBy { it.questionNumber }
                    .forEach { q ->
                        val acc = ensureQuestion(
                            groupId = grp.questionGroupId,
                            questionId = q.questionId,
                            questionNumber = q.questionNumber,
                            questionText = q.question.orEmpty()
                        )
                        if (hasAnswer(q)) {
                            acc.studentRecordId = q.id
                            acc.studentAnswerId = q.answerId
                            acc.studentAnswerText = q.answer
                            // «Затрудняюсь ответить» показываем, но в среднее не берём.
                            acc.studentWeight = q.answerWeight.takeIf { it > 0 }
                        }
                    }
            }

        // 3. Оценки всех учителей (с деаноном ФИО и предметов)
        teachers.forEach { teacher ->
            teacher.results
                .sortedBy { it.questionGroupNumber }
                .forEach { grp ->
                    ensureGroup(
                        groupId = grp.questionGroupId,
                        groupNumber = grp.questionGroupNumber,
                        groupName = grp.questionGroupName.orEmpty()
                    )
                    grp.questions.orEmpty()
                        .sortedBy { it.questionNumber }
                        .forEach { q ->
                            val acc = ensureQuestion(
                                groupId = grp.questionGroupId,
                                questionId = q.questionId,
                                questionNumber = q.questionNumber,
                                questionText = q.question.orEmpty()
                            )
                            if (hasAnswer(q)) {
                                acc.teacherEntries.add(
                                    SoftSkillsTeacherAnswerEntry(
                                        staffId = teacher.staffId,
                                        organizationId = teacher.organizationId,
                                        surveyId = teacher.surveyId,
                                        teacherFio = teacher.teacherFio,
                                        subjectsLabel = teacher.subjectsLabel,
                                        answerRecordId = q.id,
                                        answerId = q.answerId,
                                        answerText = q.answer.orEmpty(),
                                        answerWeight = q.answerWeight
                                    )
                                )
                            }
                        }
                }
        }

        return groupsMeta.values
            .sortedBy { it.groupNumber }
            .map { meta ->
                val qMap = questionsByGroup[meta.groupId].orEmpty()
                SoftSkillsGroupComparison(
                    groupId = meta.groupId,
                    groupNumber = meta.groupNumber,
                    groupName = meta.groupName.ifBlank { "Группа ${meta.groupNumber}" },
                    questions = qMap.values
                        .sortedBy { it.questionNumber }
                        .map { acc ->
                            SoftSkillsQuestionComparison(
                                questionId = acc.questionId,
                                questionNumber = acc.questionNumber,
                                questionText = acc.questionText,
                                studentRecordId = acc.studentRecordId,
                                studentAnswerId = acc.studentAnswerId,
                                studentAnswerText = acc.studentAnswerText,
                                studentWeight = acc.studentWeight,
                                teacherEntries = acc.teacherEntries.toList()
                            )
                        }
                )
            }
    }

    fun buildDemoState(): SoftSkillsUiState {
        val today = LocalDate.now()
        val academicStartYear = if (today.monthValue >= 9) today.year else today.year - 1
        val academicEndYear = academicStartYear + 1
        val academicYearName = "$academicStartYear-$academicEndYear"
        val previousYearName = "${academicStartYear - 1}-$academicStartYear"
        val academicYearId = (academicStartYear - 2012).toLong()
        val previousYearId = academicYearId - 1
        val currentCalendarId = academicYearId + 40
        val previousCalendarId = previousYearId + 40
        val currentPeriodId = 1382211L

        val answerOptions = listOf(
            SoftSkillsAnswerOptionDTO(1L, "Мне сложно так делать", 25),
            SoftSkillsAnswerOptionDTO(2L, "Я стараюсь так делать, но у меня редко получается", 50),
            SoftSkillsAnswerOptionDTO(3L, "Часто мне это удается", 75),
            SoftSkillsAnswerOptionDTO(4L, "Я всегда так делаю", 100),
            SoftSkillsAnswerOptionDTO(5L, "Затрудняюсь ответить", 0)
        )
        fun optText(w: Int): Pair<Long, String> = when (w) {
            100 -> 4L to "Я всегда так делаю"
            75 -> 3L to "Часто мне это удается"
            50 -> 2L to "Я стараюсь так делать, но у меня редко получается"
            25 -> 1L to "Мне сложно так делать"
            else -> 5L to "Затрудняюсь ответить"
        }

        val templateGroups = listOf(
            SoftSkillsQuestionGroupTemplateDTO(
                questionGroupId = 1L,
                questionGroupNumber = 1,
                questionGroupName = "Самоорганизация",
                questions = listOf(
                    SoftSkillsQuestionTemplateDTO(1L, "Выполняю домашние задания, готовлюсь к урокам, поддерживаю рабочее место в порядке", 1),
                    SoftSkillsQuestionTemplateDTO(2L, "Выполняю учебные задания вовремя, правильно распределяю время дома и на уроке", 2)
                )
            ),
            SoftSkillsQuestionGroupTemplateDTO(
                questionGroupId = 2L,
                questionGroupNumber = 2,
                questionGroupName = "Саморегуляция",
                questions = listOf(
                    SoftSkillsQuestionTemplateDTO(5L, "Работаю внимательно, легко переключаюсь между разными задачами", 1),
                    SoftSkillsQuestionTemplateDTO(6L, "Оцениваю свою работу и результаты объективно", 2),
                    SoftSkillsQuestionTemplateDTO(7L, "Соблюдаю дисциплину, веду себя корректно", 3)
                )
            ),
            SoftSkillsQuestionGroupTemplateDTO(
                questionGroupId = 3L,
                questionGroupNumber = 3,
                questionGroupName = "Коммуникация",
                questions = listOf(
                    SoftSkillsQuestionTemplateDTO(11L, "Слушаю собеседника, легко поддерживаю разговор, не перебиваю", 1),
                    SoftSkillsQuestionTemplateDTO(13L, "Общаюсь вежливо, соблюдаю правила и нормы поведения", 2)
                )
            )
        )

        fun buildTeacherResults(weights: Map<Long, Int>, baseId: Long): List<SoftSkillsGroupResultDTO> {
            var recId = baseId
            return templateGroups.map { grp ->
                SoftSkillsGroupResultDTO(
                    questionGroupId = grp.questionGroupId,
                    questionGroupNumber = grp.questionGroupNumber,
                    questionGroupName = grp.questionGroupName,
                    questions = grp.questions.orEmpty().map { q ->
                        val w = weights[q.questionId] ?: 50
                        val (ansId, ansText) = optText(w)
                        SoftSkillsResultItemDTO(
                            id = recId++,
                            questionId = q.questionId,
                            question = q.question,
                            questionNumber = q.questionNumber,
                            answerId = ansId,
                            answer = ansText,
                            answerWeight = w
                        )
                    }
                )
            }
        }

        val t1Results = buildTeacherResults(
            mapOf(1L to 100, 2L to 50, 5L to 50, 6L to 100, 7L to 50, 11L to 100, 13L to 100),
            baseId = 200L
        )
        val t2Results = buildTeacherResults(
            mapOf(1L to 50, 2L to 50, 5L to 100, 6L to 50, 7L to 100, 11L to 50, 13L to 50),
            baseId = 300L
        )
        val studentResults = buildTeacherResults(
            mapOf(1L to 50, 2L to 25, 5L to 50, 6L to 50, 7L to 25, 11L to 100, 13L to 50),
            baseId = 100L
        )

        val teachers = listOf(
            SoftSkillsTeacherInfo(
                staffId = 34795385L,
                organizationId = 79L,
                teacherFio = "Иванова Александра Ивановна",
                subjects = listOf(
                    SoftSkillsSubject(101L, "Русский язык"),
                    SoftSkillsSubject(102L, "Литература")
                ),
                surveyId = 41L,
                results = t1Results,
                averageWeight = t1Results.flatMap { it.questions.orEmpty() }.map { it.answerWeight }.average(),
                answeredCount = 7
            ),
            SoftSkillsTeacherInfo(
                staffId = 41029384L,
                organizationId = 79L,
                teacherFio = "Петров Сергей Николаевич",
                subjects = listOf(SoftSkillsSubject(205L, "Математика")),
                surveyId = 58L,
                results = t2Results,
                averageWeight = t2Results.flatMap { it.questions.orEmpty() }.map { it.answerWeight }.average(),
                answeredCount = 7
            )
        )

        val studentSurvey = SoftSkillsStudentSurveyResponseDTO(
            academicYearId = academicYearId,
            academicYearName = academicYearName,
            periodId = currentPeriodId,
            periodName = "2 четверть",
            organizationId = 79L,
            surveyId = 19L,
            studentResults = studentResults
        )

        val templateDto = SoftSkillsQuestionsAnswersResponseDTO(
            questionGroups = templateGroups,
            totalQuestionsCount = 7,
            answers = answerOptions
        )

        return SoftSkillsUiState(
            isLoading = false,
            studentPersonId = "5708bd33-4af6-4da0-bc35-cbcea2c52f51",
            organizationId = 79L,
            parallel = 8,
            academicYears = listOf(
                SoftSkillsAcademicYear(
                    academicYearId,
                    academicYearName,
                    "$academicStartYear-09-01",
                    "$academicEndYear-08-31",
                    true,
                    currentCalendarId
                ),
                SoftSkillsAcademicYear(
                    previousYearId,
                    previousYearName,
                    "${academicStartYear - 1}-09-01",
                    "$academicStartYear-08-31",
                    false,
                    previousCalendarId
                )
            ),
            selectedAcademicYearId = academicYearId,
            academicYearName = academicYearName,
            periods = listOf(
                SoftSkillsPeriod(1381715L, "1 четверть", false, true, false, "$academicStartYear-09-01", "$academicStartYear-10-31"),
                SoftSkillsPeriod(currentPeriodId, "2 четверть", true, true, true, "$academicStartYear-11-01", "$academicStartYear-12-31"),
                SoftSkillsPeriod(1382212L, "3 четверть", true, true, false, "$academicEndYear-01-10", "$academicEndYear-03-31")
            ),
            selectedPeriodId = currentPeriodId,
            teachers = teachers,
            selectedStaffId = null,
            studentSurveyId = 19L,
            studentSurveyOrgId = 79L,
            groups = buildGroups(templateDto, studentSurvey, teachers),
            questionTemplateGroups = templateGroups,
            answerOptions = answerOptions,
            totalQuestionsCount = 7
        )
    }
}
