package com.fengkao.timetable.ui.qbank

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.model.QuestionBank
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 一级页面：题库列表。
 *
 * 支持多选批量删除 —— 之前只能一道道删，题库一多就完全没法管理。
 */
@Composable
internal fun QBankListPage(
    state: QBankUiState,
    onOpen: (QuestionBank) -> Unit,
    onCreate: () -> Unit,
    onBatchDelete: (Set<String>) -> Unit,
) {
    // 多选模式：null = 普通浏览；非 null = 正在多选
    var selecting by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun exitSelect() {
        selecting = false
        selected = emptySet()
    }

    QBankPageScaffold(
        title = "我的题库",
        onBack = null,
        actions = {
            if (state.banks.isNotEmpty()) {
                TextButton(onClick = {
                    if (selecting) exitSelect() else selecting = true
                }) {
                    Text(
                        if (selecting) "取消" else "选择",
                        color = BrandGreen, fontSize = 13.5.sp,
                    )
                }
            }
            if (!selecting) {
                IconButton(onClick = onCreate) {
                    Icon(Icons.Outlined.Add, "新建题库", tint = BrandGreen, modifier = Modifier.size(26.dp))
                }
            }
        },
    ) {
        if (state.banks.isEmpty()) {
            QBankEmpty(
                icon = Icons.AutoMirrored.Outlined.LibraryBooks,
                title = "还没有题库",
                subtitle = "题库是题目的分类容器，比如「内科护理」「英语四级」。\n点右上角 ＋ 新建第一个题库。",
            )
            QBankPrimaryButton("新建题库", onClick = onCreate)
        } else {
            // 多选工具条
            if (selecting) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(CardWhite).padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "已选 ${selected.size} 个",
                        color = InkDark, fontSize = 13.5.sp, modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        selected = if (selected.size == state.banks.size) emptySet()
                        else state.banks.map { it.id }.toSet()
                    }) {
                        Text(
                            if (selected.size == state.banks.size) "取消全选" else "全选",
                            color = BrandGreen, fontSize = 13.sp,
                        )
                    }
                    TextButton(onClick = { confirmDelete = true }, enabled = selected.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Delete, null,
                            tint = if (selected.isNotEmpty()) Color(0xFFD64541) else InkGray,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            "删除",
                            color = if (selected.isNotEmpty()) Color(0xFFD64541) else InkGray,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            state.banks.sortedByDescending { it.updatedAt }.forEach { bank ->
                val count = state.countOf(bank.id)
                val isChecked = bank.id in selected
                QBankRow(
                    title = bank.name,
                    subtitle = if (count == 0) "暂无题目 · ${relativeTime(bank.updatedAt)}"
                    else "$count 道题 · ${relativeTime(bank.updatedAt)}",
                    leading = {
                        if (selecting) {
                            Icon(
                                if (isChecked) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                null,
                                tint = if (isChecked) BrandGreen else InkGray,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            QBankIconBox(Icons.AutoMirrored.Outlined.MenuBook)
                        }
                    },
                    onClick = {
                        if (selecting) {
                            selected = if (isChecked) selected - bank.id else selected + bank.id
                        } else {
                            onOpen(bank)
                        }
                    },
                    trailing = {
                        if (!selecting) {
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                                tint = InkGray, modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                "提示：进入题库后可以批量删除题目，也可导出分享给同学。",
                color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (confirmDelete) {
        val totalQuestions = selected.sumOf { state.countOf(it) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除 ${selected.size} 个题库") },
            text = {
                Text(
                    "题库本身和里面的 $totalQuestions 道题都会被删除，" +
                        "相关的错题记录也会一并清除。\n\n此操作不可恢复。",
                    color = InkMid, fontSize = 13.sp, lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onBatchDelete(selected)
                    confirmDelete = false
                    exitSelect()
                }) { Text("删除", color = Color(0xFFD64541)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("取消") }
            },
            containerColor = CardWhite,
        )
    }
}

/** 相对时间：刚刚 / 3 分钟前 / 昨天 / 9月12日 */
internal fun relativeTime(ms: Long): String {
    if (ms <= 0) return "未知时间"
    val now = System.currentTimeMillis()
    val diff = now - ms
    return when {
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 2 * 86_400_000L -> "昨天"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000} 天前"
        else -> SimpleDateFormat("M月d日", Locale.CHINA).format(Date(ms))
    }
}
