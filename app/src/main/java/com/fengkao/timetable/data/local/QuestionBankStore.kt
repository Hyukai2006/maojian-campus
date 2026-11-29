package com.fengkao.timetable.data.local

import android.content.Context
import com.fengkao.timetable.data.model.QBankFile
import com.fengkao.timetable.data.model.QBankFormat
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionBank
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.WrongRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * 题库本地持久化（多题库版）。
 *
 * 三个文件分开放：
 * - `qbank_banks.json`：题库列表（每个题库的名字、创建时间）
 * - `qbank_questions.json`：所有题目，每题用 `bankId` 归属到某个题库
 * - `qbank_progress.json`：错题连对计数（纯本机学习状态，**不导出**）
 *
 * 题目和题库分文件存，而不是「一个题库一个文件」：
 * 题目总数通常远小于文件数带来的开销，一个文件读写更快，
 * 也避免用户建几百个题库后目录里一堆碎文件。
 *
 * 写入用临时文件 + 原子替换；**失败会抛异常**，由 ViewModel 上报给用户，
 * 不做静默吞掉（静默失败会让用户以为存下来了，实际丢数据）。
 */
class QuestionBankStore(context: Context) {

    private val appContext = context.applicationContext
    private val banksFile = File(appContext.filesDir, "qbank_banks.json")
    private val questionsFile = File(appContext.filesDir, "qbank_questions.json")
    private val progressFile = File(appContext.filesDir, "qbank_progress.json")
    private val exportDir = File(appContext.filesDir, "exports").apply { mkdirs() }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val bankListSerializer = ListSerializer(QuestionBank.serializer())
    private val questionListSerializer = ListSerializer(Question.serializer())
    private val progressSerializer = MapSerializer(String.serializer(), WrongRecord.serializer())

    // ---------------------------------------------------------------- 题库

    /** 读题库列表；首次使用时自动建一个默认题库，并把无归属的旧题收进来 */
    suspend fun banks(): List<QuestionBank> = withContext(Dispatchers.IO) { banksBlocking() }

    fun banksBlocking(): List<QuestionBank> {
        val loaded = readBanks()
        val questions = readQuestions()

        // 老数据迁移：题目没有 bankId，或题库文件不存在但有题目
        val orphans = questions.filter { it.bankId.isBlank() }
        if (loaded.isEmpty() && questions.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val default = QuestionBank(
                id = QuestionBank.DEFAULT_ID,
                name = QuestionBank.DEFAULT_NAME,
                createdAt = now,
                updatedAt = now,
            )
            writeBanks(listOf(default))
            writeQuestions(questions.map { it.copy(bankId = default.id) })
            return listOf(default)
        }
        if (orphans.isNotEmpty()) {
            // 题库列表非空但个别题没归属：挂到第一个题库，避免它们凭空消失
            val fallback = loaded.first().id
            writeQuestions(questions.map { if (it.bankId.isBlank()) it.copy(bankId = fallback) else it })
        }
        return loaded
    }

    private fun readBanks(): List<QuestionBank> {
        if (!banksFile.exists()) return emptyList()
        return try {
            json.decodeFromString(bankListSerializer, banksFile.readText())
        } catch (e: Exception) {
            runCatching { banksFile.renameTo(File(appContext.filesDir, "qbank_banks.corrupt.json")) }
            emptyList()
        }
    }

    private fun writeBanks(list: List<QuestionBank>) =
        writeAtomically(banksFile, json.encodeToString(bankListSerializer, list))

    /** 新建题库；重名自动加序号 */
    suspend fun createBank(name: String): QuestionBank = withContext(Dispatchers.IO) {
        val trimmed = name.trim().take(QuestionBank.NAME_MAX)
        require(trimmed.isNotBlank()) { "题库名不能为空" }
        val now = System.currentTimeMillis()
        val existing = readBanks()
        val finalName = uniqueName(trimmed, existing.map { it.name })
        val bank = QuestionBank(
            id = newId(),
            name = finalName,
            createdAt = now,
            updatedAt = now,
        )
        writeBanks(existing + bank)
        bank
    }

    /** 重命名题库 */
    suspend fun renameBank(id: String, name: String) = withContext(Dispatchers.IO) {
        val trimmed = name.trim().take(QuestionBank.NAME_MAX)
        require(trimmed.isNotBlank()) { "题库名不能为空" }
        val list = readBanks()
        val others = list.filter { it.id != id }
        val finalName = uniqueName(trimmed, others.map { it.name })
        writeBanks(
            list.map {
                if (it.id == id) it.copy(name = finalName, updatedAt = System.currentTimeMillis()) else it
            }
        )
    }

    /**
     * 删除题库（**连同其中的题目和错题记录**）。
     *
     * 这是用户明确点击「删除」后的行为，不做保留；
     * 调用方必须在界面上把后果说清楚。
     */
    suspend fun deleteBanks(ids: Set<String>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        val remainingBanks = readBanks().filterNot { it.id in ids }
        val removedQuestions = readQuestions().filter { it.bankId in ids }
        val remainingQuestions = readQuestions().filterNot { it.bankId in ids }
        writeBanks(remainingBanks)
        writeQuestions(remainingQuestions)
        // 连带清掉这些题的错题记录
        val removedIds = removedQuestions.map { it.id }.toSet()
        if (removedIds.isNotEmpty()) {
            val p = readProgress().filterKeys { it !in removedIds }
            writeAtomically(progressFile, json.encodeToString(progressSerializer, p))
        }
        removedQuestions.size
    }

    /** 题库重名时补序号：内科 → 内科 2 → 内科 3 */
    private fun uniqueName(base: String, used: List<String>): String {
        if (base !in used) return base
        var n = 2
        while (true) {
            val candidate = "$base $n"
            if (candidate !in used) return candidate
            n++
        }
    }

    private fun newId(): String =
        "bank_" + System.currentTimeMillis().toString(36) + "_" + (1000..9999).random()

    // ---------------------------------------------------------------- 题目

    /** 读全部题目（所有题库） */
    suspend fun all(): List<Question> = withContext(Dispatchers.IO) { readQuestions() }

    fun allBlocking(): List<Question> = readQuestions()

    /** 读某个题库的题目 */
    suspend fun questionsOf(bankId: String): List<Question> =
        withContext(Dispatchers.IO) { readQuestions().filter { it.bankId == bankId } }

    private fun readQuestions(): List<Question> {
        if (!questionsFile.exists()) return emptyList()
        return try {
            json.decodeFromString(questionListSerializer, questionsFile.readText())
        } catch (e: Exception) {
            runCatching {
                questionsFile.renameTo(File(appContext.filesDir, "qbank_questions.corrupt.json"))
            }
            emptyList()
        }
    }

    private fun writeQuestions(list: List<Question>) =
        writeAtomically(questionsFile, json.encodeToString(questionListSerializer, list))

    suspend fun saveAll(items: List<Question>) = withContext(Dispatchers.IO) { writeQuestions(items) }

    /** 新增或更新；失败抛异常 */
    suspend fun upsert(question: Question) = withContext(Dispatchers.IO) {
        val next = readQuestions().toMutableList()
        val idx = next.indexOfFirst { it.id == question.id }
        if (idx >= 0) next[idx] = question else next += question
        writeQuestions(next)
        touchBank(question.bankId)
    }

    /** 批量追加（导入用），返回实际新增数量 */
    suspend fun addAll(questions: List<Question>): Int = withContext(Dispatchers.IO) {
        if (questions.isEmpty()) return@withContext 0
        val current = readQuestions().toMutableList()
        val existingIds = current.map { it.id }.toMutableSet()
        var added = 0
        for (q in questions) {
            if (q.id in existingIds) continue
            current += q
            existingIds += q.id
            added++
        }
        if (added > 0) {
            writeQuestions(current)
            questions.map { it.bankId }.distinct().forEach { touchBank(it) }
        }
        added
    }

    /** 删单题 */
    suspend fun delete(id: String) = withContext(Dispatchers.IO) { deleteMany(setOf(id)) }

    /**
     * 批量删除题目（含错题记录）。
     * 返回实际删除的数量。
     */
    suspend fun deleteMany(ids: Set<String>): Int = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext 0
        val all = readQuestions()
        val remaining = all.filterNot { it.id in ids }
        val removed = all.size - remaining.size
        if (removed > 0) {
            writeQuestions(remaining)
            val p = readProgress().filterKeys { it !in ids }
            writeAtomically(progressFile, json.encodeToString(progressSerializer, p))
        }
        removed
    }

    /** 更新题库的修改时间，让列表按最近使用排序 */
    private fun touchBank(bankId: String) {
        if (bankId.isBlank()) return
        val list = readBanks()
        if (list.none { it.id == bankId }) return
        writeBanks(
            list.map {
                if (it.id == bankId) it.copy(updatedAt = System.currentTimeMillis()) else it
            }
        )
    }

    /** 所有课程名（去重、去空）；可按题库过滤 */
    suspend fun courses(bankId: String? = null): List<String> =
        all()
            .filter { bankId == null || it.bankId == bankId }
            .mapNotNull { it.course.takeIf { c -> c.isNotBlank() } }
            .distinct()
            .sorted()

    // ---------------------------------------------------------------- 错题

    private fun readProgress(): Map<String, WrongRecord> = runCatching {
        if (!progressFile.exists()) return emptyMap()
        json.decodeFromString(progressSerializer, progressFile.readText())
    }.getOrDefault(emptyMap())

    suspend fun progress(): Map<String, WrongRecord> = withContext(Dispatchers.IO) { readProgress() }

    fun progressBlocking(): Map<String, WrongRecord> = readProgress()

    /**
     * 记录一次作答，返回更新后的错题状态。
     * 连对达到 [QuestionGrader.MAX_STREAK] 时从错题本移除。
     */
    suspend fun recordAnswer(questionId: String, correct: Boolean): WrongRecord =
        withContext(Dispatchers.IO) {
            val p = readProgress().toMutableMap()
            val old = p[questionId] ?: WrongRecord()
            val newStreak = QuestionGrader.nextStreak(old.streak, correct)
            val updated = if (correct) {
                old.copy(streak = newStreak)
            } else {
                WrongRecord(
                    streak = 0,
                    wrongCount = old.wrongCount + 1,
                    lastWrongAt = System.currentTimeMillis(),
                )
            }
            if (QuestionGrader.shouldLeaveWrongBook(updated.streak)) {
                p.remove(questionId)
            } else if (updated.wrongCount > 0 || updated.streak > 0) {
                p[questionId] = updated
            }
            writeAtomically(progressFile, json.encodeToString(progressSerializer, p))
            updated
        }

    /** 清空错题本；传 bankId 只清该题库的 */
    suspend fun clearWrongBook(bankId: String? = null) = withContext(Dispatchers.IO) {
        val p = if (bankId == null) {
            emptyMap()
        } else {
            val idsInBank = readQuestions().filter { it.bankId == bankId }.map { it.id }.toSet()
            readProgress().filterKeys { it !in idsInBank }
        }
        writeAtomically(progressFile, json.encodeToString(progressSerializer, p))
    }

    // ---------------------------------------------------------------- 导入导出

    /** 生成导出文件（写到 files/exports/），返回文件 */
    suspend fun exportToFile(questions: List<Question>, fileName: String): File =
        withContext(Dispatchers.IO) {
            exportDir.mkdirs()
            val target = File(exportDir, fileName)
            val payload = QBankFile(
                format = QBankFormat.ID,
                exportedAt = System.currentTimeMillis(),
                questions = questions,
            )
            writeAtomically(target, json.encodeToString(QBankFile.serializer(), payload))
            target
        }

    /** 解析导入的 JSON 文本；format 不匹配或损坏抛异常（由调用方转成友好提示） */
    suspend fun parseImportJson(text: String): List<Question> = withContext(Dispatchers.IO) {
        val payload = try {
            json.decodeFromString(QBankFile.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("文件格式不正确，可能不是题库文件或已损坏", e)
        }
        if (payload.format != QBankFormat.ID) {
            throw IllegalArgumentException("题库格式版本不支持：${payload.format}")
        }
        payload.questions
    }

    /** 导出用的安全文件名：去掉路径分隔符等非法字符 */
    fun safeFileName(raw: String): String =
        raw.replace(Regex("""[\\/:*?"<>|\s]+"""), "_").trim('_').ifBlank { "全部" }

    private fun writeAtomically(target: File, text: String) {
        val dir = target.parentFile ?: throw IllegalStateException("目录不存在")
        if (!dir.exists() && !dir.mkdirs()) throw IllegalStateException("无法创建目录：${dir.path}")
        val tmp = File(dir, "${target.name}.tmp")
        tmp.writeText(text)
        try {
            Files.move(
                tmp.toPath(), target.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
