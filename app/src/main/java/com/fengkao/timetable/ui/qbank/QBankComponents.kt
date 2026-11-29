package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.appBackground

/**
 * 题库各页共用的外壳。
 *
 * 刻意对齐「我的」页里的 [com.fengkao.timetable.ui.profile.SettingsPage]：
 * 同样的背景色、标题字号、返回箭头位置、底部 116dp 留白（避开悬浮导航栏）。
 * 之前题库用的是自己一套卡片样式，和 App 其它页面不在一个体系里，
 * 所以看起来「奇形怪状」。
 */
@Composable
internal fun QBankPageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(appBackground()).statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        QBankHeader(title, onBack, actions)
        content()
    }
}

/** 与 QBankPageScaffold 同款头部，但给用 LazyColumn 的页面用（列表自己滚动） */
@Composable
internal fun QBankLazyScaffold(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit = {},
    contentPadding: PaddingValues = PaddingValues(bottom = 116.dp),
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(appBackground()).statusBarsPadding()
            .padding(horizontal = 16.dp).padding(top = 8.dp),
    ) {
        QBankHeader(title, onBack, actions)
        Spacer(Modifier.height(10.dp))
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun QBankHeader(
    title: String,
    onBack: (() -> Unit)?,
    actions: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.padding(end = 2.dp)) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack, "返回",
                    tint = InkDark, modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            title,
            color = InkDark,
            fontSize = if (onBack == null) 28.sp else 22.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.weight(1f))
        actions()
    }
}

/** 分组容器：白底圆角，和设置页的 SettingsSection 视觉一致 */
@Composable
internal fun QBankSection(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column {
        if (title != null) {
            Text(
                title, color = InkGray, fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardWhite),
            content = content,
        )
    }
}

/** 圆角小标签 */
@Composable
internal fun QBankChip(text: String, color: Color = BrandGreen) {
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(color.copy(alpha = 0.12f))
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(text, color = color, fontSize = 10.5.sp, maxLines = 1)
    }
}

/** 主按钮：品牌色实心，全宽 */
@Composable
internal fun QBankPrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(if (enabled) BrandGreen else BrandGreenSoft)
            .liquidPress(enabled = enabled, pressedScale = 0.98f, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) Color.White else InkGray,
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 空状态占位 */
@Composable
internal fun QBankEmpty(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, tint = InkGray, modifier = Modifier.size(42.dp))
        Text(title, color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Text(subtitle, color = InkGray, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
}

/** 列表行：白底、可点、右侧箭头或自定义尾巴 */
@Composable
internal fun QBankRow(
    title: String,
    subtitle: String?,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            .liquidPress(pressedScale = 0.99f, onClick = onClick)
            .heightIn(min = if (subtitle.isNullOrBlank()) 56.dp else 72.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(title, color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle, color = InkGray, fontSize = 12.sp, lineHeight = 17.sp,
                    modifier = Modifier.padding(top = 3.dp), maxLines = 2,
                )
            }
        }
        trailing()
    }
}

/** 图标底座 */
@Composable
internal fun QBankIconBox(icon: ImageVector, tint: Color = BrandGreen) {
    Box(
        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BrandGreenSoft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp))
    }
}

/**
 * 页面依赖的数据没了（题库被删、正在编辑的题被移除）时，自动退回上一页。
 *
 * 必须走 LaunchedEffect：直接在组合过程中调用 pop 会触发
 * 「在组合期间修改状态」，Compose 会报运行时异常。
 */
@Composable
internal fun QBankPopWhenMissing(onPop: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { onPop() }
}
