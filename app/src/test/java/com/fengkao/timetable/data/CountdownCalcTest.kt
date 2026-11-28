package com.fengkao.timetable.data

import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.data.model.CountdownDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/**
 * 倒数日纯函数测试。
 *
 * 全部显式传入 today，不依赖系统时间，所以任何机器上结果都一样。
 */
class CountdownCalcTest {

    private val today = LocalDate.of(2026, 11, 29)

    // ---------------------------------------------------------- 基本天数

    @Test
    fun `今天为 0 天`() {
        assertEquals(0L, CountdownCalc.daysUntil(today, today))
    }

    @Test
    fun `明天为 1 天`() {
        assertEquals(1L, CountdownCalc.daysUntil(today.plusDays(1), today))
    }

    @Test
    fun `昨天为 -1 天`() {
        assertEquals(-1L, CountdownCalc.daysUntil(today.minusDays(1), today))
    }

    @Test
    fun `未来 30 天`() {
        assertEquals(30L, CountdownCalc.daysUntil(today.plusDays(30), today))
    }

    // ---------------------------------------------------------- 跨月

    @Test
    fun `跨月 十一月末到十二月初`() {
        val t = LocalDate.of(2026, 11, 29)
        val target = LocalDate.of(2026, 12, 2)
        assertEquals(3L, CountdownCalc.daysUntil(target, t))
    }

    @Test
    fun `跨月 一月末到二月初`() {
        val t = LocalDate.of(2026, 1, 30)
        val target = LocalDate.of(2026, 2, 2)
        assertEquals(3L, CountdownCalc.daysUntil(target, t))
    }

    @Test
    fun `跨月 大月三十一天`() {
        // 10 月有 31 天：10-31 → 11-01 应是 1 天，而不是 0
        val t = LocalDate.of(2026, 10, 31)
        assertEquals(1L, CountdownCalc.daysUntil(LocalDate.of(2026, 11, 1), t))
    }

    // ---------------------------------------------------------- 跨年

    @Test
    fun `跨年 十二月三十一到一月一`() {
        val t = LocalDate.of(2026, 12, 31)
        assertEquals(1L, CountdownCalc.daysUntil(LocalDate.of(2027, 1, 1), t))
    }

    @Test
    fun `跨年 十二月到次年三月`() {
        val t = LocalDate.of(2026, 12, 20)
        val target = LocalDate.of(2027, 3, 1)
        // 12 月剩 11 天 + 1 月 31 + 2 月 28（2027 非闰年）= 71
        assertEquals(71L, CountdownCalc.daysUntil(target, t))
    }

    // ---------------------------------------------------------- 闰年

    @Test
    fun `闰年 二月二十八到二月二十九`() {
        // 2024 是闰年，2 月有 29 天
        val t = LocalDate.of(2024, 2, 28)
        assertEquals(1L, CountdownCalc.daysUntil(LocalDate.of(2024, 2, 29), t))
    }

    @Test
    fun `闰年 二月二十九到三月一`() {
        val t = LocalDate.of(2024, 2, 29)
        assertEquals(1L, CountdownCalc.daysUntil(LocalDate.of(2024, 3, 1), t))
    }

    @Test
    fun `闰年 二月二十八到三月一为两天`() {
        val t = LocalDate.of(2024, 2, 28)
        assertEquals(2L, CountdownCalc.daysUntil(LocalDate.of(2024, 3, 1), t))
    }

    @Test
    fun `平年 二月二十八到三月一为一天`() {
        // 2023 不是闰年，2 月只有 28 天
        val t = LocalDate.of(2023, 2, 28)
        assertEquals(1L, CountdownCalc.daysUntil(LocalDate.of(2023, 3, 1), t))
    }

    @Test
    fun `整年 闰年三百六十六天`() {
        val t = LocalDate.of(2024, 1, 1)
        assertEquals(366L, CountdownCalc.daysUntil(LocalDate.of(2025, 1, 1), t))
    }

    @Test
    fun `整年 平年三百六十五天`() {
        val t = LocalDate.of(2023, 1, 1)
        assertEquals(365L, CountdownCalc.daysUntil(LocalDate.of(2024, 1, 1), t))
    }

    // ---------------------------------------------------------- 文案

    @Test
    fun `文案 今天明天与过期`() {
        assertEquals("今天", CountdownCalc.label(0))
        assertEquals("明天", CountdownCalc.label(1))
        assertEquals("还有 30 天", CountdownCalc.label(30))
        assertEquals("已过去 1 天", CountdownCalc.label(-1))
        assertEquals("已过去 100 天", CountdownCalc.label(-100))
    }

    @Test
    fun `组件大数字与单位`() {
        assertEquals("今天", CountdownCalc.bigNumber(0))
        assertEquals("", CountdownCalc.unit(0))
        assertEquals("30", CountdownCalc.bigNumber(30))
        assertEquals("天后", CountdownCalc.unit(30))
        assertEquals("3", CountdownCalc.bigNumber(-3))
        assertEquals("天前", CountdownCalc.unit(-3))
    }

    // ---------------------------------------------------------- 排序

    @Test
    fun `排序 未来在前未设置居中过期最后`() {
        val items = listOf(
            mk("过期很久", today.minusDays(100)),
            mk("还有5天", today.plusDays(5)),
            mk("未设置", null),
            mk("还有1天", today.plusDays(1)),
            mk("已过去1天", today.minusDays(1)),
        )
        val sorted = CountdownCalc.sortForList(items, today).map { it.title }
        assertEquals(
            listOf("还有1天", "还有5天", "未设置", "已过去1天", "过期很久"),
            sorted,
        )
    }

    @Test
    fun `排序 今天的排在未来项最前`() {
        val items = listOf(
            mk("明天", today.plusDays(1)),
            mk("今天", today),
        )
        assertEquals(
            listOf("今天", "明天"),
            CountdownCalc.sortForList(items, today).map { it.title },
        )
    }

    // ---------------------------------------------------------- 组件选取

    @Test
    fun `组件取最近未过期项`() {
        val items = listOf(
            mk("远", today.plusDays(100)),
            mk("近", today.plusDays(3)),
            mk("已过期", today.minusDays(1)),
        )
        assertEquals("近", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件跳过过期项`() {
        val items = listOf(
            mk("已过期", today.minusDays(5)),
            mk("未来", today.plusDays(10)),
        )
        assertEquals("未来", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件全部过期时返回空`() {
        val items = listOf(
            mk("过期一", today.minusDays(1)),
            mk("过期二", today.minusDays(9)),
        )
        assertNull(CountdownCalc.pickForWidget(items, today))
    }

    @Test
    fun `组件忽略未设置日期项`() {
        val items = listOf(
            mk("未设置", null),
            mk("有日期", today.plusDays(7)),
        )
        assertEquals("有日期", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件忽略关闭显示的项`() {
        val items = listOf(
            mk("关闭显示", today.plusDays(1)).copy(pinToWidget = false),
            mk("开启显示", today.plusDays(50)),
        )
        assertEquals("开启显示", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件置顶项优先于更近的项`() {
        val items = listOf(
            mk("很近", today.plusDays(1)),
            mk("置顶", today.plusDays(60)).copy(pinned = true),
        )
        assertEquals("置顶", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件多个置顶时取最近的`() {
        val items = listOf(
            mk("置顶远", today.plusDays(90)).copy(pinned = true),
            mk("置顶近", today.plusDays(8)).copy(pinned = true),
        )
        assertEquals("置顶近", CountdownCalc.pickForWidget(items, today)?.title)
    }

    @Test
    fun `组件今天的项优先显示`() {
        val items = listOf(
            mk("明天", today.plusDays(1)),
            mk("今天", today),
        )
        assertEquals("今天", CountdownCalc.pickForWidget(items, today)?.title)
    }

    // ---------------------------------------------------------- 预置数据

    @Test
    fun `预置项日期为空不会一装就过期`() {
        val presets = CountdownCalc.presets(now = 1L)
        assertEquals(3, presets.size)
        assertEquals(listOf("英语四六级考试", "期末考试周", "开学日"), presets.map { it.title })
        // 关键：预置项不能带日期
        presets.forEach { assertNull(it.date) }
        presets.forEach { assertEquals(false, it.hasDate) }
    }

    @Test
    fun `预置项不会出现在组件上`() {
        val presets = CountdownCalc.presets(now = 1L)
        assertNull(CountdownCalc.pickForWidget(presets, today))
    }

    // ---------------------------------------------------------- 辅助

    private fun mk(title: String, date: LocalDate?): CountdownDate =
        CountdownDate(
            id = title,
            title = title,
            dateEpochDay = date?.toEpochDay() ?: 0L,
        )
}
