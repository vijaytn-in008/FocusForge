package com.focusforge.app.ui.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TaskStatus
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.scheduling.ActivityProgressCalculator
import com.focusforge.app.scheduling.BlockType
import com.focusforge.app.scheduling.PolicyBridge
import com.focusforge.app.service.TimerService
import com.focusforge.app.service.TimerStatus
import com.focusforge.app.ui.components.ForgeCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayDetailView(
    selectedDayIso: Int,
    todayIso: Int,
    is24HourDevice: Boolean,
    activeBlockId: Long?,
    customCategories: Map<Long, CustomBlockCategoryEntity>,
    blocks: List<TimeBlockEntity>,
    tasksForBlock: (Long) -> List<TaskEntity>,
    onSelectDay: (Int) -> Unit,
    onAddBlockForDay: (Int) -> Unit,
    onBlockClick: (TimeBlockEntity) -> Unit,
    onToggleEnabled: (TimeBlockEntity) -> Unit,
    onStartTimerForBlock: (TimeBlockEntity) -> Unit,
    onTickTask: (TaskEntity) -> Unit,
    blockRunsById: Map<Long, com.focusforge.app.data.local.entity.BlockRunEntity> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val timerState by TimerService.timerState.collectAsState()
    Column(modifier = modifier.fillMaxSize()) {
        // Day selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (isoDay in 1..7) {
                val isSelected = isoDay == selectedDayIso
                val isToday = isoDay == todayIso
                Surface(
                    onClick = { onSelectDay(isoDay) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isToday -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = CalendarViewModel.isoDayShortName(isoDay),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                isToday -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }

        if (blocks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                    Text(
                        text = "No time blocks on ${CalendarViewModel.isoDayShortName(selectedDayIso)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Add a Deep Work, Shallow Work, Break, or Sleep block to automate Shield, DNS, and Timer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { onAddBlockForDay(selectedDayIso) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Time Block")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(blocks, key = { it.id }) { block ->
                    val type = BlockType.fromStringOrDefault(block.blockType)
                    val customCat = block.customCategoryId?.let { customCategories[it] }
                    val displayEmoji = customCat?.emoji ?: type.emoji
                    val displayCategoryName = customCat?.name ?: type.displayName
                    val policy = PolicyBridge.resolvePolicy(block, customCat)
                    val isActive = block.id == activeBlockId
                    val tasks = block.tasks.split(",").map { it.trim() }.filter { it.isNotEmpty() }

                    ForgeCard(
                        onClick = { onBlockClick(block) },
                        containerColor = type.colorToken.copy(alpha = if (isActive) 0.14f else 0.08f),
                        borderColor = if (isActive) type.colorToken.copy(alpha = 0.85f) else type.colorToken.copy(alpha = 0.38f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(type.colorToken)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$displayEmoji $displayCategoryName",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = type.colorToken
                                )
                                if (isActive) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = type.colorToken.copy(alpha = 0.15f)
                                    ) {
                                        Text(
                                            text = "ACTIVE NOW",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = type.colorToken,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                val run = blockRunsById[block.id]
                                val runStatusLabel = when {
                                    run?.attendance == com.focusforge.app.data.local.entity.BlockAttendance.ATTENDED.name -> "✓ Completed"
                                    run?.attendance == com.focusforge.app.data.local.entity.BlockAttendance.PARTLY.name -> "◐ Partial"
                                    run?.attendance == com.focusforge.app.data.local.entity.BlockAttendance.NOT_ATTENDED.name -> "✕ Skipped"
                                    run?.endedAt != null -> "✓ Completed"
                                    else -> null
                                }
                                if (runStatusLabel != null) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = runStatusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                Switch(
                                    checked = block.isEnabled,
                                    onCheckedChange = { onToggleEnabled(block) }
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = block.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${CalendarViewModel.formatMinutes(block.startMinuteOfDay, is24HourDevice)} – ${CalendarViewModel.formatMinutes(block.endMinuteOfDay, is24HourDevice)}" +
                                    if (block.isOvernight) " (overnight)" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val scheduledTasks = tasksForBlock(block.id)
                            if (scheduledTasks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scheduledTasks.forEach { task ->
                                        val isDone = task.status == TaskStatus.DONE.name
                                        Surface(
                                            onClick = { onTickTask(task) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (isDone) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (type == BlockType.DEEP_WORK || type == BlockType.SHALLOW_WORK) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val isThisBlockTimerRunning = timerState.status != TimerStatus.IDLE &&
                                    timerState.subject.equals(block.name, ignoreCase = true)
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                val targetDateKey = remember(selectedDayIso, todayIso) {
                                    val cal = java.util.Calendar.getInstance()
                                    val diff = (selectedDayIso - todayIso + 7) % 7
                                    cal.add(java.util.Calendar.DAY_OF_YEAR, diff)
                                    ActivityProgressCalculator.dateKey(cal.timeInMillis)
                                }
                                val wasStarted = remember(block.id, targetDateKey, timerState.status) {
                                    com.focusforge.app.scheduling.SkippedBlockStorage.isBlockStartedOnDate(ctx, block.id, targetDateKey)
                                }
                                if (isThisBlockTimerRunning) {
                                    Text(
                                        text = "⏱ Timer running for this block (Started)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                } else if (isActive) {
                                    val cal = java.util.Calendar.getInstance()
                                    val nowMin = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
                                    val remMin = if (block.endMinuteOfDay > block.startMinuteOfDay) {
                                        (block.endMinuteOfDay - nowMin).coerceIn(1, block.durationMinutes)
                                    } else {
                                        if (nowMin >= block.startMinuteOfDay) (1440 - nowMin + block.endMinuteOfDay).coerceIn(1, block.durationMinutes)
                                        else (block.endMinuteOfDay - nowMin).coerceIn(1, block.durationMinutes)
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(onClick = {
                                            com.focusforge.app.scheduling.SkippedBlockStorage.recordBlockStarted(ctx, block.id, targetDateKey)
                                            onStartTimerForBlock(block)
                                        }) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Start ${remMin}m Timer")
                                        }
                                        Text(
                                            text = if (wasStarted) "▶ Started" else "Not started yet",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (wasStarted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Scheduled for ${CalendarViewModel.formatMinutes(block.startMinuteOfDay, is24HourDevice)} – ${CalendarViewModel.formatMinutes(block.endMinuteOfDay, is24HourDevice)} (timer available during block)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            run {
                                val ctx = androidx.compose.ui.platform.LocalContext.current
                                val targetDateKey = remember(selectedDayIso, todayIso) {
                                    val cal = java.util.Calendar.getInstance()
                                    val diff = (selectedDayIso - todayIso + 7) % 7
                                    cal.add(java.util.Calendar.DAY_OF_YEAR, diff)
                                    ActivityProgressCalculator.dateKey(cal.timeInMillis)
                                }
                                var isSkippedOnDay by remember(block.id, targetDateKey) {
                                    mutableStateOf(com.focusforge.app.scheduling.SkippedBlockStorage.isSkippedOnDate(ctx, block.id, targetDateKey))
                                }
                                var skipReasonText by remember(block.id, targetDateKey) {
                                    mutableStateOf(com.focusforge.app.scheduling.SkippedBlockStorage.getSkipReason(ctx, block.id, targetDateKey))
                                }
                                var showSkipReasonDialog by remember { mutableStateOf(false) }

                                if (showSkipReasonDialog) {
                                    var selectedPreset by remember { mutableStateOf("Rescheduled to later") }
                                    var customReason by remember { mutableStateOf("") }
                                    val presets = listOf("Rescheduled to later", "Health / Emergency", "Completed earlier", "Custom reason")
                                    val finalReason = if (selectedPreset == "Custom reason") customReason.trim() else selectedPreset
                                    val isValid = finalReason.length >= 5
                                    androidx.compose.material3.AlertDialog(
                                        onDismissRequest = { showSkipReasonDialog = false },
                                        title = { Text("Why are you skipping ${block.name}?") },
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "Skipping affects your consistency. Choose a valid reason or start a short recovery session instead.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    presets.forEach { preset ->
                                                        androidx.compose.material3.FilterChip(
                                                            selected = selectedPreset == preset,
                                                            onClick = { selectedPreset = preset },
                                                            label = { Text(preset) }
                                                        )
                                                    }
                                                }
                                                if (selectedPreset == "Custom reason") {
                                                    androidx.compose.material3.OutlinedTextField(
                                                        value = customReason,
                                                        onValueChange = { customReason = it },
                                                        label = { Text("Valid reason (min 5 chars)") },
                                                        singleLine = true,
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                }
                                            }
                                        },
                                        confirmButton = {
                                            Button(
                                                enabled = isValid,
                                                onClick = {
                                                    com.focusforge.app.scheduling.SkippedBlockStorage.setSkipWithReason(
                                                        ctx,
                                                        block.id,
                                                        targetDateKey,
                                                        finalReason
                                                    )
                                                    isSkippedOnDay = true
                                                    skipReasonText = finalReason
                                                    showSkipReasonDialog = false
                                                }
                                            ) {
                                                Text("Confirm Skip")
                                            }
                                        },
                                        dismissButton = {
                                            androidx.compose.material3.TextButton(onClick = { showSkipReasonDialog = false }) {
                                                Text("Cancel")
                                            }
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))
                                androidx.compose.material3.FilterChip(
                                    selected = isSkippedOnDay,
                                    onClick = {
                                        if (isSkippedOnDay) {
                                            com.focusforge.app.scheduling.SkippedBlockStorage.clearSkipForDate(ctx, block.id, targetDateKey)
                                            isSkippedOnDay = false
                                            skipReasonText = null
                                        } else {
                                            showSkipReasonDialog = true
                                        }
                                    },
                                    label = {
                                        val dayName = CalendarViewModel.isoDayShortName(selectedDayIso)
                                        Text(
                                            if (isSkippedOnDay) "Skipped ($dayName): ${skipReasonText ?: "Planned"} (Tap to restore)"
                                            else if (selectedDayIso == todayIso) "Skip Today (Reason required)"
                                            else "Skip on $dayName"
                                        )
                                    }
                                )
                            }

                            if (block.purpose.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = block.purpose,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (tasks.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    tasks.forEach { task ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = task,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PolicyBadge("Shield: ${policy.shieldProfile.name}", type.colorToken)
                                PolicyBadge(
                                    if (policy.dnsDistraction) "DNS Distraction: ON" else "DNS Distraction: OFF",
                                    MaterialTheme.colorScheme.secondary
                                )
                                if (policy.dndEnabled) {
                                    PolicyBadge("DND: ON", MaterialTheme.colorScheme.primary)
                                }
                                if (policy.timerAutoSuggest) {
                                    PolicyBadge("Timer Prompt", MaterialTheme.colorScheme.tertiary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicyBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
