package com.focusforge.app.util

import androidx.compose.ui.graphics.Color

data class StreakMilestoneInfo(
    val tierTitle: String,
    val badgeEmoji: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val nextMilestoneDays: Int,
    val nextMilestoneLabel: String,
    val progressToNext: Float
)

object StreakMilestoneHelper {
    fun resolve(days: Int): StreakMilestoneInfo {
        return when {
            days >= 100 -> StreakMilestoneInfo(
                tierTitle = "CENTURY LEGEND",
                badgeEmoji = "👑",
                accentColor = Color(0xFFEAB308),
                secondaryColor = Color(0xFFF97316),
                nextMilestoneDays = 365,
                nextMilestoneLabel = if (days >= 365) "365+ Eternal Legend" else "${365 - days}d to Eternal (365d)",
                progressToNext = (days / 365f).coerceIn(0f, 1f)
            )
            days >= 30 -> StreakMilestoneInfo(
                tierTitle = "MASTERY TIER",
                badgeEmoji = "💎",
                accentColor = Color(0xFF8B5CF6),
                secondaryColor = Color(0xFFEC4899),
                nextMilestoneDays = 100,
                nextMilestoneLabel = "${100 - days}d to Century Legend (100d)",
                progressToNext = ((days - 30) / 70f).coerceIn(0f, 1f)
            )
            days >= 7 -> StreakMilestoneInfo(
                tierTitle = "UNSTOPPABLE BLAZE",
                badgeEmoji = "⚡",
                accentColor = Color(0xFFF97316),
                secondaryColor = Color(0xFFEF4444),
                nextMilestoneDays = 30,
                nextMilestoneLabel = "${30 - days}d to Mastery (30d)",
                progressToNext = ((days - 7) / 23f).coerceIn(0f, 1f)
            )
            days >= 1 -> StreakMilestoneInfo(
                tierTitle = "IGNITED SPARK",
                badgeEmoji = "✨",
                accentColor = Color(0xFFF59E0B),
                secondaryColor = Color(0xFF10B981),
                nextMilestoneDays = 7,
                nextMilestoneLabel = "${7 - days}d to Unstoppable Blaze (7d)",
                progressToNext = (days / 7f).coerceIn(0f, 1f)
            )
            else -> StreakMilestoneInfo(
                tierTitle = "DAY ZERO",
                badgeEmoji = "🕯️",
                accentColor = Color(0xFF94A3B8),
                secondaryColor = Color(0xFF64748B),
                nextMilestoneDays = 1,
                nextMilestoneLabel = "Complete 1 block or focus session to ignite Day 1",
                progressToNext = 0f
            )
        }
    }
}
