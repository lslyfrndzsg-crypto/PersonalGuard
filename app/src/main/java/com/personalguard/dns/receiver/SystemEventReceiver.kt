package com.personalguard.dns.receiver

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserManager
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.TickSource

class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val userManager = context.getSystemService(Context.USER_SERVICE) as? UserManager
        val isUserUnlocked = userManager?.isUserUnlocked ?: true
        val engine = ShieldRuntime.createEngine(context)

        when (action) {
            Intent.ACTION_LOCKED_BOOT_COMPLETED,
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON" -> {
                engine.onRebootOrPackageReplaced(
                    isReboot = true,
                    canScheduleWorkManager = isUserUnlocked
                )
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                engine.onRebootOrPackageReplaced(
                    isReboot = false,
                    canScheduleWorkManager = isUserUnlocked
                )
            }
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED -> {
                engine.runCheckTick(
                    source = TickSource.WATCHDOG,
                    ensureWatchdog = isUserUnlocked
                )
            }
        }
    }
}
