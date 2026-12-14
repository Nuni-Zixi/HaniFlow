# HaniGlass

轻量级、低性能开销的真实液态玻璃（Liquid Glass）Android 客户端，适配 `https://hanime1.me/`，内置精简 `libmpv` 硬解内核与 **Anime4K GLSL 插件实时热注入系统**。

> 开源致谢：
> - 真实液态玻璃光学引擎：[Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（`io.github.kyant0:backdrop`，Apache-2.0）
> - HTML 解析与精简 MPV：[misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer)（Apache-2.0）
> - Anime4K 着色器：[bloc97/Anime4K](https://github.com/bloc97/Anime4K)（MIT）

## 核心特性

1. **真实光学液态玻璃（Kyant0 Backdrop）**
   - 实时背景采集（`layerBackdrop`）+ AGSL 透镜光学折射（`lens`）、色散（`chromaticAberration`）、深度感（`depthEffect`）、磨砂模糊（`blur`）、透光饱和（`vibrancy`）、方向性镜面高光（`Highlight`）与柔和投影（`Shadow`）；
   - 提供三档光学开销开关：`完整折射光影 / 轻量光学折射 / 省电磨砂`。
2. **纯净 Material You 莫奈取色 + 深浅色模式**
   - 自动提取系统壁纸莫奈动态配色（Android 12+），原生适配 `跟随系统 / 浅色 / 深色` 三种模式。
3. **多国语言内置切换**
   - 完整支持 `简体中文`、`繁體中文`、`日本語`、`English` 与 `跟随系统`。
4. **Anime4K 插件注入中心 & 精简 MPV**
   - 内置 9 个官方 Anime4K v4 `.glsl` 着色器与 `mpv-android-lite-0.1.7.aar`，支持导入外部 `.glsl` 插件、排序、开关、源码预览与播放中实时热注入。
