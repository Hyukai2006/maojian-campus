package com.fengkao.timetable.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.fengkao.timetable.widget.Widget2x2Provider

/**
 * 分钟级刷新调度：
 * - 有同日倒计时/上课中 → 每分钟对齐刷新（倒计时文案随真实时间变化）
 * - 其余状态（明天/假期/无数据）→ 只在次日 00:00:30 翻转状态
 * 精确闹钟权限不可用时自动退化为非精确（桌面 Widget 分钟级足够）。
 */
object WidgetAlarm {

    const val ACTION_TICK = "com.fengkao.timetable.widget.ALARM_TICK"
    private const val RC_TICK = 42
    /** 倒数日每日刷新的闹钟请求码，必须与课表组件区分开 */
    private const val RC_TICK_COUNTDOWN = 43

    fun scheduleNext(context: Context, snap: WidgetSnapshot) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = pendingIntent(context)
        am.cancel(pi)

        // 按状态分档：上课中/临近上课 → 分钟级；当天倒计时中 → 数分钟；
        // 其余静态状态（明天/假期/无数据）→ 30 分钟兜底（覆盖深浅切换、跨天、天气过期）
        val minutes = snap.status.refreshMinutes.coerceIn(1, 30)
        val target = System.currentTimeMillis() + minutes * 60_000L
        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(pendingIntent(context))
    }

    // ------------------------------------------------------------ 倒数日：每天零点

    /**
     * 倒数日组件的每日刷新。
     *
     * 倒数日按自然日变化，只要每天零点后刷一次即可，不需要分钟级。
     * 注意：这里的 PendingIntent 必须**显式指向 CountdownWidgetProvider**——
     * 广播不会自动分发给别的 provider，复用 [pendingIntent] 的话
     * 倒数日组件永远收不到 tick。
     */
    fun scheduleCountdownDaily(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = countdownPendingIntent(context)
        am.cancel(pi)

        // 次日 00:00:05（留 5 秒缓冲，避免刚好卡在 00:00:00 边界上跨天判定不一致）
        val now = java.time.ZonedDateTime.now()
        val next = now.toLocalDate().plusDays(1).atTime(0, 0, 5)
            .atZone(now.zone)
        val target = next.toInstant().toEpochMilli()

        try {
            val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exactAllowed) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi)
        }
    }

    fun cancelCountdownDaily(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        am.cancel(countdownPendingIntent(context))
    }

    private fun countdownPendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            RC_TICK_COUNTDOWN,
            Intent(context, com.fengkao.timetable.widget.countdown.CountdownWidgetProvider::class.java)
                .setAction(ACTION_TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun pendingIntent(context: Context): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            RC_TICK,
            Intent(context, Widget2x2Provider::class.java).setAction(ACTION_TICK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}
