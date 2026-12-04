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
        StreakLevelTier(2, 7, "Level 2 • Twin Blaze", "7 straight days of real discipline", Color(0xFF34D399)),
        StreakLevelTier(3, 30, "Level 3 • Verdant Mastery", "30-day unbroken focus chain", Color(0xFF059669)),
        StreakLevelTier(4, 100, "Level 4 • Century Crown", "100 days of elite mastery", Color(0xFFA3E635)),
        StreakLevelTier(5, 365, "Level 5 • Eternal Vanguard", "365 days — legendary consistency", Color(0xFFFACC15))
    )

    val focusHourBadges = listOf(
        FocusHourBadge(5, "5h Initiate", "First 5 real focus hours logged", Color(0xFF6EE7B7)),
        FocusHourBadge(10, "10h Builder", "10 hours of deep concentration", Color(0xFF34D399)),
        FocusHourBadge(25, "25h Craftsman", "25 hours of deliberate practice", Color(0xFF10B981)),
        FocusHourBadge(50, "50h Sentinel", "50 hours of distraction-free work", Color(0xFF059669)),
        FocusHourBadge(70, "70h Tactician", "70 hours of sustained focus", Color(0xFF14B8A6)),
        FocusHourBadge(100, "100h Centurion", "100 real focus hours achieved", Color(0xFF2DD4BF)),
        FocusHourBadge(1000, "1,000h Grandmaster", "1,000 hours of mastery", Color(0xFFA3E635)),
        FocusHourBadge(10000, "10,000h Outlier", "10,000-hour world-class pinnacle", Color(0xFFFACC15))
    )

    fun currentStreakLevel(streakDays: Int): Int {
        return streakLevels.lastOrNull { streakDays >= it.requiredDays }?.level ?: 0
    }
}
