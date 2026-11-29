package com.personalguard.dns.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class OemGuidance(
    val brandLabel: String,
    val buttonLabel: String,
    val instructions: String,
    val isAggressiveOem: Boolean
)

enum class HibernationStatus {
    UNKNOWN,
    DISABLED_OR_EXEMPT,
    ENABLED_NEEDS_DISABLE
}

object OemHelper {

    fun getOemGuidance(manufacturer: String = Build.MANUFACTURER ?: ""): OemGuidance {
        val m = manufacturer.lowercase()
        return when {
            m.contains("honor") -> OemGuidance(
                brandLabel = "Honor (MagicOS)",
                buttonLabel = "Open Honor App Launch",
                instructions = "In App launch, turn OFF 'Manage automatically' for PersonalGuard, then turn ON Auto-launch, Secondary launch, and Run in background. Also lock PersonalGuard in Recents (swipe down on its card).",
                isAggressiveOem = true
            )
            m.contains("huawei") -> OemGuidance(
                brandLabel = "Huawei (EMUI)",
                buttonLabel = "Open App Launch",
                instructions = "In App launch, switch PersonalGuard to 'Manage manually' and enable Auto-launch, Secondary launch, and Run in background.",
                isAggressiveOem = true
            )
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") -> OemGuidance(
                brandLabel = "Xiaomi (HyperOS / MIUI)",
                buttonLabel = "Open Autostart / App Info",
                instructions = "Enable 'Background autostart' and set Battery saver to 'No restrictions' for PersonalGuard.",
                isAggressiveOem = true
            )
            m.contains("samsung") -> OemGuidance(
                brandLabel = "Samsung (One UI)",
                buttonLabel = "Open App Info",
                instructions = "Set Battery to 'Unrestricted' and add PersonalGuard to 'Never auto sleeping apps' under Device Care → Battery.",
                isAggressiveOem = true
            )
            m.contains("oneplus") || m.contains("oppo") || m.contains("realme") -> OemGuidance(
                brandLabel = "OnePlus / Oppo / Realme",
                buttonLabel = "Open App Info",
                instructions = "Enable 'Allow background activity' and 'Allow auto-launch' in Battery usage settings.",
                isAggressiveOem = true
            )
            m.contains("vivo") || m.contains("iqoo") -> OemGuidance(
                brandLabel = "Vivo / iQOO",
                buttonLabel = "Open App Info",
                instructions = "Allow Autostart and 'High background power consumption' for PersonalGuard.",
                isAggressiveOem = true
            )
            else -> OemGuidance(
                brandLabel = manufacturer.ifBlank { "Android" },
                buttonLabel = "Open App Info",
                instructions = "Ensure Battery is set to Unrestricted and 'Pause app activity if unused' is turned off.",
                isAggressiveOem = false
            )
        }
    }

    fun openOemBackgroundSettings(context: Context) {
        val m = (Build.MANUFACTURER ?: "").lowercase()
        val candidateIntents = buildList {
            if (m.contains("honor") || m.contains("huawei")) {
                add(
                    Intent().setComponent(
                        ComponentName(
                            "com.hihonor.systemmanager",
                            "com.hihonor.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                        )
                    )
                )
                add(
                    Intent().setComponent(
                        ComponentName(
                            "com.hihonor.systemmanager",
                            "com.hihonor.systemmanager.appcontrol.activity.StartupAppControlActivity"
                        )
                    )
                )
                add(
                    Intent().setComponent(
                        ComponentName(
                            "com.huawei.systemmanager",
                            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"
                        )
                    )
                )
                add(
                    Intent().setComponent(
                        ComponentName(
                            "com.huawei.systemmanager",
                            "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"
                        )
                    )
                )
            } else if (m.contains("xiaomi") || m.contains("redmi") || m.contains("poco")) {
                add(
                    Intent().setComponent(
                        ComponentName(
                            "com.miui.securitycenter",
                            "com.miui.permcenter.autostart.AutoStartManagementActivity"
                        )
                    )
                )
            }
            add(createAppDetailsIntent(context))
        }

        for (intent in candidateIntents) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching {
                context.packageManager.resolveActivity(intent, 0) != null
            }.getOrDefault(false)
            if (resolved) {
                val launched = runCatching { context.startActivity(intent) }.isSuccess
                if (launched) return
            }
        }
        runCatching { context.startActivity(createAppDetailsIntent(context)) }
    }

    fun createAppDetailsIntent(context: Context): Intent {
        return Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun openUnusedAppRestrictionsSettings(context: Context) {
        val intent = runCatching {
            IntentCompat.createManageUnusedAppRestrictionsIntent(context, context.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }.getOrElse { createAppDetailsIntent(context) }

        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(createAppDetailsIntent(context)) }
        }
    }

    suspend fun checkHibernationStatus(context: Context): HibernationStatus = withContext(Dispatchers.IO) {
        try {
            val status = PackageManagerCompat.getUnusedAppRestrictionsStatus(context.applicationContext).get()
            when (status) {
                UnusedAppRestrictionsConstants.DISABLED,
                UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE -> HibernationStatus.DISABLED_OR_EXEMPT
                UnusedAppRestrictionsConstants.API_30_BACKPORT,
                UnusedAppRestrictionsConstants.API_30,
                UnusedAppRestrictionsConstants.API_31 -> HibernationStatus.ENABLED_NEEDS_DISABLE
                else -> HibernationStatus.UNKNOWN
            }
        } catch (_: Exception) {
            HibernationStatus.UNKNOWN
        }
    }
}
