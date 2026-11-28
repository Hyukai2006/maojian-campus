package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionType
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.appBackground

/**
 * 错题本。
 *
 * 只展示有错题记录的题；连对 2 次后会自动从这里消失（逻辑在 QuestionBankStore）。
 */
@Composable
fun WrongBookScreen(
    viewModel: QBankViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val items = state.wrongQuestions
    var confirmClear by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = InkDark, modifier = Modifier.size(24.dp))
                }
                Text("错题本", color = InkDark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                if (items.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text("清空", color = InkGray, fontSize = 13.sp)
                    }
                }
            }

            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 80.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Outlined.ReportProblem, null, tint = InkGray, modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("错题本是空的", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(6.dp))
                    Text("做错的题会自动收集到这里\n连续答对 2 次就会移出", color = InkGray, fontSize = 12.5.sp, lineHeight = 19.sp)
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    item {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(BrandGreen)
                                .liquidPress(pressedScale = 0.98f) {
                                    viewModel.startQuiz(null, QuizMode.WRONG_ONLY)
                                }
                                .padding(vertical = 13.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("错题重做（${items.size} 题）", color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    items(items, key = { it.id }) { q ->
                        WrongRow(q, streak = state.progress[q.id]?.streak ?: 0)
                    }
                }
            }
        }

        if (confirmClear) {
            AlertDialog(
                onDismissRequest = { confirmClear = false },
                title = { Text("清空错题本") },
                text = { Text("将清除所有错题记录（题目本身不会被删除）。确定吗？") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.clearWrongBookPublic()
                        confirmClear = false
                    }) { Text("清空", color = Color(0xFFD64541)) }
                },
                dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
                containerColor = CardWhite,
            )
        }
    }
}

@Composable
private fun WrongRow(q: Question, streak: Int) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(CardWhite)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(7.dp)).background(BrandGreenSoft)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) { Text(QuestionType.label(q.type), color = BrandGreen, fontSize = 10.sp) }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(q.stem, color = InkDark, fontSize = 13.5.sp, maxLines = 2, lineHeight = 19.sp)
            Spacer(Modifier.height(3.dp))
            Text(
                "已连对 $streak/${com.fengkao.timetable.data.model.QuestionGrader.MAX_STREAK} 次",
                color = InkGray, fontSize = 11.sp,
            )
        }
    }
}
