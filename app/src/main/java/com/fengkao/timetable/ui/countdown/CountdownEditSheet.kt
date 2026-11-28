package com.fengkao.timetable.ui.countdown

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.model.CountdownColor
import com.fengkao.timetable.data.model.CountdownDate
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.Hairline
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import java.time.LocalDate

/**
 * 新增 / 编辑倒数日的底部弹窗。
 *
 * 标题必填：空标题时「保存」置灰，避免列表里出现一排「未命名」。
 * 日期允许留空（预置项就是空的），留空的项不参与桌面组件显示。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CountdownEditSheet(
    initial: CountdownDate,
    onDismiss: () -> Unit,
    onSave: (CountdownDate) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable(initial) { mutableStateOf(initial.title) }
    var note by rememberSaveable(initial) { mutableStateOf(initial.note) }
    var colorKey by rememberSaveable(initial) { mutableStateOf(initial.colorKey) }
    var pinToWidget by rememberSaveable(initial) { mutableStateOf(initial.pinToWidget) }
    var pinned by rememberSaveable(initial) { mutableStateOf(initial.pinned) }
    // null = 未设置日期（与 dateEpochDay = 0 对应）
    var picked by remember(initial) { mutableStateOf(initial.date) }
    var showDatePicker by remember(initial) { mutableStateOf(false) }

    val canSave = title.isNotBlank()
    val isNew = initial.title.isBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                if (isNew) "新增倒数日" else "编辑倒数日",
                color = InkDark, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
            )

            if (showDatePicker) {
                // 内联日期选择：不在底部弹窗之上再叠一个系统对话框。
                // 部分机型上对话框会被弹窗盖住，表现为「点了日期没反应 / 层级错乱」。
                val initialMillis = (picked ?: LocalDate.now()).toEpochDay() * 86_400_000L
                val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
                DatePicker(
                    state = pickerState,
                    title = { Text("选择目标日期", modifier = Modifier.padding(16.dp)) },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        onClick = { showDatePicker = false },
                        modifier = Modifier.weight(1f),
                    ) { Text("取消", color = InkMid) }
                    TextButton(
                        onClick = {
                            pickerState.selectedDateMillis?.let {
                                picked = LocalDate.ofEpochDay(it / 86_400_000L)
                            }
                            showDatePicker = false
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("确定", color = BrandGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {

            // ---- 标题（必填）----
            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 24) title = it },
                label = { Text("标题") },
                placeholder = { Text("如：英语四六级考试") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- 日期（可留空）----
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, Hairline, RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 14.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Event, null, tint = BrandGreen, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(10.dp))
                Text("日期", color = InkMid, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(
                    picked?.toString() ?: "未设置",
                    color = if (picked != null) InkDark else InkGray,
                    fontSize = 14.sp, fontWeight = if (picked != null) FontWeight.Medium else FontWeight.Normal,
                )
            }
            if (picked != null) {
                TextButton(onClick = { picked = null }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text("清除日期", color = InkGray, fontSize = 12.sp)
                }
            }

            // ---- 备注 ----
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 60) note = it },
                label = { Text("备注（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // ---- 颜色标签 ----
            Text("颜色标签", color = InkMid, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CountdownColor.keys.forEach { key ->
                    val selected = key == colorKey
                    val c = countdownColor(key)
                    Box(
                        Modifier
                            .size(if (selected) 34.dp else 30.dp)
                            .clip(CircleShape)
                            .background(c)
                            .then(
                                if (selected) Modifier.border(2.5.dp, InkDark.copy(alpha = 0.55f), CircleShape)
                                else Modifier
                            )
                            .clickable { colorKey = key },
                    )
                }
            }

            // ---- 显示在小组件 ----
            SwitchRow(
                title = "显示在桌面小组件",
                subtitle = "开启后会参与桌面「倒数日」组件的显示",
                checked = pinToWidget,
                onChange = { pinToWidget = it },
            )

            // ---- 置顶 ----
            SwitchRow(
                title = "置顶显示",
                subtitle = "多个项开启时，桌面优先显示这一项",
                checked = pinned,
                onChange = { pinned = it },
                enabled = pinToWidget,
            )

            Spacer(Modifier.height(2.dp))

            // ---- 操作 ----
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isNew && onDelete != null) {
                    TextButton(onClick = onDelete, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Delete, null, tint = Color(0xFFD64541), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("删除", color = Color(0xFFD64541))
                    }
                }
                TextButton(
                    onClick = { onDismiss() },
                    modifier = Modifier.weight(1f),
                ) { Text("取消", color = InkMid) }
                TextButton(
                    onClick = {
                        onSave(
                            initial.copy(
                                title = title.trim(),
                                dateEpochDay = picked?.toEpochDay() ?: 0L,
                                note = note.trim(),
                                colorKey = colorKey,
                                pinToWidget = pinToWidget,
                                pinned = if (pinToWidget) pinned else false,
                            )
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        "保存",
                        color = if (canSave) BrandGreen else InkGray,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            }   // end else（原表单）
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (enabled) InkDark else InkGray,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = InkGray, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked && enabled,
            onCheckedChange = onChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(checkedTrackColor = BrandGreen),
        )
    }
}
