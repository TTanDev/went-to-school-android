package com.ttandev.wenttoschool.shower

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * 1:1 移植 iOS ChargeEstimator + SpendingAnalytics：
 * - 30 天样本窗口，剔除 0.03 最低起扣单
 * - 合法时长 15s..3600s（过滤空转与室友代上传的批量补录）
 * - 中位数 0.45x..2.4x 抗污染区间过滤
 * - 近 7 天样本权重 ×3 加权平均，反推每分钟预估扣费
 */
object ChargeEstimator {
    const val MINIMUM_CHARGE = 0.03
    const val WINDOW_DAYS = 30
    const val RECENT_DAYS = 7
    const val RECENT_WEIGHT = 3.0

    data class EstimatedRate(
        val perSecond: Double,
        val sampleCount: Int,
        val recentCount: Int,
        val sampleSeconds: Int,
        val discarded: Int
    ) {
        val perMinute: Double get() = perSecond * 60.0
    }

    private val formats = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    )

    fun parseBillTimeMillis(raw: String?): Long {
        val s = raw?.trim()?.take(19)?.replace("T", " ") ?: return 0L
        if (s.length < 16) return 0L
        for (fmt in formats) {
            val ms = runCatching {
                LocalDateTime.parse(s, fmt)
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }.getOrNull()
            if (ms != null) return ms
        }
        return 0L
    }

    fun rawDurationSeconds(bill: BillDTO): Int? {
        val startMs = parseBillTimeMillis(bill.effectiveDate)
        val endMs = parseBillTimeMillis(bill.uploadDate)
        if (startMs <= 0L || endMs <= startMs) return null
        return ((endMs - startMs) / 1000L).toInt()
    }

    fun validDurationSeconds(bill: BillDTO): Int? {
        val raw = rawDurationSeconds(bill) ?: return null
        return if (raw in 15..3600) raw else null
    }

    fun estimate(bills: List<BillDTO>, today: LocalDate = LocalDate.now()): EstimatedRate? {
        val windowStart = today.minusDays((WINDOW_DAYS - 1).toLong())
        val zone = ZoneId.systemDefault()

        data class Sample(val amount: Double, val seconds: Int, val day: LocalDate)
        val candidates = mutableListOf<Sample>()

        for (bill in bills) {
            val ms = parseBillTimeMillis(bill.effectiveDate)
            if (ms <= 0L) continue
            val day = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
            if (day.isBefore(windowStart) || day.isAfter(today)) continue

            val amount = bill.yuan ?: continue
            if (!amount.isFinite() || amount <= 0.0) continue
            if (abs(amount - MINIMUM_CHARGE) < 0.0005) continue

            val duration = validDurationSeconds(bill) ?: continue
            candidates.add(Sample(amount, duration, day))
        }
        if (candidates.isEmpty()) return null

        // 中位数抗污染过滤 [0.45x, 2.4x]
        val perBill = candidates.map { it.amount / it.seconds.toDouble() }
        val sorted = perBill.sorted()
        val median = sorted[sorted.size / 2]
        val kept = candidates.filterIndexed { idx, _ ->
            val r = perBill[idx]
            r >= median * 0.45 && r <= median * 2.4
        }
        val used = if (kept.isEmpty()) candidates else kept

        fun weight(day: LocalDate): Double {
            val daysAgo = ChronoUnit.DAYS.between(day, today)
            return if (daysAgo in 0 until RECENT_DAYS) RECENT_WEIGHT else 1.0
        }

        val totalWeight = used.sumOf { weight(it.day) }
        val weightedMoney = used.sumOf { it.amount * weight(it.day) }
        val weightedSeconds = used.sumOf { it.seconds.toDouble() * weight(it.day) }
        if (weightedSeconds < 60.0 || totalWeight <= 0.0) return null

        val perSecond = weightedMoney / weightedSeconds
        if (!perSecond.isFinite() || perSecond <= 0.0) return null

        val recentCount = used.count { weight(it.day) > 1.0 }
        return EstimatedRate(
            perSecond = perSecond,
            sampleCount = used.size,
            recentCount = recentCount,
            sampleSeconds = used.sumOf { it.seconds },
            discarded = candidates.size - used.size
        )
    }

    /** 正在洗澡时的实时预估扣费（按 5 秒步进取整） */
    fun liveFeeText(elapsedSeconds: Int, perSecond: Double): String {
        val bucketed = (elapsedSeconds.coerceAtLeast(0) / 5) * 5
        return "≈¥%.2f".format(perSecond * bucketed)
    }
}

enum class TrendRange(val label: String) {
    LAST_7_DAYS("7天"),
    THIS_MONTH("本月")
}

data class DailySpendPoint(
    val date: LocalDate,
    val amount: Double,
    val count: Int
)

data class SpendingSummary(
    val points: List<DailySpendPoint>,
    val total: Double,
    val count: Int,
    val average: Double
)

object SpendingAnalytics {
    fun summarize(
        bills: List<BillDTO>,
        range: TrendRange,
        today: LocalDate = LocalDate.now()
    ): SpendingSummary {
        val start = when (range) {
            TrendRange.LAST_7_DAYS -> today.minusDays(6)
            TrendRange.THIS_MONTH -> today.withDayOfMonth(1)
        }
        val zone = ZoneId.systemDefault()
        val byDay = mutableMapOf<LocalDate, Pair<Double, Int>>()
        data class AvgCandidate(val amount: Double, val seconds: Int)
        val avgCandidates = mutableListOf<AvgCandidate>()

        for (b in bills) {
            val ms = ChargeEstimator.parseBillTimeMillis(b.effectiveDate)
            if (ms <= 0L) continue
            val day = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
            if (day.isBefore(start) || day.isAfter(today)) continue
            val amount = b.yuan ?: continue
            if (!amount.isFinite() || amount < 0.0) continue
            val cur = byDay[day] ?: (0.0 to 0)
            byDay[day] = (cur.first + amount) to (cur.second + 1)

            // 预估扣费同款有效单过滤：金额 > 0、剔除 0.03 最低起扣、合法时长 15s..3600s
            if (amount > 0.0 && abs(amount - ChargeEstimator.MINIMUM_CHARGE) >= 0.0005) {
                val duration = ChargeEstimator.validDurationSeconds(b)
                if (duration != null) {
                    avgCandidates.add(AvgCandidate(amount, duration))
                }
            }
        }

        val points = mutableListOf<DailySpendPoint>()
        var cursor = start
        while (!cursor.isAfter(today)) {
            val v = byDay[cursor] ?: (0.0 to 0)
            points.add(DailySpendPoint(cursor, v.first, v.second))
            cursor = cursor.plusDays(1)
        }

        val total = points.sumOf { it.amount }
        val count = points.sumOf { it.count }

        // 单次平均：套用中位数 [0.45x, 2.4x] 单价抗污染过滤
        val average = if (avgCandidates.isEmpty()) {
            0.0
        } else {
            val perBill = avgCandidates.map { it.amount / it.seconds.toDouble() }
            val median = perBill.sorted()[perBill.size / 2]
            val kept = avgCandidates.filterIndexed { idx, _ ->
                val r = perBill[idx]
                r >= median * 0.45 && r <= median * 2.4
            }
            val used = if (kept.isEmpty()) avgCandidates else kept
            used.sumOf { it.amount } / used.size.toDouble()
        }

        return SpendingSummary(
            points = points,
            total = total,
            count = count,
            average = average
        )
    }

    fun axisIndices(size: Int, maxLabels: Int = 5): List<Int> {
        if (size <= 0 || maxLabels <= 0) return emptyList()
        if (maxLabels == 1) return listOf(0)
        if (size <= maxLabels) return listOf(0, size / 2, size - 1).distinct().sorted()
        val step = (size - 1).toDouble() / (maxLabels - 1).toDouble()
        return (0 until maxLabels).map { (it * step).toInt() }.distinct()
    }
}
