package com.fengkao.timetable.widget.countdown

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.fengkao.timetable.data.local.CountdownStore
import com.fengkao.timetable.widget.WidgetAlarm
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 「倒数日」2×2 小组件。
 *
 * 刷新触发：
 * - 数据增删改：CountdownViewModel 直接调 WidgetUpdater 刷新（不经过这里）
 * - 每天零点：WidgetAlarm.scheduleCountdownDaily() 发的 ACTION_TICK（显式指向本类）
 * - 重启手机 / 改日期 / 改时区：manifest 里的系统广播
 * - 添加到桌面：onEnabled + onUpdate
 */
class CountdownWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        refresh(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: android.os.Bundle,
    ) {
        refresh(context)
    }

    override fun onEnabled(context: Context) {
        refresh(context)
    }

    override fun onDisabled(context: Context) {
        // 桌面上已经没有本组件了，别再定闹钟
        WidgetAlarm.cancelCountdownDaily(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WidgetAlarm.ACTION_TICK,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            -> refresh(context)

            else -> super.onReceive(context, intent)
        }
    }

    /** 读本地 JSON → 渲染 → 推送到所有实例 → 续订明天的闹钟 */
    private fun refresh(context: Context) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val items = runCatching { CountdownStore(app).allBlocking() }.getOrDefault(emptyList())
                val today = LocalDate.now()
                val mgr = AppWidgetManager.getInstance(app) ?: return@launch
                val ids = mgr.getAppWidgetIds(
                    android.content.ComponentName(app, CountdownWidgetProvider::class.java)
                ) ?: return@launch
                for (id in ids) {
                    val opts = mgr.getAppWidgetOptions(id)
                    val minWidth = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
                    val maxWidth = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) ?: 0
                    val minHeight = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
                    val maxHeight = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
                    val width = listOf(minWidth, maxWidth).filter { it > 0 }.maxOrNull() ?: 0
                    val height = listOf(minHeight, maxHeight).filter { it > 0 }.maxOrNull() ?: 0
                    mgr.updateAppWidget(
                        id,
                        CountdownWidgetRenderer.render(app, items, today, width, height),
                    )
                }
                // 每次刷新都续订次日零点，保证闹钟不会被系统清理掉
                WidgetAlarm.scheduleCountdownDaily(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** 桌面上是否还有本组件的实例 */
        fun anyBound(context: Context): Boolean = runCatching {
            val mgr = AppWidgetManager.getInstance(context) ?: return false
            mgr.getAppWidgetIds(
                android.content.ComponentName(context, CountdownWidgetProvider::class.java)
            )?.isNotEmpty() == true
        }.getOrDefault(false)
    }
}
