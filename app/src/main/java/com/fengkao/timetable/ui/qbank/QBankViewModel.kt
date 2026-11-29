package com.fengkao.timetable.ui.qbank

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fengkao.timetable.TimetableApp
import com.fengkao.timetable.data.local.QuestionImporter
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionBank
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

/**
 * 题库页面状态。
 *
 * 分两级：一级是题库列表（[banks]），二级是某个题库下的题目（[questions]）。
 * [questions] 始终只装当前打开的题库，切题库时整体替换。
 */
data class QBankUiState(
    val banks: List<QuestionBank> = emptyList(),
    /** 当前打开的题库；null = 停在列表页 */
    val currentBankId: String? = null,
    /** 全部题库的全部题目（切题库只换过滤条件，不再读盘） */
    val allQuestions: List<Question> = emptyList(),
    /** 所有题库的题目计数：bankId → 题数 */
    val questionCounts: Map<String, Int> = emptyMap(),
    val progress: Map<String, WrongRecord> = emptyMap(),
    val loading: Boolean = true,
    val message: String? = null,
    val error: Boolean = false,
) {
    val currentBank: QuestionBank?
        get() = banks.firstOrNull { it.id == currentBankId }

    /** 当前题库的题目 */
    val questions: List<Question>
        get() = currentBankId?.let { id -> allQuestions.filter { it.bankId == id } } ?: emptyList()

    /** 当前题库的错题（有错题记录且还没被移出） */
    val wrongQuestions: List<Question>
        get() = questions.filter { progress.containsKey(it.id) }

    val courses: List<String>
        get() = questions.mapNotNull { it.course.takeIf { c -> c.isNotBlank() } }.distinct().sorted()

    fun countOf(bankId: String): Int = questionCounts[bankId] ?: 0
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
 * 题库 ViewModel（多题库版）。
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

    /** 重新读取题库列表、当前题库的题目、错题进度 */
    fun reload() {
        viewModelScope.launch {
            val banks = runCatching { store.banks() }.getOrElse {
                _state.value = _state.value.copy(
                    loading = false, message = "读取题库失败：${it.message}", error = true,
                )
                return@launch
            }
            val all = runCatching { store.all() }.getOrDefault(emptyList())
            val progress = runCatching { store.progress() }.getOrDefault(emptyMap())

            // 当前题库被删掉了就退回列表
            val keep = _state.value.currentBankId?.takeIf { id -> banks.any { it.id == id } }

            _state.value = QBankUiState(
                banks = banks,
                currentBankId = keep,
                allQuestions = all,
                questionCounts = all.groupingBy { it.bankId }.eachCount(),
                progress = progress,
                loading = false,
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null, error = false)
    }

    private fun report(text: String, error: Boolean = false) {
        _state.value = _state.value.copy(message = text, error = error)
    }

    // ---------------------------------------------------------------- 题库本身

    /**
     * 打开某个题库。
     *
     * 只改 currentBankId —— 题目已经在 allQuestions 里，
     * 切库不读盘，点击立刻响应（以前的同步读文件会让大题库卡一下）。
     */
    fun openBank(bankId: String) {
        _state.value = _state.value.copy(currentBankId = bankId)
    }

    /** 关闭当前题库，回到题库列表 */
    fun closeBank() {
        _state.value = _state.value.copy(currentBankId = null)
    }

    /**
     * 新建题库。
     *
     * 成功后通过 [onCreated] 把新题库回传：调用方据此进入该题库，
     * 否则用户建完还停在列表上，会以为"没建成"。
     */
    fun createBank(name: String, onCreated: (QuestionBank) -> Unit = {}) {
        viewModelScope.launch {
            runCatching { store.createBank(name) }
                .onSuccess { bank ->
                    report("已创建「${bank.name}」")
                    reload()
                    openBank(bank.id)
                    onCreated(bank)
                }
                .onFailure { report("创建失败：${it.message}", error = true) }
        }
    }

    fun renameBank(bankId: String, name: String) {
        viewModelScope.launch {
            runCatching { store.renameBank(bankId, name) }
                .onSuccess { report("已重命名"); reload() }
                .onFailure { report("重命名失败：${it.message}", error = true) }
        }
    }

    /** 删除题库（连同题目与错题记录） */
    fun deleteBanks(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching { store.deleteBanks(ids) }
                .onSuccess { removed ->
                    if (_state.value.currentBankId in ids) closeBank()
                    report("已删除 ${ids.size} 个题库，共移除 $removed 道题")
                    reload()
                }
                .onFailure { report("删除失败：${it.message}", error = true) }
        }
    }

    // ---------------------------------------------------------------- 题目

    /** 新增或更新题目；失败会明确提示 */
    fun save(question: Question) {
        viewModelScope.launch {
            val bankId = question.bankId.ifBlank { _state.value.currentBankId.orEmpty() }
            if (bankId.isBlank()) {
                report("请先选择题库", error = true)
                return@launch
            }
            val toSave = question.copy(
                bankId = bankId,
                stem = question.stem.trim(),
                course = question.course.trim(),
                explanation = question.explanation.trim(),
                id = question.id.ifBlank {
                    QuestionGrader.stableId(question.course, question.stem, question.options, bankId)
                },
            )
            runCatching { store.upsert(toSave) }
                .onSuccess {
                    report(if (question.id.isBlank()) "已添加题目" else "已保存修改")
                    reload()
                }
                .onFailure { report("保存失败：${it.message}", error = true) }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            runCatching { store.deleteMany(setOf(id)) }
                .onSuccess { report("已删除"); reload() }
                .onFailure { report("删除失败：${it.message}", error = true) }
        }
    }

    /** 批量删除题目 */
    fun deleteMany(ids: Set<String>) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching { store.deleteMany(ids) }
                .onSuccess { removed ->
                    report("已删除 $removed 道题")
                    reload()
                }
                .onFailure { report("删除失败：${it.message}", error = true) }
        }
    }

    /** 清空当前题库的全部题目 */
    fun clearCurrentBank() {
        val ids = _state.value.questions.map { it.id }.toSet()
        if (ids.isEmpty()) {
            report("当前题库是空的")
            return
        }
        deleteMany(ids)
    }

    /** 清空错题本（不动题目本身）；只清当前题库 */
    fun clearWrongBookPublic() {
        val bankId = _state.value.currentBankId
        viewModelScope.launch {
            runCatching { store.clearWrongBook(bankId) }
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

    /** 文本导入：解析 + 去重（与当前题库比对） */
    fun previewText(raw: String, course: String) {
        val parsed = QuestionImporter.parseText(raw, course)
        val bankId = _state.value.currentBankId.orEmpty()
        val stamped = parsed.questions.map {
            it.copy(bankId = bankId, id = QuestionGrader.stableId(it.course, it.stem, it.options, bankId))
        }
        _preview.value = QuestionImporter.buildPreview(_state.value.questions, parsed.copy(questions = stamped))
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
            p.copy(
                questions = p.questions.filterNot { it.id == oldId },
                conflicts = p.conflicts.filterNot { it.id == oldId },
            )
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
        val bankId = _state.value.currentBankId.orEmpty()
        val toAdd = (p.questions + p.conflicts.filter { it.id in keepConflictIds })
            .map { it.copy(bankId = bankId) }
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
            val bankId = _state.value.currentBankId.orEmpty()
            runCatching { store.parseImportJson(text) }
                .onSuccess { list ->
                    val stamped = list.map {
                        it.copy(
                            bankId = bankId,
                            id = QuestionGrader.stableId(it.course, it.stem, it.options, bankId),
                        )
                    }
                    _preview.value = QuestionImporter.buildPreview(
                        _state.value.questions,
                        QuestionImporter.Preview(questions = stamped),
                    )
                }
                .onFailure { report(it.message ?: "导入失败", error = true) }
        }
    }

    // ---------------------------------------------------------------- 导出

    /** 导出当前题库的全部题目 */
    fun exportAll(onReady: (File) -> Unit) {
        val st = _state.value
        val list = st.questions
        if (list.isEmpty()) {
            report("当前题库没有题目", error = true)
            return
        }
        val stamp = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
        val safe = store.safeFileName(st.currentBank?.name ?: "题库")
        val name = "题集_${safe}_$stamp.json"
        viewModelScope.launch {
            runCatching { store.exportToFile(list, name) }
                .onSuccess { onReady(it) }
                .onFailure { report("导出失败：${it.message}", error = true) }
        }
    }

    /** 按课程导出当前题库里的某一门 */
    fun exportCourse(course: String, onReady: (File) -> Unit) {
        val list = _state.value.questions.filter { it.course == course }
        if (list.isEmpty()) {
            report("这门课没有题目", error = true)
            return
        }
        val stamp = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE)
        val safe = store.safeFileName(course)
        val name = "题集_${safe}_$stamp.json"
        viewModelScope.launch {
            runCatching { store.exportToFile(list, name) }
                .onSuccess { onReady(it) }
                .onFailure { report("导出失败：${it.message}", error = true) }
        }
    }
}
