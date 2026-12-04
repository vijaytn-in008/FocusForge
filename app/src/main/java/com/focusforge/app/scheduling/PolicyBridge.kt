package com.focusforge.app.scheduling

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import com.focusforge.app.FocusForgeApp
import com.focusforge.app.MainActivity
import com.focusforge.app.R
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.BlockRunDao
import com.focusforge.app.data.local.dao.CustomBlockCategoryDao
import com.focusforge.app.data.local.dao.SessionDao
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.ActivityLogSource
import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.local.entity.BlockRunEntity
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.SleepLogEntity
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
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class PendingAttendancePrompt(
    val runId: Long,
    val block: TimeBlockEntity,
    val preselectedAttendance: BlockAttendance
)

data class PendingSleepPrompt(
    val runId: Long?,
    val block: TimeBlockEntity
)

/**
 * Central bridge connecting the Calendar ([TimeBlockRepository]) to FocusForge's enforcement
 * surfaces ([PolicyStore], [AppBlockerService], DNS tiers via [PolicyStore], and DND),
 * plus [BlockRunEntity] tracking, idempotent Activity auto-logging, and Sleep logging.
 */
@Singleton
class PolicyBridge @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeBlockRepository: TimeBlockRepository,
    private val customBlockCategoryDao: CustomBlockCategoryDao,
    private val blockRunDao: BlockRunDao,
    private val activityDao: ActivityDao,
    private val sessionDao: SessionDao,
    private val policyStore: PolicyStore,
    private val occurrenceEngine: OccurrenceEngine,
    private val blockScheduler: BlockScheduler,
    private val ruleChangeGate: com.focusforge.app.enforcement.RuleChangeGate
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val bridgeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _activeBlock = MutableStateFlow<ResolvedBlock?>(null)
    val activeBlock: StateFlow<ResolvedBlock?> = _activeBlock.asStateFlow()

    private val _nextBlock = MutableStateFlow<ResolvedBlock?>(null)
    val nextBlock: StateFlow<ResolvedBlock?> = _nextBlock.asStateFlow()

    private val _nextBlockStartMillis = MutableStateFlow<Long?>(null)
    val nextBlockStartMillis: StateFlow<Long?> = _nextBlockStartMillis.asStateFlow()

    private val _pendingAttendancePrompt = MutableStateFlow<PendingAttendancePrompt?>(null)
    val pendingAttendancePrompt: StateFlow<PendingAttendancePrompt?> = _pendingAttendancePrompt.asStateFlow()

    private val _pendingSleepPrompt = MutableStateFlow<PendingSleepPrompt?>(null)
    val pendingSleepPrompt: StateFlow<PendingSleepPrompt?> = _pendingSleepPrompt.asStateFlow()

    init {
        bridgeScope.launch {
            timeBlockRepository.getEnabledBlocks().collect {
                syncWithCurrentTime()
            }
        }
    }

    /**
     * Evaluates the current schedule at [nowMillis], updates enforcement state,
     * records [BlockRunEntity] transitions, and schedules the next transition alarm.
     */
    suspend fun syncWithCurrentTime(nowMillis: Long = System.currentTimeMillis()): ResolvedBlock? {
        val todayDateKey = ActivityProgressCalculator.dateKey(nowMillis)
        val blocks = if (SkippedBlockStorage.isDaySkipped(context, todayDateKey)) {
            emptyList()
        } else {
            timeBlockRepository.getEnabledBlocksSync().filter {
                !SkippedBlockStorage.isSkippedOnDate(context, it.id, todayDateKey)
            }
        }
        val categories = customBlockCategoryDao.getAllCategoriesSync().associateBy { it.id }
        val activeEntity = occurrenceEngine.activeBlockNow(blocks, nowMillis)
        val previousActiveRunId = prefs.getLong(KEY_ACTIVE_RUN_ID, -1L)
        val previousActiveBlockId = prefs.getLong(KEY_ACTIVE_BLOCK_ID, -1L)

        // Finalize previous block run if we transitioned out of it
        if (previousActiveRunId > 0L && activeEntity?.id != previousActiveBlockId) {
            finalizeEndedRun(previousActiveRunId, previousActiveBlockId, blocks, nowMillis)
            prefs.edit().remove(KEY_ACTIVE_RUN_ID).remove(KEY_ACTIVE_BLOCK_ID).apply()
        }

        val resolvedActive = if (activeEntity != null) {
            val type = BlockType.fromStringOrDefault(activeEntity.blockType)
            val customCat = activeEntity.customCategoryId?.let { categories[it] }
            val policy = resolvePolicy(activeEntity, customCat)
            val resolved = ResolvedBlock(activeEntity, type, policy, customCat)

            if (!isScheduledBlockActive()) {
                snapshotManualPolicy()
                setScheduledBlockActive(true)
            }
            val blockApps = activeEntity.blockedAppsCsv.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            policyStore.setScheduledBlockedApps(blockApps)
            applyBlockPolicy(policy)
            ensureActiveBlockRun(activeEntity, nowMillis)
            resolved
        } else {
            policyStore.setScheduledBlockedApps(emptySet())
            if (isScheduledBlockActive()) {
                restoreManualPolicy()
                setScheduledBlockActive(false)
            }
            null
        }

        val nextPair = occurrenceEngine.nextUpcomingBlock(blocks, nowMillis)
        val resolvedNext = nextPair?.first?.let { entity ->
            val customCat = entity.customCategoryId?.let { categories[it] }
            ResolvedBlock(
                block = entity,
                blockType = BlockType.fromStringOrDefault(entity.blockType),
                policy = resolvePolicy(entity, customCat),
                customCategory = customCat
            )
        }

        _activeBlock.value = resolvedActive
        ruleChangeGate.isStrictScheduledBlockActive =
            resolvedActive != null && resolvedActive.policy.shieldProfile == BlockingProfile.STRICT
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

    private suspend fun ensureActiveBlockRun(block: TimeBlockEntity, nowMillis: Long) {
        val today = ActivityProgressCalculator.dateKey(nowMillis)
        val existing = blockRunDao.getRunForBlockOnDate(block.id, today)
        val runId = if (existing == null) {
            blockRunDao.insertRun(
                BlockRunEntity(
                    blockId = block.id,
                    date = today,
                    startedAt = nowMillis
                )
            )
        } else {
            existing.id
        }
        prefs.edit()
            .putLong(KEY_ACTIVE_RUN_ID, runId)
            .putLong(KEY_ACTIVE_BLOCK_ID, block.id)
            .apply()
    }

    private suspend fun finalizeEndedRun(
        runId: Long,
        blockId: Long,
        blocks: List<TimeBlockEntity>,
        nowMillis: Long
    ) {
        val run = blockRunDao.getRunById(runId) ?: return
        if (run.endedAt != null) return
        val block = blocks.firstOrNull { it.id == blockId } ?: timeBlockRepository.getBlockById(blockId) ?: return
        val type = BlockType.fromStringOrDefault(block.blockType)
        // Guard: never finalize or prompt SLEEP before the block's scheduled end time
        if (type == BlockType.SLEEP && occurrenceEngine.activeBlockNow(listOf(block), nowMillis) != null) {
            return
        }
        val updated = run.copy(endedAt = nowMillis, updatedAt = nowMillis)
        blockRunDao.updateRun(updated)

        // Auto-stop timer if it was running for this ended block
        val curTimer = com.focusforge.app.service.TimerService.timerState.value
        if (curTimer.status != com.focusforge.app.service.TimerStatus.IDLE &&
            curTimer.subject.equals(block.name, ignoreCase = true)
        ) {
            com.focusforge.app.service.TimerService.stopTimer(context)
        }

        when (type) {
            BlockType.SLEEP -> {
                _pendingSleepPrompt.value = PendingSleepPrompt(runId, block)
                postSleepWakeUpNotification(block)
            }
            BlockType.DEEP_WORK, BlockType.SHALLOW_WORK -> {
                val recentSessions = sessionDao.getSessionsSince(run.startedAt).firstOrNull().orEmpty()
                val sessionMinutes = recentSessions.sumOf { it.durationMin }
                val wasExplicitlyStarted = SkippedBlockStorage.isBlockStartedOnDate(context, block.id, run.date)
                val preselected = if (sessionMinutes == 0 && !wasExplicitlyStarted) {
                    BlockAttendance.NOT_ATTENDED
                } else {
                    ActivityProgressCalculator.recommendedAttendance(
                        sessionMinutesDuringBlock = sessionMinutes,
                        blockDurationMinutes = block.durationMinutes
                    )
                }
                if (run.attendance == BlockAttendance.UNANSWERED.name) {
                    _pendingAttendancePrompt.value = PendingAttendancePrompt(
                        runId = runId,
                        block = block,
                        preselectedAttendance = preselected
                    )
                }
            }
            BlockType.BREAK, BlockType.SHORT_BREAK -> {
                // Never prompt for BREAK or SHORT_BREAK blocks
            }
        }
    }

    private fun postSleepWakeUpNotification(block: TimeBlockEntity) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_NAV_DESTINATION, "schedule")
        }
        val contentPi = PendingIntent.getActivity(
            context,
            4109,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = "☀️ Good Morning — ${block.name} Ended"
        val body = "Time to wake up! Tap to log how well you slept."
        val builder = NotificationCompat.Builder(context, FocusForgeApp.BLOCK_TRANSITION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(com.focusforge.app.util.NotificationIconHelper.launcherBitmap(context))
            .setColor(0xFF8B5CF6.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        nm.notify(4109, builder.build())
    }

    suspend fun submitAttendance(
        runId: Long,
        block: TimeBlockEntity,
        attendance: BlockAttendance,
        workNote: String = ""
    ) {
        val now = System.currentTimeMillis()
        blockRunDao.updateAttendance(runId, attendance.name, now)
        _pendingAttendancePrompt.value = null
        val cleanNote = workNote.trim()
        if (cleanNote.isNotEmpty() && (attendance == BlockAttendance.ATTENDED || attendance == BlockAttendance.PARTLY)) {
            val type = if (BlockType.fromStringOrDefault(block.blockType) == BlockType.SHALLOW_WORK) {
                com.focusforge.app.data.model.SessionType.SHALLOW
            } else {
                com.focusforge.app.data.model.SessionType.DEEP
            }
            sessionDao.insert(
                com.focusforge.app.data.local.entity.SessionEntity(
                    subject = block.name,
                    topic = cleanNote,
                    startTime = now - block.durationMinutes * 60_000L,
                    durationMin = if (attendance == BlockAttendance.PARTLY) (block.durationMinutes / 2).coerceAtLeast(1) else block.durationMinutes,
                    focusRating = if (attendance == BlockAttendance.ATTENDED) 5 else 3,
                    type = type
                )
            )
        }

        val linkedIds = buildSet {
            block.activityId?.let { add(it) }
            block.activityIdsCsv.split(",").mapNotNull { it.trim().toLongOrNull() }.forEach { add(it) }
        }
        if (attendance == BlockAttendance.ATTENDED || attendance == BlockAttendance.PARTLY) {
            for (actId in linkedIds) {
                // Idempotent: do not double-log if already logged for this blockRunId
                val existing = activityDao.getLogForBlockRun(actId, runId)
                if (existing == null) {
                    activityDao.insertLog(
                        ActivityLogEntity(
                            activityId = actId,
                            date = ActivityProgressCalculator.dateKey(now),
                            minutes = block.durationMinutes,
                            source = ActivityLogSource.EVENT_AUTO.name,
                            blockRunId = runId
                        )
                    )
                }
            }
        }
    }

    fun dismissAttendancePrompt() {
        _pendingAttendancePrompt.value = null
    }

    suspend fun submitSleepLog(
        blockRunId: Long?,
        completedAsScheduled: Boolean,
        asleepMinuteOfDay: Int,
        awakeMinuteOfDay: Int,
        qualityRating: Int = 4,
        qualityNote: String = ""
    ) {
        val now = System.currentTimeMillis()
        val sleepMinutes = ActivityProgressCalculator.computeSleepMinutes(asleepMinuteOfDay, awakeMinuteOfDay)
        val awakeCal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, awakeMinuteOfDay / 60)
            set(Calendar.MINUTE, awakeMinuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val awakeMillis = awakeCal.timeInMillis
        val asleepMillis = awakeMillis - sleepMinutes * 60_000L

        blockRunDao.insertSleepLog(
            SleepLogEntity(
                blockRunId = blockRunId,
                date = ActivityProgressCalculator.dateKey(awakeMillis),
                completedAsScheduled = completedAsScheduled,
                asleepTimeMillis = asleepMillis,
                awakeTimeMillis = awakeMillis,
                sleepMinutes = sleepMinutes,
                qualityRating = qualityRating.coerceIn(1, 5),
                qualityNote = qualityNote.trim()
            )
        )
        _pendingSleepPrompt.value = null
    }

    fun dismissSleepPrompt() {
        _pendingSleepPrompt.value = null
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
        private const val KEY_ACTIVE_RUN_ID = "active_run_id"
        private const val KEY_ACTIVE_BLOCK_ID = "active_block_id"

        fun resolvePolicy(
            block: TimeBlockEntity,
            customCategory: CustomBlockCategoryEntity? = null
        ): ResolvedBlockPolicy {
            val type = BlockType.fromStringOrDefault(block.blockType)
            val baseShield = customCategory?.defaultShieldProfile?.let { raw ->
                BlockingProfile.entries.firstOrNull { it.name == raw }
            } ?: type.defaultShieldProfile
            val baseDistraction = customCategory?.defaultDnsDistraction ?: type.defaultDnsDistraction
            val baseTimer = customCategory?.defaultTimerAutoSuggest ?: type.defaultTimerAutoSuggest
            val baseDnd = customCategory?.defaultDndEnabled ?: type.defaultDndEnabled

            val shieldProfile = block.overrideShieldProfile?.let { raw ->
                BlockingProfile.entries.firstOrNull { it.name == raw }
            } ?: baseShield

            return ResolvedBlockPolicy(
                shieldProfile = shieldProfile,
                dnsDistraction = block.overrideDnsDistraction ?: baseDistraction,
                dnsAdultExtended = block.overrideDnsAdultExtended ?: type.defaultDnsAdultExtended,
                timerAutoSuggest = block.overrideTimerAutoSuggest ?: baseTimer,
                dndEnabled = block.overrideDndEnabled ?: baseDnd
            )
        }
    }
}
