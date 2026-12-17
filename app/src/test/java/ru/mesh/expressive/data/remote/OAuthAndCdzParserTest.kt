package ru.mesh.expressive.data.remote

import com.google.gson.JsonParser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.mesh.expressive.ui.components.formatStructuredCdzText

class OAuthAndCdzParserTest {

    @Test
    fun `mos oauth url matches real bundle parameters without encoded plus scopes`() {
        val url = OAuthManager.buildMosOAuthUrlString(
            isCollege = false,
            clientId = "test-client",
            state = "state-123",
            codeChallenge = "challenge-xyz"
        )
        assertTrue(url.startsWith("${OAuthManager.AUTH_ENDPOINT}?"))
        assertTrue(url.contains("scope=${OAuthManager.SCOPES}"))
        assertFalse(url.contains("%20"))
        assertFalse(url.contains("%2B"))
        assertTrue(url.contains("access_type=offline"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("prompt=login"))
        assertTrue(url.contains("code_challenge=challenge-xyz"))
        assertTrue(url.contains("code_challenge_method=S256"))
    }

    @Test
    fun `aupd error mapper handles documented codes and E1107`() {
        val snils = OAuthManager.mapAupdErrorMessage(499, """{"error":"E1105"}""")
        assertTrue(snils.contains("E1105"))
        assertTrue(snils.contains("СНИЛС"))

        val notFound = OAuthManager.mapAupdErrorMessage(499, """{"error":"E1112"}""")
        assertTrue(notFound.contains("E1112"))

        val e1107 = OAuthManager.mapAupdErrorMessage(499, """{"error":"E1107"}""")
        assertTrue(e1107.contains("E1107"))
        assertTrue(e1107.contains("499"))
        assertTrue(e1107.contains("встроенном окне"))
    }

    @Test
    fun `structured cdz formatter renders single match gaps table and image notice`() {
        val tasksJson = """
            [
              {
                "number": "1",
                "answerType": "answer/single",
                "text": "Выберите формулу воды:",
                "options": [{"text": "CO2"}, {"text": "H2O"}]
              },
              {
                "number": "2",
                "answerType": "answer/match",
                "text": "Сопоставьте даты",
                "imageTags": ["Изображение 1"],
                "matching": {
                  "leftLabel": "События",
                  "rightLabel": "Годы",
                  "left": [{"text": "Полет Гагарина"}],
                  "right": [{"text": "1961"}]
                }
              },
              {
                "number": "3",
                "answerType": "answer/inline/choice/single",
                "text": "Столица Франции — [Пропуск 1]",
                "gaps": [
                  {
                    "positionIndex": 1,
                    "options": [{"text": "Лион"}, {"text": "Париж"}]
                  }
                ]
              },
              {
                "number": "4",
                "answerType": "answer/table",
                "text": "Заполните таблицу",
                "tableData": {
                  "rows": [["Страна", "Столица"], ["Россия", "[Выбор в [2:2]]"]],
                  "cellOptions": [{"cell": "[2:2]", "options": [{"text": "Москва"}, {"text": "Тверь"}]}]
                }
              }
            ]
        """.trimIndent()
        val tasks = JsonParser.parseString(tasksJson).asJsonArray

        val out = formatStructuredCdzText(
            title = "Тест по географии и химии",
            tasks = tasks,
            rawText = "",
            copiedImagesCount = 1
        )
        assertTrue(out.contains("Изображения в буфере обмена: 1 шт."))
        assertTrue(out.contains("--- Задание 1 [Выбор одного варианта] ---"))
        assertTrue(out.contains("a) CO2"))
        assertTrue(out.contains("b) H2O"))
        assertTrue(out.contains("События:"))
        assertTrue(out.contains("1) Полет Гагарина"))
        assertTrue(out.contains("a) 1961"))
        assertTrue(out.contains("Пропуск 1: a) Лион | b) Париж"))
        assertTrue(out.contains("| Страна | Столица |"))
        assertTrue(out.contains("Ячейка [2:2]: a) Москва | b) Тверь"))
        assertTrue(out.contains("прикреплённое изображение есть в буфере обмена"))
    }

    @Test
    fun `isRedirectStateMismatch allows missing returned state only for regional FGIS flow`() {
        assertFalse(
            OAuthManager.isRedirectStateMismatch(
                isRegionalRedirect = true,
                savedState = "uuid-123",
                returnedState = null
            )
        )
        assertFalse(
            OAuthManager.isRedirectStateMismatch(
                isRegionalRedirect = true,
                savedState = "uuid-123",
                returnedState = "uuid-123"
            )
        )
        assertTrue(
            OAuthManager.isRedirectStateMismatch(
                isRegionalRedirect = true,
                savedState = "uuid-123",
                returnedState = "wrong"
            )
        )
        assertTrue(
            OAuthManager.isRedirectStateMismatch(
                isRegionalRedirect = false,
                savedState = "uuid-123",
                returnedState = null
            )
        )
        assertFalse(
            OAuthManager.isRedirectStateMismatch(
                isRegionalRedirect = false,
                savedState = "uuid-123",
                returnedState = "uuid-123"
            )
        )
    }
}
