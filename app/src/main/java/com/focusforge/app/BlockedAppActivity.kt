package com.focusforge.app

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.focusforge.app.data.model.BlockingProfile
import com.focusforge.app.data.repository.BlockedAppRepository
import com.focusforge.app.data.repository.PolicyStore
import com.focusforge.app.service.AppBlockerService
import com.focusforge.app.service.TimerService
import com.focusforge.app.service.TimerStatus
import com.focusforge.app.ui.theme.FocusForgeTheme
import com.focusforge.app.util.TimeUtils
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Full-screen interceptor displayed when a user opens a blocked distraction app.
 * Redirects the user back to work or launcher. Never locks the user out permanently:
 * includes a 3-second hold-to-confirm emergency bypass.
 */
@AndroidEntryPoint
class BlockedAppActivity : ComponentActivity() {

    @Inject
    lateinit var blockedAppRepository: BlockedAppRepository

    @Inject
    lateinit var policyStore: PolicyStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val isPrivateRule = intent.getBooleanExtra(EXTRA_IS_PRIVATE_RULE, false)
        val isSiteBlocked = intent.getBooleanExtra(EXTRA_IS_SITE_BLOCKED, false)
        val blockedDomain = intent.getStringExtra(EXTRA_BLOCKED_DOMAIN) ?: ""
        if (isPrivateRule) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }

        val blockedPackage = if (isPrivateRule || isSiteBlocked) "" else (intent.getStringExtra(EXTRA_BLOCKED_PACKAGE) ?: "")

        // Handle back button press: always send user to home launcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                sendUserHome()
            }
        })

        setContent {
            val policy by policyStore.policySnapshot.collectAsState()
            FocusForgeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BlockedAppContent(
                        packageName = blockedPackage,
                        isPrivateRule = isPrivateRule,
                        isSiteBlocked = isSiteBlocked,
                        blockedDomain = blockedDomain,
                        activeProfile = policy.activeProfile,
                        onGoHome = { sendUserHome() },
                        onEmergencyBypass = {
                            lifecycleScopeLaunchBypass()
                        }
                    )
                }
            }
        }
    }

    private fun lifecycleScopeLaunchBypass() {
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
        scope.launch {
            blockedAppRepository.logBypass(durationSeconds = 60, reason = "Quick override from interceptor")
        }
        AppBlockerService.triggerBypass(this, 60)
        finish()
    }

    private fun sendUserHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_IS_PRIVATE_RULE = "extra_is_private_rule"
        const val EXTRA_IS_SITE_BLOCKED = "extra_is_site_blocked"
        const val EXTRA_BLOCKED_DOMAIN = "extra_blocked_domain"
        const val EXTRA_REASON = "extra_reason"
    }
}

@Composable
fun BlockedAppContent(
    packageName: String,
    isPrivateRule: Boolean = false,
    isSiteBlocked: Boolean = false,
    blockedDomain: String = "",
    activeProfile: BlockingProfile = BlockingProfile.STRICT,
    onGoHome: () -> Unit,
    onEmergencyBypass: () -> Unit
) {
    val context = LocalContext.current
    val timerState by TimerService.timerState.collectAsState()

    // Resolve app details ONLY when not a private rule or blocked site
    var appName by remember { mutableStateOf(if (isPrivateRule || isSiteBlocked) "" else packageName) }
    var appIconDrawable by remember { mutableStateOf<Drawable?>(null) }

    LaunchedEffect(packageName, isPrivateRule, isSiteBlocked) {
        if (!isPrivateRule && !isSiteBlocked && packageName.isNotBlank()) {
            try {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                appName = pm.getApplicationLabel(appInfo).toString()
                appIconDrawable = pm.getApplicationIcon(appInfo)
            } catch (_: Exception) {
                appName = packageName
            }
        }
    }

    var showBypassDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Shield status pill
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        ) {
            Text(
                text = "SHIELD ${activeProfile.name} • FOCUS PROTECTED",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        // App icon with lock badge
        Box(
            modifier = Modifier.size(100.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            if (appIconDrawable != null) {
                val bitmap = remember(appIconDrawable) {
                    appIconDrawable!!.toBitmap(200, 200).asImageBitmap()
                }
                Image(
                    bitmap = bitmap,
                    contentDescription = appName,
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onError
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Time to Focus",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(8.dp))

        val activeWork = if (timerState.status == TimerStatus.RUNNING || timerState.status == TimerStatus.PAUSED) {
            timerState.subject
        } else {
            ""
        }
        val subtitleText = com.focusforge.app.util.ReminderMessageFormatter.formatAppBlockHook(
            context = context,
            activeWork = activeWork,
            blockedTarget = when {
                isSiteBlocked -> "this site"
                isPrivateRule -> "this app"
                else -> appName
            }
        )

        Text(
            text = com.focusforge.app.util.ReminderMessageFormatter.styleWithUserName(
                context = context,
                message = subtitleText,
                highlightColor = MaterialTheme.colorScheme.primary
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        if (isSiteBlocked && blockedDomain.isNotBlank()) {
            var domainRevealed by remember { mutableStateOf(false) }
            val authLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) { res ->
                if (res.resultCode == Activity.RESULT_OK) {
                    domainRevealed = true
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (domainRevealed) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Blocked site: $blockedDomain",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            } else {
                TextButton(
                    onClick = {
                        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                        @Suppress("DEPRECATION")
                        val confirmIntent = km?.createConfirmDeviceCredentialIntent(
                            "Verify Identity",
                            "Authenticate to view which site triggered this block"
                        )
                        if (confirmIntent != null) {
                            authLauncher.launch(confirmIntent)
                        } else {
                            domainRevealed = true
                        }
                    }
                ) {
                    Text("Verify to see blocked site")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Active Session Status Card if timer is active
        if (timerState.status == TimerStatus.RUNNING || timerState.status == TimerStatus.PAUSED) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.HourglassTop,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = timerState.subject,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (timerState.topic.isNotBlank()) {
                            Text(
                                text = timerState.topic,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Text(
                            text = "${TimeUtils.formatSecondsToTime(timerState.remainingSeconds)} remaining",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Take a breath. What was your original intention?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Divert to Active Task / KoorVaal Focus Action
        Button(
            onClick = {
                val focusIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
                context.startActivity(focusIntent)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = if (activeWork.isNotBlank()) "Focus on $activeWork →" else "Open KoorVaal & Focus →",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        TextButton(onClick = onGoHome) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Return to Home Screen")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Emergency Bypass trigger
        TextButton(
            onClick = { showBypassDialog = true }
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Emergency 60-second unlock",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    if (showBypassDialog) {
        HoldToConfirmBypassDialog(
            onDismiss = { showBypassDialog = false },
            onConfirmBypass = {
                showBypassDialog = false
                onEmergencyBypass()
            }
        )
    }
}

/**
 * Hold-to-confirm dialog requiring 3 seconds of continuous pressing to bypass.
 * Ensures emergency access is always available while preventing mindless impulse clicking.
 */
@Composable
fun HoldToConfirmBypassDialog(
    onDismiss: () -> Unit,
    onConfirmBypass: () -> Unit
) {
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }
    val animatedProgress by animateFloatAsState(
        targetValue = holdProgress,
        label = "holdProgress"
    )

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val totalSteps = 30
            for (i in 1..totalSteps) {
                delay(100L) // 30 * 100ms = 3000ms (3s)
                if (!isHolding) {
                    holdProgress = 0f
                    break
                }
                holdProgress = i.toFloat() / totalSteps.toFloat()
            }
            if (isHolding && holdProgress >= 1f) {
                onConfirmBypass()
            }
        } else {
            holdProgress = 0f
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.error
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Emergency Bypass",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "This will temporarily unblock all apps for 60 seconds. The unlock is logged in your history.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Hold Button
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .background(
                            if (isHolding) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    isHolding = true
                                    tryAwaitRelease()
                                    isHolding = false
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(120.dp),
                        color = MaterialTheme.colorScheme.error,
                        strokeWidth = 6.dp,
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isHolding) "HOLD..." else "PRESS & HOLD",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "3 SEC",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}
