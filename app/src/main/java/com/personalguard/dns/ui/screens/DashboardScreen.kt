package com.personalguard.dns.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalguard.dns.BuildConfig
import com.personalguard.dns.data.GuardLogEntry
import com.personalguard.dns.data.LogEventType
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.engine.PinUnlockResult
import com.personalguard.dns.engine.ShieldHealthStatus
import com.personalguard.dns.security.PinHasher
import com.personalguard.dns.shizuku.ShizukuStatus
import com.personalguard.dns.system.HibernationStatus
import com.personalguard.dns.ui.MainUiState
import com.personalguard.dns.ui.UpdateUiState
import com.personalguard.dns.ui.theme.GuardColors
import com.personalguard.dns.update.ReleaseInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    state: MainUiState,
    onReactivateShield: () -> Unit,
    onGrantViaShizuku: () -> Unit,
    onStartPause: (Int) -> Unit,
    onResumeNow: () -> Unit,
    onDisableWithPin: (String) -> PinUnlockResult,
    onRequestNotifications: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onDisableHibernation: () -> Unit,
    onOpenOemSettings: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: (ReleaseInfo) -> Unit,
    onInstallApk: (File) -> Unit,
    onDismissBanner: () -> Unit
) {
    var showPauseSheet by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showPinUnlockDialog by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val isPaused = state.health.status == ShieldHealthStatus.PAUSED
    val isDown = state.health.isDown
    val accentColor = when {
        isDown -> GuardColors.AlertCrimson
        isPaused -> GuardColors.PauseAmber
        else -> GuardColors.ShieldEmerald
    }

    val hasUpdateBadge = state.updateUiState is UpdateUiState.Available ||
        state.updateUiState is UpdateUiState.ReadyToInstall

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = 0.14f),
                        GuardColors.BgObsidian,
                        GuardColors.BgObsidian
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "PersonalGuard",
                        style = MaterialTheme.typography.titleLarge,
                        color = GuardColors.TextPrimary
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} • ${if (state.hasUnlockPin) "PIN-Protected Lock" else "Permanent Lock Active"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextSecondary
                    )
                }
            }

            Box {
                IconButton(
                    onClick = {
                        showUpdateSheet = true
                        if (state.updateUiState is UpdateUiState.Idle) {
                            onCheckUpdates()
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = "Updates",
                        tint = if (hasUpdateBadge) GuardColors.AccentCyan else GuardColors.TextSecondary
                    )
                }
                if (hasUpdateBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(GuardColors.AccentCyan)
                    )
                }
            }
        }

        // Update Available Banner
        if (state.updateUiState is UpdateUiState.Available) {
            val rel = state.updateUiState.release
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GuardColors.AccentCyan.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, GuardColors.AccentCyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { showUpdateSheet = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Update ${rel.tagName} Available",
                            style = MaterialTheme.typography.titleMedium,
                            color = GuardColors.AccentCyan
                        )
                        Text(
                            text = "Tap to download & install incrementally",
                            style = MaterialTheme.typography.bodySmall,
                            color = GuardColors.TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = GuardColors.AccentCyan
                    )
                }
            }
        }

        state.actionBannerMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GuardColors.SurfaceElevated,
                border = BorderStroke(1.dp, GuardColors.BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onDismissBanner,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("OK", color = GuardColors.AccentCyan, fontSize = 12.sp)
                    }
                }
            }
        }

        // Hero Shield Card
        ShieldHeroCard(
            state = state,
            accentColor = accentColor,
            onReactivate = onReactivateShield,
            onGrantViaShizuku = onGrantViaShizuku,
            onOpenPause = { showPauseSheet = true },
            onResumeNow = onResumeNow,
            onCopyAdb = {
                clipboard.setText(AnnotatedString(PrivateDnsController.ADB_GRANT_COMMAND))
            }
        )

        // Metrics Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricTile(
                title = "Tamper Blocked",
                value = state.tamperBlockedCount.toString(),
                accent = if (state.tamperBlockedCount > 0) GuardColors.PauseAmber else GuardColors.ShieldEmerald,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                title = "Verified Checks",
                value = state.totalChecksCount.toString(),
                accent = GuardColors.AccentCyan,
                modifier = Modifier.weight(1f)
            )
        }

        // Locked Policy & Live Diagnostics Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GuardColors.SurfaceCard,
            border = BorderStroke(1.dp, GuardColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = GuardColors.ShieldEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Locked Policy & System Health",
                            style = MaterialTheme.typography.titleMedium,
                            color = GuardColors.TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = GuardColors.SurfaceElevated
                    ) {
                        Text(
                            text = if (state.ultraStrictAlarmClock) {
                                "Every ${state.intervalSeconds}s • AlarmClock"
                            } else {
                                "Every ${state.intervalSeconds}s"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = GuardColors.AccentCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                DiagnosticLine(
                    label = "Locked Hostname",
                    value = state.lockedHostname,
                    mono = true,
                    ok = true
                )
                DiagnosticLine(
                    label = "Android Private DNS",
                    value = if (state.currentSystemDns.specifier.isNotBlank() &&
                        state.currentSystemDns.mode == "hostname"
                    ) {
                        state.currentSystemDns.specifier
                    } else {
                        state.currentSystemDns.displayMode
                    },
                    mono = state.currentSystemDns.mode == "hostname",
                    ok = state.currentSystemDns.matchesLocked(state.lockedHostname) || isPaused
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthPill(
                        label = "ADB Grant",
                        ok = state.hasWriteSecureSettings,
                        modifier = Modifier.weight(1f),
                        onClick = if (!state.hasWriteSecureSettings) {
                            { clipboard.setText(AnnotatedString(PrivateDnsController.ADB_GRANT_COMMAND)) }
                        } else null
                    )
                    HealthPill(
                        label = "Exact Alarm",
                        ok = state.canScheduleExactAlarms,
                        modifier = Modifier.weight(1f),
                        onClick = if (!state.canScheduleExactAlarms) onRequestExactAlarms else null
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthPill(
                        label = "Battery Free",
                        ok = state.isIgnoringBatteryOptimizations,
                        modifier = Modifier.weight(1f),
                        onClick = if (!state.isIgnoringBatteryOptimizations) onRequestBatteryUnrestricted else null
                    )
                    HealthPill(
                        label = "Alerts On",
                        ok = state.canPostNotifications,
                        modifier = Modifier.weight(1f),
                        onClick = if (!state.canPostNotifications) onRequestNotifications else null
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HealthPill(
                        label = "No Hibernate",
                        ok = state.hibernationStatus == HibernationStatus.DISABLED_OR_EXEMPT,
                        modifier = Modifier.weight(1f),
                        onClick = if (state.hibernationStatus != HibernationStatus.DISABLED_OR_EXEMPT) {
                            onDisableHibernation
                        } else null
                    )
                    OutlinedButton(
                        onClick = onOpenOemSettings,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        border = BorderStroke(1.dp, GuardColors.BorderSubtle)
                    ) {
                        Text(
                            text = state.oemGuidance.buttonLabel,
                            fontSize = 11.sp,
                            color = GuardColors.AccentCyan,
                            maxLines = 1
                        )
                    }
                }

                if (state.hasUnlockPin) {
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = { showPinUnlockDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GuardColors.AlertCrimson.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = GuardColors.AlertCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Disable Shield with Numeric Password",
                            color = GuardColors.AlertCrimson,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // Activity Log Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GuardColors.SurfaceCard,
            border = BorderStroke(1.dp, GuardColors.BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = GuardColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Protection Log",
                        style = MaterialTheme.typography.titleMedium,
                        color = GuardColors.TextPrimary
                    )
                }

                if (state.logs.isEmpty()) {
                    Text(
                        text = "No events logged yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextMuted
                    )
                } else {
                    state.logs.take(15).forEach { entry ->
                        LogRow(entry)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    // Temporary Pause Bottom Sheet (1-10 minutes)
    if (showPauseSheet) {
        PauseBottomSheet(
            onDismiss = { showPauseSheet = false },
            onStartPause = { minutes ->
                showPauseSheet = false
                onStartPause(minutes)
            }
        )
    }

    // In-App Updater Sheet
    if (showUpdateSheet) {
        UpdateBottomSheet(
            updateUiState = state.updateUiState,
            onDismiss = { showUpdateSheet = false },
            onCheckAgain = onCheckUpdates,
            onDownload = onDownloadUpdate,
            onInstall = onInstallApk
        )
    }

    // Numeric Password Unlock Dialog
    if (showPinUnlockDialog) {
        PinUnlockDialog(
            onDismiss = { showPinUnlockDialog = false },
            onSubmitPin = { enteredPin ->
                val result = onDisableWithPin(enteredPin)
                if (result is PinUnlockResult.Success) {
                    showPinUnlockDialog = false
                }
                result
            }
        )
    }
}

@Composable
private fun ShieldHeroCard(
    state: MainUiState,
    accentColor: Color,
    onReactivate: () -> Unit,
    onGrantViaShizuku: () -> Unit,
    onOpenPause: () -> Unit,
    onResumeNow: () -> Unit,
    onCopyAdb: () -> Unit
) {
    val isPaused = state.health.status == ShieldHealthStatus.PAUSED
    val isDown = state.health.isDown

    val pulseTransition = rememberInfiniteTransition(label = "shieldPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isDown) 900 else 2200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = GuardColors.SurfaceCard,
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Animated Orb
            Box(
                modifier = Modifier.size(124.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                )
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isDown -> Icons.Rounded.GppBad
                            isPaused -> Icons.Rounded.PauseCircle
                            else -> Icons.Rounded.GppGood
                        },
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(46.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = when {
                    isDown -> "SHIELD DOWN"
                    isPaused -> "TEMPORARILY PAUSED"
                    else -> "SHIELD PROTECTED"
                },
                style = MaterialTheme.typography.headlineMedium,
                color = accentColor
            )

            Spacer(Modifier.height(6.dp))

            if (isPaused) {
                val totalSec = (state.health.pauseRemainingMs / 1000L).coerceAtLeast(0L)
                val mins = totalSec / 60
                val secs = totalSec % 60
                Text(
                    text = String.format(Locale.US, "%02d:%02d", mins, secs),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = GuardColors.TextPrimary
                )
                Text(
                    text = "Private DNS is Off • Auto-restores ${state.lockedHostname} at 00:00",
                    style = MaterialTheme.typography.bodySmall,
                    color = GuardColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = state.health.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = GuardColors.TextSecondary,
                    textAlign = TextAlign.Center
                )
                state.lastHeartbeatAgoSeconds?.let { ago ->
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (ago < 60) "Last verified ${ago}s ago" else "Last verified ${ago / 60}m ${ago % 60}s ago",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextMuted
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            when {
                isDown -> {
                    Button(
                        onClick = onReactivate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardColors.AlertCrimson,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Reactivate Shield Now", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    if (state.health.status == ShieldHealthStatus.DOWN_PERMISSION_MISSING) {
                        if (state.shizukuStatus != ShizukuStatus.NOT_INSTALLED) {
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = onGrantViaShizuku,
                                enabled = !state.isGrantingViaShizuku,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = GuardColors.AccentCyan,
                                    contentColor = Color(0xFF041A26)
                                )
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Re-grant via Shizuku", fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onCopyAdb,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GuardColors.BorderSubtle)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = GuardColors.AccentCyan
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Copy ADB Grant Command", color = GuardColors.TextPrimary)
                        }
                    }
                }
                isPaused -> {
                    Button(
                        onClick = onResumeNow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardColors.ShieldEmerald,
                            contentColor = Color(0xFF031A12)
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Resume Shield Now", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenPause,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = GuardColors.PauseAmber.copy(alpha = 0.2f),
                                contentColor = GuardColors.PauseAmber
                            ),
                            border = BorderStroke(1.dp, GuardColors.PauseAmber.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Pause (1–10m)", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onReactivate,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, GuardColors.BorderSubtle)
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = GuardColors.TextPrimary
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Verify Now", color = GuardColors.TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = GuardColors.SurfaceCard,
        border = BorderStroke(1.dp, GuardColors.BorderSubtle),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun DiagnosticLine(
    label: String,
    value: String,
    mono: Boolean,
    ok: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = GuardColors.TextSecondary
        )
        Text(
            text = value,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.SansSerif,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (ok) GuardColors.TextPrimary else GuardColors.AlertCrimson
        )
    }
}

@Composable
private fun HealthPill(
    label: String,
    ok: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val color = if (ok) GuardColors.ShieldEmerald else GuardColors.PauseAmber
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (ok) label else "$label (Fix)",
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun LogRow(entry: GuardLogEntry) {
    val dotColor = when (entry.type) {
        LogEventType.TAMPER_BLOCKED, LogEventType.SHIELD_DOWN -> GuardColors.AlertCrimson
        LogEventType.PAUSED, LogEventType.UNLOCKED_WITH_PIN -> GuardColors.PauseAmber
        LogEventType.LOCKED, LogEventType.RESUMED -> GuardColors.ShieldEmerald
        LogEventType.BOOT_RECOVERED, LogEventType.WATCHDOG_HEALED -> GuardColors.AccentCyan
    }
    val timeText = remember(entry.timestampMs) {
        SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()).format(Date(entry.timestampMs))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(GuardColors.SurfaceElevated.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextPrimary
            )
            Text(
                text = timeText,
                fontSize = 11.sp,
                color = GuardColors.TextMuted
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseBottomSheet(
    onDismiss: () -> Unit,
    onStartPause: (Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMinutes by remember { mutableIntStateOf(5) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GuardColors.SurfaceCard,
        contentColor = GuardColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Pause Shield Temporarily",
                style = MaterialTheme.typography.titleLarge,
                color = GuardColors.TextPrimary
            )
            Text(
                text = "PersonalGuard will turn Private DNS Off for up to 10 minutes so you can use apps or Wi-Fi portals that don't support Private DNS, then automatically restore your locked DNS.",
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(2, 5, 10).forEach { mins ->
                    val selected = selectedMinutes == mins
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) GuardColors.PauseAmber.copy(alpha = 0.22f) else GuardColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) GuardColors.PauseAmber else GuardColors.BorderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedMinutes = mins }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$mins min",
                                fontWeight = FontWeight.Bold,
                                color = if (selected) GuardColors.PauseAmber else GuardColors.TextSecondary
                            )
                        }
                    }
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Custom Duration",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextSecondary
                    )
                    Text(
                        text = "$selectedMinutes minute${if (selectedMinutes == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GuardColors.PauseAmber
                    )
                }
                Slider(
                    value = selectedMinutes.toFloat(),
                    onValueChange = { selectedMinutes = it.roundToInt().coerceIn(1, 10) },
                    valueRange = 1f..10f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = GuardColors.PauseAmber,
                        activeTrackColor = GuardColors.PauseAmber,
                        inactiveTrackColor = GuardColors.BorderSubtle
                    )
                )
            }

            Button(
                onClick = { onStartPause(selectedMinutes) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardColors.PauseAmber,
                    contentColor = Color(0xFF241100)
                )
            ) {
                Text(
                    text = "Pause for $selectedMinutes min & Disable DNS",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UpdateBottomSheet(
    updateUiState: UpdateUiState,
    onDismiss: () -> Unit,
    onCheckAgain: () -> Unit,
    onDownload: (ReleaseInfo) -> Unit,
    onInstall: (File) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GuardColors.SurfaceCard,
        contentColor = GuardColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "App Updates",
                style = MaterialTheme.typography.titleLarge,
                color = GuardColors.TextPrimary
            )
            Text(
                text = "Installed: v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) • Source: GitHub Releases",
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )

            when (updateUiState) {
                UpdateUiState.Idle, UpdateUiState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(vertical = 12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = GuardColors.AccentCyan
                        )
                        Text("Checking GitHub Releases…", color = GuardColors.TextPrimary)
                    }
                }
                UpdateUiState.UpToDate -> {
                    Text(
                        text = "You're running the latest release of PersonalGuard.",
                        color = GuardColors.ShieldEmerald
                    )
                    OutlinedButton(
                        onClick = onCheckAgain,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Check Again", color = GuardColors.TextPrimary)
                    }
                }
                UpdateUiState.NoReleasesYet -> {
                    Text(
                        text = "No published GitHub Releases found yet for ${BuildConfig.GITHUB_REPO}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextSecondary
                    )
                    OutlinedButton(
                        onClick = onCheckAgain,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Check Again", color = GuardColors.TextPrimary)
                    }
                }
                is UpdateUiState.Available -> {
                    val rel = updateUiState.release
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GuardColors.SurfaceElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "New Version: ${rel.tagName}",
                                style = MaterialTheme.typography.titleMedium,
                                color = GuardColors.AccentCyan
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = rel.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = GuardColors.TextSecondary
                            )
                        }
                    }
                    Text(
                        text = "Incremental updates install in-place and preserve your ADB permission and locked DNS configuration.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextMuted
                    )
                    Button(
                        onClick = { onDownload(rel) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardColors.AccentCyan,
                            contentColor = Color(0xFF041A26)
                        )
                    ) {
                        Text("Download ${rel.tagName}", fontWeight = FontWeight.Bold)
                    }
                }
                is UpdateUiState.Downloading -> {
                    val pct = (updateUiState.progress * 100).roundToInt()
                    Text(
                        text = "Downloading ${updateUiState.release.tagName}… $pct%",
                        color = GuardColors.AccentCyan
                    )
                    LinearProgressIndicator(
                        progress = { updateUiState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = GuardColors.AccentCyan,
                        trackColor = GuardColors.SurfaceElevated
                    )
                }
                is UpdateUiState.ReadyToInstall -> {
                    Text(
                        text = "${updateUiState.release.tagName} downloaded and ready to install.",
                        color = GuardColors.ShieldEmerald
                    )
                    Button(
                        onClick = { onInstall(updateUiState.apkFile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardColors.ShieldEmerald,
                            contentColor = Color(0xFF031A12)
                        )
                    ) {
                        Text("Install Update Now", fontWeight = FontWeight.Bold)
                    }
                }
                is UpdateUiState.Error -> {
                    Text(
                        text = updateUiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.AlertCrimson
                    )
                    OutlinedButton(
                        onClick = onCheckAgain,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Retry", color = GuardColors.TextPrimary)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PinUnlockDialog(
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> PinUnlockResult
) {
    var pinInput by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuardColors.SurfaceCard,
        titleContentColor = GuardColors.TextPrimary,
        textContentColor = GuardColors.TextSecondary,
        icon = {
            Icon(
                imageVector = Icons.Rounded.LockOpen,
                contentDescription = null,
                tint = GuardColors.AlertCrimson,
                modifier = Modifier.size(28.dp)
            )
        },
        title = { Text("Disable Shield") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your numeric password to disable 24x7 Private DNS protection and unlock settings.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        pinInput = raw.filter { it.isDigit() }.take(PinHasher.MAX_PIN_LENGTH)
                        errorMessage = null
                    },
                    label = { Text("Numeric Password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = errorMessage != null,
                    supportingText = {
                        errorMessage?.let { Text(it, color = GuardColors.AlertCrimson) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GuardColors.AlertCrimson,
                        unfocusedBorderColor = GuardColors.BorderSubtle,
                        focusedTextColor = GuardColors.TextPrimary,
                        unfocusedTextColor = GuardColors.TextPrimary
                    )
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (val result = onSubmitPin(pinInput)) {
                        PinUnlockResult.Success -> Unit
                        PinUnlockResult.NotConfigured -> {
                            errorMessage = "Numeric password unlock is not enabled."
                        }
                        is PinUnlockResult.InvalidPin -> {
                            pinInput = ""
                            errorMessage = "Incorrect password (${result.attemptsRemaining} attempt${if (result.attemptsRemaining == 1) "" else "s"} left)."
                        }
                        is PinUnlockResult.LockedOut -> {
                            pinInput = ""
                            errorMessage = "Too many attempts. Try again in ${result.remainingSeconds}s."
                        }
                    }
                },
                enabled = PinHasher.isValidPin(pinInput),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardColors.AlertCrimson,
                    contentColor = Color.White
                )
            ) {
                Text("Disable Shield", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GuardColors.TextSecondary)
            }
        }
    )
}
