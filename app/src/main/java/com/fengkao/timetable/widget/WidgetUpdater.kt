package com.fengkao.timetable.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Widget 刷新入口：读数据 → 渲染推送 → 调度下一分钟闹钟 → 天气异步补刷。
 * 任意线程可安全调用 [requestUpdateAll]。
 */
object WidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun requestUpdateAll(context: Context) {
        val app = context.applicationContext
        scope.launch { runCatching { updateAll(app) } }
    }

    suspend fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context) ?: return
        val snap = WidgetData.load(context)
        val weather = WidgetWeather.cached(context)
        pushAll(context, mgr, snap, weather)
        WidgetAlarm.scheduleNext(context, snap)

        // 倒数日组件：与课表组件同一趟刷新，避免重复读盘
        pushCountdown(context, mgr)

        // 天气只在过期时补拉一次；拿到新值后仅重绘角标，不重复计算课表
        if (!WidgetWeather.isFresh(context)) {
            WidgetWeather.refreshAsync(context) { fresh ->
                if (fresh != null) {
                    runCatching {
                        AppWidgetManager.getInstance(context)?.let { pushAll(context, it, snap, fresh) }
                    }
                }
            }
        }
    }

    /**
     * 推送倒数日组件。
     *
     * 没有实例时直接返回，不去读 JSON、也不排闹钟 —— 大多数人没加这个组件，
     * 每次刷新都读盘是浪费。
     */
    private fun pushCountdown(context: Context, mgr: AppWidgetManager) {
        val cls = com.fengkao.timetable.widget.countdown.CountdownWidgetProvider::class.java
        val ids = mgr.getAppWidgetIds(ComponentName(context, cls)) ?: return
        if (ids.isEmpty()) {
            // 组件已被移除：取消每日闹钟，避免无谓唤醒
            runCatching { WidgetAlarm.cancelCountdownDaily(context) }
            return
        }
        val items = runCatching {
            com.fengkao.timetable.data.local.CountdownStore(context).allBlocking()
        }.getOrDefault(emptyList())
        val today = java.time.LocalDate.now()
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
                com.fengkao.timetable.widget.countdown.CountdownWidgetRenderer
                    .render(context, items, today, width, height),
            )
        }
        runCatching { WidgetAlarm.scheduleCountdownDaily(context) }
    }

    private fun pushAll(
        context: Context,
        mgr: AppWidgetManager,
        snap: WidgetSnapshot,
        weather: WidgetWeather.Info?,
    ) {
        for ((cls, defaultMedium) in listOf(
            Widget2x2Provider::class.java to false,
            Widget4x2Provider::class.java to true,
        )) {
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls)) ?: continue
            for (id in ids) {
                val opts = mgr.getAppWidgetOptions(id)
                val minWidth = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
                val maxWidth = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH) ?: 0
                val size = WidgetSizing.resolve(minWidth, maxWidth,
                    opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),
                    opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
                    context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE,
                    defaultMedium)
                mgr.updateAppWidget(id, WidgetRenderer.render(context, size.medium, snap, weather, size.width, size.height))
            }
        }
    }
}
