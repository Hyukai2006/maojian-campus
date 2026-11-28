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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
 * 新增 / 编辑题目弹窗。
 *
 * 判断题的选项固定为「正确 / 错误」，不需要用户填，避免出现
 * 「判断题却填了 4 个选项」这种脏数据。
 *
 * 注意：所有 rememberSaveable 都以 [initial] 作为 key。
 * 否则「先编辑 A 再新增」时，弹窗会带着 A 的内容不放（状态串味）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionEditSheet(
    initial: Question,
    courseOptions: List<String>,
    onDismiss: () -> Unit,
    onSave: (Question) -> Unit,
    onDelete: (() -> Unit)? = null,
    confirmTitle: String = "新增题目",
    warningText: String? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by rememberSaveable(initial) { mutableStateOf(initial.type.ifBlank { QuestionType.SINGLE }) }
    var stem by rememberSaveable(initial) { mutableStateOf(initial.stem) }
    var explanation by rememberSaveable(initial) { mutableStateOf(initial.explanation) }
    var course by rememberSaveable(initial) { mutableStateOf(initial.course) }
    var tagsText by rememberSaveable(initial) { mutableStateOf(initial.tags.joinToString(" ")) }

    val options = remember(initial) {
        mutableStateListOf<String>().apply {
            if (initial.type == QuestionType.JUDGE) {
                addAll(QuestionType.JUDGE_OPTIONS)
            } else {
                addAll(if (initial.options.isEmpty()) listOf("", "", "", "") else initial.options)
            }
        }
    }
    val answers = remember(initial) { mutableStateListOf<Int>().apply { addAll(initial.answer) } }
    var courseExpanded by remember(initial) { mutableStateOf(false) }

    val isJudge = type == QuestionType.JUDGE
    val effective = if (isJudge) QuestionType.JUDGE_OPTIONS else options.toList()
    // 答案允许留空：题干和选项齐全就能保存，答案之后再补
    val canSave = stem.isNotBlank() && effective.count { it.isNotBlank() } >= 2

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp),
        ) {
            Text(
                confirmTitle,
                color = InkDark, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )

            warningText?.let {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .background(androidx.compose.ui.graphics.Color(0x22E8890C))
                        .padding(10.dp),
                ) {
                    Text(it, color = androidx.compose.ui.graphics.Color(0xFFB26A00), fontSize = 12.sp, lineHeight = 17.sp)
                }
            }

            // ---- 题型 ----
            Text("题型", color = InkMid, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            QuestionType.label(t),
                            color = if (selected) androidx.compose.ui.graphics.Color.White else BrandGreen,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            // ---- 题干 ----
            OutlinedTextField(
                value = stem,
                onValueChange = { stem = it },
                label = { Text("题干") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- 选项 ----
            Text("选项（点左侧圆圈设正确答案，可留空稍后补）", color = InkMid, fontSize = 13.sp)
            effective.forEachIndexed { index, text ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val picked = answers.contains(index)
                    Box(
                        Modifier
                            .size(26.dp)
                            .clip(if (type == QuestionType.MULTIPLE) RoundedCornerShape(7.dp) else CircleShape)
                            .background(if (picked) BrandGreen else androidx.compose.ui.graphics.Color.Transparent)
                            .border(1.5.dp, if (picked) BrandGreen else Hairline, if (type == QuestionType.MULTIPLE) RoundedCornerShape(7.dp) else CircleShape)
                            .clickable {
                                if (picked) answers.remove(index)
                                else {
                                    // 单选/判断只能一个答案
                                    if (type != QuestionType.MULTIPLE) answers.clear()
                                    answers.add(index)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            QuestionGrader.letterOf(index),
                            color = if (picked) androidx.compose.ui.graphics.Color.White else InkGray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    if (isJudge) {
                        Text(text, color = InkDark, fontSize = 14.sp, modifier = Modifier.weight(1f).padding(vertical = 11.dp))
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
                        Icon(
                            Icons.Outlined.Close, "删除选项", tint = InkGray,
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .clickable {
                                    options.removeAt(index)
                                    answers.removeAll { it == index }
                                    // 下标整体前移
                                    val shifted = answers.map { if (it > index) it - 1 else it }
                                    answers.clear(); answers.addAll(shifted)
                                },
                        )
                    }
                }
            }
            if (!isJudge) {
                TextButton(
                    onClick = { if (options.size < 8) options.add("") },
                    enabled = options.size < 8,
                ) {
                    Icon(Icons.Outlined.Add, null, tint = BrandGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("加一个选项", color = BrandGreen, fontSize = 13.sp)
                }
            }

            // ---- 解析 ----
            OutlinedTextField(
                value = explanation,
                onValueChange = { explanation = it },
                label = { Text("解析（可选）") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- 课程 ----
            OutlinedTextField(
                value = course,
                onValueChange = { course = it },
                label = { Text("所属课程（可手填）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (courseOptions.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                        .clickable { courseExpanded = !courseExpanded }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (courseExpanded) "收起课程表课程" else "从课表课程中选择（${courseOptions.size}）",
                        color = BrandGreen, fontSize = 12.sp,
                    )
                }
                if (courseExpanded) {
                    // 课表课程做成小胶囊，点一下填入课程名
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        courseOptions.forEach { name ->
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(BrandGreenSoft)
                                    .clickable { course = name }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(name, color = BrandGreen, fontSize = 12.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // ---- 标签 ----
            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("标签（空格分隔，可选）") },
                placeholder = { Text("期末 历年题") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(2.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Delete, null, tint = androidx.compose.ui.graphics.Color(0xFFD64541), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("删除", color = androidx.compose.ui.graphics.Color(0xFFD64541))
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("取消", color = InkMid)
                }
                TextButton(
                    onClick = {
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
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "保存",
                        color = if (canSave) BrandGreen else InkGray,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}
