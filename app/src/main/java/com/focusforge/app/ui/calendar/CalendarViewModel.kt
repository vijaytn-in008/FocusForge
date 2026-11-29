package com.focusforge.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.data.repository.TimeBlockRepository
import com.focusforge.app.scheduling.BlockType
import com.focusforge.app.scheduling.OccurrenceEngine
import com.focusforge.app.scheduling.PolicyBridge
import com.focusforge.app.scheduling.ResolvedBlock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class CalendarViewMode {
    WEEKLY,
    DAY_DETAIL,
    MONTHLY
}

data class BlockEditorState(
    val editingBlockId: Long = 0L,
    val name: String = "",
    val purpose: String = "",
    val tasks: List<String> = emptyList(),
    val taskDraft: String = "",
    val blockType: BlockType = BlockType.DEEP_WORK,
    val selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 11 * 60,
    val overrideShieldProfile: BlockingProfile? = null,
    val overrideDnsDistraction: Boolean? = null,
    val overrideDnsAdultExtended: Boolean? = null,
    val overrideTimerAutoSuggest: Boolean? = null,
    val overrideDndEnabled: Boolean? = null,
    val isEnabled: Boolean = true,
    val errorMessage: String? = null
)

data class CalendarUiState(
    val allBlocks: List<TimeBlockEntity> = emptyList(),
    val activeBlock: ResolvedBlock? = null,
    val viewMode: CalendarViewMode = CalendarViewMode.WEEKLY,
    val selectedDayIso: Int = 1,
    val todayIso: Int = 1,
    val currentMinuteOfDay: Int = 9 * 60,
    val isEditorOpen: Boolean = false,
    val editor: BlockEditorState = BlockEditorState()
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val timeBlockRepository: TimeBlockRepository,
    private val occurrenceEngine: OccurrenceEngine,
    private val policyBridge: PolicyBridge
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        CalendarUiState(
            selectedDayIso = occurrenceEngine.isoDayOfWeek(System.currentTimeMillis()),
            todayIso = occurrenceEngine.isoDayOfWeek(System.currentTimeMillis()),
            currentMinuteOfDay = occurrenceEngine.minuteOfDay(System.currentTimeMillis())
        )
    )
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                timeBlockRepository.getAllBlocks(),
                policyBridge.activeBlock
            ) { blocks, active ->
                blocks to active
            }.collect { (blocks, active) ->
                val now = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    allBlocks = blocks,
                    activeBlock = active,
                    todayIso = occurrenceEngine.isoDayOfWeek(now),
                    currentMinuteOfDay = occurrenceEngine.minuteOfDay(now)
                )
            }
        }
    }

    fun setViewMode(mode: CalendarViewMode) {
        _uiState.value = _uiState.value.copy(viewMode = mode)
    }

    fun selectDay(isoDay: Int) {
        _uiState.value = _uiState.value.copy(selectedDayIso = isoDay.coerceIn(1, 7))
    }

    fun openNewBlockEditor(
        initialDayIso: Int = _uiState.value.selectedDayIso,
        initialStartMinute: Int = 9 * 60
    ) {
        val clampedStart = initialStartMinute.coerceIn(0, 23 * 60)
        val clampedEnd = (clampedStart + 60).coerceAtMost(23 * 60 + 59)
        _uiState.value = _uiState.value.copy(
            isEditorOpen = true,
            editor = BlockEditorState(
                selectedDays = setOf(initialDayIso.coerceIn(1, 7)),
                startMinuteOfDay = clampedStart,
                endMinuteOfDay = clampedEnd
            )
        )
    }

    fun openEditBlockEditor(block: TimeBlockEntity) {
        val parsedTasks = block.tasks.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val shieldOverride = block.overrideShieldProfile?.let { raw ->
            BlockingProfile.entries.firstOrNull { it.name == raw }
        }
        _uiState.value = _uiState.value.copy(
            isEditorOpen = true,
            editor = BlockEditorState(
                editingBlockId = block.id,
                name = block.name,
                purpose = block.purpose,
                tasks = parsedTasks,
                blockType = BlockType.fromStringOrDefault(block.blockType),
                selectedDays = occurrenceEngine.parseDays(block.daysOfWeek),
                startMinuteOfDay = block.startMinuteOfDay,
                endMinuteOfDay = block.endMinuteOfDay,
                overrideShieldProfile = shieldOverride,
                overrideDnsDistraction = block.overrideDnsDistraction,
                overrideDnsAdultExtended = block.overrideDnsAdultExtended,
                overrideTimerAutoSuggest = block.overrideTimerAutoSuggest,
                overrideDndEnabled = block.overrideDndEnabled,
                isEnabled = block.isEnabled
            )
        )
    }

    fun closeEditor() {
        _uiState.value = _uiState.value.copy(isEditorOpen = false)
    }

    fun updateEditor(transform: (BlockEditorState) -> BlockEditorState) {
        _uiState.value = _uiState.value.copy(
            editor = transform(_uiState.value.editor).copy(errorMessage = null)
        )
    }

    fun addTaskChip(rawTask: String) {
        val trimmed = rawTask.trim().trimEnd(',').trim()
        if (trimmed.isEmpty()) return
        updateEditor { state ->
            if (trimmed in state.tasks) state.copy(taskDraft = "")
            else state.copy(tasks = state.tasks + trimmed, taskDraft = "")
        }
    }

    fun removeTaskChip(task: String) {
        updateEditor { state ->
            state.copy(tasks = state.tasks - task)
        }
    }

    fun toggleDay(isoDay: Int) {
        updateEditor { state ->
            val next = if (isoDay in state.selectedDays) {
                state.selectedDays - isoDay
            } else {
                state.selectedDays + isoDay
            }
            state.copy(selectedDays = next)
        }
    }

    fun saveEditorBlock() {
        val e = _uiState.value.editor
        val cleanName = e.name.trim().ifEmpty { e.blockType.displayName }
        if (e.selectedDays.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                editor = e.copy(errorMessage = "Select at least one day of the week.")
            )
            return
        }
        if (e.endMinuteOfDay <= e.startMinuteOfDay) {
            _uiState.value = _uiState.value.copy(
                editor = e.copy(errorMessage = "End time must be after start time.")
            )
            return
        }

        // Flush any pending task draft
        val finalTasks = if (e.taskDraft.trim().isNotEmpty()) {
            (e.tasks + e.taskDraft.trim()).distinct()
        } else {
            e.tasks
        }

        val candidate = TimeBlockEntity(
            id = e.editingBlockId,
            name = cleanName,
            purpose = e.purpose.trim(),
            tasks = finalTasks.joinToString(", "),
            blockType = e.blockType.name,
            daysOfWeek = occurrenceEngine.formatDays(e.selectedDays),
            startMinuteOfDay = e.startMinuteOfDay,
            endMinuteOfDay = e.endMinuteOfDay,
            overrideShieldProfile = e.overrideShieldProfile?.name,
            overrideDnsDistraction = e.overrideDnsDistraction,
            overrideDnsAdultExtended = e.overrideDnsAdultExtended,
            overrideTimerAutoSuggest = e.overrideTimerAutoSuggest,
            overrideDndEnabled = e.overrideDndEnabled,
            isEnabled = e.isEnabled
        )

        val conflict = occurrenceEngine.findOverlap(candidate, _uiState.value.allBlocks)
        if (conflict != null) {
            _uiState.value = _uiState.value.copy(
                editor = e.copy(
                    errorMessage = "Overlaps with \"${conflict.name}\" (${formatMinutes(conflict.startMinuteOfDay)} – ${formatMinutes(conflict.endMinuteOfDay)})."
                )
            )
            return
        }

        viewModelScope.launch {
            timeBlockRepository.saveBlock(candidate)
            policyBridge.syncWithCurrentTime()
            _uiState.value = _uiState.value.copy(isEditorOpen = false)
        }
    }

    fun deleteEditingBlock() {
        val id = _uiState.value.editor.editingBlockId
        if (id == 0L) {
            closeEditor()
            return
        }
        viewModelScope.launch {
            timeBlockRepository.deleteBlock(id)
            policyBridge.syncWithCurrentTime()
            _uiState.value = _uiState.value.copy(isEditorOpen = false)
        }
    }

    fun toggleBlockEnabled(block: TimeBlockEntity) {
        viewModelScope.launch {
            val updated = block.copy(isEnabled = !block.isEnabled)
            if (updated.isEnabled) {
                val conflict = occurrenceEngine.findOverlap(updated, _uiState.value.allBlocks)
                if (conflict != null) return@launch
            }
            timeBlockRepository.saveBlock(updated)
            policyBridge.syncWithCurrentTime()
        }
    }

    fun blocksForDay(isoDay: Int): List<TimeBlockEntity> {
        return occurrenceEngine.blocksForDay(_uiState.value.allBlocks, isoDay)
    }

    companion object {
        fun formatMinutes(minuteOfDay: Int): String {
            val clamped = minuteOfDay.coerceIn(0, 1439)
            val h24 = clamped / 60
            val m = clamped % 60
            val amPm = if (h24 < 12) "AM" else "PM"
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            return "%d:%02d %s".format(h12, m, amPm)
        }

        fun isoDayShortName(isoDay: Int): String = when (isoDay) {
            1 -> "Mon"
            2 -> "Tue"
            3 -> "Wed"
            4 -> "Thu"
            5 -> "Fri"
            6 -> "Sat"
            7 -> "Sun"
            else -> ""
        }
    }
}
