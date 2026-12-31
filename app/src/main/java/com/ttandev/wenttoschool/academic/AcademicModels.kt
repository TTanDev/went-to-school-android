package com.ttandev.wenttoschool.academic

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class AppAppearance(val value: Int, val label: String) {
    SYSTEM(0, "跟随系统"),
    LIGHT(1, "浅色"),
    DARK(2, "深色");

    companion object {
        fun fromValue(v: Int): AppAppearance = entries.firstOrNull { it.value == v } ?: SYSTEM
    }
}

@Serializable
data class ClassSlot(
    val name: String,
    val teacher: String,
    val room: String,
    val day: Int,          // 1 = 周一 … 7 = 周日
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: List<Int>
) {
    val id: String get() = "$name|$day|$startPeriod|$endPeriod|$room|$teacher|$weeks"
    val length: Int get() = endPeriod - startPeriod + 1
    val courseKey: String get() = "$name|$room|$teacher"

    val weeksLabel: String
        get() {
            val sorted = weeks.sorted()
            if (sorted.isEmpty()) return ""
            val parts = mutableListOf<String>()
            var start = sorted[0]
            var prev = sorted[0]
            for (i in 1 until sorted.size) {
                val w = sorted[i]
                if (w == prev + 1) {
                    prev = w
                    continue
                }
                parts.add(if (start == prev) "$start" else "$start-$prev")
                start = w
                prev = w
            }
            parts.add(if (start == prev) "$start" else "$start-$prev")
            return parts.joinToString(",")
        }
}

@Serializable
data class Timetable(
    val term: String,
    val studentName: String,
    val studentNo: String,
    val className: String,
    val firstMondayEpochDay: Long,
    val slots: List<ClassSlot>,
    val updatedAtMillis: Long,
    val xn: String? = null,
    val xq: String? = null,
    val enrollmentDate: String? = null,
    val gender: String? = null,
    val birthday: String? = null
) {
    val firstMonday: LocalDate get() = LocalDate.ofEpochDay(firstMondayEpochDay)

    val totalWeeks: Int
        get() = max(slots.flatMap { it.weeks }.maxOrNull() ?: 16, 16)

    val maxPeriod: Int
        get() = max(slots.maxOfOrNull { it.endPeriod } ?: 10, 10)

    fun weekOf(date: LocalDate = LocalDate.now()): Int {
        val days = ChronoUnit.DAYS.between(firstMonday, date)
        return floor(days / 7.0).toInt() + 1
    }

    fun monday(ofWeek: Int): LocalDate = firstMonday.plusDays(((ofWeek - 1) * 7).toLong())

    fun slotsInWeek(week: Int): List<ClassSlot> = slots.filter { week in it.weeks }
}

data class EmptyClassroomRow(
    val label: String,
    val occupiedDays: List<Boolean>
)

data class EmptyClassroomWeek(
    val week: Int,
    val rows: List<EmptyClassroomRow>
)

data class EmptyClassroomRoom(
    val roomName: String,
    val roomType: String,
    val capacity: String,
    val weeks: List<EmptyClassroomWeek>
)

data class EmptyClassroomRoomOption(
    val code: String,
    val roomNumber: String,
    val roomName: String,
    val floor: Int
) {
    val id: String get() = code
}

@Serializable
data class HistoryTimetable(
    val termCode: String,
    val termName: String,
    val xn: String,
    val xq: String,
    val slots: List<ClassSlot>,
    val updatedAtMillis: Long
) {
    val id: String get() = termCode
    val totalWeeks: Int get() = max(slots.flatMap { it.weeks }.maxOrNull() ?: 16, 16)
    val maxPeriod: Int get() = max(slots.maxOfOrNull { it.endPeriod } ?: 10, 10)
    fun slotsInWeek(week: Int): List<ClassSlot> = slots.filter { week in it.weeks }
}

@Serializable
data class AcademicGrades(
    val terms: List<GradeTerm>,
    val overallSummary: GradeSummary? = null,
    val updatedAtMillis: Long
) {
    val allCourses: List<GradeCourse> get() = terms.flatMap { it.courses }
    val primarySummary: GradeSummary?
        get() = overallSummary ?: terms.asReversed().firstNotNullOfOrNull { it.summary }
}

@Serializable
data class GradeTerm(
    val name: String,
    val courses: List<GradeCourse>,
    val summary: GradeSummary? = null
) {
    val id: String get() = name
}

@Serializable
data class GradeCourse(
    val index: Int,
    val termName: String,
    val code: String,
    val name: String,
    val credit: Double,
    val hours: Double,
    val category: String,
    val nature: String,
    val examType: String,
    val acquireType: String,
    val score: String,
    val scoreValue: Double?,
    val earnedCredit: Double,
    val gpa: Double,
    val creditGpa: Double,
    val note: String
) {
    val id: String get() = "$termName|$index|$code|$name|$score|$nature"
    val majorCategory: String get() = category.substringBefore("/")

    val isPassing: Boolean
        get() {
            val trimmed = score.trim()
            if (trimmed.contains("不及格") || trimmed.contains("不合格") || trimmed == "缺考" || trimmed == "缓考") {
                return false
            }
            if (scoreValue != null) return scoreValue >= 60.0
            return earnedCredit > 0.0
        }

    val displayScore: String
        get() {
            val trimmed = score.trim()
            val v = trimmed.toDoubleOrNull() ?: return trimmed
            return if (abs(v.roundToInt() - v) < 0.001) {
                v.roundToInt().toString()
            } else {
                "%.1f".format(v)
            }
        }
}

@Serializable
data class GradeSummary(
    val totalCourses: Int,
    val credits: Double,
    val earnedCredits: Double,
    val earnedGpa: Double,
    val creditGpa: Double,
    val gpa: Double,
    val average: Double,
    val weighted: Double
)

@Serializable
data class JwxtDropOption(
    val code: String,
    val name: String
) {
    val id: String get() = code
}

@Serializable
data class ExamSchedule(
    val availableTerms: List<JwxtDropOption>,
    val terms: List<ExamTerm>,
    val updatedAtMillis: Long
) {
    val latestTerm: ExamTerm? get() = terms.maxByOrNull { it.xnxq }
    fun term(forXnxq: String): ExamTerm? = terms.firstOrNull { it.xnxq == forXnxq }
}

@Serializable
data class ExamTerm(
    val xnxq: String,
    val termName: String,
    val rounds: List<ExamRound>
) {
    val id: String get() = xnxq
    val allEntriesSorted: List<ExamEntry>
        get() = rounds.flatMap { it.entries }.sortedWith(
            compareBy<ExamEntry> { it.startEpochMillis == null }
                .thenBy { it.startEpochMillis ?: Long.MAX_VALUE }
                .thenBy { it.courseName }
        )
}

@Serializable
data class ExamRound(
    val xnxq: String,
    val kslc: String,
    val roundName: String,
    val entries: List<ExamEntry>,
    val rawHtml: String
) {
    val id: String get() = "$xnxq|$kslc"
}

@Serializable
data class ExamEntry(
    val xnxq: String,
    val kslc: String,
    val roundName: String,
    val courseCode: String,
    val courseName: String,
    val credit: Double,
    val startEpochMillis: Long?,
    val dateText: String,
    val week: Int?,
    val weekday: Int?,
    val startTime: String,
    val endTime: String,
    val rawTime: String,
    val timeParseFailed: Boolean,
    val campus: String,
    val building: String,
    val room: String,
    val rawLocation: String,
    val seat: String?
) {
    val id: String get() = "$xnxq|$kslc|$courseCode|$courseName|$rawTime|$rawLocation"

    val weekdayLabel: String
        get() = when (weekday) {
            1 -> "周一"
            2 -> "周二"
            3 -> "周三"
            4 -> "周四"
            5 -> "周五"
            6 -> "周六"
            7 -> "周日"
            else -> ""
        }

    val formattedLocation: String
        get() {
            val parts = listOf(campus, building, room).filter { it.isNotEmpty() }
            return if (parts.isEmpty()) rawLocation else parts.joinToString("·")
        }

    val formattedTimeLine: String
        get() {
            if (timeParseFailed) return rawTime
            val pieces = mutableListOf<String>()
            if (dateText.isNotEmpty()) pieces.add(dateText)
            if (weekdayLabel.isNotEmpty()) pieces.add(weekdayLabel)
            if (startTime.isNotEmpty() && endTime.isNotEmpty()) {
                pieces.add("$startTime–$endTime")
            }
            return if (pieces.isEmpty()) rawTime else pieces.joinToString(" ")
        }

    fun daysUntil(now: LocalDate = LocalDate.now()): Int? {
        val millis = startEpochMillis ?: return null
        val examDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        return ChronoUnit.DAYS.between(now, examDate).toInt()
    }

    fun isFinished(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val millis = startEpochMillis ?: return false
        if (dateText.isNotEmpty() && endTime.isNotEmpty()) {
            val endMillis = runCatching {
                val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd H:mm")
                LocalDateTime.parse("$dateText $endTime", fmt)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
            if (endMillis != null) return endMillis < nowMillis
        }
        val examDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return examDate.isBefore(today)
    }
}
