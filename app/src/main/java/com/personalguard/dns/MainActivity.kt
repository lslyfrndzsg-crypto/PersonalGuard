package com.personalguard.dns

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.personalguard.dns.ui.MainViewModel
import com.personalguard.dns.ui.screens.DashboardScreen
import com.personalguard.dns.ui.screens.SetupScreen
import com.personalguard.dns.ui.theme.PersonalGuardTheme
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            PersonalGuardTheme {
                val state by viewModel.uiState.collectAsState()

                if (!state.isPermanentlyLocked) {
                    SetupScreen(
                        state = state,
                        onDraftHostnameChange = viewModel::updateDraftHostname,
                        onDraftIntervalChange = viewModel::updateDraftInterval,
                        onTestDns = viewModel::testDraftDns,
                        onRefreshPermissions = viewModel::refreshState,
                        onRequestNotifications = ::requestNotifications,
                        onRequestBatteryUnrestricted = ::requestBatteryUnrestricted,
                        onRequestExactAlarms = ::requestExactAlarmSettings,
                        onConfirmPermanentLock = viewModel::permanentlyLockShield
                    )
                } else {
                    DashboardScreen(
                        state = state,
                        onReactivateShield = viewModel::reactivateOrVerifyNow,
                        onStartPause = viewModel::pauseShield,
                        onResumeNow = viewModel::resumeShieldNow,
                        onRequestNotifications = ::requestNotifications,
                        onRequestBatteryUnrestricted = ::requestBatteryUnrestricted,
                        onRequestExactAlarms = ::requestExactAlarmSettings,
                        onCheckUpdates = viewModel::checkForUpdates,
                        onDownloadUpdate = viewModel::downloadUpdate,
                        onInstallApk = ::installApkOrRequestPermission,
                        onDismissBanner = viewModel::clearBanner
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshState()
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            runCatching { startActivity(intent) }
        }
    }

    @SuppressLint("BatteryLife")
    private fun requestBatteryUnrestricted() {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }.onFailure {
            runCatching { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }
    }

    private fun requestExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(
                Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(intent) }
        }
    }

    private fun installApkOrRequestPermission(apkFile: File) {
        val manager = viewModel.updateManager
        if (!manager.canInstallPackages()) {
            runCatching { startActivity(manager.createUnknownSourcesSettingsIntent()) }
            return
        }
        runCatching { startActivity(manager.createInstallApkIntent(apkFile)) }
    }
}
