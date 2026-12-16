package com.haniglass.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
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
import java.io.OutputStream
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.coroutines.coroutineContext

enum class ComicExportFormat(val ext: String, val mimeType: String, val badge: String) {
    PDF("pdf", "application/pdf", "PDF"),
    ZIP("zip", "application/zip", "ZIP"),
}

/**
 * 统一多媒体下载与导出管理器：
 * - 视频按分辨率流式下载（.mp4）；
 * - 单张漫画/图集高清原图保存（.webp/.jpg/.png）；
 * - 整本漫画/图集打包导出为 PDF（原生 PdfDocument，OOM 内存保护）或 ZIP 压缩包；
 * - 优先写入当前站点自定义 SAF 目录（OpenDocumentTree），未设置时自动落盘到应用专属外部目录。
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

    companion object {
        fun isHlsStream(url: String): Boolean =
            url.substringBefore('?').endsWith(".m3u8", ignoreCase = true) ||
                url.contains(".m3u8", ignoreCase = true)

        fun isDownloadableStreamUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) return false
            val lower = trimmed.lowercase(Locale.US)
            if (lower.startsWith("blob:") || lower.contains(".mpd")) return false
            return true
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            return when {
                bytes >= 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
                bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
                bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
                else -> "$bytes B"
            }
        }

        fun formatSpeed(bytesPerSec: Long): String {
            val safe = bytesPerSec.coerceAtLeast(0L)
            return when {
                safe >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB/s", safe / (1024.0 * 1024.0))
                safe >= 1024L -> String.format(Locale.US, "%.0f KB/s", safe / 1024.0)
                else -> "$safe B/s"
            }
        }

        fun formatProgressMetrics(rec: DownloadRecord): String {
            val dlText = formatBytes(rec.downloadedBytes)
            val totalText = if (rec.totalBytes > 0L) formatBytes(rec.totalBytes) else "--"
            val speedText = formatSpeed(rec.speedBytesPerSec)
            return "$dlText / $totalText · $speedText"
        }
    }

    fun startDownload(
        videoCode: String,
        title: String,
        coverUrl: String,
        stream: VideoStream,
    ): DownloadRecord {
        // 同视频同画质已在下载/已完成时直接返回已有记录，避免重复任务与同名文件互踩
        _downloads.value.firstOrNull {
            it.videoCode == videoCode &&
                (it.quality == stream.quality || it.quality == "${stream.quality} · HLS") &&
                (it.status == DownloadStatus.RUNNING || it.status == DownloadStatus.COMPLETED)
        }?.let { return it }
        val isHls = isHlsStream(stream.url)
        val id = "${videoCode}_${stream.quality}_${System.currentTimeMillis()}"
        val safeTitle = sanitizeFileName(title, "hanime_$videoCode")
        val ext = if (isHls) "ts" else "mp4"
        val mime = if (isHls) "video/mp2t" else "video/mp4"
        val fileName = "${safeTitle}_${stream.quality}.$ext"

        val initial = DownloadRecord(
            id = id,
            videoCode = videoCode,
            title = title,
            coverUrl = coverUrl,
            quality = if (isHls) "${stream.quality} · HLS" else stream.quality,
            sourceUrl = stream.url,
            savedUri = "",
            fileName = fileName,
            progress = 0,
            status = DownloadStatus.RUNNING,
        )
        upsertRecord(initial)

        val job = scope.launch {
            runCatching {
                val (savedUri, outputStream) = openTargetOutputStream(
                    fileName = fileName,
                    mimeType = mime,
                    fallbackDirType = Environment.DIRECTORY_MOVIES,
                )
                updateRecord(id) { it.copy(savedUri = savedUri) }

                if (isHls) {
                    downloadHlsStream(id, stream.url, outputStream)
                } else {
                    downloadDirectStream(id, stream.url, outputStream)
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

    private suspend fun downloadDirectStream(
        id: String,
        streamUrl: String,
        outputStream: OutputStream,
    ) {
        val hdrs = network.mediaHeadersForUrl(streamUrl)
        val (fetchUrl, effectiveHeaders) = network.preparePlayableStreamUrl(streamUrl)
        val reqBuilder = Request.Builder()
            .url(fetchUrl)
            .header("User-Agent", effectiveHeaders["User-Agent"] ?: hdrs["User-Agent"] ?: network.browserUserAgent)
        effectiveHeaders["Referer"]?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Referer", it) }
        val req = reqBuilder.build()

        network.imageOkHttpClient().newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val body = resp.body ?: error("Empty stream")
            val total = body.contentLength()
            var downloaded = 0L
            var lastReportMs = System.currentTimeMillis()
            var lastReportBytes = 0L
            var smoothedSpeed = 0L

            outputStream.use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buf)
                        if (read == -1) break
                        out.write(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        val elapsed = now - lastReportMs
                        if (elapsed >= 320L) {
                            val instantSpeed = ((downloaded - lastReportBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                            smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 3L + instantSpeed * 2L) / 5L
                            lastReportMs = now
                            lastReportBytes = downloaded
                            val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 99) else 0
                            updateRecord(id) {
                                it.copy(
                                    progress = pct,
                                    downloadedBytes = downloaded,
                                    totalBytes = total,
                                    speedBytesPerSec = smoothedSpeed,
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
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.COMPLETED,
                    error = null,
                )
            }
        }
    }

    /**
     * HLS (.m3u8) 嗅探分片下载器：
     * 自动解析 Master/Variant 播放列表、支持 AES-128 密钥解密、复用本地中继 3 级回退通道并合并输出标准 .ts 视频文件。
     */
    private suspend fun downloadHlsStream(
        id: String,
        m3u8Url: String,
        outputStream: OutputStream,
    ) {
        val referer = network.mediaHeadersForUrl(m3u8Url)["Referer"]
        val client = network.imageOkHttpClient()

        fun fetchBytesViaProxy(targetUrl: String): ByteArray {
            val proxied = network.localMediaProxy.proxyUrl(targetUrl, referer)
            val req = Request.Builder()
                .url(proxied)
                .header("User-Agent", network.browserUserAgent)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HLS HTTP ${resp.code}")
                return resp.body?.bytes() ?: error("Empty HLS body")
            }
        }

        fun resolveHlsUrl(baseStr: String, ref: String): String {
            return runCatching { URL(URL(baseStr), ref).toString() }.getOrDefault(ref)
        }

        fun fetchRawPlaylist(url: String): Pair<String, String> {
            val bytes = fetchBytesViaProxy(url)
            val text = bytes.toString(Charsets.UTF_8)
            // LocalMediaProxy 会将 URI 重写为 127.0.0.1 代理链接，直接拉取即可无缝沿用回退通道
            return url to text
        }

        var (playlistUrl, playlistText) = fetchRawPlaylist(m3u8Url)
        // 若为 Master 播放列表（含 #EXT-X-STREAM-INF），自动挑选最高码率子流
        if (playlistText.contains("#EXT-X-STREAM-INF")) {
            val lines = playlistText.lines()
            var bestBw = -1L
            var bestUri: String? = null
            var curBw = 0L
            for (raw in lines) {
                val line = raw.trim()
                if (line.startsWith("#EXT-X-STREAM-INF")) {
                    curBw = Regex("""BANDWIDTH=(\d+)""").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                } else if (line.isNotEmpty() && !line.startsWith("#")) {
                    if (curBw >= bestBw) {
                        bestBw = curBw
                        bestUri = line
                    }
                }
            }
            if (!bestUri.isNullOrBlank()) {
                val resolved = if (bestUri.startsWith("http")) bestUri else resolveHlsUrl(playlistUrl, bestUri)
                val next = fetchRawPlaylist(resolved)
                playlistUrl = next.first
                playlistText = next.second
            }
        }

        data class HlsSeg(val url: String, val keyUrl: String?, val ivHex: String?, val seq: Int)
        val segments = mutableListOf<HlsSeg>()
        var currentKeyUrl: String? = null
        var currentIvHex: String? = null
        var mediaSeq = 0
        var idx = 0

        for (raw in playlistText.lines()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSeq = line.substringAfter(':').trim().toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-KEY:") -> {
                    if (line.contains("METHOD=NONE", ignoreCase = true)) {
                        currentKeyUrl = null
                        currentIvHex = null
                    } else if (line.contains("METHOD=AES-128", ignoreCase = true)) {
                        val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.getOrNull(1)
                        currentKeyUrl = uri?.let { if (it.startsWith("http")) it else resolveHlsUrl(playlistUrl, it) }
                        currentIvHex = Regex("""IV=0x([0-9a-fA-F]+)""").find(line)?.groupValues?.getOrNull(1)
                    }
                }
                line.isNotEmpty() && !line.startsWith("#") -> {
                    val segUrl = if (line.startsWith("http")) line else resolveHlsUrl(playlistUrl, line)
                    segments.add(HlsSeg(segUrl, currentKeyUrl, currentIvHex, mediaSeq + idx))
                    idx++
                }
            }
        }

        if (segments.isEmpty()) error("No HLS segments found")

        val keyCache = HashMap<String, ByteArray>()
        var downloadedBytes = 0L
        var lastReportMs = System.currentTimeMillis()
        var lastReportBytes = 0L
        var smoothedSpeed = 0L
        val totalSegs = segments.size

        outputStream.use { out ->
            segments.forEachIndexed { segIdx, seg ->
                coroutineContext.ensureActive()
                var segBytes = run {
                    val req = Request.Builder()
                        .url(seg.url)
                        .header("User-Agent", network.browserUserAgent)
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Segment #${segIdx + 1} HTTP ${resp.code}")
                        resp.body?.bytes() ?: ByteArray(0)
                    }
                }

                if (!seg.keyUrl.isNullOrBlank() && segBytes.isNotEmpty()) {
                    val keyBytes = keyCache.getOrPut(seg.keyUrl) {
                        val req = Request.Builder()
                            .url(seg.keyUrl)
                            .header("User-Agent", network.browserUserAgent)
                            .build()
                        client.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) error("Key HTTP ${resp.code}")
                            resp.body?.bytes() ?: error("Empty AES key")
                        }
                    }
                    val ivBytes = ByteArray(16)
                    if (!seg.ivHex.isNullOrBlank()) {
                        val padded = seg.ivHex.padStart(32, '0').takeLast(32)
                        for (b in 0 until 16) {
                            ivBytes[b] = padded.substring(b * 2, b * 2 + 2).toInt(16).toByte()
                        }
                    } else {
                        val s = seg.seq.toLong()
                        for (b in 0 until 8) {
                            ivBytes[15 - b] = ((s ushr (b * 8)) and 0xFF).toByte()
                        }
                    }
                    val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                    cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), IvParameterSpec(ivBytes))
                    segBytes = cipher.doFinal(segBytes)
                }

                out.write(segBytes)
                downloadedBytes += segBytes.size
                val now = System.currentTimeMillis()
                val elapsed = now - lastReportMs
                if (elapsed >= 320L || segIdx == totalSegs - 1) {
                    val instantSpeed = ((downloadedBytes - lastReportBytes) * 1000L) / elapsed.coerceAtLeast(1L)
                    smoothedSpeed = if (smoothedSpeed == 0L) instantSpeed else (smoothedSpeed * 3L + instantSpeed * 2L) / 5L
                    lastReportMs = now
                    lastReportBytes = downloadedBytes
                    val pct = (((segIdx + 1) * 100) / totalSegs).coerceIn(0, 99)
                    updateRecord(id) {
                        it.copy(
                            progress = pct,
                            downloadedBytes = downloadedBytes,
                            totalBytes = if (pct > 0) (downloadedBytes * 100L / pct) else downloadedBytes,
                            speedBytesPerSec = smoothedSpeed,
                        )
                    }
                }
            }
            out.flush()
        }

        updateRecord(id) {
            it.copy(
                progress = 100,
                downloadedBytes = downloadedBytes,
                totalBytes = downloadedBytes,
                speedBytesPerSec = 0L,
                status = DownloadStatus.COMPLETED,
                error = null,
            )
        }
    }

    /**
     * 下载单张漫画/图集高清原图。
     */
    fun downloadSingleImage(
        itemCode: String,
        title: String,
        imageUrl: String,
        pageIndex: Int,
        refererUrl: String = network.currentBaseUrl(),
        onComplete: ((Result<String>) -> Unit)? = null,
    ): DownloadRecord {
        val pageLabel = String.format(Locale.US, "%03d", pageIndex + 1)
        val ext = detectImageExtension(imageUrl)
        val safeTitle = sanitizeFileName(title, "comic_${itemCode.hashCode()}")
        val fileName = "${safeTitle}_p${pageLabel}.$ext"
        val id = "img_${itemCode.hashCode()}_${pageIndex}_${System.currentTimeMillis()}"

        val initial = DownloadRecord(
            id = id,
            videoCode = itemCode,
            title = "$title (P${pageIndex + 1})",
            coverUrl = imageUrl,
            quality = "IMG #${pageIndex + 1}",
            sourceUrl = imageUrl,
            savedUri = "",
            fileName = fileName,
            progress = 0,
            status = DownloadStatus.RUNNING,
        )
        upsertRecord(initial)

        val job = scope.launch {
            val result = runCatching {
                val bytes = fetchImageBytes(imageUrl, refererUrl)
                val mime = imageMimeForExt(ext)
                val (savedUri, outputStream) = openTargetOutputStream(
                    fileName = fileName,
                    mimeType = mime,
                    fallbackDirType = Environment.DIRECTORY_PICTURES,
                )
                outputStream.use { out ->
                    out.write(bytes)
                    out.flush()
                }
                val size = bytes.size.toLong()
                updateRecord(id) {
                    it.copy(
                        savedUri = savedUri,
                        progress = 100,
                        downloadedBytes = size,
                        totalBytes = size,
                        status = DownloadStatus.COMPLETED,
                        error = null,
                    )
                }
                fileName
            }

            result.onFailure { err ->
                if (err is kotlinx.coroutines.CancellationException) {
                    updateRecord(id) { it.copy(status = DownloadStatus.CANCELED) }
                } else {
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            error = err.message ?: "Image download error",
                        )
                    }
                }
            }
            activeJobs.remove(id)
            if (onComplete != null) {
                withContext(Dispatchers.Main) {
                    onComplete(result)
                }
            }
        }
        activeJobs[id] = job
        return initial
    }

    /**
     * 整本漫画/图集打包下载，支持导出为 PDF 或 ZIP 压缩包。
     */
    fun downloadComicBatch(
        itemCode: String,
        title: String,
        coverUrl: String,
        imageUrls: List<String>,
        format: ComicExportFormat,
        refererUrl: String = network.currentBaseUrl(),
        onComplete: ((Result<String>) -> Unit)? = null,
    ): DownloadRecord {
        val total = imageUrls.size.coerceAtLeast(1)
        val safeTitle = sanitizeFileName(title, "comic_${itemCode.hashCode()}")
        val fileName = "${safeTitle}_${total}P.${format.ext}"
        val id = "comic_${format.ext}_${itemCode.hashCode()}_${System.currentTimeMillis()}"

        val initial = DownloadRecord(
            id = id,
            videoCode = itemCode,
            title = title,
            coverUrl = coverUrl.ifBlank { imageUrls.firstOrNull().orEmpty() },
            quality = "${format.badge} · 0/$total",
            sourceUrl = refererUrl,
            savedUri = "",
            fileName = fileName,
            progress = 0,
            status = DownloadStatus.RUNNING,
        )
        upsertRecord(initial)

        val job = scope.launch {
            var createdSavedUri = ""
            val result = runCatching {
                val (savedUri, outputStream) = openTargetOutputStream(
                    fileName = fileName,
                    mimeType = format.mimeType,
                    fallbackDirType = Environment.DIRECTORY_DOWNLOADS,
                )
                createdSavedUri = savedUri
                updateRecord(id) { it.copy(savedUri = savedUri) }

                var totalWrittenBytes = 0L
                var successPages = 0

                when (format) {
                    ComicExportFormat.ZIP -> {
                        outputStream.use { rawOut ->
                            ZipOutputStream(rawOut).use { zip ->
                                imageUrls.forEachIndexed { idx, imgUrl ->
                                    coroutineContext.ensureActive()
                                    val bytes = runCatching { fetchImageBytes(imgUrl, refererUrl) }.getOrNull()
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        val ext = detectImageExtension(imgUrl)
                                        val entryName = String.format(Locale.US, "%03d.%s", idx + 1, ext)
                                        zip.putNextEntry(ZipEntry(entryName))
                                        zip.write(bytes)
                                        zip.closeEntry()
                                        totalWrittenBytes += bytes.size
                                        successPages++
                                    }
                                    val done = idx + 1
                                    val pct = ((done * 100) / total).coerceIn(0, 99)
                                    updateRecord(id) {
                                        it.copy(
                                            quality = "ZIP · $done/$total",
                                            progress = pct,
                                            downloadedBytes = totalWrittenBytes,
                                        )
                                    }
                                }
                                zip.finish()
                            }
                        }
                        if (successPages == 0) error("No images could be downloaded")
                    }

                    ComicExportFormat.PDF -> {
                        val pdfDoc = PdfDocument()
                        try {
                            imageUrls.forEachIndexed { idx, imgUrl ->
                                coroutineContext.ensureActive()
                                val bytes = runCatching { fetchImageBytes(imgUrl, refererUrl) }.getOrNull()
                                if (bytes != null && bytes.isNotEmpty()) {
                                    val bmp = decodeScaledBitmap(bytes, maxEdgePx = 1600)
                                    if (bmp != null) {
                                        try {
                                            val pageW = bmp.width.coerceAtLeast(1)
                                            val pageH = bmp.height.coerceAtLeast(1)
                                            val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, successPages + 1).create()
                                            val page = pdfDoc.startPage(pageInfo)
                                            page.canvas.drawBitmap(bmp, 0f, 0f, null)
                                            pdfDoc.finishPage(page)
                                            totalWrittenBytes += bytes.size
                                            successPages++
                                        } finally {
                                            bmp.recycle()
                                        }
                                    }
                                }
                                val done = idx + 1
                                val pct = ((done * 95) / total).coerceIn(0, 95)
                                updateRecord(id) {
                                    it.copy(
                                        quality = "PDF · $done/$total",
                                        progress = pct,
                                        downloadedBytes = totalWrittenBytes,
                                    )
                                }
                            }
                            if (successPages == 0) error("No images could be decoded into PDF")
                            outputStream.use { out ->
                                pdfDoc.writeTo(out)
                                out.flush()
                            }
                        } finally {
                            runCatching { pdfDoc.close() }
                        }
                    }
                }

                updateRecord(id) {
                    it.copy(
                        quality = "${format.badge} · ${successPages}P",
                        progress = 100,
                        downloadedBytes = totalWrittenBytes,
                        totalBytes = totalWrittenBytes,
                        status = DownloadStatus.COMPLETED,
                        error = null,
                    )
                }
                fileName
            }

            result.onFailure { err ->
                // 失败或取消时清理残余空文件
                if (createdSavedUri.isNotBlank()) {
                    deleteUriQuietly(createdSavedUri)
                }
                if (err is kotlinx.coroutines.CancellationException) {
                    updateRecord(id) { it.copy(status = DownloadStatus.CANCELED) }
                } else {
                    updateRecord(id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            error = err.message ?: "Export error",
                        )
                    }
                }
            }
            activeJobs.remove(id)
            if (onComplete != null) {
                withContext(Dispatchers.Main) {
                    onComplete(result)
                }
            }
        }
        activeJobs[id] = job
        return initial
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        updateRecord(id) { it.copy(status = DownloadStatus.CANCELED) }
    }

    fun deleteRecord(record: DownloadRecord, deleteLocalFile: Boolean = true) {
        deleteRecords(listOf(record), deleteLocalFile = deleteLocalFile)
    }

    fun deleteRecords(records: Collection<DownloadRecord>, deleteLocalFile: Boolean = true) {
        if (records.isEmpty()) return
        val idsToRemove = records.mapTo(HashSet()) { it.id }
        records.forEach { record ->
            activeJobs.remove(record.id)?.cancel()
            if (deleteLocalFile && record.savedUri.isNotBlank()) {
                deleteUriQuietly(record.savedUri)
            }
        }
        val next = _downloads.value.filterNot { it.id in idsToRemove }
        _downloads.value = next
        persistRecords(next)
    }

    private fun deleteUriQuietly(uriStr: String) {
        runCatching {
            if (uriStr.startsWith("content://")) {
                DocumentFile.fromSingleUri(context, uriStr.toUri())?.delete()
            } else if (uriStr.startsWith("file://")) {
                File(uriStr.toUri().path.orEmpty()).delete()
            }
        }
    }

    private fun fetchImageBytes(url: String, refererUrl: String): ByteArray {
        val req = Request.Builder()
            .url(url)
            .header("Referer", refererUrl)
            .header("User-Agent", network.browserUserAgent)
            .build()
        network.imageOkHttpClient().newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            return resp.body?.bytes() ?: error("Empty image body")
        }
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxEdgePx: Int): android.graphics.Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / (sample * 2) >= maxEdgePx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
    }

    private fun sanitizeFileName(title: String, fallback: String): String {
        return title
            .replace(Regex("""[\\/:*?"<>|\n\r]"""), "_")
            .trim()
            .take(48)
            .ifBlank { fallback }
    }

    private fun detectImageExtension(url: String): String {
        val clean = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return when {
            clean.endsWith(".png") -> "png"
            clean.endsWith(".jpg") || clean.endsWith(".jpeg") -> "jpg"
            clean.endsWith(".gif") -> "gif"
            else -> "webp"
        }
    }

    private fun imageMimeForExt(ext: String): String = when (ext) {
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        else -> "image/webp"
    }

    private fun openTargetOutputStream(
        fileName: String,
        mimeType: String,
        fallbackDirType: String,
    ): Pair<String, OutputStream> {
        val treeUriStr = prefs.storageSettings.value.downloadTreeUri
        if (treeUriStr.isNotBlank()) {
            val treeDir = DocumentFile.fromTreeUri(context, treeUriStr.toUri())
            if (treeDir != null && treeDir.canWrite()) {
                val doc = treeDir.createFile(mimeType, fileName)
                    ?: error("Cannot create file in selected directory")
                val os = context.contentResolver.openOutputStream(doc.uri)
                    ?: error("Cannot open output stream")
                return doc.uri.toString() to os
            }
        }
        val siteFolder = prefs.activeSite.value.displayName
        val dir = File(
            context.getExternalFilesDir(fallbackDirType) ?: context.filesDir,
            "HaniFlow/$siteFolder",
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
