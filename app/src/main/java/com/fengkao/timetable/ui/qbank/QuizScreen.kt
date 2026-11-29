package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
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
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.QuestionType
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.Hairline
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.appBackground

private val CorrectGreen = Color(0xFF2EA049)
private val WrongRed = Color(0xFFD64541)

/**
 * 刷题页。
 *
 * 交互：点选项 → 单选/判断立即判定并显示解析 → 点「下一题」。
 * 多选需要先选完再点「确认」。
 */
@Composable
fun QuizScreen(
    viewModel: QBankViewModel,
    onExit: () -> Unit,
) {
    val quizState by viewModel.quiz.collectAsStateWithLifecycle()
    val bankState by viewModel.state.collectAsStateWithLifecycle()

    // 还没开练：先让人选题型和范围（做成页面而不是弹窗，避免叠窗口）
    val state = quizState
    if (state == null) {
        QuizStartPage(
            state = bankState,
            onBack = onExit,
            onStart = { course, mode -> viewModel.startQuiz(course, mode) },
        )
        return
    }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        if (state.finished) {
            QuizResult(state, onAgain = { viewModel.exitQuiz() }, onExit = onExit)
        } else {
            val q = state.current
            if (q == null) { QBankPopWhenMissing(onExit); return@Box }

            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                // 顶栏 + 进度
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onExit) {
                        Icon(Icons.Outlined.Close, "退出", tint = InkDark, modifier = Modifier.size(22.dp))
                    }
                    Text("${state.index + 1} / ${state.total}", color = InkDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "已对 ${state.correctCount}",
                        color = CorrectGreen, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    )
                }
                LinearProgressIndicator(
                    progress = { if (state.total == 0) 0f else (state.index + 1f) / state.total },
                    modifier = Modifier.fillMaxWidth().height(3.dp).padding(horizontal = 16.dp),
                    color = BrandGreen,
                    trackColor = BrandGreenSoft,
                )

                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp).padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 题型 + 课程
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag(QuestionType.label(q.type), BrandGreen)
                        if (q.course.isNotBlank()) Tag(q.course, InkGray)
                        if (q.tags.isNotEmpty()) q.tags.take(2).forEach { Tag(it, InkGray) }
                    }

                    // 题干
                    Text(q.stem, color = InkDark, fontSize = 17.sp, lineHeight = 26.sp, fontWeight = FontWeight.Medium)

                    // 选项
                    q.effectiveOptions().forEachIndexed { index, text ->
                        OptionRow(
                            index = index,
                            text = text,
                            picked = index in state.selected,
                            submitted = state.submitted,
                            isAnswer = index in q.answer,
                            multiple = q.type == QuestionType.MULTIPLE,
                            onClick = { viewModel.selectOption(index) },
                        )
                    }

                    // 解析
                    if (state.submitted) {
                        ExplanationCard(q, state.lastCorrect, state.lastNoAnswer)
                        if (q.type == QuestionType.MULTIPLE) {
                            Spacer(Modifier.height(2.dp))
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                }

                // 底部按钮
                Column(
                    Modifier.fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp).padding(bottom = 18.dp),
                ) {
                    val canNext = state.submitted
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (canNext) BrandGreen else BrandGreenSoft)
                            .liquidPress(pressedScale = 0.98f, enabled = true) {
                                if (state.submitted) viewModel.next() else viewModel.submit()
                            }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            when {
                                state.submitted -> if (state.index + 1 >= state.total) "查看结果" else "下一题"
                                q.type == QuestionType.MULTIPLE -> "确认答案"
                                else -> "请选择答案"
                            },
                            color = if (canNext || q.type == QuestionType.MULTIPLE) Color.White else InkGray,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    index: Int,
    text: String,
    picked: Boolean,
    submitted: Boolean,
    isAnswer: Boolean,
    multiple: Boolean,
    onClick: () -> Unit,
) {
    // 提交后：正确答案标绿，选错的标红
    val bg = when {
        submitted && isAnswer -> CorrectGreen.copy(alpha = 0.12f)
        submitted && picked && !isAnswer -> WrongRed.copy(alpha = 0.10f)
        picked -> BrandGreenSoft
        else -> CardWhite
    }
    val borderColor = when {
        submitted && isAnswer -> CorrectGreen
        submitted && picked && !isAnswer -> WrongRed
        picked -> BrandGreen
        else -> Hairline
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(bg)
            .border(1.2.dp, borderColor, RoundedCornerShape(13.dp))
            .liquidPress(pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(24.dp)
                .clip(if (multiple) RoundedCornerShape(7.dp) else androidx.compose.foundation.shape.CircleShape)
                .background(
                    when {
                        submitted && isAnswer -> CorrectGreen
                        submitted && picked && !isAnswer -> WrongRed
                        picked -> BrandGreen
                        else -> BrandGreenSoft
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                QuestionGrader.letterOf(index),
                color = if (picked || (submitted && isAnswer)) Color.White else BrandGreen,
                fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(11.dp))
        Text(text, color = InkDark, fontSize = 14.5.sp, lineHeight = 21.sp, modifier = Modifier.weight(1f))
        if (submitted) {
            when {
                isAnswer -> Icon(Icons.Outlined.CheckCircle, null, tint = CorrectGreen, modifier = Modifier.size(18.dp))
                picked -> Icon(Icons.Outlined.Cancel, null, tint = WrongRed, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ExplanationCard(q: Question, correct: Boolean, noAnswer: Boolean = false) {
    // 没有答案的题：用中性色，不判对错
    val accent = when {
        noAnswer -> InkMid
        correct -> CorrectGreen
        else -> WrongRed
    }
    val bg = when {
        noAnswer -> InkMid.copy(alpha = 0.08f)
        correct -> CorrectGreen.copy(alpha = 0.10f)
        else -> WrongRed.copy(alpha = 0.08f)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
            .background(bg)
            .padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    noAnswer -> "本题暂无答案"
                    correct -> "回答正确"
                    else -> "回答错误"
                },
                color = accent,
                fontSize = 14.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (noAnswer) "可到题库里补上答案后再练"
                else "正确答案：${QuestionGrader.lettersOf(q.answer)}",
                color = InkMid, fontSize = 12.5.sp,
            )
        }
        if (q.explanation.isNotBlank()) {
            Text(q.explanation, color = InkDark, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun QuizResult(state: QuizState, onAgain: () -> Unit, onExit: () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("本轮完成", color = InkDark, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Text(
            "${(state.accuracy * 100).toInt()}%",
            color = BrandGreen, fontSize = 56.sp, fontWeight = FontWeight.Bold,
        )
        Text("正确率", color = InkGray, fontSize = 13.sp)
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            ResultItem("答对", state.correctCount.toString(), CorrectGreen)
            ResultItem("答错", (state.answeredCount - state.correctCount).toString(), WrongRed)
            ResultItem("总题数", state.total.toString(), InkMid)
        }
        Spacer(Modifier.height(40.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(BrandGreen)
                .liquidPress(pressedScale = 0.98f, onClick = onExit)
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) { Text("返回题库", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        Text("点这里可以再练一轮", color = InkGray, fontSize = 11.5.sp,
            modifier = Modifier.padding(top = 8.dp).liquidPress(pressedScale = 0.97f, onClick = onAgain))
    }
}

@Composable
private fun ResultItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = InkGray, fontSize = 11.5.sp)
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(text, color = color, fontSize = 10.5.sp, maxLines = 1)
    }
}

/**
 * 刷题开始页：选范围 + 选模式。
 *
 * 原来是一个 AlertDialog，和题库页叠在一起；
 * 改成独立页面后，进/退都有同一套过渡动画。
 */
@Composable
private fun QuizStartPage(
    state: QBankUiState,
    onBack: () -> Unit,
    onStart: (String?, QuizMode) -> Unit,
) {
    var course by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(QuizMode.RANDOM) }

    val poolSize = when (mode) {
        QuizMode.WRONG_ONLY -> state.wrongQuestions.size
        else -> state.questions.count { course.isNullOrBlank() || it.course == course }
    }

    QBankPageScaffold(title = "开始刷题", onBack = onBack) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QBankStatBox("题库", state.currentBank?.name ?: "—", Modifier.weight(1f))
            QBankStatBox("本次可练", "$poolSize 题", Modifier.weight(1f))
        }

        QBankSection("练习模式") {
            QuizMode.entries.forEachIndexed { index, m ->
                val selected = mode == m
                Row(
                    Modifier.fillMaxWidth()
                        .liquidPress(pressedScale = 0.99f) { mode = m }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape)
                            .background(if (selected) BrandGreen else Color.Transparent)
                            .border(
                                1.5.dp,
                                if (selected) BrandGreen else Hairline,
                                androidx.compose.foundation.shape.CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) Text("✓", color = Color.White, fontSize = 11.sp)
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.label, color = InkDark, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            when (m) {
                                QuizMode.RANDOM -> "打乱顺序，适合快速过一遍"
                                QuizMode.SEQUENTIAL -> "按添加顺序，适合系统复习"
                                QuizMode.WRONG_ONLY -> "只练错题本里的题"
                            },
                            color = InkGray, fontSize = 11.5.sp,
                        )
                    }
                }
                if (index < QuizMode.entries.lastIndex) {
                    androidx.compose.material3.HorizontalDivider(
                        Modifier.padding(start = 47.dp), thickness = .5.dp, color = Hairline,
                    )
                }
            }
        }

        if (state.courses.isNotEmpty() && mode != QuizMode.WRONG_ONLY) {
            QBankSection("范围") {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                ) {
                    QuizCourseChip("全部", course == null) { course = null }
                    state.courses.forEach { c ->
                        QuizCourseChip(c, course == c) { course = c }
                    }
                }
            }
        }

        QBankPrimaryButton(
            text = if (poolSize == 0) "没有可练的题目" else "开始（$poolSize 题）",
            enabled = poolSize > 0,
        ) { if (poolSize > 0) onStart(course, mode) }

        Text(
            "答错的题会自动进错题本，连续答对 2 次移出。",
            color = InkGray, fontSize = 11.5.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun QuizCourseChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(9.dp))
            .background(if (selected) BrandGreen else BrandGreenSoft)
            .liquidPress(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
    ) {
        Text(
            text,
            color = if (selected) Color.White else BrandGreen,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun QBankStatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(CardWhite).padding(vertical = 13.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = BrandGreen, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        Text(label, color = InkGray, fontSize = 11.sp)
    }
}
