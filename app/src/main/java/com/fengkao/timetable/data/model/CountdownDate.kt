package com.fengkao.timetable.data.model

import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 倒数日期（倒数日）。
 *
 * 只存「日期」不存时刻：倒数日按自然日计算，同一天任何时间打开都应该是「今天」，
 * 存时间戳反而会因为时区或夏令时导致 ±1 天的误差。
 *
 * [dateEpochDay] 为 0 表示「日期未设置」——预置项就是这样，
 * 让用户自己填，避免写死年份导致一装就过期。
 */
@Serializable
data class CountdownDate(
    val id: String,
    /** 标题，必填 */
    val title: String = "",
    /** 目标日期（LocalDate.toEpochDay()）；0 = 未设置 */
    val dateEpochDay: Long = 0L,
    /** 备注，可选 */
    val note: String = "",
    /** 颜色标签键，对应 [CountdownColor] */
    val colorKey: String = CountdownColor.GREEN,
    /** 是否显示在桌面小组件 */
    val pinToWidget: Boolean = true,
    /** 置顶：多个项都开启显示时，优先显示置顶项 */
    val pinned: Boolean = false,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
) {
    /** 目标日期；未设置返回 null */
    val date: LocalDate? get() = if (dateEpochDay > 0) LocalDate.ofEpochDay(dateEpochDay) else null

    /** 是否已设置日期 */
    val hasDate: Boolean get() = dateEpochDay > 0
}

/**
 * 倒数日的颜色标签。
 *
 * 取值刻意沿用现有小组件语义色（w_green / w_orange / w_blue …），
 * 这样列表里的颜色与桌面组件保持一致，不用另起一套配色。
 */
object CountdownColor {
    const val GREEN = "green"
    const val ORANGE = "orange"
    const val BLUE = "blue"
    const val PURPLE = "purple"
    const val RED = "red"

    /** 可选的颜色键，顺序即 UI 展示顺序 */
    val keys: List<String> = listOf(GREEN, ORANGE, BLUE, PURPLE, RED)

    /** 给用户看的中文名 */
    fun label(key: String): String = when (key) {
        ORANGE -> "橙色"
        BLUE -> "蓝色"
        PURPLE -> "紫色"
        RED -> "红色"
        else -> "绿色"
    }
}

/**
 * 倒数日计算：**纯函数，不碰 Android、不读时钟**。
 *
 * 时间全部由调用方传入（[today]），这样才能在单元测试里覆盖
 * 跨月、跨年、闰年等边界，而不用改系统时间。
 */
object CountdownCalc {

    /**
     * 距离目标日期的自然日天数。
     *
     * 今天 = 0，明天 = 1，昨天 = -1。
     * 用 [ChronoUnit.DAYS] 而非毫秒相减，避免夏令时把一天算成 23/25 小时。
     */
    fun daysUntil(target: LocalDate, today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, target)

    /** 相对文案：今天 / 明天 / 还有 N 天 / 已过去 N 天 */
    fun label(days: Long): String = when {
        days == 0L -> "今天"
        days == 1L -> "明天"
        days > 0L -> "还有 $days 天"
        else -> "已过去 ${-days} 天"
    }

    /** 组件上用的短文案（数字 + 单位），空状态返回 null */
    fun bigNumber(days: Long): String = when {
        days == 0L -> "今天"
        else -> kotlin.math.abs(days).toString()
    }

    /** 组件上大数字后面的单位 */
    fun unit(days: Long): String = when {
        days == 0L -> ""
        days > 0L -> "天后"
        else -> "天前"
    }

    /**
     * 列表排序：未来项按剩余天数升序（最近的在前）→ 未设置日期项 → 已过期项。
     *
     * 已过期项内部按「过期越近越靠前」排（即剩余天数降序，-1 在 -10 之前），
     * 这样刚过去的比很久以前的更容易被看到和清理。
     */
    fun sortForList(items: List<CountdownDate>, today: LocalDate): List<CountdownDate> {
        fun bucket(d: CountdownDate): Int = when {
            !d.hasDate -> 1          // 未设置日期排在中间
            daysUntil(d.date!!, today) >= 0 -> 0   // 未来（含今天）
            else -> 2                // 已过期
        }
        fun key(d: CountdownDate): Long {
            if (!d.hasDate) return 0L
            val days = daysUntil(d.date!!, today)
            // 未来项升序（最近的在前）；过期项取负后升序 = 原值降序（-1 在 -100 之前）
            return if (days >= 0) days else -days
        }
        return items.sortedWith(
            compareBy<CountdownDate> { bucket(it) }
                .thenBy { key(it) }
                .thenBy { it.title }
        )
    }

    /**
     * 挑出桌面组件要显示的那一项。
     *
     * 规则（按优先级）：
     * 1. 只考虑开启了「显示在桌面」且**已设置日期**的项；
     * 2. 未过期的项里，有置顶则优先置顶，否则取剩余天数最小的；
     * 3. 若没有任何未过期项 → 返回 null（组件显示空状态），
     *    **不让过期项霸占组件**。
     */
    fun pickForWidget(items: List<CountdownDate>, today: LocalDate): CountdownDate? {
        val candidates = items.filter { it.pinToWidget && it.hasDate }
        val upcoming = candidates.filter { daysUntil(it.date!!, today) >= 0 }
        if (upcoming.isEmpty()) return null
        val pinned = upcoming.filter { it.pinned }
        val pool = if (pinned.isNotEmpty()) pinned else upcoming
        return pool.minByOrNull { daysUntil(it.date!!, today) }
    }

    /** 首次安装预置的通用日期（日期留空，由用户填写） */
    fun presets(now: Long = System.currentTimeMillis()): List<CountdownDate> = listOf(
        CountdownDate(
            id = "preset_cet",
            title = "英语四六级考试",
            pinToWidget = true,
            createdAt = now,
            updatedAt = now,
        ),
        CountdownDate(
            id = "preset_final",
            title = "期末考试周",
            pinToWidget = true,
            createdAt = now,
            updatedAt = now,
        ),
        CountdownDate(
            id = "preset_term",
            title = "开学日",
            pinToWidget = true,
            createdAt = now,
            updatedAt = now,
        ),
    )
}
