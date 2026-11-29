package com.personalguard.dns.engine

import com.personalguard.dns.data.GuardConfigSnapshot
import com.personalguard.dns.data.GuardLogEntry
import com.personalguard.dns.data.GuardPreferences
import com.personalguard.dns.data.GuardStorage
import com.personalguard.dns.data.LogEventType
import com.personalguard.dns.dns.DnsValidator
import com.personalguard.dns.dns.EnforcementOutcome
import com.personalguard.dns.dns.PrivateDnsGateway
import com.personalguard.dns.security.PinHasher

interface ShieldClock {
    fun elapsedRealtimeMs(): Long
    fun wallClockMs(): Long
}

interface AlarmDriver {
    fun canScheduleExactAlarms(): Boolean
    fun scheduleExactCheckAt(triggerAtElapsedMs: Long, useAlarmClock: Boolean = false): Boolean
    fun ensureWatchdogScheduled()
    fun ensureContentTriggerScheduled(replaceExisting: Boolean = false)
    fun cancelAllAlarmsAndWatchdog()
}

interface ShieldNotifier {
    fun showShieldDownAlert(reason: String)
    fun cancelShieldDownAlert()
    fun showTamperBlockedAlert(hostname: String, previousMode: String)
    fun showPauseNotification(pauseEndWallMs: Long)
    fun cancelPauseNotification()
}

enum class TickSource {
    ALARM,
    BOOT,
    PACKAGE_REPLACED,
    WATCHDOG,
    CONTENT_TRIGGER,
    MANUAL_REACTIVATE,
    RESUME_ACTION
}

enum class ShieldHealthStatus {
    NOT_CONFIGURED,
    PROTECTED,
    PAUSED,
    DOWN_PERMISSION_MISSING,
    DOWN_EXACT_ALARM_BLOCKED,
    DOWN_DNS_MISMATCH,
    DOWN_HEARTBEAT_STALE
}

data class ShieldHealthReport(
    val status: ShieldHealthStatus,
    val detail: String,
    val pauseRemainingMs: Long = 0L
) {
    val isDown: Boolean
        get() = status == ShieldHealthStatus.DOWN_PERMISSION_MISSING ||
            status == ShieldHealthStatus.DOWN_EXACT_ALARM_BLOCKED ||
            status == ShieldHealthStatus.DOWN_DNS_MISMATCH ||
            status == ShieldHealthStatus.DOWN_HEARTBEAT_STALE
}

sealed class PinUnlockResult {
    data object Success : PinUnlockResult()
    data object NotConfigured : PinUnlockResult()
    data class LockedOut(val remainingSeconds: Long) : PinUnlockResult()
    data class InvalidPin(val attemptsRemaining: Int) : PinUnlockResult()
}

class ShieldEngine(
    private val storage: GuardStorage,
    private val dnsGateway: PrivateDnsGateway,
    private val alarmDriver: AlarmDriver,
    private val notifier: ShieldNotifier,
    private val clock: ShieldClock
) {

    fun activateAndLock(
        hostname: String,
        intervalSeconds: Int,
        numericUnlockPin: String? = null,
        ultraStrictAlarmClock: Boolean = false
    ): Result<Unit> {
        val normalized = DnsValidator.normalize(hostname)
        if (!DnsValidator.isValidHostname(normalized)) {
            return Result.failure(IllegalArgumentException("Invalid Private DNS hostname"))
        }
        if (!dnsGateway.hasWriteSecureSettings()) {
            return Result.failure(SecurityException("WRITE_SECURE_SETTINGS permission not granted"))
        }

        val hashedPin = if (!numericUnlockPin.isNullOrBlank()) {
            if (!PinHasher.isValidPin(numericUnlockPin)) {
                return Result.failure(
                    IllegalArgumentException(
                        "Numeric password must be ${PinHasher.MIN_PIN_LENGTH}–${PinHasher.MAX_PIN_LENGTH} digits"
                    )
                )
            }
            PinHasher.createHashedPin(numericUnlockPin)
        } else {
            null
        }

        val clampedInterval = intervalSeconds.coerceIn(
            GuardPreferences.MIN_INTERVAL_SECONDS,
            GuardPreferences.MAX_INTERVAL_SECONDS
        )
        val outcome = dnsGateway.enforceHostname(normalized)
        if (outcome == EnforcementOutcome.PERMISSION_DENIED || outcome == EnforcementOutcome.WRITE_FAILED) {
            return Result.failure(IllegalStateException("Failed to apply Private DNS setting ($outcome)"))
        }

        val nowWall = clock.wallClockMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        storage.lockConfiguration(
            hostname = normalized,
            intervalSeconds = clampedInterval,
            nowWallMs = nowWall,
            pinSaltHex = hashedPin?.saltHex ?: "",
            pinHashHex = hashedPin?.hashHex ?: "",
            ultraStrictAlarmClock = ultraStrictAlarmClock
        )
        storage.recordHeartbeat(nowElapsed, nowWall, incrementCheckCount = true)
        val modeTag = buildString {
            append("${clampedInterval}s")
            if (ultraStrictAlarmClock) append(", AlarmClock mode")
            if (hashedPin != null) append(", PIN unlock")
        }
        storage.appendLog(
            GuardLogEntry(
                timestampMs = nowWall,
                type = LogEventType.LOCKED,
                message = "Shield locked to $normalized ($modeTag)"
            )
        )
        notifier.cancelShieldDownAlert()
        notifier.cancelPauseNotification()

        val scheduled = alarmDriver.scheduleExactCheckAt(
            triggerAtElapsedMs = nowElapsed + clampedInterval * 1000L,
            useAlarmClock = ultraStrictAlarmClock
        )
        if (!scheduled) {
            notifier.showShieldDownAlert("Exact alarm scheduling is blocked. Tap to reactivate.")
        }
        alarmDriver.ensureWatchdogScheduled()
        alarmDriver.ensureContentTriggerScheduled(replaceExisting = true)
        return Result.success(Unit)
    }

    fun disableShieldWithPin(enteredPin: String): PinUnlockResult {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked || !snapshot.hasUnlockPin) {
            return PinUnlockResult.NotConfigured
        }

        val nowElapsed = clock.elapsedRealtimeMs()
        if (snapshot.pinLockoutUntilElapsedMs > nowElapsed) {
            val remainingSec = ((snapshot.pinLockoutUntilElapsedMs - nowElapsed) / 1000L).coerceAtLeast(1L)
            return PinUnlockResult.LockedOut(remainingSec)
        }

        val valid = PinHasher.verifyPin(
            pin = enteredPin,
            saltHex = snapshot.unlockPinSaltHex,
            expectedHashHex = snapshot.unlockPinHashHex
        )
        if (!valid) {
            val nextFailed = snapshot.failedPinAttempts + 1
            if (nextFailed >= MAX_PIN_ATTEMPTS) {
                val lockoutUntil = nowElapsed + PIN_LOCKOUT_DURATION_MS
                storage.recordFailedPinAttempt(lockoutUntil)
                return PinUnlockResult.LockedOut(PIN_LOCKOUT_DURATION_MS / 1000L)
            }
            storage.recordFailedPinAttempt(0L)
            return PinUnlockResult.InvalidPin(MAX_PIN_ATTEMPTS - nextFailed)
        }

        storage.resetFailedPinAttempts()
        storage.unlockAndDisableShield()
        alarmDriver.cancelAllAlarmsAndWatchdog()
        notifier.cancelShieldDownAlert()
        notifier.cancelPauseNotification()
        dnsGateway.disablePrivateDns()
        storage.appendLog(
            GuardLogEntry(
                timestampMs = clock.wallClockMs(),
                type = LogEventType.UNLOCKED_WITH_PIN,
                message = "Shield disabled with numeric password"
            )
        )
        return PinUnlockResult.Success
    }

    fun startPause(durationMinutes: Int): Result<Long> {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked) {
            return Result.failure(IllegalStateException("Shield is not locked yet"))
        }
        if (!dnsGateway.hasWriteSecureSettings()) {
            notifier.showShieldDownAlert("WRITE_SECURE_SETTINGS permission is missing.")
            return Result.failure(SecurityException("WRITE_SECURE_SETTINGS missing"))
        }
        val clampedMinutes = durationMinutes.coerceIn(
            GuardPreferences.MIN_PAUSE_MINUTES,
            GuardPreferences.MAX_PAUSE_MINUTES
        )
        val durationMs = clampedMinutes * 60_000L
        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.wallClockMs()
        val endElapsed = nowElapsed + durationMs
        val endWall = nowWall + durationMs

        storage.setPauseUntil(endElapsedMs = endElapsed, endWallMs = endWall)
        dnsGateway.disablePrivateDns()
        storage.recordHeartbeat(nowElapsed, nowWall, incrementCheckCount = false)
        storage.appendLog(
            GuardLogEntry(
                timestampMs = nowWall,
                type = LogEventType.PAUSED,
                message = "Shield paused for $clampedMinutes min (Private DNS set to Off)"
            )
        )
        notifier.cancelShieldDownAlert()
        notifier.showPauseNotification(endWall)
        alarmDriver.scheduleExactCheckAt(endElapsed, useAlarmClock = snapshot.ultraStrictAlarmClock)
        alarmDriver.ensureWatchdogScheduled()
        return Result.success(endWall)
    }

    fun resumeImmediately(source: TickSource = TickSource.RESUME_ACTION): ShieldHealthReport {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked) {
            return evaluateHealth()
        }
        val wasPaused = isPauseActive(snapshot, clock.elapsedRealtimeMs())
        storage.clearPause()
        notifier.cancelPauseNotification()
        if (wasPaused) {
            storage.appendLog(
                GuardLogEntry(
                    timestampMs = clock.wallClockMs(),
                    type = LogEventType.RESUMED,
                    message = "Shield resumed early — restoring ${snapshot.lockedHostname}"
                )
            )
        }
        return runCheckTick(source = source, ensureWatchdog = true)
    }

    fun onRebootOrPackageReplaced(
        isReboot: Boolean,
        canScheduleWorkManager: Boolean
    ): ShieldHealthReport {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked) {
            return evaluateHealth()
        }
        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.wallClockMs()

        if (isReboot && snapshot.pauseEndWallMs > 0L) {
            val remainingWallMs = (snapshot.pauseEndWallMs - nowWall)
                .coerceAtMost(GuardPreferences.MAX_PAUSE_MINUTES * 60_000L)
            if (remainingWallMs > 1000L) {
                val newEndElapsed = nowElapsed + remainingWallMs
                storage.setPauseUntil(newEndElapsed, snapshot.pauseEndWallMs)
                notifier.showPauseNotification(snapshot.pauseEndWallMs)
                alarmDriver.scheduleExactCheckAt(
                    newEndElapsed,
                    useAlarmClock = snapshot.ultraStrictAlarmClock
                )
                if (canScheduleWorkManager) {
                    alarmDriver.ensureWatchdogScheduled()
                    alarmDriver.ensureContentTriggerScheduled(replaceExisting = false)
                }
                return evaluateHealth()
            } else {
                storage.clearPause()
                notifier.cancelPauseNotification()
            }
        }

        val source = if (isReboot) TickSource.BOOT else TickSource.PACKAGE_REPLACED
        storage.appendLog(
            GuardLogEntry(
                timestampMs = nowWall,
                type = LogEventType.BOOT_RECOVERED,
                message = if (isReboot) {
                    "Device rebooted — re-arming 24x7 DNS shield"
                } else {
                    "App updated — re-arming 24x7 DNS shield"
                }
            )
        )
        return runCheckTick(source = source, ensureWatchdog = canScheduleWorkManager)
    }

    fun runCheckTick(
        source: TickSource,
        ensureWatchdog: Boolean = false
    ): ShieldHealthReport {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked || snapshot.lockedHostname.isBlank()) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.NOT_CONFIGURED,
                detail = "Shield not configured"
            )
        }

        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.wallClockMs()

        if (isPauseActive(snapshot, nowElapsed)) {
            val remainingMs = snapshot.pauseEndElapsedMs - nowElapsed
            val scheduled = alarmDriver.scheduleExactCheckAt(
                snapshot.pauseEndElapsedMs,
                useAlarmClock = snapshot.ultraStrictAlarmClock
            )
            if (!scheduled) {
                notifier.showShieldDownAlert("Exact alarm permission missing for pause auto-resume.")
            }
            if (ensureWatchdog) {
                alarmDriver.ensureWatchdogScheduled()
                alarmDriver.ensureContentTriggerScheduled(replaceExisting = false)
            }
            return ShieldHealthReport(
                status = ShieldHealthStatus.PAUSED,
                detail = "Paused — Private DNS will auto-restore when timer ends",
                pauseRemainingMs = remainingMs
            )
        }

        val pauseJustExpired = snapshot.pauseEndElapsedMs > 0L || snapshot.pauseEndWallMs > 0L
        if (pauseJustExpired) {
            storage.clearPause()
            notifier.cancelPauseNotification()
            storage.appendLog(
                GuardLogEntry(
                    timestampMs = nowWall,
                    type = LogEventType.RESUMED,
                    message = "Pause timer ended — auto-restoring ${snapshot.lockedHostname}"
                )
            )
        }

        if (!dnsGateway.hasWriteSecureSettings()) {
            storage.appendLog(
                GuardLogEntry(
                    timestampMs = nowWall,
                    type = LogEventType.SHIELD_DOWN,
                    message = "Shield down: WRITE_SECURE_SETTINGS permission revoked"
                )
            )
            notifier.showShieldDownAlert(
                "WRITE_SECURE_SETTINGS permission was revoked. Re-grant via ADB and tap Reactivate."
            )
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_PERMISSION_MISSING,
                detail = "WRITE_SECURE_SETTINGS permission missing"
            )
        }

        val beforeState = dnsGateway.readCurrentState()
        val outcome = dnsGateway.enforceHostname(snapshot.lockedHostname)
        when (outcome) {
            EnforcementOutcome.RESTORED -> {
                val isTamper = !pauseJustExpired &&
                    source != TickSource.BOOT &&
                    source != TickSource.PACKAGE_REPLACED
                if (isTamper) {
                    storage.incrementTamperBlocked()
                    storage.appendLog(
                        GuardLogEntry(
                            timestampMs = nowWall,
                            type = LogEventType.TAMPER_BLOCKED,
                            message = "Tamper blocked (${beforeState.displayMode}) — restored ${snapshot.lockedHostname}"
                        )
                    )
                    notifier.showTamperBlockedAlert(
                        hostname = snapshot.lockedHostname,
                        previousMode = beforeState.displayMode
                    )
                } else if (source == TickSource.WATCHDOG) {
                    storage.appendLog(
                        GuardLogEntry(
                            timestampMs = nowWall,
                            type = LogEventType.WATCHDOG_HEALED,
                            message = "Watchdog restored ${snapshot.lockedHostname}"
                        )
                    )
                }
            }
            EnforcementOutcome.ALREADY_COMPLIANT -> {
                if (source == TickSource.WATCHDOG && isHeartbeatStale(snapshot, nowElapsed)) {
                    storage.appendLog(
                        GuardLogEntry(
                            timestampMs = nowWall,
                            type = LogEventType.WATCHDOG_HEALED,
                            message = "Watchdog re-armed alarm loop after stale heartbeat"
                        )
                    )
                }
            }
            EnforcementOutcome.PERMISSION_DENIED, EnforcementOutcome.WRITE_FAILED -> {
                notifier.showShieldDownAlert("Could not write Private DNS setting. Tap to reactivate.")
                return ShieldHealthReport(
                    status = ShieldHealthStatus.DOWN_DNS_MISMATCH,
                    detail = "Failed to enforce Private DNS ($outcome)"
                )
            }
        }

        storage.recordHeartbeat(nowElapsed, nowWall, incrementCheckCount = true)
        val nextTriggerAt = nowElapsed + snapshot.intervalSeconds * 1000L
        val alarmScheduled = alarmDriver.scheduleExactCheckAt(
            triggerAtElapsedMs = nextTriggerAt,
            useAlarmClock = snapshot.ultraStrictAlarmClock
        )
        if (ensureWatchdog) {
            alarmDriver.ensureWatchdogScheduled()
            alarmDriver.ensureContentTriggerScheduled(
                replaceExisting = source == TickSource.CONTENT_TRIGGER
            )
        }

        if (!alarmScheduled) {
            storage.appendLog(
                GuardLogEntry(
                    timestampMs = nowWall,
                    type = LogEventType.SHIELD_DOWN,
                    message = "Shield down: Exact alarm scheduling unavailable"
                )
            )
            notifier.showShieldDownAlert("Exact alarms are restricted. Tap to reactivate shield.")
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_EXACT_ALARM_BLOCKED,
                detail = "Exact alarm permission required"
            )
        }

        notifier.cancelShieldDownAlert()
        return ShieldHealthReport(
            status = ShieldHealthStatus.PROTECTED,
            detail = "Locked to ${snapshot.lockedHostname}"
        )
    }

    fun evaluateHealth(): ShieldHealthReport {
        val snapshot = storage.getSnapshot()
        if (!snapshot.isPermanentlyLocked || snapshot.lockedHostname.isBlank()) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.NOT_CONFIGURED,
                detail = "Complete setup to lock Private DNS"
            )
        }

        val nowElapsed = clock.elapsedRealtimeMs()
        if (isPauseActive(snapshot, nowElapsed)) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.PAUSED,
                detail = "Temporary pause active",
                pauseRemainingMs = snapshot.pauseEndElapsedMs - nowElapsed
            )
        }

        if (!dnsGateway.hasWriteSecureSettings()) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_PERMISSION_MISSING,
                detail = "WRITE_SECURE_SETTINGS permission missing"
            )
        }

        if (!alarmDriver.canScheduleExactAlarms()) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_EXACT_ALARM_BLOCKED,
                detail = "Exact alarm scheduling disabled"
            )
        }

        val dnsState = dnsGateway.readCurrentState()
        if (!dnsState.matchesLocked(snapshot.lockedHostname)) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_DNS_MISMATCH,
                detail = "Private DNS is currently ${dnsState.displayMode} instead of ${snapshot.lockedHostname}"
            )
        }

        if (isHeartbeatStale(snapshot, nowElapsed)) {
            return ShieldHealthReport(
                status = ShieldHealthStatus.DOWN_HEARTBEAT_STALE,
                detail = "Protection alarm loop appears interrupted"
            )
        }

        return ShieldHealthReport(
            status = ShieldHealthStatus.PROTECTED,
            detail = "Locked to ${snapshot.lockedHostname}"
        )
    }

    fun isPauseActive(snapshot: GuardConfigSnapshot, nowElapsedMs: Long): Boolean {
        return snapshot.pauseEndElapsedMs > 0L && nowElapsedMs < snapshot.pauseEndElapsedMs
    }

    fun isHeartbeatStale(snapshot: GuardConfigSnapshot, nowElapsedMs: Long): Boolean {
        if (snapshot.lastHeartbeatElapsedMs <= 0L) return true
        if (snapshot.lastHeartbeatElapsedMs > nowElapsedMs) return true
        return (nowElapsedMs - snapshot.lastHeartbeatElapsedMs) > STALE_HEARTBEAT_THRESHOLD_MS
    }

    companion object {
        const val STALE_HEARTBEAT_THRESHOLD_MS = 12 * 60_000L
        const val MAX_PIN_ATTEMPTS = 5
        const val PIN_LOCKOUT_DURATION_MS = 60_000L
    }
}
