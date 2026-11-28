package com.fengkao.timetable.data

import com.fengkao.timetable.data.local.QuestionImporter
import com.fengkao.timetable.data.model.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 统一文本解析器测试（纯函数，不依赖 Android）。
 *
 * 重点覆盖「没有答案也要保留」这条：很多资料只给题目不给答案。
 */
class QuestionImporterTest {

    @Test
    fun `标准四选一能完整解析`() {
        val text = """
            1. 正常成人心率范围
            A. 40-60 次/分
            B. 60-100 次/分
            C. 100-120 次/分
            D. 120-140 次/分
            答案：B
            解析：正常成人静息心率 60-100 次/分
        """.trimIndent()

        val p = QuestionImporter.parseText(text, "基础护理学")
        assertEquals(1, p.questions.size)
        val q = p.questions.single()
        assertEquals("基础护理学", q.course)
        assertEquals(QuestionType.SINGLE, q.type)
        assertEquals(4, q.options.size)
        assertEquals(listOf(1), q.answer)
        assertTrue(q.explanation.contains("60-100"))
        assertTrue(q.hasAnswer)
    }

    @Test
    fun `多选答案用连续字母`() {
        val text = """
            1. 下列属于生命体征的有
            A. 体温
            B. 脉搏
            C. 血压
            D. 身高
            答案：ABC
        """.trimIndent()
        val q = QuestionImporter.parseText(text).questions.single()
        assertEquals(QuestionType.MULTIPLE, q.type)
        assertEquals(listOf(0, 1, 2), q.answer)
    }

    @Test
    fun `判断题用对错`() {
        val text = """
            1. 正常成人呼吸频率为 16-20 次/分
            答案：对
            解析：成人静息呼吸 16-20 次/分
        """.trimIndent()
        val q = QuestionImporter.parseText(text).questions.single()
        assertEquals(QuestionType.JUDGE, q.type)
        assertEquals(listOf(0), q.answer)
        assertEquals(listOf("正确", "错误"), q.effectiveOptions())
    }

    @Test
    fun `判断题答错选项`() {
        val text = """
            1. 血压单位是毫米汞柱
            答案：错
        """.trimIndent()
        val q = QuestionImporter.parseText(text).questions.single()
        assertEquals(QuestionType.JUDGE, q.type)
        assertEquals(listOf(1), q.answer)
    }

    // ---------------------------------------------------------- 关键：没有答案

    @Test
    fun `没有答案的题也会保留`() {
        val text = """
            1. 正常成人心率范围
            A. 40-60 次/分
            B. 60-100 次/分
            C. 100-120 次/分
            D. 120-140 次/分
            2. 正常成人体温范围
            A. 36-37 度
            B. 38-39 度
        """.trimIndent()

        val p = QuestionImporter.parseText(text)
        assertEquals(2, p.questions.size)
        p.questions.forEach {
            assertFalse(it.hasAnswer)
            assertTrue(it.isValidForBank())
        }
        // 应当有「已保留，可在预览页补充」的提示
        assertTrue(p.warnings.any { it.contains("没有识别到答案") && it.contains("已保留") })
    }

    @Test
    fun `只有一道没答案的题也能解析出来`() {
        val text = """
            1. 正常呼吸频率是多少
            A. 10-12 次/分
            B. 16-20 次/分
        """.trimIndent()
        val p = QuestionImporter.parseText(text)
        assertEquals(1, p.questions.size)
        assertFalse(p.questions.single().hasAnswer)
    }

    // ---------------------------------------------------------- 跳过与提示

    @Test
    fun `题干为空但只有选项时仍成题并告警`() {
        val text = """
            1.
            A. 甲
            B. 乙
            答案：A
        """.trimIndent()
        val p = QuestionImporter.parseText(text)
        // 题干空但有选项、有答案 → 会告警并因题干空被跳过
        assertTrue(p.questions.isEmpty())
        assertTrue(p.warnings.any { it.contains("没有题干") })
    }

    @Test
    fun `选项不足两个会被跳过`() {
        val text = """
            1. 只有两个选项的题
            A. 甲
            答案：A
        """.trimIndent()
        val p = QuestionImporter.parseText(text)
        assertTrue(p.questions.isEmpty())
        assertTrue(p.warnings.any { it.contains("选项不足") })
    }

    @Test
    fun `题号前的杂乱行进入未解析列表`() {
        val text = """
            这是资料标题
            作者某某
            1. 正常心率
            A. 60-100
            B. 100-120
            答案：A
        """.trimIndent()
        val p = QuestionImporter.parseText(text)
        assertEquals(1, p.questions.size)
        assertEquals(2, p.unparsedLines.size)
    }

    @Test
    fun `多题连续解析`() {
        val text = """
            1. 第一题
            A. 甲
            B. 乙
            答案：A
            2. 第二题
            A. 甲
            B. 乙
            答案：B
            3. 第三题
            A. 甲
            B. 乙
        """.trimIndent()
        val p = QuestionImporter.parseText(text, "内科护理学")
        assertEquals(3, p.questions.size)
        assertEquals(listOf(0), p.questions[0].answer)
        assertEquals(listOf(1), p.questions[1].answer)
        assertFalse(p.questions[2].hasAnswer)
        p.questions.forEach { assertEquals("内科护理学", it.course) }
    }

    // ---------------------------------------------------------- 去重

    @Test
    fun `相同内容重复导入判定为重复`() {
        val text = """
            1. 正常心率
            A. 60-100
            B. 100-120
            答案：A
        """.trimIndent()
        val first = QuestionImporter.parseText(text)
        val dup = QuestionImporter.buildPreview(first.questions, first)
        assertTrue(dup.questions.isEmpty())
        assertEquals(1, dup.duplicates)
    }

    @Test
    fun `同题不同答案判定为冲突`() {
        val a = QuestionImporter.parseText(
            "1. 正常心率\nA. 60-100\nB. 100-120\n答案：A"
        ).questions
        val b = QuestionImporter.parseText(
            "1. 正常心率\nA. 60-100\nB. 100-120\n答案：B"
        ).questions
        val p = QuestionImporter.buildPreview(a, QuestionImporter.Preview(questions = b))
        assertEquals(1, p.conflicts.size)
        assertTrue(p.questions.isEmpty())
    }

    @Test
    fun `没有答案的题重复导入也去重`() {
        val text = "1. 正常心率\nA. 60-100\nB. 100-120"
        val first = QuestionImporter.parseText(text)
        val dup = QuestionImporter.buildPreview(first.questions, first)
        assertTrue(dup.questions.isEmpty())
        assertEquals(1, dup.duplicates)
    }
}
