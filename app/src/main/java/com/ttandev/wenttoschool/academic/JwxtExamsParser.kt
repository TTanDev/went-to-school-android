package com.ttandev.wenttoschool.academic

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 教务系统考试安排 HTML 解析器（与课表、成绩解析器完全独立）。
 */
object JwxtExamsParser {
    sealed class ParseException(message: String) : Exception(message) {
        class InvalidSession : ParseException("教务会话已失效，请重试")
        class EmptyResponse : ParseException("考试安排接口返回空响应（参数异常）")
        class ParseFailed(val rawSnippet: String) : ParseException("考试安排页面解析失败，原始响应已记录到运行日志")
    }

    data class ParsedTime(
        val startEpochMillis: Long?,
        val dateText: String,
        val week: Int?,
        val weekday: Int?,
        val startTime: String,
        val endTime: String,
        val failed: Boolean
    )

    private val tableRegex = Regex("<table[^>]*>([\\s\\S]*?)</table>", RegexOption.IGNORE_CASE)
    private val trRegex = Regex("<tr[^>]*>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE)
    private val cellRegex = Regex("<t[dh][^>]*>([\\s\\S]*?)</t[dh]>", RegexOption.IGNORE_CASE)
    private val courseRegex = Regex("^\\[([^\\]]+)](.+)$")
    private val timeRegex = Regex("^(\\d{4}-\\d{2}-\\d{2})\\s*[(（](\\d+)周\\s*(星期[一二三四五六日天])[)）]\\s*(\\d{1,2}:\\d{2})\\s*[-–~]\\s*(\\d{1,2}:\\d{2})$")
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd H:mm")

    fun parse(data: ByteArray, xnxq: String, kslc: String, roundName: String): ExamRound {
        if (data.isEmpty()) throw ParseException.EmptyResponse()
        val html = JwxtGradesParser.decodeHtml(data)
        return parse(html, xnxq, kslc, roundName)
    }

    fun parse(html: String, xnxq: String, kslc: String, roundName: String): ExamRound {
        if (html.trim().isEmpty()) throw ParseException.EmptyResponse()
        if (html.contains("无效访问请求") || html.contains("请重新登录") || html.contains("/cas/login")) {
            throw ParseException.InvalidSession()
        }
        if (html.contains("没有检索到记录") || html.contains("没有查询到相关记录")) {
            return ExamRound(xnxq, kslc, roundName, emptyList(), html)
        }

        val tables = tableRegex.findAll(html).map { it.groupValues[1] }.toList()
        var foundTargetTable = false
        val entries = mutableListOf<ExamEntry>()

        for (tableHtml in tables) {
            val rows = trRegex.findAll(tableHtml).map { it.groupValues[1] }.toList()
            if (rows.isEmpty()) continue

            val headerIdx = rows.indexOfFirst { rowHtml ->
                val joined = extractCells(rowHtml).joinToString(" ")
                joined.contains("课程") && joined.contains("考试时间") && joined.contains("考试地点")
            }
            if (headerIdx < 0) continue
            foundTargetTable = true

            for (i in (headerIdx + 1) until rows.size) {
                val cells = extractCells(rows[i])
                if (cells.size < 4) continue
                val rawCourse = cells[0].trim()
                if (rawCourse.isEmpty() || rawCourse == "课程") continue

                val (code, name) = parseCourse(rawCourse)
                val credit = cells[1].trim().toDoubleOrNull() ?: 0.0
                val rawTime = cells[2].trim()
                val rawLocation = cells[3].trim()
                val rawSeat = if (cells.size >= 5) cells[4].trim() else ""

                val parsedTime = parseTime(rawTime)
                val (campus, building, room) = parseLocation(rawLocation)
                val seat = parseSeat(rawSeat)

                entries.add(
                    ExamEntry(
                        xnxq = xnxq,
                        kslc = kslc,
                        roundName = roundName,
                        courseCode = code,
                        courseName = name,
                        credit = credit,
                        startEpochMillis = parsedTime.startEpochMillis,
                        dateText = parsedTime.dateText,
                        week = parsedTime.week,
                        weekday = parsedTime.weekday,
                        startTime = parsedTime.startTime,
                        endTime = parsedTime.endTime,
                        rawTime = rawTime,
                        timeParseFailed = parsedTime.failed,
                        campus = campus,
                        building = building,
                        room = room,
                        rawLocation = rawLocation,
                        seat = seat
                    )
                )
            }
        }

        if (!foundTargetTable) {
            throw ParseException.ParseFailed(html.take(1500))
        }

        return ExamRound(xnxq, kslc, roundName, entries, html)
    }

    fun parseCourse(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        val m = courseRegex.find(trimmed)
        if (m != null) {
            return m.groupValues[1].trim() to m.groupValues[2].trim()
        }
        return "" to trimmed
    }

    fun parseTime(raw: String): ParsedTime {
        val trimmed = raw.trim()
        val m = timeRegex.find(trimmed)
            ?: return ParsedTime(null, "", null, null, "", "", true)
        val dateText = m.groupValues[1]
        val week = m.groupValues[2].toIntOrNull()
        val weekday = weekdayNumber(m.groupValues[3])
        val startTime = m.groupValues[4]
        val endTime = m.groupValues[5]
        val millis = runCatching {
            LocalDateTime.parse("$dateText $startTime", dateTimeFormatter)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()
        return ParsedTime(millis, dateText, week, weekday, startTime, endTime, millis == null)
    }

    private fun weekdayNumber(text: String): Int? = when (text) {
        "星期一" -> 1
        "星期二" -> 2
        "星期三" -> 3
        "星期四" -> 4
        "星期五" -> 5
        "星期六" -> 6
        "星期日", "星期天" -> 7
        else -> null
    }

    fun parseLocation(raw: String): Triple<String, String, String> {
        val rawTokens = raw.trim().split(wsRegex).filter { it.isNotEmpty() }
        val tokens = mutableListOf<String>()
        for (t in rawTokens) {
            if (t !in tokens) tokens.add(t)
        }
        if (tokens.isEmpty()) return Triple("", "", "")
        if (tokens.size == 1) return Triple(tokens[0], "", "")
        if (tokens.size == 2) {
            val campus = tokens[0]
            val second = tokens[1]
            val cleaned = if (second.startsWith(campus)) second.removePrefix(campus) else second
            return Triple(campus, cleaned.ifEmpty { second }, "")
        }
        val campus = tokens[0]
        val building = tokens[1]
        var room = tokens.drop(2).joinToString(" ")
        if (room.startsWith(building)) {
            val stripped = room.removePrefix(building).trim()
            if (stripped.isNotEmpty()) room = stripped
        }
        return Triple(campus, building, room)
    }

    fun parseSeat(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.replace("*", "").isEmpty()) return null
        return trimmed
    }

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
