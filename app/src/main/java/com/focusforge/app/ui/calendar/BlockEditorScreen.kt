package com.focusforge.app.ui.calendar

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityGoalType
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.scheduling.ActivityProgressCalculator
import com.focusforge.app.scheduling.BlockType
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockEditorScreen(
    createKind: CreateItemKind,
    eventState: BlockEditorState,
    taskState: TaskDraftState,
    activityState: ActivityDraftState,
    customCategories: List<CustomBlockCategoryEntity>,
    activities: List<ActivityEntity>,
    availableBlocks: List<TimeBlockEntity>,
    is24HourDevice: Boolean,
    showCustomCategoryDialog: Boolean,
    onSelectKind: (CreateItemKind) -> Unit,
    onUpdateEvent: ((BlockEditorState) -> BlockEditorState) -> Unit,
    onUpdateTask: ((TaskDraftState) -> TaskDraftState) -> Unit,
    onUpdateActivity: ((ActivityDraftState) -> ActivityDraftState) -> Unit,
    onToggleDay: (Int) -> Unit,
    onSaveEvent: () -> Unit,
    onSaveTask: () -> Unit,
    onSaveActivity: () -> Unit,
    onDeleteEvent: () -> Unit,
    onOpenCustomCategoryDialog: (Boolean) -> Unit,
    onCreateCustomCategory: (String, String, BlockingProfile, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val isEditingEvent = createKind == CreateItemKind.EVENT && eventState.editingBlockId != 0L

    if (showCustomCategoryDialog) {
        CreateCustomCategoryDialog(
            onConfirm = { name, emoji, profile, dnsDist, timerSuggest, dnd ->
                onCreateCustomCategory(name, emoji, profile, dnsDist, timerSuggest, dnd)
            },
            onDismiss = { onOpenCustomCategoryDialog(false) }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        when {
                            isEditingEvent -> "Edit Event"
                            else -> "New ${createKind.label}"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = {
                            when (createKind) {
                                CreateItemKind.TASK -> onSaveTask()
                                CreateItemKind.EVENT -> onSaveEvent()
                                CreateItemKind.ACTIVITY -> onSaveActivity()
                            }
                        },
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Text("Save")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(modifier = Modifier.height(2.dp))

            // 3-Kind Selector: Task | Event | Activity
            if (!isEditingEvent) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CreateItemKind.entries.forEach { kind ->
                        FilterChip(
                            selected = createKind == kind,
                            onClick = { onSelectKind(kind) },
                            label = { Text(kind.label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            when (createKind) {
                CreateItemKind.TASK -> TaskCreationForm(
                    state = taskState,
                    activities = activities,
                    availableBlocks = availableBlocks,
                    is24HourDevice = is24HourDevice,
                    onUpdate = onUpdateTask
                )
                CreateItemKind.EVENT -> EventCreationForm(
                    state = eventState,
                    customCategories = customCategories,
                    activities = activities,
                    is24HourDevice = is24HourDevice,
                    onUpdate = onUpdateEvent,
                    onToggleDay = onToggleDay,
                    onOpenCustomCategoryDialog = { onOpenCustomCategoryDialog(true) },
                    onDelete = onDeleteEvent
                )
                CreateItemKind.ACTIVITY -> ActivityCreationForm(
                    state = activityState,
                    is24HourDevice = is24HourDevice,
                    onUpdate = onUpdateActivity
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCreationForm(
    state: TaskDraftState,
    activities: List<ActivityEntity>,
    availableBlocks: List<TimeBlockEntity>,
    is24HourDevice: Boolean,
    onUpdate: ((TaskDraftState) -> TaskDraftState) -> Unit
) {
    var showMore by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }

    if (showReminderPicker) {
        TimePickerDialog(
            title = "Full-Screen Reminder Time",
            initialMinuteOfDay = state.reminderMinuteOfDay ?: 9 * 60,
            onConfirm = { mins ->
                showReminderPicker = false
                onUpdate { it.copy(reminderMinuteOfDay = mins) }
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    state.errorMessage?.let { err -> ErrorBanner(err) }

    OutlinedTextField(
        value = state.objective,
        onValueChange = { valStr -> onUpdate { it.copy(objective = valStr) } },
        label = { Text("Objective") },
        placeholder = { Text("What do you want to get done?") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )

    // Collapsed More
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showMore = !showMore },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("More (due date, block, activity, reminder)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(if (showMore) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            AnimatedVisibility(visible = showMore) {
                Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Due Date", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    val todayKey = remember { ActivityProgressCalculator.dateKey(System.currentTimeMillis()) }
                    val tomorrowKey = remember {
                        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
                        ActivityProgressCalculator.dateKey(cal.timeInMillis)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.dueDate == null,
                            onClick = { onUpdate { it.copy(dueDate = null) } },
                            label = { Text("Inbox (No date)") }
                        )
                        FilterChip(
                            selected = state.dueDate == todayKey,
                            onClick = { onUpdate { it.copy(dueDate = todayKey) } },
                            label = { Text("Today") }
                        )
                        FilterChip(
                            selected = state.dueDate == tomorrowKey,
                            onClick = { onUpdate { it.copy(dueDate = tomorrowKey) } },
                            label = { Text("Tomorrow") }
                        )
                    }

                    if (availableBlocks.isNotEmpty()) {
                        Text("Schedule into Time Block", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.scheduledBlockId == null,
                                onClick = { onUpdate { it.copy(scheduledBlockId = null) } },
                                label = { Text("None") }
                            )
                            availableBlocks.forEach { blk ->
                                FilterChip(
                                    selected = state.scheduledBlockId == blk.id,
                                    onClick = { onUpdate { it.copy(scheduledBlockId = blk.id) } },
                                    label = { Text(blk.name) }
                                )
                            }
                        }
                    }

                    if (activities.isNotEmpty()) {
                        Text("Link to Activity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.activityId == null,
                                onClick = { onUpdate { it.copy(activityId = null) } },
                                label = { Text("None") }
                            )
                            activities.forEach { act ->
                                FilterChip(
                                    selected = state.activityId == act.id,
                                    onClick = { onUpdate { it.copy(activityId = act.id) } },
                                    label = { Text(act.name) }
                                )
                            }
                        }
                    }

                    ReminderPickerRow(
                        reminderMinuteOfDay = state.reminderMinuteOfDay,
                        autoStartTimerOnReminder = state.autoStartTimerOnReminder,
                        is24HourDevice = is24HourDevice,
                        onPick = { showReminderPicker = true },
                        onClear = { onUpdate { it.copy(reminderMinuteOfDay = null, autoStartTimerOnReminder = false) } },
                        onToggleAutoStart = { enabled -> onUpdate { it.copy(autoStartTimerOnReminder = enabled) } }
                    )

                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text("Schedule as Time Block", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Switch(
                            checked = state.scheduleAsTimeBlock,
                            onCheckedChange = { on -> onUpdate { it.copy(scheduleAsTimeBlock = on) } }
                        )
                    }
                    if (state.scheduleAsTimeBlock) {
                        InlineTimeRangeRow(
                            startMin = state.blockStartMinute,
                            endMin = state.blockEndMinute,
                            is24HourDevice = is24HourDevice,
                            onStartChanged = { m -> onUpdate { it.copy(blockStartMinute = m) } },
                            onEndChanged = { m -> onUpdate { it.copy(blockEndMinute = m) } }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActivityCreationForm(
    state: ActivityDraftState,
    is24HourDevice: Boolean,
    onUpdate: ((ActivityDraftState) -> ActivityDraftState) -> Unit
) {
    var showReminderPicker by remember { mutableStateOf(false) }

    if (showReminderPicker) {
        TimePickerDialog(
            title = "Activity Reminder Time",
            initialMinuteOfDay = state.reminderMinuteOfDay ?: 18 * 60,
            onConfirm = { mins ->
                showReminderPicker = false
                onUpdate { it.copy(reminderMinuteOfDay = mins) }
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    state.errorMessage?.let { err -> ErrorBanner(err) }

    OutlinedTextField(
        value = state.name,
        onValueChange = { valStr -> onUpdate { it.copy(name = valStr) } },
        label = { Text("Name") },
        placeholder = { Text("e.g., Reading, Exercise, Piano") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )

    Text("Weekly Goal (Optional)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.goalType == ActivityGoalType.TIMES_PER_WEEK,
            onClick = { onUpdate { it.copy(goalType = ActivityGoalType.TIMES_PER_WEEK, goalValue = 3) } },
            label = { Text("Times per week") }
        )
        FilterChip(
            selected = state.goalType == ActivityGoalType.MINUTES_PER_WEEK,
            onClick = { onUpdate { it.copy(goalType = ActivityGoalType.MINUTES_PER_WEEK, goalValue = 120) } },
            label = { Text("Minutes per week") }
        )
        FilterChip(
            selected = state.goalType == ActivityGoalType.NONE,
            onClick = { onUpdate { it.copy(goalType = ActivityGoalType.NONE) } },
            label = { Text("Skip goal") }
        )
    }

    if (state.goalType != ActivityGoalType.NONE) {
        val step = if (state.goalType == ActivityGoalType.MINUTES_PER_WEEK) 15 else 1
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onUpdate { it.copy(goalValue = (it.goalValue - step).coerceAtLeast(step)) } }
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease")
            }
            Text(
                text = if (state.goalType == ActivityGoalType.MINUTES_PER_WEEK) "${state.goalValue} min / week"
                else "${state.goalValue} times / week",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(
                onClick = { onUpdate { it.copy(goalValue = it.goalValue + step) } }
            ) {
                Icon(Icons.Default.Add, contentDescription = "Increase")
            }
        }
    }

    ReminderPickerRow(
        reminderMinuteOfDay = state.reminderMinuteOfDay,
        autoStartTimerOnReminder = state.autoStartTimerOnReminder,
        is24HourDevice = is24HourDevice,
        onPick = { showReminderPicker = true },
        onClear = { onUpdate { it.copy(reminderMinuteOfDay = null, autoStartTimerOnReminder = false) } },
        onToggleAutoStart = { enabled -> onUpdate { it.copy(autoStartTimerOnReminder = enabled) } }
    )

    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text("Schedule as Time Block", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Switch(
            checked = state.scheduleAsTimeBlock,
            onCheckedChange = { on -> onUpdate { it.copy(scheduleAsTimeBlock = on) } }
        )
    }
    if (state.scheduleAsTimeBlock) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (isoDay in 1..7) {
                val sel = isoDay in state.selectedDays
                FilterChip(
                    selected = sel,
                    onClick = {
                        val next = if (sel) state.selectedDays - isoDay else state.selectedDays + isoDay
                        onUpdate { it.copy(selectedDays = next) }
                    },
                    label = { Text(CalendarViewModel.isoDayShortName(isoDay).take(1)) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        InlineTimeRangeRow(
            startMin = state.blockStartMinute,
            endMin = state.blockEndMinute,
            is24HourDevice = is24HourDevice,
            onStartChanged = { m -> onUpdate { it.copy(blockStartMinute = m) } },
            onEndChanged = { m -> onUpdate { it.copy(blockEndMinute = m) } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventCreationForm(
    state: BlockEditorState,
    customCategories: List<CustomBlockCategoryEntity>,
    activities: List<ActivityEntity>,
    is24HourDevice: Boolean,
    onUpdate: ((BlockEditorState) -> BlockEditorState) -> Unit,
    onToggleDay: (Int) -> Unit,
    onOpenCustomCategoryDialog: () -> Unit,
    onDelete: () -> Unit
) {
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var showReminderPicker by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    if (showStartPicker) {
        TimePickerDialog(
            title = "Start Time",
            initialMinuteOfDay = state.startMinuteOfDay,
            onConfirm = { mins ->
                showStartPicker = false
                onUpdate { it.copy(startMinuteOfDay = mins) }
            },
            onDismiss = { showStartPicker = false }
        )
    }
    if (showEndPicker) {
        TimePickerDialog(
            title = "End Time (can wrap past midnight)",
            initialMinuteOfDay = state.endMinuteOfDay,
            onConfirm = { mins ->
                showEndPicker = false
                onUpdate { it.copy(endMinuteOfDay = mins) }
            },
            onDismiss = { showEndPicker = false }
        )
    }
    if (showReminderPicker) {
        TimePickerDialog(
            title = "Full-Screen Reminder Time",
            initialMinuteOfDay = state.reminderMinuteOfDay ?: state.startMinuteOfDay,
            onConfirm = { mins ->
                showReminderPicker = false
                onUpdate { it.copy(reminderMinuteOfDay = mins) }
            },
            onDismiss = { showReminderPicker = false }
        )
    }

    state.errorMessage?.let { err -> ErrorBanner(err) }

    // Single Title Field
    OutlinedTextField(
        value = state.name,
        onValueChange = { valStr -> onUpdate { it.copy(name = valStr) } },
        label = { Text("Title") },
        placeholder = { Text("e.g., Deep Study, Sleep, Gym") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    )

    // Block Category (Built-in + Custom)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Category", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        TextButton(onClick = onOpenCustomCategoryDialog) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Custom Category")
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BlockType.entries.forEach { type ->
            val selected = state.customCategoryId == null && state.blockType == type
            Surface(
                onClick = { onUpdate { it.copy(blockType = type, customCategoryId = null) } },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) type.colorToken.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) type.colorToken else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(type.emoji, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = type.displayName.split(" ").first(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) type.colorToken else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
    if (customCategories.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            customCategories.forEach { cat ->
                FilterChip(
                    selected = state.customCategoryId == cat.id,
                    onClick = { onUpdate { it.copy(customCategoryId = cat.id) } },
                    label = { Text("${cat.emoji} ${cat.name}") }
                )
            }
        }
    }

    // Repeat Presets + Day Chips
    Text("Repeat", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = state.selectedDays == setOf(1, 2, 3, 4, 5, 6, 7),
            onClick = { onUpdate { it.copy(selectedDays = setOf(1, 2, 3, 4, 5, 6, 7)) } },
            label = { Text("Every day") }
        )
        FilterChip(
            selected = state.selectedDays == setOf(1, 2, 3, 4, 5),
            onClick = { onUpdate { it.copy(selectedDays = setOf(1, 2, 3, 4, 5)) } },
            label = { Text("Weekdays") }
        )
        FilterChip(
            selected = state.selectedDays == setOf(6, 7),
            onClick = { onUpdate { it.copy(selectedDays = setOf(6, 7)) } },
            label = { Text("Weekends") }
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (isoDay in 1..7) {
            val selected = isoDay in state.selectedDays
            FilterChip(
                selected = selected,
                onClick = { onToggleDay(isoDay) },
                label = {
                    Text(
                        text = CalendarViewModel.isoDayShortName(isoDay).take(1),
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }

    // Time Window (supports overnight) + Quick Duration Chips
    val isOvernight = state.endMinuteOfDay < state.startMinuteOfDay
    Text(
        text = if (isOvernight) "Time Window (Overnight into next day)" else "Time Window",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = { showStartPicker = true },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Start", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = CalendarViewModel.formatMinutes(state.startMinuteOfDay, is24HourDevice),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Surface(
            onClick = { showEndPicker = true },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
        ) {
            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("End", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = CalendarViewModel.formatMinutes(state.endMinuteOfDay, is24HourDevice),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(30 to "30m", 60 to "1h", 120 to "2h", 480 to "8h").forEach { (mins, label) ->
            FilterChip(
                selected = false,
                onClick = {
                    val nextEnd = (state.startMinuteOfDay + mins) % 1440
                    onUpdate { it.copy(endMinuteOfDay = nextEnd) }
                },
                label = { Text("+$label") }
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Allow overlapping time blocks",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Switch(
            checked = state.allowOverlap,
            onCheckedChange = { allow -> onUpdate { it.copy(allowOverlap = allow) } }
        )
    }

    // Collapsed More (Counts toward activity + Reminder)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showMore = !showMore },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("More (activity link & reminder)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Icon(if (showMore) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            AnimatedVisibility(visible = showMore) {
                Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activities.isNotEmpty()) {
                        Text("Counts toward activity", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = state.activityId == null,
                                onClick = { onUpdate { it.copy(activityId = null) } },
                                label = { Text("None") }
                            )
                            activities.forEach { act ->
                                FilterChip(
                                    selected = state.activityId == act.id,
                                    onClick = { onUpdate { it.copy(activityId = act.id) } },
                                    label = { Text(act.name) }
                                )
                            }
                        }
                    }
                    ReminderPickerRow(
                        reminderMinuteOfDay = state.reminderMinuteOfDay,
                        autoStartTimerOnReminder = state.autoStartTimerOnReminder,
                        is24HourDevice = is24HourDevice,
                        onPick = { showReminderPicker = true },
                        onClear = { onUpdate { it.copy(reminderMinuteOfDay = null, autoStartTimerOnReminder = false) } },
                        onToggleAutoStart = { enabled -> onUpdate { it.copy(autoStartTimerOnReminder = enabled) } }
                    )
                }
            }
        }
    }

    // Collapsed Advanced Policy with 1-line summary
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable { showAdvanced = !showAdvanced },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val effShield = state.overrideShieldProfile ?: state.blockType.defaultShieldProfile
                val effDns = state.overrideDnsDistraction ?: state.blockType.defaultDnsDistraction
                Column(modifier = Modifier.weight(1f)) {
                    Text("Advanced Policy", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Shield ${effShield.name} • Distraction ${if (effDns) "ON" else "OFF"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(if (showAdvanced) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            AnimatedVisibility(visible = showAdvanced) {
                Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = state.overrideShieldProfile == null,
                            onClick = { onUpdate { it.copy(overrideShieldProfile = null) } },
                            label = { Text("Default (${state.blockType.defaultShieldProfile.name})") }
                        )
                        BlockingProfile.entries.forEach { profile ->
                            FilterChip(
                                selected = state.overrideShieldProfile == profile,
                                onClick = { onUpdate { it.copy(overrideShieldProfile = profile) } },
                                label = { Text(profile.name) }
                            )
                        }
                    }
                    BooleanOverrideRow(
                        label = "DNS Distraction Filter",
                        defaultValue = state.blockType.defaultDnsDistraction,
                        currentOverride = state.overrideDnsDistraction,
                        onSelect = { v -> onUpdate { it.copy(overrideDnsDistraction = v) } }
                    )
                    BooleanOverrideRow(
                        label = "Auto-Start Timer",
                        defaultValue = state.blockType.defaultTimerAutoSuggest,
                        currentOverride = state.overrideTimerAutoSuggest,
                        onSelect = { v -> onUpdate { it.copy(overrideTimerAutoSuggest = v) } }
                    )
                    BooleanOverrideRow(
                        label = "Silence Notifications (DND)",
                        defaultValue = state.blockType.defaultDndEnabled,
                        currentOverride = state.overrideDndEnabled,
                        onSelect = { v -> onUpdate { it.copy(overrideDndEnabled = v) } }
                    )
                }
            }
        }
    }

    if (state.editingBlockId != 0L) {
        OutlinedButton(
            onClick = onDelete,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Delete Event")
        }
    }
}

@Composable
private fun InlineTimeRangeRow(
    startMin: Int,
    endMin: Int,
    is24HourDevice: Boolean,
    onStartChanged: (Int) -> Unit,
    onEndChanged: (Int) -> Unit
) {
    var pickStart by remember { mutableStateOf(false) }
    var pickEnd by remember { mutableStateOf(false) }
    if (pickStart) {
        TimePickerDialog("Block Start", startMin, { pickStart = false; onStartChanged(it) }, { pickStart = false })
    }
    if (pickEnd) {
        TimePickerDialog("Block End", endMin, { pickEnd = false; onEndChanged(it) }, { pickEnd = false })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { pickStart = true }, modifier = Modifier.weight(1f)) {
            Text("Start: ${CalendarViewModel.formatMinutes(startMin, is24HourDevice)}")
        }
        OutlinedButton(onClick = { pickEnd = true }, modifier = Modifier.weight(1f)) {
            Text("End: ${CalendarViewModel.formatMinutes(endMin, is24HourDevice)}")
        }
    }
}

@Composable
private fun ReminderPickerRow(
    reminderMinuteOfDay: Int?,
    autoStartTimerOnReminder: Boolean,
    is24HourDevice: Boolean,
    onPick: () -> Unit,
    onClear: () -> Unit,
    onToggleAutoStart: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onPick() }) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (reminderMinuteOfDay != null) {
                        "Full-screen reminder at ${CalendarViewModel.formatMinutes(reminderMinuteOfDay, is24HourDevice)}"
                    } else {
                        "Set full-screen reminder"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
            if (reminderMinuteOfDay != null) {
                TextButton(onClick = onClear) { Text("Clear") }
            } else {
                TextButton(onClick = onPick) { Text("Pick time") }
            }
        }
        if (reminderMinuteOfDay != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto-start timer after reminder", style = MaterialTheme.typography.bodySmall)
                Switch(checked = autoStartTimerOnReminder, onCheckedChange = onToggleAutoStart)
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun BooleanOverrideRow(
    label: String,
    defaultValue: Boolean,
    currentOverride: Boolean?,
    onSelect: (Boolean?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = currentOverride == null,
                onClick = { onSelect(null) },
                label = { Text("Default (${if (defaultValue) "ON" else "OFF"})") }
            )
            FilterChip(selected = currentOverride == true, onClick = { onSelect(true) }, label = { Text("ON") })
            FilterChip(selected = currentOverride == false, onClick = { onSelect(false) }, label = { Text("OFF") })
        }
    }
}

@Composable
private fun CreateCustomCategoryDialog(
    onConfirm: (String, String, BlockingProfile, Boolean, Boolean, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("📌") }
    var profile by remember { mutableStateOf(BlockingProfile.RELAXED) }
    var dnsDistraction by remember { mutableStateOf(false) }
    var timerAuto by remember { mutableStateOf(true) }
    var dnd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(2) },
                        label = { Text("Icon") },
                        singleLine = true,
                        modifier = Modifier.width(72.dp)
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Category Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockingProfile.entries.forEach { p ->
                        FilterChip(selected = profile == p, onClick = { profile = p }, label = { Text(p.name) })
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("DNS Distraction", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = dnsDistraction, onCheckedChange = { dnsDistraction = it })
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Auto-Start Timer", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = timerAuto, onCheckedChange = { timerAuto = it })
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text("Silence Notifications", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = dnd, onCheckedChange = { dnd = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, emoji, profile, dnsDistraction, timerAuto, dnd) }, enabled = name.isNotBlank()) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(
    title: String,
    initialMinuteOfDay: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val state = rememberTimePickerState(
        initialHour = (initialMinuteOfDay / 60).coerceIn(0, 23),
        initialMinute = (initialMinuteOfDay % 60).coerceIn(0, 59),
        is24Hour = is24Hour
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { TimePicker(state = state) },
        confirmButton = {
            Button(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
