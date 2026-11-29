package com.fengkao.timetable.ui.qbank

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionBank
import com.fengkao.timetable.data.model.QuestionType
import com.fengkao.timetable.ui.navigation.PageStack

/**
 * 本地题库（底部导航第 2 个 tab）。
 *
 * 层级：
 * - 一级 题库列表（我的题库）
 * - 二级 题库详情 / 新建题库 / 编辑题库
 * - 三级 添加题目 / 编辑题目 / 刷题 / 错题本 / 导入预览 / 导入题库
 *
 * 用 [PageStack] 承载，与「我的」页共用同一套横向滑动 + 淡入淡出过渡，
 * 不再用弹窗叠弹窗 —— 那些机型上的「层级错乱」正是多层窗口导致的。
 */
@Composable
fun QuestionBankTab(
    viewModel: QBankViewModel,
    courseOptions: List<String>,
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val quiz by viewModel.quiz.collectAsStateWithLifecycle()
    val preview by viewModel.preview.collectAsStateWithLifecycle()

    var stack by rememberSaveable { mutableStateOf(listOf(QBankPage.BANKS.name)) }
    fun go(page: QBankPage) { stack = pushQBankPage(stack, page) }

    // 返回时顺手收掉会话状态：否则退出刷题后 quiz 非空，
    // 下次进来会被自动弹回刷题页，用户会觉得「退不出去」。
    fun back() {
        when (stack.lastOrNull()) {
            QBankPage.QUIZ.name -> viewModel.exitQuiz()
            QBankPage.PREVIEW.name -> viewModel.clearPreview()
            else -> Unit
        }
        stack = popQBankPage(stack)
    }

    // 正在编辑的题目（null = 没有在编辑）；放在页面级，跨重组保留
    var editingQuestion by remember { mutableStateOf<Question?>(null) }
    // 导入预览里正在校对的题（与 editingQuestion 分开，避免互相干扰）
    var previewEditTarget by remember { mutableStateOf<Question?>(null) }
    // 导入/导出页要用的临时状态
    var importMode by remember { mutableStateOf(ImportMode.LIST) }

    // 有刷题会话就自动进刷题页（从详情页点「开始刷题」时已入栈，这里兜底）
    LaunchedEffect(quiz) {
        if (quiz != null && stack.lastOrNull() != QBankPage.QUIZ.name) go(QBankPage.QUIZ)
    }
    // 有导入预览就自动进预览页
    LaunchedEffect(preview) {
        if (preview != null && stack.lastOrNull() != QBankPage.PREVIEW.name) go(QBankPage.PREVIEW)
    }

    // 刷题页有自己的底部大按钮，悬浮导航栏会压住它 —— 只在刷题时收起底栏。
    // 其它页面依赖 QBankPageScaffold 的 116dp 底部留白，底栏可以正常显示。
    val setBarHidden = com.fengkao.timetable.ui.LocalArrangeMode.current
    val onQuiz = stack.lastOrNull() == QBankPage.QUIZ.name
    LaunchedEffect(onQuiz) { setBarHidden(onQuiz) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { setBarHidden(false) }
    }

    PageStack(stack, ::back) { key ->
        when (QBankPage.valueOf(key)) {
            QBankPage.BANKS -> QBankListPage(
                state = state,
                onOpen = { bank ->
                    viewModel.openBank(bank.id)
                    go(QBankPage.BANK)
                },
                onCreate = { go(QBankPage.BANK_EDIT) },
                onBatchDelete = { ids -> viewModel.deleteBanks(ids) },
            )

            QBankPage.BANK -> QBankDetailPage(
                state = state,
                onBack = ::back,
                onEditBank = { go(QBankPage.DETAIL_EDIT) },
                onAddQuestion = {
                    editingQuestion = Question(
                        bankId = state.currentBankId.orEmpty(),
                        type = QuestionType.SINGLE,
                        options = listOf("", "", "", ""),
                    )
                    go(QBankPage.QUESTION)
                },
                onEditQuestion = { q ->
                    editingQuestion = q
                    go(QBankPage.QUESTION_EDIT)
                },
                onStartQuiz = { go(QBankPage.QUIZ) },
                onOpenWrong = { go(QBankPage.WRONG) },
                onOpenImport = {
                    importMode = ImportMode.LIST
                    go(QBankPage.IMPORT)
                },
                onExport = {
                    importMode = ImportMode.EXPORT
                    go(QBankPage.IMPORT)
                },
                onDeleteQuestions = { ids -> viewModel.deleteMany(ids) },
            )

            QBankPage.BANK_EDIT -> QBankEditPage(
                bank = null,
                questionCount = 0,
                onBack = ::back,
                onSave = { name ->
                    // 建完直接进新题库：停在列表上用户会以为没建成
                    viewModel.createBank(name) {
                        stack = listOf(QBankPage.BANKS.name, QBankPage.BANK.name)
                    }
                },
            )

            QBankPage.DETAIL_EDIT -> {
                val bank = state.currentBank
                QBankEditPage(
                    bank = bank,
                    questionCount = state.questions.size,
                    onBack = ::back,
                    onSave = { name ->
                        if (bank != null) viewModel.renameBank(bank.id, name)
                        back()
                    },
                    onDelete = if (bank == null) null else ({
                        viewModel.deleteBanks(setOf(bank.id))
                        stack = listOf(QBankPage.BANKS.name)
                    }),
                )
            }

            QBankPage.QUESTION -> {
                val target = editingQuestion
                if (target == null) { QBankPopWhenMissing(::back); return@PageStack }
                QuestionEditPage(
                    initial = target,
                    courseOptions = courseOptions,
                    bankName = state.currentBank?.name.orEmpty(),
                    onBack = ::back,
                    onSave = { q ->
                        viewModel.save(q)
                        back()
                    },
                )
            }

            QBankPage.QUESTION_EDIT -> {
                val target = editingQuestion
                if (target == null) { QBankPopWhenMissing(::back); return@PageStack }
                QuestionEditPage(
                    initial = target,
                    courseOptions = courseOptions,
                    bankName = state.currentBank?.name.orEmpty(),
                    onBack = ::back,
                    onSave = { q ->
                        viewModel.save(q)
                        back()
                    },
                    onDelete = {
                        viewModel.delete(target.id)
                        back()
                    },
                )
            }

            QBankPage.QUIZ -> QuizScreen(
                viewModel = viewModel,
                onExit = {
                    viewModel.exitQuiz()
                    back()
                },
            )

            QBankPage.WRONG -> WrongBookScreen(
                viewModel = viewModel,
                onBack = ::back,
            )

            QBankPage.PREVIEW -> ImportPreviewScreen(
                viewModel = viewModel,
                courseOptions = courseOptions,
                onDone = ::back,
                onEditQuestion = { q ->
                    previewEditTarget = q
                    go(QBankPage.PREVIEW_EDIT)
                },
            )

            QBankPage.PREVIEW_EDIT -> {
                val target = previewEditTarget
                if (target == null) { QBankPopWhenMissing(::back); return@PageStack }
                QuestionEditPage(
                    initial = target,
                    courseOptions = courseOptions,
                    bankName = state.currentBank?.name.orEmpty(),
                    onBack = ::back,
                    onSave = { updated ->
                        viewModel.updatePreviewQuestion(target.id, updated)
                        back()
                    },
                )
            }

            QBankPage.IMPORT -> ImportExportPage(
                viewModel = viewModel,
                courseOptions = state.courses,
                initialMode = importMode,
                onBack = ::back,
                onShare = { file -> shareFile(context, file) },
            )
        }
    }
}

/** 导入导出页打开时要显示哪一块 */
internal enum class ImportMode { LIST, EXPORT }

/** 用 FileProvider 把导出文件交给系统分享面板 */
internal fun shareFile(context: android.content.Context, file: java.io.File) {
    runCatching {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(intent, "分享题库").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/**
 * 取 StateFlow 的小包装。
 *
 * 直接用 collectAsStateWithLifecycle 需要到处 import，
 * 这里集中一次，页面代码更短。
 */
