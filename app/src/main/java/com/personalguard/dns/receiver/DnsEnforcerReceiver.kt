package com.personalguard.dns.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.personalguard.dns.engine.ShieldRuntime
import com.personalguard.dns.engine.TickSource

class DnsEnforcerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val engine = ShieldRuntime.createEngine(context)
        engine.runCheckTick(source = TickSource.ALARM, ensureWatchdog = false)
    }
}
