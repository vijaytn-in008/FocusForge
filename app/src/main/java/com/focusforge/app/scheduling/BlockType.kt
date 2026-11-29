package com.focusforge.app.scheduling

import androidx.compose.ui.graphics.Color
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.ui.theme.Amber500
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Indigo500
import com.focusforge.app.ui.theme.Slate500

/**
 * Defines the four calendar block categories and their default enforcement policies
 * across App Shield, DNS filtering, Timer suggestions, and Notification silencing.
 */
enum class BlockType(
    val displayName: String,
    val emoji: String,
    val defaultShieldProfile: BlockingProfile,
    val defaultDnsDistraction: Boolean,
    val defaultDnsAdultExtended: Boolean,
    val defaultTimerAutoSuggest: Boolean,
    val defaultDndEnabled: Boolean,
    val colorToken: Color
) {
    DEEP_WORK(
        displayName = "Deep Focus",
        emoji = "🧠",
        defaultShieldProfile = BlockingProfile.STRICT,
        defaultDnsDistraction = true,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = true,
        defaultDndEnabled = true,
        colorToken = Emerald500
    ),
    SHALLOW_WORK(
        displayName = "Shallow Focus",
        emoji = "📋",
        defaultShieldProfile = BlockingProfile.RELAXED,
        defaultDnsDistraction = false,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = true,
        defaultDndEnabled = false,
        colorToken = Amber500
    ),
    BREAK(
        displayName = "Deep Breaks",
        emoji = "☕",
        defaultShieldProfile = BlockingProfile.OFF,
        defaultDnsDistraction = false,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = false,
        defaultDndEnabled = false,
        colorToken = Slate500
    ),
    SHORT_BREAK(
        displayName = "Short Break",
        emoji = "⚡",
        defaultShieldProfile = BlockingProfile.OFF,
        defaultDnsDistraction = false,
        defaultDnsAdultExtended = false,
        defaultTimerAutoSuggest = true,
        defaultDndEnabled = false,
        colorToken = Slate500
    ),
    SLEEP(
        displayName = "Sleep",
        emoji = "🌙",
        defaultShieldProfile = BlockingProfile.STRICT,
        defaultDnsDistraction = true,
        defaultDnsAdultExtended = true,
        defaultTimerAutoSuggest = false,
        defaultDndEnabled = true,
        colorToken = Indigo500
    );

    companion object {
        fun fromStringOrDefault(raw: String?): BlockType {
            return entries.firstOrNull { it.name == raw } ?: DEEP_WORK
        }
    }
}
