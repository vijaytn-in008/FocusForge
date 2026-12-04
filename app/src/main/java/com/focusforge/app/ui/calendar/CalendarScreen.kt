package com.focusforge.app.ui.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.focusforge.app.data.local.entity.ActivityGoalType
import com.focusforge.app.data.local.entity.BlockAttendance
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TaskStatus
import com.focusforge.app.scheduling.ActivityProgressCalculator
import com.focusforge.app.scheduling.PendingAttendancePrompt
import com.focusforge.app.scheduling.PendingSleepPrompt
import com.focusforge.app.ui.components.ForgeCard
import com.focusforge.app.ui.components.StrictWeakeningGateDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    viewModel: CalendarViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val pendingWidgetAction by com.focusforge.app.widget.WidgetActionBus.pendingAction.collectAsState()

    androidx.compose.runtime.LaunchedEffect(pendingWidgetAction) {
        when (pendingWidgetAction) {
            com.focusforge.app.widget.KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK -> {
                viewModel.openCreateFlow(CreateItemKind.EVENT)
                com.focusforge.app.widget.WidgetActionBus.consume()
            }
            com.focusforge.app.widget.KoorVaalWidgetUpdater.ACTION_CREATE_TASK -> {
                viewModel.setSection(ScheduleSection.TASKS)
                viewModel.openCreateFlow(CreateItemKind.TASK)
                com.focusforge.app.widget.WidgetActionBus.consume()
            }
            com.focusforge.app.widget.KoorVaalWidgetUpdater.ACTION_LOG_ACTIVITY -> {
                viewModel.setSection(ScheduleSection.ACTIVITIES)
                viewModel.openCreateFlow(CreateItemKind.ACTIVITY)
                com.focusforge.app.widget.WidgetActionBus.consume()
            }
        }
    }

    uiState.pendingWeakeningChange?.let { pending ->
        StrictWeakeningGateDialog(
            pending = pending,
            onConfirm = viewModel::confirmPendingWeakening,
            onCancel = viewModel::cancelPendingWeakening
        )
    }

    uiState.completingTask?.let { task ->
        TaskCompletionDialog(
            task = task,
            onSave = { note, status, nextAction, addFollowUp ->
                viewModel.submitTaskCompletion(task, note, status, nextAction, addFollowUp)
            },
            onSkip = viewModel::skipTaskCompletion
        )
    }

    uiState.pendingAttendance?.let { prompt ->
        EventAttendanceDialog(
            prompt = prompt,
            onSubmit = { att, note -> viewModel.submitAttendance(prompt, att, note) },
            onSkip = viewModel::dismissAttendance
        )
    }

    uiState.pendingSleep?.let { prompt ->
        SleepCompletionDialog(
            prompt = prompt,
            is24HourDevice = uiState.is24HourDevice,
            onSave = { completedAsSched, asleepMin, awakeMin, quality, note ->
                viewModel.submitSleepLog(prompt, completedAsSched, asleepMin, awakeMin, quality, note)
            },
            onSkip = viewModel::dismissSleepPrompt
        )
    }

    var taskToDelete by remember { mutableStateOf<TaskEntity?>(null) }
    var activityToDelete by remember { mutableStateOf<com.focusforge.app.data.local.entity.ActivityEntity?>(null) }

    taskToDelete?.let { task ->
        AlertDialog(
            onDismissRequest = { taskToDelete = null },
            title = { Text("Delete Task '${task.title}'?") },
            text = {
                Text("Do you want to keep the completion status & history for this task?")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteTask(task, keepStatus = false)
                            taskToDelete = null
                        }
                    ) {
                        Text("No", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            viewModel.deleteTask(task, keepStatus = true)
                            taskToDelete = null
                        }
                    ) {
                        Text("Yes, Keep")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { taskToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    activityToDelete?.let { act ->
        AlertDialog(
            onDismissRequest = { activityToDelete = null },
            title = { Text("Delete Activity '${act.name}'?") },
            text = {
                Text("Do you want to keep your past status & progress logs for this activity?")
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            viewModel.deleteActivity(act, keepStatus = false)
                            activityToDelete = null
                        }
                    ) {
                        Text("No", color = MaterialTheme.colorScheme.error)
                    }
                    Button(
                        onClick = {
                            viewModel.deleteActivity(act, keepStatus = true)
                            activityToDelete = null
                        }
                    ) {
                        Text("Yes, Keep")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { activityToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (uiState.isEditorOpen) {
        BlockEditorScreen(
            createKind = uiState.createKind,
            eventState = uiState.editor,
            taskState = uiState.taskDraft,
            activityState = uiState.activityDraft,
            customCategories = uiState.customCategories,
            editingCustomCategory = uiState.editingCustomCategory,
            activities = uiState.activityItems.map { it.activity },
            availableBlocks = uiState.allBlocks,
            allTasks = uiState.allTasks,
            installedApps = uiState.installedApps,
            appCategories = uiState.appCategories,
            is24HourDevice = uiState.is24HourDevice,
            showCustomCategoryDialog = uiState.showCustomCategoryDialog,
            onSelectKind = viewModel::setCreateKind,
            onUpdateEvent = viewModel::updateEditor,
            onUpdateTask = viewModel::updateTaskDraft,
            onUpdateActivity = viewModel::updateActivityDraft,
            onToggleDay = viewModel::toggleDay,
            onSaveEvent = viewModel::saveEditorBlock,
            onSaveTask = viewModel::saveTaskFromFlow,
            onSaveActivity = viewModel::saveActivityFromFlow,
            onDeleteEvent = viewModel::deleteEditingBlock,
            onOpenCustomCategoryDialog = viewModel::setShowCustomCategoryDialog,
            onSaveCustomCategory = viewModel::saveCustomCategory,
            onDeleteCustomCategory = viewModel::deleteCustomCategory,
            onDismiss = viewModel::closeEditor
        )
        return
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text("Schedule") },
                actions = {
                    if (uiState.activeSection == ScheduleSection.CALENDAR) {
                        Row(
                            modifier = Modifier.padding(end = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = uiState.viewMode == CalendarViewMode.WEEKLY,
                                onClick = { viewModel.setViewMode(CalendarViewMode.WEEKLY) },
                                label = { Text("Week") }
                            )
                            FilterChip(
                                selected = uiState.viewMode == CalendarViewMode.DAY_DETAIL,
                                onClick = { viewModel.setViewMode(CalendarViewMode.DAY_DETAIL) },
                                label = { Text("Day") }
                            )
                            FilterChip(
                                selected = uiState.viewMode == CalendarViewMode.MONTHLY,
                                onClick = { viewModel.setViewMode(CalendarViewMode.MONTHLY) },
                                label = { Text("Month") }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val defaultKind = when (uiState.activeSection) {
                        ScheduleSection.TASKS -> CreateItemKind.TASK
                        ScheduleSection.ACTIVITIES -> CreateItemKind.ACTIVITY
                        ScheduleSection.CALENDAR -> uiState.createKind
                    }
                    viewModel.openCreateFlow(initialKind = defaultKind)
                }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Segmented control: Calendar | Tasks | Activities
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ScheduleSection.entries.forEach { section ->
                        val selected = uiState.activeSection == section
                        Surface(
                            onClick = { viewModel.setSection(section) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) com.focusforge.app.ui.theme.Emerald600 else androidx.compose.ui.graphics.Color.Transparent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            when (uiState.activeSection) {
                ScheduleSection.CALENDAR -> {
                    val customCatMap = remember(uiState.customCategories) {
                        uiState.customCategories.associateBy { it.id }
                    }
                    when (uiState.viewMode) {
                        CalendarViewMode.WEEKLY -> {
                            WeeklyCalendarView(
                                todayIso = uiState.todayIso,
                                currentMinuteOfDay = uiState.currentMinuteOfDay,
                                is24HourDevice = uiState.is24HourDevice,
                                activeBlockId = uiState.activeBlock?.block?.id,
                                customCategories = customCatMap,
                                segmentsForDay = { isoDay -> viewModel.segmentsForDay(isoDay) },
                                onDayHeaderClick = { isoDay ->
                                    viewModel.selectDay(isoDay)
                                    viewModel.setViewMode(CalendarViewMode.DAY_DETAIL)
                                },
                                onEmptySlotClick = { isoDay, startMin ->
                                    viewModel.openCreateFlow(CreateItemKind.EVENT, isoDay, startMin)
                                },
                                onBlockClick = viewModel::openEditBlockEditor
                            )
                        }
                        CalendarViewMode.DAY_DETAIL -> {
                            val selectedDateKey = remember(uiState.selectedDayIso, uiState.todayIso) {
                                val c = java.util.Calendar.getInstance()
                                val diff = (uiState.selectedDayIso - uiState.todayIso + 7) % 7
                                c.add(java.util.Calendar.DAY_OF_YEAR, diff)
                                com.focusforge.app.scheduling.ActivityProgressCalculator.dateKey(c.timeInMillis)
                            }
                            DayDetailView(
                                selectedDayIso = uiState.selectedDayIso,
                                todayIso = uiState.todayIso,
                                is24HourDevice = uiState.is24HourDevice,
                                activeBlockId = uiState.activeBlock?.block?.id,
                                customCategories = customCatMap,
                                blocks = viewModel.blocksForDay(uiState.selectedDayIso, selectedDateKey),
                                tasksForBlock = viewModel::tasksForBlock,
                                onSelectDay = viewModel::selectDay,
                                onAddBlockForDay = { isoDay -> viewModel.openCreateFlow(CreateItemKind.EVENT, isoDay) },
                                onBlockClick = viewModel::openEditBlockEditor,
                                onToggleEnabled = viewModel::toggleBlockEnabled,
                                onStartTimerForBlock = viewModel::startTimerForBlock,
                                onTickTask = viewModel::onTickTask,
                                blockRunsById = if (uiState.selectedDayIso == uiState.todayIso) uiState.todayBlockRuns else emptyMap()
                            )
                        }
                        CalendarViewMode.MONTHLY -> {
                            MonthlyCalendarView(
                                is24HourDevice = uiState.is24HourDevice,
                                activeBlockId = uiState.activeBlock?.block?.id,
                                customCategories = customCatMap,
                                blocksForDay = { isoDay, dateKey -> viewModel.blocksForDay(isoDay, dateKey) },
                                onDaySelected = viewModel::selectDay,
                                onBlockClick = viewModel::openEditBlockEditor,
                                onAddBlockForDay = { isoDay -> viewModel.openCreateFlow(CreateItemKind.EVENT, isoDay) }
                            )
                        }
                    }
                }
                ScheduleSection.TASKS -> {
                    TasksListView(
                        tasks = uiState.allTasks,
                        onTickTask = viewModel::onTickTask,
                        onEditTask = viewModel::openEditTaskEditor,
                        onDeleteTask = { taskToDelete = it },
                        onAddTask = { viewModel.openCreateFlow(CreateItemKind.TASK) }
                    )
                }
                ScheduleSection.ACTIVITIES -> {
                    ActivitiesListView(
                        items = uiState.activityItems,
                        onLogQuick = { act -> viewModel.logActivityQuick(act) },
                        onChooseNextGoal = viewModel::chooseNextGoal,
                        onDismissNextGoal = viewModel::dismissNextGoal,
                        onEditActivity = viewModel::openEditActivityEditor,
                        onDeleteActivity = { activityToDelete = it },
                        onAddActivity = { viewModel.openCreateFlow(CreateItemKind.ACTIVITY) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TasksListView(
    tasks: List<TaskEntity>,
    onTickTask: (TaskEntity) -> Unit,
    onEditTask: (TaskEntity) -> Unit,
    onDeleteTask: (TaskEntity) -> Unit,
    onAddTask: () -> Unit
) {
    if (tasks.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("No tasks yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Capture an objective in one step — tasks without a date live in your Inbox.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onAddTask) { Text("Add Task") }
            }
        }
        return
    }

    val inbox = tasks.filter { it.dueDate == null }
    val scheduled = tasks.filter { it.dueDate != null }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (scheduled.isNotEmpty()) {
            item { Text("Today & Upcoming", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(scheduled, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onTick = { onTickTask(task) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
        if (inbox.isNotEmpty()) {
            item { Text("Inbox", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold) }
            items(inbox, key = { it.id }) { task ->
                TaskRowCard(
                    task = task,
                    onTick = { onTickTask(task) },
                    onEdit = { onEditTask(task) },
                    onDelete = { onDeleteTask(task) }
                )
            }
        }
    }
}

@Composable
private fun TaskRowCard(
    task: TaskEntity,
    onTick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isDone = task.status == TaskStatus.DONE.name
    val todayKey = remember { ActivityProgressCalculator.dateKey(System.currentTimeMillis()) }
    val isOverdue = !isDone && task.dueDate != null && task.dueDate < todayKey
    val isDueToday = !isDone && task.dueDate == todayKey
    ForgeCard(
        onClick = onEdit,
        borderColor = when {
            isOverdue -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
            isDueToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onTick) {
                Icon(
                    imageVector = if (isDone) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "Toggle task",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    textDecoration = if (isDone) TextDecoration.LineThrough else null
                )
                if (task.dueDate != null || task.status != TaskStatus.OPEN.name) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (task.dueDate != null) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = when {
                                    isOverdue -> MaterialTheme.colorScheme.errorContainer
                                    isDueToday -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Text(
                                    text = when {
                                        isOverdue -> "Overdue • ${task.dueDate}"
                                        isDueToday -> "Due Today"
                                        else -> "Due ${task.dueDate}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        isOverdue -> MaterialTheme.colorScheme.error
                                        isDueToday -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (task.status != TaskStatus.OPEN.name) {
                            Text(
                                text = task.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            IconButton(onClick = onEdit) {
                Icon(androidx.compose.material.icons.Icons.Default.Edit, contentDescription = "Edit task", modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(androidx.compose.material.icons.Icons.Default.DeleteOutline, contentDescription = "Delete task", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivitiesListView(
    items: List<ActivityProgressItem>,
    onLogQuick: (com.focusforge.app.data.local.entity.ActivityEntity) -> Unit,
    onChooseNextGoal: (com.focusforge.app.data.local.entity.ActivityEntity, String, Int) -> Unit,
    onDismissNextGoal: (com.focusforge.app.data.local.entity.ActivityEntity, String) -> Unit,
    onEditActivity: (com.focusforge.app.data.local.entity.ActivityEntity) -> Unit,
    onDeleteActivity: (com.focusforge.app.data.local.entity.ActivityEntity) -> Unit,
    onAddActivity: () -> Unit
) {
    if (items.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("No activities yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Track weekly habits like Reading or Exercise with neutral progress and one-tap logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onAddActivity) { Text("Add Activity") }
            }
        }
        return
    }

    val goodItems = items.filter {
        it.activity.goalType != ActivityGoalType.AVOID_ZERO.name || it.activity.goalValue == -1
    }
    val badItems = items.filter {
        it.activity.goalType == ActivityGoalType.AVOID_ZERO.name && it.activity.goalValue != -1
    }
    var cravingHelpActivity by remember { mutableStateOf<com.focusforge.app.data.local.entity.ActivityEntity?>(null) }
    var isBadVaultUnlocked by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val hostActivity = ctx as? androidx.fragment.app.FragmentActivity
    val unlockBadVault = remember(hostActivity) {
        {
            if (hostActivity != null) {
                val bm = androidx.biometric.BiometricManager.from(hostActivity)
                val authTypes = androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if (bm.canAuthenticate(authTypes) == androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS) {
                    val prompt = androidx.biometric.BiometricPrompt(
                        hostActivity,
                        androidx.core.content.ContextCompat.getMainExecutor(hostActivity),
                        object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                                isBadVaultUnlocked = true
                            }
                        }
                    )
                    val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
                        .setTitle("Unlock Bad Activities Vault")
                        .setSubtitle("Authenticate to view Zero-Done habits or log slips")
                        .setAllowedAuthenticators(authTypes)
                        .build()
                    prompt.authenticate(info)
                } else {
                    isBadVaultUnlocked = true
                }
            } else {
                isBadVaultUnlocked = true
            }
        }
    }

    val notStartedCount = goodItems.count { it.weeklyProgress <= 0 }
    val goalHitCount = goodItems.count {
        val g = it.activity.goalValue ?: 0
        g > 0 && it.activity.goalType != ActivityGoalType.NONE.name && it.weeklyProgress >= g
    }
    val inProgressCount = (goodItems.size - notStartedCount - goalHitCount).coerceAtLeast(0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "activities_summary_banner") {
            ForgeCard(
                borderColor = if (notStartedCount > 0 || inProgressCount > 0) {
                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$notStartedCount not started · $inProgressCount in progress · $goalHitCount goal hit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when {
                            notStartedCount > 0 -> "You have $notStartedCount ${if (notStartedCount == 1) "activity" else "activities"} not started yet — tap Start / Log below."
                            inProgressCount > 0 -> "Keep going — $inProgressCount ${if (inProgressCount == 1) "activity still needs" else "activities still need"} progress to hit your goal."
                            else -> "All activity goals hit! Tap Log + anytime to record extra sessions."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(goodItems, key = { it.activity.id }) { item ->
            val act = item.activity
            val goal = act.goalValue ?: 0
            val hasGoal = goal > 0 && act.goalType != ActivityGoalType.NONE.name
            val (_, _, periodLabel) = ActivityProgressCalculator.periodBounds(act.goalType)
            val isMinutes = act.goalType.startsWith("MINUTES_")
            val customUnit = act.nextSteps.trim()
            val unit = when {
                isMinutes -> "min"
                customUnit.isNotEmpty() -> customUnit
                else -> ""
            }
            val isNotStarted = item.weeklyProgress <= 0
            val isCompleted = hasGoal && item.weeklyProgress >= goal
            val remaining = (goal - item.weeklyProgress).coerceAtLeast(0)
            val progressText = if (hasGoal) {
                "${item.weeklyProgress} of $goal${if (unit.isNotEmpty()) " $unit" else ""} $periodLabel"
            } else {
                "${item.weeklyProgress} logged $periodLabel"
            }
            val statusLabel = when {
                isCompleted -> "✓ Goal Hit"
                isNotStarted -> "Not Started"
                else -> "In Progress"
            }
            val statusContainerColor = when {
                isCompleted -> MaterialTheme.colorScheme.primaryContainer
                isNotStarted -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val statusTextColor = when {
                isCompleted -> MaterialTheme.colorScheme.primary
                isNotStarted -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val helperHint = when {
                isCompleted -> "Goal reached!"
                isNotStarted && hasGoal -> "Ready for your first step · $goal${if (unit.isNotEmpty()) " $unit" else ""} goal"
                isNotStarted -> "Ready for your first step — tap Start Now"
                hasGoal -> "$remaining${if (unit.isNotEmpty()) " $unit" else ""} left to hit goal"
                else -> "Active $periodLabel"
            }

            ForgeCard(
                borderColor = when {
                    isCompleted -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    isNotStarted -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = act.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onEditActivity(act) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Default.Edit,
                                    contentDescription = "Edit activity",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteActivity(act) },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Default.DeleteOutline,
                                    contentDescription = "Delete activity",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    if (act.location.isNotBlank()) {
                        Text(
                            text = "📍 ${act.location}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    item.yesterdayProgress?.let { yProg ->
                        val yMet = item.yesterdayGoalMet == true
                        val yText = if (hasGoal) {
                            "Yesterday: $yProg / $goal${if (unit.isNotEmpty()) " $unit" else ""} ${if (yMet) "✓ Hit" else "• Missed"}"
                        } else {
                            "Yesterday: $yProg logged"
                        }
                        Text(
                            text = yText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (yMet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = statusContainerColor
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusTextColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = helperHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (hasGoal) {
                        LinearProgressIndicator(
                            progress = { (item.weeklyProgress.toFloat() / goal.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { onLogQuick(act) }) {
                            Text(
                                when {
                                    isCompleted -> "Log +"
                                    isNotStarted -> "Start Now"
                                    else -> "Log Progress"
                                }
                            )
                        }
                    }

                    if (item.showNextGoalCard && goal > 0) {
                        val up = ActivityProgressCalculator.suggestedIncrease(act.goalType, goal)
                        val down = ActivityProgressCalculator.suggestedLower(act.goalType, goal)
                        val reviewTitle = when {
                            act.goalType.endsWith("_MONTH") -> "Monthly Review — Goal reached! Next goal?"
                            act.goalType.endsWith("_WEEK") -> "Weekly Review — Goal reached! Next goal?"
                            else -> "Goal reached! Next goal?"
                        }
                        Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(reviewTitle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onChooseNextGoal(act, item.weekStart, goal) }) { Text("Keep $goal") }
                                Button(onClick = { onChooseNextGoal(act, item.weekStart, up) }) { Text("Try $up") }
                                OutlinedButton(onClick = { onChooseNextGoal(act, item.weekStart, down) }) { Text("Lower $down") }
                                TextButton(onClick = { onDismissNextGoal(act, item.weekStart) }) { Text("Dismiss") }
                            }
                        }
                    }
                }
            }
        }

        if (badItems.isNotEmpty()) {
            item(key = "bad_activities_vault_header") {
                ForgeCard(
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Bad Activities Vault (${badItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = if (isBadVaultUnlocked) {
                                    "Zero-Done tracking unlocked • Stay clean today"
                                } else {
                                    "Locked behind Biometric / PIN authentication"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isBadVaultUnlocked) {
                            OutlinedButton(onClick = { isBadVaultUnlocked = false }) {
                                Text("Lock")
                            }
                        } else {
                            Button(
                                onClick = { unlockBadVault() },
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Text("Unlock")
                            }
                        }
                    }
                }
            }

            if (isBadVaultUnlocked) {
                items(badItems, key = { "bad_${it.activity.id}" }) { item ->
                    val act = item.activity
                    val slipsToday = item.weeklyProgress
                    val isClean = slipsToday == 0
                    ForgeCard(
                        borderColor = if (isClean) androidx.compose.ui.graphics.Color(0xFF10B981).copy(alpha = 0.55f) else MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(act.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (isClean) "0 Slips Today • Pattern Breaking ✓" else "$slipsToday Slip(s) Today • Urge Triggered",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isClean) androidx.compose.ui.graphics.Color(0xFF10B981) else MaterialTheme.colorScheme.error
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onEditActivity(act) }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { onDeleteActivity(act) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { cravingHelpActivity = act },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = androidx.compose.ui.graphics.Color(0xFF10B981)
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Break Craving", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onLogQuick(act) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Log Slip (+1)", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    cravingHelpActivity?.let { targetAct ->
        AlertDialog(
            onDismissRequest = { cravingHelpActivity = null },
            title = {
                Text(
                    text = "Break the Craving • ${targetAct.name}",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Identity Shift: You are not someone controlled by ${targetAct.name}. Every urge you ride out weakens the habit loop.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = androidx.compose.ui.graphics.Color(0xFF10B981)
                    )
                    Text(
                        text = "Long-Term Cost: One quick slip feels harmless now, but repeating it drains your focus, energy, and self-trust over months and years.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Pause for 3 slow breaths, drink water, or switch to a 15m Deep Focus block.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { cravingHelpActivity = null },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = androidx.compose.ui.graphics.Color(0xFF10B981)
                    )
                ) {
                    Text("Stay Clean ✓")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        onLogQuick(targetAct)
                        cravingHelpActivity = null
                    }
                ) {
                    Text("Log Slip")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCompletionDialog(
    task: TaskEntity,
    onSave: (progressNote: String?, status: TaskStatus, nextAction: String?, addFollowUp: Boolean) -> Unit,
    onSkip: () -> Unit
) {
    var progressNote by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(TaskStatus.DONE) }
    var nextAction by remember { mutableStateOf("") }
    var addFollowUp by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Task Update") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = progressNote,
                    onValueChange = { progressNote = it },
                    label = { Text("What progressed? (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(TaskStatus.DONE, TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.DROPPED).forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.name.replace("_", " ")) }
                        )
                    }
                }
                OutlinedTextField(
                    value = nextAction,
                    onValueChange = { nextAction = it },
                    label = { Text("Next action (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (nextAction.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Add as a new task in Inbox", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = addFollowUp, onCheckedChange = { addFollowUp = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(progressNote, status, nextAction, addFollowUp) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text("Skip") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventAttendanceDialog(
    prompt: PendingAttendancePrompt,
    onSubmit: (BlockAttendance, String) -> Unit,
    onSkip: () -> Unit
) {
    var selected by remember(prompt.runId) {
        mutableStateOf(
            if (prompt.preselectedAttendance == BlockAttendance.UNANSWERED) BlockAttendance.ATTENDED
            else prompt.preselectedAttendance
        )
    }
    var workNote by remember(prompt.runId) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Time Block Complete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${prompt.block.name} just finished. How did it go?", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selected == BlockAttendance.ATTENDED,
                        onClick = { selected = BlockAttendance.ATTENDED },
                        label = { Text("✓ Completed") }
                    )
                    FilterChip(
                        selected = selected == BlockAttendance.PARTLY,
                        onClick = { selected = BlockAttendance.PARTLY },
                        label = { Text("◐ Partial") }
                    )
                    FilterChip(
                        selected = selected == BlockAttendance.NOT_ATTENDED,
                        onClick = { selected = BlockAttendance.NOT_ATTENDED },
                        label = { Text("✕ Skipped") }
                    )
                }
                OutlinedTextField(
                    value = workNote,
                    onValueChange = { workNote = it },
                    label = { Text("How did the work go? (optional)") },
                    placeholder = { Text("e.g., Finished chapter 3, good focus") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSubmit(selected, workNote) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text("Dismiss") }
        }
    )
}

@Composable
private fun SleepCompletionDialog(
    prompt: PendingSleepPrompt,
    is24HourDevice: Boolean,
    onSave: (completedAsScheduled: Boolean, asleepMinuteOfDay: Int, awakeMinuteOfDay: Int, qualityRating: Int, qualityNote: String) -> Unit,
    onSkip: () -> Unit
) {
    var completedAsScheduled by remember { mutableStateOf(true) }
    var asleepMin by remember(prompt.block.id) { mutableIntStateOf(prompt.block.startMinuteOfDay) }
    var awakeMin by remember(prompt.block.id) { mutableIntStateOf(prompt.block.endMinuteOfDay) }
    var qualityRating by remember { mutableIntStateOf(4) }
    var qualityNote by remember { mutableStateOf("") }
    var pickAsleep by remember { mutableStateOf(false) }
    var pickAwake by remember { mutableStateOf(false) }

    if (pickAsleep) {
        TimePickerDialog("Asleep Time", asleepMin, { asleepMin = it; pickAsleep = false }, { pickAsleep = false })
    }
    if (pickAwake) {
        TimePickerDialog("Awake Time", awakeMin, { awakeMin = it; pickAwake = false }, { pickAwake = false })
    }

    val totalMin = ActivityProgressCalculator.computeSleepMinutes(asleepMin, awakeMin)
    val hrs = totalMin / 60
    val mins = totalMin % 60

    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("🌙 Good morning") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Did you complete your sleep as scheduled?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = completedAsScheduled, onClick = { completedAsScheduled = true }, label = { Text("Yes") })
                    FilterChip(selected = !completedAsScheduled, onClick = { completedAsScheduled = false }, label = { Text("Adjusted") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickAsleep = true }, modifier = Modifier.weight(1f)) {
                        Text("Asleep: ${CalendarViewModel.formatMinutes(asleepMin, is24HourDevice)}")
                    }
                    OutlinedButton(onClick = { pickAwake = true }, modifier = Modifier.weight(1f)) {
                        Text("Awake: ${CalendarViewModel.formatMinutes(awakeMin, is24HourDevice)}")
                    }
                }
                Text(
                    text = "Calculated sleep: ${hrs}h ${mins}m",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                val qualityLabels = listOf("Poor", "Fair", "Okay", "Good", "Deep Rest")
                Text(
                    text = "Sleep Quality: ${qualityRating}/5 (${qualityLabels[qualityRating - 1]})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { star ->
                        FilterChip(
                            selected = qualityRating == star,
                            onClick = { qualityRating = star },
                            label = { Text("${star}★") }
                        )
                    }
                }
                OutlinedTextField(
                    value = qualityNote,
                    onValueChange = { qualityNote = it },
                    label = { Text("Sleep note (optional)") },
                    placeholder = { Text("e.g., Woke up refreshed") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(completedAsScheduled, asleepMin, awakeMin, qualityRating, qualityNote) }) { Text("Save Sleep") }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text("Skip") }
        }
    )
}
