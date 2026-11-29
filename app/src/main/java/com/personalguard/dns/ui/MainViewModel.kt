package com.personalguard.dns.ui

import android.app.Application
import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.personalguard.dns.data.GuardLogEntry
import com.personalguard.dns.data.GuardPreferences
import com.personalguard.dns.dns.DnsValidator
import com.personalguard.dns.dns.DotTestResult
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.dns.PrivateDnsState
import com.personalguard.dns.engine.ShieldHealthReport
import com.personalguard.dns.engine.ShieldHealthStatus
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.ShieldScheduler
import com.personalguard.dns.engine.TickSource
import com.personalguard.dns.notification.NotificationHelper
import com.personalguard.dns.update.ReleaseInfo
import com.personalguard.dns.update.UpdateCheckResult
import com.personalguard.dns.update.UpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

sealed class DotTestUiState {
    data object Idle : DotTestUiState()
    data object Testing : DotTestUiState()
    data class Passed(val hostname: String, val latencyMs: Long) : DotTestUiState()
    data class Failed(val reason: String) : DotTestUiState()
}

sealed class UpdateUiState {
    data object Idle : UpdateUiState()
    data object Checking : UpdateUiState()
    data object UpToDate : UpdateUiState()
    data object NoReleasesYet : UpdateUiState()
    data class Available(val release: ReleaseInfo) : UpdateUiState()
    data class Downloading(val release: ReleaseInfo, val progress: Float) : UpdateUiState()
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

data class MainUiState(
    val isPermanentlyLocked: Boolean = false,
    val lockedHostname: String = "",
    val intervalSeconds: Int = GuardPreferences.DEFAULT_INTERVAL_SECONDS,
    val health: ShieldHealthReport = ShieldHealthReport(ShieldHealthStatus.NOT_CONFIGURED, ""),
    val currentSystemDns: PrivateDnsState = PrivateDnsState("", ""),
    val hasWriteSecureSettings: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val canPostNotifications: Boolean = false,
    val tamperBlockedCount: Int = 0,
    val totalChecksCount: Long = 0L,
    val lastHeartbeatAgoSeconds: Long? = null,
    val logs: List<GuardLogEntry> = emptyList(),
    // Setup form fields
    val draftHostname: String = DnsValidator.PRESETS.first().hostname,
    val draftIntervalSeconds: Int = GuardPreferences.DEFAULT_INTERVAL_SECONDS,
    val dotTestState: DotTestUiState = DotTestUiState.Idle,
    val actionBannerMessage: String? = null,
    // Update state
    val updateUiState: UpdateUiState = UpdateUiState.Idle
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = GuardPreferences(appContext)
    private val dnsController = PrivateDnsController(appContext)
    private val scheduler = ShieldScheduler(appContext)
    private val notificationHelper = NotificationHelper(appContext)
    private val engine = ShieldRuntime.createEngine(appContext)
    val updateManager = UpdateManager(appContext)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val dnsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshState()
        }
    }

    init {
        registerDnsObserver()
        refreshState()
        startUiTicker()
        checkForUpdatesSilently()
    }

    private fun registerDnsObserver() {
        runCatching {
            val resolver = appContext.contentResolver
            resolver.registerContentObserver(
                Settings.Global.getUriFor(PrivateDnsController.SETTING_PRIVATE_DNS_MODE),
                false,
                dnsObserver
            )
            resolver.registerContentObserver(
                Settings.Global.getUriFor(PrivateDnsController.SETTING_PRIVATE_DNS_SPECIFIER),
                false,
                dnsObserver
            )
        }
    }

    private fun startUiTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                refreshState()
            }
        }
    }

    fun refreshState() {
        val snapshot = prefs.getSnapshot()
        val health = engine.evaluateHealth()
        val systemDns = dnsController.readCurrentState()
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: false

        val nowElapsed = SystemClock.elapsedRealtime()
        val agoSec = if (snapshot.lastHeartbeatElapsedMs > 0L && nowElapsed >= snapshot.lastHeartbeatElapsedMs) {
            (nowElapsed - snapshot.lastHeartbeatElapsedMs) / 1000L
        } else {
            null
        }

        _uiState.update { current ->
            current.copy(
                isPermanentlyLocked = snapshot.isPermanentlyLocked,
                lockedHostname = snapshot.lockedHostname,
                intervalSeconds = snapshot.intervalSeconds,
                health = health,
                currentSystemDns = systemDns,
                hasWriteSecureSettings = dnsController.hasWriteSecureSettings(),
                canScheduleExactAlarms = scheduler.canScheduleExactAlarms(),
                isIgnoringBatteryOptimizations = ignoringBattery,
                canPostNotifications = notificationHelper.canPostNotifications(),
                tamperBlockedCount = snapshot.tamperBlockedCount,
                totalChecksCount = snapshot.totalChecksCount,
                lastHeartbeatAgoSeconds = agoSec,
                logs = prefs.getLogs()
            )
        }
    }

    fun updateDraftHostname(value: String) {
        _uiState.update {
            it.copy(
                draftHostname = value,
                dotTestState = DotTestUiState.Idle,
                actionBannerMessage = null
            )
        }
    }

    fun updateDraftInterval(seconds: Int) {
        _uiState.update {
            it.copy(
                draftIntervalSeconds = seconds.coerceIn(
                    GuardPreferences.MIN_INTERVAL_SECONDS,
                    GuardPreferences.MAX_INTERVAL_SECONDS
                )
            )
        }
    }

    fun testDraftDns() {
        val host = DnsValidator.normalize(_uiState.value.draftHostname)
        if (!DnsValidator.isValidHostname(host)) {
            _uiState.update {
                it.copy(dotTestState = DotTestUiState.Failed("Enter a valid hostname (e.g. family.adguard-dns.com)"))
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(dotTestState = DotTestUiState.Testing) }
            when (val res = dnsController.testDotConnectivity(host)) {
                is DotTestResult.Success -> {
                    _uiState.update {
                        it.copy(dotTestState = DotTestUiState.Passed(host, res.latencyMs))
                    }
                }
                is DotTestResult.Failure -> {
                    _uiState.update {
                        it.copy(dotTestState = DotTestUiState.Failed(res.reason))
                    }
                }
            }
        }
    }

    fun permanentlyLockShield() {
        val state = _uiState.value
        val result = engine.activateAndLock(state.draftHostname, state.draftIntervalSeconds)
        result.fold(
            onSuccess = {
                _uiState.update { it.copy(actionBannerMessage = "Shield permanently locked and armed.") }
                refreshState()
            },
            onFailure = { err ->
                _uiState.update { it.copy(actionBannerMessage = err.message ?: "Could not lock shield") }
                refreshState()
            }
        )
    }

    fun pauseShield(durationMinutes: Int) {
        val result = engine.startPause(durationMinutes)
        result.fold(
            onSuccess = {
                _uiState.update {
                    it.copy(actionBannerMessage = "Paused for $durationMinutes min. Private DNS is Off.")
                }
                refreshState()
            },
            onFailure = { err ->
                _uiState.update { it.copy(actionBannerMessage = err.message ?: "Pause failed") }
                refreshState()
            }
        )
    }

    fun resumeShieldNow() {
        engine.resumeImmediately(TickSource.RESUME_ACTION)
        _uiState.update { it.copy(actionBannerMessage = "Shield resumed and Private DNS restored.") }
        refreshState()
    }

    fun reactivateOrVerifyNow() {
        val report = engine.runCheckTick(
            source = TickSource.MANUAL_REACTIVATE,
            ensureWatchdog = true
        )
        val msg = when (report.status) {
            ShieldHealthStatus.PROTECTED -> "Shield verified & active."
            ShieldHealthStatus.PAUSED -> "Shield is currently paused."
            else -> report.detail
        }
        _uiState.update { it.copy(actionBannerMessage = msg) }
        refreshState()
    }

    fun clearBanner() {
        _uiState.update { it.copy(actionBannerMessage = null) }
    }

    private fun checkForUpdatesSilently() {
        viewModelScope.launch {
            when (val res = updateManager.checkForUpdates()) {
                is UpdateCheckResult.UpdateAvailable -> {
                    _uiState.update { it.copy(updateUiState = UpdateUiState.Available(res.release)) }
                }
                else -> Unit
            }
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(updateUiState = UpdateUiState.Checking) }
            val next = when (val res = updateManager.checkForUpdates()) {
                is UpdateCheckResult.UpdateAvailable -> UpdateUiState.Available(res.release)
                UpdateCheckResult.UpToDate -> UpdateUiState.UpToDate
                UpdateCheckResult.NoReleasesYet -> UpdateUiState.NoReleasesYet
                is UpdateCheckResult.Error -> UpdateUiState.Error(res.message)
            }
            _uiState.update { it.copy(updateUiState = next) }
        }
    }

    fun downloadUpdate(release: ReleaseInfo) {
        viewModelScope.launch {
            _uiState.update { it.copy(updateUiState = UpdateUiState.Downloading(release, 0f)) }
            val result = updateManager.downloadApk(release) { progress ->
                _uiState.update { it.copy(updateUiState = UpdateUiState.Downloading(release, progress)) }
            }
            result.fold(
                onSuccess = { file ->
                    _uiState.update {
                        it.copy(updateUiState = UpdateUiState.ReadyToInstall(release, file))
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(updateUiState = UpdateUiState.Error(err.message ?: "Download failed"))
                    }
                }
            )
        }
    }

    override fun onCleared() {
        runCatching { appContext.contentResolver.unregisterContentObserver(dnsObserver) }
        super.onCleared()
    }
}
