package com.personalguard.dns.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class GuardPreferences(context: Context) : GuardStorage {

    private val prefs: SharedPreferences = context
        .applicationContext
        .createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getSnapshot(): GuardConfigSnapshot {
        return GuardConfigSnapshot(
            lockedHostname = prefs.getString(KEY_HOSTNAME, "") ?: "",
            intervalSeconds = prefs.getInt(KEY_INTERVAL_SECONDS, DEFAULT_INTERVAL_SECONDS)
                .coerceIn(MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS),
            isPermanentlyLocked = prefs.getBoolean(KEY_PERMANENTLY_LOCKED, false),
            lockedAtWallMs = prefs.getLong(KEY_LOCKED_AT_WALL_MS, 0L),
            pauseEndElapsedMs = prefs.getLong(KEY_PAUSE_END_ELAPSED_MS, 0L),
            pauseEndWallMs = prefs.getLong(KEY_PAUSE_END_WALL_MS, 0L),
            lastHeartbeatElapsedMs = prefs.getLong(KEY_LAST_HEARTBEAT_ELAPSED_MS, 0L),
            lastHeartbeatWallMs = prefs.getLong(KEY_LAST_HEARTBEAT_WALL_MS, 0L),
            tamperBlockedCount = prefs.getInt(KEY_TAMPER_BLOCKED_COUNT, 0),
            totalChecksCount = prefs.getLong(KEY_TOTAL_CHECKS_COUNT, 0L),
            unlockPinSaltHex = prefs.getString(KEY_UNLOCK_PIN_SALT, "") ?: "",
            unlockPinHashHex = prefs.getString(KEY_UNLOCK_PIN_HASH, "") ?: "",
            failedPinAttempts = prefs.getInt(KEY_FAILED_PIN_ATTEMPTS, 0),
            pinLockoutUntilElapsedMs = prefs.getLong(KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS, 0L),
            ultraStrictAlarmClock = prefs.getBoolean(KEY_ULTRA_STRICT_ALARM_CLOCK, false)
        )
    }

    override fun lockConfiguration(
        hostname: String,
        intervalSeconds: Int,
        nowWallMs: Long,
        pinSaltHex: String,
        pinHashHex: String,
        ultraStrictAlarmClock: Boolean
    ) {
        val clampedInterval = intervalSeconds.coerceIn(MIN_INTERVAL_SECONDS, MAX_INTERVAL_SECONDS)
        prefs.edit()
            .putString(KEY_HOSTNAME, hostname.trim().lowercase())
            .putInt(KEY_INTERVAL_SECONDS, clampedInterval)
            .putBoolean(KEY_PERMANENTLY_LOCKED, true)
            .putLong(KEY_LOCKED_AT_WALL_MS, nowWallMs)
            .putLong(KEY_PAUSE_END_ELAPSED_MS, 0L)
            .putLong(KEY_PAUSE_END_WALL_MS, 0L)
            .putString(KEY_UNLOCK_PIN_SALT, pinSaltHex)
            .putString(KEY_UNLOCK_PIN_HASH, pinHashHex)
            .putInt(KEY_FAILED_PIN_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS, 0L)
            .putBoolean(KEY_ULTRA_STRICT_ALARM_CLOCK, ultraStrictAlarmClock)
            .commit()
    }

    override fun unlockAndDisableShield() {
        prefs.edit()
            .putBoolean(KEY_PERMANENTLY_LOCKED, false)
            .putLong(KEY_PAUSE_END_ELAPSED_MS, 0L)
            .putLong(KEY_PAUSE_END_WALL_MS, 0L)
            .putString(KEY_UNLOCK_PIN_SALT, "")
            .putString(KEY_UNLOCK_PIN_HASH, "")
            .putInt(KEY_FAILED_PIN_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS, 0L)
            .commit()
    }

    override fun recordFailedPinAttempt(lockoutUntilElapsedMs: Long) {
        val next = prefs.getInt(KEY_FAILED_PIN_ATTEMPTS, 0) + 1
        prefs.edit()
            .putInt(KEY_FAILED_PIN_ATTEMPTS, next)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS, lockoutUntilElapsedMs)
            .commit()
    }

    override fun resetFailedPinAttempts() {
        prefs.edit()
            .putInt(KEY_FAILED_PIN_ATTEMPTS, 0)
            .putLong(KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS, 0L)
            .commit()
    }

    override fun setPauseUntil(endElapsedMs: Long, endWallMs: Long) {
        prefs.edit()
            .putLong(KEY_PAUSE_END_ELAPSED_MS, endElapsedMs)
            .putLong(KEY_PAUSE_END_WALL_MS, endWallMs)
            .commit()
    }

    override fun clearPause() {
        prefs.edit()
            .putLong(KEY_PAUSE_END_ELAPSED_MS, 0L)
            .putLong(KEY_PAUSE_END_WALL_MS, 0L)
            .commit()
    }

    override fun recordHeartbeat(elapsedMs: Long, wallMs: Long, incrementCheckCount: Boolean) {
        val editor = prefs.edit()
            .putLong(KEY_LAST_HEARTBEAT_ELAPSED_MS, elapsedMs)
            .putLong(KEY_LAST_HEARTBEAT_WALL_MS, wallMs)
        if (incrementCheckCount) {
            val next = prefs.getLong(KEY_TOTAL_CHECKS_COUNT, 0L) + 1L
            editor.putLong(KEY_TOTAL_CHECKS_COUNT, next)
        }
        editor.commit()
    }

    override fun incrementTamperBlocked() {
        val next = prefs.getInt(KEY_TAMPER_BLOCKED_COUNT, 0) + 1
        prefs.edit()
            .putInt(KEY_TAMPER_BLOCKED_COUNT, next)
            .commit()
    }

    override fun appendLog(entry: GuardLogEntry) {
        val existing = getLogs().toMutableList()
        existing.add(0, entry)
        val trimmed = existing.take(MAX_LOG_ENTRIES)
        val jsonArray = JSONArray()
        for (item in trimmed) {
            val obj = JSONObject()
            obj.put("t", item.timestampMs)
            obj.put("type", item.type.name)
            obj.put("msg", item.message)
            jsonArray.put(obj)
        }
        prefs.edit()
            .putString(KEY_ACTIVITY_LOG, jsonArray.toString())
            .commit()
    }

    override fun getLogs(): List<GuardLogEntry> {
        val raw = prefs.getString(KEY_ACTIVITY_LOG, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val typeName = obj.optString("type", LogEventType.LOCKED.name)
                    val type = runCatching { LogEventType.valueOf(typeName) }
                        .getOrDefault(LogEventType.LOCKED)
                    add(
                        GuardLogEntry(
                            timestampMs = obj.optLong("t", 0L),
                            type = type,
                            message = obj.optString("msg", "")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val PREFS_NAME = "personalguard_device_prefs"
        const val MIN_INTERVAL_SECONDS = 10
        const val MAX_INTERVAL_SECONDS = 60
        const val DEFAULT_INTERVAL_SECONDS = 30
        const val MIN_PAUSE_MINUTES = 1
        const val MAX_PAUSE_MINUTES = 10
        const val MAX_LOG_ENTRIES = 50

        private const val KEY_HOSTNAME = "locked_hostname"
        private const val KEY_INTERVAL_SECONDS = "interval_seconds"
        private const val KEY_PERMANENTLY_LOCKED = "is_permanently_locked"
        private const val KEY_LOCKED_AT_WALL_MS = "locked_at_wall_ms"
        private const val KEY_PAUSE_END_ELAPSED_MS = "pause_end_elapsed_ms"
        private const val KEY_PAUSE_END_WALL_MS = "pause_end_wall_ms"
        private const val KEY_LAST_HEARTBEAT_ELAPSED_MS = "last_heartbeat_elapsed_ms"
        private const val KEY_LAST_HEARTBEAT_WALL_MS = "last_heartbeat_wall_ms"
        private const val KEY_TAMPER_BLOCKED_COUNT = "tamper_blocked_count"
        private const val KEY_TOTAL_CHECKS_COUNT = "total_checks_count"
        private const val KEY_UNLOCK_PIN_SALT = "unlock_pin_salt_hex"
        private const val KEY_UNLOCK_PIN_HASH = "unlock_pin_hash_hex"
        private const val KEY_FAILED_PIN_ATTEMPTS = "failed_pin_attempts"
        private const val KEY_PIN_LOCKOUT_UNTIL_ELAPSED_MS = "pin_lockout_until_elapsed_ms"
        private const val KEY_ULTRA_STRICT_ALARM_CLOCK = "ultra_strict_alarm_clock"
        private const val KEY_ACTIVITY_LOG = "activity_log_json"
    }
}
