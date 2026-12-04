package com.focusforge.app.ui.timer

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.service.TimerStatus
import com.focusforge.app.ui.components.ForgeCard
import com.focusforge.app.ui.theme.Amber500
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Emerald600
import com.focusforge.app.ui.theme.Rose500
import com.focusforge.app.ui.theme.Rose600
import com.focusforge.app.util.TimeUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    viewModel: TimerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val timerState = uiState.timerServiceState
    val isTimerActive = timerState.status == TimerStatus.RUNNING || timerState.status == TimerStatus.PAUSED

    var showStopConfirmation by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPendingJourney()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Screen Title
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isTimerActive) timerState.subject else "Focus Timer",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (isTimerActive) {
                    val timeFmt = remember { java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()) }
                    if (timerState.cycleLabel.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (timerState.isBreakPhase) {
                                Color(0xFF38BDF8).copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            }
                        ) {
                            Text(
                                text = timerState.cycleLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (timerState.isBreakPhase) Color(0xFF0284C7) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (timerState.startTimeMillis > 0L) {
                        val startedStr = timeFmt.format(java.util.Date(timerState.startTimeMillis))
                        val endStr = if (timerState.phaseEndTimeMillis > 0L) {
                            timeFmt.format(java.util.Date(timerState.phaseEndTimeMillis))
                        } else {
                            timeFmt.format(java.util.Date(System.currentTimeMillis() + timerState.remainingSeconds * 1000L))
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Started: $startedStr  •  Ends: $endStr",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (timerState.topic.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = timerState.topic,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Text(
                        text = "Cal Newport Deep Work Timer",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Pending Unsaved Journey Banners (preserves all saved-for-later journeys)
        if (!isTimerActive && uiState.pendingJourneys.isNotEmpty()) {
            items(uiState.pendingJourneys, key = { "${it.startTimeMillis}_${it.subject}" }) { pending ->
                Card(
                    onClick = { viewModel.openPendingJourney(pending) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved for Later • ${pending.durationMin}m ${pending.subject}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (pending.note.isNotBlank()) pending.note else "Tap to record & save your journey or discard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.EditNote,
                            contentDescription = "Record Journey",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Circular Timer Display
        item {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(240.dp)
                    .padding(12.dp)
            ) {
                val progress = if (isTimerActive && timerState.totalSeconds > 0) {
                    (timerState.remainingSeconds.toFloat() / timerState.totalSeconds.toFloat())
                } else {
                    1f
                }

                val animatedProgress by animateFloatAsState(targetValue = progress, label = "timerProgress")
                val activeColor = when {
                    timerState.isBreakPhase -> Color(0xFF38BDF8)
                    timerState.sessionType == SessionType.DEEP -> Emerald500
                    else -> Amber500
                }
                val trackColor = MaterialTheme.colorScheme.surfaceVariant

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidthPx = 14.dp.toPx()
                    drawCircle(
                        color = trackColor,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = activeColor,
                        startAngle = -90f,
                        sweepAngle = 360f * animatedProgress,
                        useCenter = false,
                        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val displaySeconds = if (isTimerActive) timerState.remainingSeconds else uiState.durationSecondsTotal
                    Text(
                        text = TimeUtils.formatSecondsToTime(displaySeconds),
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp,
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    val statusText = when (timerState.status) {
                        TimerStatus.RUNNING -> if (timerState.isBreakPhase) {
                            "BREAK • ${timerState.subject.ifBlank { "RECHARGE" }.uppercase()}"
                        } else {
                            timerState.subject.takeIf { it.isNotBlank() }?.uppercase()
                                ?: if (timerState.sessionType == SessionType.DEEP) "DEEP FOCUS" else "SHALLOW WORK"
                        }
                        TimerStatus.PAUSED -> "PAUSED"
                        TimerStatus.COMPLETED -> "COMPLETED"
                        TimerStatus.IDLE -> "${TimeUtils.formatSecondsToTime(uiState.durationSecondsTotal)} GOAL"
                    }

                    Surface(
                        color = if (isTimerActive) activeColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = statusText,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isTimerActive) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Configuration Section (Front & center when idle)
        if (!isTimerActive) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "SESSION CONFIGURATION",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        OutlinedTextField(
                            value = uiState.subjectInput,
                            onValueChange = viewModel::onSubjectChanged,
                            label = { Text("Subject / Discipline") },
                            placeholder = { Text("e.g. Physics, Law, Operating Systems") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = uiState.topicInput,
                            onValueChange = viewModel::onTopicChanged,
                            label = { Text("Topic / Specific Goal") },
                            placeholder = { Text("e.g. Practice Chapter 4 problems") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp)
                        )

                        // Completion & Reminder Alert Sound / Vibration selector
                        val soundPrefs = remember(context) {
                            context.getSharedPreferences("focusforge_reminder_sound", android.content.Context.MODE_PRIVATE)
                        }
                        var alertSoundMode by remember {
                            mutableStateOf(soundPrefs.getString("sound_mode", "DEFAULT") ?: "DEFAULT")
                        }
                        var alertSoundUri by remember {
                            mutableStateOf(soundPrefs.getString("sound_uri", null))
                        }
                        val audioPicker = androidx.activity.compose.rememberLauncherForActivityResult(
                            contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri != null) {
                                try {
                                    context.contentResolver.takePersistableUriPermission(
                                        uri,
                                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    )
                                } catch (_: Exception) {}
                                alertSoundMode = "CUSTOM"
                                alertSoundUri = uri.toString()
                                com.focusforge.app.ReminderPopupActivity.saveGlobalSoundPreference(
                                    context, "CUSTOM", uri.toString(), true
                                )
                            }
                        }
                        Text(
                            text = "Completion & Reminder Alert",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = alertSoundMode == "DEFAULT",
                                onClick = {
                                    alertSoundMode = "DEFAULT"
                                    com.focusforge.app.ReminderPopupActivity.saveGlobalSoundPreference(
                                        context, "DEFAULT", alertSoundUri, true
                                    )
                                },
                                label = { Text("Default Sound") }
                            )
                            FilterChip(
                                selected = alertSoundMode == "CUSTOM",
                                onClick = { audioPicker.launch(arrayOf("audio/*")) },
                                label = { Text(if (alertSoundMode == "CUSTOM" && alertSoundUri != null) "Custom Music ✓" else "Custom Music") }
                            )
                            FilterChip(
                                selected = alertSoundMode == "VIBRATION",
                                onClick = {
                                    alertSoundMode = "VIBRATION"
                                    com.focusforge.app.ReminderPopupActivity.saveGlobalSoundPreference(
                                        context, "VIBRATION", alertSoundUri, true
                                    )
                                },
                                label = { Text("Vibration") }
                            )
                        }
                    }
                }
            }
        }

        // Native Scroll-Wheel Timer Picker (HRS : MIN : SEC) + Typed Input Toggle + Quick Presets
        if (!isTimerActive) {
            item {
                var useTypedInput by remember { mutableStateOf(false) }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !useTypedInput,
                            onClick = { useTypedInput = false },
                            label = { Text("Wheel") }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = useTypedInput,
                            onClick = { useTypedInput = true },
                            label = { Text("Type") }
                        )
                    }

                    if (useTypedInput) {
                        ManualTimeInputRow(
                            totalSeconds = uiState.durationSecondsTotal,
                            onTotalSecondsChanged = viewModel::onTotalSecondsChanged
                        )
                    } else {
                        TimerWheelPicker(
                            totalSeconds = uiState.durationSecondsTotal,
                            onTotalSecondsChanged = viewModel::onTotalSecondsChanged
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FocusTypeGlassCard(
                                title = "Deep Focus",
                                subtitle = "25m • Zero distraction",
                                icon = Icons.Default.Bolt,
                                accentColor = Emerald500,
                                selectedTextColor = Emerald600,
                                isSelected = uiState.subjectInput.equals("Deep Focus", ignoreCase = true),
                                onClick = {
                                    viewModel.onSubjectChanged("Deep Focus")
                                    viewModel.onTotalSecondsChanged(25 * 60)
                                    viewModel.onSessionTypeChanged(SessionType.DEEP)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FocusTypeGlassCard(
                                title = "Shallow Focus",
                                subtitle = "15m • Routine tasks",
                                icon = Icons.Default.Coffee,
                                accentColor = Amber500,
                                selectedTextColor = Color(0xFFD97706),
                                isSelected = uiState.subjectInput.equals("Shallow Focus", ignoreCase = true),
                                onClick = {
                                    viewModel.onSubjectChanged("Shallow Focus")
                                    viewModel.onTotalSecondsChanged(15 * 60)
                                    viewModel.onSessionTypeChanged(SessionType.SHALLOW)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FocusTypeGlassCard(
                                title = "Deep Breaks",
                                subtitle = "5m • Recharge",
                                icon = Icons.Default.Coffee,
                                accentColor = Color(0xFF0EA5E9),
                                selectedTextColor = Color(0xFF0284C7),
                                isSelected = uiState.subjectInput.equals("Deep Breaks", ignoreCase = true),
                                onClick = {
                                    viewModel.onSubjectChanged("Deep Breaks")
                                    viewModel.onTotalSecondsChanged(5 * 60)
                                    viewModel.onSessionTypeChanged(SessionType.SHALLOW)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            FocusTypeGlassCard(
                                title = "Short Break",
                                subtitle = "30s • Quick reset",
                                icon = Icons.Default.Bolt,
                                accentColor = Emerald500,
                                selectedTextColor = Emerald600,
                                isSelected = uiState.subjectInput.equals("Short Break", ignoreCase = true),
                                onClick = {
                                    viewModel.onSubjectChanged("Short Break")
                                    viewModel.onTotalSecondsChanged(30)
                                    viewModel.onSessionTypeChanged(SessionType.SHALLOW)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            30 to "30s",
                            120 to "2m",
                            300 to "5m",
                            900 to "15m",
                            1500 to "25m",
                            3000 to "50m"
                        ).forEach { (secs, label) ->
                            val isSelected = uiState.durationSecondsTotal == secs
                            FilterChip(
                                selected = isSelected,
                                onClick = { viewModel.onTotalSecondsChanged(secs) },
                                label = {
                                    Text(
                                        text = label,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Focus + Break Intervals",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = uiState.pomodoroBreakMinutes == 0 && uiState.pomodoroFocusSessions == 1,
                            onClick = {
                                viewModel.setPomodoroConfig(breakMinutes = 0, focusSessions = 1, breaksCount = 0)
                            },
                            label = { Text("Single") }
                        )
                        listOf(
                            Triple("15m + 2m", 15, 2),
                            Triple("25m + 5m", 25, 5),
                            Triple("45m + 10m", 45, 10),
                            Triple("50m + 10m", 50, 10)
                        ).forEach { (label, focusMin, breakMin) ->
                            val isSelected = uiState.durationSecondsTotal == focusMin * 60 &&
                                uiState.pomodoroBreakMinutes == breakMin
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    viewModel.onTotalSecondsChanged(focusMin * 60)
                                    val defaultSessions = if (uiState.pomodoroFocusSessions <= 1) 4 else uiState.pomodoroFocusSessions
                                    viewModel.setPomodoroConfig(
                                        breakMinutes = breakMin,
                                        focusSessions = defaultSessions,
                                        breaksCount = (defaultSessions - 1).coerceAtLeast(0)
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (uiState.pomodoroBreakMinutes > 0 || uiState.pomodoroFocusSessions > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Focus Sessions", style = MaterialTheme.typography.labelSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            onClick = {
                                                val s = (uiState.pomodoroFocusSessions - 1).coerceAtLeast(1)
                                                viewModel.setPomodoroConfig(uiState.pomodoroBreakMinutes, s, (s - 1).coerceAtLeast(0))
                                            }
                                        ) { Text("-") }
                                        Text("${uiState.pomodoroFocusSessions}", fontWeight = FontWeight.Bold)
                                        TextButton(
                                            onClick = {
                                                val s = (uiState.pomodoroFocusSessions + 1).coerceAtMost(12)
                                                viewModel.setPomodoroConfig(uiState.pomodoroBreakMinutes, s, (s - 1).coerceAtLeast(0))
                                            }
                                        ) { Text("+") }
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("Breaks (${uiState.pomodoroBreakMinutes}m)", style = MaterialTheme.typography.labelSmall)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            onClick = {
                                                val b = (uiState.pomodoroBreaksCount - 1).coerceAtLeast(0)
                                                viewModel.setPomodoroConfig(uiState.pomodoroBreakMinutes, uiState.pomodoroFocusSessions, b)
                                            }
                                        ) { Text("-") }
                                        Text("${uiState.pomodoroBreaksCount}", fontWeight = FontWeight.Bold)
                                        TextButton(
                                            onClick = {
                                                val b = (uiState.pomodoroBreaksCount + 1).coerceAtMost(12)
                                                viewModel.setPomodoroConfig(uiState.pomodoroBreakMinutes, uiState.pomodoroFocusSessions, b)
                                            }
                                        ) { Text("+") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Controls (Play / Pause / Stop)
        item {
            if (isTimerActive) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Stop button
                    IconButton(
                        onClick = { showStopConfirmation = true },
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Rose500.copy(alpha = 0.15f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop",
                            tint = Rose600,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(32.dp))

                    // Pause / Resume button
                    Button(
                        onClick = {
                            if (timerState.status == TimerStatus.RUNNING) {
                                viewModel.pauseTimer(context)
                            } else {
                                viewModel.resumeTimer(context)
                            }
                        },
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (timerState.status == TimerStatus.RUNNING) Amber500 else Emerald600
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = if (timerState.status == TimerStatus.RUNNING) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (timerState.status == TimerStatus.RUNNING) "Pause" else "Resume",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }
            } else {
                Button(
                    onClick = { viewModel.startTimer(context) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Begin Focus Session",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // In-App Partial-Completion Journey Page (records whether goals were achieved or not)
    if (showStopConfirmation) {
        val elapsedSec = (timerState.totalSeconds - timerState.remainingSeconds).coerceAtLeast(1)
        var earlyRating by remember { androidx.compose.runtime.mutableIntStateOf(4) }
        TimerCompletionFullScreen(
            subject = timerState.subject.ifBlank { "General Focus" },
            durationSeconds = elapsedSec,
            targetSeconds = timerState.totalSeconds,
            sessionType = timerState.sessionType,
            initialNote = "",
            currentRating = earlyRating,
            isPartialCompletion = true,
            onRatingSelected = { earlyRating = it.coerceIn(1, 5) },
            onSaveNow = { note ->
                showStopConfirmation = false
                viewModel.stopAndSaveSession(context, rating = earlyRating, reflectionNote = note)
            },
            onSaveLater = { note ->
                showStopConfirmation = false
                viewModel.stopAndSaveForLater(context, reflectionNote = note)
            },
            onDiscard = {
                showStopConfirmation = false
                viewModel.stopTimer(context, shouldSavePartial = false)
            }
        )
    }

    // Full-Screen Completion Alert (Record & Save Journey / Save Later / Discard)
    if (uiState.showRatingDialog) {
        TimerCompletionFullScreen(
            subject = uiState.completedSubject,
            durationSeconds = uiState.completedDurationSeconds,
            sessionType = uiState.completedSessionType,
            initialNote = uiState.activePendingJourney?.note ?: "",
            currentRating = uiState.selectedRating,
            onRatingSelected = viewModel::onRatingChanged,
            onSaveNow = { note -> viewModel.saveCompletedSession(uiState.selectedRating, note) },
            onSaveLater = { note -> viewModel.saveForLater(note) },
            onDiscard = viewModel::dismissRatingDialog
        )
    }
}

@Composable
private fun FocusTypeGlassCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    selectedTextColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val targetScale = when {
        isPressed -> 0.95f
        isSelected -> 1.0f
        else -> 0.97f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "glassCardScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassCardGlow"
    )

    val iconScale by animateFloatAsState(
        targetValue = if (isSelected) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f),
        label = "glassIconScale"
    )
    val tintAlpha by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        animationSpec = spring(stiffness = 320f),
        label = "glassTintAlpha"
    )

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val glassBackground = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                if (isSelected) accentColor.copy(alpha = 0.28f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                if (isSelected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = 0.08f + 0.26f * tintAlpha),
                Color.White.copy(alpha = 0.06f + 0.10f * tintAlpha),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.35f - 0.15f * tintAlpha)
            )
        )
    }

    val glassBorder = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                if (isSelected) accentColor.copy(alpha = 0.90f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                if (isSelected) accentColor.copy(alpha = 0.40f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.20f + 0.45f * tintAlpha),
                accentColor.copy(alpha = 0.18f + 0.72f * tintAlpha),
                Color.White.copy(alpha = 0.10f + 0.20f * tintAlpha)
            )
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(18.dp))
            .background(glassBackground)
            .border(
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, glassBorder),
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .scale(iconScale)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            if (isSelected) accentColor.copy(alpha = 0.26f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        )
                        .border(
                            width = 1.dp,
                            color = if (isSelected) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(11.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) selectedTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                AnimatedVisibility(
                    visible = isSelected,
                    enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = 400f)) + fadeIn(),
                    exit = scaleOut() + fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.25f))
                            .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = selectedTextColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) selectedTextColor else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerCompletionFullScreen(
    subject: String,
    durationSeconds: Int,
    sessionType: SessionType,
    initialNote: String,
    currentRating: Int,
    targetSeconds: Int = durationSeconds,
    isPartialCompletion: Boolean = false,
    onRatingSelected: (Int) -> Unit,
    onSaveNow: (String) -> Unit,
    onSaveLater: (String) -> Unit,
    onDiscard: () -> Unit
) {
    var reflectionNote by remember(initialNote) { mutableStateOf(initialNote) }
    var journeyState by remember(isPartialCompletion) {
        mutableStateOf(if (isPartialCompletion) "In Progress" else "Completed")
    }
    var nextAction by remember { mutableStateOf("") }
    val accentColor = if (sessionType == SessionType.DEEP) Emerald500 else Amber500
    val ratingDescriptions = listOf(
        1 to "Distracted • Tough session, still showed up",
        2 to "Fragmented • Frequent interruptions",
        3 to "Steady • Solid progress made",
        4 to "High Focus • Smooth study flow",
        5 to "Deep Flow • Peak concentration achieved"
    )
    val stateOptions = if (isPartialCompletion) {
        listOf("In Progress", "Completed", "Paused")
    } else {
        listOf("Completed", "In Progress", "Needs Review")
    }
    val nextActionChips = listOf("Continue next block", "Review notes", "Wrap up")
    val quickTags = listOf("Deep flow", "Zero distractions", "Milestone hit")
    val buildFinalNote: () -> String = {
        val prefix = if (isPartialCompletion) "[Partial • $journeyState]" else "[$journeyState]"
        val parts = buildList {
            add(prefix)
            if (nextAction.isNotBlank()) add("Next: ${nextAction.trim()}")
            if (reflectionNote.isNotBlank()) add(reflectionNote.trim())
        }
        parts.joinToString(" ")
    }

    val bgGradient = Brush.verticalGradient(
        colors = listOf(
            accentColor.copy(alpha = 0.22f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    val glassCardBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.08f),
            MaterialTheme.colorScheme.surface.copy(alpha = 0.35f)
        )
    )
    val glassBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.28f),
            accentColor.copy(alpha = 0.45f),
            Color.White.copy(alpha = 0.10f)
        )
    )

    Dialog(
        onDismissRequest = { onSaveLater(buildFinalNote()) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgGradient)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Top celebratory summary
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accentColor.copy(alpha = 0.34f), Color.White.copy(alpha = 0.12f))
                                )
                            )
                            .border(1.5.dp, glassBorderBrush, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (isPartialCompletion) "Partial Journey" else "Focus Complete!",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val completionCtx = LocalContext.current
                    val completionMsg = com.focusforge.app.util.ReminderMessageFormatter.formatCompletionHook(completionCtx, subject)
                    Text(
                        text = com.focusforge.app.util.ReminderMessageFormatter.styleWithUserName(
                            context = completionCtx,
                            message = completionMsg,
                            highlightColor = accentColor
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = if (sessionType == SessionType.DEEP) Icons.Default.Bolt else Icons.Default.Coffee,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            val durationLabel = if (isPartialCompletion && targetSeconds > durationSeconds) {
                                "${TimeUtils.formatSecondsToReadable(durationSeconds)} of ${TimeUtils.formatSecondsToReadable(targetSeconds)}"
                            } else {
                                TimeUtils.formatSecondsToReadable(durationSeconds)
                            }
                            Text(
                                text = "$durationLabel • ${if (sessionType == SessionType.DEEP) "Deep Work" else "Shallow Work"} • $subject",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                    }

                    // Duolingo-Style Streak Celebration & Weekly Window (M T W T F S S)
                    val baseStreak = remember { com.focusforge.app.util.ReminderMessageFormatter.getSavedStreakDays(completionCtx) }
                    val celebratedStreak = baseStreak.coerceAtLeast(1)
                    var streakTarget by remember { androidx.compose.runtime.mutableIntStateOf(if (baseStreak > 0) baseStreak - 1 else 0) }
                    var flamePopped by remember { mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        kotlinx.coroutines.delay(160)
                        flamePopped = true
                        streakTarget = celebratedStreak
                    }
                    val flameScale by animateFloatAsState(
                        targetValue = if (flamePopped) 1.0f else 0.35f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "duolingoFlameScale"
                    )
                    val animatedStreakNum by androidx.compose.animation.core.animateIntAsState(
                        targetValue = streakTarget,
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 850),
                        label = "completionStreakAnim"
                    )
                    val todayIso = remember {
                        com.focusforge.app.scheduling.OccurrenceEngine.calendarDayToIso(
                            java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
                        )
                    }
                    val milestone = remember(celebratedStreak) {
                        com.focusforge.app.util.StreakMilestoneHelper.resolve(celebratedStreak)
                    }
                    val animatedProgress by animateFloatAsState(
                        targetValue = if (flamePopped) milestone.progressToNext else 0f,
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 900),
                        label = "milestoneProgress"
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = milestone.accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.5.dp, milestone.accentColor.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth().scale(flameScale)
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            milestone.accentColor.copy(alpha = 0.18f),
                                            milestone.secondaryColor.copy(alpha = 0.08f)
                                        )
                                    )
                                )
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = milestone.accentColor.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, milestone.accentColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "${milestone.shortBadge} • ${milestone.tierTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = milestone.accentColor,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                            com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                                days = celebratedStreak,
                                size = 76.dp
                            )
                            Text(
                                text = "$animatedStreakNum-Day Streak",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = milestone.accentColor
                            )
                            Text(
                                text = milestone.nextMilestoneLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(milestone.accentColor, milestone.secondaryColor)
                                            )
                                        )
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, letter ->
                                    val iso = idx + 1
                                    val isToday = iso == todayIso
                                    val isLit = isToday || (iso < todayIso && (todayIso - iso) < celebratedStreak)
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(if (isLit) milestone.accentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                                            .border(
                                                width = if (isLit) 1.5.dp else 0.dp,
                                                color = if (isLit) milestone.accentColor else Color.Transparent,
                                                shape = CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isLit) {
                                            com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                                                days = celebratedStreak,
                                                size = 18.dp
                                            )
                                        } else {
                                            Text(
                                                text = letter,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Middle: Journey State + Next Action + Glassmorphic Rating + Reflection Card
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBrush)
                            .border(BorderStroke(1.dp, glassBorderBrush), RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (isPartialCompletion) "PARTIAL JOURNEY STATE" else "JOURNEY STATE & NEXT STEP",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                stateOptions.forEach { option ->
                                    val isSelected = journeyState == option
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { journeyState = option },
                                        label = {
                                            Text(
                                                text = option,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accentColor.copy(alpha = 0.24f),
                                            selectedLabelColor = accentColor
                                        )
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                nextActionChips.forEach { actionChip ->
                                    val isChosen = nextAction == actionChip
                                    FilterChip(
                                        selected = isChosen,
                                        onClick = { nextAction = if (isChosen) "" else actionChip },
                                        label = { Text("Next: $actionChip", style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBrush)
                            .border(BorderStroke(1.dp, glassBorderBrush), RoundedCornerShape(20.dp))
                            .padding(18.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Amber500,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "RATE YOUR FOCUS QUALITY",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                (1..5).forEach { star ->
                                    val isFilled = star <= currentRating
                                    val starScale by animateFloatAsState(
                                        targetValue = if (isFilled) 1.1f else 0.92f,
                                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 400f),
                                        label = "starScale"
                                    )
                                    Icon(
                                        imageVector = if (isFilled) Icons.Default.Star else Icons.Default.StarBorder,
                                        contentDescription = "Star $star",
                                        tint = if (isFilled) Amber500 else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .size(44.dp)
                                            .scale(starScale)
                                            .clickable { onRatingSelected(star) }
                                            .padding(4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val description = ratingDescriptions.firstOrNull { it.first == currentRating }?.second ?: ""
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                color = accentColor
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(glassCardBrush)
                            .border(BorderStroke(1.dp, glassBorderBrush), RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickTags.forEach { tag ->
                                    val isAdded = reflectionNote.contains(tag, ignoreCase = true)
                                    FilterChip(
                                        selected = isAdded,
                                        onClick = {
                                            reflectionNote = if (isAdded) {
                                                reflectionNote.replace(tag, "").replace("  ", " ").trim(',', ' ')
                                            } else {
                                                if (reflectionNote.isBlank()) tag else "${reflectionNote.trim()}, $tag"
                                            }
                                        },
                                        label = { Text(tag, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accentColor.copy(alpha = 0.22f),
                                            selectedLabelColor = accentColor
                                        )
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = reflectionNote,
                                onValueChange = { reflectionNote = it },
                                label = { Text("Record your journey (optional)") },
                                placeholder = { Text("What did you accomplish or notice?") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.EditNote, contentDescription = null)
                                },
                                minLines = 2,
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Bottom: Record & Save Journey / Save Later / Discard
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = { onSaveNow(buildFinalNote()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                    ) {
                        Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Record & Save Journey",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onSaveLater(buildFinalNote()) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(imageVector = Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Later", fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = onDiscard,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Rose600.copy(alpha = 0.5f))
                        ) {
                            Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = null, tint = Rose600, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Discard", color = Rose600, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualTimeInputRow(
    totalSeconds: Int,
    onTotalSecondsChanged: (Int) -> Unit
) {
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val initialHours = (safeTotal / 3600).coerceIn(0, 12)
    val initialMinutes = ((safeTotal % 3600) / 60).coerceIn(0, 59)
    val initialSeconds = (safeTotal % 60).coerceIn(0, 59)

    var hoursText by remember { mutableStateOf(initialHours.toString()) }
    var minutesText by remember { mutableStateOf(initialMinutes.toString()) }
    var secondsText by remember { mutableStateOf(initialSeconds.toString()) }

    androidx.compose.runtime.LaunchedEffect(totalSeconds) {
        val curH = hoursText.toIntOrNull() ?: 0
        val curM = minutesText.toIntOrNull() ?: 0
        val curS = secondsText.toIntOrNull() ?: 0
        val curTotal = curH * 3600 + curM * 60 + curS
        if (curTotal != safeTotal && (hoursText.isNotEmpty() || minutesText.isNotEmpty() || secondsText.isNotEmpty())) {
            hoursText = initialHours.toString()
            minutesText = initialMinutes.toString()
            secondsText = initialSeconds.toString()
        }
    }

    fun emitUpdated(hStr: String, mStr: String, sStr: String) {
        val h = (hStr.toIntOrNull() ?: 0).coerceIn(0, 12)
        val m = (mStr.toIntOrNull() ?: 0).coerceIn(0, 59)
        val s = (sStr.toIntOrNull() ?: 0).coerceIn(0, 59)
        val sum = h * 3600 + m * 60 + s
        if (sum > 0) {
            onTotalSecondsChanged(sum)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = hoursText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(2)
                hoursText = filtered
                emitUpdated(filtered, minutesText, secondsText)
            },
            label = { Text("HRS") },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(
            value = minutesText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(2)
                minutesText = filtered
                emitUpdated(hoursText, filtered, secondsText)
            },
            label = { Text("MIN") },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
        Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        OutlinedTextField(
            value = secondsText,
            onValueChange = { raw ->
                val filtered = raw.filter { it.isDigit() }.take(2)
                secondsText = filtered
                emitUpdated(hoursText, minutesText, filtered)
            },
            label = { Text("SEC") },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold
            ),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f)
        )
    }
}
