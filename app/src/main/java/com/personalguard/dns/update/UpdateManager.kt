package com.personalguard.dns.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.personalguard.dns.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateCheckResult()
    data object UpToDate : UpdateCheckResult()
    data object NoReleasesYet : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

class UpdateManager(context: Context) {

    private val appContext = context.applicationContext

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "PersonalGuard-Android/${BuildConfig.VERSION_NAME}")
            }

            val status = connection.responseCode
            if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.NoReleasesYet
            }
            if (status !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub API returned HTTP $status")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name", "")
            val parsedVersion = VersionParser.parse(tagName)
                ?: return@withContext UpdateCheckResult.Error("Unrecognized release tag: $tagName")

            if (parsedVersion.toVersionCode() <= BuildConfig.VERSION_CODE) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val assets = json.optJSONArray("assets")
            var apkUrl = ""
            var apkName = "PersonalGuard-$tagName.apk"
            var apkSize = 0L
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkName = name
                        apkUrl = asset.optString("browser_download_url", "")
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }
            }

            if (apkUrl.isBlank()) {
                return@withContext UpdateCheckResult.Error("Release $tagName has no APK attached yet")
            }

            UpdateCheckResult.UpdateAvailable(
                ReleaseInfo(
                    tagName = tagName,
                    versionName = parsedVersion.displayName,
                    versionCode = parsedVersion.toVersionCode(),
                    releaseNotes = json.optString("body", "").ifBlank {
                        "Incremental update $tagName built via GitHub Actions."
                    },
                    apkDownloadUrl = apkUrl,
                    apkFileName = apkName,
                    apkSizeBytes = apkSize
                )
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Unable to check for updates")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        release: ReleaseInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

            val safeName = release.apkFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val partFile = File(updatesDir, "$safeName.part")
            val finalFile = File(updatesDir, safeName)

            connection = (URL(release.apkDownloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "PersonalGuard-Android/${BuildConfig.VERSION_NAME}")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Download failed (HTTP $code)"))
            }

            val totalBytes = connection.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            var downloaded = 0L
            val buffer = ByteArray(16 * 1024)

            connection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                        }
                    }
                    output.flush()
                }
            }

            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            onProgress(1f)
            Result.success(finalFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(): Boolean = appContext.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun createInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
