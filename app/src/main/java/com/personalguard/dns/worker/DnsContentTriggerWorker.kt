package com.personalguard.dns.worker

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.TickSource

class DnsContentTriggerWorker(
    appContext: Context,
    params: WorkerParameters
) : Worker(appContext, params) {

    override fun doWork(): Result {
        val engine = ShieldRuntime.createEngine(applicationContext)
        engine.runCheckTick(source = TickSource.CONTENT_TRIGGER, ensureWatchdog = true)
        return Result.success()
    }
}
