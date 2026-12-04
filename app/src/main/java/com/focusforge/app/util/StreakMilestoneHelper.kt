package com.focusforge.app.util

import androidx.compose.ui.graphics.Color

data class StreakMilestoneInfo(
    val tierTitle: String,
    val shortBadge: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val nextMilestoneDays: Int,
    val nextMilestoneLabel: String,
    val progressToNext: Float
)

object StreakMilestoneHelper {
    fun resolve(days: Int): StreakMilestoneInfo {
        return when {
            days >= 365 -> StreakMilestoneInfo(
                tierTitle = "ETERNAL VANGUARD",
                shortBadge = "365+ ETERNAL",
                accentColor = Color(0xFF10B981),
                secondaryColor = Color(0xFFFACC15),
                nextMilestoneDays = 1000,
                nextMilestoneLabel = "365+ Days Eternal Vanguard Unlocked",
                progressToNext = 1f
            )
            days >= 100 -> StreakMilestoneInfo(
                tierTitle = "CENTURY CROWN",
                shortBadge = "100+ LEGEND",
                accentColor = Color(0xFF10B981),
                secondaryColor = Color(0xFFA3E635),
                nextMilestoneDays = 365,
                nextMilestoneLabel = "${365 - days}d to Eternal Vanguard (365d)",
                progressToNext = ((days - 100) / 265f).coerceIn(0f, 1f)
            )
            days >= 30 -> StreakMilestoneInfo(
                tierTitle = "VERDANT MASTERY",
                shortBadge = "30+ MASTERY",
                accentColor = Color(0xFF059669),
                secondaryColor = Color(0xFF2DD4BF),
                nextMilestoneDays = 100,
                nextMilestoneLabel = "${100 - days}d to Century Crown (100d)",
                progressToNext = ((days - 30) / 70f).coerceIn(0f, 1f)
            )
            days >= 7 -> StreakMilestoneInfo(
                tierTitle = "TWIN BLAZE",
                shortBadge = "7+ BLAZE",
                accentColor = Color(0xFF10B981),
                secondaryColor = Color(0xFF34D399),
                nextMilestoneDays = 30,
                nextMilestoneLabel = "${30 - days}d to Verdant Mastery (30d)",
                progressToNext = ((days - 7) / 23f).coerceIn(0f, 1f)
            )
            days >= 1 -> StreakMilestoneInfo(
                tierTitle = "EMERALD SPARK",
                shortBadge = "SPARK",
                accentColor = Color(0xFF10B981),
                secondaryColor = Color(0xFF6EE7B7),
                nextMilestoneDays = 7,
                nextMilestoneLabel = "${7 - days}d to Twin Blaze (7d)",
                progressToNext = (days / 7f).coerceIn(0f, 1f)
            )
            else -> StreakMilestoneInfo(
                tierTitle = "UNLIT EMBER",
                shortBadge = "DAY 0",
                accentColor = Color(0xFF64748B),
                secondaryColor = Color(0xFF94A3B8),
                nextMilestoneDays = 1,
                nextMilestoneLabel = "Complete 1 Deep Focus block or logged Activity today",
                progressToNext = 0f
            )
        }
    }
}
