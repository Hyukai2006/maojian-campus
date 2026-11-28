package com.fengkao.timetable.widget.countdown

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.fengkao.timetable.R
import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.data.model.CountdownDate
import com.fengkao.timetable.widget.WidgetClicks
import com.fengkao.timetable.widget.WidgetText
import java.time.LocalDate

/**
 * 倒数日小组件的渲染器。
 *
 * 与「下一节课」组件共用一套资源（w_card_bg 白卡、w_badge_green 徽章、
 * w_text / w_text3 文字色），并且都用 [WidgetText] 做宽度测量，
 * 保证两个组件放在同一个桌面观感一致。
 *
 * 空状态（无数据 / 全部过期）显示「添加倒数日」，点击同样跳转管理页。
 */
object CountdownWidgetRenderer {

    fun render(
        context: Context,
        items: List<CountdownDate>,
        today: LocalDate = LocalDate.now(),
        widthDp: Int = 0,
        heightDp: Int = 0,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.countdown_widget_small)

        // 2×2 强制正方形：桌面单元格常是长方形，取宽高较小值做方块并居中
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            com.fengkao.timetable.widget.WidgetSizing.squareSide(widthDp, heightDp)?.let { side ->
                views.setViewLayoutWidth(R.id.countdown_card, side.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(R.id.countdown_card, side.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
            }
        }

        // 与桌面组件同一条选取规则（自动选最近未过期 / 置顶优先）
        val target = CountdownCalc.pickForWidget(items, today)

        // 整卡点击 → 打开倒数日期管理页
        views.setOnClickPendingIntent(R.id.countdown_card, WidgetClicks.openCountdown(context))

        if (target == null) {
            // ---- 空状态 ----
            views.setViewVisibility(R.id.cd_days_row, View.GONE)
            views.setViewVisibility(R.id.cd_title, View.GONE)
            views.setViewVisibility(R.id.cd_date, View.GONE)
            views.setViewVisibility(R.id.cd_pin, View.GONE)
            views.setViewVisibility(R.id.cd_empty, View.VISIBLE)

            // 区分「一条都没加」和「都过期了」，给用户更准确的下一步
            val hasAny = items.any { it.hasDate }
            views.setTextViewText(
                R.id.cd_empty_text,
                if (hasAny) "没有未到期的日子" else "添加倒数日",
            )
            // 徽章保持「倒数日」，配色退回中性绿
            views.setTextViewText(R.id.cd_badge, "倒数日")
            views.setTextColor(R.id.cd_badge, ctxColor(context, R.color.w_green))
            views.setInt(R.id.cd_chip, "setBackgroundResource", R.drawable.w_badge_green)
            return views
        }

        val date = target.date!!
        val days = CountdownCalc.daysUntil(date, today)

        views.setViewVisibility(R.id.cd_empty, View.GONE)
        views.setViewVisibility(R.id.cd_days_row, View.VISIBLE)
        views.setViewVisibility(R.id.cd_title, View.VISIBLE)
        views.setViewVisibility(R.id.cd_date, View.VISIBLE)

        // ---- 徽章 ----
        views.setTextViewText(R.id.cd_badge, "倒数日")
        views.setTextColor(R.id.cd_badge, ctxColor(context, R.color.w_green))
        views.setInt(R.id.cd_chip, "setBackgroundResource", R.drawable.w_badge_green)

        // 置顶角标
        views.setViewVisibility(R.id.cd_pin, if (target.pinned) View.VISIBLE else View.GONE)

        // ---- 大数字 + 单位 ----
        val big = CountdownCalc.bigNumber(days)
        views.setTextViewText(R.id.cd_days, big)
        // 「今天」是两个字，字号降下来才放得进 2×2
        val bigSp = if (days == 0L) 26f else if (big.length >= 3) 30f else 38f
        views.setTextViewTextSize(R.id.cd_days, TypedValue.COMPLEX_UNIT_SP, bigSp)
        views.setTextViewText(R.id.cd_unit, CountdownCalc.unit(days))

        // 过期用灰色，避免"已过去 N 天"抢注意力（正常情况不会走到这里，
        // 因为 pickForWidget 已过滤过期项，保留兜底）
        views.setTextColor(
            R.id.cd_days,
            ctxColor(context, if (days < 0) R.color.w_text3 else R.color.w_green),
        )

        // ---- 标题（按实际宽度省略，避免长标题挤压布局）----
        val contentWidthPx = (
            if (widthDp > 0) (widthDp - 28).toFloat()
            else 160f
        ) * context.resources.displayMetrics.density
        val title = WidgetText.ellipsize(
            context, target.title.ifBlank { "倒数日" },
            sp = 15f, maxPx = contentWidthPx, minChars = 4, bold = true,
        )
        views.setTextViewText(R.id.cd_title, title)

        // ---- 目标日期 ----
        views.setTextViewText(R.id.cd_date, date.toString())

        return views
    }

    private fun ctxColor(context: Context, resId: Int): Int =
        ContextCompat.getColor(context, resId)
}
