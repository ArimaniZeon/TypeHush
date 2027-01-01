package com.typehush.writer.domain

import com.typehush.writer.data.model.DailyWritingRecord
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class DailyWritingSummary(
    val todayDateKey: String,
    val todayNetWords: Int,
    val todayGrossAdded: Int,
    val dailyGoal: Int,
    val goalProgressFraction: Float,
    val goalReached: Boolean,
    val streakDays: Int,
    val last7Days: List<DailyWritingRecord>
)

/**
 * Pure domain tracker for daily writing output, streak calculation, and 7-day history charts.
 * Stores up to [MAX_HISTORY_DAYS] daily buckets keyed by ISO date (`yyyy-MM-dd`).
 */
object DailyWordCountTracker {

    const val DEFAULT_DAILY_GOAL = 2000
    const val MIN_DAILY_GOAL = 100
    const val MAX_DAILY_GOAL = 50_000
    const val MAX_HISTORY_DAYS = 60
    val PRESET_DAILY_GOALS = listOf(500, 1000, 2000, 3000, 5000)

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun todayKey(today: LocalDate = LocalDate.now()): String = today.format(dateFormatter)

    /**
     * Applies a word-count delta from a single document edit onto [history] for [dateKey],
     * tracking both net change and gross newly written words, and pruning entries older than
     * [MAX_HISTORY_DAYS].
     */
    fun recordDelta(
        history: Map<String, DailyWritingRecord>,
        deltaWords: Int,
        dateKey: String = todayKey()
    ): Map<String, DailyWritingRecord> {
        if (deltaWords == 0) return history
        val existing = history[dateKey] ?: DailyWritingRecord(dateKey = dateKey)
        val updatedRecord = existing.copy(
            netWordsDelta = existing.netWordsDelta + deltaWords,
            grossWordsAdded = existing.grossWordsAdded + if (deltaWords > 0) deltaWords else 0
        )
        val merged = history.toMutableMap()
        merged[dateKey] = updatedRecord
        if (merged.size <= MAX_HISTORY_DAYS) return merged
        return merged.entries
            .sortedByDescending { it.key }
            .take(MAX_HISTORY_DAYS)
            .associate { it.key to it.value }
    }

    /**
     * Builds the display summary for today, including goal progress, consecutive writing streak,
     * and an ordered 7-day list (oldest -> today) for charting.
     */
    fun summarize(
        history: Map<String, DailyWritingRecord>,
        dailyGoal: Int,
        today: LocalDate = LocalDate.now()
    ): DailyWritingSummary {
        val safeGoal = dailyGoal.coerceIn(MIN_DAILY_GOAL, MAX_DAILY_GOAL)
        val todayStr = todayKey(today)
        val todayRec = history[todayStr]
        val todayNet = (todayRec?.netWordsDelta ?: 0).coerceAtLeast(0)
        val todayGross = (todayRec?.grossWordsAdded ?: 0).coerceAtLeast(0)
        val effectiveCount = if (todayNet > 0) todayNet else todayGross
        val progress = (effectiveCount.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1f)

        val last7 = (6 downTo 0).map { daysAgo ->
            val key = today.minusDays(daysAgo.toLong()).format(dateFormatter)
            history[key] ?: DailyWritingRecord(dateKey = key)
        }

        // Consecutive writing streak: count backwards from today (or yesterday if user hasn't started today yet)
        var streak = 0
        val hasWrittenToday = isActiveWritingDay(history[todayStr])
        var cursor = if (hasWrittenToday) today else today.minusDays(1)
        while (streak < MAX_HISTORY_DAYS) {
            val rec = history[cursor.format(dateFormatter)]
            if (isActiveWritingDay(rec)) {
                streak++
                cursor = cursor.minusDays(1)
            } else {
                break
            }
        }

        return DailyWritingSummary(
            todayDateKey = todayStr,
            todayNetWords = todayNet,
            todayGrossAdded = todayGross,
            dailyGoal = safeGoal,
            goalProgressFraction = progress,
            goalReached = effectiveCount >= safeGoal,
            streakDays = streak,
            last7Days = last7
        )
    }

    private fun isActiveWritingDay(record: DailyWritingRecord?): Boolean {
        if (record == null) return false
        return record.netWordsDelta > 0 || record.grossWordsAdded > 0
    }
}
