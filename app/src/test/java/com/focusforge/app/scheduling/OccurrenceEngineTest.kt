package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class OccurrenceEngineTest {

    private val engine = OccurrenceEngine()
    private val utc = TimeZone.getTimeZone("UTC")

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance(utc).apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun block(
        id: Long = 1L,
        name: String = "Deep Work",
        type: BlockType = BlockType.DEEP_WORK,
        days: String = "1",
        startMin: Int = 9 * 60,
        endMin: Int = 12 * 60,
        enabled: Boolean = true
    ) = TimeBlockEntity(
        id = id,
        name = name,
        blockType = type.name,
        daysOfWeek = days,
        startMinuteOfDay = startMin,
        endMinuteOfDay = endMin,
        isEnabled = enabled
    )

    @Test
    fun `activeBlockNow matches inside block and excludes end minute`() {
        val monBlock = block(days = "1", startMin = 9 * 60, endMin = 12 * 60)
        // 2026-11-30 is a Monday (ISO 1)
        val at930 = utcMillis(2026, 11, 30, 9, 30)
        val at859 = utcMillis(2026, 11, 30, 8, 59)
        val at1200 = utcMillis(2026, 11, 30, 12, 0)

        assertEquals(monBlock, engine.activeBlockNow(listOf(monBlock), at930, utc))
        assertNull(engine.activeBlockNow(listOf(monBlock), at859, utc))
        assertNull(engine.activeBlockNow(listOf(monBlock), at1200, utc))
    }

    @Test
    fun `nextTransition computes block start, block end, and wraps week boundary`() {
        val monBlock = block(days = "1", startMin = 9 * 60, endMin = 12 * 60)
        val blocks = listOf(monBlock)

        // Mon 8:00 -> Mon 9:00
        assertEquals(
            utcMillis(2026, 11, 30, 9, 0),
            engine.nextTransition(blocks, utcMillis(2026, 11, 30, 8, 0), utc)
        )
        // Mon 10:00 (inside block) -> Mon 12:00 (end)
        assertEquals(
            utcMillis(2026, 11, 30, 12, 0),
            engine.nextTransition(blocks, utcMillis(2026, 11, 30, 10, 0), utc)
        )
        // Fri 2026-12-04 18:00 -> wraps to Mon 2026-12-07 9:00
        assertEquals(
            utcMillis(2026, 12, 7, 9, 0),
            engine.nextTransition(blocks, utcMillis(2026, 12, 4, 18, 0), utc)
        )
    }

    @Test
    fun `disabled blocks are ignored`() {
        val disabled = block(days = "1", startMin = 9 * 60, endMin = 12 * 60, enabled = false)
        val at930 = utcMillis(2026, 11, 30, 9, 30)
        assertNull(engine.activeBlockNow(listOf(disabled), at930, utc))
        assertNull(engine.nextTransition(listOf(disabled), at930, utc))
    }

    @Test
    fun `hasOverlap detects overlapping ranges and allows adjacent or different days`() {
        val existing = listOf(block(id = 1L, days = "1,3,5", startMin = 9 * 60, endMin = 12 * 60))

        // Overlaps on Monday
        assertTrue(engine.hasOverlap(block(id = 2L, days = "1", startMin = 11 * 60, endMin = 14 * 60), existing))
        // Adjacent 12:00-14:00 is allowed
        assertFalse(engine.hasOverlap(block(id = 3L, days = "1", startMin = 12 * 60, endMin = 14 * 60), existing))
        // Different day (Tuesday) is allowed
        assertFalse(engine.hasOverlap(block(id = 4L, days = "2", startMin = 9 * 60, endMin = 12 * 60), existing))
        // Editing same block ID does not conflict with itself
        assertFalse(engine.hasOverlap(block(id = 1L, days = "1,3,5", startMin = 9 * 60, endMin = 12 * 60), existing))
    }

    @Test
    fun `policy resolution merges block type defaults with per-block overrides`() {
        val deepWithOverride = TimeBlockEntity(
            id = 10L,
            name = "Research",
            blockType = BlockType.DEEP_WORK.name,
            daysOfWeek = "1",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 11 * 60,
            overrideShieldProfile = BlockingProfile.RELAXED.name,
            overrideDnsDistraction = false
        )

        val resolved = PolicyBridge.resolvePolicy(deepWithOverride)
        assertNotNull(resolved)
        assertEquals(BlockingProfile.RELAXED, resolved.shieldProfile)
        assertFalse(resolved.dnsDistraction)
        assertTrue(resolved.timerAutoSuggest)
        assertTrue(resolved.dndEnabled)
    }
}
