package com.fengkao.timetable.data.local

import android.content.Context
import com.fengkao.timetable.data.model.QBankFile
import com.fengkao.timetable.data.model.QBankFormat
import com.fengkao.timetable.data.model.Question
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
 * 题库本地持久化。
 *
 * 两个文件分开放：
 * - `qbank_questions.json`：题库本体（导出/导入的对象，schema 严格对齐 maojian-qbank-v1）
 * - `qbank_progress.json`：错题连对计数（纯本机学习状态，**不导出**，避免把个人错题记录带给别人）
 *
 * 写入用临时文件 + 原子替换；**失败会抛异常**，由 ViewModel 上报给用户，
 * 不做静默吞掉（静默失败会让用户以为题目存下来了，实际丢数据）。
 */
class QuestionBankStore(context: Context) {

    private val appContext = context.applicationContext
    private val questionsFile = File(appContext.filesDir, "qbank_questions.json")
    private val progressFile = File(appContext.filesDir, "qbank_progress.json")
    private val exportDir = File(appContext.filesDir, "exports").apply { mkdirs() }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val listSerializer = ListSerializer(Question.serializer())
    private val progressSerializer = MapSerializer(String.serializer(), WrongRecord.serializer())

    // ---------------------------------------------------------------- 题库

    /** 读全部题目；文件不存在返回空表（不预置任何题目） */
    suspend fun all(): List<Question> = withContext(Dispatchers.IO) { allBlocking() }

    fun allBlocking(): List<Question> {
        if (!questionsFile.exists()) return emptyList()
        // 解析失败说明文件损坏：保留原文件（改名备份），返回空表，避免直接崩
        return try {
            json.decodeFromString(listSerializer, questionsFile.readText())
        } catch (e: Exception) {
            runCatching {
                questionsFile.renameTo(File(appContext.filesDir, "qbank_questions.corrupt.json"))
            }
            emptyList()
        }
    }

    /** 整体覆盖写入；失败抛异常 */
    suspend fun save(items: List<Question>) = withContext(Dispatchers.IO) {
        writeAtomically(questionsFile, json.encodeToString(listSerializer, items))
    }

    /** 新增或更新；失败抛异常 */
    suspend fun upsert(question: Question) = withContext(Dispatchers.IO) {
        val next = allBlocking().toMutableList()
        val idx = next.indexOfFirst { it.id == question.id }
        if (idx >= 0) next[idx] = question else next += question
        writeAtomically(questionsFile, json.encodeToString(listSerializer, next))
    }

    /** 批量追加（导入用），返回实际新增数量；失败抛异常 */
    suspend fun addAll(questions: List<Question>): Int = withContext(Dispatchers.IO) {
        if (questions.isEmpty()) return@withContext 0
        val current = allBlocking().toMutableList()
        val existingIds = current.map { it.id }.toMutableSet()
        var added = 0
        for (q in questions) {
            if (q.id in existingIds) continue
            current += q
            existingIds += q.id
            added++
        }
        if (added > 0) {
            writeAtomically(questionsFile, json.encodeToString(listSerializer, current))
        }
        added
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        val next = allBlocking().filterNot { it.id == id }
        writeAtomically(questionsFile, json.encodeToString(listSerializer, next))
        // 连带清掉它的错题记录
        val p = readProgress()
        if (p.containsKey(id)) {
            writeAtomically(progressFile, json.encodeToString(progressSerializer, p - id))
        }
    }

    /** 按课程筛选 */
    suspend fun byCourse(course: String): List<Question> =
        all().filter { it.course == course }

    /** 所有课程名（去重、去空） */
    suspend fun courses(): List<String> =
        all().mapNotNull { it.course.takeIf { c -> c.isNotBlank() } }.distinct().sorted()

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

    /** 清空错题本 */
    suspend fun clearWrongBook() = withContext(Dispatchers.IO) {
        writeAtomically(progressFile, json.encodeToString(progressSerializer, emptyMap()))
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
