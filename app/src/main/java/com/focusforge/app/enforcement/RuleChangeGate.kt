package com.focusforge.app.enforcement

import android.util.Log
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.data.repository.PolicyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pending weakening change state (never contains any domain or app name!).
 */
data class PendingPrivateChange(
    val remainingSeconds: Int
)

enum class GateRequirement {
    IMMEDIATE,
    COUNTDOWN_15S
}

data class PendingWeakeningChange(
    val actionName: String,
    val remainingSeconds: Int,
    val isReadyToConfirm: Boolean
)

/**
 * Enforcement change gate for Phase 3.5 (and stub for Phase 5 configurable delays).
 * - Strengthening actions apply immediately.
 * - Temporary 5-minute pause applies immediately and is counted locally.
 * - Weakening actions under STRICT profile require a 15-second countdown + Confirm.
 * - Removing/disabling a private rule goes through a pending countdown with Cancel,
 *   never exposing the rule's name.
 */
@Singleton
class RuleChangeGate @Inject constructor(
    private val policyStore: PolicyStore
) {
    private val gateScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var pendingJob: Job? = null
    private var weakeningJob: Job? = null
    private var pendingWeakeningAction: (suspend () -> Unit)? = null

    private val _pendingPrivateChange = MutableStateFlow<PendingPrivateChange?>(null)
    val pendingPrivateChange: StateFlow<PendingPrivateChange?> = _pendingPrivateChange.asStateFlow()

    private val _pendingWeakeningChange = MutableStateFlow<PendingWeakeningChange?>(null)
    val pendingWeakeningChange: StateFlow<PendingWeakeningChange?> = _pendingWeakeningChange.asStateFlow()

    @Volatile
    var isStrictScheduledBlockActive: Boolean = false

    suspend fun pauseProtectionFor5Minutes(nowMillis: Long = System.currentTimeMillis()) {
        if (isStrictScheduledBlockActive && policyStore.policySnapshot.value.activeProfile == BlockingProfile.STRICT) {
            Log.w(TAG, "5-minute pause blocked during active Strict scheduled block")
            return
        }
        val until = nowMillis + PAUSE_DURATION_MS
        policyStore.setPauseUntil(until)
        policyStore.recordPauseEvent()
        Log.i(TAG, "5-minute protection pause activated until $until")
    }

    suspend fun resumeProtectionNow() {
        policyStore.setPauseUntil(null)
        Log.i(TAG, "Protection resumed immediately")
    }

    /**
     * Pure check of whether a weakening action requires a countdown gate under [profile].
     */
    fun checkWeakeningGate(profile: BlockingProfile): GateRequirement {
        return if (profile.profileAllowsWeakening()) {
            GateRequirement.IMMEDIATE
        } else {
            GateRequirement.COUNTDOWN_15S
        }
    }

    /**
     * Executes [execute] immediately if [profile] allows weakening (OFF / RELAXED).
     * Under STRICT, starts a 15-second countdown dialog; user must tap Confirm once it reaches 0.
     */
    suspend fun requestWeakeningWithGate(
        profile: BlockingProfile,
        actionName: String,
        delaySeconds: Int = STRICT_WEAKEN_DELAY_SECONDS,
        execute: suspend () -> Unit
    ): GateRequirement {
        val requirement = checkWeakeningGate(profile)
        if (requirement == GateRequirement.IMMEDIATE) {
            Log.d(TAG, "RuleChangeGate: immediate execution for $actionName under $profile")
            execute()
            return GateRequirement.IMMEDIATE
        }

        if (isStrictScheduledBlockActive && profile == BlockingProfile.STRICT) {
            weakeningJob?.cancel()
            pendingWeakeningAction = null
            _pendingWeakeningChange.value = PendingWeakeningChange(
                actionName = "$actionName (Locked during active Strict scheduled block)",
                remainingSeconds = 0,
                isReadyToConfirm = false
            )
            return GateRequirement.COUNTDOWN_15S
        }

        weakeningJob?.cancel()
        pendingWeakeningAction = execute
        weakeningJob = gateScope.launch {
            for (sec in delaySeconds downTo 1) {
                _pendingWeakeningChange.value = PendingWeakeningChange(
                    actionName = actionName,
                    remainingSeconds = sec,
                    isReadyToConfirm = false
                )
                delay(1000L)
            }
            _pendingWeakeningChange.value = PendingWeakeningChange(
                actionName = actionName,
                remainingSeconds = 0,
                isReadyToConfirm = true
            )
        }
        return GateRequirement.COUNTDOWN_15S
    }

    fun confirmPendingWeakening() {
        val current = _pendingWeakeningChange.value ?: return
        if (!current.isReadyToConfirm) return
        val action = pendingWeakeningAction
        pendingWeakeningAction = null
        _pendingWeakeningChange.value = null
        if (action != null) {
            gateScope.launch {
                action()
            }
        }
    }

    fun cancelPendingWeakening() {
        weakeningJob?.cancel()
        weakeningJob = null
        pendingWeakeningAction = null
        _pendingWeakeningChange.value = null
    }

    suspend fun requestPermanentWeakening(actionName: String, execute: suspend () -> Unit) {
        val currentProfile = policyStore.policySnapshot.value.activeProfile
        requestWeakeningWithGate(currentProfile, actionName, execute = execute)
    }

    /**
     * Schedules removal of a private rule after [delaySeconds].
     * UI displays only "1 private rule pending change" + countdown + Cancel.
     */
    fun schedulePrivateRuleRemoval(delaySeconds: Int = PRIVATE_WEAKEN_DELAY_SECONDS, execute: suspend () -> Unit) {
        pendingJob?.cancel()
        pendingJob = gateScope.launch {
            for (sec in delaySeconds downTo 1) {
                _pendingPrivateChange.value = PendingPrivateChange(sec)
                delay(1000L)
            }
            _pendingPrivateChange.value = null
            execute()
        }
    }

    fun cancelPendingPrivateChange() {
        pendingJob?.cancel()
        pendingJob = null
        _pendingPrivateChange.value = null
    }

    companion object {
        private const val TAG = "RuleChangeGate"
        const val PAUSE_DURATION_MS = 5 * 60 * 1000L
        const val PRIVATE_WEAKEN_DELAY_SECONDS = 15
        const val STRICT_WEAKEN_DELAY_SECONDS = 15
    }
}
