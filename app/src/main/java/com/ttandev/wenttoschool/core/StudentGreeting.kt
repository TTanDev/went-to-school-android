package com.ttandev.wenttoschool.core

import java.time.LocalTime

/**
 * 「我的」页个性化问候：
 * - 自动识别常见复姓（如欧阳、诸葛、司马等）与少数民族/带间隔号特殊姓名，避免截断失礼
 * - 按精准时段生成问候语（00:00–06:00 特别提示「祝你有个好梦」）
 */
object StudentGreeting {
    private val compoundSurnames = listOf(
        "爱新觉罗", "叶赫那拉", "赫舍里", "钮祜禄", "那拉氏",
        "欧阳", "太史", "端木", "上官", "司马", "东方", "独孤", "南宫", "万俟", "闻人",
        "夏侯", "诸葛", "尉迟", "公羊", "赫连", "澹台", "皇甫", "宗政", "濮阳", "公冶",
        "太叔", "申屠", "公孙", "慕容", "仲孙", "钟离", "长孙", "宇文", "司徒", "鲜于",
        "司空", "闾丘", "子车", "亓官", "司寇", "巫马", "公西", "颛孙", "壤驷", "公良",
        "漆雕", "乐正", "宰父", "谷梁", "拓跋", "夹谷", "轩辕", "令狐", "段干", "百里",
        "呼延", "东郭", "南门", "羊舌", "微生", "公户", "公玉", "公仪", "梁丘", "公仲",
        "公上", "公门", "公山", "公坚", "左丘", "公伯", "西门", "公祖", "第五", "公乘",
        "贯丘", "公皙", "南荣", "东里", "东宫", "仲长", "子书", "子桑", "即墨", "达奚",
        "褚师", "完颜", "纳兰", "贺兰"
    )

    private val sepRegex = Regex("[·•‧・.\\s-]+")

    data class Greeting(val text: String, val isNight: Boolean)

    fun make(studentName: String?, time: LocalTime = LocalTime.now()): Greeting {
        val salutation = extractSalutation(studentName)
        val (phrase, isNight) = timeGreeting(time)
        return Greeting("$salutation，$phrase", isNight)
    }

    fun extractSalutation(rawName: String?): String {
        var name = rawName?.trim().orEmpty()
        if (name.isEmpty()) return "同学"
        val parenIdx = name.indexOfFirst { it == '(' || it == '（' }
        if (parenIdx >= 0) name = name.substring(0, parenIdx).trim()
        if (name.isEmpty()) return "同学"

        // 1. 含间隔号 / 空格（如少数民族姓名或英文名）
        if (sepRegex.containsMatchIn(name)) {
            val first = name.split(sepRegex).firstOrNull { it.isNotEmpty() }.orEmpty()
            return when {
                isPureCjk(first) && first.length in 1..4 -> "${first}同学"
                isPureLatin(first) && first.length in 1..12 -> "${first}同学"
                else -> "同学"
            }
        }

        // 2. 纯中文姓名
        if (isPureCjk(name)) {
            if (name.length >= 5) return "同学"
            if (name.length >= 3) {
                val matched = compoundSurnames.firstOrNull { name.startsWith(it) && name.length > it.length }
                if (matched != null) return "${matched}同学"
            }
            return if (name.length >= 2) "${name.first()}同学" else "同学"
        }

        // 3. 纯拉丁字母短名
        if (isPureLatin(name) && name.length in 1..12) return "${name}同学"
        return "同学"
    }

    /**
     * 时段划分：
     * - 06:00–11:30：早上好
     * - 11:30–13:00：中午好
     * - 13:00–20:00：下午好
     * - 20:00–24:00：晚上好
     * - 00:00–06:00：祝你有个好梦
     */
    fun timeGreeting(time: LocalTime = LocalTime.now()): Pair<String, Boolean> {
        val totalMinutes = time.hour * 60 + time.minute
        return when (totalMinutes) {
            in 360 until 690 -> "早上好" to false
            in 690 until 780 -> "中午好" to false
            in 780 until 1200 -> "下午好" to false
            in 1200 until 1440 -> "晚上好" to true
            else -> "祝你有个好梦" to true
        }
    }

    private fun isPureCjk(s: String): Boolean = s.isNotEmpty() && s.all { ch ->
        val c = ch.code
        c in 0x4E00..0x9FFF || c in 0x3400..0x4DBF || c in 0xF900..0xFAFF
    }

    private fun isPureLatin(s: String): Boolean = s.isNotEmpty() && s.all { ch ->
        ch in 'A'..'Z' || ch in 'a'..'z'
    }
}
