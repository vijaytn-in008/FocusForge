package com.focusforge.app.util

import androidx.compose.ui.graphics.Color

data class StreakLevelTier(
    val level: Int,
    val requiredDays: Int,
    val title: String,
    val rewardNote: String,
    val accentColor: Color
)

data class FocusHourBadge(
    val hoursRequired: Int,
    val title: String,
    val subtitle: String,
    val accentColor: Color
)

object FocusMilestoneBadges {
    val streakLevels = listOf(
        StreakLevelTier(1, 1, "Level 1 • Emerald Spark", "First 15m+ Deep Focus block or Activity", Color(0xFF10B981)),
        StreakLevelTier(2, 3, "Level 2 • Steady Ember", "3 straight days — habit ignition", Color(0xFF34D399)),
        StreakLevelTier(3, 7, "Level 3 • Twin Blaze", "7 straight days of real discipline", Color(0xFF10B981)),
        StreakLevelTier(4, 14, "Level 4 • Fortnight Surge", "14 days of unbroken focus", Color(0xFF059669)),
        StreakLevelTier(5, 30, "Level 5 • Verdant Mastery", "30-day Deep Focus mastery", Color(0xFF2DD4BF)),
        StreakLevelTier(6, 60, "Level 6 • Iron Rhythm", "60 days of relentless consistency", Color(0xFF14B8A6)),
        StreakLevelTier(7, 100, "Level 7 • Century Crown", "100 days of elite mastery", Color(0xFFA3E635)),
        StreakLevelTier(8, 180, "Level 8 • Solstice Pillar", "180 days — half-year titan", Color(0xFF84CC16)),
        StreakLevelTier(9, 365, "Level 9 • Eternal Vanguard", "365 days — full-year legend", Color(0xFFFACC15)),
        StreakLevelTier(10, 1000, "Level 10 • Millennial Sovereign", "1,000 days — timeless discipline", Color(0xFFF59E0B))
    )

    val focusHourBadges = listOf(
        FocusHourBadge(5, "5h Initiate", "First 5 real focus hours", Color(0xFF6EE7B7)),
        FocusHourBadge(10, "10h Builder", "10h deep concentration", Color(0xFF34D399)),
        FocusHourBadge(25, "25h Craftsman", "25h deliberate practice", Color(0xFF10B981)),
        FocusHourBadge(50, "50h Sentinel", "50h distraction-free work", Color(0xFF059669)),
        FocusHourBadge(70, "70h Tactician", "70h sustained focus", Color(0xFF14B8A6)),
        FocusHourBadge(100, "100h Centurion", "100 real focus hours", Color(0xFF2DD4BF)),
        FocusHourBadge(1000, "1,000h Grandmaster", "1,000h of mastery", Color(0xFFA3E635)),
        FocusHourBadge(10000, "10,000h Outlier", "10,000h pinnacle", Color(0xFFFACC15))
    )

    fun currentStreakLevel(streakDays: Int): Int {
        return streakLevels.lastOrNull { streakDays >= it.requiredDays }?.level ?: 0
    }
}
