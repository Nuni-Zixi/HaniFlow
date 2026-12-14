package com.haniglass.app.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * 轻量级视频下载管理器：
 * - 支持按分辨率选择下载；
 * - 支持自定义 SAF 下载目录（OpenDocumentTree）或默认 Movies/HaniFlow 目录；
 * - 携带站点 Referer + User-Agent + Cookie 防盗链，实时反馈进度，支持取消/删除/离线 MPV 播放。
 */
class VideoDownloader(
    private val context: Context,
    private val prefs: AppPrefs,
    private val network: HanimeNetwork,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloads = MutableStateFlow(loadRecords())
    val downloads: StateFlow<List<DownloadRecord>> = _downloads.asStateFlow()

    fun startDownload(
        videoCode: String,
        title: String,
        coverUrl: String,
        stream: VideoStream,
    ): DownloadRecord {
        val id = "${videoCode}_${stream.quality}_${System.currentTimeMillis()}"
        val safeTitle = title
            .replace(Regex("""[\\/:*?"<>|\n\r]"""), "_")
            .trim()
            .take(48)
            .ifBlank { "hanime_$videoCode" }
        val fileName = "${safeTitle}_${stream.quality}.mp4"

        val initial = DownloadRecord(
            id = id,
            videoCode = videoCode,
            title = title,
            coverUrl = coverUrl,
            quality = stream.quality,
            sourceUrl = stream.url,
            savedUri = "",
            fileName = fileName,
            progress = 0,
            status = DownloadStatus.RUNNING,
        )
        upsertRecord(initial)

        val job = scope.launch {
            runCatching {
                val (savedUri, outputStream) = openTargetOutputStream(fileName)
                updateRecord(id) { it.copy(savedUri = savedUri) }

                val req = Request.Builder()
                    .url(stream.url)
                    .header("Referer", network.currentBaseUrl())
                    .header("User-Agent", HanimeMirrors.USER_AGENT)
                    .build()

                network.okHttpClient().newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Empty stream")
                    val total = body.contentLength()
                    var downloaded = 0L
                    var lastReportMs = 0L

                    outputStream.use { out ->
                        body.byteStream().use { input ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                out.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 250L) {
                                    lastReportMs = now
                                    val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                                    updateRecord(id) {
                                        it.copy(
                                            progress = pct,
                                            downloadedBytes = downloaded,
                                            totalBytes = total,
                                        )
                                    }
                                }
                            }
                            out.flush()
                        }
                    }

                    updateRecord(id) {
                        it.copy(
                            progress = 100,
                            downloadedBytes = downloaded,
                            totalBytes = if (total > 0L) total else downloaded,
                            status = DownloadStatus.COMPLETED,
                            error = null,
                        )
                    }
                }
            }.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) {
                    updateRecord(id) { it.copy(status = DownloadStatus.CANCELED) }
                } else {
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            error = err.message ?: "Download error",
                        )
                    }
                }
            }
            activeJobs.remove(id)
        }
        activeJobs[id] = job
        return initial
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        updateRecord(id) { it.copy(status = DownloadStatus.CANCELED) }
    }

    fun deleteRecord(record: DownloadRecord) {
        activeJobs.remove(record.id)?.cancel()
        runCatching {
            if (record.savedUri.startsWith("content://")) {
                DocumentFile.fromSingleUri(context, record.savedUri.toUri())?.delete()
            } else if (record.savedUri.startsWith("file://")) {
                File(record.savedUri.toUri().path.orEmpty()).delete()
            }
        }
        val next = _downloads.value.filterNot { it.id == record.id }
        _downloads.value = next
        persistRecords(next)
    }

    private fun openTargetOutputStream(fileName: String): Pair<String, OutputStream> {
        val treeUriStr = prefs.storageSettings.value.downloadTreeUri
        if (treeUriStr.isNotBlank()) {
            val treeDir = DocumentFile.fromTreeUri(context, treeUriStr.toUri())
            if (treeDir != null && treeDir.canWrite()) {
                val doc = treeDir.createFile("video/mp4", fileName)
                    ?: error("Cannot create file in selected directory")
                val os = context.contentResolver.openOutputStream(doc.uri)
                    ?: error("Cannot open output stream")
                return doc.uri.toString() to os
            }
        }
        val dir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "HaniFlow",
        ).apply { mkdirs() }
        val file = File(dir, fileName)
        return Uri.fromFile(file).toString() to FileOutputStream(file)
    }

    private fun upsertRecord(record: DownloadRecord) {
        val next = listOf(record) + _downloads.value.filterNot { it.id == record.id }
        _downloads.value = next
        persistRecords(next)
    }

    private fun updateRecord(id: String, transform: (DownloadRecord) -> DownloadRecord) {
        val next = _downloads.value.map { if (it.id == id) transform(it) else it }
        _downloads.value = next
        persistRecords(next)
    }

    private fun loadRecords(): List<DownloadRecord> {
        return runCatching {
            val arr = JSONArray(prefs.downloadsJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val st = runCatching {
                        DownloadStatus.valueOf(o.optString("status", DownloadStatus.COMPLETED.name))
                    }.getOrDefault(DownloadStatus.COMPLETED)
                    add(
                        DownloadRecord(
                            id = o.optString("id"),
                            videoCode = o.optString("code"),
                            title = o.optString("title"),
                            coverUrl = o.optString("cover"),
                            quality = o.optString("quality"),
                            sourceUrl = o.optString("sourceUrl"),
                            savedUri = o.optString("savedUri"),
                            fileName = o.optString("fileName"),
                            progress = o.optInt("progress", 0),
                            downloadedBytes = o.optLong("downloaded", 0L),
                            totalBytes = o.optLong("total", 0L),
                            // 上次进程退出时残留的 RUNNING 任务标记为 CANCELED
                            status = if (st == DownloadStatus.RUNNING) DownloadStatus.CANCELED else st,
                            error = o.optString("error").takeIf { it.isNotBlank() },
                            createdAt = o.optLong("at", 0L),
                        ),
                    )
                }
            }.filter { it.id.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun persistRecords(list: List<DownloadRecord>) {
        val arr = JSONArray()
        list.take(100).forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("code", r.videoCode)
                    put("title", r.title)
                    put("cover", r.coverUrl)
                    put("quality", r.quality)
                    put("sourceUrl", r.sourceUrl)
                    put("savedUri", r.savedUri)
                    put("fileName", r.fileName)
                    put("progress", r.progress)
                    put("downloaded", r.downloadedBytes)
                    put("total", r.totalBytes)
                    put("status", r.status.name)
                    put("error", r.error.orEmpty())
                    put("at", r.createdAt)
                },
            )
        }
        prefs.downloadsJson = arr.toString()
    }
}
