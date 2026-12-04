package com.focusforge.app.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.RangeSlider
import androidx.compose.runtime.rememberCoroutineScope
import com.focusforge.app.util.VideoTrimmer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.focusforge.app.data.model.Session
import com.focusforge.app.data.model.SessionType
import com.focusforge.app.scheduling.ResolvedBlock
import com.focusforge.app.ui.calendar.CalendarViewModel
import com.focusforge.app.ui.bot.ForgeBotGuideDialog
import com.focusforge.app.ui.components.ForgeCard
import com.focusforge.app.ui.components.ForgeGradientCard
import com.focusforge.app.ui.components.ForgeStatusPill
import com.focusforge.app.ui.theme.Amber500
import com.focusforge.app.ui.theme.Emerald100
import com.focusforge.app.ui.theme.Emerald500
import com.focusforge.app.ui.theme.Emerald600
import com.focusforge.app.ui.theme.Emerald700
import com.focusforge.app.ui.theme.Slate850
import com.focusforge.app.util.FocusShareCardGenerator
import com.focusforge.app.util.ShareCardOptions
import com.focusforge.app.util.ShareTimeframe
import com.focusforge.app.util.TimeUtils

@Composable
fun HomeScreen(
    onNavigateToTimer: () -> Unit,
    onNavigateToShield: () -> Unit,
    onNavigateToProtection: () -> Unit = {},
    onNavigateToSchedule: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var showSharePreview by remember { mutableStateOf(false) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showStreakVault by remember { mutableStateOf(false) }
    var showWidgetsStudio by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshScreenTime()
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
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showEditNameDialog = true }
                        .padding(end = 12.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (uiState.userName.isNotBlank()) "Welcome, ${uiState.userName}" else "KoorVaal",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Name",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Local-First Digital Sanctuary",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Emerald500.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.38f)),
                        modifier = Modifier.clickable { showStreakVault = true }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                                days = uiState.streakSummary.currentStreakDays,
                                size = 18.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (uiState.streakSummary.currentStreakDays > 0) {
                                    "${uiState.streakSummary.currentStreakDays}d Streak • Best ${uiState.streakSummary.longestStreakDays}d"
                                } else {
                                    "0d Streak • Complete Deep Focus or Activity"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Emerald500
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { showSharePreview = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Share Focus Report",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Surface(
                        onClick = { viewModel.openBotGuide() },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.School,
                                contentDescription = "Focus Guide",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Emotional Streak & Accountability Card
        item {
            val streakDays = uiState.streakSummary.currentStreakDays
            val bestStreak = uiState.streakSummary.longestStreakDays
            var animateTarget by remember { mutableIntStateOf(0) }
            androidx.compose.runtime.LaunchedEffect(streakDays) {
                animateTarget = streakDays
            }
            val animatedStreak by androidx.compose.animation.core.animateIntAsState(
                targetValue = animateTarget,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 850,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                ),
                label = "streakCounterAnim"
            )
            val badgeScale by animateFloatAsState(
                targetValue = if (animatedStreak > 0 && animatedStreak == streakDays) 1.04f else 1f,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "streakBadgePulse"
            )
            val recentSkips = remember(uiState.completedBlocksToday) {
                com.focusforge.app.scheduling.SkippedBlockStorage.getRecentSkipRecords(context, 7)
            }
            val milestone = remember(streakDays) {
                com.focusforge.app.util.StreakMilestoneHelper.resolve(streakDays)
            }
            val streakTitle = when {
                streakDays >= 100 -> "$animatedStreak-Day Century Crown"
                streakDays >= 30 -> "$animatedStreak-Day Verdant Mastery"
                streakDays >= 7 -> "$animatedStreak-Day Twin Blaze"
                streakDays > 0 -> "$animatedStreak-Day Emerald Streak"
                else -> "Streak at 0 Days"
            }
            val streakSubtitle = when {
                streakDays >= 100 -> "Elite discipline ($streakDays days)! 100+ day Deep Focus & Activity chain."
                streakDays >= 30 -> "Mastery unlocked ($streakDays days). ${milestone.nextMilestoneLabel}."
                streakDays >= 7 -> "You've shown up $streakDays days in a row. ${milestone.nextMilestoneLabel}."
                streakDays > 0 -> "Momentum is real ($streakDays day${if (streakDays == 1) "" else "s"}). ${milestone.nextMilestoneLabel}."
                else -> "Complete 1 scheduled Deep Focus block or logged Activity today to ignite Day 1."
            }
            ForgeCard(
                onClick = { showStreakVault = true },
                borderColor = if (streakDays > 0) milestone.accentColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                            days = streakDays,
                            size = 46.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = streakTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = milestone.tierTitle,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = milestone.accentColor
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (streakDays > 0) milestone.accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, milestone.accentColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${animatedStreak}d • Best ${bestStreak}d",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (streakDays > 0) milestone.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Text(
                        text = streakSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (streakDays > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(milestone.progressToNext)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(milestone.accentColor, milestone.secondaryColor)
                                        )
                                    )
                            )
                        }
                    }
                    Text(
                        text = "How streaks work: Complete at least 1 Deep Focus Time Block (start to end) or logged Activity each day.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    // 7-Day Weekly Streak Window (M T W T F S S)
                    val todayIso = remember {
                        com.focusforge.app.scheduling.OccurrenceEngine.calendarDayToIso(
                            java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
                        )
                    }
                    val dayLabels = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dayLabels.forEachIndexed { idx, letter ->
                            val iso = idx + 1
                            val isDone = iso in uiState.weekCompletedIsoDays
                            val isToday = iso == todayIso
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isDone -> Amber500
                                                isToday -> MaterialTheme.colorScheme.primaryContainer
                                                else -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDone) "🔥" else letter,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = when {
                                            isDone -> Color.White
                                            isToday -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                                Text(
                                    text = if (isToday) "Today" else letter,
                                    fontSize = 9.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (recentSkips.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "⚠️ ${recentSkips.size} skipped block(s) this week",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "Recover Now →",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.clickable { onNavigateToTimer() }
                                )
                            }
                        }
                    } else if (streakDays == 0) {
                        OutlinedButton(
                            onClick = onNavigateToTimer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Start a Recovery Block Now")
                        }
                    }
                }
            }
        }

        // Hero Focus Card with gradient & direct Start CTA
        item {
            val animatedRatio by animateFloatAsState(
                targetValue = uiState.deepWorkRatio,
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "heroRatio"
            )

            ForgeGradientCard(
                brush = Brush.linearGradient(
                    colors = listOf(Emerald700, Emerald600, Slate850)
                )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TODAY'S FOCUS",
                            style = MaterialTheme.typography.labelLarge,
                            color = Emerald100,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "${uiState.todaySessions.size} session(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = TimeUtils.formatMinutesToDuration(uiState.todayDeepMinutes),
                                fontSize = 38.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                text = "Deep work logged today",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = TimeUtils.formatMinutesToDuration(uiState.todayTotalMinutes),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Total focus",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val totalFocusMin = uiState.todayDeepMinutes + uiState.shallowMinutes
                    val deepSegmentRatio by animateFloatAsState(
                        targetValue = if (totalFocusMin > 0) uiState.todayDeepMinutes.toFloat() / totalFocusMin else 0f,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "deepSegmentRatio"
                    )
                    val shallowSegmentRatio by animateFloatAsState(
                        targetValue = if (totalFocusMin > 0) uiState.shallowMinutes.toFloat() / totalFocusMin else 0f,
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        label = "shallowSegmentRatio"
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        if (deepSegmentRatio > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(deepSegmentRatio)
                                    .background(Emerald100)
                            )
                        }
                        if (shallowSegmentRatio > 0f) {
                            if (deepSegmentRatio > 0f) {
                                Spacer(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .fillMaxHeight()
                                        .background(Emerald700.copy(alpha = 0.65f))
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(shallowSegmentRatio)
                                    .background(Amber500)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LegendDotText("Deep: ${TimeUtils.formatMinutesToDuration(uiState.todayDeepMinutes)}", Emerald100, Color.White.copy(alpha = 0.9f))
                        LegendDotText("Shallow: ${TimeUtils.formatMinutesToDuration(uiState.shallowMinutes)}", Amber500, Color.White.copy(alpha = 0.9f))
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = onNavigateToTimer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Emerald700
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Start Focus Session",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Active / Next Calendar Block Card (Phase 4 PolicyBridge)
        if (uiState.activeBlock != null || uiState.nextBlock != null) {
            item {
                ActiveScheduleBlockCard(
                    activeBlock = uiState.activeBlock,
                    nextBlock = uiState.nextBlock,
                    onClick = onNavigateToSchedule
                )
            }
        }

        // Streak Showcase Card (Phase 4)
        item {
            StreakShowcaseCard(
                currentStreakDays = uiState.streakSummary.currentStreakDays,
                longestStreakDays = uiState.streakSummary.longestStreakDays,
                totalCompletedBlocks = uiState.streakSummary.totalCompletedBlocks,
                onShareStreak = { showSharePreview = true }
            )
        }

        // Quick Protection Cards: App Shield & Web & DNS (pure Emerald + Slate theme)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ForgeCard(
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToShield,
                    borderColor = if (uiState.isBlockerActive) Emerald500.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (uiState.isBlockerActive) Icons.Default.Shield else Icons.Default.Block,
                                contentDescription = null,
                                tint = if (uiState.isBlockerActive) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            ForgeStatusPill(
                                label = if (uiState.isBlockerActive) uiState.activeProfile.name else "OFF",
                                active = uiState.isBlockerActive
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "App Shield",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${uiState.blockedAppCount} guarded apps",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ForgeCard(
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToProtection,
                    borderColor = if (uiState.isDnsRunning) Emerald500.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Public,
                                contentDescription = null,
                                tint = if (uiState.isDnsRunning) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            ForgeStatusPill(
                                label = if (uiState.isDnsRunning) "ON" else "OFF",
                                active = uiState.isDnsRunning
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Web & DNS",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${uiState.todayBlockedSitesCount} blocked today",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Interactive 7-Day Focus Chart
        item {
            SevenDayFocusChartCard(
                days = uiState.dailyFocusHistory,
                weekTotalMinutes = uiState.past7DaysTotalMinutes,
                weekDeepMinutes = uiState.past7DaysDeepMinutes
            )
        }

        // Today's Screen Time Card
        item {
            ForgeCard(onClick = onNavigateToShield) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Today's Screen Time",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = uiState.topScreenTimeAppName?.let { "Most used: $it" } ?: "Tap to view app breakdown",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = TimeUtils.formatMinutesToDuration(uiState.todayScreenTimeMinutes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Daily Notes & Ideas Card (included in .kvbak & .json backups)
        item {
            var todayNotes by remember { mutableStateOf(com.focusforge.app.data.repository.DailyNotesStorage.loadForToday(context)) }
            var showAddNoteDialog by remember { mutableStateOf(false) }
            var noteDraft by remember { mutableStateOf("") }

            ForgeCard(borderColor = Emerald500.copy(alpha = 0.35f)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Daily Notes & Ideas",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Events, thoughts & reflections • Saved in Backup",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { showAddNoteDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("+ Add Note", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (todayNotes.isEmpty()) {
                        Text(
                            text = "No notes recorded today. Capture key wins, ideas, or events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        todayNotes.take(4).forEach { note ->
                            val timeStr = remember(note.createdAt) {
                                java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                    .format(java.util.Date(note.createdAt))
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.text,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = timeStr,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Emerald500
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            todayNotes = com.focusforge.app.data.repository.DailyNotesStorage.deleteNote(context, note.id)
                                        }
                                    ) {
                                        Text("✕", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showAddNoteDialog) {
                AlertDialog(
                    onDismissRequest = { showAddNoteDialog = false },
                    title = { Text("Add Daily Note", fontWeight = FontWeight.Bold) },
                    text = {
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            label = { Text("Event, Idea, or Reflection") },
                            placeholder = { Text("What happened today?") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                todayNotes = com.focusforge.app.data.repository.DailyNotesStorage.addNote(context, noteDraft)
                                noteDraft = ""
                                showAddNoteDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                        ) {
                            Text("Save Note")
                        }
                    },
                    dismissButton = {
                        OutlinedButton(onClick = { showAddNoteDialog = false }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }

        // Glassmorphic Widgets & Quick Tap Activity Counts Card
        item {
            Surface(
                onClick = { showWidgetsStudio = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = BorderStroke(1.1.dp, Emerald500.copy(alpha = 0.45f)),
                shadowElevation = 4.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            androidx.compose.ui.graphics.Brush.linearGradient(
                                listOf(
                                    Color(0xFF0A241C),
                                    Color(0xFF103A2D),
                                    Color(0xFF081B15)
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "WIDGETS & QUICK TAP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF6EE7B7)
                                )
                                Text(
                                    text = "Tap to count activities or pin home widgets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFA7F3D0)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Emerald500.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "Open Studio →",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFECFDF5),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (uiState.quickTapActivities.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.quickTapActivities.take(5).forEach { act ->
                                    val isMin = act.goalType.startsWith("MINUTES_")
                                    val countLabel = if (isMin) {
                                        if ((act.goalValue ?: 0) > 0) "${act.todayCountOrMinutes}/${act.goalValue}m" else "${act.todayCountOrMinutes}m"
                                    } else {
                                        if ((act.goalValue ?: 0) > 0) "${act.todayCountOrMinutes}/${act.goalValue}" else "${act.todayCountOrMinutes}"
                                    }
                                    Surface(
                                        onClick = { viewModel.quickTapActivity(act.id, isMin) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = Color(0x3310B981),
                                        border = BorderStroke(1.dp, Color(0x806EE7B7))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (isMin) "+15m" else "+1",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF34D399)
                                            )
                                            Text(
                                                text = act.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                maxLines = 1
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color.White.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = countLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFA7F3D0),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Today's Sessions Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Today's Sessions",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${uiState.todaySessions.size} logged",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.todaySessions.isEmpty()) {
            item {
                ForgeCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "“Deep work is the ability to focus without distraction on a cognitively demanding task.”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 22.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "— Cal Newport, Deep Work",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            items(uiState.todaySessions, key = { it.id }) { session ->
                TodaySessionItem(session = session)
            }
        }
    }

    if (uiState.showBotGuide) {
        ForgeBotGuideDialog(
            initialUserName = uiState.userName,
            initialUserRole = uiState.userRole,
            onSaveUserName = viewModel::saveUserName,
            onSaveUserRole = viewModel::saveUserRole,
            onCompleteOnboarding = viewModel::completeOnboarding,
            onDismiss = viewModel::dismissBotGuide,
            onNavigateToTimer = onNavigateToTimer,
            onNavigateToSchedule = onNavigateToSchedule
        )
    }

    if (showStreakVault) {
        StreakAndFocusBadgesDialog(
            currentStreakDays = uiState.streakSummary.currentStreakDays,
            longestStreakDays = uiState.streakSummary.longestStreakDays,
            totalFocusHours = uiState.totalFocusHours,
            onDismiss = { showStreakVault = false }
        )
    }

    if (showSharePreview) {
        val coroutineScope = rememberCoroutineScope()
        var shareName by remember(uiState.userName) { mutableStateOf(uiState.userName) }
        var shareOptions by remember { mutableStateOf(ShareCardOptions()) }
        var backgroundPhoto by remember { mutableStateOf<Bitmap?>(null) }
        var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
        var videoDurationSec by remember { mutableStateOf(0f) }
        var trimStartSec by remember { mutableStateOf(0f) }
        var trimLengthSec by remember { mutableStateOf(15f) }
        var muteOriginalAudio by remember { mutableStateOf(false) }
        var externalAudioUri by remember { mutableStateOf<Uri?>(null) }
        var isExportingVideo by remember { mutableStateOf(false) }

        val audioPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                externalAudioUri = uri
            }
        }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                selectedVideoUri = null
                backgroundPhoto = FocusShareCardGenerator.decodePhotoFromUri(context, uri)
            }
        }

        val videoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                backgroundPhoto = null
                selectedVideoUri = uri
                val durMs = VideoTrimmer.getVideoDurationMs(context, uri)
                val durSec = (durMs / 1000f).coerceAtLeast(1f)
                videoDurationSec = durSec
                trimStartSec = 0f
                trimLengthSec = durSec.coerceAtMost(30f)
            }
        }

        val timeframeSessions = when (shareOptions.timeframe) {
            ShareTimeframe.TODAY -> uiState.todaySessions
            ShareTimeframe.WEEK_7 -> uiState.past30DaysSessions.filter {
                it.startTime >= System.currentTimeMillis() - 7L * 24L * 60L * 60L * 1000L
            }
        }

        var selectedSessionIds by remember(shareOptions.timeframe, timeframeSessions) {
            mutableStateOf(timeframeSessions.map { it.id }.toSet())
        }
        var selectedTaskTitles by remember(uiState.completedTaskTitles) {
            mutableStateOf(uiState.completedTaskTitles.toSet())
        }
        var selectedActivityNames by remember(uiState.activeActivityNames) {
            mutableStateOf(uiState.activeActivityNames.toSet())
        }

        val selectedSessions = timeframeSessions.filter { it.id in selectedSessionIds }
        val filteredTaskTitles = uiState.completedTaskTitles.filter { it in selectedTaskTitles }
        val filteredActivityNames = uiState.activeActivityNames.filter { it in selectedActivityNames }
        val heroTotal = when (shareOptions.timeframe) {
            ShareTimeframe.TODAY -> uiState.todayTotalMinutes
            ShareTimeframe.WEEK_7 -> uiState.past7DaysTotalMinutes
        }
        val heroDeep = when (shareOptions.timeframe) {
            ShareTimeframe.TODAY -> uiState.todayDeepMinutes
            ShareTimeframe.WEEK_7 -> uiState.past7DaysDeepMinutes
        }
        val heroShallow = (heroTotal - heroDeep).coerceAtLeast(0)

        val completedBlocksForTimeframe = when (shareOptions.timeframe) {
            ShareTimeframe.TODAY -> uiState.completedBlocksToday
            ShareTimeframe.WEEK_7 -> uiState.completedBlocks7d
        }

        val previewBitmap = remember(
            shareName,
            shareOptions,
            heroTotal,
            heroDeep,
            heroShallow,
            uiState.past7DaysTotalMinutes,
            uiState.past7DaysDeepMinutes,
            selectedSessions,
            backgroundPhoto,
            uiState.streakSummary,
            completedBlocksForTimeframe,
            filteredTaskTitles,
            filteredActivityNames
        ) {
            FocusShareCardGenerator.generateBitmap(
                context = context,
                userName = shareName,
                heroTotalMinutes = heroTotal,
                heroDeepMinutes = heroDeep,
                heroShallowMinutes = heroShallow,
                weekTotalMinutes = uiState.past7DaysTotalMinutes,
                weekDeepMinutes = uiState.past7DaysDeepMinutes,
                selectedSessions = selectedSessions,
                options = shareOptions,
                backgroundPhoto = backgroundPhoto,
                currentStreakDays = uiState.streakSummary.currentStreakDays,
                longestStreakDays = uiState.streakSummary.longestStreakDays,
                completedBlocksCount = completedBlocksForTimeframe,
                completedTaskTitles = filteredTaskTitles,
                activeActivityNames = filteredActivityNames
            )
        }

        val overlayPreviewBitmap = remember(
            shareName,
            shareOptions,
            heroTotal,
            heroDeep,
            heroShallow,
            uiState.past7DaysTotalMinutes,
            uiState.past7DaysDeepMinutes,
            selectedSessions,
            uiState.streakSummary,
            completedBlocksForTimeframe,
            filteredTaskTitles,
            filteredActivityNames
        ) {
            FocusShareCardGenerator.generateBitmap(
                context = context,
                userName = shareName,
                heroTotalMinutes = heroTotal,
                heroDeepMinutes = heroDeep,
                heroShallowMinutes = heroShallow,
                weekTotalMinutes = uiState.past7DaysTotalMinutes,
                weekDeepMinutes = uiState.past7DaysDeepMinutes,
                selectedSessions = selectedSessions,
                options = shareOptions,
                backgroundPhoto = null,
                currentStreakDays = uiState.streakSummary.currentStreakDays,
                longestStreakDays = uiState.streakSummary.longestStreakDays,
                completedBlocksCount = completedBlocksForTimeframe,
                completedTaskTitles = filteredTaskTitles,
                activeActivityNames = filteredActivityNames,
                transparentBackground = true
            )
        }

        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showSharePreview = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Top bar (Koorgers Studio header)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { showSharePreview = false },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Close")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Koorgers Studio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text("Cards & 30s Focus Reels", style = MaterialTheme.typography.labelSmall, color = Emerald500)
                            }
                            Button(
                                enabled = !isExportingVideo,
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                shape = RoundedCornerShape(12.dp),
                            onClick = {
                                if (shareName.isNotBlank() && shareName != uiState.userName) {
                                    viewModel.saveUserName(shareName.trim())
                                }
                                val summaryCaption = buildString {
                                    append("KoorVaal ${shareOptions.timeframe.label}: ${TimeUtils.formatMinutesToDuration(heroTotal)}")
                                    if (shareOptions.showStreaks) {
                                        append(" • ${uiState.streakSummary.currentStreakDays}d streak")
                                    }
                                    if (shareOptions.showTimeBlocks) {
                                        append(" • $completedBlocksForTimeframe block(s)")
                                    }
                                }
                                val videoUri = selectedVideoUri
                                if (videoUri != null) {
                                    isExportingVideo = true
                                    coroutineScope.launch {
                                        val trimmedFile = withContext(Dispatchers.IO) {
                                            VideoTrimmer.trimAndOverlayReport(
                                                context = context,
                                                sourceUri = videoUri,
                                                startMs = (trimStartSec * 1000L).toLong(),
                                                endMs = ((trimStartSec + trimLengthSec) * 1000L).toLong(),
                                                reportOverlay = overlayPreviewBitmap,
                                                muteOriginalAudio = muteOriginalAudio,
                                                externalAudioUri = externalAudioUri
                                            )
                                        }
                                        isExportingVideo = false
                                        showSharePreview = false
                                        if (trimmedFile != null) {
                                            FocusShareCardGenerator.shareVideoClip(context, trimmedFile, summaryCaption)
                                        } else {
                                            FocusShareCardGenerator.shareBitmap(context, previewBitmap, summaryCaption)
                                        }
                                    }
                                } else {
                                    showSharePreview = false
                                    FocusShareCardGenerator.shareBitmap(context, previewBitmap, summaryCaption)
                                }
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isExportingVideo) "Exporting…" else "Share")
                        }
                    }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Full-Screen WhatsApp-Style Video Trimmer + Scrollable Report Overlay
                        if (selectedVideoUri != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(460.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.Black)
                            ) {
                                androidx.compose.ui.viewinterop.AndroidView(
                                    factory = { ctx ->
                                        android.widget.VideoView(ctx).apply {
                                            setVideoURI(selectedVideoUri)
                                            setOnPreparedListener { mp ->
                                                mp.isLooping = true
                                                val volume = if (muteOriginalAudio || externalAudioUri != null) 0f else 1f
                                                mp.setVolume(volume, volume)
                                                seekTo((trimStartSec * 1000).toInt())
                                                start()
                                            }
                                        }
                                    },
                                    update = { vv ->
                                        val targetMs = (trimStartSec * 1000).toInt()
                                        if (!vv.isPlaying || kotlin.math.abs(vv.currentPosition - targetMs) > 2500) {
                                            vv.seekTo(targetMs)
                                            if (!vv.isPlaying) vv.start()
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                Image(
                                    bitmap = overlayPreviewBitmap.asImageBitmap(),
                                    contentDescription = "Focus Report Overlay",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                val allLogLines = buildList {
                                    if (shareOptions.showSections || shareOptions.showTimeBlocks) {
                                        selectedSessions.groupBy { it.subject }.forEach { (subj, list) ->
                                            add("⚡ $subj (${TimeUtils.formatMinutesToDuration(list.sumOf { it.durationMin })})")
                                        }
                                    }
                                    if (shareOptions.showTasks) {
                                        filteredTaskTitles.forEach { add("✓ $it") }
                                    }
                                    if (shareOptions.showActivities) {
                                        filteredActivityNames.forEach { add("★ $it") }
                                    }
                                }
                                if (allLogLines.size > 4) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Black.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .padding(10.dp)
                                            .height(110.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .verticalScroll(rememberScrollState())
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = "ALL LOGS (${allLogLines.size}) — Scroll",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = Emerald500
                                            )
                                            allLogLines.forEach { line ->
                                                Text(
                                                    text = line,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Image(
                                bitmap = previewBitmap.asImageBitmap(),
                                contentDescription = "Focus Report Preview",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                                    .clip(RoundedCornerShape(18.dp))
                            )
                        }

                    val chipColors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "Timeframe & Background",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ShareTimeframe.entries.forEach { tf ->
                            FilterChip(
                                selected = shareOptions.timeframe == tf,
                                onClick = { shareOptions = shareOptions.copy(timeframe = tf) },
                                label = { Text(tf.label) },
                                colors = chipColors
                            )
                        }
                        FilterChip(
                            selected = backgroundPhoto != null,
                            onClick = {
                                if (backgroundPhoto != null) {
                                    backgroundPhoto = null
                                } else {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(if (backgroundPhoto != null) "Clear Photo" else "Add Photo") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = selectedVideoUri != null,
                            onClick = {
                                if (selectedVideoUri != null) {
                                    selectedVideoUri = null
                                } else {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(if (selectedVideoUri != null) "Clear Video" else "Video (≤30s)") },
                            colors = chipColors
                        )
                    }

                    if (selectedVideoUri != null) {
                        val maxDur = videoDurationSec.coerceAtLeast(1f)
                        val cutEndSec = (trimStartSec + trimLengthSec).coerceIn(0f, maxDur)
                        val startMin = (trimStartSec.toInt() / 60)
                        val startRem = (trimStartSec.toInt() % 60)
                        val endMin = (cutEndSec.toInt() / 60)
                        val endRem = (cutEndSec.toInt() % 60)
                        var filmstrip by remember(selectedVideoUri) { mutableStateOf<List<Bitmap>>(emptyList()) }
                        androidx.compose.runtime.LaunchedEffect(selectedVideoUri) {
                            val vUri = selectedVideoUri
                            if (vUri != null) {
                                filmstrip = withContext(Dispatchers.IO) {
                                    VideoTrimmer.extractThumbnails(context, vUri, 8)
                                }
                            }
                        }

                        Text(
                            text = String.format(
                                java.util.Locale.getDefault(),
                                "Trim (30s max): %d:%02d – %d:%02d (%ds)",
                                startMin, startRem, endMin, endRem,
                                (cutEndSec - trimStartSec).toInt().coerceAtLeast(1)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black),
                            contentAlignment = Alignment.Center
                        ) {
                            if (filmstrip.isNotEmpty()) {
                                Row(modifier = Modifier.fillMaxSize()) {
                                    filmstrip.forEach { thumb ->
                                        Image(
                                            bitmap = thumb.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                            }
                            RangeSlider(
                                value = trimStartSec.coerceIn(0f, maxDur)..cutEndSec.coerceIn(0f, maxDur),
                                onValueChange = { range ->
                                    var s = range.start.coerceIn(0f, maxDur)
                                    var e = range.endInclusive.coerceIn(s + 1f, maxDur)
                                    if (e - s > 30f) {
                                        if (kotlin.math.abs(s - trimStartSec) > 0.1f) {
                                            e = (s + 30f).coerceAtMost(maxDur)
                                        } else {
                                            s = (e - 30f).coerceAtLeast(0f)
                                        }
                                    }
                                    trimStartSec = s
                                    trimLengthSec = (e - s).coerceIn(1f, 30f)
                                },
                                valueRange = 0f..maxDur,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
                            )
                        }
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = muteOriginalAudio,
                                onClick = { muteOriginalAudio = !muteOriginalAudio },
                                label = { Text(if (muteOriginalAudio) "Original Audio Muted" else "Mute Original Audio") },
                                colors = chipColors
                            )
                            FilterChip(
                                selected = externalAudioUri != null,
                                onClick = {
                                    if (externalAudioUri != null) {
                                        externalAudioUri = null
                                    } else {
                                        audioPickerLauncher.launch(arrayOf("audio/*"))
                                    }
                                },
                                label = { Text(if (externalAudioUri != null) "Clear External Audio" else "Add External Audio") },
                                colors = chipColors
                            )
                        }
                    }

                    Text(
                        text = "What to share",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = shareOptions.showName,
                            onClick = { shareOptions = shareOptions.copy(showName = !shareOptions.showName) },
                            label = { Text("Name") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showSections || shareOptions.showTimeBlocks,
                            onClick = {
                                val next = !(shareOptions.showSections || shareOptions.showTimeBlocks)
                                shareOptions = shareOptions.copy(showSections = next, showTimeBlocks = next)
                            },
                            label = { Text("Time Blocks & Sessions") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showStreaks,
                            onClick = { shareOptions = shareOptions.copy(showStreaks = !shareOptions.showStreaks) },
                            label = { Text("Streaks") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showTasks,
                            onClick = { shareOptions = shareOptions.copy(showTasks = !shareOptions.showTasks) },
                            label = { Text("Tasks") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showActivities,
                            onClick = { shareOptions = shareOptions.copy(showActivities = !shareOptions.showActivities) },
                            label = { Text("Activities") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showWeeklyTotal,
                            onClick = { shareOptions = shareOptions.copy(showWeeklyTotal = !shareOptions.showWeeklyTotal) },
                            label = { Text("7-Day") },
                            colors = chipColors
                        )
                        FilterChip(
                            selected = shareOptions.showRating,
                            onClick = { shareOptions = shareOptions.copy(showRating = !shareOptions.showRating) },
                            label = { Text("Rating") },
                            colors = chipColors
                        )
                    }

                    if ((shareOptions.showSections || shareOptions.showTimeBlocks) && timeframeSessions.isNotEmpty()) {
                        val groupedBySubject = timeframeSessions.groupBy { it.subject }
                        Text(
                            text = if (shareOptions.timeframe == ShareTimeframe.WEEK_7) {
                                "Select focus areas to highlight (grouped)"
                            } else {
                                "Select sessions & time blocks to highlight"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            groupedBySubject.entries.take(10).forEach { (subject, list) ->
                                val ids = list.map { it.id }.toSet()
                                val isIncluded = ids.any { it in selectedSessionIds }
                                val totalMin = list.sumOf { it.durationMin }
                                FilterChip(
                                    selected = isIncluded,
                                    onClick = {
                                        selectedSessionIds = if (isIncluded) {
                                            selectedSessionIds - ids
                                        } else {
                                            selectedSessionIds + ids
                                        }
                                    },
                                    label = {
                                        Text("$subject (${totalMin}m)", maxLines = 1)
                                    },
                                    colors = chipColors
                                )
                            }
                        }
                    }

                    if (shareOptions.showTasks && uiState.completedTaskTitles.isNotEmpty()) {
                        Text(
                            text = "Select completed tasks to share",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            uiState.completedTaskTitles.take(10).forEach { taskTitle ->
                                val isIncluded = taskTitle in selectedTaskTitles
                                FilterChip(
                                    selected = isIncluded,
                                    onClick = {
                                        selectedTaskTitles = if (isIncluded) selectedTaskTitles - taskTitle else selectedTaskTitles + taskTitle
                                    },
                                    label = { Text("✓ $taskTitle", maxLines = 1) },
                                    colors = chipColors
                                )
                            }
                        }
                    }

                    if (shareOptions.showActivities && uiState.activeActivityNames.isNotEmpty()) {
                        Text(
                            text = "Select activities to share",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            uiState.activeActivityNames.take(10).forEach { actName ->
                                val isIncluded = actName in selectedActivityNames
                                FilterChip(
                                    selected = isIncluded,
                                    onClick = {
                                        selectedActivityNames = if (isIncluded) selectedActivityNames - actName else selectedActivityNames + actName
                                    },
                                    label = { Text("★ $actName", maxLines = 1) },
                                    colors = chipColors
                                )
                            }
                        }
                    }

                    if (shareOptions.showName) {
                        OutlinedTextField(
                            value = shareName,
                            onValueChange = { shareName = it },
                            label = { Text("Your Name on Card") },
                            placeholder = { Text("e.g. Vijay") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
    }

    if (showWidgetsStudio) {
        WidgetsStudioDialog(
            uiState = uiState,
            onQuickTapActivity = viewModel::quickTapActivity,
            onNavigateToTimer = {
                showWidgetsStudio = false
                onNavigateToTimer()
            },
            onNavigateToSchedule = {
                showWidgetsStudio = false
                onNavigateToSchedule()
            },
            onDismiss = { showWidgetsStudio = false }
        )
    }

    if (showEditNameDialog) {
        var nameDraft by remember(uiState.userName) { mutableStateOf(uiState.userName) }
        var roleDraft by remember(uiState.userRole) { mutableStateOf(uiState.userRole) }
        var backupStatus by remember { mutableStateOf<String?>(null) }
        var encryptKoorVaalJson by remember { mutableStateOf(true) }
        var confirmDeleteKoorVaalJson by remember { mutableStateOf(false) }
        var koorVaalJsonStatus by remember {
            mutableStateOf(com.focusforge.app.data.repository.KoorVaalJsonStatus())
        }
        LaunchedEffect(Unit) {
            viewModel.refreshKoorVaalJsonStatus { koorVaalJsonStatus = it }
        }
        val exportLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                viewModel.exportBackup(uri) { res ->
                    backupStatus = res.fold(
                        onSuccess = { r -> "Exported ${r.blocksCount} blocks, ${r.tasksCount} tasks, ${r.activitiesCount} activities, ${r.sessionsCount} sessions." },
                        onFailure = { e -> "Export failed: ${e.message}" }
                    )
                }
            }
        }
        val importLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                viewModel.importBackup(uri) { res ->
                    backupStatus = res.fold(
                        onSuccess = { r -> "Restored ${r.blocksCount} blocks, ${r.tasksCount} tasks, ${r.activitiesCount} activities, ${r.sessionsCount} sessions." },
                        onFailure = { e -> "Restore failed: ${e.message}" }
                    )
                }
            }
        }
        var autoBackupEnabled by remember { mutableStateOf(viewModel.isAutoBackupEnabled()) }
        var backupHour by remember { mutableIntStateOf(viewModel.getAutoBackupHour()) }
        var backupMinute by remember { mutableIntStateOf(viewModel.getAutoBackupMinute()) }
        var lastAutoBackupMillis by remember { mutableStateOf(viewModel.lastAutoBackupTimeMillis()) }
        val lastAutoBackupLabel = remember(lastAutoBackupMillis) {
            if (lastAutoBackupMillis <= 0L) "Pending first daily run"
            else java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(lastAutoBackupMillis))
        }
        val backupTimeLabel = remember(backupHour, backupMinute) {
            val h12 = when {
                backupHour == 0 -> 12
                backupHour > 12 -> backupHour - 12
                else -> backupHour
            }
            val amPm = if (backupHour < 12) "AM" else "PM"
            "%d:%02d %s".format(h12, backupMinute, amPm)
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showEditNameDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.2.dp, Emerald500.copy(alpha = 0.45f)),
                shadowElevation = 12.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val avatarLetter = nameDraft.trim().firstOrNull()?.uppercase() ?: "K"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Emerald500, Emerald600)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = avatarLetter,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Profile & Vault Backup",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${uiState.userRole} • Level ${com.focusforge.app.util.FocusMilestoneBadges.currentStreakLevel(uiState.streakSummary.currentStreakDays)} • ${uiState.streakSummary.currentStreakDays}d Streak",
                                style = MaterialTheme.typography.labelSmall,
                                color = Emerald500,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text("Display Name") },
                        placeholder = { Text("Enter your name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = roleDraft,
                        onValueChange = { roleDraft = it },
                        label = { Text("What You Do / Focus Role") },
                        placeholder = { Text("e.g., Student, Deep Builder, Creator") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Daily Auto-Backup + Specific Time Selection
                    ForgeCard(
                        borderColor = if (autoBackupEnabled) Emerald500.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Daily Auto-Backup",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = if (autoBackupEnabled) Emerald500.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = if (autoBackupEnabled) "AES-256 ON" else "OFF",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (autoBackupEnabled) Emerald500 else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Last: $lastAutoBackupLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = autoBackupEnabled,
                                    onCheckedChange = { enabled ->
                                        autoBackupEnabled = enabled
                                        viewModel.setAutoBackupEnabled(enabled)
                                        if (enabled) {
                                            lastAutoBackupMillis = System.currentTimeMillis()
                                        }
                                    }
                                )
                            }

                            if (autoBackupEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Scheduled Backup Time",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        onClick = {
                                            android.app.TimePickerDialog(
                                                context,
                                                { _, h, m ->
                                                    backupHour = h
                                                    backupMinute = m
                                                    viewModel.setAutoBackupTime(h, m)
                                                },
                                                backupHour,
                                                backupMinute,
                                                android.text.format.DateFormat.is24HourFormat(context)
                                            ).show()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Emerald500.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = "🕒 $backupTimeLabel (Change)",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Emerald500,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // koorvaal.json Smart Export / Encrypt / Overwrite / Delete Card
                    ForgeCard(
                        borderColor = Emerald500.copy(alpha = 0.4f),
                        containerColor = Emerald500.copy(alpha = 0.06f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "koorvaal.json Vault",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = if (koorVaalJsonStatus.exists) {
                                            val kb = (koorVaalJsonStatus.sizeBytes / 1024.0).let { "%.1f KB".format(it) }
                                            val mode = if (koorVaalJsonStatus.isEncrypted) "AES-256 Encrypted" else "Plain JSON"
                                            "Found ($kb • $mode) — updates in place"
                                        } else {
                                            "Not created yet in Downloads/KoorVaal"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Encrypt koorvaal.json (AES-256)",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Switch(
                                    checked = encryptKoorVaalJson,
                                    onCheckedChange = { encryptKoorVaalJson = it }
                                )
                            }

                            Button(
                                onClick = {
                                    viewModel.exportToKoorVaalJson(encryptKoorVaalJson) { res ->
                                        backupStatus = res.fold(
                                            onSuccess = { (path, r) ->
                                                viewModel.refreshKoorVaalJsonStatus { koorVaalJsonStatus = it }
                                                val tag = if (encryptKoorVaalJson) "Encrypted" else "Plain"
                                                "$tag koorvaal.json updated at $path (${r.blocksCount} blocks, ${r.tasksCount} tasks, ${r.sessionsCount} sessions)"
                                            },
                                            onFailure = { e -> "koorvaal.json export failed: ${e.message}" }
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(46.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                            ) {
                                Text(
                                    text = if (koorVaalJsonStatus.exists) {
                                        if (encryptKoorVaalJson) "Update Encrypted koorvaal.json" else "Update koorvaal.json"
                                    } else {
                                        if (encryptKoorVaalJson) "Export Encrypted koorvaal.json" else "Export koorvaal.json"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (koorVaalJsonStatus.exists) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.importFromKoorVaalJson { res ->
                                                backupStatus = res.fold(
                                                    onSuccess = { r -> "Restored from koorvaal.json (${r.blocksCount} blocks, ${r.tasksCount} tasks, ${r.sessionsCount} sessions)" },
                                                    onFailure = { e -> "Restore failed: ${e.message}" }
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(42.dp),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Restore", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { confirmDeleteKoorVaalJson = true },
                                        modifier = Modifier.weight(1f).height(42.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                                    ) {
                                        Text("Delete File", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (confirmDeleteKoorVaalJson) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Delete Downloads/KoorVaal/koorvaal.json permanently?",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { confirmDeleteKoorVaalJson = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            confirmDeleteKoorVaalJson = false
                                            viewModel.deleteKoorVaalJson { res ->
                                                viewModel.refreshKoorVaalJsonStatus { koorVaalJsonStatus = it }
                                                backupStatus = res.fold(
                                                    onSuccess = { deleted -> if (deleted) "Deleted koorvaal.json" else "koorvaal.json already removed" },
                                                    onFailure = { e -> "Delete failed: ${e.message}" }
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Delete", color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.exportEncryptedBackupToDownloads { res ->
                                backupStatus = res.fold(
                                    onSuccess = { (path, r) ->
                                        lastAutoBackupMillis = System.currentTimeMillis()
                                        "Encrypted backup saved to $path (${r.blocksCount} blocks, ${r.tasksCount} tasks, ${r.sessionsCount} sessions)"
                                    },
                                    onFailure = { e -> "Save failed: ${e.message}" }
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        Text("Save Timestamped .kvbak", fontWeight = FontWeight.Bold)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("koorvaal.json") },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save As (SAF)")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("*/*")) },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Import Any File")
                        }
                    }

                    backupStatus?.let { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Emerald500.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditNameDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.4f).height(48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                viewModel.saveUserName(nameDraft.trim())
                                if (roleDraft.isNotBlank()) viewModel.saveUserRole(roleDraft.trim())
                                showEditNameDialog = false
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.6f).height(48.dp)
                        ) {
                            Text("Save Profile", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsStudioDialog(
    uiState: HomeUiState,
    onQuickTapActivity: (Long, Boolean) -> Unit,
    onNavigateToTimer: () -> Unit,
    onNavigateToSchedule: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    fun requestPin(providerClass: Class<*>, label: String) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val mgr = android.appwidget.AppWidgetManager.getInstance(context)
            val component = android.content.ComponentName(context, providerClass)
            if (mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(component, null, null)
                pinFeedback = "Pin prompt sent for $label"
            } else {
                pinFeedback = "Long-press your home screen → Widgets → KoorVaal to add $label"
            }
        } else {
            pinFeedback = "Long-press your home screen → Widgets → KoorVaal to add $label"
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(28.dp),
            color = Color(0xFF071A14),
            border = BorderStroke(1.3.dp, Emerald500.copy(alpha = 0.55f)),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Glassmorphic Widgets",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Frosted emerald glass • 1-tap activity counts",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6EE7B7)
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                    }
                }

                // Live Preview 1: Focus & Streak Glass Widget
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0x3310B981),
                    border = BorderStroke(1.2.dp, Color(0x9934D399)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "KoorVaal Focus & Streak",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0x4D10B981),
                                border = BorderStroke(1.dp, Color(0x806EE7B7))
                            ) {
                                Text(
                                    text = "LVL ${com.focusforge.app.util.FocusMilestoneBadges.currentStreakLevel(uiState.streakSummary.currentStreakDays)} • ${uiState.streakSummary.currentStreakDays}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF34D399),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = "${TimeUtils.formatMinutesToDuration(uiState.todayDeepMinutes)} Deep  •  ${uiState.completedTaskTitles.size} done",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = onNavigateToTimer,
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x4D10B981),
                                border = BorderStroke(1.dp, Color(0x996EE7B7)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "▶ 25m Focus",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF34D399),
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            Surface(
                                onClick = onNavigateToSchedule,
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x3310B981),
                                border = BorderStroke(1.dp, Color(0x806EE7B7)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "+ Time Block",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFECFDF5),
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                requestPin(
                                    com.focusforge.app.widget.KoorVaalShowcaseWidgetProvider::class.java,
                                    "Focus & Streak"
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0x806EE7B7))
                        ) {
                            Text("Pin Focus & Streak Widget", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Live Preview 2: Simple Tap Activity Counts Studio
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0x2610B981),
                    border = BorderStroke(1.2.dp, Color(0x8034D399)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Simple Tap Activity Counts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        if (uiState.quickTapActivities.isEmpty()) {
                            Text(
                                text = "Create an Activity in Schedule → Activities to count it with one tap here and on your home screen widget.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFA7F3D0)
                            )
                        } else {
                            uiState.quickTapActivities.forEach { act ->
                                val isMin = act.goalType.startsWith("MINUTES_")
                                val countText = if (isMin) {
                                    if ((act.goalValue ?: 0) > 0) "${act.todayCountOrMinutes} / ${act.goalValue} min" else "${act.todayCountOrMinutes} min"
                                } else {
                                    if ((act.goalValue ?: 0) > 0) "${act.todayCountOrMinutes} / ${act.goalValue} today" else "${act.todayCountOrMinutes} today"
                                }
                                Surface(
                                    onClick = { onQuickTapActivity(act.id, isMin) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0x3D10B981),
                                    border = BorderStroke(1.dp, Color(0x806EE7B7)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = act.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = countText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFA7F3D0)
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = Emerald500
                                        ) {
                                            Text(
                                                text = if (isMin) "+15m" else "+1",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                requestPin(
                                    com.focusforge.app.widget.KoorVaalQuickLogWidgetProvider::class.java,
                                    "Quick Studio"
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0x806EE7B7))
                        ) {
                            Text("Pin Quick Studio Widget", color = Color(0xFFA7F3D0), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                pinFeedback?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF6EE7B7)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDotText(text: String, dotColor: Color, textColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = textColor)
    }
}

@Composable
private fun SevenDayFocusChartCard(
    days: List<DailyFocusStat>,
    weekTotalMinutes: Int,
    weekDeepMinutes: Int
) {
    if (days.isEmpty()) return
    var selectedIdx by remember(days.size) { mutableIntStateOf(days.lastIndex) }
    val selectedDay = days.getOrElse(selectedIdx) { days.last() }
    val maxMinutes = (days.maxOfOrNull { it.deepMinutes + it.shallowMinutes } ?: 0).coerceAtLeast(30)

    ForgeCard(
        borderColor = Emerald500.copy(alpha = 0.28f),
        cornerRadius = 22.dp
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    Text(
                        text = "7-DAY DEEP FOCUS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Deep work hours • tap a bar",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = TimeUtils.formatMinutesToDuration(weekDeepMinutes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Emerald500
                        )
                        Text(
                            text = "deep work",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { idx, day ->
                    val isSelected = idx == selectedIdx
                    val deepRatio = day.deepMinutes.toFloat() / maxMinutes.toFloat()
                    val shallowRatio = day.shallowMinutes.toFloat() / maxMinutes.toFloat()
                    val animatedDeepHeight by animateDpAsState(
                        targetValue = if (day.deepMinutes > 0) (76f * deepRatio).dp.coerceAtLeast(6.dp) else 0.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "deepBar"
                    )
                    val animatedShallowHeight by animateDpAsState(
                        targetValue = if (day.shallowMinutes > 0) (76f * shallowRatio).dp.coerceAtLeast(4.dp) else 0.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "shallowBar"
                    )
                    val highlightBg by animateColorAsState(
                        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent,
                        label = "barHighlight"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(highlightBg)
                            .clickable { selectedIdx = idx }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(78.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (day.shallowMinutes > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(animatedShallowHeight)
                                            .background(Amber500)
                                    )
                                }
                                if (day.deepMinutes > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(animatedDeepHeight)
                                            .background(Emerald500)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = day.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = "${selectedDay.shortLabel} • ${selectedDay.dateLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${TimeUtils.formatMinutesToDuration(selectedDay.deepMinutes)} deep focus",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Emerald500.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = TimeUtils.formatMinutesToDuration(selectedDay.deepMinutes),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Emerald500,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaySessionItem(session: Session) {
    ForgeCard(cornerRadius = 16.dp, elevation = 1.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val isDeep = session.type == SessionType.DEEP
                    val isBreak = session.subject.contains("Break", ignoreCase = true)
                    val badgeColor = when {
                        isBreak -> Color(0xFF0EA5E9)
                        isDeep -> Emerald600
                        else -> Color(0xFFD97706)
                    }
                    Surface(
                        color = badgeColor.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = if (isDeep) Icons.Default.Bolt else Icons.Default.Coffee,
                                contentDescription = if (isDeep) "Deep Work" else "Shallow Work",
                                tint = badgeColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = when {
                                    isBreak -> "BREAK"
                                    isDeep -> "DEEP WORK"
                                    else -> "SHALLOW WORK"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = TimeUtils.formatEpochToTimeOnly(session.startTime),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = session.subject,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (session.topic.isNotBlank()) {
                    Text(
                        text = session.topic,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${session.durationMin}m",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Amber500,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${session.focusRating}/5",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveScheduleBlockCard(
    activeBlock: ResolvedBlock?,
    nextBlock: ResolvedBlock?,
    onClick: () -> Unit
) {
    val accent = activeBlock?.blockType?.colorToken
        ?: nextBlock?.blockType?.colorToken
        ?: MaterialTheme.colorScheme.primary

    ForgeCard(
        onClick = onClick,
        borderColor = accent.copy(alpha = 0.4f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (activeBlock != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${activeBlock.displayEmoji} NOW: ${activeBlock.displayCategoryName}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = "${CalendarViewModel.formatMinutes(activeBlock.block.startMinuteOfDay)} – ${CalendarViewModel.formatMinutes(activeBlock.block.endMinuteOfDay)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = activeBlock.block.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (activeBlock.block.purpose.isNotBlank()) {
                    Text(
                        text = activeBlock.block.purpose,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (activeBlock.taskList.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tasks: ${activeBlock.taskList.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (nextBlock != null) {
                if (activeBlock != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Text(
                    text = "⏭ NEXT: ${nextBlock.displayEmoji} ${nextBlock.block.name} at ${CalendarViewModel.formatMinutes(nextBlock.block.startMinuteOfDay)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StreakShowcaseCard(
    currentStreakDays: Int,
    longestStreakDays: Int,
    totalCompletedBlocks: Int,
    onShareStreak: () -> Unit
) {
    val isActive = currentStreakDays > 0
    val milestone = remember(currentStreakDays) {
        com.focusforge.app.util.StreakMilestoneHelper.resolve(currentStreakDays)
    }
    val accent = if (isActive) milestone.accentColor else MaterialTheme.colorScheme.outline
    ForgeCard(
        onClick = onShareStreak,
        containerColor = if (isActive) milestone.accentColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface,
        borderColor = accent.copy(alpha = if (isActive) 0.55f else 0.35f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                    days = currentStreakDays,
                    size = 50.dp
                )
                Column {
                    Text(
                        text = if (isActive) "$currentStreakDays-Day ${milestone.tierTitle}" else "Ignite Your Streak",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Best: ${longestStreakDays}d • $totalCompletedBlocks Deep block(s)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = onShareStreak,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share")
            }
        }
    }
}

@Composable
private fun StreakAndFocusBadgesDialog(
    currentStreakDays: Int,
    longestStreakDays: Int,
    totalFocusHours: Double,
    onDismiss: () -> Unit
) {
    val currentLevel = com.focusforge.app.util.FocusMilestoneBadges.currentStreakLevel(currentStreakDays)
    val nextLevel = com.focusforge.app.util.FocusMilestoneBadges.streakLevels.firstOrNull { currentStreakDays < it.requiredDays }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, Emerald500.copy(alpha = 0.45f)),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    com.focusforge.app.ui.components.GlowingGreenFlameBadge(days = currentStreakDays, size = 46.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Streak & Focus Vault",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Level $currentLevel of 10 • ${currentStreakDays}d active • Best ${longestStreakDays}d",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Emerald500
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Emerald500.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, Emerald500.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "How Streak Levels Work",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Emerald500
                            )
                            Text(
                                text = androidx.compose.ui.text.buildAnnotatedString {
                                    append("• Earn 1 day only with ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                    append("15m+ Deep Focus Time Block")
                                    pop()
                                    append(" or ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = Emerald500))
                                    append("15m+ logged Activity")
                                    pop()
                                    append(".\n• Breaking the pattern ")
                                    pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error))
                                    append("RESETS ACTIVE STREAK TO DAY 0")
                                    pop()
                                    append(" (Best Streak & Hour Badges stay forever).")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "10 Streak Levels (All Badges Revealed)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    com.focusforge.app.util.FocusMilestoneBadges.streakLevels.forEach { tier ->
                        val unlocked = currentStreakDays >= tier.requiredDays
                        val isNext = nextLevel?.level == tier.level
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (unlocked) tier.accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (unlocked) tier.accentColor.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                com.focusforge.app.ui.components.GlowingGreenFlameBadge(
                                    days = tier.requiredDays,
                                    size = 34.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tier.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (unlocked) tier.accentColor else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (unlocked) {
                                            tier.rewardNote
                                        } else if (isNext) {
                                            "${tier.rewardNote} • ${tier.requiredDays - currentStreakDays}d to unlock"
                                        } else {
                                            "${tier.rewardNote} • Unlocks at ${tier.requiredDays}d"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (unlocked) tier.accentColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = if (unlocked) "UNLOCKED" else "${tier.requiredDays}d",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (unlocked) tier.accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    val hoursFormatted = String.format(java.util.Locale.US, "%.1f", totalFocusHours)
                    Text(
                        text = "Real Focus Hour Badges ($hoursFormatted h logged)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    com.focusforge.app.util.FocusMilestoneBadges.focusHourBadges.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { badge ->
                                val earned = totalFocusHours >= badge.hoursRequired
                                val progress = (totalFocusHours / badge.hoursRequired.toDouble()).toFloat().coerceIn(0f, 1f)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (earned) badge.accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, if (earned) badge.accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        com.focusforge.app.ui.components.FocusHourBadgeEmblem(
                                            hoursRequired = badge.hoursRequired,
                                            earned = earned,
                                            accentColor = badge.accentColor,
                                            size = 44.dp
                                        )
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (earned) badge.accentColor else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = if (earned) "EARNED" else "${badge.hoursRequired}h goal",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (earned) badge.accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(progress)
                                                    .height(5.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(badge.accentColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("Keep Grinding", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
