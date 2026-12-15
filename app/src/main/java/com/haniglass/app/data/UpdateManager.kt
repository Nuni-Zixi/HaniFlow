package com.haniglass.app.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.haniglass.app.BuildConfig
import com.haniglass.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

data class UpdateCheckInfo(
    val channel: UpdateChannel,
    val versionLabel: String,
    val publishedAt: String,
    val notes: String,
    val downloadUrl: String,
    val assetName: String,
    val isZipArtifact: Boolean,
    val useOctetAccept: Boolean,
    val sizeBytes: Long,
    val hasUpdate: Boolean,
    val htmlUrl: String,
    val commitSha: String = "",
)

data class UpdateUiState(
    val isChecking: Boolean = false,
    val isDownloading: Boolean = false,
    val isBackgroundDownload: Boolean = false,
    val downloadProgress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val latestInfo: UpdateCheckInfo? = null,
    val errorMessage: String? = null,
    val needsAuthHint: Boolean = false,
    val readyApkPath: String? = null,
)

/**
 * 在线更新管理器：
 * - 稳定版通道（STABLE）：检测 GitHub Releases 正式发行版并仅拉取非 Debug 安装包；
 * - CI 测试版通道（CI_BETA）：检测 GitHub Actions 最新成功工作流的非 Debug 安装包（优先直连 ci-latest 预发布 APK 或自动解压工作流产物中的非 Debug Release APK）；
 * - 复用应用内网络层（自动兼容内置 Mihomo / Sing-box / HTTP / SOCKS5 代理）与 FileProvider 原生拉起安装。
 */
class UpdateManager(
    private val context: Context,
    private val prefs: AppPrefs,
    private val network: HanimeNetwork,
) {
    companion object {
        private const val REPO_OWNER = "Nuni-Zixi"
        private const val REPO_NAME = "HaniFlow"
        private const val API_BASE = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME"
        const val RELEASES_WEB_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        const val ACTIONS_WEB_URL = "https://github.com/$REPO_OWNER/$REPO_NAME/actions"
        private const val NOTIF_CHANNEL_PROGRESS = "haniflow_update_progress"
        private const val NOTIF_CHANNEL_DONE = "haniflow_update_done"
        private const val NOTIF_ID_UPDATE = 31301
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var activeDownloadJob: Job? = null
    @Volatile
    private var activeVersionLabel: String = ""
    @Volatile
    private var lastNotifMs: Long = 0L

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private fun notificationManager(): NotificationManager? =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun ensureNotificationChannels() {
        val nm = notificationManager() ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (nm.getNotificationChannel(NOTIF_CHANNEL_PROGRESS) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        NOTIF_CHANNEL_PROGRESS,
                        context.getString(R.string.update_notif_channel_name),
                        NotificationManager.IMPORTANCE_LOW,
                    ).apply {
                        setShowBadge(false)
                    },
                )
            }
            if (nm.getNotificationChannel(NOTIF_CHANNEL_DONE) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        NOTIF_CHANNEL_DONE,
                        context.getString(R.string.update_notif_channel_done),
                        NotificationManager.IMPORTANCE_DEFAULT,
                    ),
                )
            }
        }
    }

    private fun postProgressNotification(versionLabel: String, progress: Int, downloaded: Long, total: Long, speed: Long) {
        if (!canPostNotifications()) return
        runCatching {
            ensureNotificationChannels()
            val nm = notificationManager() ?: return
            val dlText = VideoDownloader.formatBytes(downloaded)
            val totText = if (total > 0L) VideoDownloader.formatBytes(total) else "--"
            val spdText = VideoDownloader.formatSpeed(speed)
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, NOTIF_CHANNEL_PROGRESS)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            builder
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(context.getString(R.string.update_notif_downloading_title, versionLabel))
                .setContentText("$progress% · $dlText / $totText · $spdText")
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress.coerceIn(0, 100), total <= 0L)
            nm.notify(NOTIF_ID_UPDATE, builder.build())
        }
    }

    private fun postReadyNotification(versionLabel: String, apkFile: File) {
        if (!canPostNotifications()) return
        runCatching {
            ensureNotificationChannels()
            val nm = notificationManager() ?: return
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pi = PendingIntent.getActivity(context, NOTIF_ID_UPDATE, installIntent, flags)
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(context, NOTIF_CHANNEL_DONE)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(context)
            }
            builder
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(context.getString(R.string.update_notif_ready_title, versionLabel))
                .setContentText(context.getString(R.string.update_notif_ready_text))
                .setAutoCancel(true)
                .setOngoing(false)
                .setContentIntent(pi)
            nm.notify(NOTIF_ID_UPDATE, builder.build())
        }
    }

    private fun cancelUpdateNotification() {
        runCatching { notificationManager()?.cancel(NOTIF_ID_UPDATE) }
    }

    fun moveDownloadToBackground() {
        if (!_state.value.isDownloading) return
        _state.value = _state.value.copy(isBackgroundDownload = true)
        val st = _state.value
        postProgressNotification(
            versionLabel = activeVersionLabel.ifBlank { st.latestInfo?.versionLabel.orEmpty() },
            progress = st.downloadProgress,
            downloaded = st.downloadedBytes,
            total = st.totalBytes,
            speed = st.speedBytesPerSec,
        )
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        cancelUpdateNotification()
        _state.value = _state.value.copy(
            isDownloading = false,
            isBackgroundDownload = false,
            speedBytesPerSec = 0L,
        )
    }

    fun clearResult() {
        _state.value = _state.value.copy(
            latestInfo = null,
            errorMessage = null,
            needsAuthHint = false,
            readyApkPath = null,
        )
    }

    suspend fun checkForUpdate(channel: UpdateChannel = prefs.updateSettings.value.channelEnum): Result<UpdateCheckInfo> =
        withContext(Dispatchers.IO) {
            _state.value = _state.value.copy(
                isChecking = true,
                errorMessage = null,
                needsAuthHint = false,
                readyApkPath = null,
            )
            val result = runCatching {
                when (channel) {
                    UpdateChannel.STABLE -> checkStableRelease()
                    UpdateChannel.CI_BETA -> checkCiWorkflowBuild()
                }
            }
            result.onSuccess { info ->
                _state.value = _state.value.copy(
                    isChecking = false,
                    latestInfo = info,
                    errorMessage = null,
                    needsAuthHint = false,
                )
            }.onFailure { err ->
                val msg = err.message ?: "Check failed"
                val authHint = msg.contains("HTTP 401") || msg.contains("HTTP 403") || msg.contains("HTTP 404")
                _state.value = _state.value.copy(
                    isChecking = false,
                    latestInfo = null,
                    errorMessage = msg,
                    needsAuthHint = authHint,
                )
            }
            result
        }

    fun startDownloadAndInstall(
        info: UpdateCheckInfo,
        inBackground: Boolean = false,
        onNeedPermission: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (_state.value.isDownloading) {
            if (inBackground) moveDownloadToBackground()
            return
        }
        activeDownloadJob?.cancel()
        activeVersionLabel = info.versionLabel
        lastNotifMs = 0L
        activeDownloadJob = scope.launch {
            _state.value = _state.value.copy(
                isDownloading = true,
                isBackgroundDownload = inBackground,
                downloadProgress = 0,
                downloadedBytes = 0L,
                totalBytes = info.sizeBytes.coerceAtLeast(0L),
                speedBytesPerSec = 0L,
                errorMessage = null,
                readyApkPath = null,
            )
            postProgressNotification(info.versionLabel, 0, 0L, info.sizeBytes.coerceAtLeast(0L), 0L)

            runCatching {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                updatesDir.listFiles()?.forEach { runCatching { it.delete() } }

                val rawFileName = if (info.isZipArtifact) "update_artifact.zip" else "update_release.apk"
                val rawFile = File(updatesDir, rawFileName)

                downloadFileWithProgress(
                    url = info.downloadUrl,
                    useOctetAccept = info.useOctetAccept,
                    expectedSize = info.sizeBytes,
                    targetFile = rawFile,
                )

                val apkFile = if (info.isZipArtifact) {
                    extractNonDebugApkFromZip(rawFile, updatesDir).also {
                        runCatching { rawFile.delete() }
                    }
                } else {
                    rawFile
                }

                require(apkFile.exists() && apkFile.length() > 100_000L) {
                    "Downloaded APK is invalid or empty"
                }

                _state.value = _state.value.copy(
                    isDownloading = false,
                    isBackgroundDownload = false,
                    downloadProgress = 100,
                    speedBytesPerSec = 0L,
                    readyApkPath = apkFile.absolutePath,
                )

                postReadyNotification(info.versionLabel, apkFile)
                withContext(Dispatchers.Main) {
                    launchApkInstaller(apkFile, onNeedPermission)
                }
            }.onFailure { err ->
                cancelUpdateNotification()
                if (err is kotlinx.coroutines.CancellationException) {
                    _state.value = _state.value.copy(
                        isDownloading = false,
                        isBackgroundDownload = false,
                        speedBytesPerSec = 0L,
                    )
                } else {
                    val msg = err.message ?: "Download failed"
                    val authHint = msg.contains("HTTP 401") || msg.contains("HTTP 403") || msg.contains("HTTP 404")
                    _state.value = _state.value.copy(
                        isDownloading = false,
                        isBackgroundDownload = false,
                        speedBytesPerSec = 0L,
                        errorMessage = msg,
                        needsAuthHint = authHint,
                    )
                    withContext(Dispatchers.Main) { onError(msg) }
                }
            }
            activeDownloadJob = null
        }
    }

    fun installReadyApk(onNeedPermission: () -> Unit): Boolean {
        val path = _state.value.readyApkPath ?: return false
        val file = File(path)
        if (!file.exists()) return false
        launchApkInstaller(file, onNeedPermission)
        return true
    }

    private fun launchApkInstaller(apkFile: File, onNeedPermission: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            onNeedPermission()
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(settingsIntent) }
            return
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    private fun buildGithubRequest(url: String, accept: String = "application/vnd.github+json"): Request {
        val token = prefs.updateSettings.value.githubToken.trim()
        val rb = Request.Builder()
            .url(url)
            .header("Accept", accept)
            .header("User-Agent", "HaniFlow-Updater/${BuildConfig.VERSION_NAME}")
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (token.isNotBlank()) {
            rb.header("Authorization", "Bearer $token")
        }
        return rb.build()
    }

    private fun fetchGithubJson(url: String): String {
        val req = buildGithubRequest(url)
        network.okHttpClient().newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("GitHub API HTTP ${resp.code}")
            }
            return resp.body?.string().orEmpty()
        }
    }

    /**
     * 稳定版通道：检查 GitHub Releases 最新正式版本（排除 pre-release 与 ci-latest），仅匹配非 Debug 的 Release APK。
     */
    private fun checkStableRelease(): UpdateCheckInfo {
        val relJson = runCatching {
            JSONObject(fetchGithubJson("$API_BASE/releases/latest"))
        }.getOrElse {
            val arr = JSONArray(fetchGithubJson("$API_BASE/releases?per_page=15"))
            var picked: JSONObject? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val tag = obj.optString("tag_name")
                if (!obj.optBoolean("draft", false) &&
                    !obj.optBoolean("prerelease", false) &&
                    !tag.equals("ci-latest", ignoreCase = true)
                ) {
                    picked = obj
                    break
                }
            }
            picked ?: error("NO_STABLE_RELEASE")
        }

        val tag = relJson.optString("tag_name").ifBlank { relJson.optString("name") }
        val publishedAt = relJson.optString("published_at").take(10)
        val notes = relJson.optString("body").trim().take(240)
        val htmlUrl = relJson.optString("html_url").ifBlank { RELEASES_WEB_URL }
        val assets = relJson.optJSONArray("assets") ?: JSONArray()
        val chosenAsset = pickNonDebugApkAsset(assets)
            ?: error("No non-debug Release APK found in $tag")

        val hasToken = prefs.updateSettings.value.githubToken.isNotBlank()
        val dlUrl = if (hasToken) {
            chosenAsset.optString("url").ifBlank { chosenAsset.optString("browser_download_url") }
        } else {
            chosenAsset.optString("browser_download_url").ifBlank { chosenAsset.optString("url") }
        }
        val assetName = chosenAsset.optString("name")
        val sizeBytes = chosenAsset.optLong("size", 0L)
        val hasUpdate = compareSemVer(tag, BuildConfig.VERSION_NAME) > 0

        return UpdateCheckInfo(
            channel = UpdateChannel.STABLE,
            versionLabel = tag,
            publishedAt = publishedAt,
            notes = notes,
            downloadUrl = dlUrl,
            assetName = assetName,
            isZipArtifact = false,
            useOctetAccept = hasToken && dlUrl.contains("api.github.com"),
            sizeBytes = sizeBytes,
            hasUpdate = hasUpdate,
            htmlUrl = htmlUrl,
        )
    }

    /**
     * CI 测试版通道：检测最新成功的 GitHub Actions 工作流构建，拉取其中的非 Debug（Release）安装包。
     * - 若已配置 Token，可直接经 Actions Artifacts API 下载并自动解压其中的非 Debug APK；
     * - 同时自动兼容工作流同步发布的 ci-latest 预发布直链非 Debug APK。
     */
    private fun checkCiWorkflowBuild(): UpdateCheckInfo {
        val hasToken = prefs.updateSettings.value.githubToken.isNotBlank()

        // 1. 拉取最新成功运行的 GitHub Actions workflow run
        val runsJson = runCatching {
            JSONObject(fetchGithubJson("$API_BASE/actions/runs?branch=main&status=success&per_page=1"))
        }.getOrNull()

        val latestRun = runsJson?.optJSONArray("workflow_runs")?.optJSONObject(0)
        if (latestRun != null) {
            val runId = latestRun.optLong("id", 0L)
            val runNumber = latestRun.optInt("run_number", 0)
            val sha = latestRun.optString("head_sha").take(7)
            val createdAt = latestRun.optString("created_at").take(10)
            val commitMsg = latestRun.optJSONObject("head_commit")?.optString("message").orEmpty()
                .lineSequence().firstOrNull().orEmpty().take(180)
            val htmlUrl = latestRun.optString("html_url").ifBlank { ACTIONS_WEB_URL }
            val hasUpdate = sha.isNotBlank() && !sha.equals(BuildConfig.GIT_SHA, ignoreCase = true)

            // 优先查 ci-latest 直链非 Debug APK（无需额外解压且免 Token 下载）
            val ciRelease = runCatching {
                JSONObject(fetchGithubJson("$API_BASE/releases/tags/ci-latest"))
            }.getOrNull()
            val ciDirectAsset = ciRelease?.optJSONArray("assets")?.let(::pickNonDebugApkAsset)
            if (ciDirectAsset != null && (!hasToken || ciDirectAsset.optString("name").contains(sha, ignoreCase = true))) {
                val dlUrl = if (hasToken) {
                    ciDirectAsset.optString("url").ifBlank { ciDirectAsset.optString("browser_download_url") }
                } else {
                    ciDirectAsset.optString("browser_download_url").ifBlank { ciDirectAsset.optString("url") }
                }
                return UpdateCheckInfo(
                    channel = UpdateChannel.CI_BETA,
                    versionLabel = "CI #$runNumber ($sha)",
                    publishedAt = createdAt,
                    notes = commitMsg,
                    downloadUrl = dlUrl,
                    assetName = ciDirectAsset.optString("name"),
                    isZipArtifact = false,
                    useOctetAccept = hasToken && dlUrl.contains("api.github.com"),
                    sizeBytes = ciDirectAsset.optLong("size", 0L),
                    hasUpdate = hasUpdate,
                    htmlUrl = htmlUrl,
                    commitSha = sha,
                )
            }

            // 否则直接读取该次工作流的 Artifact 列表（优先 HaniFlow-Release-APK，回退 HaniFlow-APKs 并仅解压非 Debug APK）
            val artifactsJson = JSONObject(fetchGithubJson("$API_BASE/actions/runs/$runId/artifacts"))
            val artifacts = artifactsJson.optJSONArray("artifacts") ?: JSONArray()
            var releaseOnlyArt: JSONObject? = null
            var bundleArt: JSONObject? = null
            for (i in 0 until artifacts.length()) {
                val a = artifacts.optJSONObject(i) ?: continue
                if (a.optBoolean("expired", false)) continue
                val name = a.optString("name")
                if (name.contains("Release", ignoreCase = true)) {
                    releaseOnlyArt = a
                } else if (name.contains("APK", ignoreCase = true)) {
                    bundleArt = a
                }
            }
            val chosenArt = releaseOnlyArt ?: bundleArt ?: error("No non-expired APK artifact found in CI #$runNumber")
            val archiveUrl = chosenArt.optString("archive_download_url")
            return UpdateCheckInfo(
                channel = UpdateChannel.CI_BETA,
                versionLabel = "CI #$runNumber ($sha)",
                publishedAt = createdAt,
                notes = commitMsg,
                downloadUrl = archiveUrl,
                assetName = "${chosenArt.optString("name")}.zip",
                isZipArtifact = true,
                useOctetAccept = false,
                sizeBytes = chosenArt.optLong("size_in_bytes", 0L),
                hasUpdate = hasUpdate,
                htmlUrl = htmlUrl,
                commitSha = sha,
            )
        }

        // 2. 若 Actions API 无权限/失败，尝试直接读取 ci-latest 预发布版
        val ciRelease = JSONObject(fetchGithubJson("$API_BASE/releases/tags/ci-latest"))
        val asset = pickNonDebugApkAsset(ciRelease.optJSONArray("assets") ?: JSONArray())
            ?: error("No non-debug CI APK found")
        val name = ciRelease.optString("name").ifBlank { "CI Beta" }
        val dlUrl = if (hasToken) {
            asset.optString("url").ifBlank { asset.optString("browser_download_url") }
        } else {
            asset.optString("browser_download_url").ifBlank { asset.optString("url") }
        }
        return UpdateCheckInfo(
            channel = UpdateChannel.CI_BETA,
            versionLabel = name,
            publishedAt = ciRelease.optString("published_at").take(10),
            notes = ciRelease.optString("body").trim().take(200),
            downloadUrl = dlUrl,
            assetName = asset.optString("name"),
            isZipArtifact = false,
            useOctetAccept = hasToken && dlUrl.contains("api.github.com"),
            sizeBytes = asset.optLong("size", 0L),
            hasUpdate = !asset.optString("name").contains(BuildConfig.GIT_SHA, ignoreCase = true),
            htmlUrl = ciRelease.optString("html_url").ifBlank { ACTIONS_WEB_URL },
        )
    }

    private fun pickNonDebugApkAsset(assets: JSONArray): JSONObject? {
        val preferredAbi = Build.SUPPORTED_ABIS.firstOrNull {
            it.equals("arm64-v8a", ignoreCase = true) || it.equals("armeabi-v7a", ignoreCase = true)
        } ?: "arm64-v8a"
        var abiRelease: JSONObject? = null
        var abiAny: JSONObject? = null
        var anyRelease: JSONObject? = null
        var fallbackApk: JSONObject? = null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            if (name.contains("debug", ignoreCase = true)) continue
            val matchesAbi = name.contains(preferredAbi, ignoreCase = true)
            val isRelease = name.contains("release", ignoreCase = true)
            if (matchesAbi && isRelease) {
                abiRelease = a
                break
            }
            if (matchesAbi && abiAny == null) abiAny = a
            if (isRelease && anyRelease == null) anyRelease = a
            if (fallbackApk == null) fallbackApk = a
        }
        return abiRelease ?: abiAny ?: anyRelease ?: fallbackApk
    }

    private suspend fun downloadFileWithProgress(
        url: String,
        useOctetAccept: Boolean,
        expectedSize: Long,
        targetFile: File,
    ) {
        val accept = if (useOctetAccept) "application/octet-stream" else "*/*"
        val req = buildGithubRequest(url, accept = accept)
        network.okHttpClient().newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("Download HTTP ${resp.code}")
            }
            val body = resp.body ?: error("Empty download response")
            val total = body.contentLength().takeIf { it > 0L } ?: expectedSize
            var downloaded = 0L
            var lastMs = System.currentTimeMillis()
            var lastBytes = 0L
            var smoothedSpeed = 0L

            FileOutputStream(targetFile).use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read == -1) break
                        out.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val elapsed = now - lastMs
                        if (elapsed >= 280L) {
                            val inst = ((downloaded - lastBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                            smoothedSpeed = if (smoothedSpeed == 0L) inst else (smoothedSpeed * 3L + inst * 2L) / 5L
                            lastMs = now
                            lastBytes = downloaded
                            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                            _state.value = _state.value.copy(
                                downloadProgress = pct,
                                downloadedBytes = downloaded,
                                totalBytes = total,
                                speedBytesPerSec = smoothedSpeed,
                            )
                            if (now - lastNotifMs >= 650L) {
                                lastNotifMs = now
                                postProgressNotification(activeVersionLabel, pct, downloaded, total, smoothedSpeed)
                            }
                        }
                    }
                    out.flush()
                }
            }
        }
    }

    /**
     * 从 GitHub Actions 产物 ZIP 中精确提取非 Debug 的 Release APK（自动跳过所有 debug APK）。
     */
    private fun extractNonDebugApkFromZip(zipFile: File, destDir: File): File {
        val preferredAbi = Build.SUPPORTED_ABIS.firstOrNull {
            it.equals("arm64-v8a", ignoreCase = true) || it.equals("armeabi-v7a", ignoreCase = true)
        } ?: "arm64-v8a"
        var extracted: File? = null
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val name = entry.name.substringAfterLast('/')
                val isNonDebugApk = !entry.isDirectory &&
                    name.endsWith(".apk", ignoreCase = true) &&
                    !name.contains("debug", ignoreCase = true)
                if (isNonDebugApk) {
                    val matchesAbi = name.contains(preferredAbi, ignoreCase = true)
                    if (extracted == null || matchesAbi) {
                        val outFile = File(destDir, name)
                        FileOutputStream(outFile).use { out ->
                            zis.copyTo(out, 32 * 1024)
                        }
                        extracted = outFile
                        if (matchesAbi && name.contains("release", ignoreCase = true)) break
                    }
                }
                zis.closeEntry()
            }
        }
        return extracted ?: error("No non-debug Release APK found inside CI artifact zip")
    }

    private fun compareSemVer(remoteRaw: String, localRaw: String): Int {
        fun parseNums(s: String): List<Int> =
            s.trim().removePrefix("v").removePrefix("V")
                .substringBefore('-')
                .split('.')
                .mapNotNull { it.toIntOrNull() }
        val r = parseNums(remoteRaw)
        val l = parseNums(localRaw)
        if (r.isEmpty()) return 0
        val maxLen = maxOf(r.size, l.size)
        for (i in 0 until maxLen) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv != lv) return rv.compareTo(lv)
        }
        return 0
    }
}
