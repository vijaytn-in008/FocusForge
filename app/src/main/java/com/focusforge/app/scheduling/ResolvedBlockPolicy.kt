package com.focusforge.app.scheduling

import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile

/**
 * Effective enforcement policy for a time block after merging its [BlockType] defaults
 * with any per-block user overrides.
 */
data class ResolvedBlockPolicy(
    val shieldProfile: BlockingProfile,
    val dnsDistraction: Boolean,
    val dnsAdultExtended: Boolean,
    val timerAutoSuggest: Boolean,
    val dndEnabled: Boolean
)

/**
 * Active or upcoming time block paired with its resolved enforcement policy.
 */
data class ResolvedBlock(
    val block: TimeBlockEntity,
    val blockType: BlockType,
    val policy: ResolvedBlockPolicy,
    val customCategory: CustomBlockCategoryEntity? = null
) {
    val displayEmoji: String
        get() = customCategory?.emoji ?: blockType.emoji

    val displayCategoryName: String
        get() = customCategory?.name ?: blockType.displayName

    val taskList: List<String>
        get() = block.tasks.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    val durationMinutes: Int
        get() = block.durationMinutes
}
