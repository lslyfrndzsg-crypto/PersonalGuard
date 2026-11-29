package com.personalguard.dns.data

enum class LogEventType {
    LOCKED,
    TAMPER_BLOCKED,
    PAUSED,
    RESUMED,
    BOOT_RECOVERED,
    WATCHDOG_HEALED,
    SHIELD_DOWN
}

data class GuardLogEntry(
    val timestampMs: Long,
    val type: LogEventType,
    val message: String
)

data class GuardConfigSnapshot(
    val lockedHostname: String,
    val intervalSeconds: Int,
    val isPermanentlyLocked: Boolean,
    val lockedAtWallMs: Long,
    val pauseEndElapsedMs: Long,
    val pauseEndWallMs: Long,
    val lastHeartbeatElapsedMs: Long,
    val lastHeartbeatWallMs: Long,
    val tamperBlockedCount: Int,
    val totalChecksCount: Long
)

interface GuardStorage {
    fun getSnapshot(): GuardConfigSnapshot
    fun lockConfiguration(hostname: String, intervalSeconds: Int, nowWallMs: Long)
    fun setPauseUntil(endElapsedMs: Long, endWallMs: Long)
    fun clearPause()
    fun recordHeartbeat(elapsedMs: Long, wallMs: Long, incrementCheckCount: Boolean = true)
    fun incrementTamperBlocked()
    fun appendLog(entry: GuardLogEntry)
    fun getLogs(): List<GuardLogEntry>
}
