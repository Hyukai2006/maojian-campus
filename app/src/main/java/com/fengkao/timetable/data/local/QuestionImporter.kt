package com.fengkao.timetable.data.local

import android.content.Context
import android.net.Uri
import android.util.Xml
import com.fengkao.timetable.data.model.Question
import com.fengkao.timetable.data.model.QuestionGrader
import com.fengkao.timetable.data.model.QuestionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * 题库导入：把「粘贴的文字 / .docx / .pdf」统一转成题目。
 *
 * 三种来源最后都走同一个 [parseText]，这样格式规则只有一份，
 * 也不会出现「Word 能识别、粘贴不能识别」这种割裂。
 *
 * 全部在本机完成，不联网、不上传。
 */
object QuestionImporter {

    // ---------------------------------------------------------------- 解析结果

    /**
     * 一次导入的预览结果。
     *
     * [unparsedLines] 不丢弃：解析不出来的行原样列在预览页顶部，让用户自己判断。
     */
    data class Preview(
        /** 解析出的新题（可直接入库） */
        val questions: List<Question> = emptyList(),
        /** 题库里已存在且答案一致的题（跳过） */
        val duplicates: Int = 0,
        /** 同 id 但答案不同：两份都保留，需要用户挑 */
        val conflicts: List<Question> = emptyList(),
        /** 没能解析成题目的行 */
        val unparsedLines: List<String> = emptyList(),
        /** 题目级提醒（例如「第 3 题没有答案」） */
        val warnings: List<String> = emptyList(),
    ) {
        val total: Int get() = questions.size + conflicts.size
    }

    // ---------------------------------------------------------------- 文本解析（纯函数）

    // 题号：1. / 1、/ 1．/ 1) / 1）
    private val QUESTION_RE = Regex("""^\s*(\d{1,3})\s*[.、．)）]\s*(.*)$""")
    // 选项：A. / A、/ A．/ A) / A）
    private val OPTION_RE = Regex("""^\s*([A-Ha-h])\s*[.、．)）]\s*(.*)$""")
    // 答案：答案：/ 正确答案：/ 参考答案：
    private val ANSWER_RE = Regex("""^\s*(?:正确|参考|标准)?答案\s*[:：]\s*(.*)$""")
    // 解析：解析：/ 分析：/ 说明：/ 解答：
    private val EXPLAIN_RE = Regex("""^\s*(?:解析|分析|说明|解答)\s*[:：]\s*(.*)$""")

    /** 判断题答案的「对」写法 */
    private val TRUE_WORDS = setOf("对", "正确", "是", "√", "T", "TRUE", "Y", "YES")
    /** 判断题答案的「错」写法 */
    private val FALSE_WORDS = setOf("错", "错误", "否", "×", "X", "F", "FALSE", "N", "NO")

    /**
     * 把一段文字解析成题目。
     *
     * 规则（与需求约定一致）：
     * - 数字+. 开头 = 新题
     * - A./B./C./D. 开头 = 选项
     * - 「答案：」= 答案（多选写 AC）
     * - 「解析：」= 解析
     * - 判断题用 对/错 或 正确/错误
     * - 其它行续接到题干（或上一个选项），顶部无法归属的行记为未解析
     */
    fun parseText(raw: String, defaultCourse: String = ""): Preview {
        val text = raw.replace("\r\n", "\n").replace('\r', '\n')
        val unparsed = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        // 解析中间态
        data class Draft(
            var stem: String = "",
            val options: MutableList<String> = mutableListOf(),
            var answerRaw: String = "",
            var explanation: String = "",
        )

        val drafts = mutableListOf<Draft>()
        var cur: Draft? = null
        // 最后一次写入的目标：-1 = 题干，>=0 = 第几个选项
        var lastTarget: Int = -1

        for (rawLine in text.split('\n')) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val qm = QUESTION_RE.matchEntire(line)
            val om = OPTION_RE.matchEntire(line)
            val am = ANSWER_RE.matchEntire(line)
            val em = EXPLAIN_RE.matchEntire(line)

            when {
                // 新题
                qm != null -> {
                    cur?.let { drafts += it }
                    cur = Draft(stem = qm.groupValues[2].trim())
                    lastTarget = -1
                }
                // 选项（必须在有当前题时才算选项，否则整行原文可能是以字母开头的题干）
                om != null && cur != null && cur!!.answerRaw.isBlank() -> {
                    cur!!.options += om.groupValues[2].trim()
                    lastTarget = cur!!.options.lastIndex
                }
                // 答案
                am != null && cur != null -> {
                    cur!!.answerRaw = am.groupValues[1].trim()
                    lastTarget = -1
                }
                // 解析
                em != null && cur != null -> {
                    cur!!.explanation = em.groupValues[1].trim()
                    lastTarget = -1
                }
                // 续行：接到题干或上一个选项
                cur != null -> {
                    if (lastTarget >= 0 && lastTarget < cur!!.options.size) {
                        cur!!.options[lastTarget] = cur!!.options[lastTarget] + " " + line
                    } else {
                        cur!!.stem = if (cur!!.stem.isBlank()) line else cur!!.stem + " " + line
                    }
                }
                // 还没遇到任何题目：这行归属不明
                else -> unparsed += line
            }
        }
        cur?.let { drafts += it }

        // ---- 中间态 → Question ----
        val questions = mutableListOf<Question>()
        drafts.forEachIndexed { index, d ->
            val stem = d.stem.trim()
            if (stem.isBlank() && d.options.isEmpty()) return@forEachIndexed

            // 判断题：没写选项，或只写了两个「对/错」选项，且答案是对/错
            val rawAnswer = d.answerRaw.trim()
            val isJudgeAnswer = isTrueWord(rawAnswer) || isFalseWord(rawAnswer)
            val judge = d.options.isEmpty() && isJudgeAnswer

            val type: String
            val options: List<String>
            val answer: List<Int>
            if (judge) {
                type = QuestionType.JUDGE
                options = QuestionType.JUDGE_OPTIONS
                answer = if (isTrueWord(rawAnswer)) listOf(0) else listOf(1)
            } else {
                options = d.options
                answer = QuestionGrader.parseAnswerLetters(rawAnswer)
                type = if (answer.size > 1) QuestionType.MULTIPLE else QuestionType.SINGLE
            }

            val q = Question(
                id = QuestionGrader.stableId(defaultCourse, stem, options),
                course = defaultCourse,
                type = type,
                stem = stem,
                options = options,
                answer = answer,
                explanation = d.explanation.trim(),
            )

            if (stem.isBlank()) warnings += "第 ${index + 1} 题没有题干，已跳过"
            else if (options.size < 2) warnings += "第 ${index + 1} 题选项不足 2 个，已跳过：${stem.take(20)}"
            // 没有答案不丢题：保留下来，提示用户到预览页补充
            else if (answer.isEmpty()) warnings += "第 ${index + 1} 题没有识别到答案，已保留，可在预览页补充：${stem.take(20)}"
            else if (!q.isAnswerValid()) warnings += "第 ${index + 1} 题答案超出选项范围，已按无答案保留：${stem.take(20)}"

            if (q.isValidForBank()) questions += q
        }

        return Preview(questions = questions, unparsedLines = unparsed, warnings = warnings)
    }

    /** 判断题答案 → 选项集（用于原始答案串的判定） */
    private fun isTrueWord(s: String): Boolean {
        val t = s.trim().uppercase()
        return t.isNotEmpty() && (TRUE_WORDS.any { it.uppercase() == t } || s.trim() in TRUE_WORDS)
    }

    private fun isFalseWord(s: String): Boolean {
        val t = s.trim().uppercase()
        return t.isNotEmpty() && (FALSE_WORDS.any { it.uppercase() == t } || s.trim() in FALSE_WORDS)
    }

    // ---------------------------------------------------------------- 去重与冲突

    /**
     * 把新解析出的题与已有题库合并成预览。
     *
     * - id 相同 + 答案相同 → 重复，跳过
     * - id 相同 + 答案不同 → 冲突，两份都留（第二份换新 id），交给用户在预览页决定
     */
    fun buildPreview(
        existing: List<Question>,
        parsed: Preview,
    ): Preview {
        val existingById = existing.associateBy { it.id }
        val fresh = mutableListOf<Question>()
        val conflicts = mutableListOf<Question>()
        var dup = 0
        val seenInBatch = mutableSetOf<String>()

        for (q in parsed.questions) {
            val hit = existingById[q.id]
            when {
                hit == null && q.id !in seenInBatch -> {
                    fresh += q
                    seenInBatch += q.id
                }
                hit != null && hit.answer.sorted() == q.answer.sorted() -> dup++
                hit != null -> {
                    // 同 id 答案不同：保留一份新的，换 id 以便两份共存
                    conflicts += q.copy(id = q.id + "_c" + (conflicts.size + 1))
                }
                // 同一批里重复出现且内容一致：跳过
                else -> dup++
            }
        }

        return parsed.copy(
            questions = fresh,
            duplicates = dup,
            conflicts = conflicts,
        )
    }

    // ---------------------------------------------------------------- Word (.docx)

    /**
     * 从 .docx 里提取纯文本。
     *
     * 不引第三方库：.docx 本质是 zip，正文在 `word/document.xml`。
     * 用 Android 自带的 [XmlPullParser] 遍历所有 `w:t` 文本节点，
     * 每遇到一个 `w:p` 段落结束就补一个换行 —— 包括嵌套在 `w:tbl` 表格里的段落，
     * 因为表格里的题目同样是按段落排的。
     */
    suspend fun extractDocx(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("无法读取文件")
            input.use { readDocxText(it) }
        }
    }

    internal fun readDocxText(input: InputStream): String {
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                // 兼容大小写与目录前缀
                val name = entry.name
                if (!entry.isDirectory && name.equals("word/document.xml", ignoreCase = true)) {
                    return parseDocumentXml(zip)
                }
                entry = zip.nextEntry
            }
        }
        throw IllegalArgumentException("不是有效的 Word 文档（缺少 word/document.xml）")
    }

    private fun parseDocumentXml(stream: InputStream): String {
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setInput(stream, "UTF-8")

        var event = parser.eventType
        var inText = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "t" -> inText = true          // w:t：文字节点
                        "tab" -> sb.append(' ')        // w:tab：制表符
                        "br", "cr" -> sb.append('\n')  // w:br / w:cr：手动换行
                    }
                }
                XmlPullParser.TEXT -> if (inText) sb.append(parser.text)
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inText = false
                        "p" -> sb.append('\n')     // 段落结束 → 换行（表格内的段落同样适用）
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    // ---------------------------------------------------------------- PDF

    /**
     * 从文字型 PDF 提取文字。
     *
     * 用 pdfbox-android（纯 Java、离线）。扫描件（内容全是图片）提不出文字，
     * 会返回明确的不支持提示，而不是吐一堆空白。
     */
    suspend fun extractPdf(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            ensurePdfBox(context)
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("无法读取文件")
            val text = input.use { stream ->
                com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream).use { doc ->
                    com.tom_roush.pdfbox.text.PDFTextStripper().apply { sortByPosition = true }
                        .getText(doc)
                }
            }
            if (looksLikeScanned(text)) {
                throw IllegalArgumentException("该 PDF 为扫描件或没有可提取的文字，暂不支持，请复制文字粘贴导入")
            }
            text
        }
    }

    @Volatile
    private var pdfBoxReady = false

    private fun ensurePdfBox(context: Context) {
        if (pdfBoxReady) return
        synchronized(this) {
            if (!pdfBoxReady) {
                com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
                pdfBoxReady = true
            }
        }
    }

    /**
     * 判断是否是「提不出文字」的情况。
     *
     * 文字型 PDF 一定有可观的字符量；扫描件只会得到空白或极少量残渣。
     * 另外中文 PDF 若字体没内嵌，可能提取出大量替换符，这种情况也算不可用。
     */
    internal fun looksLikeScanned(text: String): Boolean {
        val meaningful = text.count { it.isLetterOrDigit() || isCjk(it) }
        if (meaningful < 10) return true
        val bad = text.count { it == '\uFFFD' || it == '\u0000' }
        // 替换符占比过高视为乱码
        return bad > 0 && bad * 5 > text.length
    }

    private fun isCjk(c: Char): Boolean =
        c in '\u4E00'..'\u9FFF' || c in '\u3400'..'\u4DBF'
}
