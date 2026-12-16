package ru.mesh.expressive.feature.cdz

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import ru.mesh.expressive.ui.theme.ExpressiveCardShape
import ru.mesh.expressive.ui.theme.MeshExpressiveTheme

@Preview(showBackground = true, widthDp = 412, heightDp = 915, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun Readme08_CdzNativePreview() {
    val questionElements = JSONArray()
        .put(
            JSONObject()
                .put("type", "content/text")
                .put("text", "Решите уравнение log₂(x − 3) = 4 и выберите верный корень, а также проверьте область допустимых значений.")
        )
    val task = CdzTask(
        id = 101L,
        group = 1,
        order = 3,
        type = "answer/single",
        question = questionElements,
        answer = JSONObject().put(
            "options",
            JSONArray()
                .put(JSONObject().put("id", "o1").put("text", "x = 19"))
                .put(JSONObject().put("id", "o2").put("text", "x = 11"))
                .put(JSONObject().put("id", "o3").put("text", "x = 13"))
                .put(JSONObject().put("id", "o4").put("text", "Решений нет"))
        ),
        serverAnswer = null
    )

    MeshExpressiveTheme(darkTheme = true, dynamicColor = false, accentId = "MONET") {
        Scaffold(
            topBar = {
                CdzHeader(
                    title = "Алгебра · Логарифмы",
                    showHistory = true,
                    showCopyAi = true,
                    showAiSolve = true,
                    applyStatusBarPadding = false,
                    onClose = {},
                    onCopyForAi = {},
                    onHistory = {},
                    onRefresh = {},
                    onOpenInBrowser = {},
                    onOpenExternalBrowser = {}
                )
            },
            bottomBar = {
                GameActions(
                    busy = false,
                    canPrev = true,
                    canNext = true,
                    isCurrentSaved = false,
                    onPrev = {},
                    onNext = {},
                    onSave = {}
                )
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                CdzGameTopStrip(
                    total = 7,
                    current = 2,
                    isDone = { it == 0 || it == 1 },
                    isAnswered = { it == 2 || it == 4 },
                    onSelectTask = {},
                    autoFinishActive = true,
                    autoFinishRemainingSec = 845L,
                    onTimerClick = {},
                    onFinish = {}
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = ExpressiveCardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(16.dp)) {
                                CdzQuestionContent(elements = task.question)
                            }
                        }
                        CdzAnswerContent(
                            task = task,
                            answer = JSONObject().put("id", "o1"),
                            onChanged = {}
                        )
                    }
                }
            }
        }
    }
}
