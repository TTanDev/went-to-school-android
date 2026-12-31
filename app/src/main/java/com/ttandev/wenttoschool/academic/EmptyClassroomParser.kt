package com.ttandev.wenttoschool.academic

class EmptyClassroomException(message: String) : Exception(message)

/**
 * 教务「公共查询 → 分教室查看空闲周次/节次」结果页解析。
 * 占用节次单元格通过 style="background-color:red" 标记，空白单元格为空闲。
 */
object EmptyClassroomParser {
    private val trRegex = Regex("<tr([^>]*)>([\\s\\S]*?)</tr>", RegexOption.IGNORE_CASE)
    private val tdRegex = Regex("<td([^>]*)>([\\s\\S]*?)</td>", RegexOption.IGNORE_CASE)
    private val weekRegex = Regex("id\\s*=\\s*[\"']?zc_(\\d+)", RegexOption.IGNORE_CASE)

    private fun clean(html: String): String {
        var s = html.replace(Regex("<[^>]+>"), "")
        val entities = mapOf(
            "&ensp;" to " ",
            "&nbsp;" to " ",
            "&emsp;" to " ",
            "&amp;" to "&",
            "&lt;" to "<",
            "&gt;" to ">",
            "&quot;" to "\"",
            "&#39;" to "'"
        )
        for ((k, v) in entities) s = s.replace(k, v)
        return s.replace(Regex("\\s+"), " ").trim()
    }

    private fun isOccupied(attrs: String): Boolean {
        val normalized = attrs.lowercase().replace(" ", "")
        return normalized.contains("background-color:red") || normalized.contains("background:red")
    }

    fun parse(html: String): EmptyClassroomRoom {
        var roomName = ""
        var roomType = ""
        var capacity = ""
        val weeksMap = sortedMapOf<Int, MutableList<EmptyClassroomRow>>()

        rowLoop@ for (tr in trRegex.findAll(html)) {
            val attrs = tr.groupValues[1]
            val inner = tr.groupValues[2]
            val cells = tdRegex.findAll(inner)
                .map { it.groupValues[1] to it.groupValues[2] }
                .toList()
            if (cells.isEmpty()) continue

            val weekNumber = weekRegex.find(attrs)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val periodCells: List<Pair<String, String>>
            if (weekNumber != null && cells.size >= 12) {
                val name = clean(cells[0].second)
                val type = clean(cells[1].second)
                val cap = clean(cells[2].second)
                if (roomName.isEmpty()) {
                    roomName = name
                    roomType = type
                    capacity = cap
                } else if (name != roomName) {
                    if (weeksMap.isNotEmpty()) break@rowLoop
                    roomName = name
                    roomType = type
                    capacity = cap
                }
                periodCells = cells.drop(4)
            } else {
                if (cells.size < 8) continue
                val firstText = clean(cells[0].second)
                if (firstText == "节次" || firstText.contains("教室名称") || firstText.contains("星期")) continue
                periodCells = cells
            }

            if (periodCells.size < 8) continue
            val label = clean(periodCells[0].second)
            if (label.isEmpty() || label == "节次") continue
            val dayCells = periodCells.drop(1).take(7)
            if (dayCells.size != 7) continue
            val occupied = dayCells.map { isOccupied(it.first) }
            val week = weekNumber ?: (weeksMap.keys.maxOrNull() ?: 1)
            weeksMap.getOrPut(week) { mutableListOf() }.add(EmptyClassroomRow(label, occupied))
        }

        if (roomName.isEmpty() || weeksMap.isEmpty()) {
            throw EmptyClassroomException("未查询到该教室的空闲节次数据")
        }
        val weeks = weeksMap.map { (week, rows) -> EmptyClassroomWeek(week, rows) }
            .filter { it.rows.isNotEmpty() }
        if (weeks.isEmpty()) throw EmptyClassroomException("未查询到该教室的空闲节次数据")
        return EmptyClassroomRoom(roomName, roomType, capacity, weeks)
    }
}

/** 解析教务教室完整名：楼房+房号+[可容纳人数]+[房名]，去掉重复楼房并提取楼层 */
object EmptyClassroomRoomNameParser {
    private val bracketRegex = Regex("\\[([^\\]]*)\\]")
    private val numberRegex = Regex("([A-Za-z]?\\d{1,4}[A-Za-z]?(?:\\s*[-—–－]\\s*\\d{1,3})?)\\s*(（[^）]*）|\\([^)]*\\))?\\s*$")
    private val buildingPrefixRegex = Regex("^.*(?:楼|馆|院|中心|堂)")

    private fun sortKeys(roomNumber: String): Pair<Int, Int> {
        val leading = roomNumber.takeWhile { it.isDigit() }
        val primary = leading.toIntOrNull()
            ?: roomNumber.filter(Char::isDigit).toIntOrNull()
            ?: Int.MAX_VALUE
        val secondary = roomNumber.drop(leading.length).filter(Char::isDigit).toIntOrNull() ?: 0
        return primary to secondary
    }

    fun parse(options: List<JwxtDropOption>): List<EmptyClassroomRoomOption> =
        options.map(::parseOne).sortedWith(
            compareByDescending<EmptyClassroomRoomOption> { it.floor }
                .thenBy { sortKeys(it.roomNumber).first }
                .thenBy { sortKeys(it.roomNumber).second }
                .thenBy { it.roomNumber }
        )

    private fun parseOne(option: JwxtDropOption): EmptyClassroomRoomOption {
        val raw = option.name.trim()
        val metas = bracketRegex.findAll(raw).map { it.groupValues[1].trim() }.toList()
        val roomName = metas.lastOrNull { it.isNotEmpty() && it.toIntOrNull() == null }.orEmpty()
        val stripped = raw.replace(bracketRegex, "").trim()
        val match = numberRegex.find(stripped)
        if (match != null) {
            val normalizedBase = match.groupValues[1]
                .replace(Regex("\\s*[-—–－]\\s*"), "-")
            val number = normalizedBase + match.groupValues.getOrNull(2).orEmpty()
            val mainDigits = normalizedBase.substringBefore("-").filter(Char::isDigit)
            val floor = if (mainDigits.length >= 3) mainDigits.dropLast(2).toIntOrNull() ?: 0 else 0
            val name = if (roomName == number) "" else roomName
            return EmptyClassroomRoomOption(option.code, number, name, floor)
        }
        val suffix = stripped.replace(buildingPrefixRegex, "").trim().ifEmpty { stripped }
        val name = if (roomName.isEmpty() || roomName == suffix) "" else roomName
        return EmptyClassroomRoomOption(option.code, suffix, name, 0)
    }
}
