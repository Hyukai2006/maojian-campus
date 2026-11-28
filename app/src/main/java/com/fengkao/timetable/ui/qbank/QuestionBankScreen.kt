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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

/** 题库内部子页面 */
internal enum class QBankPage { LIST, QUIZ, WRONG, PREVIEW }

/**
 * 本地题库主页面（底部导航第 2 个 tab）。
 *
 * 内部用一个轻量页面切换（列表 / 刷题 / 错题本 / 导入预览），
 * 不接入 Profile 的 PageStack——那样返回键会和外层栈打架。
 *
 * [onBack] 为 null 时表示「作为 tab 展示」，列表页不显示返回箭头。
 */
@Composable
fun QuestionBankScreen(
    viewModel: QBankViewModel,
    courseOptions: List<String>,
    onBack: (() -> Unit)?,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val quiz by viewModel.quiz.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()

    var page by remember { mutableStateOf(QBankPage.LIST) }
    var editing by remember { mutableStateOf<Question?>(null) }
    var deleting by remember { mutableStateOf<Question?>(null) }
    var showImportExport by remember { mutableStateOf(false) }

    // 有刷题会话就自动进刷题页
    LaunchedEffect(quiz) { if (quiz != null) page = QBankPage.QUIZ }
    // 有导入预览就自动进预览页
    LaunchedEffect(preview) { if (preview != null && page != QBankPage.QUIZ) page = QBankPage.PREVIEW }

    // 系统返回键：在子页时先回到列表，而不是直接退出 App
    androidx.activity.compose.BackHandler(enabled = page != QBankPage.LIST) {
        when (page) {
            QBankPage.QUIZ -> viewModel.exitQuiz()
            QBankPage.PREVIEW -> viewModel.clearPreview()
            else -> Unit
        }
        page = QBankPage.LIST
    }

    // 进入子弹窗（刷题/错题本/预览）时收起悬浮底栏：
    // 否则玻璃底栏会压在底部按钮上，两边都点不踏实。
    val setBarHidden = com.fengkao.timetable.ui.LocalArrangeMode.current
    LaunchedEffect(page) { setBarHidden(page != QBankPage.LIST) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { setBarHidden(false) }
    }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        when (page) {
            QBankPage.QUIZ -> QuizScreen(
                viewModel = viewModel,
                onExit = { viewModel.exitQuiz(); page = QBankPage.LIST },
            )
            QBankPage.WRONG -> WrongBookScreen(
                viewModel = viewModel,
                onBack = { page = QBankPage.LIST },
            )
            QBankPage.PREVIEW -> ImportPreviewScreen(
                viewModel = viewModel,
                courseOptions = courseOptions,
                onDone = { page = QBankPage.LIST },
            )
            QBankPage.LIST -> QuestionListPage(
                state = state,
                onBack = onBack,
                onAdd = {
                    editing = Question(id = "", type = QuestionType.SINGLE, options = listOf("", "", "", ""))
                },
                onEdit = { editing = it },
                onDelete = { deleting = it },
                onStartQuiz = { course, mode -> viewModel.startQuiz(course, mode) },
                onOpenWrong = { page = QBankPage.WRONG },
                onOpenImportExport = { showImportExport = true },
            )
        }

        // 编辑弹窗（只在列表页渲染，防止切页后残留一层弹窗）
        if (page == QBankPage.LIST) editing?.let { target ->
            QuestionEditSheet(
                initial = target,
                courseOptions = courseOptions,
                confirmTitle = if (target.id.isBlank()) "新增题目" else "编辑题目",
                onDismiss = { editing = null },
                onSave = { q -> viewModel.save(q); editing = null },
                onDelete = if (target.id.isBlank()) null else ({
                    viewModel.delete(target.id)
                    editing = null
                }),
                warningText = state.message?.takeIf { state.error },
            )
        }

        // 删除确认
        if (page == QBankPage.LIST) deleting?.let { target ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text("删除题目") },
                text = { Text("确定删除这道题吗？此操作不可撤销。\n\n${target.stem.take(40)}") },
                confirmButton = {
                    TextButton(onClick = { viewModel.delete(target.id); deleting = null }) {
                        Text("删除", color = Color(0xFFD64541))
                    }
                },
                dismissButton = { TextButton(onClick = { deleting = null }) { Text("取消") } },
                containerColor = CardWhite,
            )
        }

        if (showImportExport && page == QBankPage.LIST) {
            ImportExportSheet(
                viewModel = viewModel,
                courseOptions = courseOptions,
                onDismiss = { showImportExport = false },
            )
        }
    }
}

@Composable
private fun QuestionListPage(
    state: QBankUiState,
    onBack: (() -> Unit)?,
    onAdd: () -> Unit,
    onEdit: (Question) -> Unit,
    onDelete: (Question) -> Unit,
    onStartQuiz: (String?, QuizMode) -> Unit,
    onOpenWrong: () -> Unit,
    onOpenImportExport: () -> Unit,
) {
    var showQuizPicker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // 顶栏
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = InkDark, modifier = Modifier.size(24.dp))
                }
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Text("本地题库", color = InkDark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onAdd) {
                Icon(Icons.Outlined.Add, "新增题目", tint = BrandGreen, modifier = Modifier.size(26.dp))
            }
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // 概览
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip("题目总数", state.questions.size.toString(), Modifier.weight(1f))
                StatChip("错题", state.wrongQuestions.size.toString(), Modifier.weight(1f))
                StatChip("课程", state.courses.size.toString(), Modifier.weight(1f))
            }

            // 操作
            ActionCard("开始刷题", "随机 / 顺序 / 只练错题", Icons.Outlined.PlayArrow) { showQuizPicker = true }
            ActionCard("错题本", "做错的题自动收集，连对 2 次移出", Icons.Outlined.ReportProblem, onOpenWrong)
            ActionCard("导入题库", "粘贴文字 / Word / PDF / JSON", Icons.Outlined.FileDownload, onOpenImportExport)
            ActionCard("导出与分享", "导出 JSON 发给同学", Icons.Outlined.FileUpload, onOpenImportExport)

            if (state.questions.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Outlined.MenuBook, null, tint = InkGray, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(12.dp))
                        Text("题库还是空的", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(6.dp))
                        Text("点右上角 ＋ 手动加题，或从资料导入", color = InkGray, fontSize = 12.5.sp)
                    }
                }
            } else {
                Text("全部题目（${state.questions.size}）", color = InkGray, fontSize = 13.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp))
                state.questions.forEach { q ->
                    QuestionRow(q, onClick = { onEdit(q) }, onLongPress = { onDelete(q) })
                }
            }
            // 给悬浮底栏留出空间：底栏是浮在内容之上的玻璃条
            Spacer(Modifier.height(120.dp))
        }
    }

    if (showQuizPicker) {
        QuizPickerDialog(
            courses = state.courses,
            onDismiss = { showQuizPicker = false },
            onStart = { course, mode ->
                showQuizPicker = false
                onStartQuiz(course, mode)
            },
        )
    }
}

@Composable
private fun QuizPickerDialog(
    courses: List<String>,
    onDismiss: () -> Unit,
    onStart: (String?, QuizMode) -> Unit,
) {
    var course by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(QuizMode.RANDOM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("开始刷题") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("范围", color = InkMid, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    Pill("全部", course == null) { course = null }
                    courses.take(3).forEach { c ->
                        Pill(c.take(6), course == c) { course = c }
                    }
                }
                Text("模式", color = InkMid, fontSize = 13.sp)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuizMode.entries.forEach { m ->
                        Pill(m.label, mode == m, fill = true) { mode = m }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onStart(course, mode) }) { Text("开始", color = BrandGreen) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
        containerColor = CardWhite,
    )
}

@Composable
private fun Pill(text: String, selected: Boolean, fill: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .clip(RoundedCornerShape(9.dp))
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
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(CardWhite).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = BrandGreen, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(label, color = InkGray, fontSize = 11.sp)
    }
}

@Composable
private fun ActionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CardWhite)
            .liquidPress(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = BrandGreen, modifier = Modifier.size(17.dp)) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = InkDark, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = InkGray, fontSize = 11.5.sp, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = InkGray, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun QuestionRow(q: Question, onClick: () -> Unit, onLongPress: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(CardWhite)
            .liquidPress(pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.clip(RoundedCornerShape(7.dp)).background(BrandGreenSoft)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Text(QuestionType.label(q.type), color = BrandGreen, fontSize = 10.sp)
        }
        if (!q.hasAnswer) {
            Spacer(Modifier.width(5.dp))
            Box(
                Modifier.clip(RoundedCornerShape(7.dp)).background(Color(0x22E8890C))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text("无答案", color = Color(0xFFB26A00), fontSize = 10.sp)
            }
        }
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            Text(q.stem, color = InkDark, fontSize = 13.5.sp, maxLines = 2, lineHeight = 19.sp)
            if (q.course.isNotBlank()) {
                Text(q.course, color = InkGray, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
        Icon(
            Icons.Outlined.Delete, "删除", tint = InkGray,
            modifier = Modifier.size(17.dp).clip(RoundedCornerShape(6.dp))
                .liquidPress(pressedScale = 0.9f, onClick = onLongPress),
        )
    }
}
