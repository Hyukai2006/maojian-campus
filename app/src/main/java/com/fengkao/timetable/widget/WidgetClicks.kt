package com.fengkao.timetable.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.fengkao.timetable.MainActivity

/** Widget 点击链路：根区域打开 App；课程区打开课程详情（deep link extras） */
object WidgetClicks {

    const val ACTION_OPEN_COURSE = "com.fengkao.timetable.widget.OPEN_COURSE"
    const val EXTRA_COURSE_KEY = "com.fengkao.timetable.widget.EXTRA_COURSE_KEY"

    /** 倒数日组件点击：打开 App 并直接进「倒数日期」管理页 */
    const val ACTION_OPEN_COUNTDOWN = "com.fengkao.timetable.widget.OPEN_COUNTDOWN"

    private const val RC_OPEN_APP = 1001
    private const val RC_OPEN_COUNTDOWN = 1002
    private const val RC_OPEN_COURSE_BASE = 2000

    private val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

    /** 打开课程表 App（默认即定位当前日期） */
    fun openApp(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            RC_OPEN_APP,
            Intent(context, MainActivity::class.java)
                .setAction(Intent.ACTION_MAIN)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            FLAGS,
        )

    /** 打开指定课程详情 */
    fun openCourse(context: Context, courseKey: String): PendingIntent =
        PendingIntent.getActivity(
            context,
            RC_OPEN_COURSE_BASE + (courseKey.hashCode().and(0x7FFFFFFF) % 100000),
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_COURSE)
                .putExtra(EXTRA_COURSE_KEY, courseKey)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            FLAGS,
        )

    /** 打开倒数日期管理页 */
    fun openCountdown(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            RC_OPEN_COUNTDOWN,
            Intent(context, MainActivity::class.java)
                .setAction(ACTION_OPEN_COUNTDOWN)
                // CLEAR_TOP + SINGLE_TOP：App 已在后台时复用已有实例走 onNewIntent，
                // 只加 NEW_TASK 在部分 ROM 上会新开一个任务，看起来像"跳回桌面"
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                        or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        or Intent.FLAG_ACTIVITY_SINGLE_TOP
                ),
            FLAGS,
        )
}
