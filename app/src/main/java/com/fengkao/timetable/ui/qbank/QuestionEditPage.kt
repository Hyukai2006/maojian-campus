package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.QuestionType
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.Hairline
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 三级页面：新增 / 编辑题目。
 *
 * 从原来的底部弹窗改为独立页面 —— 题目字段多（题型、题干、若干选项、
 * 答案、解析、课程、标签），弹窗里要一直滚，且键盘弹出时空间更紧张。
 * 改页面后与 App 其它二级页面同一套过渡动画，进出都更自然。
 */
@Composable
internal fun QuestionEditPage(
    initial: Question,
    courseOptions: List<String>,
    bankName: String,
    onBack: () -> Unit,
    onSave: (Question) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isNew = initial.id.isBlank()

    var type by rememberSaveable(initial) {
        mutableStateOf(initial.type.ifBlank { QuestionType.SINGLE })
    }
    var stem by rememberSaveable(initial) { mutableStateOf(initial.stem) }
    var explanation by rememberSaveable(initial) { mutableStateOf(initial.explanation) }
    var course by rememberSaveable(initial) { mutableStateOf(initial.course) }
    var tagsText by rememberSaveable(initial) { mutableStateOf(initial.tags.joinToString(" ")) }

    val options = remember(initial) {
        mutableStateListOf<String>().apply {
            if (initial.type == QuestionType.JUDGE) addAll(QuestionType.JUDGE_OPTIONS)
            else addAll(if (initial.options.isEmpty()) listOf("", "", "", "") else initial.options)
        }
    }
    val answers = remember(initial) {
        mutableStateListOf<Int>().apply { addAll(initial.answer) }
    }
    var courseExpanded by remember(initial) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val isJudge = type == QuestionType.JUDGE
    val effective = if (isJudge) QuestionType.JUDGE_OPTIONS else options.toList()
    // 答案允许留空：题干和选项齐全就能保存，答案之后再补
    val canSave = stem.isNotBlank() && effective.count { it.isNotBlank() } >= 2

    QBankPageScaffold(
        title = if (isNew) "添加题目" else "编辑题目",
        onBack = onBack,
        actions = {
            TextButton(onClick = {
                onSave(
                    initial.copy(
                        type = type,
                        stem = stem.trim(),
                        options = if (isJudge) emptyList() else options.map { it.trim() }.filter { it.isNotBlank() },
                        answer = answers.sorted(),
                        explanation = explanation.trim(),
                        course = course.trim(),
                        tags = tagsText.split(' ', '，', ',').map { it.trim() }.filter { it.isNotBlank() },
                    )
                )
            }, enabled = canSave) {
                Text(
                    "保存",
                    color = if (canSave) BrandGreen else InkGray,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        // 所属题库（只读，避免用户困惑）
        Text(
            "所属题库：$bankName",
            color = InkGray, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )

        QBankSection("题型") {
            Row(
                Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuestionType.all.forEach { t ->
                    val selected = type == t
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) BrandGreen else BrandGreenSoft)
                            .clickable {
                                type = t
                                if (t == QuestionType.JUDGE) {
                                    options.clear()
                                    options.addAll(QuestionType.JUDGE_OPTIONS)
                                    answers.clear()
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                    ) {
                        Text(
                            QuestionType.label(t),
                            color = if (selected) Color.White else BrandGreen,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }
        }

        QBankSection("题干") {
            OutlinedTextField(
                value = stem,
                onValueChange = { stem = it },
                placeholder = { Text("输入题目内容", fontSize = 13.5.sp) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        }

        QBankSection("选项与答案") {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(
                    if (isJudge) "点左侧圆圈选择正确答案"
                    else "点左侧圆圈设正确答案，可留空稍后补",
                    color = InkGray, fontSize = 11.5.sp,
                )
                effective.forEachIndexed { index, text ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val picked = answers.contains(index)
                        val shape = if (type == QuestionType.MULTIPLE) RoundedCornerShape(7.dp) else CircleShape
                        Box(
                            Modifier
                                .size(26.dp)
                                .clip(shape)
                                .background(if (picked) BrandGreen else Color.Transparent)
                                .border(1.5.dp, if (picked) BrandGreen else Hairline, shape)
                                .clickable {
                                    if (picked) answers.remove(index)
                                    else {
                                        if (type != QuestionType.MULTIPLE) answers.clear()
                                        answers.add(index)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                QuestionGrader.letterOf(index),
                                color = if (picked) Color.White else InkGray,
                                fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(Modifier.width(9.dp))
                        if (isJudge) {
                            Text(
                                text, color = InkDark, fontSize = 14.sp,
                                modifier = Modifier.weight(1f).padding(vertical = 11.dp),
                            )
                        } else {
                            OutlinedTextField(
                                value = text,
                                onValueChange = { options[index] = it },
                                placeholder = { Text("选项 ${QuestionGrader.letterOf(index)}", fontSize = 13.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (!isJudge && options.size > 2) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Outlined.Close, "删除选项", tint = InkGray,
                                modifier = Modifier.size(18.dp).clip(CircleShape).clickable {
                                    options.removeAt(index)
                                    answers.removeAll { it == index }
                                    val shifted = answers.map { if (it > index) it - 1 else it }
                                    answers.clear(); answers.addAll(shifted)
                                },
                            )
                        }
                    }
                }
                if (!isJudge && options.size < 8) {
                    Row(
                        Modifier.clip(RoundedCornerShape(9.dp)).clickable { options.add("") }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Add, null, tint = BrandGreen, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("加一个选项", color = BrandGreen, fontSize = 13.sp)
                    }
                }
            }
        }

        QBankSection("解析（可选）") {
            OutlinedTextField(
                value = explanation,
                onValueChange = { explanation = it },
                placeholder = { Text("为什么选这个答案", fontSize = 13.5.sp) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
            )
        }

        QBankSection("分类（可选）") {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = course,
                    onValueChange = { course = it },
                    label = { Text("所属课程", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (courseOptions.isNotEmpty()) {
                    Text(
                        if (courseExpanded) "收起" else "从课表课程中选择（${courseOptions.size}）",
                        color = BrandGreen, fontSize = 12.sp,
                        modifier = Modifier.clickable { courseExpanded = !courseExpanded }.padding(vertical = 4.dp),
                    )
                    if (courseExpanded) {
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            courseOptions.forEach { name ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft)
                                        .clickable { course = name }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Text(name, color = BrandGreen, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("标签（空格分隔）", fontSize = 13.sp) },
                    placeholder = { Text("期末 历年题", fontSize = 13.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (onDelete != null) {
            QBankSection("危险操作") {
                QBankRow(
                    title = "删除这道题",
                    subtitle = "删除后无法恢复",
                    leading = { QBankIconBox(Icons.Outlined.Delete, tint = Color(0xFFD64541)) },
                    onClick = { confirmDelete = true },
                )
            }
        }

        if (!canSave) {
            Text(
                "填写题干并至少添加 2 个选项后才能保存",
                color = InkGray, fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除这道题") },
            text = { Text("删除后无法恢复。", color = InkMid, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("删除", color = Color(0xFFD64541))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }
}
