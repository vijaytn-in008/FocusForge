package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.TimeBlockEntity
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

data class DayBlockSegment(
    val block: TimeBlockEntity,
    val startMinute: Int,
    val endMinute: Int,
    val isOvernightContinuation: Boolean = false
)

/**
 * Pure-Kotlin scheduling engine for recurring weekly [TimeBlockEntity] schedules,
 * including overnight spans (where [TimeBlockEntity.endMinuteOfDay] < [TimeBlockEntity.startMinuteOfDay]).
 * ISO-8601 day convention: 1 = Monday .. 7 = Sunday.
 */
@Singleton
class OccurrenceEngine @Inject constructor() {

    fun parseDays(daysOfWeek: String): Set<Int> {
        return daysOfWeek.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
    }

    fun formatDays(days: Set<Int>): String {
        return days.filter { it in 1..7 }.sorted().joinToString(",")
    }

    fun isoDayOfWeek(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
    }

    fun minuteOfDay(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    fun activeBlockNow(
        blocks: List<TimeBlockEntity>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): TimeBlockEntity? {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val todayIso = calendarDayToIso(cal.get(Calendar.DAY_OF_WEEK))
        val todayDateKey = ActivityProgressCalculator.dateKey(nowMillis, timeZone)
        val yesterdayIso = prevIsoDay(todayIso)
        val minuteNow = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val activeBlocks = blocks.filter { it.isEnabled && !it.deleted && it.startMinuteOfDay != it.endMinuteOfDay }

        // 1. Check blocks starting today (respecting temporary specificDate if set)
        val todayMatch = activeBlocks.firstOrNull { block ->
            val matchesToday = if (block.specificDate != null) {
                block.specificDate == todayDateKey
            } else {
                todayIso in parseDays(block.daysOfWeek)
            }
            if (!matchesToday) return@firstOrNull false
            if (block.isOvernight) {
                minuteNow >= block.startMinuteOfDay
            } else {
                minuteNow >= block.startMinuteOfDay && minuteNow < block.endMinuteOfDay
            }
        }
        if (todayMatch != null) return todayMatch

        // 2. Check overnight spillover from yesterday
        val yesterdayDateKey = ActivityProgressCalculator.dateKey(nowMillis - 24 * 60 * 60_000L, timeZone)
        return activeBlocks.firstOrNull { block ->
            val matchesYesterday = if (block.specificDate != null) {
                block.specificDate == yesterdayDateKey
            } else {
                yesterdayIso in parseDays(block.daysOfWeek)
            }
            block.isOvernight &&
                matchesYesterday &&
                minuteNow < block.endMinuteOfDay
        }
    }

    /**
     * Returns the earliest upcoming transition timestamp (either a block start or a block end)
     * strictly after [nowMillis] within the next 7 days, or null if no enabled blocks exist.
     */
    fun nextTransition(
        blocks: List<TimeBlockEntity>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val enabled = blocks.filter { it.isEnabled && !it.deleted && it.startMinuteOfDay != it.endMinuteOfDay }
        if (enabled.isEmpty()) return null

        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var earliest: Long? = null

        // Check overnight end spillover from yesterday into today
        val todayIso = calendarDayToIso(baseCal.get(Calendar.DAY_OF_WEEK))
        val yesterdayIso = prevIsoDay(todayIso)
        val todayStartMillis = baseCal.timeInMillis
        for (block in enabled) {
            if (block.isOvernight && yesterdayIso in parseDays(block.daysOfWeek)) {
                val endMillis = todayStartMillis + block.endMinuteOfDay * 60_000L
                if (endMillis > nowMillis && (earliest == null || endMillis < earliest)) {
                    earliest = endMillis
                }
            }
        }

        for (dayOffset in 0..7) {
            val dayCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val isoDay = calendarDayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
            val dayStartMillis = dayCal.timeInMillis

            for (block in enabled) {
                if (isoDay !in parseDays(block.daysOfWeek)) continue
                val startMillis = dayStartMillis + block.startMinuteOfDay * 60_000L
                val endMillis = if (block.isOvernight) {
                    dayStartMillis + (1440 + block.endMinuteOfDay) * 60_000L
                } else {
                    dayStartMillis + block.endMinuteOfDay * 60_000L
                }

                if (startMillis > nowMillis && (earliest == null || startMillis < earliest)) {
                    earliest = startMillis
                }
                if (endMillis > nowMillis && (earliest == null || endMillis < earliest)) {
                    earliest = endMillis
                }
            }
            if (earliest != null) {
                return earliest
            }
        }
        return earliest
    }

    /**
     * Returns the next upcoming block and its start timestamp strictly after [nowMillis],
     * searching up to 7 days ahead.
     */
    fun nextUpcomingBlock(
        blocks: List<TimeBlockEntity>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<TimeBlockEntity, Long>? {
        val enabled = blocks.filter { it.isEnabled && !it.deleted && it.startMinuteOfDay != it.endMinuteOfDay }
        if (enabled.isEmpty()) return null

        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var bestBlock: TimeBlockEntity? = null
        var bestStartMillis: Long? = null

        for (dayOffset in 0..7) {
            val dayCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val isoDay = calendarDayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
            val dayStartMillis = dayCal.timeInMillis

            for (block in enabled) {
                if (isoDay !in parseDays(block.daysOfWeek)) continue
                val startMillis = dayStartMillis + block.startMinuteOfDay * 60_000L
                if (startMillis > nowMillis && (bestStartMillis == null || startMillis < bestStartMillis)) {
                    bestStartMillis = startMillis
                    bestBlock = block
                }
            }
            if (bestBlock != null && bestStartMillis != null) {
                return bestBlock to bestStartMillis
            }
        }
        return null
    }

    fun blocksForDay(
        blocks: List<TimeBlockEntity>,
        isoDayOfWeek: Int,
        targetDateKey: String? = null
    ): List<TimeBlockEntity> {
        val yesterdayIso = prevIsoDay(isoDayOfWeek)
        return blocks
            .filter { !it.deleted }
            .filter { block ->
                if (block.specificDate != null) {
                    targetDateKey != null && block.specificDate == targetDateKey
                } else {
                    if (targetDateKey != null && block.createdAt > 0L) {
                        val createdKey = ActivityProgressCalculator.dateKey(block.createdAt)
                        if (targetDateKey < createdKey) return@filter false
                    }
                    val days = parseDays(block.daysOfWeek)
                    isoDayOfWeek in days || (block.isOvernight && yesterdayIso in days)
                }
            }
            .sortedBy { it.startMinuteOfDay }
    }

    /**
     * Returns visual segments for [isoDayOfWeek], splitting overnight blocks into evening
     * ([start..1440)) and next-morning spillover ([0..end)).
     */
    fun segmentsForDay(
        blocks: List<TimeBlockEntity>,
        isoDayOfWeek: Int,
        targetDateKey: String? = null
    ): List<DayBlockSegment> {
        val yesterdayIso = prevIsoDay(isoDayOfWeek)
        val result = mutableListOf<DayBlockSegment>()
        for (block in blocks) {
            if (block.deleted) continue
            if (block.specificDate != null) {
                if (targetDateKey != null && block.specificDate == targetDateKey) {
                    if (block.isOvernight) {
                        result.add(DayBlockSegment(block, block.startMinuteOfDay, 1440, isOvernightContinuation = false))
                    } else {
                        result.add(DayBlockSegment(block, block.startMinuteOfDay, block.endMinuteOfDay, isOvernightContinuation = false))
                    }
                }
                continue
            }
            if (targetDateKey != null && block.createdAt > 0L) {
                val createdKey = ActivityProgressCalculator.dateKey(block.createdAt)
                if (targetDateKey < createdKey) continue
            }
            val days = parseDays(block.daysOfWeek)
            if (isoDayOfWeek in days) {
                if (block.isOvernight) {
                    result.add(DayBlockSegment(block, block.startMinuteOfDay, 1440, isOvernightContinuation = false))
                } else {
                    result.add(DayBlockSegment(block, block.startMinuteOfDay, block.endMinuteOfDay, isOvernightContinuation = false))
                }
            }
            if (block.isOvernight && yesterdayIso in days && block.endMinuteOfDay > 0) {
                result.add(DayBlockSegment(block, 0, block.endMinuteOfDay, isOvernightContinuation = true))
            }
        }
        return result.sortedBy { it.startMinute }
    }

    /**
     * Returns the first overlapping enabled block in [existing] for [candidate], or null if none.
     * Handles overnight blocks cleanly by expanding per-day segments.
     */
    fun findOverlap(
        candidate: TimeBlockEntity,
        existing: List<TimeBlockEntity>
    ): TimeBlockEntity? {
        if (!candidate.isEnabled || candidate.deleted) return null
        val candSegments = expandToDaySegments(candidate)
        if (candSegments.isEmpty()) return null

        return existing.firstOrNull { other ->
            if (other.id != 0L && other.id == candidate.id) return@firstOrNull false
            if (!other.isEnabled || other.deleted) return@firstOrNull false
            val otherSegments = expandToDaySegments(other)
            candSegments.any { (day1, s1, e1) ->
                otherSegments.any { (day2, s2, e2) ->
                    day1 == day2 && s1 < e2 && s2 < e1
                }
            }
        }
    }

    fun hasOverlap(candidate: TimeBlockEntity, existing: List<TimeBlockEntity>): Boolean {
        return findOverlap(candidate, existing) != null
    }

    private fun expandToDaySegments(block: TimeBlockEntity): List<Triple<Int, Int, Int>> {
        val days = parseDays(block.daysOfWeek)
        val out = mutableListOf<Triple<Int, Int, Int>>()
        for (d in days) {
            if (block.isOvernight) {
                out.add(Triple(d, block.startMinuteOfDay, 1440))
                if (block.endMinuteOfDay > 0) {
                    out.add(Triple(nextIsoDay(d), 0, block.endMinuteOfDay))
                }
            } else if (block.endMinuteOfDay > block.startMinuteOfDay) {
                out.add(Triple(d, block.startMinuteOfDay, block.endMinuteOfDay))
            }
        }
        return out
    }

    companion object {
        fun calendarDayToIso(calendarDayOfWeek: Int): Int {
            return if (calendarDayOfWeek == Calendar.SUNDAY) 7 else calendarDayOfWeek - 1
        }

        fun prevIsoDay(isoDay: Int): Int = if (isoDay == 1) 7 else isoDay - 1

        fun nextIsoDay(isoDay: Int): Int = if (isoDay == 7) 1 else isoDay + 1
    }
}
