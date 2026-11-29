package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionType
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 二级页面：某个题库的详情。
 *
 * 这里是题目的管理台：增删改题目、批量删除、进入刷题/错题本/导入导出。
 */
@Composable
internal fun QBankDetailPage(
    state: QBankUiState,
    onBack: () -> Unit,
    onEditBank: () -> Unit,
    onAddQuestion: () -> Unit,
    onEditQuestion: (Question) -> Unit,
    onStartQuiz: () -> Unit,
    onOpenWrong: () -> Unit,
    onOpenImport: () -> Unit,
    onExport: () -> Unit,
    onDeleteQuestions: (Set<String>) -> Unit,
) {
    val bank = state.currentBank
    if (bank == null) {
        // 题库被删（或多选题库后返回）：交给上一页处理，不在组合期改栈
        QBankPopWhenMissing(onBack)
        return
    }
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmClearAll by remember { mutableStateOf(false) }

    fun exitSelect() {
        selecting = false
        selected = emptySet()
    }

    QBankPageScaffold(
        title = bank.name,
        onBack = onBack,
        actions = {
            if (state.questions.isNotEmpty()) {
                TextButton(onClick = { if (selecting) exitSelect() else selecting = true }) {
                    Text(if (selecting) "取消" else "选择", color = BrandGreen, fontSize = 13.5.sp)
                }
            }
            if (!selecting) {
                IconButton(onClick = onAddQuestion) {
                    Icon(Icons.Outlined.Add, "添加题目", tint = BrandGreen, modifier = Modifier.size(26.dp))
                }
            }
        },
    ) {
        // 概览
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QBankStat("题目", state.questions.size.toString(), Modifier.weight(1f))
            QBankStat("错题", state.wrongQuestions.size.toString(), Modifier.weight(1f))
            QBankStat("课程", state.courses.size.toString(), Modifier.weight(1f))
        }

        if (selecting) {
            // 批量操作条
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(CardWhite).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "已选 ${selected.size} 道",
                    color = InkDark, fontSize = 13.5.sp, modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    selected = if (selected.size == state.questions.size) emptySet()
                    else state.questions.map { it.id }.toSet()
                }) {
                    Text(
                        if (selected.size == state.questions.size) "取消全选" else "全选",
                        color = BrandGreen, fontSize = 13.sp,
                    )
                }
                TextButton(onClick = { confirmDelete = true }, enabled = selected.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Delete, null,
                        tint = if (selected.isNotEmpty()) Color(0xFFD64541) else InkGray,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        "删除",
                        color = if (selected.isNotEmpty()) Color(0xFFD64541) else InkGray,
                        fontSize = 13.sp,
                    )
                }
            }
        } else {
            // 常用操作
            QBankSection("练习") {
                QBankRow(
                    title = "开始刷题",
                    subtitle = if (state.questions.isEmpty()) "题库是空的，先添加或导入题目"
                    else "随机 / 顺序 / 只练错题",
                    leading = { QBankIconBox(Icons.Outlined.PlayArrow) },
                    onClick = onStartQuiz,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(20.dp)) },
                )
                QBankRow(
                    title = "错题本",
                    subtitle = "做错的题自动收集，连对 2 次移出",
                    leading = { QBankIconBox(Icons.Outlined.ReportProblem) },
                    onClick = onOpenWrong,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(20.dp)) },
                )
            }

            QBankSection("管理") {
                QBankRow(
                    title = "导入题目",
                    subtitle = "粘贴文字 / Word / PDF / JSON",
                    leading = { QBankIconBox(Icons.Outlined.FileDownload) },
                    onClick = onOpenImport,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(20.dp)) },
                )
                QBankRow(
                    title = "导出与分享",
                    subtitle = "导出为 JSON，发给同学",
                    leading = { QBankIconBox(Icons.Outlined.FileUpload) },
                    onClick = onExport,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(20.dp)) },
                )
                QBankRow(
                    title = "题库信息",
                    subtitle = "重命名、查看创建时间",
                    leading = { QBankIconBox(Icons.Outlined.Edit) },
                    onClick = onEditBank,
                    trailing = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(20.dp)) },
                )
            }

            if (state.questions.isNotEmpty()) {
                QBankSection("危险操作") {
                    QBankRow(
                        title = "清空本库题目",
                        subtitle = "删除全部 ${state.questions.size} 道题，题库本身保留",
                        leading = { QBankIconBox(Icons.Outlined.Delete, tint = Color(0xFFD64541)) },
                        onClick = { confirmClearAll = true },
                    )
                }
            }
        }

        // 题目列表
        if (state.questions.isEmpty()) {
            QBankEmpty(
                icon = Icons.AutoMirrored.Outlined.MenuBook,
                title = "这个题库还没有题目",
                subtitle = "点右上角 ＋ 手动添加，或从「导入题目」批量导入。",
            )
        } else {
            Text(
                "题目（${state.questions.size}）",
                color = InkGray, fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp),
            )
            state.questions.forEach { q ->
                val isChecked = q.id in selected
                QBankQuestionRow(
                    question = q,
                    selecting = selecting,
                    checked = isChecked,
                    onClick = {
                        if (selecting) {
                            selected = if (isChecked) selected - q.id else selected + q.id
                        } else {
                            onEditQuestion(q)
                        }
                    },
                )
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除 ${selected.size} 道题") },
            text = { Text("删除后无法恢复，相关的错题记录也会清除。", color = InkMid, fontSize = 13.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteQuestions(selected)
                    confirmDelete = false
                    exitSelect()
                }) { Text("删除", color = Color(0xFFD64541)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("清空本库题目") },
            text = {
                Text(
                    "将删除「${bank.name}」里的全部 ${state.questions.size} 道题。" +
                        "题库本身会保留。\n\n此操作不可恢复。",
                    color = InkMid, fontSize = 13.sp, lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteQuestions(state.questions.map { it.id }.toSet())
                    confirmClearAll = false
                }) { Text("清空", color = Color(0xFFD64541)) }
            },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }
}

/** 题目行：普通模式显示题型角标 + 题干；多选模式显示勾选圈 */
@Composable
private fun QBankQuestionRow(
    question: Question,
    selecting: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardWhite)
            .liquidPress(pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (selecting) {
            Icon(
                if (checked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                null,
                tint = if (checked) BrandGreen else InkGray,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                QBankChip(QuestionType.label(question.type))
                if (!question.hasAnswer) {
                    Spacer(Modifier.width(5.dp))
                    QBankChip("无答案", Color(0xFFB26A00))
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                question.stem, color = InkDark, fontSize = 13.5.sp,
                lineHeight = 19.sp, maxLines = 2,
            )
            if (question.course.isNotBlank()) {
                Text(
                    question.course, color = InkGray, fontSize = 11.sp,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun QBankStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(CardWhite).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = BrandGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(label, color = InkGray, fontSize = 11.sp)
    }
}
