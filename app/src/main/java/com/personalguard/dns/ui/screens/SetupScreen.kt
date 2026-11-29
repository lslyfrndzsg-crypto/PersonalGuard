package com.personalguard.dns.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalguard.dns.BuildConfig
import com.personalguard.dns.dns.DnsValidator
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.ui.DotTestUiState
import com.personalguard.dns.ui.MainUiState
import com.personalguard.dns.ui.theme.GuardColors
import kotlin.math.roundToInt

@Composable
fun SetupScreen(
    state: MainUiState,
    onDraftHostnameChange: (String) -> Unit,
    onDraftIntervalChange: (Int) -> Unit,
    onTestDns: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onConfirmPermanentLock: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedCommand by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }

    val normalizedHost = DnsValidator.normalize(state.draftHostname)
    val isHostnameValid = DnsValidator.isValidHostname(normalizedHost)
    val canLock = state.hasWriteSecureSettings && isHostnameValid

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0E1626), GuardColors.BgObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(GuardColors.ShieldEmerald.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = GuardColors.ShieldEmerald,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "PersonalGuard",
                        style = MaterialTheme.typography.headlineMedium,
                        color = GuardColors.TextPrimary
                    )
                    Text(
                        text = "24x7 Private DNS Shield Setup",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextSecondary
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = GuardColors.SurfaceElevated,
                border = BorderStroke(1.dp, GuardColors.BorderSubtle)
            ) {
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = GuardColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        state.actionBannerMessage?.let { banner ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GuardColors.AlertCrimsonDark,
                border = BorderStroke(1.dp, GuardColors.AlertCrimson.copy(alpha = 0.6f))
            ) {
                Text(
                    text = banner,
                    color = GuardColors.TextPrimary,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
        }

        // STEP 1: ADB Permission
        SetupCard(
            stepNumber = 1,
            title = "Grant One-Time ADB Permission",
            badgeText = if (state.hasWriteSecureSettings) "GRANTED" else "REQUIRED",
            badgeColor = if (state.hasWriteSecureSettings) GuardColors.ShieldEmerald else GuardColors.PauseAmber
        ) {
            Text(
                text = "Android requires a one-time ADB command from a PC (no root needed) so PersonalGuard can enforce Private DNS. This persists across reboots and app updates.",
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF070B12),
                border = BorderStroke(1.dp, GuardColors.BorderSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = null,
                        tint = GuardColors.AccentCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = PrivateDnsController.ADB_GRANT_COMMAND,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = GuardColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(PrivateDnsController.ADB_GRANT_COMMAND))
                        copiedCommand = true
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GuardColors.BorderSubtle)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = GuardColors.AccentCyan
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (copiedCommand) "Copied!" else "Copy Command",
                        color = GuardColors.TextPrimary
                    )
                }
                Button(
                    onClick = onRefreshPermissions,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuardColors.SurfaceElevated,
                        contentColor = GuardColors.TextPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Check Status")
                }
            }
            if (!state.hasWriteSecureSettings) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tip: On Xiaomi/HyperOS, also enable \"USB debugging (Security settings)\" in Developer Options.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GuardColors.TextMuted
                )
            }
        }

        // STEP 2: 24x7 Readiness
        SetupCard(
            stepNumber = 2,
            title = "24x7 Protection Readiness",
            badgeText = if (state.canPostNotifications && state.isIgnoringBatteryOptimizations && state.canScheduleExactAlarms) {
                "READY"
            } else {
                "RECOMMENDED"
            },
            badgeColor = if (state.canPostNotifications && state.isIgnoringBatteryOptimizations && state.canScheduleExactAlarms) {
                GuardColors.ShieldEmerald
            } else {
                GuardColors.AccentCyan
            }
        ) {
            ReadinessRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Shield Alerts & Pause Controls",
                subtitle = "Notifies you if shield drops and adds one-tap Reactivate / Resume buttons",
                granted = state.canPostNotifications,
                actionLabel = "Allow",
                onAction = onRequestNotifications
            )
            Spacer(Modifier.height(10.dp))
            ReadinessRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = "Unrestricted Battery Mode",
                subtitle = "Prevents phone manufacturers from suppressing AlarmManager checks",
                granted = state.isIgnoringBatteryOptimizations,
                actionLabel = "Allow",
                onAction = onRequestBatteryUnrestricted
            )
            Spacer(Modifier.height(10.dp))
            ReadinessRow(
                icon = Icons.Rounded.Timer,
                title = "Exact Alarm Scheduling",
                subtitle = "Wakes BroadcastReceiver cleanly every 10–60s without background service",
                granted = state.canScheduleExactAlarms,
                actionLabel = "Enable",
                onAction = onRequestExactAlarms
            )
        }

        // STEP 3: Configure & Permanently Lock
        SetupCard(
            stepNumber = 3,
            title = "Choose & Lock Private DNS",
            badgeText = "PERMANENT LOCK",
            badgeColor = GuardColors.ShieldEmerald
        ) {
            Text(
                text = "Quick safety presets:",
                style = MaterialTheme.typography.labelMedium,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(DnsValidator.PRESETS) { preset ->
                    val selected = normalizedHost == preset.hostname
                    FilterChip(
                        selected = selected,
                        onClick = { onDraftHostnameChange(preset.hostname) },
                        label = { Text(preset.name, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = GuardColors.ShieldEmerald.copy(alpha = 0.22f),
                            selectedLabelColor = GuardColors.ShieldEmerald,
                            containerColor = GuardColors.SurfaceElevated,
                            labelColor = GuardColors.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = GuardColors.BorderSubtle,
                            selectedBorderColor = GuardColors.ShieldEmerald
                        )
                    )
                }
            }

            DnsValidator.PRESETS.firstOrNull { it.hostname == normalizedHost }?.let { preset ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = preset.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = GuardColors.AccentCyan
                )
            }

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.draftHostname,
                onValueChange = onDraftHostnameChange,
                label = { Text("Private DNS Hostname (DNS-over-TLS)") },
                placeholder = { Text("family.adguard-dns.com") },
                leadingIcon = {
                    Icon(Icons.Rounded.Dns, contentDescription = null, tint = GuardColors.AccentCyan)
                },
                singleLine = true,
                isError = state.draftHostname.isNotBlank() && !isHostnameValid,
                supportingText = {
                    if (state.draftHostname.isNotBlank() && !isHostnameValid) {
                        Text("Enter a valid domain hostname without https:// or IP addresses")
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = GuardColors.ShieldEmerald,
                    unfocusedBorderColor = GuardColors.BorderSubtle,
                    focusedTextColor = GuardColors.TextPrimary,
                    unfocusedTextColor = GuardColors.TextPrimary
                )
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTestDns,
                    enabled = isHostnameValid && state.dotTestState !is DotTestUiState.Testing,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, GuardColors.AccentCyan.copy(alpha = 0.6f))
                ) {
                    if (state.dotTestState is DotTestUiState.Testing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = GuardColors.AccentCyan
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Testing Port 853…", color = GuardColors.AccentCyan)
                    } else {
                        Text("Test DNS (Port 853)", color = GuardColors.AccentCyan)
                    }
                }

                when (val test = state.dotTestState) {
                    is DotTestUiState.Passed -> {
                        Text(
                            text = "Reachable • ${test.latencyMs}ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = GuardColors.ShieldEmerald
                        )
                    }
                    is DotTestUiState.Failed -> {
                        Text(
                            text = test.reason,
                            style = MaterialTheme.typography.bodySmall,
                            color = GuardColors.AlertCrimson,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    else -> Unit
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enforcement Interval",
                    style = MaterialTheme.typography.titleMedium,
                    color = GuardColors.TextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = GuardColors.ShieldEmerald.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Every ${state.draftIntervalSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = GuardColors.ShieldEmerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Slider(
                value = state.draftIntervalSeconds.toFloat(),
                onValueChange = { onDraftIntervalChange(it.roundToInt()) },
                valueRange = 10f..60f,
                steps = 49,
                colors = SliderDefaults.colors(
                    thumbColor = GuardColors.ShieldEmerald,
                    activeTrackColor = GuardColors.ShieldEmerald,
                    inactiveTrackColor = GuardColors.BorderSubtle
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(10, 15, 30, 60).forEach { sec ->
                    val active = state.draftIntervalSeconds == sec
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) GuardColors.ShieldEmerald.copy(alpha = 0.2f) else GuardColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (active) GuardColors.ShieldEmerald else GuardColors.BorderSubtle
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onDraftIntervalChange(sec) }
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${sec}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) GuardColors.ShieldEmerald else GuardColors.TextSecondary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "30s–60s gives virtually zero battery overhead (<1%/day); 10s enforces fastest while screen is active.",
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextMuted
            )

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { showLockDialog = true },
                enabled = canLock,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardColors.ShieldEmerald,
                    contentColor = Color(0xFF031A12),
                    disabledContainerColor = GuardColors.SurfaceElevated,
                    disabledContentColor = GuardColors.TextMuted
                )
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.hasWriteSecureSettings) {
                        "Lock & Activate 24x7 Shield"
                    } else {
                        "Grant ADB Permission First"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }

    if (showLockDialog) {
        PermanentLockConfirmDialog(
            hostname = normalizedHost,
            intervalSeconds = state.draftIntervalSeconds,
            dnsVerified = state.dotTestState is DotTestUiState.Passed &&
                (state.dotTestState as DotTestUiState.Passed).hostname == normalizedHost,
            onDismiss = { showLockDialog = false },
            onConfirm = {
                showLockDialog = false
                onConfirmPermanentLock()
            }
        )
    }
}

@Composable
private fun SetupCard(
    stepNumber: Int,
    title: String,
    badgeText: String,
    badgeColor: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = GuardColors.SurfaceCard,
        border = BorderStroke(1.dp, GuardColors.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(GuardColors.SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stepNumber.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = GuardColors.AccentCyan
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = GuardColors.TextPrimary
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 10.sp,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ReadinessRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(GuardColors.SurfaceElevated.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) GuardColors.ShieldEmerald else GuardColors.TextSecondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = GuardColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        if (granted) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Granted",
                tint = GuardColors.ShieldEmerald,
                modifier = Modifier.size(24.dp)
            )
        } else {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                border = BorderStroke(1.dp, GuardColors.AccentCyan.copy(alpha = 0.7f))
            ) {
                Text(actionLabel, fontSize = 12.sp, color = GuardColors.AccentCyan)
            }
        }
    }
}

@Composable
private fun PermanentLockConfirmDialog(
    hostname: String,
    intervalSeconds: Int,
    dnsVerified: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    var confirmInput by remember { mutableStateOf("") }
    val matches = confirmInput.trim().equals("LOCK", ignoreCase = true)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GuardColors.SurfaceCard,
        titleContentColor = GuardColors.TextPrimary,
        textContentColor = GuardColors.TextSecondary,
        icon = {
            Icon(
                imageVector = if (dnsVerified) Icons.Rounded.Lock else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (dnsVerified) GuardColors.ShieldEmerald else GuardColors.PauseAmber,
                modifier = Modifier.size(30.dp)
            )
        },
        title = { Text("Confirm Permanent Lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "You are about to permanently lock PersonalGuard to:",
                    style = MaterialTheme.typography.bodySmall
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF070B12),
                    border = BorderStroke(1.dp, GuardColors.ShieldEmerald.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    ) {
                        Text(
                            text = hostname,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = GuardColors.ShieldEmerald
                        )
                        Text(
                            text = "Enforcement interval: every ${intervalSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = GuardColors.TextSecondary
                        )
                    }
                }
                if (!dnsVerified) {
                    Text(
                        text = "Warning: You haven't run the Port 853 test on this hostname yet. Double-check spelling so you don't lose internet access!",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.PauseAmber
                    )
                }
                Text(
                    text = "Once locked, you cannot edit the hostname or turn off the shield inside the app. Only temporary pauses (1–10 min) will be available.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = confirmInput,
                    onValueChange = { confirmInput = it },
                    label = { Text("Type LOCK to confirm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = matches,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardColors.ShieldEmerald,
                    contentColor = Color(0xFF031A12)
                )
            ) {
                Text("Permanently Lock", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GuardColors.TextSecondary)
            }
        }
    )
}
