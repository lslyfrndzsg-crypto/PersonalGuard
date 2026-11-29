package com.personalguard.dns.worker

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.TickSource

class ShieldWatchdogWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val engine = ShieldRuntime.createEngine(applicationContext)
        val health = engine.evaluateHealth()

        // Always verify and self-heal if health is down, heartbeat is stale, or pause expired
        if (health.isDown || health.status == com.personalguard.dns.engine.ShieldHealthStatus.PROTECTED) {
            engine.runCheckTick(source = TickSource.WATCHDOG, ensureWatchdog = true)
        }
        return Result.success()
    }
}
