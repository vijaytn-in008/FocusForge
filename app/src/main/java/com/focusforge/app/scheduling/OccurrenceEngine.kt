package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.TimeBlockEntity
import java.util.Calendar
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure-Kotlin scheduling engine for recurring weekly [TimeBlockEntity] schedules.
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
        val minuteNow = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        return blocks
            .asSequence()
            .filter { it.isEnabled }
            .filter { todayIso in parseDays(it.daysOfWeek) }
            .firstOrNull { minuteNow >= it.startMinuteOfDay && minuteNow < it.endMinuteOfDay }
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
        val enabled = blocks.filter { it.isEnabled && it.endMinuteOfDay > it.startMinuteOfDay }
        if (enabled.isEmpty()) return null

        val baseCal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        var earliest: Long? = null

        for (dayOffset in 0..7) {
            val dayCal = (baseCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val isoDay = calendarDayToIso(dayCal.get(Calendar.DAY_OF_WEEK))
            val dayStartMillis = dayCal.timeInMillis

            for (block in enabled) {
                if (isoDay !in parseDays(block.daysOfWeek)) continue
                val startMillis = dayStartMillis + block.startMinuteOfDay * 60_000L
                val endMillis = dayStartMillis + block.endMinuteOfDay * 60_000L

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
        val enabled = blocks.filter { it.isEnabled && it.endMinuteOfDay > it.startMinuteOfDay }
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

    fun blocksForDay(blocks: List<TimeBlockEntity>, isoDayOfWeek: Int): List<TimeBlockEntity> {
        return blocks
            .filter { isoDayOfWeek in parseDays(it.daysOfWeek) }
            .sortedBy { it.startMinuteOfDay }
    }

    /**
     * Returns the first overlapping enabled block in [existing] for [candidate], or null if none.
     * Adjacent blocks (e.g. 9:00-12:00 and 12:00-14:00) do NOT overlap.
     */
    fun findOverlap(
        candidate: TimeBlockEntity,
        existing: List<TimeBlockEntity>
    ): TimeBlockEntity? {
        if (!candidate.isEnabled) return null
        val candidateDays = parseDays(candidate.daysOfWeek)
        if (candidateDays.isEmpty()) return null

        return existing.firstOrNull { other ->
            if (other.id != 0L && other.id == candidate.id) return@firstOrNull false
            if (!other.isEnabled) return@firstOrNull false
            val sharedDays = candidateDays.intersect(parseDays(other.daysOfWeek))
            if (sharedDays.isEmpty()) return@firstOrNull false

            candidate.startMinuteOfDay < other.endMinuteOfDay &&
                other.startMinuteOfDay < candidate.endMinuteOfDay
        }
    }

    fun hasOverlap(candidate: TimeBlockEntity, existing: List<TimeBlockEntity>): Boolean {
        return findOverlap(candidate, existing) != null
    }

    companion object {
        fun calendarDayToIso(calendarDayOfWeek: Int): Int {
            return if (calendarDayOfWeek == Calendar.SUNDAY) 7 else calendarDayOfWeek - 1
        }
    }
}
