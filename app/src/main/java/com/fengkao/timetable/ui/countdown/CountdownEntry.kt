package com.fengkao.timetable.ui.countdown

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 「我的 → 学习工具」里的倒数日期入口卡片。
 *
 * 卡片右侧直接显示最近一个未过期项的天数，让用户不用点进去就知道还剩几天。
 */
@Composable
fun CountdownEntry(
    viewModel: CountdownViewModel,
    onClick: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 与桌面组件同一条选取规则，避免「入口和桌面显示的不是同一件事」
    val nearest = CountdownCalc.pickForWidget(state.items, state.today)
    val days = nearest?.date?.let { CountdownCalc.daysUntil(it, state.today) }

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            .liquidPress(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(BrandGreenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.EventNote, null, tint = BrandGreen, modifier = Modifier.size(19.dp))
        }

        Spacer(Modifier.width(13.dp))

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("倒数日期", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                when {
                    nearest != null && days != null ->
                        "${nearest.title} · ${CountdownCalc.label(days)}"
                    state.items.isEmpty() -> "记录考试、假期等重要日子"
                    else -> "点击添加或管理倒数日"
                },
                color = InkMid, fontSize = 12.sp, maxLines = 1,
            )
        }

        if (days != null) {
            Text(
                CountdownCalc.bigNumber(days),
                color = BrandGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.width(3.dp))
            Text(CountdownCalc.unit(days), color = InkGray, fontSize = 10.5.sp)
            Spacer(Modifier.width(6.dp))
        }

        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
            tint = InkGray, modifier = Modifier.size(20.dp),
        )
    }
    Spacer(Modifier.height(0.dp))
}
