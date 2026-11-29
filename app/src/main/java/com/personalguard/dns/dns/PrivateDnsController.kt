package com.personalguard.dns.dns

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

class PrivateDnsController(context: Context) : PrivateDnsGateway {

    private val appContext = context.applicationContext

    override fun hasWriteSecureSettings(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun readCurrentState(): PrivateDnsState {
        return try {
            val resolver = appContext.contentResolver
            val mode = Settings.Global.getString(resolver, SETTING_PRIVATE_DNS_MODE) ?: ""
            val specifier = Settings.Global.getString(resolver, SETTING_PRIVATE_DNS_SPECIFIER) ?: ""
            PrivateDnsState(mode = mode, specifier = specifier)
        } catch (_: Exception) {
            PrivateDnsState(mode = "", specifier = "")
        }
    }

    override fun enforceHostname(hostname: String): EnforcementOutcome {
        if (!hasWriteSecureSettings()) return EnforcementOutcome.PERMISSION_DENIED
        val normalized = DnsValidator.normalize(hostname)
        val current = readCurrentState()
        if (current.matchesLocked(normalized)) {
            return EnforcementOutcome.ALREADY_COMPLIANT
        }
        return try {
            val resolver = appContext.contentResolver
            val specOk = Settings.Global.putString(resolver, SETTING_PRIVATE_DNS_SPECIFIER, normalized)
            val modeOk = Settings.Global.putString(
                resolver,
                SETTING_PRIVATE_DNS_MODE,
                PrivateDnsState.MODE_HOSTNAME
            )
            if (specOk && modeOk) EnforcementOutcome.RESTORED else EnforcementOutcome.WRITE_FAILED
        } catch (_: SecurityException) {
            EnforcementOutcome.PERMISSION_DENIED
        } catch (_: Exception) {
            EnforcementOutcome.WRITE_FAILED
        }
    }

    override fun disablePrivateDns(): Boolean {
        if (!hasWriteSecureSettings()) return false
        return try {
            Settings.Global.putString(
                appContext.contentResolver,
                SETTING_PRIVATE_DNS_MODE,
                PrivateDnsState.MODE_OFF
            )
        } catch (_: Exception) {
            false
        }
    }

    suspend fun testDotConnectivity(hostname: String): DotTestResult = withContext(Dispatchers.IO) {
        val normalized = DnsValidator.normalize(hostname)
        if (!DnsValidator.isValidHostname(normalized)) {
            return@withContext DotTestResult.Failure("Invalid DNS hostname format")
        }
        val startMs = System.currentTimeMillis()
        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = factory.createSocket() as SSLSocket
            socket.connect(InetSocketAddress(normalized, DOT_PORT), CONNECT_TIMEOUT_MS)
            socket.soTimeout = CONNECT_TIMEOUT_MS
            socket.startHandshake()
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            DotTestResult.Success(latencyMs = latency)
        } catch (e: Exception) {
            DotTestResult.Failure(e.message ?: "Could not reach $normalized on TLS port $DOT_PORT")
        } finally {
            runCatching { socket?.close() }
        }
    }

    companion object {
        const val SETTING_PRIVATE_DNS_MODE = "private_dns_mode"
        const val SETTING_PRIVATE_DNS_SPECIFIER = "private_dns_specifier"
        const val ADB_GRANT_COMMAND =
            "adb shell pm grant com.personalguard.dns android.permission.WRITE_SECURE_SETTINGS"
        private const val DOT_PORT = 853
        private const val CONNECT_TIMEOUT_MS = 4500
    }
}
