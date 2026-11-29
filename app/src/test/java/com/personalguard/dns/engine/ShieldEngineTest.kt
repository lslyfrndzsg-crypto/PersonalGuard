package com.personalguard.dns.engine

import com.personalguard.dns.data.GuardConfigSnapshot
import com.personalguard.dns.data.GuardLogEntry
import com.personalguard.dns.data.GuardStorage
import com.personalguard.dns.data.LogEventType
import com.personalguard.dns.dns.EnforcementOutcome
import com.personalguard.dns.dns.PrivateDnsGateway
import com.personalguard.dns.dns.PrivateDnsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ShieldEngineTest {

    private lateinit var storage: FakeGuardStorage
    private lateinit var dns: FakePrivateDnsGateway
    private lateinit var alarm: FakeAlarmDriver
    private lateinit var notifier: FakeShieldNotifier
    private lateinit var clock: FakeShieldClock
    private lateinit var engine: ShieldEngine

    @Before
    fun setup() {
        storage = FakeGuardStorage()
        dns = FakePrivateDnsGateway()
        alarm = FakeAlarmDriver()
        notifier = FakeShieldNotifier()
        clock = FakeShieldClock(elapsedMs = 100_000L, wallMs = 1_700_000_000_000L)
        engine = ShieldEngine(storage, dns, alarm, notifier, clock)
    }

    @Test
    fun activateAndLockEnforcesDnsAndSchedulesExactAlarm() {
        val result = engine.activateAndLock("family.adguard-dns.com", 20)
        assertTrue(result.isSuccess)
        assertTrue(storage.getSnapshot().isPermanentlyLocked)
        assertEquals("family.adguard-dns.com", dns.current.specifier)
        assertEquals(PrivateDnsState.MODE_HOSTNAME, dns.current.mode)
        assertEquals(120_000L, alarm.lastScheduledElapsedMs)
        assertTrue(alarm.watchdogScheduled)
        assertEquals(ShieldHealthStatus.PROTECTED, engine.evaluateHealth().status)
    }

    @Test
    fun detectsTamperingAndRestoresLockedDnsWithAlert() {
        engine.activateAndLock("family.adguard-dns.com", 30)

        // Simulate user manually disabling Private DNS in Android Settings
        dns.current = PrivateDnsState(PrivateDnsState.MODE_OFF, "")
        clock.advance(30_000L)

        val report = engine.runCheckTick(TickSource.ALARM)
        assertEquals(ShieldHealthStatus.PROTECTED, report.status)
        assertEquals(PrivateDnsState.MODE_HOSTNAME, dns.current.mode)
        assertEquals("family.adguard-dns.com", dns.current.specifier)
        assertEquals(1, storage.getSnapshot().tamperBlockedCount)
        assertEquals(1, notifier.tamperAlertCount)
        assertEquals(160_000L, alarm.lastScheduledElapsedMs)
    }

    @Test
    fun pauseDisablesDnsAndAutoRestoresAtExpiry() {
        engine.activateAndLock("family.adguard-dns.com", 30)

        val pauseRes = engine.startPause(5)
        assertTrue(pauseRes.isSuccess)
        assertEquals(PrivateDnsState.MODE_OFF, dns.current.mode)
        assertTrue(notifier.pauseNotificationActive)
        assertEquals(ShieldHealthStatus.PAUSED, engine.evaluateHealth().status)
        assertEquals(400_000L, alarm.lastScheduledElapsedMs)

        // Mid-pause tick keeps Private DNS off
        clock.advance(120_000L)
        val midReport = engine.runCheckTick(TickSource.ALARM)
        assertEquals(ShieldHealthStatus.PAUSED, midReport.status)
        assertEquals(PrivateDnsState.MODE_OFF, dns.current.mode)

        // Pause expires -> auto-restores locked DNS without counting as tamper
        clock.advance(180_000L)
        val endReport = engine.runCheckTick(TickSource.ALARM)
        assertEquals(ShieldHealthStatus.PROTECTED, endReport.status)
        assertEquals(PrivateDnsState.MODE_HOSTNAME, dns.current.mode)
        assertEquals("family.adguard-dns.com", dns.current.specifier)
        assertFalse(notifier.pauseNotificationActive)
        assertEquals(0, storage.getSnapshot().tamperBlockedCount)
    }

    @Test
    fun earlyResumeImmediatelyRestoresDns() {
        engine.activateAndLock("dns.quad9.net", 15)
        engine.startPause(10)
        assertEquals(PrivateDnsState.MODE_OFF, dns.current.mode)

        clock.advance(45_000L)
        val report = engine.resumeImmediately()
        assertEquals(ShieldHealthStatus.PROTECTED, report.status)
        assertEquals(PrivateDnsState.MODE_HOSTNAME, dns.current.mode)
        assertEquals("dns.quad9.net", dns.current.specifier)
        assertFalse(notifier.pauseNotificationActive)
    }

    @Test
    fun pauseReconcilesSafelyAcrossDeviceReboot() {
        engine.activateAndLock("family.adguard-dns.com", 30)
        engine.startPause(5)

        // Simulate reboot 2 minutes later: elapsedRealtime resets to 10s, wall clock advances 2m
        clock.elapsedMs = 10_000L
        clock.wallMs += 120_000L

        val afterBoot = engine.onRebootOrPackageReplaced(isReboot = true, canScheduleWorkManager = true)
        assertEquals(ShieldHealthStatus.PAUSED, afterBoot.status)
        assertEquals(190_000L, alarm.lastScheduledElapsedMs) // 10s + 3m remaining

        // Simulate another reboot after pause wall clock has elapsed
        clock.elapsedMs = 5_000L
        clock.wallMs += 240_000L
        val afterExpiredBoot = engine.onRebootOrPackageReplaced(isReboot = true, canScheduleWorkManager = true)
        assertEquals(ShieldHealthStatus.PROTECTED, afterExpiredBoot.status)
        assertEquals(PrivateDnsState.MODE_HOSTNAME, dns.current.mode)
    }

    @Test
    fun flagsShieldDownWhenPermissionRevoked() {
        engine.activateAndLock("family.adguard-dns.com", 30)
        dns.permissionGranted = false
        clock.advance(30_000L)

        val report = engine.runCheckTick(TickSource.ALARM)
        assertEquals(ShieldHealthStatus.DOWN_PERMISSION_MISSING, report.status)
        assertTrue(report.isDown)
        assertTrue(notifier.shieldDownActive)
        assertTrue(storage.getLogs().any { it.type == LogEventType.SHIELD_DOWN })
    }

    @Test
    fun detectsStaleHeartbeatWhenAlarmsStop() {
        engine.activateAndLock("family.adguard-dns.com", 30)
        clock.advance(13 * 60_000L) // > 12 min stale threshold

        val health = engine.evaluateHealth()
        assertEquals(ShieldHealthStatus.DOWN_HEARTBEAT_STALE, health.status)
        assertTrue(health.isDown)
    }

    @Test
    fun disablesShieldWithValidNumericPinAndCancelsAlarms() {
        val lockRes = engine.activateAndLock("family.adguard-dns.com", 30, numericUnlockPin = "258099")
        assertTrue(lockRes.isSuccess)
        assertTrue(storage.getSnapshot().hasUnlockPin)

        // Wrong PIN decrements remaining attempts
        val wrong = engine.disableShieldWithPin("111111")
        assertTrue(wrong is PinUnlockResult.InvalidPin)
        assertEquals(4, (wrong as PinUnlockResult.InvalidPin).attemptsRemaining)
        assertTrue(storage.getSnapshot().isPermanentlyLocked)

        // Correct PIN unlocks shield, cancels alarms/watchdog, and turns DNS off
        val ok = engine.disableShieldWithPin("258099")
        assertEquals(PinUnlockResult.Success, ok)
        assertFalse(storage.getSnapshot().isPermanentlyLocked)
        assertTrue(alarm.cancelledAll)
        assertEquals(PrivateDnsState.MODE_OFF, dns.current.mode)
        assertTrue(storage.getLogs().any { it.type == LogEventType.UNLOCKED_WITH_PIN })
    }

    @Test
    fun enforcesTemporaryLockoutAfterFiveWrongPinAttempts() {
        engine.activateAndLock("dns.quad9.net", 20, numericUnlockPin = "7391")

        repeat(4) {
            val res = engine.disableShieldWithPin("0000")
            assertTrue(res is PinUnlockResult.InvalidPin)
        }
        val fifth = engine.disableShieldWithPin("0000")
        assertTrue(fifth is PinUnlockResult.LockedOut)
        assertEquals(60L, (fifth as PinUnlockResult.LockedOut).remainingSeconds)

        // Even correct PIN is rejected during lockout window
        val duringLockout = engine.disableShieldWithPin("7391")
        assertTrue(duringLockout is PinUnlockResult.LockedOut)

        // After 61s lockout expires, correct PIN succeeds
        clock.advance(61_000L)
        assertEquals(PinUnlockResult.Success, engine.disableShieldWithPin("7391"))
    }

    @Test
    fun rejectsPinUnlockWhenPermanentLockHasNoPin() {
        engine.activateAndLock("family.adguard-dns.com", 30)
        assertFalse(storage.getSnapshot().hasUnlockPin)
        assertEquals(PinUnlockResult.NotConfigured, engine.disableShieldWithPin("1234"))
    }

    @Test
    fun ultraStrictAlarmClockModePropagatesToSchedulerAndContentTriggerRearms() {
        val result = engine.activateAndLock(
            hostname = "family.adguard-dns.com",
            intervalSeconds = 20,
            ultraStrictAlarmClock = true
        )
        assertTrue(result.isSuccess)
        assertTrue(alarm.lastUsedAlarmClock)
        assertTrue(alarm.contentTriggerScheduled)

        // Simulate instant ContentUriTrigger firing after tampering
        dns.current = PrivateDnsState(PrivateDnsState.MODE_OFF, "")
        clock.advance(5_000L)
        alarm.contentTriggerReplaced = false

        val report = engine.runCheckTick(TickSource.CONTENT_TRIGGER, ensureWatchdog = true)
        assertEquals(ShieldHealthStatus.PROTECTED, report.status)
        assertEquals("family.adguard-dns.com", dns.current.specifier)
        assertTrue(alarm.lastUsedAlarmClock)
        assertTrue(alarm.contentTriggerReplaced)
    }
}

private class FakeShieldClock(var elapsedMs: Long, var wallMs: Long) : ShieldClock {
    override fun elapsedRealtimeMs(): Long = elapsedMs
    override fun wallClockMs(): Long = wallMs
    fun advance(deltaMs: Long) {
        elapsedMs += deltaMs
        wallMs += deltaMs
    }
}

private class FakeGuardStorage : GuardStorage {
    private var snapshot = GuardConfigSnapshot(
        lockedHostname = "",
        intervalSeconds = 30,
        isPermanentlyLocked = false,
        lockedAtWallMs = 0L,
        pauseEndElapsedMs = 0L,
        pauseEndWallMs = 0L,
        lastHeartbeatElapsedMs = 0L,
        lastHeartbeatWallMs = 0L,
        tamperBlockedCount = 0,
        totalChecksCount = 0L
    )
    private val logs = mutableListOf<GuardLogEntry>()

    override fun getSnapshot(): GuardConfigSnapshot = snapshot

    override fun lockConfiguration(
        hostname: String,
        intervalSeconds: Int,
        nowWallMs: Long,
        pinSaltHex: String,
        pinHashHex: String,
        ultraStrictAlarmClock: Boolean
    ) {
        snapshot = snapshot.copy(
            lockedHostname = hostname,
            intervalSeconds = intervalSeconds,
            isPermanentlyLocked = true,
            lockedAtWallMs = nowWallMs,
            pauseEndElapsedMs = 0L,
            pauseEndWallMs = 0L,
            unlockPinSaltHex = pinSaltHex,
            unlockPinHashHex = pinHashHex,
            failedPinAttempts = 0,
            pinLockoutUntilElapsedMs = 0L,
            ultraStrictAlarmClock = ultraStrictAlarmClock
        )
    }

    override fun unlockAndDisableShield() {
        snapshot = snapshot.copy(
            isPermanentlyLocked = false,
            pauseEndElapsedMs = 0L,
            pauseEndWallMs = 0L,
            unlockPinSaltHex = "",
            unlockPinHashHex = "",
            failedPinAttempts = 0,
            pinLockoutUntilElapsedMs = 0L
        )
    }

    override fun recordFailedPinAttempt(lockoutUntilElapsedMs: Long) {
        snapshot = snapshot.copy(
            failedPinAttempts = snapshot.failedPinAttempts + 1,
            pinLockoutUntilElapsedMs = lockoutUntilElapsedMs
        )
    }

    override fun resetFailedPinAttempts() {
        snapshot = snapshot.copy(
            failedPinAttempts = 0,
            pinLockoutUntilElapsedMs = 0L
        )
    }

    override fun setPauseUntil(endElapsedMs: Long, endWallMs: Long) {
        snapshot = snapshot.copy(pauseEndElapsedMs = endElapsedMs, pauseEndWallMs = endWallMs)
    }

    override fun clearPause() {
        snapshot = snapshot.copy(pauseEndElapsedMs = 0L, pauseEndWallMs = 0L)
    }

    override fun recordHeartbeat(elapsedMs: Long, wallMs: Long, incrementCheckCount: Boolean) {
        snapshot = snapshot.copy(
            lastHeartbeatElapsedMs = elapsedMs,
            lastHeartbeatWallMs = wallMs,
            totalChecksCount = if (incrementCheckCount) snapshot.totalChecksCount + 1 else snapshot.totalChecksCount
        )
    }

    override fun incrementTamperBlocked() {
        snapshot = snapshot.copy(tamperBlockedCount = snapshot.tamperBlockedCount + 1)
    }

    override fun appendLog(entry: GuardLogEntry) {
        logs.add(0, entry)
    }

    override fun getLogs(): List<GuardLogEntry> = logs.toList()
}

private class FakePrivateDnsGateway : PrivateDnsGateway {
    var permissionGranted: Boolean = true
    var current: PrivateDnsState = PrivateDnsState(PrivateDnsState.MODE_OPPORTUNISTIC, "")

    override fun hasWriteSecureSettings(): Boolean = permissionGranted

    override fun readCurrentState(): PrivateDnsState = current

    override fun enforceHostname(hostname: String): EnforcementOutcome {
        if (!permissionGranted) return EnforcementOutcome.PERMISSION_DENIED
        if (current.matchesLocked(hostname)) return EnforcementOutcome.ALREADY_COMPLIANT
        current = PrivateDnsState(PrivateDnsState.MODE_HOSTNAME, hostname)
        return EnforcementOutcome.RESTORED
    }

    override fun disablePrivateDns(): Boolean {
        if (!permissionGranted) return false
        current = PrivateDnsState(PrivateDnsState.MODE_OFF, "")
        return true
    }
}

private class FakeAlarmDriver : AlarmDriver {
    var allowExact: Boolean = true
    var lastScheduledElapsedMs: Long = 0L
    var lastUsedAlarmClock: Boolean = false
    var watchdogScheduled: Boolean = false
    var contentTriggerScheduled: Boolean = false
    var contentTriggerReplaced: Boolean = false
    var cancelledAll: Boolean = false

    override fun canScheduleExactAlarms(): Boolean = allowExact

    override fun scheduleExactCheckAt(triggerAtElapsedMs: Long, useAlarmClock: Boolean): Boolean {
        lastScheduledElapsedMs = triggerAtElapsedMs
        lastUsedAlarmClock = useAlarmClock
        return allowExact
    }

    override fun ensureWatchdogScheduled() {
        watchdogScheduled = true
    }

    override fun ensureContentTriggerScheduled(replaceExisting: Boolean) {
        contentTriggerScheduled = true
        if (replaceExisting) {
            contentTriggerReplaced = true
        }
    }

    override fun cancelAllAlarmsAndWatchdog() {
        cancelledAll = true
    }
}

private class FakeShieldNotifier : ShieldNotifier {
    var shieldDownActive = false
    var pauseNotificationActive = false
    var tamperAlertCount = 0

    override fun showShieldDownAlert(reason: String) {
        shieldDownActive = true
    }

    override fun cancelShieldDownAlert() {
        shieldDownActive = false
    }

    override fun showTamperBlockedAlert(hostname: String, previousMode: String) {
        tamperAlertCount++
    }

    override fun showPauseNotification(pauseEndWallMs: Long) {
        pauseNotificationActive = true
    }

    override fun cancelPauseNotification() {
        pauseNotificationActive = false
    }
}
