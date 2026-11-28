package com.fengkao.timetable.ui.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.Hairline
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.TimetableTheme
import com.fengkao.timetable.ui.theme.appBackground
import com.fengkao.timetable.widget.Widget2x2Provider
import com.fengkao.timetable.widget.Widget4x2Provider
import com.fengkao.timetable.widget.WidgetData
import com.fengkao.timetable.widget.WidgetRenderer
import com.fengkao.timetable.widget.WidgetWeather
import com.fengkao.timetable.widget.countdown.CountdownWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 桌面组件页（Compose）。
 *
 * 两件事：
 * 1. 预览：用与桌面完全相同的渲染管线（WidgetRenderer）把 RemoteViews 画成
 *    位图，所见即桌面所得；
 * 2. 添加：requestPinAppWidget 在不少国产 ROM 上被裁掉或静默失败，
 *    所以先检测支持性，失败时明确告知手动路径，避免"点了没反应"。
 */
class WidgetGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TimetableTheme { WidgetGalleryScreen(onBack = { finish() }) }
        }
    }
}

@Composable
private fun WidgetGalleryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var small by remember { mutableStateOf<Bitmap?>(null) }
    var medium by remember { mutableStateOf<Bitmap?>(null) }
    var countdown by remember { mutableStateOf<Bitmap?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    // 失败且可能是厂商私有权限导致时，给一个「去设置」入口
    var offerSettings by remember { mutableStateOf(false) }
    // 桌面是否支持 requestPinAppWidget（部分国产 ROM 直接不支持）
    val pinSupported = remember {
        val mgr = context.getSystemService(AppWidgetManager::class.java)
        mgr != null && (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || mgr.isRequestPinAppWidgetSupported)
    }

    LaunchedEffect(Unit) {
        val app = context.applicationContext
        val triple = withContext(Dispatchers.IO) {
            val weather = runCatching { WidgetWeather.cached(app) }.getOrNull()
            val snap = runCatching { WidgetData.load(app) }.getOrNull()
            val s = snap?.let { renderToBitmap(context, it, weather, medium = false, w = 340, h = 340) }
            val m = snap?.let { renderToBitmap(context, it, weather, medium = true, w = 680, h = 340) }
            // 倒数日组件用的是真实数据；没有数据时渲染器自己会画空状态
            val items = runCatching {
                com.fengkao.timetable.data.local.CountdownStore(app).allBlocking()
            }.getOrDefault(emptyList())
            val c = runCatching {
                val rv = com.fengkao.timetable.widget.countdown.CountdownWidgetRenderer
                    .render(context, items, java.time.LocalDate.now(), 170)
                rvToBitmap(context, rv, 340, 340)
            }.getOrNull()
            Triple(s, m, c)
        }
        small = triple.first
        medium = triple.second
        countdown = triple.third
    }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding(),
        ) {
            Spacer(Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(38.dp).clip(CircleShape)
                        .liquidPress(pressedScale = 0.9f) { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack, "返回",
                        tint = InkDark, modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text("桌面组件", color = InkDark, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "把「下一节课」放到桌面，不打开 App 也能看到课表与倒计时",
                color = InkGray, fontSize = 13.sp, lineHeight = 19.sp,
            )

            Spacer(Modifier.height(14.dp))

            // 桌面是否支持一键添加：先把结论摆在最上面，
            // 避免用户点完按钮却看不到任何变化（提示原本在页面最底部，屏幕外）。
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(if (pinSupported) BrandGreenSoft else Color(0x22E8890C))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (pinSupported) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                    null,
                    tint = if (pinSupported) BrandGreen else Color(0xFFB26A00),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    if (pinSupported) {
                        "你的桌面支持一键添加，点下面按钮即可"
                    } else {
                        "你的桌面不支持一键添加，请按页面下方「手动添加」三步操作"
                    },
                    color = if (pinSupported) InkDark else Color(0xFFB26A00),
                    fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.weight(1f),
                )
            }

            message?.let { msg ->
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isError) Color(0x33C0392B)
                            else if (IsDark) Color(0x330B7A6B) else Color(0xFFE6F2EF)
                        )
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Icon(
                        if (isError) Icons.Outlined.Info else Icons.Outlined.CheckCircle,
                        null,
                        tint = if (isError) Color(0xFFD64541) else BrandGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        msg,
                        color = if (isError) Color(0xFFD64541) else InkDark,
                        fontSize = 12.5.sp, lineHeight = 18.sp,
                        modifier = Modifier.weight(1f),
                    )
                    if (offerSettings) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color(0xFFD64541))
                                .liquidPress(pressedScale = 0.96f) {
                                    com.fengkao.timetable.data.permission.AppPermissions
                                        .openWidgetPermissionSettings(context)
                                }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                        ) {
                            Text(
                                "去设置",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }


            Spacer(Modifier.height(20.dp))

            Spacer(Modifier.height(16.dp))

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(CardWhite).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Widgets, null, tint = BrandGreen, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("手动添加", color = InkDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "很多手机（小米/华为/OPPO/vivo 等）不支持一键添加，用这个方式一定能加上：",
                    color = InkMid, fontSize = 12.5.sp, lineHeight = 19.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StepRow("1", "长按桌面空白处")
                    StepRow("2", "选择「小组件 / 插件 / 窗口小工具」")
                    StepRow("3", "找到「茂健校园」，拖动「下一节课」到桌面")
                }
            }


            WidgetCard(
                title = "下一节课",
                subtitle = "一眼看到下一节课、倒计时和教室",
                sizeLabel = "2 × 2",
                bitmap = small,
                previewAspect = 1f,
                narrow = true,
                onAdd = {
                    val r = pin(context, Widget2x2Provider::class.java)
                    isError = !r.ok
                    message = r.message
                    offerSettings = r.offerSettings
                    // 立即弹一个 Toast：页面较长，只靠页面内提示容易以为没反应
                    android.widget.Toast.makeText(
                        context,
                        if (r.ok) "已发送添加请求，请看桌面" else r.message,
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                },
            )

            Spacer(Modifier.height(16.dp))

            WidgetCard(
                title = "下一节课 · 今日概览",
                subtitle = "下一节课倒计时，附今日课程时间轴",
                sizeLabel = "4 × 2",
                bitmap = medium,
                previewAspect = 2f,
                narrow = false,
                onAdd = {
                    val r = pin(context, Widget4x2Provider::class.java)
                    isError = !r.ok
                    message = r.message
                    offerSettings = r.offerSettings
                    // 立即弹一个 Toast：页面较长，只靠页面内提示容易以为没反应
                    android.widget.Toast.makeText(
                        context,
                        if (r.ok) "已发送添加请求，请看桌面" else r.message,
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                },
            )

            Spacer(Modifier.height(16.dp))

            // ---- 倒数日（2×2）----
            WidgetCard(
                title = "倒数日",
                subtitle = "显示最近一个倒数日期的剩余天数",
                sizeLabel = "2 × 2",
                bitmap = countdown,
                previewAspect = 1f,
                narrow = true,
                onAdd = {
                    val r = pin(context, CountdownWidgetProvider::class.java)
                    isError = !r.ok
                    message = r.message
                    offerSettings = r.offerSettings
                    // 立即弹一个 Toast：页面较长，只靠页面内提示容易以为没反应
                    android.widget.Toast.makeText(
                        context,
                        if (r.ok) "已发送添加请求，请看桌面" else r.message,
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                },
            )

            Spacer(Modifier.height(20.dp))

            // ---- 跳系统设置（常驻入口，不依赖上一次添加是否失败）----
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(CardWhite).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Settings, null, tint = BrandGreen, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("去系统设置开启权限", color = InkDark, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    "一键添加被拦截，通常是系统里的「桌面快捷方式」权限没打开。\n" +
                        "这个开关没有系统弹窗可申请，只能手动开——点下面按钮直接跳过去。",
                    color = InkMid, fontSize = 12.5.sp, lineHeight = 19.sp,
                )
                SettingsJumpButton("打开应用权限设置（推荐）") {
                    val ok = com.fengkao.timetable.data.permission.AppPermissions
                        .openWidgetPermissionSettings(context)
                    android.widget.Toast.makeText(
                        context,
                        if (ok) "已打开设置，请找到「桌面快捷方式」并允许"
                        else "这台手机没有可跳转的权限页，请手动进 设置 → 应用 → 茂健校园 → 权限",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
                SettingsJumpButton("打开应用详情页", secondary = true) {
                    com.fengkao.timetable.data.permission.AppPermissions.openAppSettings(context)
                    android.widget.Toast.makeText(
                        context,
                        "请点「权限」→ 找到「桌面快捷方式」并允许",
                        android.widget.Toast.LENGTH_LONG,
                    ).show()
                }
                Text(
                    "小米/HyperOS：设置 → 应用设置 → 应用管理 → 茂健校园 → 权限管理 → 桌面快捷方式\n" +
                        "其它品牌：设置 → 应用 → 茂健校园 → 权限，找「桌面快捷方式 / 创建桌面快捷方式」",
                    color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
                )
            }

            Spacer(Modifier.height(26.dp))
        }
    }
}

@Composable
private fun StepRow(index: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(19.dp).clip(CircleShape).background(BrandGreenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(index, color = BrandGreen, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(8.dp))
        Text(text, color = InkMid, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun WidgetCard(
    title: String,
    subtitle: String,
    sizeLabel: String,
    bitmap: Bitmap?,
    previewAspect: Float,
    narrow: Boolean,
    onAdd: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(CardWhite).padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(3.dp))
                Text(subtitle, color = InkGray, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier.clip(RoundedCornerShape(8.dp))
                    .background(BrandGreenSoft)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(sizeLabel, color = BrandGreen, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(Modifier.height(13.dp))

        Box(
            Modifier
                .then(if (narrow) Modifier.fillMaxWidth(0.52f) else Modifier.fillMaxWidth())
                .aspectRatio(previewAspect)
                .clip(RoundedCornerShape(14.dp))
                .background(if (IsDark) Color(0xFF131317) else Color(0xFFEFF1F4)),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "$title 预览",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text("预览加载中…", color = InkGray, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }

        Spacer(Modifier.height(13.dp))

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(13.dp))
                .background(Brush.horizontalGradient(listOf(BrandGreen, Color(0xFF0A6C5E))))
                .liquidPress(pressedScale = 0.97f, onClick = onAdd)
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text("添加到桌面", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 用与桌面一致的渲染管线把 RemoteViews 画成位图。 */
private fun renderToBitmap(
    context: Context,
    snap: com.fengkao.timetable.widget.WidgetSnapshot,
    weather: com.fengkao.timetable.widget.WidgetWeather.Info?,
    medium: Boolean,
    w: Int,
    h: Int,
): Bitmap? = runCatching {
    val rv = WidgetRenderer.render(context, medium = medium, snap = snap, weather = weather, widthDp = w / 2)
    rvToBitmap(context, rv, w, h)
}.getOrNull()

/** 把任意 RemoteViews 画成位图（倒数日组件复用它做预览）。 */
private fun rvToBitmap(context: Context, rv: RemoteViews, w: Int, h: Int): Bitmap? = runCatching {
    val parent = FrameLayout(context)
    val view: View = rv.apply(context, parent)
    view.measure(
        View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
    )
    view.layout(0, 0, w, h)
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    view.draw(Canvas(bmp))
    bmp
}.getOrNull()

/** 一键添加的结果 */
private data class PinResult(
    val ok: Boolean,
    val message: String,
    /** true 表示失败原因可能是厂商私有开关没开，值得给一个「去设置」入口 */
    val offerSettings: Boolean = false,
)

/**
 * 尝试一键添加。
 *
 * 注意 `requestPinAppWidget` 在部分国产 ROM 上会因为「桌面快捷方式」这类
 * 厂商私有开关没开而**静默返回 false**，用户只看到"没反应"。
 * 这种情况用 [PinResult.offerSettings] 标记，由界面给一个跳设置的入口。
 */
private fun pin(context: Context, cls: Class<*>): PinResult {
    val mgr = context.getSystemService(AppWidgetManager::class.java)
        ?: return PinResult(false, "系统不支持桌面组件")

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !mgr.isRequestPinAppWidgetSupported) {
        return PinResult(
            false,
            "你的桌面不支持一键添加。可以按下方步骤手动添加；" +
                "若怀疑是权限问题，也可点右侧按钮去系统设置检查",
            offerSettings = true,
        )
    }

    val xiaomi = com.fengkao.timetable.data.permission.AppPermissions.isXiaomiLike()
    return try {
        val ok = mgr.requestPinAppWidget(ComponentName(context, cls), null, null)
        if (ok) {
            PinResult(true, "已发送添加请求，请在桌面弹出的确认框点「添加」")
        } else {
            PinResult(
                false,
                if (xiaomi) {
                    "添加被系统拦截。小米/HyperOS 需要先开启「桌面快捷方式」权限，" +
                        "点右侧按钮去设置里打开后再试"
                } else {
                    "系统没有接受添加请求。可能是「创建桌面快捷方式」权限未开启，" +
                        "点右侧按钮去设置里检查"
                },
                offerSettings = true,
            )
        }
    } catch (e: Exception) {
        PinResult(
            false,
            "添加失败（${e.javaClass.simpleName}）。可去系统设置检查「桌面快捷方式」权限",
            offerSettings = true,
        )
    }
}

/** 设置跳转按钮：主按钮用品牌色实心，次按钮用浅色描边 */
@Composable
private fun SettingsJumpButton(
    text: String,
    secondary: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (secondary) BrandGreenSoft else BrandGreen)
            .liquidPress(pressedScale = 0.98f, onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (secondary) BrandGreen else Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
