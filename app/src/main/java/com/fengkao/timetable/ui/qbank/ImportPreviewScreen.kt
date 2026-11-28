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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.appBackground

private val WarnAmber = Color(0xFFB26A00)
private val WarnBg = Color(0x22E8890C)

/**
 * 导入预览校对页（强制经过）。
 *
 * 自动解析一定会有误差，所以入库前必须让人看一眼：
 * 顶部固定警示、未解析的行原样列出、每题可改可删、冲突单独提示。
 */
@Composable
fun ImportPreviewScreen(
    viewModel: QBankViewModel,
    courseOptions: List<String>,
    onDone: () -> Unit,
) {
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    val p = preview
    if (p == null) {
        onDone()
        return
    }

    var editing by remember { mutableStateOf<Question?>(null) }
    // 冲突题：默认全不勾选，由用户决定留哪份
    val keepConflicts = remember { mutableStateOf(setOf<String>()) }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { viewModel.clearPreview(); onDone() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = InkDark, modifier = Modifier.size(24.dp))
                }
                Text("导入预览", color = InkDark, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("${p.total} 题", color = BrandGreen, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }

            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = 16.dp, end = 16.dp, top = 2.dp, bottom = 20.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // 固定警示
                item {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(WarnBg)
                            .padding(11.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Outlined.Warning, null, tint = WarnAmber, modifier = Modifier.size(17.dp))
                        Text(
                            "自动解析可能不准确，请核对答案后再入库。\n" +
                                "识别出 ${p.questions.size} 道新题" +
                                (if (p.duplicates > 0) "，${p.duplicates} 道重复已跳过" else "") +
                                (if (p.conflicts.isNotEmpty()) "，${p.conflicts.size} 道答案冲突" else ""),
                            color = WarnAmber, fontSize = 12.sp, lineHeight = 18.sp,
                        )
                    }
                }

                // 未解析行
                if (p.unparsedLines.isNotEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardWhite).padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text("以下 ${p.unparsedLines.size} 行没能识别，已原样保留：",
                                color = InkDark, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            p.unparsedLines.take(12).forEach { line ->
                                Text("· $line", color = InkGray, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 2)
                            }
                            if (p.unparsedLines.size > 12) {
                                Text("…还有 ${p.unparsedLines.size - 12} 行", color = InkGray, fontSize = 11.5.sp)
                            }
                        }
                    }
                }

                // 解析提醒
                if (p.warnings.isNotEmpty()) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardWhite).padding(11.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            p.warnings.take(8).forEach {
                                Text("· $it", color = WarnAmber, fontSize = 11.5.sp, lineHeight = 16.sp)
                            }
                        }
                    }
                }

                // 新题
                itemsIndexed(p.questions, key = { _, q -> q.id }) { index, q ->
                    PreviewRow(
                        index = index + 1,
                        q = q,
                        onEdit = { editing = q },
                        onRemove = { viewModel.updatePreviewQuestion(q.id, null) },
                    )
                }

                // 冲突题
                if (p.conflicts.isNotEmpty()) {
                    item {
                        Text("答案冲突（题库里已有同题但答案不同，勾选则保留这份）",
                            color = WarnAmber, fontSize = 12.5.sp,
                            modifier = Modifier.padding(top = 8.dp, start = 4.dp))
                    }
                    itemsIndexed(p.conflicts, key = { _, q -> q.id }) { index, q ->
                        ConflictRow(
                            q = q,
                            checked = q.id in keepConflicts.value,
                            onToggle = {
                                keepConflicts.value = if (q.id in keepConflicts.value) {
                                    keepConflicts.value - q.id
                                } else {
                                    keepConflicts.value + q.id
                                }
                            },
                            onEdit = { editing = q },
                        )
                    }
                }
            }

            // 底部确认
            Column(
                Modifier.fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp).padding(bottom = 16.dp),
            ) {
                val commitCount = p.questions.size + p.conflicts.count { it.id in keepConflicts.value }
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                        .background(if (commitCount > 0) BrandGreen else BrandGreenSoft)
                        .liquidPress(pressedScale = 0.98f) {
                            viewModel.commitPreview(keepConflicts.value)
                            onDone()
                        }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (commitCount > 0) "确认入库（$commitCount 题）" else "没有可入库的题目",
                        color = if (commitCount > 0) Color.White else InkGray,
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        editing?.let { target ->
            QuestionEditSheet(
                initial = target,
                courseOptions = courseOptions,
                confirmTitle = "修改这道题",
                onDismiss = { editing = null },
                onSave = { updated ->
                    viewModel.updatePreviewQuestion(target.id, updated)
                    editing = null
                },
            )
        }
    }
}

@Composable
private fun PreviewRow(index: Int, q: Question, onEdit: () -> Unit, onRemove: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(CardWhite)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("#$index", color = InkGray, fontSize = 11.sp)
            Spacer(Modifier.width(7.dp))
            Box(
                Modifier.clip(RoundedCornerShape(6.dp)).background(BrandGreenSoft)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) { Text(QuestionType.label(q.type), color = BrandGreen, fontSize = 10.sp) }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.Edit, "修改", tint = BrandGreen,
                modifier = Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).liquidPress(pressedScale = 0.9f, onClick = onEdit))
            Spacer(Modifier.width(10.dp))
            Icon(Icons.Outlined.Close, "移除", tint = InkGray,
                modifier = Modifier.size(16.dp).clip(RoundedCornerShape(5.dp)).liquidPress(pressedScale = 0.9f, onClick = onRemove))
        }
        Text(q.stem, color = InkDark, fontSize = 13.5.sp, lineHeight = 19.sp, maxLines = 3)
        Text(
            if (q.hasAnswer) "答案：${QuestionGrader.lettersOf(q.answer)}"
            else "答案：未识别（可入库，稍后补充）",
            color = if (q.hasAnswer) BrandGreen else WarnAmber,
            fontSize = 11.5.sp,
        )
    }
}

@Composable
private fun ConflictRow(q: Question, checked: Boolean, onToggle: () -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(CardWhite)
            .liquidPress(pressedScale = 0.99f, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(5.dp))
                .background(if (checked) BrandGreen else Color.Transparent)
                .then(
                    if (!checked) Modifier.padding(0.dp) else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = Color.White, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(q.stem, color = InkDark, fontSize = 13.sp, maxLines = 2, lineHeight = 18.sp)
            Text(
                "这份答案：${QuestionGrader.lettersOf(q.answer)}",
                color = WarnAmber, fontSize = 11.sp,
            )
        }
        Icon(Icons.Outlined.Edit, "修改", tint = BrandGreen,
            modifier = Modifier.size(16.dp).liquidPress(pressedScale = 0.9f, onClick = onEdit))
    }
}
