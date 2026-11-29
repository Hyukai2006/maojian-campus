package com.fengkao.timetable.data.model

import kotlinx.serialization.Serializable
import java.security.MessageDigest

/**
 * 题库题目。
 *
 * 字段严格对齐导出格式 `maojian-qbank-v1`，改动会导致别人手里的题库文件读不进来。
 *
 * [answer] 存的是**选项下标**而不是字母：字母只是给人看的，下标才是判断对错的依据，
 * 判断题固定 options = ["正确","错误"]，answer 用 [0]/[1]。
 */
@Serializable
data class Question(
    val id: String = "",
    /**
     * 所属题库 id。
     *
     * 老版本文件没有这个字段，反序列化会拿到空串，
     * 由 [com.fengkao.timetable.data.local.QuestionBankStore] 统一归到默认题库。
     */
    val bankId: String = "",
    /** 所属课程；允许空（未归类） */
    val course: String = "",
    /** single | multiple | judge */
    val type: String = QuestionType.SINGLE,
    val stem: String = "",
    /** 选项文本（不含 A./B. 前缀） */
    val options: List<String> = emptyList(),
    /** 正确选项下标 */
    val answer: List<Int> = emptyList(),
    val explanation: String = "",
    val tags: List<String> = emptyList(),
) {
    /** 判断题的固定选项 */
    fun effectiveOptions(): List<String> =
        if (type == QuestionType.JUDGE) QuestionType.JUDGE_OPTIONS else options

    /** 答案是否完整填好（至少一个下标且都在范围内） */
    fun isAnswerValid(): Boolean {
        val n = effectiveOptions().size
        return answer.isNotEmpty() && answer.all { it in 0 until n }
    }

    /** 是否已经有答案；没有答案的题可以入库，但不能判对错 */
    val hasAnswer: Boolean get() = isAnswerValid()

    /**
     * 能否入库：题干非空 + 选项够数 + 答案要么为空、要么有效。
     *
     * 答案允许为空 —— 很多资料只有题目没有答案，这种情况应当保留题目、
     * 让用户之后补充，而不是导入时直接丢掉。
     */
    fun isValidForBank(): Boolean {
        if (stem.isBlank()) return false
        val n = effectiveOptions().size
        if (n < 2) return false
        // 有答案时必须全部落在选项范围内；没有答案则放行
        return answer.isEmpty() || isAnswerValid()
    }
}

/** 题型常量 */
object QuestionType {
    const val SINGLE = "single"
    const val MULTIPLE = "multiple"
    const val JUDGE = "judge"

    /** 判断题固定选项，顺序不能变：[0]=正确，[1]=错误 */
    val JUDGE_OPTIONS: List<String> = listOf("正确", "错误")

    val all: List<String> = listOf(SINGLE, MULTIPLE, JUDGE)

    fun label(type: String): String = when (type) {
        MULTIPLE -> "多选"
        JUDGE -> "判断"
        else -> "单选"
    }
}

/** 题库文件外壳（带 format 便于以后升级格式） */
@Serializable
data class QBankFile(
    val format: String = QBankFormat.ID,
    val exportedAt: Long = 0L,
    val questions: List<Question> = emptyList(),
)

object QBankFormat {
    const val ID = "maojian-qbank-v1"
}

/**
 * 判题与错题计数的纯函数。
 *
 * 全部不依赖 Android、不读时钟，方便单元测试覆盖。
 */
object QuestionGrader {

    /** 选项下标 ↔ 字母（0→A、1→B…） */
    fun letterOf(index: Int): String =
        if (index in 0..25) ('A' + index).toString() else ""

    fun indexOfLetter(letter: Char): Int {
        val c = letter.uppercaseChar()
        return if (c in 'A'..'Z') c - 'A' else -1
    }

    /** 字母串 → 下标数组。支持 "AC"、"A,C"、"A C"、"A、C" */
    fun parseAnswerLetters(raw: String): List<Int> {
        val out = LinkedHashSet<Int>()
        raw.forEach { ch ->
            val idx = indexOfLetter(ch)
            if (idx >= 0) out.add(idx)
        }
        return out.sorted()
    }

    /** 下标数组 → 字母串（用于编辑页回显与导出可读性） */
    fun lettersOf(answer: List<Int>): String =
        answer.sorted().mapNotNull { letterOf(it).ifBlank { null } }.joinToString("")

    /**
     * 判定作答是否正确。
     *
     * 多选必须**完全一致**：漏选、多选都算错（这是考试标准，不做宽容处理）。
     */
    fun isCorrect(answer: List<Int>, selected: List<Int>): Boolean {
        val a = answer.toSet()
        val s = selected.toSet()
        if (a.isEmpty()) return false
        return a == s
    }

    /** 单次作答后新的连对次数 */
    fun nextStreak(currentStreak: Int, correct: Boolean): Int =
        if (correct) (currentStreak + 1).coerceAtMost(MAX_STREAK) else 0

    /** 连对达到上限即移出错题本 */
    fun shouldLeaveWrongBook(newStreak: Int): Boolean = newStreak >= MAX_STREAK

    /** 连续答对多少次移出错题本 */
    const val MAX_STREAK = 2

    /**
     * 为题目生成确定性 id。
     *
     * 用 课程+题干+选项 做哈希：同一份资料重复导入会得到相同 id，天然去重；
     * 而答案不同不影响 id —— 这样才检测得出「同 id 但答案不同」的冲突。
     */
    fun stableId(
        course: String,
        stem: String,
        options: List<String>,
        bankId: String = "",
    ): String {
        val payload = buildString {
            // bankId 参与哈希：不同题库里内容相同的题各自独立，
            // 互不覆盖（否则往两个题库加同一道题只会剩一份）。
            append(bankId.trim()).append('\u0001')
            append(course.trim()).append('\u0001')
            append(stem.trim()).append('\u0001')
            options.forEach { append(it.trim()).append('\u0002') }
        }
        val digest = MessageDigest.getInstance("SHA-1").digest(payload.toByteArray())
        return "q_" + digest.joinToString("") { "%02x".format(it) }.take(24)
    }
}

/** 错题记录（存 qbank_progress.json，不进导出文件） */
@Serializable
data class WrongRecord(
    /** 当前连对次数；答错清零 */
    val streak: Int = 0,
    /** 累计答错次数 */
    val wrongCount: Int = 0,
    /** 最近一次做错的时间 */
    val lastWrongAt: Long = 0L,
)
