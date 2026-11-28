package com.fengkao.timetable.ui.qbank

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.fengkao.timetable.data.local.QuestionImporter
import com.fengkao.timetable.ui.glass.liquidPress
import com.fengkao.timetable.ui.theme.BrandGreen
import com.fengkao.timetable.ui.theme.BrandGreenSoft
import com.fengkao.timetable.ui.theme.CardWhite
import com.fengkao.timetable.ui.theme.InkDark
import com.fengkao.timetable.ui.theme.InkGray
import com.fengkao.timetable.ui.theme.InkMid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 导入 / 导出面板。
 *
 * 四个导入通道最终都归到 QuestionImporter 的统一解析器：
 * 粘贴文字、Word（.docx）、文字型 PDF、题库 JSON。
 *
 * 全程本机处理：文件通过系统选择器读取，导出通过 FileProvider 交给系统分享面板，
 * 不经过任何服务器。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportExportSheet(
    viewModel: QBankViewModel,
    courseOptions: List<String>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showPaste by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var localMessage by remember { mutableStateOf<String?>(null) }
    var course by remember { mutableStateOf("") }
    // 粘贴内容：在面板内编辑，不再叠一个对话框窗口
    var pasteText by remember { mutableStateOf("") }

    fun fail(text: String) { localMessage = text }

    // ---- Word ----
    val docxPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "正在解析 Word…"
        scope.launch {
            val result = QuestionImporter.extractDocx(context, uri)
            busy = null
            result.onSuccess { text ->
                if (text.isBlank()) fail("Word 里没有读到文字")
                else viewModel.previewText(text, course.trim())
            }.onFailure { fail(it.message ?: "Word 解析失败") }
        }
    }

    // ---- PDF ----
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "正在解析 PDF…"
        scope.launch {
            val result = QuestionImporter.extractPdf(context, uri)
            busy = null
            result.onSuccess { text -> viewModel.previewText(text, course.trim()) }
                .onFailure { fail(it.message ?: "PDF 解析失败") }
        }
    }

    // ---- JSON ----
    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "正在读取题库文件…"
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
                }.getOrNull()
            }
            busy = null
            if (text == null) fail("无法读取文件")
            else viewModel.importJson(text)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CardWhite,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).imePadding().navigationBarsPadding()
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text("导入题库", color = InkDark, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp))
            Text("所有资料只在本机解析，不会上传", color = InkGray, fontSize = 12.sp)

            busy?.let {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BrandGreenSoft).padding(11.dp)) {
                    Text(it, color = BrandGreen, fontSize = 12.5.sp)
                }
            }
            localMessage?.let {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(androidx.compose.ui.graphics.Color(0x22D64541)).padding(11.dp)) {
                    Text(it, color = androidx.compose.ui.graphics.Color(0xFFD64541), fontSize = 12.5.sp, lineHeight = 18.sp)
                }
            }

            if (showPaste) {
                // 面板内直接编辑，层级只有一层
                Text("粘贴题目文字", color = InkDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "格式示例：\n" +
                        "1. 题干内容\nA. 选项一\nB. 选项二\n答案：A\n解析：可省略\n\n" +
                        "多选写「答案：AC」；判断题写「答案：对」或「答案：错」；\n" +
                        "没写答案也能导入，之后可在预览页补充。",
                    color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
                )
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    placeholder = { Text("在这里粘贴…", fontSize = 13.sp) },
                    minLines = 6,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { showPaste = false }, modifier = Modifier.weight(1f)) {
                        Text("返回", color = InkMid)
                    }
                    TextButton(
                        onClick = {
                            showPaste = false
                            viewModel.previewText(pasteText, course.trim())
                            pasteText = ""
                        },
                        enabled = pasteText.isNotBlank(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            "解析",
                            color = if (pasteText.isNotBlank()) BrandGreen else InkGray,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {

            // 导入时统一打的课程标签
            OutlinedTextField(
                value = course,
                onValueChange = { course = it },
                label = { Text("这批题属于哪门课（可留空）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            SourceRow("粘贴文字", "从任何地方复制题目文字，按格式粘贴", Icons.Outlined.ContentPaste) {
                showPaste = true
            }
            SourceRow("Word 文档", "选 .docx 文件，自动读取段落文字", Icons.Outlined.Description) {
                docxPicker.launch("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
            }
            SourceRow("PDF 文件", "仅支持文字型 PDF；扫描件请用粘贴导入", Icons.Outlined.PictureAsPdf) {
                pdfPicker.launch("application/pdf")
            }
            SourceRow("题库 JSON", "导入同学分享的 .json 题库文件", Icons.Outlined.FileDownload) {
                jsonPicker.launch("application/json")
            }

            Spacer(Modifier.height(6.dp))
            Text("导出", color = InkDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            SourceRow("导出全部题库", "生成 JSON 文件并分享给同学", Icons.Outlined.Share) {
                viewModel.export(null) { file -> shareFile(context, file) }
            }
            if (courseOptions.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    courseOptions.take(4).forEach { c ->
                        Box(
                            Modifier.clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft)
                                .clickable {
                                    viewModel.export(c) { file -> shareFile(context, file) }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) { Text("导出「${c.take(6)}」", color = BrandGreen, fontSize = 11.5.sp) }
                    }
                }
            }

            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("关闭", color = InkMid)
            }
            }   // end else（导入源列表）
        }
    }

}

@Composable
private fun SourceRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(BrandGreenSoft.copy(alpha = 0.55f))
            .liquidPress(pressedScale = 0.98f, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = BrandGreen, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = InkDark, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = InkGray, fontSize = 11.5.sp, maxLines = 2, lineHeight = 16.sp)
        }
    }
}

/** 用 FileProvider 把导出文件交给系统分享面板 */
private fun shareFile(context: android.content.Context, file: java.io.File) {
    runCatching {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            context.packageName + ".fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享题库").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
