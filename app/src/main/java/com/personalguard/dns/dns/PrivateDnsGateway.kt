package com.personalguard.dns.dns

data class PrivateDnsState(
    val mode: String,
    val specifier: String
) {
    fun matchesLocked(hostname: String): Boolean {
        return mode == MODE_HOSTNAME && specifier.equals(hostname, ignoreCase = true)
    }

    val displayMode: String
        get() = when (mode) {
            MODE_HOSTNAME -> "Private DNS (Locked)"
            MODE_OPPORTUNISTIC -> "Automatic"
            MODE_OFF -> "Off"
            else -> mode.ifBlank { "Automatic" }
        }

    companion object {
        const val MODE_OFF = "off"
        const val MODE_OPPORTUNISTIC = "opportunistic"
        const val MODE_HOSTNAME = "hostname"
    }
}

enum class EnforcementOutcome {
    ALREADY_COMPLIANT,
    RESTORED,
    PERMISSION_DENIED,
    WRITE_FAILED
}

sealed class DotTestResult {
    data class Success(val latencyMs: Long) : DotTestResult()
    data class Failure(val reason: String) : DotTestResult()
}

interface PrivateDnsGateway {
    fun hasWriteSecureSettings(): Boolean
    fun readCurrentState(): PrivateDnsState
    fun enforceHostname(hostname: String): EnforcementOutcome
    fun disablePrivateDns(): Boolean
}
