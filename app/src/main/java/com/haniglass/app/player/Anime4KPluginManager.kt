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
) {
    val activePreset: Anime4KPreset
        get() = presets.firstOrNull { it.id == activePresetId } ?: presets.first()
}

/**
 * Anime4K GLSL 插件注入管理器：
 * - 自动释放内置官方 Anime4K v4 GLSL 着色器与 TLS 根证书
 * - 支持多档性能预设（关闭 / 超轻量极速 / 效率均衡 A+A / 高画质 A / 自定义插件链）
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
            id = "off",
            name = "关闭超分",
            badge = "OFF",
            description = "原生画面直出，零额外 GPU 开销",
            shaderFiles = emptyList(),
        ),
        Anime4KPreset(
            id = "ultralite",
            name = "极速轻量 (低功耗)",
            badge = "ECO",
            description = "仅注入高光保护 + CNN-S 线条修复，低发热高帧率",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_S.glsl",
            ),
        ),
        Anime4KPreset(
            id = "lite",
            name = "效率均衡 (Mode A+A)",
            badge = "A+A",
            description = "官方推荐移动均衡管线，锐利线条与 2x 超分兼顾",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_M.glsl",
                "Anime4K_Restore_CNN_S.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Upscale_CNN_x2_S.glsl",
            ),
        ),
        Anime4KPreset(
            id = "quality",
            name = "旗舰画质 (Mode A)",
            badge = "HQ",
            description = "VL 大模型修复与 2x 超分，适合中高端 SoC",
            shaderFiles = listOf(
                "Anime4K_Clamp_Highlights.glsl",
                "Anime4K_Restore_CNN_VL.glsl",
                "Anime4K_Upscale_CNN_x2_VL.glsl",
                "Anime4K_AutoDownscalePre_x2.glsl",
                "Anime4K_AutoDownscalePre_x4.glsl",
                "Anime4K_Upscale_CNN_x2_M.glsl",
            ),
        ),
        Anime4KPreset(
            id = "custom",
            name = "自定义插件链",
            badge = "PLUG",
            description = "自由组合内置与外部导入的 .glsl 插件管线",
            shaderFiles = emptyList(),
        ),
    )

    private val _state = MutableStateFlow(
        Anime4KPluginState(
            activePresetId = prefs.anime4kPresetId,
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
        if (presets.none { it.id == presetId }) return
        prefs.anime4kPresetId = presetId
        _state.value = _state.value.copy(activePresetId = presetId)
    }

    /**
     * 切换站点时同步当前站点的 Anime4K 状态（不支持超分的站点自动强制关闭并置灰）。
     */
    fun syncWithActiveSite() {
        _state.value = _state.value.copy(activePresetId = prefs.anime4kPresetId)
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
        val files: List<String> = when (current.activePresetId) {
            "off" -> emptyList()
            "custom" -> current.customChain
                .filter { it.enabled && File(it.absolutePath).exists() }
                .map { it.absolutePath }
            else -> current.activePreset.shaderFiles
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
            activePresetId = prefs.anime4kPresetId,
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
}
