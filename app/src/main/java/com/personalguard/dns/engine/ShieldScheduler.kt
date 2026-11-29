package com.personalguard.dns.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.personalguard.dns.receiver.DnsEnforcerReceiver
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

    override fun scheduleExactCheckAt(triggerAtElapsedMs: Long): Boolean {
        val pendingIntent = buildEnforcerPendingIntent()
        return try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    triggerAtElapsedMs,
                    pendingIntent
                )
                true
            } else {
                // Best-effort inexact fallback while flagging exact-alarm down status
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

    override fun cancelAllAlarmsAndWatchdog() {
        runCatching { alarmManager.cancel(buildEnforcerPendingIntent()) }
        runCatching { WorkManager.getInstance(appContext).cancelUniqueWork(WATCHDOG_WORK_NAME) }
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
        private const val WATCHDOG_WORK_NAME = "personalguard_shield_watchdog"
    }
}
