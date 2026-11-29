package com.personalguard.dns.shizuku

import androidx.annotation.Keep
import kotlin.system.exitProcess

@Keep
class ShizukuGrantService : IShizukuGrantService.Stub() {

    override fun destroy() {
        exitProcess(0)
    }

    override fun grantWriteSecureSettings(packageName: String?): Int {
        if (packageName.isNullOrBlank()) return -1
        return try {
            val process = ProcessBuilder(
                "pm",
                "grant",
                packageName,
                "android.permission.WRITE_SECURE_SETTINGS"
            ).redirectErrorStream(true).start()
            process.waitFor()
        } catch (_: Exception) {
            -2
        }
    }
}
