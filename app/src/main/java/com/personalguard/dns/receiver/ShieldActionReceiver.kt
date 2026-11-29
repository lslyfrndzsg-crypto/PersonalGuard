package com.personalguard.dns.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personalguard.dns.MainActivity
import com.personalguard.dns.engine.ShieldHealthStatus
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.TickSource

class ShieldActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val engine = ShieldRuntime.createEngine(context)

        when (action) {
            ACTION_REACTIVATE_SHIELD -> {
                val report = engine.runCheckTick(
                    source = TickSource.MANUAL_REACTIVATE,
                    ensureWatchdog = true
                )
                if (report.status == ShieldHealthStatus.DOWN_PERMISSION_MISSING ||
                    report.status == ShieldHealthStatus.DOWN_EXACT_ALARM_BLOCKED
                ) {
                    openMainActivity(context)
                }
            }
            ACTION_RESUME_NOW -> {
                engine.resumeImmediately(source = TickSource.RESUME_ACTION)
            }
        }
    }

    private fun openMainActivity(context: Context) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        runCatching { context.startActivity(launchIntent) }
    }

    companion object {
        const val ACTION_REACTIVATE_SHIELD = "com.personalguard.dns.ACTION_REACTIVATE_SHIELD"
        const val ACTION_RESUME_NOW = "com.personalguard.dns.ACTION_RESUME_NOW"
    }
}
