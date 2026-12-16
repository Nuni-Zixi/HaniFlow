package com.haniglass.app.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import com.haniglass.app.data.AppPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

@Immutable
data class ShaderPluginNode(
    val id: String,
    val fileName: String,
    val displayName: String,
    val hookStage: String,
    val absolutePath: String,
    val isBuiltIn: Boolean,
    val enabled: Boolean,
)

@Immutable
data class Anime4KPreset(
    val id: String,
    val name: String,
    val badge: String,
    val description: String,
    val shaderFiles: List<String>,
)

@Immutable
data class Anime4KPluginState(
    val activePresetId: String,
    val presets: List<Anime4KPreset>,
    val customChain: List<ShaderPluginNode>,
    val installedCustomFiles: List<ShaderPluginNode>,
    val lastInjectedCount: Int = 0,
    /** 当前播放源的高度（px），0 = 未知。仅 AUTO 档用它选链。 */
    val sourceHeight: Int = 0,
) {
    val activePreset: Anime4KPreset
        get() = presets.firstOrNull { it.id == activePresetId } ?: presets.first()

    /** 实际生效的档位 id：AUTO 按源高度解析，其余即所选档位。 */
    val effectivePresetId: String
        get() = if (activePresetId == Anime4KPluginManager.AUTO_PRESET_ID) {
            Anime4KPluginManager.autoPresetIdForHeight(sourceHeight)
        } else {
            activePresetId
        }

    val effectivePreset: Anime4KPreset
        get() = presets.firstOrNull { it.id == effectivePresetId } ?: activePreset
}

/**
 * Anime4K GLSL 插件注入管理器：
 * - 自动释放内置官方 Anime4K v4 GLSL 着色器与 TLS 根证书
 * - 预设：自动（按源分辨率）/ 关闭 / 轻量修复 / Mode A+A / Mode B / Mode C / Mode B+B / 线条风格 / 自定义
 * - 旧档位 detail_ca（Mode C+A）与 denoise_c 近重复，已下架并映射到 denoise_c
 * - 支持从设备存储导入第三方 `.glsl` 插件、排序、开关、实时热注入到 MPV 渲染管线
 */
class Anime4KPluginManager(
    private val context: Context,
    private val prefs: AppPrefs,
) {
    private val builtInDir = File(context.filesDir, "shaders/builtin")
    private val customDir = File(context.filesDir, "shaders/custom")
    val certFile = File(context.filesDir, "cacert.pem")

    val presets: List<Anime4KPreset> = listOf(
        Anime4KPreset(
            id = AUTO_PRESET_ID,
            name = "自动（按源分辨率）",
            badge = "AUTO",
            description = "480p 及以下用 Mode A+A，720p 用 Mode B，1080p 及以上用 Mode C；源高度未知时用 Mode B",
            shaderFiles = emptyList(),
        ),
        Anime4KPreset(
            id = "off",
            name = "关闭",
            badge = "OFF",
            description = "不做任何处理，原生画面直出。GPU 开销：无",
            shaderFiles = emptyList(),
        ),
        Anime4KPreset(
            id = "ultralite",
            name = "轻量修复（无超分）",
            badge = "S",
            description = "高光保护 + CNN-S 轻修复，不放大画面。适合 1080p 源或弱机型。GPU 开销：低",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_Soft_S.glsl",
            ),
        ),
        Anime4KPreset(
            id = "lite",
            name = "修复 + 超分 (Mode A+A)",
            badge = "A+A",
            description = "双级修复 + 2x 超分，锐化力度较强。适合 480p/低码率源。GPU 开销：中",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_M.glsl",
                "Anime4K_Restore_CNN_Soft_S.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Upscale_CNN_x2_S.glsl",
            ),
        ),
        Anime4KPreset(
            id = "soft_b",
            name = "柔和修复 + 超分 (Mode B)",
            badge = "B",
            description = "柔和修复 + 2x 超分，边缘更平滑、锐化较克制。适合 720p 源。GPU 开销：中",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_Soft_M.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Upscale_CNN_x2_S.glsl",
            ),
        ),
        Anime4KPreset(
            id = "denoise_c",
            name = "降噪超分 (Mode C)",
            badge = "C",
            description = "VL 降噪 + 2x 超分。适合 1080p 源。GPU 开销：高（VL 大模型，发热耗电明显）",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Upscale_Denoise_CNN_x2_VL.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
            ),
        ),
        Anime4KPreset(
            id = "quality",
            name = "柔和修复 + 超分 (Mode B+B)",
            badge = "B+B",
            description = "双级 Soft-VL 修复 + 超分，抗锯齿最强。适合 480p/720p 且不在意功耗。GPU 开销：很高（VL 大模型，弱机型可能掉帧）",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_Soft_VL.glsl",
                "Anime4K_Upscale_CNN_x2_VL.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Restore_CNN_Soft_M.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
            ),
        ),
        Anime4KPreset(
            id = "line_art",
            name = "线条加深变细（风格）",
            badge = "ART",
            description = "Darken + Thin 改线条粗细再柔和超分，是风格选择、不是画质提升，不适合 3DCG。GPU 开销：中",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Darken_HQ.glsl",
                "Anime4K_Thin_HQ.glsl",
                "Anime4K_Restore_CNN_Soft_M.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
            ),
        ),
        Anime4KPreset(
            id = "custom",
            name = "自定义着色器链",
            badge = "PLUG",
            description = "自己组合内置与导入的 .glsl 着色器，开销取决于所选组合",
            shaderFiles = emptyList(),
        ),
    )

    private val _state = MutableStateFlow(
        Anime4KPluginState(
            activePresetId = normalizePresetId(prefs.anime4kPresetId),
            presets = presets,
            customChain = emptyList(),
            installedCustomFiles = emptyList(),
        ),
    )
    val state: StateFlow<Anime4KPluginState> = _state.asStateFlow()

    @Synchronized
    fun ensureAssetsExtracted() {
        builtInDir.mkdirs()
        customDir.mkdirs()

        runCatching {
            val assetShaders = context.assets.list("shaders").orEmpty()
            for (name in assetShaders) {
                val outFile = File(builtInDir, name)
                if (!outFile.exists() || outFile.length() == 0L) {
                    context.assets.open("shaders/$name").use { input ->
                        FileOutputStream(outFile).use { output -> input.copyTo(output) }
                    }
                }
            }
        }

        if (!certFile.exists() || certFile.length() == 0L) {
            runCatching {
                context.assets.open("cacert.pem").use { input ->
                    FileOutputStream(certFile).use { output -> input.copyTo(output) }
                }
            }
        }

        reloadState()
    }

    fun selectPreset(presetId: String) {
        if (!prefs.activeSite.value.supportsAnime4K) {
            _state.value = _state.value.copy(activePresetId = "off")
            return
        }
        val normalized = normalizePresetId(presetId)
        if (presets.none { it.id == normalized }) return
        prefs.anime4kPresetId = normalized
        _state.value = _state.value.copy(activePresetId = normalized)
    }

    /**
     * 切换站点时同步当前站点的 Anime4K 状态（不支持超分的站点自动强制关闭并置灰）。
     */
    fun syncWithActiveSite() {
        _state.value = _state.value.copy(activePresetId = normalizePresetId(prefs.anime4kPresetId))
    }

    /**
     * 更新当前源高度（播放器拿到真实分辨率或切画质时调用）。
     * 返回实际生效档位是否变化——变化时调用方应重新注入着色器。
     */
    fun updateSourceHeight(height: Int): Boolean {
        if (height <= 0 || height == _state.value.sourceHeight) return false
        val before = _state.value.effectivePresetId
        _state.value = _state.value.copy(sourceHeight = height)
        return _state.value.effectivePresetId != before
    }

    /** 源高度未知（新视频/本地文件起播前）时清掉旧高度，避免 AUTO 沿用上个视频的档位。 */
    fun clearSourceHeight() {
        if (_state.value.sourceHeight != 0) {
            _state.value = _state.value.copy(sourceHeight = 0)
        }
    }

    /**
     * 导入外部 `.glsl` 插件文件并自动加入自定义插件链。
     */
    fun importExternalShader(uri: Uri): Result<ShaderPluginNode> = runCatching {
        customDir.mkdirs()
        val rawName = queryDisplayName(uri) ?: "custom_${System.currentTimeMillis()}.glsl"
        val safeName = rawName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_").let {
            if (it.endsWith(".glsl", ignoreCase = true)) it else "$it.glsl"
        }
        val destFile = File(customDir, safeName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            val bytes = input.readBytes()
            require(bytes.isNotEmpty()) { "着色器文件为空" }
            val textPreview = bytes.decodeToString()
            require(
                textPreview.contains("//!HOOK") ||
                    textPreview.contains("hook()") ||
                    textPreview.contains("MAIN"),
            ) { "该文件似乎不是有效的 mpv / Anime4K GLSL 着色器" }
            destFile.writeBytes(bytes)
        } ?: error("无法读取所选文件")

        val node = inspectShaderFile(destFile, isBuiltIn = false, enabled = true)
        val currentChain = _state.value.customChain.toMutableList()
        currentChain.removeAll { it.absolutePath == node.absolutePath }
        currentChain.add(node)
        persistCustomChain(currentChain)
        selectPreset("custom")
        reloadState()
        node
    }

    fun deleteCustomShader(node: ShaderPluginNode) {
        if (node.isBuiltIn) return
        File(node.absolutePath).delete()
        val updated = _state.value.customChain.filterNot { it.absolutePath == node.absolutePath }
        persistCustomChain(updated)
        reloadState()
    }

    fun toggleChainNode(nodeId: String) {
        val updated = _state.value.customChain.map {
            if (it.id == nodeId) it.copy(enabled = !it.enabled) else it
        }
        persistCustomChain(updated)
        reloadState()
    }

    fun moveChainNode(index: Int, delta: Int) {
        val list = _state.value.customChain.toMutableList()
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        persistCustomChain(list)
        reloadState()
    }

    fun resetCustomChainToLite() {
        val liteFiles = presets.first { it.id == "lite" }.shaderFiles
        val nodes = liteFiles.mapNotNull { name ->
            val f = File(builtInDir, name)
            if (f.exists()) inspectShaderFile(f, isBuiltIn = true, enabled = true) else null
        }
        persistCustomChain(nodes)
        reloadState()
    }

    fun readShaderPreview(path: String, maxLines: Int = 36): String {
        val file = File(path)
        if (!file.exists()) return "// File not found"
        return runCatching {
            file.useLines { seq -> seq.take(maxLines).joinToString("\n") }
        }.getOrDefault("// Unable to read shader")
    }

    /**
     * 解析当前生效的 `glsl-shaders` 参数字符串（冒号分隔的绝对路径列表，空串表示清空）。
     * 调用前自动确保内置着色器已完整解压，彻底杜绝首次播放找不到 .glsl 文件的问题。
     */
    fun resolveActiveShaderPaths(): String {
        if (!builtInDir.exists() || builtInDir.list().isNullOrEmpty()) {
            ensureAssetsExtracted()
        }
        val current = _state.value
        val files: List<String> = when (current.effectivePresetId) {
            "off" -> emptyList()
            "custom" -> current.customChain
                .filter { it.enabled && File(it.absolutePath).exists() }
                .map { it.absolutePath }
            else -> current.effectivePreset.shaderFiles
                .map { File(builtInDir, it) }
                .filter { it.exists() }
                .map { it.absolutePath }
        }
        _state.value = current.copy(lastInjectedCount = files.size)
        return files.joinToString(separator = ":")
    }

    private fun reloadState() {
        val customFiles = customDir.listFiles()
            .orEmpty()
            .filter { it.isFile && it.name.endsWith(".glsl", ignoreCase = true) }
            .sortedBy { it.name }
            .map { inspectShaderFile(it, isBuiltIn = false, enabled = true) }

        val chain = loadCustomChain().ifEmpty {
            // 默认把轻量预设作为自定义链的起点，方便用户直接微调或追加外部插件
            presets.first { it.id == "ultralite" }.shaderFiles.mapNotNull { name ->
                val f = File(builtInDir, name)
                if (f.exists()) inspectShaderFile(f, isBuiltIn = true, enabled = true) else null
            } + customFiles
        }

        _state.value = _state.value.copy(
            activePresetId = normalizePresetId(prefs.anime4kPresetId),
            customChain = chain,
            installedCustomFiles = customFiles,
        )
    }

    private fun inspectShaderFile(file: File, isBuiltIn: Boolean, enabled: Boolean): ShaderPluginNode {
        var desc = file.nameWithoutExtension.replace("_", " ")
        var hook = "MAIN"
        runCatching {
            file.useLines { lines ->
                lines.take(16).forEach { line ->
                    val t = line.trim()
                    if (t.startsWith("//!DESC")) {
                        val parsed = t.removePrefix("//!DESC").trim()
                        if (parsed.isNotBlank()) desc = parsed
                    } else if (t.startsWith("//!HOOK")) {
                        val parsed = t.removePrefix("//!HOOK").trim()
                        if (parsed.isNotBlank()) hook = parsed
                    }
                }
            }
        }
        return ShaderPluginNode(
            id = "${if (isBuiltIn) "b" else "c"}_${file.name}",
            fileName = file.name,
            displayName = desc,
            hookStage = hook,
            absolutePath = file.absolutePath,
            isBuiltIn = isBuiltIn,
            enabled = enabled,
        )
    }

    private fun persistCustomChain(chain: List<ShaderPluginNode>) {
        val arr = JSONArray()
        chain.forEach { node ->
            arr.put(
                JSONObject().apply {
                    put("path", node.absolutePath)
                    put("builtIn", node.isBuiltIn)
                    put("enabled", node.enabled)
                },
            )
        }
        prefs.customShaderChainJson = arr.toString()
    }

    private fun loadCustomChain(): List<ShaderPluginNode> {
        return runCatching {
            val arr = JSONArray(prefs.customShaderChainJson)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val path = obj.optString("path")
                    val f = File(path)
                    if (!f.exists()) continue
                    add(
                        inspectShaderFile(
                            file = f,
                            isBuiltIn = obj.optBoolean("builtIn", false),
                            enabled = obj.optBoolean("enabled", true),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }

    companion object {
        const val AUTO_PRESET_ID = "auto"

        /** 已下架档位到现存档位的映射，保证旧存档不重置、不崩溃。 */
        private val LEGACY_PRESET_ALIASES = mapOf(
            "detail_ca" to "denoise_c",
        )

        fun normalizePresetId(id: String): String = LEGACY_PRESET_ALIASES[id] ?: id

        /**
         * AUTO 选链：低清源需要修复+超分（A+A），720p 柔和修复即可（B），
         * 1080p 以上以去压缩噪声为主（C）；高度未知时用中间档 B 兜底。
         */
        fun autoPresetIdForHeight(height: Int): String = when {
            height <= 0 -> "soft_b"
            height <= 540 -> "lite"
            height <= 900 -> "soft_b"
            else -> "denoise_c"
        }
    }
}
