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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fengkao.timetable.data.model.QuestionBank
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid

/**
 * 二级页面：新建 / 编辑题库。
 *
 * 新建和编辑共用一个页面，靠 [bank] 是否为空区分——
 * 两者表单完全一样，拆成两个页面只会重复代码。
 */
@Composable
internal fun QBankEditPage(
    bank: QuestionBank?,
    questionCount: Int,
    onBack: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val isNew = bank == null
    var name by rememberSaveable(bank) { mutableStateOf(bank?.name.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val canSave = name.isNotBlank()

    QBankPageScaffold(
        title = if (isNew) "新建题库" else "编辑题库",
        onBack = onBack,
        actions = {
            TextButton(
                onClick = { onSave(name.trim()) },
                enabled = canSave,
            ) {
                Text(
                    if (isNew) "创建" else "保存",
                    color = if (canSave) BrandGreen else InkGray,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
            }
        },
    ) {
        QBankSection("题库名称") {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= QuestionBank.NAME_MAX) name = it },
                    placeholder = { Text("如：内科护理学期末", fontSize = 13.5.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "给题库起个容易辨认的名字，最多 ${QuestionBank.NAME_MAX} 字",
                        color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text("${name.length}/${QuestionBank.NAME_MAX}", color = InkGray, fontSize = 11.5.sp)
                }
            }
        }

        if (!isNew) {
            QBankSection("题库信息") {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    QBankInfoLine("题目数量", "$questionCount 道")
                    QBankInfoLine("创建时间", relativeTime(bank.createdAt))
                    QBankInfoLine("最近修改", relativeTime(bank.updatedAt))
                }
            }

            if (onDelete != null) {
                QBankSection("危险操作") {
                    QBankRow(
                        title = "删除这个题库",
                        subtitle = "连同其中 $questionCount 道题与错题记录一起删除，不可恢复",
                        leading = { QBankIconBox(Icons.Outlined.Delete, tint = Color(0xFFD64541)) },
                        onClick = { confirmDelete = true },
                    )
                }
            }
        }

        Text(
            if (isNew) "创建后会自动进入这个题库，可以直接添加或导入题目。"
            else "重命名只改变显示名称，题目不受影响。",
            color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除「${bank?.name.orEmpty()}」") },
            text = {
                Text(
                    "题库里的 $questionCount 道题和相关错题记录都会被删除。\n\n此操作不可恢复。",
                    color = InkMid, fontSize = 13.sp, lineHeight = 20.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text("删除", color = Color(0xFFD64541))
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
            containerColor = CardWhite,
        )
    }
}

@Composable
private fun QBankInfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = InkMid, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Text(value, color = InkDark, fontSize = 13.sp)
    }
}
