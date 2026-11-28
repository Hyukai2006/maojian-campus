package com.fengkao.timetable.ui.qbank

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fengkao.timetable.TimetableApp
import com.fengkao.timetable.data.local.QuestionImporter
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.WrongRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/** 刷题模式 */
enum class QuizMode(val label: String) {
    RANDOM("随机抽题"),
    SEQUENTIAL("顺序练习"),
    WRONG_ONLY("只练错题"),
}

/** 题库主页状态 */
data class QBankUiState(
    val questions: List<Question> = emptyList(),
    val progress: Map<String, WrongRecord> = emptyMap(),
    val loading: Boolean = true,
    val message: String? = null,
    val error: Boolean = false,
) {
    /** 错题本里的题（有错题记录且还没被移出） */
    val wrongQuestions: List<Question>
        get() = questions.filter { progress.containsKey(it.id) }

    val courses: List<String>
        get() = questions.mapNotNull { it.course.takeIf { c -> c.isNotBlank() } }.distinct().sorted()

    /** 按课程统计：课程 → (做对次数近似, 总题数)。这里只统计题量，正确率由刷题会话汇总 */
    fun countByCourse(): Map<String, Int> =
        questions.groupingBy { it.course.ifBlank { "未分类" } }.eachCount()
}

/** 一次刷题会话 */
data class QuizState(
    val mode: QuizMode = QuizMode.RANDOM,
    /** 本轮题目顺序 */
    val order: List<Question> = emptyList(),
    val index: Int = 0,
    /** 当前已选下标 */
    val selected: List<Int> = emptyList(),
    /** 是否已提交（显示判定与解析） */
    val submitted: Boolean = false,
    val lastCorrect: Boolean = false,
    /** 本题没有答案：只记「已作答」，不判对错、不计入正确率 */
    val lastNoAnswer: Boolean = false,
    /** 本轮答对数 */
    val correctCount: Int = 0,
    /** 本轮已答题数 */
    val answeredCount: Int = 0,
    val finished: Boolean = false,
) {
    val current: Question? get() = order.getOrNull(index)
    val total: Int get() = order.size
    /** 本轮正确率（0..1）；没答题时为 0 */
    val accuracy: Float get() = if (answeredCount == 0) 0f else correctCount.toFloat() / answeredCount
}

/**
 * 题库 ViewModel。
 *
 * 与 [com.fengkao.timetable.ui.countdown.CountdownViewModel] 同风格：
 * 状态用 StateFlow，读写走 IO 线程，出错时把消息放进 state 让界面提示，
 * **不静默吞异常**（题目存不下必须让用户知道）。
 */
class QBankViewModel(app: Application) : AndroidViewModel(app) {

    private val store get() = (getApplication() as TimetableApp).container.qbank

    private val _state = MutableStateFlow(QBankUiState())
    val state: StateFlow<QBankUiState> = _state.asStateFlow()

    private val _quiz = MutableStateFlow<QuizState?>(null)
    val quiz: StateFlow<QuizState?> = _quiz.asStateFlow()

    /** 导入预览（null = 没在预览） */
    private val _preview = MutableStateFlow<QuestionImporter.Preview?>(null)
    val preview: StateFlow<QuestionImporter.Preview?> = _preview.asStateFlow()

    init {
        reload()
    }

    // ---------------------------------------------------------------- 基础

    fun reload() {
        viewModelScope.launch {
            val qs = runCatching { store.all() }.getOrElse {
                _state.value = _state.value.copy(loading = false, message = "读取题库失败：${it.message}", error = true)
                return@launch
            }
            val prog = runCatching { store.progress() }.getOrDefault(emptyMap())
            _state.value = QBankUiState(questions = qs, progress = prog, loading = false)
        }
    }

    fun clearMessage() = _state.update { it.copy(message = null, error = false) }

    private fun MutableStateFlow<QBankUiState>.update(block: (QBankUiState) -> QBankUiState) {
        value = block(value)
    }

    private fun report(text: String, error: Boolean = false) {
        _state.value = _state.value.copy(message = text, error = error)
    }

    /** 新增或更新题目；失败会明确提示 */
    fun save(question: Question) {
        viewModelScope.launch {
            val toSave = question.copy(
                stem = question.stem.trim(),
                course = question.course.trim(),
                explanation = question.explanation.trim(),
                id = question.id.ifBlank {
                    QuestionGrader.stableId(question.course, question.stem, question.options)
                },
            )
            val result = runCatching { store.upsert(toSave) }
            result.onSuccess {
                report(if (question.id.isBlank()) "已添加题目" else "已保存修改")
                reload()
            }.onFailure {
                report("保存失败：${it.message}", error = true)
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            runCatching { store.delete(id) }
                .onSuccess { report("已删除"); reload() }
                .onFailure { report("删除失败：${it.message}", error = true) }
        }
    }

    fun newQuestionId(): String = ""

    /** 清空错题本（不动题目本身） */
    fun clearWrongBookPublic() {
        viewModelScope.launch {
            runCatching { store.clearWrongBook() }
                .onSuccess { report("错题本已清空"); reload() }
                .onFailure { report("清空失败：${it.message}", error = true) }
        }
    }

    // ---------------------------------------------------------------- 刷题

    fun startQuiz(course: String?, mode: QuizMode) {
        val pool = when (mode) {
            QuizMode.WRONG_ONLY -> _state.value.wrongQuestions
            else -> _state.value.questions
        }.filter { course.isNullOrBlank() || it.course == course }

        val ordered = when (mode) {
            QuizMode.RANDOM -> pool.shuffled()
            else -> pool.sortedBy { it.id }
        }
        if (ordered.isEmpty()) {
            report(
                when (mode) {
                    QuizMode.WRONG_ONLY -> "错题本是空的，先去刷几道题吧"
                    else -> "这个范围下还没有题目"
                },
                error = true,
            )
            return
        }
        _quiz.value = QuizState(mode = mode, order = ordered)
    }

    /** 点选项：单选/判断立即判，多选只记录选择 */
    fun selectOption(index: Int) {
        val q = _quiz.value ?: return
        if (q.submitted) return
        val cur = q.current ?: return
        val isMultiple = cur.type == com.fengkao.timetable.data.model.QuestionType.MULTIPLE
        val next = if (isMultiple) {
            if (index in q.selected) q.selected - index else q.selected + index
        } else {
            listOf(index)
        }
        _quiz.value = q.copy(selected = next.sorted())
        if (!isMultiple) submit()
    }

    /** 多选需要显式提交 */
    fun submit() {
        val q = _quiz.value ?: return
        if (q.submitted) return
        val cur = q.current ?: return
        if (q.selected.isEmpty()) return

        // 没有答案的题：只记「已作答」，不判对错、不计入正确率
        if (!cur.hasAnswer) {
            _quiz.value = q.copy(submitted = true, lastNoAnswer = true)
            return
        }

        val correct = QuestionGrader.isCorrect(cur.answer, q.selected)
        _quiz.value = q.copy(
            submitted = true,
            lastCorrect = correct,
            lastNoAnswer = false,
            correctCount = q.correctCount + if (correct) 1 else 0,
            answeredCount = q.answeredCount + 1,
        )
        // 记录错题进度（连对 2 次移出错题本）
        viewModelScope.launch {
            runCatching { store.recordAnswer(cur.id, correct) }
                .onSuccess { reload() }
        }
    }

    fun next() {
        val q = _quiz.value ?: return
        val nextIndex = q.index + 1
        _quiz.value = if (nextIndex >= q.order.size) {
            q.copy(finished = true)
        } else {
            q.copy(
                index = nextIndex,
                selected = emptyList(),
                submitted = false,
                lastCorrect = false,
                lastNoAnswer = false,
            )
        }
    }

    fun exitQuiz() {
        _quiz.value = null
    }

    // ---------------------------------------------------------------- 导入

    /** 文本导入：解析 + 去重 */
    fun previewText(raw: String, course: String) {
        val parsed = QuestionImporter.parseText(raw, course)
        _preview.value = QuestionImporter.buildPreview(_state.value.questions, parsed)
    }

    /** 文件导入：docx / pdf 已提取出的文本 */
    fun previewExtractedText(text: String, course: String) {
        previewText(text, course)
    }

    fun clearPreview() {
        _preview.value = null
    }

    /** 预览页里修改/删除某题（只在内存里，确认后才入库） */
    fun updatePreviewQuestion(oldId: String, updated: Question?) {
        val p = _preview.value ?: return
        _preview.value = if (updated == null) {
            p.copy(questions = p.questions.filterNot { it.id == oldId }, conflicts = p.conflicts.filterNot { it.id == oldId })
        } else {
            p.copy(
                questions = p.questions.map { if (it.id == oldId) updated else it },
                conflicts = p.conflicts.map { if (it.id == oldId) updated else it },
            )
        }
    }

    /** 确认入库：新题 + 用户保留的冲突题 */
    fun commitPreview(keepConflictIds: Set<String> = emptySet()) {
        val p = _preview.value ?: return
        val toAdd = p.questions + p.conflicts.filter { it.id in keepConflictIds }
        if (toAdd.isEmpty()) {
            report("没有可入库的题目")
            return
        }
        viewModelScope.launch {
            runCatching { store.addAll(toAdd) }
                .onSuccess { added ->
                    _preview.value = null
                    report("已导入 $added 道题")
                    reload()
                }
                .onFailure { report("导入失败：${it.message}", error = true) }
        }
    }

    // ---------------------------------------------------------------- 导入 JSON 文件

    fun importJson(text: String) {
        viewModelScope.launch {
            runCatching { store.parseImportJson(text) }
                .onSuccess { list ->
                    _preview.value = QuestionImporter.buildPreview(_state.value.questions, QuestionImporter.Preview(questions = list))
                }
                .onFailure { report(it.message ?: "导入失败", error = true) }
        }
    }

    // ---------------------------------------------------------------- 导出

    /** 导出 JSON，回调返回文件；失败给错误提示 */
    fun export(course: String?, onReady: (File) -> Unit) {
        viewModelScope.launch {
            val list = _state.value.questions.filter { course.isNullOrBlank() || it.course == course }
            if (list.isEmpty()) {
                report("没有可导出的题目", error = true)
                return@launch
            }
            val stamp = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
            val safe = store.safeFileName(course ?: "全部")
            val name = "题集_${safe}_$stamp.json"
            runCatching { store.exportToFile(list, name) }
                .onSuccess { onReady(it) }
                .onFailure { report("导出失败：${it.message}", error = true) }
        }
    }
}
