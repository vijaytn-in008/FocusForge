package com.focusforge.app.ui.calendar

import android.content.Context
import android.text.format.DateFormat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.CustomBlockCategoryDao
import com.focusforge.app.data.local.dao.TaskDao
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityGoalHistoryEntity
import com.focusforge.app.data.local.entity.ActivityGoalType
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.ActivityLogSource
import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TaskStatus
import com.focusforge.app.data.local.entity.TaskUpdateEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.data.repository.PolicyStore
import com.focusforge.app.data.repository.TimeBlockRepository
import com.focusforge.app.enforcement.PendingWeakeningChange
import com.focusforge.app.enforcement.RuleChangeGate
import com.focusforge.app.scheduling.ActivityProgressCalculator
import com.focusforge.app.scheduling.BlockType
import com.focusforge.app.scheduling.DayBlockSegment
import com.focusforge.app.scheduling.OccurrenceEngine
import com.focusforge.app.scheduling.PendingAttendancePrompt
import com.focusforge.app.scheduling.PendingSleepPrompt
import com.focusforge.app.scheduling.PolicyBridge
import com.focusforge.app.scheduling.ReminderScheduler
import com.focusforge.app.scheduling.ResolvedBlock
import com.focusforge.app.service.TimerService
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

enum class ScheduleSection(val label: String) {
    CALENDAR("Calendar"),
    TASKS("Tasks"),
    ACTIVITIES("Activities")
}

enum class CreateItemKind(val label: String) {
    TASK("Task"),
    EVENT("Event"),
    ACTIVITY("Activity")
}

enum class CalendarViewMode {
    WEEKLY,
    DAY_DETAIL,
    MONTHLY
}

data class ActivityProgressItem(
    val activity: ActivityEntity,
    val weeklyProgress: Int,
    val weekStart: String,
    val showNextGoalCard: Boolean
)

data class TaskDraftState(
    val editingTaskId: Long = 0L,
    val objective: String = "",
    val dueDate: String? = null,
    val scheduledBlockId: Long? = null,
    val activityId: Long? = null,
    val reminderMinuteOfDay: Int? = null,
    val autoStartTimerOnReminder: Boolean = false,
    val scheduleAsTimeBlock: Boolean = false,
    val blockStartMinute: Int = 9 * 60,
    val blockEndMinute: Int = 10 * 60,
    val errorMessage: String? = null
)

data class ActivityDraftState(
    val editingActivityId: Long = 0L,
    val name: String = "",
    val goalType: ActivityGoalType = ActivityGoalType.TIMES_PER_WEEK,
    val goalValue: Int = 3,
    val reminderMinuteOfDay: Int? = null,
    val autoStartTimerOnReminder: Boolean = false,
    val scheduleAsTimeBlock: Boolean = false,
    val selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val blockStartMinute: Int = 18 * 60,
    val blockEndMinute: Int = 19 * 60,
    val errorMessage: String? = null
)

data class BlockEditorState(
    val editingBlockId: Long = 0L,
    val name: String = "",
    val purpose: String = "",
    val tasks: List<String> = emptyList(),
    val taskDraft: String = "",
    val blockType: BlockType = BlockType.DEEP_WORK,
    val customCategoryId: Long? = null,
    val selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5),
    val startMinuteOfDay: Int = 9 * 60,
    val endMinuteOfDay: Int = 11 * 60,
    val allowOverlap: Boolean = false,
    val activityId: Long? = null,
    val reminderMinuteOfDay: Int? = null,
    val autoStartTimerOnReminder: Boolean = false,
    val overrideShieldProfile: BlockingProfile? = null,
    val overrideDnsDistraction: Boolean? = null,
    val overrideDnsAdultExtended: Boolean? = null,
    val overrideTimerAutoSuggest: Boolean? = null,
    val overrideDndEnabled: Boolean? = null,
    val isEnabled: Boolean = true,
    val errorMessage: String? = null
)

data class CalendarUiState(
    val activeSection: ScheduleSection = ScheduleSection.CALENDAR,
    val allBlocks: List<TimeBlockEntity> = emptyList(),
    val customCategories: List<CustomBlockCategoryEntity> = emptyList(),
    val allTasks: List<TaskEntity> = emptyList(),
    val activityItems: List<ActivityProgressItem> = emptyList(),
    val activeBlock: ResolvedBlock? = null,
    val viewMode: CalendarViewMode = CalendarViewMode.WEEKLY,
    val selectedDayIso: Int = 1,
    val todayIso: Int = 1,
    val currentMinuteOfDay: Int = 9 * 60,
    val is24HourDevice: Boolean = false,
    val isEditorOpen: Boolean = false,
    val createKind: CreateItemKind = CreateItemKind.EVENT,
    val editor: BlockEditorState = BlockEditorState(),
    val taskDraft: TaskDraftState = TaskDraftState(),
    val activityDraft: ActivityDraftState = ActivityDraftState(),
    val completingTask: TaskEntity? = null,
    val pendingAttendance: PendingAttendancePrompt? = null,
    val pendingSleep: PendingSleepPrompt? = null,
    val pendingWeakeningChange: PendingWeakeningChange? = null,
    val showCustomCategoryDialog: Boolean = false
)

@HiltViewModel
class CalendarViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeBlockRepository: TimeBlockRepository,
    private val customBlockCategoryDao: CustomBlockCategoryDao,
    private val taskDao: TaskDao,
    private val activityDao: ActivityDao,
    private val occurrenceEngine: OccurrenceEngine,
    private val policyBridge: PolicyBridge,
    private val policyStore: PolicyStore,
    private val ruleChangeGate: RuleChangeGate,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val prefs = context.getSharedPreferences("focusforge_schedule_prefs", Context.MODE_PRIVATE)

    private val initialKind = run {
        val raw = prefs.getString("last_create_kind", CreateItemKind.EVENT.name)
        CreateItemKind.entries.firstOrNull { it.name == raw } ?: CreateItemKind.EVENT
    }

    private val _uiState = MutableStateFlow(
        CalendarUiState(
            selectedDayIso = occurrenceEngine.isoDayOfWeek(System.currentTimeMillis()),
            todayIso = occurrenceEngine.isoDayOfWeek(System.currentTimeMillis()),
            currentMinuteOfDay = occurrenceEngine.minuteOfDay(System.currentTimeMillis()),
            is24HourDevice = DateFormat.is24HourFormat(context),
            createKind = initialKind
        )
    )
    val uiState: StateFlow<CalendarUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                timeBlockRepository.getAllBlocks(),
                customBlockCategoryDao.getAllCategories(),
                taskDao.getAllTasks(),
                policyBridge.activeBlock
            ) { blocks, categories, tasks, active ->
                ScheduleDataBundle(blocks, categories, tasks, active)
            }.collect { data ->
                val now = System.currentTimeMillis()
                _uiState.value = _uiState.value.copy(
                    allBlocks = data.blocks,
                    customCategories = data.categories,
                    allTasks = data.tasks,
                    activeBlock = data.active,
                    todayIso = occurrenceEngine.isoDayOfWeek(now),
                    currentMinuteOfDay = occurrenceEngine.minuteOfDay(now),
                    is24HourDevice = DateFormat.is24HourFormat(context)
                )
            }
        }

        viewModelScope.launch {
            val (weekStart, weekEnd) = ActivityProgressCalculator.weekBounds(System.currentTimeMillis())
            combine(
                activityDao.getActiveActivities(),
                activityDao.getAllLogs(),
                activityDao.getGoalHistoryForWeek(weekStart)
            ) { activities, logs, histories ->
                activities.map { activity ->
                    val progress = ActivityProgressCalculator.computeWeeklyProgress(activity, logs, weekStart, weekEnd)
                    val hist = histories.firstOrNull { it.activityId == activity.id }
                    ActivityProgressItem(
                        activity = activity,
                        weeklyProgress = progress,
                        weekStart = weekStart,
                        showNextGoalCard = ActivityProgressCalculator.isNextGoalDue(activity, progress, hist)
                    )
                }
            }.collect { items ->
                _uiState.value = _uiState.value.copy(activityItems = items)
            }
        }

        viewModelScope.launch {
            policyBridge.pendingAttendancePrompt.collect { prompt ->
                _uiState.value = _uiState.value.copy(pendingAttendance = prompt)
            }
        }

        viewModelScope.launch {
            policyBridge.pendingSleepPrompt.collect { prompt ->
                _uiState.value = _uiState.value.copy(pendingSleep = prompt)
            }
        }

        viewModelScope.launch {
            ruleChangeGate.pendingWeakeningChange.collect { pending ->
                _uiState.value = _uiState.value.copy(pendingWeakeningChange = pending)
            }
        }
    }

    fun setSection(section: ScheduleSection) {
        _uiState.value = _uiState.value.copy(activeSection = section)
    }

    fun setViewMode(mode: CalendarViewMode) {
        _uiState.value = _uiState.value.copy(viewMode = mode)
    }

    fun selectDay(isoDay: Int) {
        _uiState.value = _uiState.value.copy(selectedDayIso = isoDay.coerceIn(1, 7))
    }

    fun setCreateKind(kind: CreateItemKind) {
        prefs.edit().putString("last_create_kind", kind.name).apply()
        _uiState.value = _uiState.value.copy(createKind = kind)
    }

    fun openCreateFlow(
        initialKind: CreateItemKind = _uiState.value.createKind,
        initialDayIso: Int = _uiState.value.selectedDayIso,
        initialStartMinute: Int = 9 * 60
    ) {
        val clampedStart = initialStartMinute.coerceIn(0, 23 * 60 + 59)
        val clampedEnd = (clampedStart + 60) % 1440
        _uiState.value = _uiState.value.copy(
            isEditorOpen = true,
            createKind = initialKind,
            editor = BlockEditorState(
                selectedDays = setOf(initialDayIso.coerceIn(1, 7)),
                startMinuteOfDay = clampedStart,
                endMinuteOfDay = clampedEnd
            ),
            taskDraft = TaskDraftState(),
            activityDraft = ActivityDraftState()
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
            createKind = CreateItemKind.EVENT,
            editor = BlockEditorState(
                editingBlockId = block.id,
                name = block.name,
                purpose = block.purpose,
                tasks = parsedTasks,
                blockType = BlockType.fromStringOrDefault(block.blockType),
                customCategoryId = block.customCategoryId,
                selectedDays = occurrenceEngine.parseDays(block.daysOfWeek),
                startMinuteOfDay = block.startMinuteOfDay,
                endMinuteOfDay = block.endMinuteOfDay,
                activityId = block.activityId,
                reminderMinuteOfDay = block.reminderMinuteOfDay,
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

    fun updateTaskDraft(transform: (TaskDraftState) -> TaskDraftState) {
        _uiState.value = _uiState.value.copy(
            taskDraft = transform(_uiState.value.taskDraft).copy(errorMessage = null)
        )
    }

    fun updateActivityDraft(transform: (ActivityDraftState) -> ActivityDraftState) {
        _uiState.value = _uiState.value.copy(
            activityDraft = transform(_uiState.value.activityDraft).copy(errorMessage = null)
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
        updateEditor { state -> state.copy(tasks = state.tasks - task) }
    }

    fun toggleDay(isoDay: Int) {
        updateEditor { state ->
            val next = if (isoDay in state.selectedDays) state.selectedDays - isoDay else state.selectedDays + isoDay
            state.copy(selectedDays = next)
        }
    }

    // --- Save Event (with overnight support & STRICT gate on weakening) ---
    fun saveEditorBlock() {
        val e = _uiState.value.editor
        val cleanName = e.name.trim().ifEmpty {
            val catName = e.customCategoryId?.let { id ->
                _uiState.value.customCategories.firstOrNull { it.id == id }?.name
            }
            catName ?: e.blockType.displayName
        }
        if (e.selectedDays.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                editor = e.copy(errorMessage = "Select at least one day of the week.")
            )
            return
        }
        if (e.endMinuteOfDay == e.startMinuteOfDay) {
            _uiState.value = _uiState.value.copy(
                editor = e.copy(errorMessage = "Start and end time cannot be identical.")
            )
            return
        }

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
            customCategoryId = e.customCategoryId,
            daysOfWeek = occurrenceEngine.formatDays(e.selectedDays),
            startMinuteOfDay = e.startMinuteOfDay,
            endMinuteOfDay = e.endMinuteOfDay,
            activityId = e.activityId,
            reminderMinuteOfDay = e.reminderMinuteOfDay,
            overrideShieldProfile = e.overrideShieldProfile?.name,
            overrideDnsDistraction = e.overrideDnsDistraction,
            overrideDnsAdultExtended = e.overrideDnsAdultExtended,
            overrideTimerAutoSuggest = e.overrideTimerAutoSuggest,
            overrideDndEnabled = e.overrideDndEnabled,
            isEnabled = e.isEnabled,
            updatedAt = System.currentTimeMillis()
        )

        if (!e.allowOverlap) {
            val conflict = occurrenceEngine.findOverlap(candidate, _uiState.value.allBlocks)
            if (conflict != null) {
                val is24h = _uiState.value.is24HourDevice
                _uiState.value = _uiState.value.copy(
                    editor = e.copy(
                        errorMessage = "Overlaps with \"${conflict.name}\" (${formatMinutes(conflict.startMinuteOfDay, is24h)} – ${formatMinutes(conflict.endMinuteOfDay, is24h)}). Enable 'Allow overlap' below to save anyway."
                    )
                )
                return
            }
        }

        viewModelScope.launch {
            val savedId = timeBlockRepository.saveBlock(candidate)
            e.reminderMinuteOfDay?.let { remMin ->
                val sessionType = if (e.blockType == BlockType.SHALLOW_WORK) SessionType.SHALLOW else SessionType.DEEP
                scheduleReminderForMinute(
                    kind = "Event",
                    title = cleanName,
                    subtitle = e.purpose,
                    minuteOfDay = remMin,
                    requestCode = 5000 + savedId.toInt(),
                    autoStartTimer = e.autoStartTimerOnReminder,
                    durationMinutes = candidate.durationMinutes,
                    sessionType = sessionType
                )
            }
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
        val activeProfile = policyStore.policySnapshot.value.activeProfile
        viewModelScope.launch {
            ruleChangeGate.requestWeakeningWithGate(activeProfile, "Delete scheduled event") {
                timeBlockRepository.deleteBlock(id)
                policyBridge.syncWithCurrentTime()
                _uiState.value = _uiState.value.copy(isEditorOpen = false)
            }
        }
    }

    fun toggleBlockEnabled(block: TimeBlockEntity) {
        val nextEnabled = !block.isEnabled
        viewModelScope.launch {
            if (!nextEnabled) {
                val activeProfile = policyStore.policySnapshot.value.activeProfile
                ruleChangeGate.requestWeakeningWithGate(activeProfile, "Disable ${block.name}") {
                    timeBlockRepository.saveBlock(block.copy(isEnabled = false, updatedAt = System.currentTimeMillis()))
                    policyBridge.syncWithCurrentTime()
                }
            } else {
                val updated = block.copy(isEnabled = true, updatedAt = System.currentTimeMillis())
                if (occurrenceEngine.findOverlap(updated, _uiState.value.allBlocks) != null) return@launch
                timeBlockRepository.saveBlock(updated)
                policyBridge.syncWithCurrentTime()
            }
        }
    }

    // --- Custom Categories ---
    fun setShowCustomCategoryDialog(show: Boolean) {
        _uiState.value = _uiState.value.copy(showCustomCategoryDialog = show)
    }

    fun createCustomCategory(
        name: String,
        emoji: String,
        shieldProfile: BlockingProfile,
        dnsDistraction: Boolean,
        timerAutoSuggest: Boolean,
        dndEnabled: Boolean
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val id = customBlockCategoryDao.insert(
                CustomBlockCategoryEntity(
                    name = trimmed,
                    emoji = emoji.ifBlank { "📌" },
                    defaultShieldProfile = shieldProfile.name,
                    defaultDnsDistraction = dnsDistraction,
                    defaultTimerAutoSuggest = timerAutoSuggest,
                    defaultDndEnabled = dndEnabled
                )
            )
            _uiState.value = _uiState.value.copy(
                showCustomCategoryDialog = false,
                editor = _uiState.value.editor.copy(customCategoryId = id)
            )
        }
    }

    // --- Zero-Friction Task Creation & Completion (NEUTRAL: no gate) ---
    fun saveTaskFromFlow() {
        val t = _uiState.value.taskDraft
        val objective = t.objective.trim()
        if (objective.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                taskDraft = t.copy(errorMessage = "Enter what you want to get done.")
            )
            return
        }
        viewModelScope.launch {
            var blockId = t.scheduledBlockId
            var blockDuration = 25
            if (t.scheduleAsTimeBlock && t.blockStartMinute != t.blockEndMinute) {
                val todayIso = _uiState.value.todayIso
                val newBlock = TimeBlockEntity(
                    name = objective,
                    blockType = BlockType.DEEP_WORK.name,
                    daysOfWeek = todayIso.toString(),
                    startMinuteOfDay = t.blockStartMinute,
                    endMinuteOfDay = t.blockEndMinute,
                    activityId = t.activityId,
                    reminderMinuteOfDay = t.reminderMinuteOfDay
                )
                blockId = timeBlockRepository.saveBlock(newBlock)
                blockDuration = newBlock.durationMinutes
                policyBridge.syncWithCurrentTime()
            }

            val reminderMillis = t.reminderMinuteOfDay?.let { computeNextMillisForMinute(it) }
            val taskId = taskDao.insertTask(
                TaskEntity(
                    title = objective,
                    dueDate = t.dueDate ?: if (t.scheduleAsTimeBlock) ActivityProgressCalculator.dateKey(System.currentTimeMillis()) else null,
                    scheduledBlockId = blockId,
                    scheduledDate = if (blockId != null) ActivityProgressCalculator.dateKey(System.currentTimeMillis()) else null,
                    activityId = t.activityId,
                    reminderAtMillis = reminderMillis
                )
            )
            if (reminderMillis != null) {
                reminderScheduler.scheduleReminder(
                    requestCode = 6000 + taskId.toInt(),
                    triggerAtMillis = reminderMillis,
                    kind = "Task",
                    title = objective,
                    subtitle = "Scheduled task reminder",
                    autoStartTimer = t.autoStartTimerOnReminder,
                    durationMinutes = blockDuration,
                    sessionType = SessionType.DEEP
                )
            }
            _uiState.value = _uiState.value.copy(isEditorOpen = false)
        }
    }

    fun onTickTask(task: TaskEntity) {
        if (task.status == TaskStatus.DONE.name) {
            // Re-open task neutrally
            viewModelScope.launch {
                taskDao.updateTask(
                    task.copy(
                        status = TaskStatus.OPEN.name,
                        doneAt = null,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        } else {
            // Mark done immediately so ticking is never blocked, and open lightweight completion sheet
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                taskDao.updateTask(
                    task.copy(
                        status = TaskStatus.DONE.name,
                        doneAt = now,
                        updatedAt = now
                    )
                )
                _uiState.value = _uiState.value.copy(completingTask = task)
            }
        }
    }

    fun submitTaskCompletion(
        task: TaskEntity,
        progressNote: String?,
        status: TaskStatus,
        nextAction: String?,
        addFollowUpToInbox: Boolean
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            taskDao.updateTask(
                task.copy(
                    status = status.name,
                    doneAt = if (status == TaskStatus.DONE) now else null,
                    updatedAt = now
                )
            )
            taskDao.insertTaskUpdate(
                TaskUpdateEntity(
                    taskId = task.id,
                    progressNote = progressNote?.trim()?.takeIf { it.isNotEmpty() },
                    status = status.name,
                    nextAction = nextAction?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now
                )
            )
            val cleanNext = nextAction?.trim().orEmpty()
            if (addFollowUpToInbox && cleanNext.isNotEmpty()) {
                taskDao.insertTask(
                    TaskEntity(
                        title = cleanNext,
                        dueDate = null,
                        activityId = task.activityId,
                        status = TaskStatus.OPEN.name
                    )
                )
            }
            _uiState.value = _uiState.value.copy(completingTask = null)
        }
    }

    fun skipTaskCompletion() {
        _uiState.value = _uiState.value.copy(completingTask = null)
    }

    // --- Zero-Friction Activity Creation, Logging & Next Goal (NEUTRAL: no gate) ---
    fun saveActivityFromFlow() {
        val a = _uiState.value.activityDraft
        val cleanName = a.name.trim()
        if (cleanName.isEmpty()) {
            _uiState.value = _uiState.value.copy(
                activityDraft = a.copy(errorMessage = "Enter an activity name.")
            )
            return
        }
        viewModelScope.launch {
            val actId = activityDao.insertActivity(
                ActivityEntity(
                    id = a.editingActivityId,
                    name = cleanName,
                    goalType = a.goalType.name,
                    goalValue = if (a.goalType == ActivityGoalType.NONE) null else a.goalValue.coerceAtLeast(1)
                )
            )
            var durationMin = 30
            if (a.scheduleAsTimeBlock && a.blockStartMinute != a.blockEndMinute && a.selectedDays.isNotEmpty()) {
                val actBlock = TimeBlockEntity(
                    name = cleanName,
                    blockType = BlockType.SHALLOW_WORK.name,
                    daysOfWeek = occurrenceEngine.formatDays(a.selectedDays),
                    startMinuteOfDay = a.blockStartMinute,
                    endMinuteOfDay = a.blockEndMinute,
                    activityId = actId,
                    reminderMinuteOfDay = a.reminderMinuteOfDay
                )
                timeBlockRepository.saveBlock(actBlock)
                durationMin = actBlock.durationMinutes
                policyBridge.syncWithCurrentTime()
            }
            a.reminderMinuteOfDay?.let { remMin ->
                scheduleReminderForMinute(
                    kind = "Activity",
                    title = cleanName,
                    subtitle = "Time for your weekly activity",
                    minuteOfDay = remMin,
                    requestCode = 7000 + actId.toInt(),
                    autoStartTimer = a.autoStartTimerOnReminder,
                    durationMinutes = durationMin,
                    sessionType = SessionType.SHALLOW
                )
            }
            _uiState.value = _uiState.value.copy(isEditorOpen = false)
        }
    }

    fun logActivityQuick(activity: ActivityEntity, optionalMinutes: Int? = null) {
        viewModelScope.launch {
            activityDao.insertLog(
                ActivityLogEntity(
                    activityId = activity.id,
                    date = ActivityProgressCalculator.dateKey(System.currentTimeMillis()),
                    minutes = optionalMinutes,
                    source = ActivityLogSource.QUICK_TAP.name
                )
            )
        }
    }

    fun chooseNextGoal(activity: ActivityEntity, weekStart: String, nextGoal: Int) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val safeGoal = nextGoal.coerceAtLeast(1)
            activityDao.updateActivity(activity.copy(goalValue = safeGoal, updatedAt = now))
            val existing = activityDao.getGoalHistory(activity.id, weekStart)
            activityDao.upsertGoalHistory(
                (existing ?: ActivityGoalHistoryEntity(
                    activityId = activity.id,
                    weekStart = weekStart,
                    goalValue = activity.goalValue ?: safeGoal
                )).copy(nextGoalValue = safeGoal, dismissedAt = now, updatedAt = now)
            )
        }
    }

    fun dismissNextGoal(activity: ActivityEntity, weekStart: String) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val existing = activityDao.getGoalHistory(activity.id, weekStart)
            activityDao.upsertGoalHistory(
                (existing ?: ActivityGoalHistoryEntity(
                    activityId = activity.id,
                    weekStart = weekStart,
                    goalValue = activity.goalValue ?: 1
                )).copy(dismissedAt = now, updatedAt = now)
            )
        }
    }

    // --- Event Attendance & Sleep Completion ---
    fun submitAttendance(prompt: PendingAttendancePrompt, attendance: BlockAttendance) {
        viewModelScope.launch {
            policyBridge.submitAttendance(prompt.runId, prompt.block, attendance)
        }
    }

    fun dismissAttendance() {
        policyBridge.dismissAttendancePrompt()
    }

    fun submitSleepLog(
        prompt: PendingSleepPrompt,
        completedAsScheduled: Boolean,
        asleepMinuteOfDay: Int,
        awakeMinuteOfDay: Int
    ) {
        viewModelScope.launch {
            policyBridge.submitSleepLog(prompt.runId, completedAsScheduled, asleepMinuteOfDay, awakeMinuteOfDay)
        }
    }

    fun dismissSleepPrompt() {
        policyBridge.dismissSleepPrompt()
    }

    fun startTimerForBlock(block: TimeBlockEntity) {
        val type = BlockType.fromStringOrDefault(block.blockType)
        val sessionType = if (type == BlockType.SHALLOW_WORK) SessionType.SHALLOW else SessionType.DEEP
        TimerService.startTimer(
            context = context,
            subject = block.name,
            topic = block.purpose,
            durationSeconds = block.durationMinutes * 60,
            sessionType = sessionType
        )
    }

    fun confirmPendingWeakening() = ruleChangeGate.confirmPendingWeakening()
    fun cancelPendingWeakening() = ruleChangeGate.cancelPendingWeakening()

    fun blocksForDay(isoDay: Int): List<TimeBlockEntity> {
        return occurrenceEngine.blocksForDay(_uiState.value.allBlocks, isoDay)
    }

    fun segmentsForDay(isoDay: Int): List<DayBlockSegment> {
        return occurrenceEngine.segmentsForDay(_uiState.value.allBlocks, isoDay)
    }

    fun tasksForBlock(blockId: Long): List<TaskEntity> {
        return _uiState.value.allTasks.filter { it.scheduledBlockId == blockId && !it.deleted }
    }

    private fun scheduleReminderForMinute(
        kind: String,
        title: String,
        subtitle: String,
        minuteOfDay: Int,
        requestCode: Int,
        autoStartTimer: Boolean = false,
        durationMinutes: Int = 25,
        sessionType: SessionType = SessionType.DEEP
    ) {
        val triggerAt = computeNextMillisForMinute(minuteOfDay)
        reminderScheduler.scheduleReminder(
            requestCode = requestCode,
            triggerAtMillis = triggerAt,
            kind = kind,
            title = title,
            subtitle = subtitle,
            autoStartTimer = autoStartTimer,
            durationMinutes = durationMinutes,
            sessionType = sessionType
        )
    }

    private fun computeNextMillisForMinute(minuteOfDay: Int): Long {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= now) {
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis
    }

    private data class ScheduleDataBundle(
        val blocks: List<TimeBlockEntity>,
        val categories: List<CustomBlockCategoryEntity>,
        val tasks: List<TaskEntity>,
        val active: ResolvedBlock?
    )

    companion object {
        fun formatMinutes(minuteOfDay: Int, is24Hour: Boolean = false): String {
            val clamped = minuteOfDay.coerceIn(0, 1439)
            val h24 = clamped / 60
            val m = clamped % 60
            if (is24Hour) {
                return "%02d:%02d".format(h24, m)
            }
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
