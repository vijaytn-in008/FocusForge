package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityGoalHistoryEntity
import com.focusforge.app.data.local.entity.ActivityGoalType
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.local.entity.TimeBlockEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class Phase45SchedulingTest {

    private val engine = OccurrenceEngine()
    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `overnight sleep block is active before and after midnight and splits segments`() {
        val sleep = TimeBlockEntity(
            id = 1L,
            name = "Sleep",
            blockType = BlockType.SLEEP.name,
            daysOfWeek = "1", // Monday 22:30 -> Tuesday 06:30
            startMinuteOfDay = 22 * 60 + 30,
            endMinuteOfDay = 6 * 60 + 30
        )
        assertTrue(sleep.isOvernight)
        assertEquals(480, sleep.durationMinutes)

        // Monday 2026-11-30 23:15 -> active
        assertNotNull(engine.activeBlockNow(listOf(sleep), utcMillis(2026, 11, 30, 23, 15), utc))
        // Tuesday 2026-12-01 05:00 -> active (overnight spillover)
        assertNotNull(engine.activeBlockNow(listOf(sleep), utcMillis(2026, 12, 1, 5, 0), utc))
        // Tuesday 2026-12-01 06:30 -> ended
        assertNull(engine.activeBlockNow(listOf(sleep), utcMillis(2026, 12, 1, 6, 30), utc))

        // Tuesday 05:00 -> next transition is Tuesday 06:30
        assertEquals(
            utcMillis(2026, 12, 1, 6, 30),
            engine.nextTransition(listOf(sleep), utcMillis(2026, 12, 1, 5, 0), utc)
        )

        // Visual segments on Monday and Tuesday
        val monSegs = engine.segmentsForDay(listOf(sleep), 1)
        assertEquals(1, monSegs.size)
        assertEquals(22 * 60 + 30, monSegs[0].startMinute)
        assertEquals(1440, monSegs[0].endMinute)

        val tueSegs = engine.segmentsForDay(listOf(sleep), 2)
        assertEquals(1, tueSegs.size)
        assertEquals(0, tueSegs[0].startMinute)
        assertEquals(6 * 60 + 30, tueSegs[0].endMinute)
        assertTrue(tueSegs[0].isOvernightContinuation)
    }

    @Test
    fun `overnight overlap detects conflict on next morning`() {
        val sleep = TimeBlockEntity(
            id = 1L,
            name = "Sleep",
            blockType = BlockType.SLEEP.name,
            daysOfWeek = "1",
            startMinuteOfDay = 22 * 60 + 30,
            endMinuteOfDay = 6 * 60 + 30
        )
        val earlyTue = TimeBlockEntity(
            id = 2L,
            name = "Early Run",
            blockType = BlockType.BREAK.name,
            daysOfWeek = "2",
            startMinuteOfDay = 6 * 60,
            endMinuteOfDay = 7 * 60
        )
        val afterSleepTue = earlyTue.copy(id = 3L, startMinuteOfDay = 6 * 60 + 30, endMinuteOfDay = 7 * 60 + 30)

        assertTrue(engine.hasOverlap(earlyTue, listOf(sleep)))
        assertFalse(engine.hasOverlap(afterSleepTue, listOf(sleep)))
    }

    @Test
    fun `attendance preselection requires at least half of block duration`() {
        assertEquals(BlockAttendance.ATTENDED, ActivityProgressCalculator.recommendedAttendance(30, 60))
        assertEquals(BlockAttendance.ATTENDED, ActivityProgressCalculator.recommendedAttendance(45, 60))
        assertEquals(BlockAttendance.UNANSWERED, ActivityProgressCalculator.recommendedAttendance(29, 60))
    }

    @Test
    fun `sleep minutes calculation handles overnight wrap`() {
        // 22:45 -> 06:15 = 7h 30m = 450m
        assertEquals(450, ActivityProgressCalculator.computeSleepMinutes(22 * 60 + 45, 6 * 60 + 15))
        // 01:00 -> 08:30 = 7h 30m = 450m
        assertEquals(450, ActivityProgressCalculator.computeSleepMinutes(60, 8 * 60 + 30))
    }

    @Test
    fun `weekly activity progress and next goal card respect week bounds and dismissal`() {
        val activity = ActivityEntity(
            id = 5L,
            name = "Reading",
            goalType = ActivityGoalType.TIMES_PER_WEEK.name,
            goalValue = 3
        )
        // Wednesday 2026-12-02 -> week is 2026-11-30 (Mon) .. 2026-12-06 (Sun)
        val (weekStart, weekEnd) = ActivityProgressCalculator.weekBounds(utcMillis(2026, 12, 2, 12, 0), utc)
        assertEquals("2026-11-30", weekStart)
        assertEquals("2026-12-06", weekEnd)

        val logs = listOf(
            ActivityLogEntity(id = 1L, activityId = 5L, date = "2026-11-29"), // previous week - excluded
            ActivityLogEntity(id = 2L, activityId = 5L, date = "2026-11-30"),
            ActivityLogEntity(id = 3L, activityId = 5L, date = "2026-12-01"),
            ActivityLogEntity(id = 4L, activityId = 5L, date = "2026-12-02")
        )

        val progress = ActivityProgressCalculator.computeWeeklyProgress(activity, logs, weekStart, weekEnd)
        assertEquals(3, progress)
        assertTrue(ActivityProgressCalculator.isNextGoalDue(activity, progress, null))

        // Dismissal remembered for that week
        val dismissed = ActivityGoalHistoryEntity(
            activityId = 5L,
            weekStart = weekStart,
            goalValue = 3,
            dismissedAt = 123456L
        )
        assertFalse(ActivityProgressCalculator.isNextGoalDue(activity, progress, dismissed))
    }
}
