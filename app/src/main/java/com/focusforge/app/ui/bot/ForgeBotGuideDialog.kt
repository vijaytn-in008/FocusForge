package com.focusforge.app.ui.bot

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.focusforge.app.ui.components.ForgeCard
import com.focusforge.app.ui.components.GlowingGreenFlameBadge
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Emerald600
import com.focusforge.app.util.StreakMilestoneHelper
import com.focusforge.app.widget.KoorVaalWidgetUpdater
import com.focusforge.app.widget.WidgetActionBus

@Composable
fun ForgeBotGuideDialog(
    initialUserName: String,
    onSaveUserName: (String) -> Unit,
    onCompleteOnboarding: () -> Unit,
    onDismiss: () -> Unit,
    onNavigateToTimer: (() -> Unit)? = null,
    onNavigateToSchedule: (() -> Unit)? = null
) {
    var step by remember { mutableIntStateOf(1) }
    var inputName by remember { mutableStateOf(initialUserName) }
    var selectedArchetype by remember { mutableStateOf("Student") }
    var notificationGranted by remember { mutableStateOf(false) }
    var previewStreakDays by remember { mutableIntStateOf(1) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        notificationGranted = isGranted
    }

    val displayName = inputName.trim().ifBlank { "Scholar" }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Emerald500.copy(alpha = 0.12f),
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 22.dp, vertical = 16.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Emerald500.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "KoorVaal Quest",
                                tint = Emerald500,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "KOORVAAL QUEST • $step/4",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Emerald500
                            )
                            Text(
                                text = when (step) {
                                    1 -> "Your Focus Identity"
                                    2 -> "Schedule + Exact Reminder"
                                    3 -> "Session & Emerald Streak"
                                    else -> "Shield & Sanctuary Rules"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            onSaveUserName(displayName)
                            onCompleteOnboarding()
                            onDismiss()
                        }
                    ) {
                        Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Segmented Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 1..4) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (i <= step) Emerald500 else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Body
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    AnimatedContent(targetState = step, label = "onboardingStep") { currentStep ->
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            when (currentStep) {
                                1 -> {
                                    GuideContentBubble(
                                        title = "Welcome to KoorVaal",
                                        message = "Learn by doing in 3 short quests. All your schedules, sessions, and shield rules stay 100% private on this device."
                                    )
                                    OutlinedTextField(
                                        value = inputName,
                                        onValueChange = { inputName = it },
                                        placeholder = { Text("Enter your name or title") },
                                        label = { Text("Display Name") },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    Text(
                                        text = "Pick Your Focus Mode",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val archetypes = listOf(
                                        "Student" to "Lectures, study blocks & exam prep",
                                        "Deep Builder" to "Coding, engineering & deep problem solving",
                                        "Creator" to "Writing, design & uninterrupted studio flow",
                                        "Discipline" to "Sleep tracking, habits & distraction shield"
                                    )
                                    archetypes.forEach { (role, desc) ->
                                        val selected = selectedArchetype == role
                                        ForgeCard(
                                            onClick = { selectedArchetype = role },
                                            borderColor = if (selected) Emerald500 else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                                            containerColor = if (selected) Emerald500.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(role, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                if (selected) {
                                                    Surface(shape = CircleShape, color = Emerald500) {
                                                        Icon(
                                                            Icons.Default.Check,
                                                            contentDescription = null,
                                                            tint = Color.White,
                                                            modifier = Modifier.padding(4.dp).size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                2 -> {
                                    GuideContentBubble(
                                        title = "Quest 1: Time-Block + Exact Reminder",
                                        message = "Time-blocks turn your $selectedArchetype goals into scheduled Deep Focus windows with automatic distraction blocking and exact-second reminders."
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = buildAnnotatedString {
                                                append("ACTION: ")
                                                pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                                append("Enable Notifications")
                                                pop()
                                                append(" below and keep Battery ")
                                                pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                                append("Unrestricted")
                                                pop()
                                                append(" so reminders & auto-start timers fire at 0s drift.")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                    ForgeCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                Icon(Icons.Default.Notifications, contentDescription = null, tint = Emerald500)
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column {
                                                    Text("Reminder Alerts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text("Wake screen & sound on time", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Button(
                                                onClick = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        notificationGranted = true
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = if (notificationGranted) Emerald600 else MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text(if (notificationGranted) "Enabled" else "Enable")
                                            }
                                        }
                                    }
                                    if (onNavigateToSchedule != null) {
                                        Button(
                                            onClick = {
                                                onSaveUserName(displayName)
                                                onCompleteOnboarding()
                                                onDismiss()
                                                WidgetActionBus.emit(KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK)
                                                onNavigateToSchedule()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(50.dp)
                                        ) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Try Now: Create Time-Block + Reminder →", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                3 -> {
                                    val milestone = StreakMilestoneHelper.resolve(previewStreakDays)
                                    ForgeCard(
                                        borderColor = milestone.accentColor.copy(alpha = 0.65f),
                                        containerColor = milestone.accentColor.copy(alpha = 0.10f)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    previewStreakDays = when (previewStreakDays) {
                                                        1 -> 7
                                                        7 -> 30
                                                        30 -> 100
                                                        else -> 1
                                                    }
                                                }
                                                .padding(18.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            GlowingGreenFlameBadge(days = previewStreakDays, size = 76.dp)
                                            Text(
                                                text = "$previewStreakDays-Day • ${milestone.tierTitle}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = milestone.accentColor
                                            )
                                            Text(
                                                text = "Tap flame to preview Streak Levels (1d → 7d → 30d → 100d)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    GuideContentBubble(
                                        title = "Quest 2: Starter Session & First 2 Streaks",
                                        message = "Launch your 15m starter Deep Focus session below! Complete 15m+ Deep Focus blocks or Activities to unlock Level 1 (1d • Emerald Spark) today and Level 2 (3d • Steady Ember) in 3 days."
                                    )
                                    val questContext = androidx.compose.ui.platform.LocalContext.current
                                    if (onNavigateToTimer != null) {
                                        Button(
                                            onClick = {
                                                onSaveUserName(displayName)
                                                if (com.focusforge.app.service.TimerService.timerState.value.status == com.focusforge.app.service.TimerStatus.IDLE) {
                                                    com.focusforge.app.service.TimerService.startTimer(
                                                        context = questContext,
                                                        subject = "$selectedArchetype Starter Focus",
                                                        topic = "Quest 2 • Level 1 Streak",
                                                        durationSeconds = 15 * 60,
                                                        sessionType = com.focusforge.app.data.model.SessionType.DEEP
                                                    )
                                                }
                                                onCompleteOnboarding()
                                                onDismiss()
                                                onNavigateToTimer()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(50.dp)
                                        ) {
                                            Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Start 15m Starter Deep Focus →", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                4 -> {
                                    ForgeCard(borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "Rules That Lock / Protect You",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = buildAnnotatedString {
                                                        append("• ")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error))
                                                        append("STRICT LOCKED")
                                                        pop()
                                                        append(" Deep Work blocks cannot be shortened or weakened while running.\n• Missing a day ")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error))
                                                        append("RESETS STREAK TO DAY 0")
                                                        pop()
                                                        append(".\n• Daily encrypted backups (")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                                        append(".kvbak")
                                                        pop()
                                                        append(") auto-save to Downloads/KoorVaal.")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    GuideContentBubble(
                                        title = "100% Local Digital Sanctuary",
                                        message = "Zero accounts, zero cloud tracking, and zero readable domain logs. Everything stays on your device, $displayName."
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bottom Navigation Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 1) {
                        OutlinedButton(
                            onClick = { step-- },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.4f).height(52.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (step == 1) {
                                onSaveUserName(displayName)
                                step = 2
                            } else if (step < 4) {
                                step++
                            } else {
                                onSaveUserName(displayName)
                                onCompleteOnboarding()
                                onDismiss()
                                onNavigateToTimer?.invoke()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(if (step > 1) 0.6f else 1f).height(52.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when (step) {
                                1 -> "Start Quest 1"
                                2 -> "Next: Streak Quest"
                                3 -> "Next: Lock Rules"
                                else -> "Enter KoorVaal"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideContentBubble(title: String, message: String) {
    ForgeCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 21.sp
            )
        }
    }
}
