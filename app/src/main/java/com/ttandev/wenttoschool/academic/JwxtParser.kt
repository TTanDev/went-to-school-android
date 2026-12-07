package com.ttandev.wenttoschool.academic

/**
 * 教务「个人课表二维表」解析。
 * 节次靠 rowspan 表达，必须先把表格还原成逻辑网格，否则列会错位。
 */
data class ParsedCourse(
    val name: String,
    val teacher: String,
    val room: String,
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: List<Int>
)

data class ParsedGrid(
    val courses: List<ParsedCourse>,
    val studentNo: String?,
    val studentName: String?,
    val className: String?
)

object JwxtParser {
    private val trRegex = Regex("<tr[^>]*>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE)
    private val tdRegex = Regex("<td([^>]*)>([\\s\\S]*?)</td>", RegexOption.IGNORE_CASE)
    private val divBlockRegex = Regex("<div[^>]*padding-bottom:5px[^>]*>([\\s\\S]*?)</div>", RegexOption.IGNORE_CASE)
    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val weekPeriodRegex = Regex("([\\d,\\-]+)\\s*\\[(\\d+)\\s*-\\s*(\\d+)\\]")
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")

    fun parse(html: String): ParsedGrid {
        val rows = trRegex.findAll(html).map { it.groupValues[1] }.toList()
        val occupied = HashSet<String>()
        val texts = mutableListOf<MutableList<String>>()
        val inners = mutableListOf<MutableList<String>>()

        fun ensure(r: Int, c: Int) {
            while (texts.size <= r) {
                texts.add(mutableListOf())
                inners.add(mutableListOf())
            }
            while (texts[r].size <= c) {
                texts[r].add("")
                inners[r].add("")
            }
        }

        for ((r, row) in rows.withIndex()) {
            ensure(r, 0)
            var c = 0
            for (m in tdRegex.findAll(row)) {
                val attrs = m.groupValues[1]
                val inner = m.groupValues[2]
                while (occupied.contains("$r:$c")) c++
                val rowspan = intAttribute("rowspan", attrs) ?: 1
                val colspan = intAttribute("colspan", attrs) ?: 1
                for (dr in 0 until rowspan) {
                    for (dc in 0 until colspan) {
                        ensure(r + dr, c + dc)
                        occupied.add("${r + dr}:${c + dc}")
                        if (dr == 0 && dc == 0) {
                            texts[r][c] = plainText(inner)
                            inners[r][c] = inner
                        }
                    }
                }
                c += colspan
            }
        }

        val dayColumn = mutableMapOf<Int, Int>()
        val dayNames = listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日")
        for (r in 0 until minOf(texts.size, 3)) {
            for ((c, t) in texts[r].withIndex()) {
                val idx = dayNames.indexOf(t)
                if (idx >= 0) dayColumn[c] = idx + 1
            }
        }

        val courses = mutableListOf<ParsedCourse>()
        for (r in texts.indices) {
            for (c in texts[r].indices) {
                val inner = inners[r][c]
                val day = dayColumn[c] ?: continue
                if (!inner.contains("font-weight")) continue
                for (m in divBlockRegex.findAll(inner)) {
                    parseBlock(m.groupValues[1], day)?.let { courses.add(it) }
                }
            }
        }

        val head = texts.firstOrNull()?.joinToString(" ").orEmpty()
        return ParsedGrid(
            courses = courses,
            studentNo = capture("学号：\\s*([A-Za-z0-9]+)", head),
            studentName = capture("姓名：\\s*([^\\s]+)", head),
            className = capture("所在班级：\\s*([^\\s]+)", head)
        )
    }

    private fun parseBlock(block: String, day: Int): ParsedCourse? {
        val parts = if (brRegex.containsMatchIn(block)) block.split(brRegex) else listOf(block)
        val cleaned = parts.map(::plainText).filter { it.isNotEmpty() }
        val name = cleaned.firstOrNull()?.takeIf { it.isNotEmpty() } ?: return null

        var weeksText = ""
        var periods = emptyList<Int>()
        var room: String? = null

        for (i in 1 until cleaned.size) {
            val part = cleaned[i]
            val m = weekPeriodRegex.find(part)
            if (m != null) {
                val a = m.groupValues[2].toIntOrNull()
                val b = m.groupValues[3].toIntOrNull()
                if (a != null && b != null && a <= b) {
                    weeksText = m.groupValues[1]
                    periods = (a..b).toList()
                    continue
                }
            }
            if (room == null && i >= 2) room = part
        }

        val first = periods.firstOrNull() ?: return null
        val last = periods.lastOrNull() ?: return null
        return ParsedCourse(
            name = name,
            teacher = cleaned.getOrNull(1).orEmpty(),
            room = room.orEmpty(),
            day = day,
            startPeriod = first,
            endPeriod = last,
            weeks = expandWeeks(weeksText)
        )
    }

    private fun expandWeeks(text: String): List<Int> {
        val set = sortedSetOf<Int>()
        for (seg in text.split(",")) {
            val s = seg.trim()
            if (s.isEmpty()) continue
            if (s.contains("-")) {
                val parts = s.split("-").mapNotNull { it.trim().toIntOrNull() }
                if (parts.size == 2 && parts[0] <= parts[1]) {
                    for (w in parts[0]..parts[1]) set.add(w)
                }
            } else {
                s.toIntOrNull()?.let { set.add(it) }
            }
        }
        return set.toList()
    }

    private fun plainText(html: String): String {
        var s = html.replace(tagRegex, " ")
        val entities = listOf(
            "&ensp;" to " ", "&nbsp;" to " ", "&emsp;" to " ",
            "&amp;" to "&", "&lt;" to "<", "&gt;" to ">",
            "&quot;" to "\"", "&#39;" to "'"
        )
        for ((k, v) in entities) s = s.replace(k, v)
        return s.replace(wsRegex, " ").trim()
    }

    private fun intAttribute(name: String, attrs: String): Int? =
        capture("$name\\s*=\\s*[\"']?(\\d+)", attrs)?.toIntOrNull()

    private fun capture(pattern: String, text: String): String? =
        Regex(pattern).find(text)?.groupValues?.getOrNull(1)
}
