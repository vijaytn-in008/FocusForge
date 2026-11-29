package com.focusforge.app.scheduling

import android.content.Context
import android.util.Log
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.data.model.PolicyTier
import com.focusforge.app.data.repository.PolicyStore
import com.focusforge.app.data.repository.TimeBlockRepository
import com.focusforge.app.service.AppBlockerService
import com.focusforge.app.service.NotificationSilenceManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central bridge connecting the Calendar ([TimeBlockRepository]) to FocusForge's enforcement
 * surfaces ([PolicyStore], [AppBlockerService], DNS tiers via [PolicyStore], and DND).
 */
@Singleton
class PolicyBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeBlockRepository: TimeBlockRepository,
    private val policyStore: PolicyStore,
    private val occurrenceEngine: OccurrenceEngine,
    private val blockScheduler: BlockScheduler
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val bridgeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _activeBlock = MutableStateFlow<ResolvedBlock?>(null)
    val activeBlock: StateFlow<ResolvedBlock?> = _activeBlock.asStateFlow()

    private val _nextBlock = MutableStateFlow<ResolvedBlock?>(null)
    val nextBlock: StateFlow<ResolvedBlock?> = _nextBlock.asStateFlow()

    private val _nextBlockStartMillis = MutableStateFlow<Long?>(null)
    val nextBlockStartMillis: StateFlow<Long?> = _nextBlockStartMillis.asStateFlow()

    init {
        bridgeScope.launch {
            timeBlockRepository.getEnabledBlocks().collect {
                syncWithCurrentTime()
            }
        }
    }

    /**
     * Evaluates the current schedule at [nowMillis], updates enforcement state,
     * and schedules the next transition alarm.
     *
     * Returns the newly active [ResolvedBlock] if a block is currently active, or null.
     */
    suspend fun syncWithCurrentTime(nowMillis: Long = System.currentTimeMillis()): ResolvedBlock? {
        val blocks = timeBlockRepository.getEnabledBlocksSync()
        val activeEntity = occurrenceEngine.activeBlockNow(blocks, nowMillis)

        val resolvedActive = if (activeEntity != null) {
            val type = BlockType.fromStringOrDefault(activeEntity.blockType)
            val policy = resolvePolicy(activeEntity)
            val resolved = ResolvedBlock(activeEntity, type, policy)

            if (!isScheduledBlockActive()) {
                snapshotManualPolicy()
                setScheduledBlockActive(true)
            }
            applyBlockPolicy(policy)
            resolved
        } else {
            if (isScheduledBlockActive()) {
                restoreManualPolicy()
                setScheduledBlockActive(false)
            }
            null
        }

        val nextPair = occurrenceEngine.nextUpcomingBlock(blocks, nowMillis)
        val resolvedNext = nextPair?.first?.let { entity ->
            ResolvedBlock(
                block = entity,
                blockType = BlockType.fromStringOrDefault(entity.blockType),
                policy = resolvePolicy(entity)
            )
        }

        _activeBlock.value = resolvedActive
        _nextBlock.value = resolvedNext
        _nextBlockStartMillis.value = nextPair?.second

        val nextTransitionMillis = occurrenceEngine.nextTransition(blocks, nowMillis)
        if (nextTransitionMillis != null) {
            blockScheduler.scheduleAt(nextTransitionMillis)
        } else {
            blockScheduler.cancelScheduledTransition()
        }

        return resolvedActive
    }

    fun getLastNotifiedBlockId(): Long = prefs.getLong(KEY_LAST_NOTIFIED_BLOCK_ID, -1L)

    fun setLastNotifiedBlockId(id: Long) {
        prefs.edit().putLong(KEY_LAST_NOTIFIED_BLOCK_ID, id).apply()
    }

    private suspend fun applyBlockPolicy(policy: ResolvedBlockPolicy) {
        policyStore.setActiveProfile(policy.shieldProfile)
        policyStore.setTierEnabled(PolicyTier.DISTRACTION, policy.dnsDistraction)
        policyStore.setTierEnabled(PolicyTier.ADULT_EXTENDED, policy.dnsAdultExtended)

        try {
            if (policy.shieldProfile == BlockingProfile.OFF) {
                AppBlockerService.stop(context)
            } else {
                AppBlockerService.start(context)
            }
        } catch (e: Exception) {
            // Android 12+ may restrict background FGS start; fail open safely
            Log.w(TAG, "Unable to toggle AppBlockerService from background transition", e)
        }

        NotificationSilenceManager.syncFocusState(context, policy.dndEnabled)
    }

    private fun isScheduledBlockActive(): Boolean {
        return prefs.getBoolean(KEY_SCHEDULED_BLOCK_ACTIVE, false)
    }

    private fun setScheduledBlockActive(active: Boolean) {
        prefs.edit().putBoolean(KEY_SCHEDULED_BLOCK_ACTIVE, active).apply()
    }

    private fun snapshotManualPolicy() {
        val snapshot = policyStore.policySnapshot.value
        val tiers = policyStore.tierPreferences.value
        prefs.edit()
            .putString(KEY_MANUAL_PROFILE, snapshot.activeProfile.name)
            .putBoolean(KEY_MANUAL_DISTRACTION, tiers[PolicyTier.DISTRACTION] == true)
            .putBoolean(KEY_MANUAL_ADULT_EXTENDED, tiers[PolicyTier.ADULT_EXTENDED] == true)
            .apply()
    }

    private suspend fun restoreManualPolicy() {
        val rawProfile = prefs.getString(KEY_MANUAL_PROFILE, BlockingProfile.OFF.name)
        val profile = try {
            BlockingProfile.valueOf(rawProfile ?: BlockingProfile.OFF.name)
        } catch (_: Exception) {
            BlockingProfile.OFF
        }
        val distraction = prefs.getBoolean(KEY_MANUAL_DISTRACTION, false)
        val adultExtended = prefs.getBoolean(KEY_MANUAL_ADULT_EXTENDED, false)

        policyStore.setActiveProfile(profile)
        policyStore.setTierEnabled(PolicyTier.DISTRACTION, distraction)
        policyStore.setTierEnabled(PolicyTier.ADULT_EXTENDED, adultExtended)

        try {
            if (profile == BlockingProfile.OFF) {
                AppBlockerService.stop(context)
            } else {
                AppBlockerService.start(context)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to restore AppBlockerService from background transition", e)
        }
    }

    companion object {
        private const val TAG = "PolicyBridge"
        private const val PREFS_NAME = "focusforge_bridge_prefs"
        private const val KEY_SCHEDULED_BLOCK_ACTIVE = "scheduled_block_active"
        private const val KEY_MANUAL_PROFILE = "manual_profile"
        private const val KEY_MANUAL_DISTRACTION = "manual_distraction"
        private const val KEY_MANUAL_ADULT_EXTENDED = "manual_adult_extended"
        private const val KEY_LAST_NOTIFIED_BLOCK_ID = "last_notified_block_id"

        fun resolvePolicy(block: TimeBlockEntity): ResolvedBlockPolicy {
            val type = BlockType.fromStringOrDefault(block.blockType)
            val shieldProfile = block.overrideShieldProfile?.let { raw ->
                BlockingProfile.entries.firstOrNull { it.name == raw }
            } ?: type.defaultShieldProfile

            return ResolvedBlockPolicy(
                shieldProfile = shieldProfile,
                dnsDistraction = block.overrideDnsDistraction ?: type.defaultDnsDistraction,
                dnsAdultExtended = block.overrideDnsAdultExtended ?: type.defaultDnsAdultExtended,
                timerAutoSuggest = block.overrideTimerAutoSuggest ?: type.defaultTimerAutoSuggest,
                dndEnabled = block.overrideDndEnabled ?: type.defaultDndEnabled
            )
        }
    }
}
