package com.ttandev.wenttoschool.academic

/**
 * 作息时间的唯一来源（App 与小组件共用）。
 * 每节 40 分钟，小课间 10 分钟，大课间 20 分钟；
 * 上午 08:40 / 下午 14:30 / 晚上 19:30 开始，半天内第 2、4 节后放大课间。
 */
object PeriodSchedule {
    data class Slot(val start: Int, val end: Int) {
        val startLabel: String get() = label(start)
        val endLabel: String get() = label(end)
        val range: String get() = "$startLabel–$endLabel"
    }

    const val PERIOD_LENGTH = 40
    const val SMALL_BREAK = 10
    const val BIG_BREAK = 20

    private val sessions = listOf(
        (8 * 60 + 40) to 4,   // 上午 1-4 节
        (14 * 60 + 30) to 4,  // 下午 5-8 节
        (19 * 60 + 30) to 3   // 晚上 9-11 节
    )

    val all: List<Slot> = buildList {
        for ((start, count) in sessions) {
            var cursor = start
            for (index in 0 until count) {
                add(Slot(cursor, cursor + PERIOD_LENGTH))
                if (index < count - 1) {
                    cursor += PERIOD_LENGTH + if (index % 2 == 1) BIG_BREAK else SMALL_BREAK
                }
            }
        }
    }

    /** 第 n 节（1 起）；越界返回 null */
    fun slot(index: Int): Slot? = all.getOrNull(index - 1)

    fun label(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

    /** 第 from 节开始 ~ 第 to 节结束，如 08:40–10:10 */
    fun range(from: Int, to: Int): String {
        val a = slot(from) ?: return ""
        val b = slot(to) ?: return ""
        return "${label(a.start)}–${label(b.end)}"
    }
}
