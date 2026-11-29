package com.fengkao.timetable.data

import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 判题与错题计数纯函数测试。
 * 不依赖 Android、不读时钟，任何机器上结果一致。
 */
class QuestionGraderTest {

    // ---------------------------------------------------------- 字母 ↔ 下标

    @Test
    fun `下标转字母`() {
        assertEquals("A", QuestionGrader.letterOf(0))
        assertEquals("B", QuestionGrader.letterOf(1))
        assertEquals("D", QuestionGrader.letterOf(3))
    }

    @Test
    fun `字母转下标`() {
        assertEquals(0, QuestionGrader.indexOfLetter('A'))
        assertEquals(2, QuestionGrader.indexOfLetter('c'))
        assertEquals(-1, QuestionGrader.indexOfLetter('1'))
    }

    @Test
    fun `解析连续字母答案`() {
        assertEquals(listOf(0, 2), QuestionGrader.parseAnswerLetters("AC"))
    }

    @Test
    fun `解析带分隔符的字母答案`() {
        assertEquals(listOf(0, 2), QuestionGrader.parseAnswerLetters("A,C"))
        assertEquals(listOf(0, 2), QuestionGrader.parseAnswerLetters("A、C"))
        assertEquals(listOf(0, 2), QuestionGrader.parseAnswerLetters("A C"))
    }

    @Test
    fun `解析答案去重并排序`() {
        assertEquals(listOf(0, 1), QuestionGrader.parseAnswerLetters("BA"))
        assertEquals(listOf(1), QuestionGrader.parseAnswerLetters("BB"))
    }

    @Test
    fun `解析空答案返回空`() {
        assertTrue(QuestionGrader.parseAnswerLetters("").isEmpty())
        assertTrue(QuestionGrader.parseAnswerLetters("答案").isEmpty())
    }

    @Test
    fun `下标转字母串`() {
        assertEquals("AC", QuestionGrader.lettersOf(listOf(2, 0)))
        assertEquals("", QuestionGrader.lettersOf(emptyList()))
    }

    // ---------------------------------------------------------- 判对错

    @Test
    fun `单选答对`() {
        assertTrue(QuestionGrader.isCorrect(listOf(0), listOf(0)))
    }

    @Test
    fun `单选答错`() {
        assertFalse(QuestionGrader.isCorrect(listOf(0), listOf(1)))
    }

    @Test
    fun `多选完全一致才算对`() {
        assertTrue(QuestionGrader.isCorrect(listOf(0, 2), listOf(2, 0)))
    }

    @Test
    fun `多选漏选算错`() {
        assertFalse(QuestionGrader.isCorrect(listOf(0, 2), listOf(0)))
    }

    @Test
    fun `多选多选算错`() {
        assertFalse(QuestionGrader.isCorrect(listOf(0, 2), listOf(0, 1, 2)))
    }

    @Test
    fun `未作答算错`() {
        assertFalse(QuestionGrader.isCorrect(listOf(0), emptyList()))
    }

    @Test
    fun `答案为空时任何作答都算错`() {
        assertFalse(QuestionGrader.isCorrect(emptyList(), emptyList()))
        assertFalse(QuestionGrader.isCorrect(emptyList(), listOf(0)))
    }

    @Test
    fun `判断题正确`() {
        assertTrue(QuestionGrader.isCorrect(listOf(0), listOf(0)))
        assertTrue(QuestionGrader.isCorrect(listOf(1), listOf(1)))
    }

    @Test
    fun `判断题答反`() {
        assertFalse(QuestionGrader.isCorrect(listOf(0), listOf(1)))
    }

    // ---------------------------------------------------------- 错题连对计数

    @Test
    fun `答错清零`() {
        assertEquals(0, QuestionGrader.nextStreak(1, false))
        assertEquals(0, QuestionGrader.nextStreak(0, false))
    }

    @Test
    fun `答对累加`() {
        assertEquals(1, QuestionGrader.nextStreak(0, true))
        assertEquals(2, QuestionGrader.nextStreak(1, true))
    }

    @Test
    fun `连对两次移出错题本`() {
        var streak = 0
        streak = QuestionGrader.nextStreak(streak, true)
        assertFalse(QuestionGrader.shouldLeaveWrongBook(streak))
        streak = QuestionGrader.nextStreak(streak, true)
        assertTrue(QuestionGrader.shouldLeaveWrongBook(streak))
    }

    @Test
    fun `对错交替不会移出`() {
        var streak = 0
        repeat(5) {
            streak = QuestionGrader.nextStreak(streak, true)
            streak = QuestionGrader.nextStreak(streak, false)
        }
        assertFalse(QuestionGrader.shouldLeaveWrongBook(streak))
    }

    @Test
    fun `连对超过上限被夹住`() {
        assertEquals(QuestionGrader.MAX_STREAK, QuestionGrader.nextStreak(99, true))
    }

    // ---------------------------------------------------------- 稳定性 id

    @Test
    fun `相同内容生成相同 id`() {
        val a = QuestionGrader.stableId("基础护理学", "题干", listOf("A", "B"))
        val b = QuestionGrader.stableId("基础护理学", "题干", listOf("A", "B"))
        assertEquals(a, b)
        assertTrue(a.startsWith("q_"))
    }

    @Test
    fun `内容不同生成不同 id`() {
        val a = QuestionGrader.stableId("课程A", "题干", listOf("A", "B"))
        val b = QuestionGrader.stableId("课程B", "题干", listOf("A", "B"))
        assertTrue(a != b)
    }

    @Test
    fun `答案不同不影响 id（才能检测冲突）`() {
        // id 只由 课程+题干+选项 决定，答案不参与
        val a = QuestionGrader.stableId("课", "题", listOf("A", "B"))
        val b = QuestionGrader.stableId("课", "题", listOf("A", "B"))
        assertEquals(a, b)
    }

    @Test
    fun `不同题库的同内容题 id 不同`() {
        // 否则往两个题库加同一道题会互相覆盖，第二个题库看不到它
        val a = QuestionGrader.stableId("课", "题", listOf("A", "B"), bankId = "bank1")
        val b = QuestionGrader.stableId("课", "题", listOf("A", "B"), bankId = "bank2")
        assertTrue(a != b)
    }

    @Test
    fun `同题库同内容 id 稳定`() {
        val a = QuestionGrader.stableId("课", "题", listOf("A", "B"), bankId = "bank1")
        val b = QuestionGrader.stableId("课", "题", listOf("A", "B"), bankId = "bank1")
        assertEquals(a, b)
    }

    @Test
    fun `不传题库时保持旧行为`() {
        // 兼容老调用方，默认参数为空串
        val a = QuestionGrader.stableId("课", "题", listOf("A", "B"))
        val b = QuestionGrader.stableId("课", "题", listOf("A", "B"), bankId = "")
        assertEquals(a, b)
    }

    // ---------------------------------------------------------- 题目有效性

    @Test
    fun `题干为空不可入库`() {
        val q = Question(stem = "", options = listOf("A", "B"), answer = listOf(0))
        assertFalse(q.isValidForBank())
    }

    @Test
    fun `选项不足两个不可入库`() {
        val q = Question(stem = "题", options = listOf("A"), answer = listOf(0))
        assertFalse(q.isValidForBank())
    }

    @Test
    fun `没有答案也能入库`() {
        // 很多资料只有题目没答案：必须保留，让用户稍后补充
        val q = Question(stem = "题", options = listOf("A", "B"), answer = emptyList())
        assertTrue(q.isValidForBank())
        assertFalse(q.hasAnswer)
    }

    @Test
    fun `有答案时hasAnswer为真`() {
        val q = Question(stem = "题", options = listOf("A", "B"), answer = listOf(0))
        assertTrue(q.hasAnswer)
    }

    @Test
    fun `答案下标越界不可入库`() {
        val q = Question(stem = "题", options = listOf("A", "B"), answer = listOf(5))
        assertFalse(q.isValidForBank())
    }

    @Test
    fun `正常单选可入库`() {
        val q = Question(stem = "题", options = listOf("A", "B", "C"), answer = listOf(1))
        assertTrue(q.isValidForBank())
    }

    @Test
    fun `判断题用固定选项判定`() {
        val q = Question(
            stem = "题",
            type = QuestionType.JUDGE,
            options = emptyList(),
            answer = listOf(0),
        )
        assertEquals(listOf("正确", "错误"), q.effectiveOptions())
        assertTrue(q.isValidForBank())
    }

    @Test
    fun `判断题答案越界不可入库`() {
        val q = Question(
            stem = "题",
            type = QuestionType.JUDGE,
            answer = listOf(2),
        )
        assertFalse(q.isValidForBank())
    }
}
