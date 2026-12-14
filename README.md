# HaniGlass

轻量级、低性能开销的全局液态玻璃（Liquid Glass）Android 客户端，适配 `https://hanime1.me/`，内置精简 `libmpv` 硬解内核与 **Anime4K GLSL 插件实时热注入系统**。

> 参考项目与开源致谢：HTML 解析结构、精简版 `mpv-android-lite-0.1.7.aar` 及官方 Anime4K GLSL 着色器参考自 [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer)（Apache-2.0）与 [bloc97/Anime4K](https://github.com/bloc97/Anime4K)（MIT）。

## 核心特性

1. **全局液态玻璃界面（三档性能自适应）**
   - **极致液态 (AGSL)**：Android 13+ 单 Pass `RuntimeShader` 菲涅尔高光折射着色器；
   - **轻量液态**：浮动顶栏/胶囊导航/播放器 HUD 启用柔光材质，滚动列表卡片零模糊满帧；
   - **省电晶体**：全零模糊多层高光玻璃，最低 GPU/电量开销。
2. **极致轻量化架构**
   - 零 Firebase、零 Hilt/KSP、零 Room/WorkManager、零 `material-icons-extended`（纯手写轻量矢量图标）；
   - Coil 严格 28MB 内存缓存上限 + `onTrimMemory` 自动回收；
   - `arm64-v8a` 单架构裁剪 + 自动剔除 6MB 无用 `subfont.ttf`。
3. **Anime4K 插件注入中心**
   - 内置 9 个官方 Anime4K v4 GLSL 着色器，提供 `关闭 / 极速轻量 (ECO) / 效率均衡 (A+A) / 旗舰画质 (HQ) / 自定义插件链`；
   - 支持通过系统文件选择器（SAF）导入外部 `.glsl` 着色器插件、自由开关、调整执行顺序、查看源码；
   - 播放中通过 `MPVLib.command("change-list", "glsl-shaders", "set", ...)` **实时热注入**，无需重载视频。
4. **完整站点适配**
   - 首页精选与全部分区、关键词/类型/排序/标签搜索与分页、视频详情/多清晰度（4K/1080P/720P）/多版本切换/系列剧集/相关推荐/评论；
   - 本地收藏与播放断点自动续播、备用镜像域名与 CDN 切换、内置交互式 Cloudflare 安全验证 WebView。

## 构建 APK

```bash
./gradlew :app:assembleRelease
```
