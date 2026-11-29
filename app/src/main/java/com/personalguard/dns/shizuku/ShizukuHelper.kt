package com.personalguard.dns.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.personalguard.dns.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import rikka.shizuku.Shizuku
import kotlin.coroutines.resume

enum class ShizukuStatus {
    NOT_INSTALLED,
    INSTALLED_NOT_RUNNING,
    RUNNING_NEEDS_PERMISSION,
    READY
}

object ShizukuHelper {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val REQUEST_CODE_SHIZUKU = 4001

    fun getStatus(context: Context): ShizukuStatus {
        val installed = isShizukuInstalled(context)
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            return if (installed) ShizukuStatus.INSTALLED_NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(true)
        if (preV11) return ShizukuStatus.INSTALLED_NOT_RUNNING

        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        return if (granted) ShizukuStatus.READY else ShizukuStatus.RUNNING_NEEDS_PERMISSION
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return try {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun requestShizukuPermission() {
        runCatching {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE_SHIZUKU)
            }
        }
    }

    suspend fun grantWriteSecureSettings(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (getStatus(appContext) != ShizukuStatus.READY) {
            return@withContext Result.failure(IllegalStateException("Shizuku is not running or not authorized"))
        }

        val userServiceArgs = Shizuku.UserServiceArgs(
            ComponentName(appContext.packageName, ShizukuGrantService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_grant")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)

        try {
            withTimeout(10_000L) {
                suspendCancellableCoroutine<Result<Unit>> { cont ->
                    val connection = object : ServiceConnection {
                        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                            val result = try {
                                if (binder == null || !binder.pingBinder()) {
                                    Result.failure(IllegalStateException("Shizuku binder disconnected"))
                                } else {
                                    val service = IShizukuGrantService.Stub.asInterface(binder)
                                    val exitCode = service.grantWriteSecureSettings(appContext.packageName)
                                    if (exitCode == 0) {
                                        Result.success(Unit)
                                    } else {
                                        Result.failure(
                                            IllegalStateException("pm grant failed with exit code $exitCode")
                                        )
                                    }
                                }
                            } catch (e: Exception) {
                                Result.failure(e)
                            } finally {
                                runCatching { Shizuku.unbindUserService(userServiceArgs, this, true) }
                            }
                            if (cont.isActive) {
                                cont.resume(result)
                            }
                        }

                        override fun onServiceDisconnected(name: ComponentName?) {
                            if (cont.isActive) {
                                cont.resume(Result.failure(IllegalStateException("Shizuku service disconnected")))
                            }
                        }
                    }

                    cont.invokeOnCancellation {
                        runCatching { Shizuku.unbindUserService(userServiceArgs, connection, true) }
                    }

                    try {
                        Shizuku.bindUserService(userServiceArgs, connection)
                    } catch (e: Exception) {
                        if (cont.isActive) {
                            cont.resume(Result.failure(e))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
