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
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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

    fun startDownload(
        videoCode: String,
        title: String,
        coverUrl: String,
        stream: VideoStream,
    ): DownloadRecord {
        val id = "${videoCode}_${stream.quality}_${System.currentTimeMillis()}"
        val safeTitle = sanitizeFileName(title, "hanime_$videoCode")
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
                val (savedUri, outputStream) = openTargetOutputStream(
                    fileName = fileName,
                    mimeType = "video/mp4",
                    fallbackDirType = Environment.DIRECTORY_MOVIES,
                )
                updateRecord(id) { it.copy(savedUri = savedUri) }

                val hdrs = network.mediaHeadersForUrl(stream.url)
                val reqBuilder = Request.Builder()
                    .url(stream.url)
                    .header("User-Agent", hdrs["User-Agent"] ?: network.browserUserAgent)
                hdrs["Referer"]?.takeIf { it.isNotBlank() }?.let { reqBuilder.header("Referer", it) }
                val req = reqBuilder.build()

                network.imageOkHttpClient().newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body ?: error("Empty stream")
                    val total = body.contentLength()
                    var downloaded = 0L
                    var lastReportMs = 0L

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
