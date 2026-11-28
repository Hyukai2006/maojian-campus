package com.fengkao.timetable.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.fengkao.timetable.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 「桌面组件」页：从「我的」进入。
 *
 * 解决两件事：
 * 1. 很多人不知道要去桌面长按找组件 —— 这里直接给按钮，点一下桌面就弹确认框；
 * 2. 先看见组件长什么样，再决定加不加（预览用的是与桌面完全相同的渲染管线）。
 */
class WidgetGalleryActivity : ComponentActivity() {

    private var slot2x2: LinearLayout? = null
    private var slot4x2: LinearLayout? = null
    private var width4x2Dp = 340

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val root = ScrollView(this).apply {
            setBackgroundColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.window_background))
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(dp(18), bars.top + dp(14), dp(18), bars.bottom + dp(24))
            insets
        }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(column)
        setContentView(root)

        // 标题
        column.addView(TextView(this).apply {
            text = "桌面组件"
            textSize = 24f
            setTextColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.ink_dark))
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        column.addView(TextView(this).apply {
            text = "把「下一节课」放到桌面，不用打开 App 也能看到课表和倒计时。"
            textSize = 13.5f
            setTextColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.ink_gray))
            setPadding(0, dp(6), 0, dp(20))
        })

        // ---- 2×2 ----
        column.addView(sectionTitle("下一节课 · 2×2"))
        column.addView(description("一眼看到下一节课、倒计时和教室"))
        slot2x2 = LinearLayout(this).apply { id = View.generateViewId() }
        column.addView(slot2x2, LinearLayout.LayoutParams(dp(168), dp(168)).apply {
            gravity = Gravity.START
        })
        column.addView(addButton("添加到桌面", Widget2x2Provider::class.java), topMargin(14))
        column.addView(space(28))

        // ---- 4×2 ----
        column.addView(sectionTitle("下一节课 · 今日概览 4×2"))
        column.addView(description("下一节课倒计时，附今日课程时间轴"))
        width4x2Dp = (resources.displayMetrics.widthPixels / resources.displayMetrics.density).toInt() - 36
        slot4x2 = LinearLayout(this).apply { id = View.generateViewId() }
        column.addView(slot4x2, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, dp(width4x2Dp / 2)))
        column.addView(addButton("添加到桌面", Widget4x2Provider::class.java), topMargin(14))

        column.addView(space(24))
        column.addView(TextView(this).apply {
            text = "提示：添加后可以长按组件调整大小。若桌面没弹出确认框，" +
                "请检查是否已允许「创建桌面快捷方式」权限，或手动在桌面长按空白处 → 小组件 → 茂健校园。"
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.ink_gray))
            setLineSpacing(dp(4).toFloat(), 1f)
        })

        renderPreviews()
    }

    /** 用与桌面完全一致的渲染管线生成预览。 */
    private fun renderPreviews() {
        val app = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            val snap = runCatching { WidgetData.load(app) }.getOrNull()
            val weather = runCatching { WidgetWeather.cached(app) }.getOrNull()
            if (snap == null) return@launch
            val small = WidgetRenderer.render(this@WidgetGalleryActivity, medium = false, snap, weather, 168)
            val medium = WidgetRenderer.render(this@WidgetGalleryActivity, medium = true, snap, weather, width4x2Dp)
            runOnUiThread {
                slot2x2?.let {
                    it.removeAllViews()
                    it.addView(small.apply(this@WidgetGalleryActivity, it))
                }
                slot4x2?.let {
                    it.removeAllViews()
                    it.addView(medium.apply(this@WidgetGalleryActivity, it))
                }
            }
        }
    }

    private fun addButton(text: String, cls: Class<*>): Button = Button(this).apply {
        this.text = text
        setBackgroundColor(android.graphics.Color.rgb(11, 122, 107))
        setTextColor(android.graphics.Color.WHITE)
        textSize = 14.5f
        setOnClickListener {
            val mgr = getSystemService(AppWidgetManager::class.java)
            val supported = mgr?.isRequestPinAppWidgetSupported == true
            if (!supported) {
                Toast.makeText(
                    this@WidgetGalleryActivity,
                    "当前桌面不支持一键添加，请长按桌面空白处 → 小组件 → 茂建校园",
                    Toast.LENGTH_LONG,
                ).show()
                return@setOnClickListener
            }
            val ok = mgr.requestPinAppWidget(ComponentName(this@WidgetGalleryActivity, cls), null, null)
            if (!ok) {
                Toast.makeText(
                    this@WidgetGalleryActivity,
                    "请长按桌面空白处 → 小组件 → 茂建校园",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun sectionTitle(t: String): TextView = TextView(this).apply {
        text = t
        textSize = 16f
        setTypeface(typeface, android.graphics.Typeface.BOLD)
        setTextColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.ink_dark))
    }

    private fun description(t: String): TextView = TextView(this).apply {
        text = t
        textSize = 12.5f
        setTextColor(ContextCompat.getColor(this@WidgetGalleryActivity, R.color.ink_gray))
        setPadding(0, dp(4), 0, dp(12))
    }

    private fun space(h: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(h))
    }

    private fun topMargin(dpValue: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        ).apply { topMargin = dp(dpValue) }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
