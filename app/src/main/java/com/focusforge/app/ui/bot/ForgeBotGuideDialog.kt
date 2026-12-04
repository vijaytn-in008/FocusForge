package com.focusforge.app.ui.bot

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Emerald600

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

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        notificationGranted = isGranted
    }

    val displayName = inputName.trim().ifBlank { "Scholar" }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Emerald500.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.School,
                        contentDescription = "Focus Quest",
                        tint = Emerald600,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "KoorVaal Quest ($step/4)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (step) {
                            1 -> "Choose Your Focus Identity"
                            2 -> "Quest 1 • Time-Block & Reminder"
                            3 -> "Quest 2 • Session & Emerald Streak"
                            else -> "Quest 3 • Local Sanctuary & Rules"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Emerald500,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Progress Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (i in 1..4) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (i <= step) Emerald500 else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }

                when (step) {
                    // STEP 1: Identity & User Type
                    1 -> {
                        GuideContentBubble(
                            title = "Welcome to KoorVaal",
                            message = "Learn by doing in 3 quick quests. First, tell us your name and focus style so we tailor your workspace."
                        )

                        OutlinedTextField(
                            value = inputName,
                            onValueChange = { inputName = it },
                            placeholder = { Text("Enter your name or title") },
                            label = { Text("Your Name") },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Text(
                            text = "What best describes your focus?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val archetypes = listOf(
                            "Student" to "Exams, lectures & study blocks",
                            "Deep Builder" to "Coding, engineering & makers",
                            "Creator" to "Writing, design & studio flow",
                            "Discipline" to "Habits, sleep & distraction shield"
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            archetypes.forEach { (role, desc) ->
                                val selected = selectedArchetype == role
                                Surface(
                                    onClick = { selectedArchetype = role },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) Emerald500.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (selected) Emerald500 else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(role, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (selected) {
                                            Icon(Icons.Default.Check, contentDescription = null, tint = Emerald500)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // STEP 2: Quest 1 - Time Block + Reminder
                    2 -> {
                        GuideContentBubble(
                            title = "Quest 1: Schedule a Time-Block + Reminder",
                            message = "Time-blocks turn intentions into locked focus windows ($selectedArchetype mode). Add a reminder so KoorVaal wakes you on the exact second."
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "IMPORTANT: Grant Notifications & keep Battery Unrestricted so Android never delays your alarms.",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(12.dp)
                            )
                        }

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Enable Reminder Alerts",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            notificationGranted = true
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (notificationGranted) Emerald600 else MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    if (notificationGranted) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Enabled", fontSize = 12.sp)
                                    } else {
                                        Text("Enable", fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        if (onNavigateToSchedule != null) {
                            Button(
                                onClick = {
                                    onSaveUserName(displayName)
                                    onCompleteOnboarding()
                                    onDismiss()
                                    onNavigateToSchedule()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Go Create Time-Block + Reminder →")
                            }
                        }
                    }

                    // STEP 3: Quest 2 - Focus Session & Streak
                    3 -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Emerald500.copy(alpha = 0.12f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Emerald500.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                com.focusforge.app.ui.components.GlowingGreenFlameBadge(days = 1, size = 44.dp)
                                Column {
                                    Text(
                                        text = "Ignite Your Emerald Streak",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Emerald500
                                    )
                                    Text(
                                        text = "Complete 15m+ Deep Focus block or 15m+ logged Activity to earn +1 Streak Day & unlock 5h–10,000h Focus Badges.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        GuideContentBubble(
                            title = "Quest 2: Start a Session & Log It",
                            message = "Use the Focus Timer (single or Pomodoro cycles). When it finishes, rate your focus and save your journey to build your real Focus Hour Badges."
                        )

                        if (onNavigateToTimer != null) {
                            Button(
                                onClick = {
                                    onSaveUserName(displayName)
                                    onCompleteOnboarding()
                                    onDismiss()
                                    onNavigateToTimer()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Launch Focus Timer Quest →")
                            }
                        }
                    }

                    // STEP 4: Privacy, Strict Lock Highlight & Backup
                    4 -> {
                        GuideContentBubble(
                            title = "100% Local & Tamper-Aware",
                            message = "• All timers, App Shield, DNS Shield, and Sleep logs stay strictly on your device.\n" +
                                    "• STRICT MODE LOCKS active Deep Work blocks until their end time — read lock warnings carefully before enabling Strict!\n" +
                                    "• Daily Encrypted Auto-Backup (.kvbak) saves to Downloads/KoorVaal so you never lose data."
                        )
                    }
                }
            }
        },
        confirmButton = {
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
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = when (step) {
                        1 -> "Next: Quest 1"
                        2 -> "Next: Quest 2"
                        3 -> "Next: Final Step"
                        else -> "Start Forging, $displayName"
                    }
                )
            }
        },
        dismissButton = {
            if (step > 1) {
                TextButton(onClick = { step-- }) {
                    Text("Back")
                }
            } else {
                TextButton(
                    onClick = {
                        onSaveUserName(displayName)
                        onCompleteOnboarding()
                        onDismiss()
                    }
                ) {
                    Text("Skip")
                }
            }
        }
    )
}

@Composable
private fun GuideContentBubble(title: String, message: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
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
