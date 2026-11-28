package com.fengkao.timetable.ui.countdown

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fengkao.timetable.data.model.CountdownCalc
import com.fengkao.timetable.data.model.CountdownDate
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import com.fengkao.timetable.ui.theme.IsDark
import com.fengkao.timetable.ui.theme.appBackground

/**
 * 倒数日期管理页。
 *
 * 排序由 [CountdownCalc.sortForList] 决定（未来 → 未设置 → 已过期），
 * 页面本身不再排序，保证列表与桌面组件用的是同一套规则。
 */
@Composable
fun CountdownScreen(
    viewModel: CountdownViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 编辑弹窗：null = 关闭；否则为正在编辑的项（新增时 id 已生成、标题为空）
    var editing by remember { mutableStateOf<CountdownDate?>(null) }
    var deleting by remember { mutableStateOf<CountdownDate?>(null) }

    Box(Modifier.fillMaxSize().background(appBackground())) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {

            // ---- 顶栏 ----
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "返回", tint = InkDark, modifier = Modifier.size(24.dp))
                }
                Text("倒数日期", color = InkDark, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {
                    val now = System.currentTimeMillis()
                    editing = CountdownDate(
                        id = viewModel.newId(),
                        title = "",
                        createdAt = now,
                        updatedAt = now,
                    )
                }) {
                    Icon(Icons.Outlined.Add, "新增倒数日", tint = BrandGreen, modifier = Modifier.size(26.dp))
                }
            }

            if (state.items.isEmpty() && !state.loading) {
                EmptyState(Modifier.weight(1f))
            } else {
                LazyColumn(
                    // 用 weight 吃掉 Column 的剩余高度：fillMaxSize 在外层高度受限时
                    // 可能把列表撑出屏幕，weight 的测量更确定。
                    Modifier.fillMaxWidth().weight(1f),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.items, key = { it.id }) { item ->
                        CountdownRow(
                            item = item,
                            today = state.today,
                            onClick = { editing = item },
                            onLongPress = { deleting = item },
                        )
                    }
                }
            }
        }

        // ---- 编辑弹窗 ----
        editing?.let { target ->
            CountdownEditSheet(
                initial = target,
                onDismiss = { editing = null },
                onSave = { item ->
                    viewModel.save(item)
                    editing = null
                },
                onDelete = {
                    viewModel.delete(target.id)
                    editing = null
                },
            )
        }

        // ---- 删除确认 ----
        deleting?.let { target ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text("删除倒数日") },
                text = { Text("确定删除「${target.title.ifBlank { "未命名" }}」吗？此操作不可撤销。") },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.delete(target.id)
                        deleting = null
                    }) { Text("删除", color = Color(0xFFD64541)) }
                },
                dismissButton = {
                    TextButton(onClick = { deleting = null }) { Text("取消") }
                },
                containerColor = CardWhite,
            )
        }
    }
}

/** 倒数日列表行：左侧色条 + 标题/日期/备注，右侧大号天数 */
@Composable
private fun CountdownRow(
    item: CountdownDate,
    today: java.time.LocalDate,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
) {
    val days = item.date?.let { CountdownCalc.daysUntil(it, today) }
    val accent = countdownColor(item.colorKey)

    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardWhite)
            // 点击进编辑、长按弹删除确认（不做侧滑，避免与滚动冲突）
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { onClick() },
                    onLongPress = { onLongPress() },
                )
            }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 颜色标签：竖条
        Box(
            Modifier
                .width(4.dp)
                .height(38.dp)
                .clip(CircleShape)
                .background(accent),
        )

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title.ifBlank { "未命名" },
                    color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.pinned) {
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        Icons.Outlined.PushPin, "已置顶",
                        tint = accent, modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Text(
                item.date?.toString() ?: "点击设置日期",
                color = if (item.hasDate) InkGray else accent,
                fontSize = 12.sp,
            )
            if (item.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(item.note, color = InkGray, fontSize = 11.5.sp, maxLines = 1)
            }
        }

        Spacer(Modifier.width(10.dp))

        // 右侧天数
        if (days != null) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    CountdownCalc.bigNumber(days),
                    color = accent,
                    fontSize = if (days == 0L) 17.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 30.sp,
                )
                Text(
                    CountdownCalc.unit(days).ifBlank { "就是今天" },
                    color = InkGray, fontSize = 10.5.sp,
                )
            }
        } else {
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(BrandGreenSoft)
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                Text("待设置", color = BrandGreen, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.CalendarMonth, null,
            tint = InkGray, modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text("还没有倒数日", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(6.dp))
        Text("点右上角 ＋ 添加一个", color = InkGray, fontSize = 12.5.sp)
    }
}

/** 颜色标签 → 实际颜色。取自现有小组件语义色，避免另起一套配色。 */
internal fun countdownColor(key: String): Color = when (key) {
    "orange" -> if (IsDark) Color(0xFFFFB27A) else Color(0xFFE8890C)
    "blue" -> if (IsDark) Color(0xFF8AB4F8) else Color(0xFF2E6BE6)
    "purple" -> if (IsDark) Color(0xFFC7A6F5) else Color(0xFF7B4FD0)
    "red" -> if (IsDark) Color(0xFFFF9B95) else Color(0xFFD64541)
    else -> if (IsDark) Color(0xFF6FCF97) else Color(0xFF2EA049)
}
