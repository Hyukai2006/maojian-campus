package com.fengkao.timetable.ui.qbank

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.io.File

private val WarnAmber = Color(0xFFB26A00)
private val WarnBg = Color(0x22E8890C)
private val ErrorRed = Color(0xFFD64541)

/**
 * 三级页面：导入 / 导出题库。
 *
 * 之前是「导入面板 → 粘贴对话框」两层窗口，部分机型上后一层被盖住点不动。
 * 现在改成独立页面，粘贴直接在页面内展开，全程一层。
 *
 * 四种导入通道最后都走同一个 [QuestionImporter.parseText]，
 * 保证「Word 能识别、粘贴不能识别」这种割裂不会出现。
 */
@Composable
internal fun ImportExportPage(
    viewModel: QBankViewModel,
    courseOptions: List<String>,
    initialMode: ImportMode,
    onBack: () -> Unit,
    onShare: (File) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showPaste by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var course by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun fail(text: String) {
        message = text
        isError = true
    }

    fun ok(text: String) {
        message = text
        isError = false
    }

    // ---- Word ----
    val docxPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "正在解析 Word…"
        scope.launch {
            val result = QuestionImporter.extractDocx(context, uri)
            busy = null
            result.onSuccess { text ->
                if (text.isBlank()) fail("Word 里没有读到文字")
                else {
                    viewModel.previewText(text, course.trim())
                    ok("已解析，请核对后入库")
                }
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
            result.onSuccess { text ->
                viewModel.previewText(text, course.trim())
                ok("已解析，请核对后入库")
            }.onFailure { fail(it.message ?: "PDF 解析失败") }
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
            if (text == null) fail("无法读取文件") else viewModel.importJson(text)
        }
    }

    QBankPageScaffold(
        title = if (initialMode == ImportMode.EXPORT) "导出题库" else "导入题库",
        onBack = onBack,
    ) {
        if (showPaste) {
            // ---- 粘贴编辑（页面内，不再叠窗口）----
            QBankSection("粘贴题目文字") {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        "格式示例：\n" +
                            "1. 题干内容\nA. 选项一\nB. 选项二\n答案：A\n解析：可省略\n\n" +
                            "多选写「答案：AC」；判断题写「答案：对」或「答案：错」。\n" +
                            "没写答案也能导入，之后可在预览页补充。",
                        color = InkGray, fontSize = 11.5.sp, lineHeight = 17.sp,
                    )
                    OutlinedTextField(
                        value = pasteText,
                        onValueChange = { pasteText = it },
                        placeholder = { Text("在这里粘贴…", fontSize = 13.sp) },
                        minLines = 8,
                        maxLines = 16,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = { showPaste = false; pasteText = "" },
                            modifier = Modifier.weight(1f),
                        ) { Text("取消", color = InkMid) }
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
                }
            }
        } else {
            // 提示条
            busy?.let {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(BrandGreenSoft).padding(12.dp),
                ) { Text(it, color = BrandGreen, fontSize = 12.5.sp) }
            }
            message?.let {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (isError) Color(0x22D64541) else WarnBg).padding(12.dp),
                ) {
                    Text(
                        it,
                        color = if (isError) ErrorRed else WarnAmber,
                        fontSize = 12.5.sp, lineHeight = 18.sp,
                    )
                }
            }

            if (initialMode == ImportMode.LIST) {
                QBankSection("这批题属于哪门课（可留空）") {
                    OutlinedTextField(
                        value = course,
                        onValueChange = { course = it },
                        placeholder = { Text("如：基础护理学", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }

                QBankSection("导入方式") {
                    ImportSourceRow(
                        "粘贴文字", "从任何地方复制题目，按格式粘贴",
                        Icons.Outlined.ContentPaste,
                    ) { showPaste = true }
                    ImportSourceRow(
                        "Word 文档", "选 .docx 文件，自动读取段落文字",
                        Icons.Outlined.Description,
                    ) {
                        docxPicker.launch("application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                    }
                    ImportSourceRow(
                        "PDF 文件", "仅支持文字型 PDF；扫描件请用粘贴导入",
                        Icons.Outlined.PictureAsPdf,
                    ) { pdfPicker.launch("application/pdf") }
                    ImportSourceRow(
                        "题库 JSON", "导入同学分享的 .json 题库文件",
                        Icons.Outlined.FileDownload,
                    ) { jsonPicker.launch("application/json") }
                }

                Text(
                    "所有资料只在本机解析，不会上传到任何服务器。",
                    color = InkGray, fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            } else {
                QBankSection("导出本题库") {
                    ImportSourceRow(
                        "导出全部题目", "生成 JSON 文件，用系统分享发给同学",
                        Icons.Outlined.Share,
                    ) {
                        viewModel.exportAll { file -> onShare(file) }
                    }
                }

                if (courseOptions.isNotEmpty()) {
                    QBankSection("只导出某门课") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                        ) {
                            courseOptions.forEach { c ->
                                Box(
                                    Modifier.clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft)
                                        .clickable {
                                            viewModel.exportCourse(c) { file -> onShare(file) }
                                        }
                                        .padding(horizontal = 11.dp, vertical = 7.dp),
                                ) {
                                    Text(c, color = BrandGreen, fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                Text(
                    "导出的文件只包含题目本身，不含你的错题记录。",
                    color = InkGray, fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ImportSourceRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .liquidPress(pressedScale = 0.99f, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(BrandGreenSoft),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = BrandGreen, modifier = Modifier.size(18.dp)) }

        Column(Modifier.weight(1f)) {
            Text(title, color = InkDark, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = InkGray, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 2)
        }
    }
}
