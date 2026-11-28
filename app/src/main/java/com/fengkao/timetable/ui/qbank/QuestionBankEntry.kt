package com.fengkao.timetable.ui.qbank

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.MenuBook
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
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 首页的「本地题库」入口卡片。
 *
 * 与课程页其它卡片同风格：白底圆角 + 左侧图标 + 右侧箭头。
 * 右侧直接显示题量和错题数，扫一眼就知道题库状态。
 */
@Composable
fun QuestionBankEntry(
    viewModel: QBankViewModel,
    onClick: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val total = state.questions.size
    val wrong = state.wrongQuestions.size

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            .liquidPress(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.MenuBook, null, tint = BrandGreen, modifier = Modifier.size(18.dp))
        }

        Spacer(Modifier.width(11.dp))

        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("本地题库", color = InkDark, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(
                when {
                    total == 0 -> "导入资料，开始刷题"
                    wrong > 0 -> "共 $total 题 · 错题 $wrong"
                    else -> "共 $total 题"
                },
                color = InkMid, fontSize = 11.5.sp, maxLines = 1,
            )
        }

        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
            tint = InkGray, modifier = Modifier.size(19.dp),
        )
    }
}
