package com.personalguard.dns.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.personalguard.dns.MainActivity
import com.personalguard.dns.R
import com.personalguard.dns.engine.ShieldNotifier
import com.personalguard.dns.receiver.ShieldActionReceiver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NotificationHelper(context: Context) : ShieldNotifier {

    private val appContext = context.applicationContext

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val downChannel = NotificationChannel(
            CHANNEL_SHIELD_DOWN,
            "Shield Down Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Critical alerts when Private DNS protection is down"
            enableVibration(true)
        }

        val eventsChannel = NotificationChannel(
            CHANNEL_SHIELD_EVENTS,
            "Tamper & Protection Events",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Notifications when unauthorized DNS changes are blocked and restored"
        }

        val pauseChannel = NotificationChannel(
            CHANNEL_SHIELD_PAUSE,
            "Temporary Pause Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Ongoing indicator while Private DNS shield is temporarily paused"
        }

        manager.createNotificationChannel(downChannel)
        manager.createNotificationChannel(eventsChannel)
        manager.createNotificationChannel(pauseChannel)
    }

    override fun showShieldDownAlert(reason: String) {
        if (!canPostNotifications()) return

        val reactivateIntent = Intent(appContext, ShieldActionReceiver::class.java).apply {
            action = ShieldActionReceiver.ACTION_REACTIVATE_SHIELD
        }
        val reactivatePending = PendingIntent.getBroadcast(
            appContext,
            REQ_REACTIVATE,
            reactivateIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_SHIELD_DOWN)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("PersonalGuard Shield Is Down")
            .setContentText(reason)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reason))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(openAppPendingIntent())
            .addAction(
                R.drawable.ic_shield_notification,
                "Reactivate Shield",
                reactivatePending
            )
            .build()

        notifySafely(NOTIF_ID_SHIELD_DOWN, notification)
    }

    override fun cancelShieldDownAlert() {
        runCatching { NotificationManagerCompat.from(appContext).cancel(NOTIF_ID_SHIELD_DOWN) }
    }

    override fun showTamperBlockedAlert(hostname: String, previousMode: String) {
        if (!canPostNotifications()) return

        val text = "Private DNS was changed to $previousMode and automatically restored to $hostname."
        val notification = NotificationCompat.Builder(appContext, CHANNEL_SHIELD_EVENTS)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("Tamper Blocked — DNS Restored")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent())
            .build()

        notifySafely(NOTIF_ID_TAMPER_EVENT, notification)
    }

    override fun showPauseNotification(pauseEndWallMs: Long) {
        if (!canPostNotifications()) return

        val timeText = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(pauseEndWallMs))
        val resumeIntent = Intent(appContext, ShieldActionReceiver::class.java).apply {
            action = ShieldActionReceiver.ACTION_RESUME_NOW
        }
        val resumePending = PendingIntent.getBroadcast(
            appContext,
            REQ_RESUME_NOW,
            resumeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_SHIELD_PAUSE)
            .setSmallIcon(R.drawable.ic_shield_notification)
            .setContentTitle("PersonalGuard Paused (Private DNS Off)")
            .setContentText("Auto-resumes at $timeText")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent())
            .addAction(
                R.drawable.ic_shield_notification,
                "Resume Shield Now",
                resumePending
            )
            .build()

        notifySafely(NOTIF_ID_PAUSE, notification)
    }

    override fun cancelPauseNotification() {
        runCatching { NotificationManagerCompat.from(appContext).cancel(NOTIF_ID_PAUSE) }
    }

    fun canPostNotifications(): Boolean {
        val managerEnabled = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        if (!managerEnabled) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openAppPendingIntent(): PendingIntent {
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            appContext,
            REQ_OPEN_APP,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notifySafely(id: Int, notification: android.app.Notification) {
        try {
            NotificationManagerCompat.from(appContext).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked concurrently
        }
    }

    companion object {
        const val CHANNEL_SHIELD_DOWN = "shield_down_alerts"
        const val CHANNEL_SHIELD_EVENTS = "shield_events"
        const val CHANNEL_SHIELD_PAUSE = "shield_pause"

        private const val NOTIF_ID_SHIELD_DOWN = 2001
        private const val NOTIF_ID_TAMPER_EVENT = 2002
        private const val NOTIF_ID_PAUSE = 2003

        private const val REQ_OPEN_APP = 3001
        private const val REQ_REACTIVATE = 3002
        private const val REQ_RESUME_NOW = 3003
    }
}
