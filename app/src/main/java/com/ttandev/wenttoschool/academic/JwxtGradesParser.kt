package com.ttandev.wenttoschool.academic

import java.nio.charset.Charset
import kotlin.math.roundToInt

/**
 * 教务系统学业成绩 HTML 解析器（与课表解析器完全独立）。
 */
object JwxtGradesParser {
    sealed class ParseException(message: String) : Exception(message) {
        class InvalidSession : ParseException("教务会话已失效，请重试")
        class EmptyRecord : ParseException("暂未查询到已发布的学业成绩")
        class ParseFailed(val rawSnippet: String) : ParseException("成绩页面解析失败，原始响应已记录到运行日志")
    }

    private val trRegex = Regex("<tr[^>]*>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE)
    private val cellRegex = Regex("<t[dh][^>]*>([\\s\\S]*?)</t[dh]>", RegexOption.IGNORE_CASE)
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")

    /** 先按 UTF-8 解码，含替换字符 U+FFFD 时回退 GB18030 */
    fun decodeHtml(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        if (!utf8.contains('\uFFFD')) return utf8
        return runCatching {
            String(bytes, Charset.forName("GB18030"))
        }.getOrElse { utf8 }
    }

    fun parse(html: String, nowMillis: Long = System.currentTimeMillis()): AcademicGrades {
        if (html.contains("无效访问请求") || html.contains("请重新登录") || html.contains("/cas/login")) {
            throw ParseException.InvalidSession()
        }
        if (html.contains("没有检索到记录") || html.contains("没有查询到相关记录")) {
            throw ParseException.EmptyRecord()
        }

        class MutableTerm(
            val name: String,
            val courses: MutableList<GradeCourse> = mutableListOf(),
            var summary: GradeSummary? = null
        )

        val terms = mutableListOf<MutableTerm>()
        var overallSummary: GradeSummary? = null

        for (m in trRegex.findAll(html)) {
            val cells = extractCells(m.groupValues[1])
            if (cells.isEmpty()) continue
            val joined = cells.joinToString(" ").trim()
            if (joined.isEmpty()) continue

            val termName = extractTermName(joined)
            if (termName != null) {
                terms.add(MutableTerm(termName))
                continue
            }

            val first = cells[0].trim()
            if (first == "序号" || first.startsWith("序号") || first.startsWith("修读课程环节数")) {
                continue
            }

            if (first == "合计" && cells.size >= 9) {
                val summary = GradeSummary(
                    totalCourses = parseDouble(cells[1]).roundToInt(),
                    credits = parseDouble(cells[2]),
                    earnedCredits = parseDouble(cells[3]),
                    earnedGpa = parseDouble(cells[4]),
                    creditGpa = parseDouble(cells[5]),
                    gpa = parseDouble(cells[6]),
                    average = parseDouble(cells[7]),
                    weighted = parseDouble(cells[8])
                )
                overallSummary = summary
                if (terms.isNotEmpty() && terms.last().summary == null) {
                    terms.last().summary = summary
                }
                continue
            }

            val rowIndex = first.toIntOrNull()
            if (cells.size >= 12 && rowIndex != null) {
                val currentTerm = terms.lastOrNull()?.name ?: "未分组学期"
                if (terms.isEmpty()) terms.add(MutableTerm(currentTerm))
                val (code, courseName) = splitCourseCodeAndName(cells[1])
                val rawScore = cells[8].trim()
                val note = if (cells.size >= 13) cells[12] else ""
                terms.last().courses.add(
                    GradeCourse(
                        index = rowIndex,
                        termName = currentTerm,
                        code = code,
                        name = courseName,
                        credit = parseDouble(cells[2]),
                        hours = parseDouble(cells[3]),
                        category = cells[4],
                        nature = cells[5],
                        examType = cells[6],
                        acquireType = cells[7],
                        score = rawScore,
                        scoreValue = parseScoreValue(rawScore),
                        earnedCredit = parseDouble(cells[9]),
                        gpa = parseDouble(cells[10]),
                        creditGpa = parseDouble(cells[11]),
                        note = note
                    )
                )
            }
        }

        val builtTerms = terms
            .filter { it.courses.isNotEmpty() || it.summary != null }
            .map { GradeTerm(it.name, it.courses.toList(), it.summary) }

        if (builtTerms.isEmpty()) {
            throw ParseException.ParseFailed(html.take(1500))
        }

        return AcademicGrades(
            terms = builtTerms,
            overallSummary = overallSummary,
            updatedAtMillis = nowMillis
        )
    }

    private fun extractTermName(text: String): String? {
        for (prefix in listOf("学年学期：", "学年学期:")) {
            val idx = text.indexOf(prefix)
            if (idx >= 0) {
                val value = text.substring(idx + prefix.length).trim()
                if (value.isNotEmpty()) return value
            }
        }
        return null
    }

    private fun splitCourseCodeAndName(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        if (trimmed.startsWith("[")) {
            val close = trimmed.indexOf(']')
            if (close > 0) {
                val code = trimmed.substring(1, close)
                val name = trimmed.substring(close + 1).trim()
                return code to (if (name.isEmpty()) trimmed else name)
            }
        }
        return "" to trimmed
    }

    fun parseScoreValue(raw: String): Double? {
        val trimmed = raw.trim()
        trimmed.toDoubleOrNull()?.let { return it }
        return when (trimmed) {
            "优秀", "优" -> 95.0
            "良好", "良" -> 85.0
            "中等", "中" -> 75.0
            "及格", "合格" -> 65.0
            "不及格", "不合格" -> 50.0
            else -> null
        }
    }

    private fun parseDouble(raw: String): Double = raw.trim().toDoubleOrNull() ?: 0.0

    private fun extractCells(rowHtml: String): List<String> =
        cellRegex.findAll(rowHtml).map { plainText(it.groupValues[1]) }.toList()

    private fun plainText(html: String): String {
        var s = html.replace(tagRegex, "")
        val entities = listOf(
            "&nbsp;" to " ", "&#160;" to " ", "&amp;" to "&",
            "&lt;" to "<", "&gt;" to ">", "&quot;" to "\"", "&#39;" to "'"
        )
        for ((k, v) in entities) s = s.replace(k, v)
        return s.replace(wsRegex, " ").trim()
    }
}
