# HaniFlow

轻量级、高刷低功耗的真实液态玻璃（Liquid Glass）Android 客户端，适配 `https://hanime1.me/`，内置精简 `libmpv` 多硬解渲染内核与 **Anime4K GLSL 插件实时热注入系统**。

> 开源致谢：
> - 真实液态玻璃光学引擎：[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（`io.github.kyant0:backdrop`，Apache-2.0）
> - HTML 解析参考：[misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer)（Apache-2.0）
> - Anime4K 着色器：[bloc97/Anime4K](https://github.com/bloc97/Anime4K)（MIT）
> - 精简 MPV 播放核心：[mpv-android](https://github.com/mpv-android/mpv-android)（MIT）

## 核心特性（v2.0.0）

1. **满帧高刷真实光学液态玻璃（90/120/144Hz）**
   - 自动请求屏幕最高原生刷新率；顶部胶囊栏、滚动分裂/合并分类栏与底部光学折射放大导航栏使用 `Kyant0/AndroidLiquidGlass` 实时光学折射、磨砂与高光渲染，同时彻底消除列表卡片级离屏渲染开销与功耗异常。
2. **多硬解后端 & Anime4K 超分辨率实时注入**
   - 默认关闭超分（`OFF`），开启后自动匹配兼容着色器的硬解路径（如 `mediacodec-copy` / `vulkan-copy` / `auto-copy`）并实时热加载/热切换多档 Anime4K v4 GLSL 管线，支持外部 `.glsl` 导入与自定义管线排序。
   - 支持 `MediaCodec Copy / MediaCodec 零拷贝 / 自动硬解 / Vulkan Copy / Vulkan / 软解` 与 `GPU / GPU-Next` 及渲染档位切换。
3. **官方账号登录 & 页面缓存**
   - 支持官方网页登录或手动导入 Cookie，查看个人资料、云端喜欢、稍后观看与播放列表。
   - 内置主页/搜索页面与滚动位置缓存，视频页返回零重载、零抖动，并支持自定义图片/视频缓存上限与一键清理。
4. **高清下载器 & 专业播放器手势**
   - 支持按清晰度（`4K / 1080P / 720P / 480P`）离线下载，支持 SAF 自定义保存目录与本地离线播放。
   - 播放器支持双击中间暂停/播放、双击两侧 ±10s、长按倍速（2x/3x 可调）、左右滑调节进度、左滑亮度、右滑音量。
5. **纯净莫奈配色 & 四国语言 & 关于页**
   - 纯净 Material You 莫奈动态取色 + 深浅色模式，内置简体中文 / 繁體中文 / 日本語 / English 切换，设置页统一为紧凑单条下拉选项，并附完整关于与免责声明页面。

## 免责声明

本项目为独立开发的开源第三方客户端，与 `hanime1.me` 官方无任何关联。所有视频与页面内容均直接来自第三方网站，仅限合法合规的学习与个人使用。
