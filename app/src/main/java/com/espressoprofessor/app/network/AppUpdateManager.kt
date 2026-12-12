package com.espressoprofessor.app.network

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.espressoprofessor.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class AppReleaseInfo(
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val sha256Digest: String? = null
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppReleaseInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(val bytesRead: Long, val totalBytes: Long) : ApkDownloadState
    data class ReadyToInstall(val apkFile: File) : ApkDownloadState
    data class Error(val message: String) : ApkDownloadState
}

object ReleaseVersionMatcher {

    private val buildTagRegex = Regex("^build-(\\d+)$", RegexOption.IGNORE_CASE)
    private val semverRegex = Regex("^v?(\\d+)\\.(\\d+)(?:\\.(\\d+))?(?:[-+].*)?$")

    private val json = Json {
        ignoreUnknownKeys = true
    }

    fun isRemoteNewer(
        remoteTag: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        val trimmedTag = remoteTag.trim()
        buildTagRegex.matchEntire(trimmedTag)?.let { match ->
            val remoteBuild = match.groupValues[1].toIntOrNull() ?: return false
            return remoteBuild > currentVersionCode
        }

        val remoteSemver = parseSemver(trimmedTag) ?: return false
        val currentSemver = parseSemver(currentVersionName.trim()) ?: return false

        for (i in 0 until 3) {
            if (remoteSemver[i] != currentSemver[i]) {
                return remoteSemver[i] > currentSemver[i]
            }
        }
        return false
    }

    fun parseReleaseJson(rawJson: String): AppReleaseInfo? {
        val dto = json.decodeFromString<GitHubReleaseDto>(rawJson)
        if (dto.draft || dto.prerelease) return null

        val validApkAssets = dto.assets.filter { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                asset.browserDownloadUrl.isNotBlank()
        }
        val selectedAsset = validApkAssets.firstOrNull {
            it.name.endsWith("-release.apk", ignoreCase = true)
        } ?: validApkAssets.firstOrNull() ?: return null

        return AppReleaseInfo(
            tagName = dto.tagName.trim(),
            title = dto.name?.trim()?.takeIf { it.isNotEmpty() } ?: dto.tagName.trim(),
            releaseNotes = dto.body.orEmpty().trim(),
            htmlUrl = dto.htmlUrl.trim(),
            apkDownloadUrl = selectedAsset.browserDownloadUrl.trim(),
            apkFileName = selectedAsset.name.trim(),
            apkSizeBytes = selectedAsset.size.coerceAtLeast(0L),
            sha256Digest = selectedAsset.digest?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    private fun parseSemver(value: String): List<Int>? {
        val match = semverRegex.matchEntire(value) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
        return listOf(major, minor, patch)
    }
}

class AppUpdateManager(
    context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val appContext = context.applicationContext

    private val updatesDir: File
        get() = File(appContext.cacheDir, APK_UPDATES_DIR).apply { mkdirs() }

    suspend fun checkForUpdate(
        repo: String = BuildConfig.GITHUB_REPO,
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        val request = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", USER_AGENT)
            .get()
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (ioe: IOException) {
            return@withContext UpdateCheckResult.Error(
                ioe.message ?: "Keine Verbindung zu GitHub."
            )
        }

        response.use { resp ->
            if (resp.code == 404) {
                return@withContext UpdateCheckResult.UpToDate
            }
            if (!resp.isSuccessful) {
                return@withContext UpdateCheckResult.Error(
                    "GitHub-Abfrage fehlgeschlagen (HTTP ${resp.code})."
                )
            }

            val body = resp.body?.string().orEmpty()
            val release = runCatching {
                ReleaseVersionMatcher.parseReleaseJson(body)
            }.getOrElse { err ->
                return@withContext UpdateCheckResult.Error(
                    "Release-Antwort ungültig: ${err.message ?: "Unbekannt"}"
                )
            } ?: return@withContext UpdateCheckResult.UpToDate

            return@withContext if (
                ReleaseVersionMatcher.isRemoteNewer(
                    remoteTag = release.tagName,
                    currentVersionCode = currentVersionCode,
                    currentVersionName = currentVersionName
                )
            ) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate
            }
        }
    }

    fun downloadApk(release: AppReleaseInfo): Flow<ApkDownloadState> = flow {
        val safeName = release.apkFileName
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "update.apk" }
        val finalFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")
        if (partFile.exists()) partFile.delete()
        if (finalFile.exists()) finalFile.delete()

        emit(ApkDownloadState.Downloading(0L, release.apkSizeBytes))

        val request = Request.Builder()
            .url(release.apkDownloadUrl)
            .addHeader("User-Agent", USER_AGENT)
            .get()
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (ioe: IOException) {
            emit(ApkDownloadState.Error("Download fehlgeschlagen: ${ioe.message ?: "Netzwerkfehler"}"))
            return@flow
        }

        try {
            response.use { resp ->
                if (!resp.isSuccessful) {
                    emit(ApkDownloadState.Error("Download fehlgeschlagen (HTTP ${resp.code})."))
                    return@flow
                }
                val body = resp.body ?: run {
                    emit(ApkDownloadState.Error("Leere Server-Antwort beim Download."))
                    return@flow
                }

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: release.apkSizeBytes
                val expectedSha256 = release.sha256Digest
                    ?.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(':')
                    ?.lowercase()
                val digest = if (expectedSha256 != null) {
                    MessageDigest.getInstance("SHA-256")
                } else {
                    null
                }

                var bytesReadTotal = 0L
                var lastEmitTime = 0L

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            digest?.update(buffer, 0, read)
                            bytesReadTotal += read

                            val now = System.currentTimeMillis()
                            if (now - lastEmitTime >= 100L) {
                                lastEmitTime = now
                                emit(ApkDownloadState.Downloading(bytesReadTotal, totalBytes))
                            }
                        }
                    }
                }

                if (expectedSha256 != null && digest != null) {
                    val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actualSha256 != expectedSha256) {
                        partFile.delete()
                        emit(ApkDownloadState.Error("SHA-256 Prüfsumme der APK stimmt nicht überein."))
                        return@flow
                    }
                }

                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }
                emit(ApkDownloadState.ReadyToInstall(finalFile))
            }
        } catch (t: Throwable) {
            partFile.delete()
            finalFile.delete()
            if (t is kotlinx.coroutines.CancellationException) throw t
            emit(ApkDownloadState.Error("Download abgebrochen: ${t.message ?: "Unbekannter Fehler"}"))
        }
    }.flowOn(Dispatchers.IO)

    fun canRequestPackageInstalls(): Boolean =
        appContext.packageManager.canRequestPackageInstalls()

    fun createUnknownSourcesSettingsIntent(): Intent =
        Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun createInstallApkIntent(apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun clearOldDownloadedApks() {
        updatesDir.listFiles()?.forEach { it.delete() }
    }

    companion object {
        const val APK_UPDATES_DIR = "apk_updates"
        private const val USER_AGENT = "Espresso-Professor-Android"
    }
}

@Serializable
private data class GitHubReleaseDto(
    @SerialName("tag_name")
    val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @SerialName("html_url")
    val htmlUrl: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GitHubReleaseAssetDto> = emptyList()
)

@Serializable
private data class GitHubReleaseAssetDto(
    val name: String = "",
    val size: Long = 0L,
    val digest: String? = null,
    @SerialName("browser_download_url")
    val browserDownloadUrl: String = ""
)
