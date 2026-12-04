package com.focusforge.app.ui.bot

import android.Manifest
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusforge.app.ui.components.ForgeCard
import com.focusforge.app.ui.components.GlowingGreenFlameBadge
import com.focusforge.app.ui.theme.Amber500
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Emerald600
import com.focusforge.app.util.StreakMilestoneHelper
import com.focusforge.app.widget.KoorVaalWidgetUpdater
import com.focusforge.app.widget.WidgetActionBus

private data class OnboardingRoleOption(
    val title: String,
    val subtitle: String,
    val starterSubject: String
)

private val ROLE_OPTIONS = listOf(
    OnboardingRoleOption("Student", "Classes, study blocks, revisions & exams", "Deep Study"),
    OnboardingRoleOption("Deep Builder", "Coding, engineering & problem solving", "Deep Build"),
    OnboardingRoleOption("Creator", "Writing, design, editing & studio flow", "Creator Studio"),
    OnboardingRoleOption("Working Pro", "Focused sprints, meetings & work-life balance", "Work Sprint"),
    OnboardingRoleOption("Discipline", "Sleep routine, habits & distraction shield", "Focus Reset")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForgeBotGuideDialog(
    initialUserName: String,
    initialUserRole: String = "Student",
    onSaveUserName: (String) -> Unit,
    onSaveUserRole: (String) -> Unit = {},
    onCompleteOnboarding: () -> Unit,
    onDismiss: () -> Unit,
    onNavigateToTimer: (() -> Unit)? = null,
    onNavigateToSchedule: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var step by remember { mutableIntStateOf(1) }
    var selectedRole by remember {
        mutableStateOf(initialUserRole.ifBlank { "Student" })
    }
    var customRoleText by remember {
        mutableStateOf(
            if (ROLE_OPTIONS.none { it.title.equals(initialUserRole, ignoreCase = true) } && initialUserRole.isNotBlank()) {
                initialUserRole
            } else {
                ""
            }
        )
    }
    var useCustomRole by remember {
        mutableStateOf(
            initialUserRole.isNotBlank() && ROLE_OPTIONS.none { it.title.equals(initialUserRole, ignoreCase = true) }
        )
    }
    var inputName by remember { mutableStateOf(initialUserName) }
    var previewStreakDays by remember { mutableIntStateOf(1) }

    var hasNotifications by remember { mutableStateOf(checkNotificationsPermission(context)) }
    var hasUsageStats by remember { mutableStateOf(checkUsageStatsPermission(context)) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasBatteryUnrestricted by remember { mutableStateOf(checkBatteryUnrestricted(context)) }

    fun refreshSystemSettings() {
        hasNotifications = checkNotificationsPermission(context)
        hasUsageStats = checkUsageStatsPermission(context)
        hasOverlay = Settings.canDrawOverlays(context)
        hasBatteryUnrestricted = checkBatteryUnrestricted(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshSystemSettings()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotifications = isGranted || checkNotificationsPermission(context)
    }

    val resolvedRole = if (useCustomRole && customRoleText.isNotBlank()) {
        customRoleText.trim()
    } else {
        selectedRole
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
                                Emerald500.copy(alpha = 0.14f),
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
                                text = "KOORVAAL SETUP • $step/4",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Emerald500
                            )
                            Text(
                                text = when (step) {
                                    1 -> "What You Do & Your Name"
                                    2 -> "Settings to Turn On"
                                    3 -> "First Block & 15m Streak"
                                    else -> "Sanctuary Rules & Vault"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            onSaveUserName(displayName)
                            onSaveUserRole(resolvedRole)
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
                                        message = "Tell us what you do and your name so KoorVaal tailors your reminders, schedule blocks, and focus nudges. Everything stays 100% private on this device."
                                    )

                                    Text(
                                        text = "1. What do you do?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )

                                    ROLE_OPTIONS.forEach { option ->
                                        val selected = !useCustomRole && selectedRole.equals(option.title, ignoreCase = true)
                                        ForgeCard(
                                            onClick = {
                                                useCustomRole = false
                                                selectedRole = option.title
                                            },
                                            borderColor = if (selected) Emerald500 else MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
                                            containerColor = if (selected) Emerald500.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(13.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(option.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                    Text(option.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = useCustomRole,
                                            onClick = { useCustomRole = !useCustomRole },
                                            label = { Text("Other / Custom Role") },
                                            leadingIcon = {
                                                Icon(Icons.Default.WorkOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = Emerald500.copy(alpha = 0.18f),
                                                selectedLabelColor = Emerald500
                                            )
                                        )
                                    }

                                    if (useCustomRole) {
                                        OutlinedTextField(
                                            value = customRoleText,
                                            onValueChange = { customRoleText = it },
                                            placeholder = { Text("e.g., Medical Resident, Designer, Founder") },
                                            label = { Text("Your Role / Focus") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "2. What should we call you?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = inputName,
                                        onValueChange = { inputName = it },
                                        placeholder = { Text("Enter your name") },
                                        label = { Text("Your Name") },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                }

                                2 -> {
                                    val readyCount = listOf(hasNotifications, hasUsageStats, hasOverlay, hasBatteryUnrestricted).count { it }
                                    GuideContentBubble(
                                        title = "Turn On Essential Android Settings ($readyCount/4 Ready)",
                                        message = "Hey $displayName, Android restricts background alarms, screen time, and app blocking by default. Turn on these 4 settings so KoorVaal runs reliably:"
                                    )

                                    OnboardingSettingRow(
                                        icon = Icons.Default.Notifications,
                                        title = "Notifications",
                                        description = "Required for exact-second reminders, timer controls & wake-up alerts.",
                                        isGranted = hasNotifications,
                                        actionLabel = "Turn On",
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                }
                                                runCatching { context.startActivity(intent) }
                                            }
                                        }
                                    )

                                    OnboardingSettingRow(
                                        icon = Icons.Default.QueryStats,
                                        title = "Usage Access",
                                        description = "Lets KoorVaal detect distracting apps to block and show Screen Time trends.",
                                        isGranted = hasUsageStats,
                                        actionLabel = "Open Settings",
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                                            }
                                        }
                                    )

                                    OnboardingSettingRow(
                                        icon = Icons.Default.Layers,
                                        title = "Display Over Other Apps",
                                        description = "Allows full-screen focus reminders and App Shield block overlays.",
                                        isGranted = hasOverlay,
                                        actionLabel = "Open Settings",
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                )
                                            }
                                        }
                                    )

                                    OnboardingSettingRow(
                                        icon = Icons.Default.BatteryChargingFull,
                                        title = "Battery Unrestricted",
                                        description = "Stops Android Doze from delaying alarms or pausing your focus timer.",
                                        isGranted = hasBatteryUnrestricted,
                                        actionLabel = "Allow",
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                )
                                            }
                                        }
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = Amber500.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, Amber500.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Tip: You can also review or toggle these anytime in Shield → Permissions.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(12.dp)
                                        )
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
                                        title = "Plan & Earn Your First Streak, $displayName",
                                        message = "Schedule a $resolvedRole Time-Block for automatic distraction blocking + exact reminders, or start a 15m Deep Focus session right now to unlock Level 1 (Emerald Spark)."
                                    )

                                    if (onNavigateToSchedule != null) {
                                        OutlinedButton(
                                            onClick = {
                                                onSaveUserName(displayName)
                                                onSaveUserRole(resolvedRole)
                                                onCompleteOnboarding()
                                                onDismiss()
                                                WidgetActionBus.emit(KoorVaalWidgetUpdater.ACTION_CREATE_BLOCK)
                                                onNavigateToSchedule()
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Create First Time-Block →", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (onNavigateToTimer != null) {
                                        Button(
                                            onClick = {
                                                onSaveUserName(displayName)
                                                onSaveUserRole(resolvedRole)
                                                if (com.focusforge.app.service.TimerService.timerState.value.status == com.focusforge.app.service.TimerStatus.IDLE) {
                                                    com.focusforge.app.service.TimerService.startTimer(
                                                        context = context,
                                                        subject = "$resolvedRole Starter Focus",
                                                        topic = "Level 1 Emerald Spark",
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
                                                    text = "Rules That Protect Your Focus",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = buildAnnotatedString {
                                                        append("• ")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error))
                                                        append("STRICT LOCKED")
                                                        pop()
                                                        append(" Deep Work blocks cannot be shortened or deleted while running.\n• Missing a day ")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error))
                                                        append("RESETS STREAK TO DAY 0")
                                                        pop()
                                                        append(".\n• Daily backups (")
                                                        pushStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                                        append("koorvaal.json / .kvbak")
                                                        pop()
                                                        append(") can run at your chosen time in Downloads/KoorVaal.")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    GuideContentBubble(
                                        title = "100% Local Digital Sanctuary",
                                        message = "Zero accounts, zero cloud tracking, and zero readable domain logs. Everything stays on your device, $displayName ($resolvedRole)."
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
                                onSaveUserRole(resolvedRole)
                                step = 2
                            } else if (step < 4) {
                                step++
                            } else {
                                onSaveUserName(displayName)
                                onSaveUserRole(resolvedRole)
                                onCompleteOnboarding()
                                onDismiss()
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
                                1 -> "Next: System Settings"
                                2 -> "Next: First Quest"
                                3 -> "Next: Sanctuary Rules"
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
private fun OnboardingSettingRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    ForgeCard(
        borderColor = if (isGranted) Emerald500.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        containerColor = if (isGranted) Emerald500.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isGranted) Emerald500.copy(alpha = 0.16f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isGranted) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isGranted) Emerald600 else MaterialTheme.colorScheme.primary
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (isGranted) {
                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ON", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Text(actionLabel, fontWeight = FontWeight.Bold, fontSize = 12.sp)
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

private fun checkNotificationsPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        true
    }
}

private fun checkUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun checkBatteryUnrestricted(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}
