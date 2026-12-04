package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.local.entity.BlockRunEntity
import java.util.Calendar
import java.util.TimeZone

data class StreakSummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalCompletedBlocks: Int = 0,
    val completedTodayBlocks: Int = 0
)

/**
 * Pure-Kotlin streak algorithm based on completed [BlockRunEntity] records
 * (`ATTENDED` or `PARTLY`). If no blocks are completed, streak is 0.
 */
object StreakCalculator {

    fun calculate(
        runs: List<BlockRunEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        sessions: List<com.focusforge.app.data.model.Session> = emptyList(),
        deepWorkBlockIds: Set<Long>? = null,
        activityLogDates: Set<String> = emptySet()
    ): StreakSummary {
        val completedRuns = runs.filter {
            val isQualifiedRun = if (deepWorkBlockIds != null) {
                val lasted15Min = it.endedAt != null && (it.endedAt - it.startedAt) >= 15 * 60_000L
                it.blockId in deepWorkBlockIds &&
                    (it.attendance == BlockAttendance.ATTENDED.name ||
                        (it.attendance == BlockAttendance.PARTLY.name && lasted15Min) ||
                        (lasted15Min && it.attendance != BlockAttendance.NOT_ATTENDED.name))
            } else {
                it.attendance == BlockAttendance.ATTENDED.name ||
                    it.attendance == BlockAttendance.PARTLY.name ||
                    it.endedAt != null
            }
            !it.deleted &&
                it.attendance != BlockAttendance.NOT_ATTENDED.name &&
                isQualifiedRun
        }

        if (completedRuns.isEmpty() && activityLogDates.isEmpty()) {
            return StreakSummary()
        }

        val completedDates = completedRuns.map { it.date }.toSet() + activityLogDates
        val todayKey = ActivityProgressCalculator.dateKey(nowMillis, timeZone)
        val todayCount = completedRuns.count { it.date == todayKey }

        // Current streak: start from today if completed today, else yesterday
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (todayKey !in completedDates) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        var currentStreak = 0
        while (ActivityProgressCalculator.dateKey(cal.timeInMillis, timeZone) in completedDates) {
            currentStreak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        // Longest streak across all recorded dates
        val sortedDates = completedDates.sorted()
        var longest = 0
        var runLen = 0
        var prevDateKey: String? = null
        for (dateStr in sortedDates) {
            if (prevDateKey != null && isNextDay(prevDateKey, dateStr, timeZone)) {
                runLen++
            } else {
                runLen = 1
            }
            if (runLen > longest) longest = runLen
            prevDateKey = dateStr
        }

        return StreakSummary(
            currentStreakDays = currentStreak,
            longestStreakDays = longest,
            totalCompletedBlocks = completedRuns.size,
            completedTodayBlocks = todayCount
        )
    }

    private fun isNextDay(prev: String, curr: String, timeZone: TimeZone): Boolean {
        val parts = prev.split("-")
        if (parts.size != 3) return false
        val cal = Calendar.getInstance(timeZone).apply {
            set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }
        return ActivityProgressCalculator.dateKey(cal.timeInMillis, timeZone) == curr
    }
}
