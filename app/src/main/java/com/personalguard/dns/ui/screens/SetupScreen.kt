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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalguard.dns.BuildConfig
import com.personalguard.dns.dns.DnsCategory
import com.personalguard.dns.dns.DnsValidator
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.security.PinHasher
import com.personalguard.dns.shizuku.ShizukuStatus
import com.personalguard.dns.system.HibernationStatus
import com.personalguard.dns.ui.DotTestUiState
import com.personalguard.dns.ui.MainUiState
import com.personalguard.dns.ui.theme.GuardColors
import kotlin.math.roundToInt

@Composable
fun SetupScreen(
    state: MainUiState,
    onDraftHostnameChange: (String) -> Unit,
    onDraftIntervalChange: (Int) -> Unit,
    onDraftUltraStrictChange: (Boolean) -> Unit,
    onDraftPinEnabledChange: (Boolean) -> Unit,
    onDraftPinChange: (String) -> Unit,
    onDraftConfirmPinChange: (String) -> Unit,
    onTestDns: () -> Unit,
    onGrantViaShizuku: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestBatteryUnrestricted: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onDisableHibernation: () -> Unit,
    onOpenOemSettings: () -> Unit,
    onConfirmLock: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    var copiedCommand by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<DnsCategory?>(null) }
    var nextDnsProfileId by remember { mutableStateOf("") }

    val normalizedHost = DnsValidator.normalize(state.draftHostname)
    val isHostnameValid = DnsValidator.isValidHostname(normalizedHost)
    val isNextDnsSelected = normalizedHost == "dns.nextdns.io" || normalizedHost.endsWith(".dns.nextdns.io")

    val isPinValid = !state.draftPinEnabled || (
        PinHasher.isValidPin(state.draftPin) && state.draftPin == state.draftConfirmPin
    )
    val canLock = state.hasWriteSecureSettings && isHostnameValid && isPinValid

    val filteredPresets = remember(selectedCategory) {
        if (selectedCategory == null) DnsValidator.PRESETS
        else DnsValidator.PRESETS.filter { it.category == selectedCategory }
    }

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
                color = GuardColors.SurfaceElevated,
                border = BorderStroke(1.dp, GuardColors.AccentCyan.copy(alpha = 0.5f))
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

        // STEP 1: ADB / Shizuku Permission
        SetupCard(
            stepNumber = 1,
            title = "Grant One-Time Permission (Shizuku or ADB)",
            badgeText = if (state.hasWriteSecureSettings) "GRANTED" else "REQUIRED",
            badgeColor = if (state.hasWriteSecureSettings) GuardColors.ShieldEmerald else GuardColors.PauseAmber
        ) {
            Text(
                text = "Grant WRITE_SECURE_SETTINGS once (no root needed) using Shizuku right on your phone, or via PC ADB. This persists across reboots and incremental updates.",
                style = MaterialTheme.typography.bodySmall,
                color = GuardColors.TextSecondary
            )

            if (!state.hasWriteSecureSettings) {
                Spacer(Modifier.height(10.dp))
                val shizukuLabel = when (state.shizukuStatus) {
                    ShizukuStatus.READY -> "Grant Instantly via Shizuku"
                    ShizukuStatus.RUNNING_NEEDS_PERMISSION -> "Authorize & Grant via Shizuku"
                    ShizukuStatus.INSTALLED_NOT_RUNNING -> "Open Shizuku & Start Service"
                    ShizukuStatus.NOT_INSTALLED -> "Shizuku Not Installed (Use ADB Below)"
                }
                val shizukuActionable = state.shizukuStatus != ShizukuStatus.NOT_INSTALLED
                Button(
                    onClick = onGrantViaShizuku,
                    enabled = shizukuActionable && !state.isGrantingViaShizuku,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuardColors.AccentCyan,
                        contentColor = Color(0xFF041A26),
                        disabledContainerColor = GuardColors.SurfaceElevated,
                        disabledContentColor = GuardColors.TextMuted
                    )
                ) {
                    if (state.isGrantingViaShizuku) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF041A26)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Granting via Shizuku…", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(shizukuLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Or run from PC via USB ADB:",
                style = MaterialTheme.typography.labelMedium,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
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
            Spacer(Modifier.height(10.dp))
            ReadinessRow(
                icon = Icons.Rounded.Snooze,
                title = "Disable Unused App Hibernation",
                subtitle = "Prevents Android from hibernating PersonalGuard after 90 days idle",
                granted = state.hibernationStatus == HibernationStatus.DISABLED_OR_EXEMPT,
                actionLabel = "Disable",
                onAction = onDisableHibernation
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GuardColors.PauseAmber.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, GuardColors.PauseAmber.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = GuardColors.PauseAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${state.oemGuidance.brandLabel} Anti-Kill Setup",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = GuardColors.PauseAmber
                        )
                    }
                    Text(
                        text = state.oemGuidance.instructions,
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardColors.TextSecondary
                    )
                    OutlinedButton(
                        onClick = onOpenOemSettings,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, GuardColors.PauseAmber.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = state.oemGuidance.buttonLabel,
                            color = GuardColors.PauseAmber,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // STEP 3: Choose Popular DNS Provider & Configure Lock
        SetupCard(
            stepNumber = 3,
            title = "Popular DNS Providers & Lock",
            badgeText = if (state.draftPinEnabled) "PIN LOCK" else "PERMANENT LOCK",
            badgeColor = GuardColors.ShieldEmerald
        ) {
            Text(
                text = "Filter by category:",
                style = MaterialTheme.typography.labelMedium,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                item {
                    CategoryChip(
                        label = "All",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null }
                    )
                }
                items(DnsCategory.entries) { cat ->
                    CategoryChip(
                        label = cat.label,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Tap any popular provider to auto-fill Private DNS:",
                style = MaterialTheme.typography.labelMedium,
                color = GuardColors.TextSecondary
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(filteredPresets) { preset ->
                    val selected = if (preset.hostname == "dns.nextdns.io") {
                        isNextDnsSelected
                    } else {
                        normalizedHost == preset.hostname
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) GuardColors.ShieldEmerald.copy(alpha = 0.16f) else GuardColors.SurfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (selected) GuardColors.ShieldEmerald else GuardColors.BorderSubtle
                        ),
                        modifier = Modifier
                            .width(196.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                if (preset.hostname == "dns.nextdns.io" && nextDnsProfileId.isNotBlank()) {
                                    onDraftHostnameChange("${nextDnsProfileId.lowercase()}.dns.nextdns.io")
                                } else {
                                    onDraftHostnameChange(preset.hostname)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = preset.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontSize = 13.sp,
                                    color = if (selected) GuardColors.ShieldEmerald else GuardColors.TextPrimary
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = GuardColors.ShieldEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = preset.hostname,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = GuardColors.AccentCyan,
                                maxLines = 1
                            )
                            Text(
                                text = preset.description,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = GuardColors.TextSecondary,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            if (isNextDnsSelected) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = GuardColors.AccentCyan.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, GuardColors.AccentCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "NextDNS Profile ID (Optional)",
                            style = MaterialTheme.typography.labelMedium,
                            color = GuardColors.AccentCyan
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Enter your 6-character NextDNS ID from my.nextdns.io to auto-fill <id>.dns.nextdns.io.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GuardColors.TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = nextDnsProfileId,
                            onValueChange = { raw ->
                                val clean = raw.filter { it.isLetterOrDigit() || it == '-' }.take(24)
                                nextDnsProfileId = clean
                                if (clean.isBlank()) {
                                    onDraftHostnameChange("dns.nextdns.io")
                                } else {
                                    onDraftHostnameChange("${clean.lowercase()}.dns.nextdns.io")
                                }
                            },
                            label = { Text("NextDNS Profile ID (e.g. a1b2c3)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuardColors.AccentCyan,
                                unfocusedBorderColor = GuardColors.BorderSubtle,
                                focusedTextColor = GuardColors.TextPrimary,
                                unfocusedTextColor = GuardColors.TextPrimary
                            )
                        )
                    }
                }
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

            // Ultra-Strict AlarmClock Mode Toggle (Anti-Doze / MagicOS Hardening)
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GuardColors.SurfaceElevated.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (state.draftUltraStrictAlarmClock) GuardColors.ShieldEmerald.copy(alpha = 0.5f) else GuardColors.BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Alarm,
                            contentDescription = null,
                            tint = if (state.draftUltraStrictAlarmClock) GuardColors.ShieldEmerald else GuardColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Ultra-Strict AlarmClock Mode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = GuardColors.TextPrimary
                            )
                            Text(
                                text = if (state.oemGuidance.isAggressiveOem) {
                                    "Recommended for ${state.oemGuidance.brandLabel}: prevents Doze & OEM throttling (shows small alarm icon in status bar)."
                                } else {
                                    "Bypasses Doze throttling completely using setAlarmClock() (shows small alarm icon in status bar)."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = GuardColors.TextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = state.draftUltraStrictAlarmClock,
                        onCheckedChange = onDraftUltraStrictChange,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF031A12),
                            checkedTrackColor = GuardColors.ShieldEmerald
                        )
                    )
                }
            }

            // Optional Numeric Password Unlock Section
            Spacer(Modifier.height(16.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GuardColors.SurfaceElevated.copy(alpha = 0.7f),
                border = BorderStroke(
                    1.dp,
                    if (state.draftPinEnabled) GuardColors.AccentCyan.copy(alpha = 0.5f) else GuardColors.BorderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Password,
                                contentDescription = null,
                                tint = if (state.draftPinEnabled) GuardColors.AccentCyan else GuardColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Numeric Password Unlock (Optional)",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = GuardColors.TextPrimary
                                )
                                Text(
                                    text = if (state.draftPinEnabled) {
                                        "Require this 4–12 digit PIN to disable or edit the shield"
                                    } else {
                                        "Off = Permanent Lock (no disable button in the app)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GuardColors.TextSecondary
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = state.draftPinEnabled,
                            onCheckedChange = onDraftPinEnabledChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF041A26),
                                checkedTrackColor = GuardColors.AccentCyan
                            )
                        )
                    }

                    if (state.draftPinEnabled) {
                        val pinTooShort = state.draftPin.isNotEmpty() && !PinHasher.isValidPin(state.draftPin)
                        val pinMismatch = state.draftConfirmPin.isNotEmpty() && state.draftPin != state.draftConfirmPin

                        OutlinedTextField(
                            value = state.draftPin,
                            onValueChange = onDraftPinChange,
                            label = { Text("Numeric Password (4–12 digits)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = pinTooShort,
                            supportingText = {
                                if (pinTooShort) {
                                    Text("Enter between 4 and 12 digits")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuardColors.AccentCyan,
                                unfocusedBorderColor = GuardColors.BorderSubtle,
                                focusedTextColor = GuardColors.TextPrimary,
                                unfocusedTextColor = GuardColors.TextPrimary
                            )
                        )

                        OutlinedTextField(
                            value = state.draftConfirmPin,
                            onValueChange = onDraftConfirmPinChange,
                            label = { Text("Confirm Numeric Password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            isError = pinMismatch,
                            supportingText = {
                                if (pinMismatch) {
                                    Text("Numeric passwords do not match")
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = GuardColors.AccentCyan,
                                unfocusedBorderColor = GuardColors.BorderSubtle,
                                focusedTextColor = GuardColors.TextPrimary,
                                unfocusedTextColor = GuardColors.TextPrimary
                            )
                        )
                    }
                }
            }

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
                    text = when {
                        !state.hasWriteSecureSettings -> "Grant ADB Permission First"
                        state.draftPinEnabled && !isPinValid -> "Enter Matching 4–12 Digit Password"
                        else -> "Lock & Activate 24x7 Shield"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }

    if (showLockDialog) {
        LockConfirmDialog(
            hostname = normalizedHost,
            intervalSeconds = state.draftIntervalSeconds,
            hasUnlockPin = state.draftPinEnabled,
            dnsVerified = state.dotTestState is DotTestUiState.Passed &&
                (state.dotTestState as DotTestUiState.Passed).hostname == normalizedHost,
            onDismiss = { showLockDialog = false },
            onConfirm = {
                showLockDialog = false
                onConfirmLock()
            }
        )
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 11.sp) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = GuardColors.AccentCyan.copy(alpha = 0.2f),
            selectedLabelColor = GuardColors.AccentCyan,
            containerColor = GuardColors.SurfaceElevated,
            labelColor = GuardColors.TextSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = GuardColors.BorderSubtle,
            selectedBorderColor = GuardColors.AccentCyan
        )
    )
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
private fun LockConfirmDialog(
    hostname: String,
    intervalSeconds: Int,
    hasUnlockPin: Boolean,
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
        title = { Text(if (hasUnlockPin) "Confirm PIN-Protected Lock" else "Confirm Permanent Lock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PersonalGuard will immediately enforce Private DNS:",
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
                            text = "Interval: every ${intervalSeconds}s • ${if (hasUnlockPin) "Numeric PIN unlock enabled" else "Permanent Lock (no unlock PIN)"}",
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
                    text = if (hasUnlockPin) {
                        "Once locked, disabling or editing the shield requires your numeric password (with 60s lockout after 5 wrong tries). Temporary 1–10 min pauses remain available."
                    } else {
                        "Once locked, you cannot edit the hostname or disable the shield inside the app. Only temporary 1–10 min pauses will be available."
                    },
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
                Text("Lock & Activate", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = GuardColors.TextSecondary)
            }
        }
    )
}
