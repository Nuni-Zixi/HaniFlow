<div align="center">

# HaniFlow

**原生 Android 液态玻璃多媒体客户端**  
真实光学折射 · Anime4K v4.0.1 实时超分 · 多内核播放器 · 内置 Mihomo / Sing-box 代理内核

[English](README.md) · **简体中文** · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![Build HaniFlow APK](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml/badge.svg)](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases)

</div>

---

## ✨ 核心特性

### 1. 纯净无色真液态玻璃 & 120Hz 满帧动效
- 基于 **Kyant0/AndroidLiquidGlass** 实现真实光学折射、高光描边与内阴影，保持纯净无色晶透质感，拒绝伪磨砂贴图。
- 支持 **莫奈动态取色（Material You）** 与自定义莫奈调色板，支持浅色 / 深色 / 跟随系统模式，内置 **简体中文 / 繁體中文 / English / 日本語** 四国语言。
- 全局高刷（`120Hz / 144Hz`）果冻物理反馈、支持按住滑动实时预览切页的悬浮液态底栏、丝滑无抽搐的分离式顶栏与分类栏。

### 2. 多内核播放器 & Anime4K v4.0.1 实时超分
- **三核自由切换**：`libmpv`（默认，完整支持 GLSL 超分与插帧）、`Media3 / ExoPlayer`、系统 `MediaPlayer`；播放失败时支持**仅本次视频临时切换内核重试**，不覆盖默认配置。
- **Anime4K v4.0.1 插件注入**：内置 7 套抗锯齿精调方案与自定义 `.glsl` 插件链导入，播放页内热切换零掉帧。
- **实时插帧与帧率同步**：播放器顶栏一键调节原生 / 满帧同步 / 流畅插帧 / 丝滑样条补帧。
- **精细化播控体验**：中部 2/3 防误触亮度/音量手势区、双指缩放与一键还原、实时 `↑/↓` 网速显示、纯净无 UI 视频帧截图、右侧防挖孔屏安全距边控件，以及**平板横屏左右双栏分屏播放**。

### 3. 多站点独立适配 & 漫画图集阅读器
- 统一适配 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**DaraDara** 五大站点，每站点登录会话、云端收藏/关注/播放列表、本地历史、超分配置与下载目录完全隔离。
- 内置专业**漫画 / 图集阅读器**，支持条漫竖滑、左翻与可切换日漫右翻模式，支持单图高清保存与整本 **PDF / ZIP** 导出。

### 4. 内置原生 Mihomo / Sing-box 代理内核与直连优化
- 内置官方 ARM64 **Mihomo (Clash.Meta)** 与 **Sing-box** 原生内核，同时支持 **HTTP / SOCKS5** 代理，无需 VPN 权限与 Root 即可接管网页、封面、下载与全内核视频播放流量。
- 支持导入 `vless://`、`vmess://`、`trojan://`、`ss://`、`hysteria2://`、`tuic://`、`socks5://`、`http://` 节点链接、远程订阅及自定义 YAML/JSON 配置。
- **一键连通性实测**：实时探测延迟、出口 IP、国家地区、DNS 与 **IP 类型（家宽 IP / 广播·机房 IP）**，顶部状态卡片支持**一键打码**隐藏敏感信息；测试结果常驻内存直到下次测试，重启软件后自动清空。
- 支持站点内置加密 DoH 与 Cloudflare 优选 Host 直连优化，不支持站点自动置灰停用。

### 5. 全能下载器 & 应用内在线更新
- 支持直链 **MP4** 与嗅探 **HLS（`.m3u8` + AES-128 解密）** 下载，进度条下方实时展示 `已下载 / 总大小 · 下载速度`，支持复制下载链接、播放页长按画质复制直链与分站点自定义保存目录。
- 内置**在线更新**：支持 **稳定版（Release）** 与 **CI 测试版（工作流非 Debug 构建）** 双通道，支持启动时自动检测更新弹窗（可在设置中手动关闭），全程使用固定正式签名，确保每次更新平滑覆盖安装。

---

## 📦 下载安装

- **稳定版**：[GitHub Releases](https://github.com/Nuni-Zixi/HaniFlow/releases)
- **CI 测试版（非 Debug）**：[ci-latest 预发布](https://github.com/Nuni-Zixi/HaniFlow/releases/tag/ci-latest) 或 [GitHub Actions](https://github.com/Nuni-Zixi/HaniFlow/actions)

> 需 Android 8.0 及以上系统（`arm64-v8a`）。

---

## 🛠️ 源码构建

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 致谢

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — 真实光学液态玻璃引擎
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K) — 实时动漫超分 GLSL 着色器
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/) — 核心视频渲染引擎
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — 内置代理内核
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — 开源社区参考

---

## ⚖️ 免责声明与开源协议

HaniFlow 为基于 **Apache License 2.0** 发布的独立第三方开源客户端，**与任何第三方内容网站无任何官方关联或背书**。所有数据均由用户设备直接访问公开网页获取，请自觉遵守所在地法律法规及目标网站服务条款。
