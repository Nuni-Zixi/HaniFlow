<div align="center">

# HaniFlow

**HaniFlow 是一个非官方第三方 Hanime1.me 客户端，本客户端结合多站点以及支持节点/订阅代理播放。**

多站点独立适配 · 漫画阅读器 · 内置 Mihomo / Sing-box 代理内核 · 多内核超分播放 · 直链 MP4 与嗅探 HLS

**简体中文** · [English](README.en.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

---

## ✨ 核心特性

### 1. 🌐 多站点独立适配 & 漫画图集阅读器
- **五站独立隔离架构**：深度适配 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**HentaiCity** 五大站点；各站点的登录会话、Cookie、云端收藏 / 点赞 / 关注 / 播放列表、本地历史、超分策略与自定义下载目录完全隔离，切换站点不掉登录。
- **站点专属浏览体验**：主页支持 **Hanime1 新番预告时间轴**（按年 / 月 / 日浏览并直达播放）、**JavChu 每日精选连续轮播**，以及实时联想搜索下拉（含缩略图封面与标题直达）。
- **专业漫画 / 图集阅读器**：原生支持条漫竖滑、左翻与可切换日漫右翻模式，支持双指缩放与双击放大，提供单图高清保存、整本 **PDF / ZIP** 打包导出，以及官方原页链接与全部图片直链的一键复制和外置下载器唤起。

### 2. 🛡️ 多模式代理 & 节点/订阅内核
- **五大代理模式**：原生内置官方 ARM64 **Mihomo (Clash.Meta v1.19)** 与 **Sing-box (v1.14.9)** 双内核，并支持 **直连 / HTTP / SOCKS5** 代理，无需 Root 或系统 VPN 权限即可完整接管网页浏览、封面加载、资源下载与全内核视频流播放。
- **全协议订阅与互通**：无缝解析 Clash YAML、Sing-box JSON、Base64 远程订阅、单行节点链接与自定义配置，完整支持并在双内核间互通 **AnyTLS / Hysteria2 / VLESS (TLS & Reality) / VMess / Trojan / Shadowsocks / TUIC** 等热门协议。
- **节点测速与隐私状态栏**：支持全节点并发可用性与延迟实测、独立一键连通性检测（仅测速不自动开启代理），顶部常驻卡片实时展示当前节点、国家地区、IP:端口、DNS 与 **IP 类型（家宽 / 广播 IP）**，内置独立代理总开关与**一键打码**。
- **单视频临时代理覆盖**：播放页内置快捷代理弹窗，可仅为当前视频临时开关代理或切换节点，退出当前播放页面后自动恢复全局代理配置。

### 3. 🎬 多内核播放器 & Anime4K 实时超分
- **三内核自由切换**：集成 **libmpv**（完整支持 GLSL 超分、补帧与去色带）、**ExoPlayer (Media3)**（原生低功耗硬解快启）与 **Android 系统播放器**；播放页支持**仅针对当前视频临时切换内核并无缝续播**，退出自动恢复全局默认内核。
- **Anime4K v4.0.1 插件注入与高刷自适应**：内置多档精调无锯齿超分管线及自定义 `.glsl` 插件链热切换，支持实时帧率同步 / 插帧调节，并自动识别设备屏幕支持的最高刷新率动态锁定满帧运行。
- **纯净液态玻璃 & 防社死隐私保护**：
  - 基于 **Kyant0/AndroidLiquidGlass** 打造的纯净无色光学液态玻璃界面，支持莫奈动态取色、自定义莫奈调色板、深浅色主题与中简 / 中繁 / 英 / 日四国语言。
  - **全局封面默认模糊遮罩**：采用零逐帧 GPU 开销的预缓存模糊机制，默认开启防社死保护；支持底栏「首页」按键**快速多次点击关闭 / 长按开启**，并可在左侧边栏小卡片自由定制点击次数与长按时长。
  - **精细化播控与画中画小窗**：支持**画中画（PiP）悬浮小窗播放**（播放页旋转按钮下方一键开启，支持小窗播控与切回桌面无缝续播）、功能按钮一键折叠、自定义手势面板、实时 `↑/↓` 网速显示、无 UI 纯净截图、右侧防挖孔安全距边控件，以及**平板横屏左右双栏分屏播放**。

### 4. ⬇️ 直链 MP4、嗅探 HLS 与高速下载
- **全格式下载引擎**：原生支持 **直链 MP4** 与 **嗅探 HLS（`.m3u8` 自动解析与 AES-128 解密）** 播放与离线下载；下载任务实时显示 `已下载 / 总大小 · 下载速度`，支持分站点自定义保存目录、全选批量删除（可选同步删除本地文件）以及内置 / 第三方播放器与图库打开。
- **官方链接与直链外置下载**：播放页与漫画页内置分享卡片，同时提供**官方原页链接**与**多画质媒体直链**，支持一键复制、系统分享，或直接调用 **ADM / 1DM / IDM+ / 浏览器** 等外置下载器下载视频与图片。
- **智能直连与后台在线更新**：支持内置加密 DoH、Cloudflare 优选 Host 与备用媒体 CDN（播放页内可针对单视频临时调整线路，退出自动恢复全局设置）；应用内支持 **CI 测试版（默认）** 与 **正式 Release 稳定版** 检测更新，更新弹窗支持**一键后台静默下载升级**（通知栏实时进度，下载完成自动唤起安装），全程保持固定正式签名平滑覆盖安装。

---

## 📦 下载安装

- **正式发行版（推荐）**：前往 [GitHub Releases 最新版本](https://github.com/Nuni-Zixi/HaniFlow/releases/latest) 下载 `arm64-v8a`（主流 64 位）或 `armeabi-v7a`（32 位）正式签名安装包。
- **全部历史版本**：查看 [GitHub Releases 列表](https://github.com/Nuni-Zixi/HaniFlow/releases)。

> 运行要求：Android 8.0 及以上系统（提供 `arm64-v8a` / `armeabi-v7a` 双架构安装包）。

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
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — 内置原生代理内核
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — 开源社区参考

---

## ⚖️ 免责声明与开源协议

HaniFlow 为基于 **Apache License 2.0** 发布的独立非官方第三方开源客户端，**与 Hanime1.me 及任何第三方内容网站无任何官方关联或背书**。所有数据均由用户设备直接访问公开网络资源获取，请自觉遵守所在地法律法规及目标网站服务条款。
