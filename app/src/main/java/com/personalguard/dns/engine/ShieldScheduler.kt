package com.personalguard.dns.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.personalguard.dns.MainActivity
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.receiver.DnsEnforcerReceiver
import com.personalguard.dns.worker.DnsContentTriggerWorker
import com.personalguard.dns.worker.ShieldWatchdogWorker
import java.util.concurrent.TimeUnit

class SystemShieldClock : ShieldClock {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun wallClockMs(): Long = System.currentTimeMillis()
}

class ShieldScheduler(context: Context) : AlarmDriver {

    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    override fun scheduleExactCheckAt(triggerAtElapsedMs: Long, useAlarmClock: Boolean): Boolean {
        val pendingIntent = buildEnforcerPendingIntent()
        return try {
            if (canScheduleExactAlarms()) {
                if (useAlarmClock) {
                    val delayMs = (triggerAtElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(1_000L)
                    val triggerWallMs = System.currentTimeMillis() + delayMs
                    val showIntent = PendingIntent.getActivity(
                        appContext,
                        SHOW_INFO_REQUEST_CODE,
                        Intent(appContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        },
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(triggerWallMs, showIntent),
                        pendingIntent
                    )
                } else {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerAtElapsedMs,
                        pendingIntent
                    )
                }
                true
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedMs,
                    pendingIntent
                )
                false
            }
        } catch (_: SecurityException) {
            false
        }
    }

    override fun ensureWatchdogScheduled() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<ShieldWatchdogWorker>(
                15,
                TimeUnit.MINUTES
            ).build()

            WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
                WATCHDOG_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    override fun ensureContentTriggerScheduled(replaceExisting: Boolean) {
        runCatching {
            val constraints = Constraints.Builder()
                .addContentUriTrigger(
                    Settings.Global.getUriFor(PrivateDnsController.SETTING_PRIVATE_DNS_MODE),
                    false
                )
                .addContentUriTrigger(
                    Settings.Global.getUriFor(PrivateDnsController.SETTING_PRIVATE_DNS_SPECIFIER),
                    false
                )
                .setTriggerContentUpdateDelay(200, TimeUnit.MILLISECONDS)
                .setTriggerContentMaxDelay(1_500, TimeUnit.MILLISECONDS)
                .build()

            val request = OneTimeWorkRequestBuilder<DnsContentTriggerWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                CONTENT_TRIGGER_WORK_NAME,
                if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }
    }

    override fun cancelAllAlarmsAndWatchdog() {
        runCatching { alarmManager.cancel(buildEnforcerPendingIntent()) }
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(WATCHDOG_WORK_NAME) }
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(CONTENT_TRIGGER_WORK_NAME) }
    }

    private fun buildEnforcerPendingIntent(): PendingIntent {
        val intent = Intent(appContext, DnsEnforcerReceiver::class.java).apply {
            action = ACTION_ENFORCE_DNS
        }
        return PendingIntent.getBroadcast(
            appContext,
            ENFORCER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_ENFORCE_DNS = "com.personalguard.dns.ACTION_ENFORCE_DNS"
        private const val ENFORCER_REQUEST_CODE = 1001
        private const val SHOW_INFO_REQUEST_CODE = 1002
        private const val WATCHDOG_WORK_NAME = "personalguard_shield_watchdog"
        private const val CONTENT_TRIGGER_WORK_NAME = "personalguard_dns_content_trigger"
    }
}
