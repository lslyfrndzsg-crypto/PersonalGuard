package com.personalguard.dns.engine

import android.content.Context
import com.personalguard.dns.data.GuardPreferences
import com.personalguard.dns.dns.PrivateDnsController
import com.personalguard.dns.notification.NotificationHelper

object ShieldRuntime {
    fun createEngine(context: Context): ShieldEngine {
        val appContext = context.applicationContext
        return ShieldEngine(
            storage = GuardPreferences(appContext),
            dnsGateway = PrivateDnsController(appContext),
            alarmDriver = ShieldScheduler(appContext),
            notifier = NotificationHelper(appContext),
            clock = SystemShieldClock()
        )
    }
}
