<div align="center">

<img src="docs/assets/header.svg" alt="HaniFlow" width="100%">

<h1>HaniFlow</h1>

**HaniFlow 是一个非官方第三方多站点客户端，内置节点/订阅代理与多内核播放器，支持 Anime4K 实时画质增强。**

多站点独立适配 · 漫画阅读器 · 内置 Mihomo / Sing-box 代理内核 · Anime4K 画质增强 · 直链 MP4 与嗅探 HLS

**简体中文** · [English](README.en.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

> ⚠️ **使用前请先阅读文末[免责声明](#️-免责声明)**：本应用为非官方第三方客户端，与所适配的各站点无任何隶属、合作或背书关系；仅供年满 18 岁（或所在地法定成年年龄）的用户使用。

---

## 📸 界面截图

<table>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/home-site-switch.jpg" width="180" height="393" alt="首页五站切换"><br><sub>首页 · 五站</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/search-discover.jpg" width="180" height="393" alt="发现搜索页"><br><sub>发现 · 搜索</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-history.jpg" width="180" height="393" alt="片库历史"><br><sub>片库 · 历史</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-followed-authors.jpg" width="180" height="393" alt="关注的作者"><br><sub>片库 · 作者</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/privacy-mask.jpg" width="180" height="393" alt="全局封面隐私遮罩"><br><sub>隐私遮罩</sub></td>
  </tr>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-account.jpg" width="180" height="393" alt="设置账号"><br><sub>设置 · 账号</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-anime4k.jpg" width="180" height="393" alt="Anime4K 超分档位"><br><sub>设置 · Anime4K</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-mpv.jpg" width="180" height="393" alt="MPV 解码与渲染"><br><sub>设置 · MPV</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-network.jpg" width="180" height="393" alt="代理与网络"><br><sub>设置 · 代理</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-update.jpg" width="180" height="393" alt="在线更新"><br><sub>设置 · 更新</sub></td>
  </tr>
</table>

<sub>截图为 v3.14.10 真机界面，封面默认模糊遮罩、账号信息已打码。</sub>

---

## ✨ 核心特性

### 1. 🌐 多站点独立适配 & 漫画图集阅读器
- **五站独立隔离**：适配 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**HentaiCity** 五个站点；各站的登录会话、Cookie、本地历史与收藏、超分偏好、下载目录按站点隔离，切换站点不串数据。云端列表（收藏 / 点赞 / 关注 / 播放列表）等功能按各站点实际能力提供——例如云端列表仅 Hanime1 与 JavChu 支持，登录支持 Hanime1、JavChu 与 HentaiCity，不支持的入口在界面上隐藏或置灰，不做假功能。
- **搜索与发现**：关键词联想下拉（带封面缩略图）、分类与排序胶囊、滚动近底自动分页；过期请求自动取消，切站或改词不会串出旧结果。
- **漫画 / 图集阅读器**（HentaiClub 等图集站）：条漫竖滑、左翻与可切换日漫右翻、双指缩放，单图保存、整本 **PDF / ZIP** 导出，官方原页与图片直链一键复制。

### 2. 🛡️ 多模式代理 & 节点/订阅内核
- **五种代理模式**：内置 **Mihomo** 与 **Sing-box** 双内核，并支持**直连 / HTTP / SOCKS5**；无需 Root 或系统 VPN 权限，代理覆盖浏览、封面、下载与视频流。
- **双内核数据独立**：Mihomo 与 Sing-box 的节点、订阅、自定义配置**分开存储、互不干扰**，切换内核不会覆盖另一边的数据；订阅刷新只替换订阅节点，手动添加的节点保留。
- **协议与订阅**：解析 Clash YAML、Sing-box JSON、Base64 订阅、单行节点链接与自定义配置，支持 AnyTLS / Hysteria2 / VLESS（TLS & Reality）/ VMess / Trojan / Shadowsocks / TUIC 等协议。
- **节点测速与状态**：全节点批量延迟测速（失败时显示具体错误）、一键连通性检测；线路标签显示内核、出口国家/地区与延迟；单视频临时代理覆盖，退出播放自动恢复全局设置。

### 3. 🎬 多内核播放器 & Anime4K 实时超分
- **三内核切换**：**libmpv**（GLSL 超分、去色带）、**ExoPlayer (Media3)**（低功耗硬解）、**Android 系统播放器**；播放页可临时切换内核并续播，退出恢复全局默认。
- **Anime4K 超分**（动漫站点）：档位用朴素命名——自动（按源分辨率）/ 关闭 / 轻量修复 / 修复+超分 / 柔和修复+超分 / 降噪超分 / 线条加深变细（风格）/ 自定义着色器链，说明里写清适用源与 GPU 开销；支持导入外部 `.glsl` 插件链。
- **帧率同步与帧混合**：提供原生帧率直出、对齐屏幕刷新率的帧同步，以及 mpv 的帧混合平滑（相邻帧叠化，**不是运动估计补帧，也不是 AI 插帧**），效果因片源而异。
- **液态玻璃界面 & 隐私**：基于 Kyant0/AndroidLiquidGlass 的液态玻璃 UI，莫奈动态取色、深浅色主题、四语言界面（简中 / 繁中 / 英 / 日）；**全局封面模糊遮罩默认开启**防社死，底栏「首页」快速连点关闭、长按开启；支持画中画小窗、自定义手势、实时网速显示、平板横屏双栏。

### 4. ⬇️ 下载与在线更新
- **下载引擎**：直链 MP4 与 HLS（`.m3u8` 解析、AES-128 解密）播放与离线下载，分站点保存目录、批量管理；官方原页与媒体直链可复制、分享或交给外部下载器。
- **直连加速**：内置加密 DoH；Cloudflare 优选 Host 与备用媒体 CDN 按站点能力提供（仅支持的站点显示入口）。
- **在线更新双通道**：应用内检测 **CI 测试版** 与 **正式 Release 稳定版**，后台下载、通知栏进度、完成唤起安装；全程固定正式签名，可直接覆盖升级。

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

## 🙏 致谢与第三方组件

本项目使用了以下开源组件，各组件遵循其自身许可证（详见[开源协议](#-开源协议)）：

| 组件 | 用途 | 许可证 |
| --- | --- | --- |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | 液态玻璃界面引擎 | Apache-2.0 |
| [bloc97/Anime4K](https://github.com/bloc97/Anime4K) | 实时动漫超分 GLSL 着色器 | MIT |
| [mpv / libmpv](https://mpv.io/)（经 mpv-android） | 核心视频渲染引擎 | LGPL-2.1-or-later / GPL-2.0-or-later（依构建方式，以上游为准） |
| [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) | 内置代理内核 | GPL-3.0 |
| [SagerNet/sing-box](https://github.com/SagerNet/sing-box) | 内置代理内核 | GPL-3.0 |
| AndroidX / Jetpack Compose / Media3、OkHttp、Coil | UI、播放、网络与图片加载 | Apache-2.0 |
| [jsoup](https://jsoup.org/) | HTML 解析 | MIT |
| [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) | 开源社区参考（未直接包含其代码时不构成组件依赖） | 以其上游仓库为准 |

---

## ⚖️ 免责声明

**请在使用本应用前仔细阅读以下条款。下载、安装或使用本应用，即视为你已理解并同意本声明。**

1. **非官方第三方客户端**：HaniFlow 是独立开发的非官方第三方客户端，与 **Hanime1、JavChu、PornBest、HentaiClub、HentaiCity** 及其各自运营方**无任何隶属、合作、授权、赞助或背书关系**。上述站名、商标、标识及其内容的一切权利归各自权利人所有；本项目提及这些名称仅为说明适配对象。
2. **不托管任何内容**：本应用**不托管、不存储、不上传、不分发**任何视频、图片、漫画或其他媒体内容，也不提供内容索引服务。所有内容均由用户设备在用户操作下直接向第三方站点请求并呈现，内容的版权与合法性由原作者及站点负责。
3. **年龄限制**：本应用适配的站点包含成人内容，**仅供年满 18 岁（或你所在地法定成年年龄）的用户使用**。未成年用户请勿下载、安装或使用。
4. **合规与风险自负**：你须自行确保使用行为符合你所在国家/地区的法律法规，并遵守各目标站点的服务条款。因使用本应用产生的账号封禁、流量费用、网络与法律等一切风险与后果，由用户自行承担。
5. **账号与 Cookie**：登录功能需要你自愿提供自己的账号凭证或 Cookie；这些信息仅保存在本机应用私有存储中（按站点隔离），本应用不会将其上传至开发者服务器。请勿向任何人分享你的账号凭证；因凭证泄露造成的损失与本项目无关。
6. **代理与节点**：内置 Mihomo / Sing-box 及 HTTP / SOCKS5 等代理功能仅为通用网络工具，节点与订阅均由用户自行导入。你对所用节点的来源、合法性及其用途负全部责任；请勿将代理功能用于任何违法活动。
7. **下载与版权**：下载功能仅供个人学习与合理使用。请尊重内容版权，未经权利人许可不得复制、传播、公开放映或用于商业用途。
8. **可用性与担保**：第三方站点改版、封禁或下线都可能导致部分或全部功能失效，本项目**不保证持续可用**，也不承诺适配所有站点变更。本软件按「现状」（AS IS）提供，**不附带任何明示或默示担保**；在适用法律允许的最大范围内，开发者与贡献者不对因使用或无法使用本软件造成的任何直接或间接损失负责（与 Apache-2.0 第 7、8 条一致）。
9. **侵权联系**：如你是相关权利人，认为本项目涉及侵权，请通过 [GitHub Issues](https://github.com/Nuni-Zixi/HaniFlow/issues) 联系，我们会在核实后及时处理。

---

## 📜 开源协议

本项目**自有源代码**以 [Apache License 2.0](LICENSE) 发布：

- 你可以自由使用、复制、修改、合并、发布与分发本项目代码，包括商业用途；
- 再分发时须保留版权声明、许可声明与归属声明，并随附一份 Apache-2.0 许可证文本；
- 修改过的文件须作出显著标注，说明你改动了该文件；
- 本软件按「现状」提供，无任何担保，开发者与贡献者不承担使用责任（详见 [LICENSE](LICENSE) 第 7、8 条）。

**第三方组件不在上述 Apache-2.0 授权范围内**：安装包中包含的 Mihomo、Sing-box（GPL-3.0）、libmpv（LGPL/GPL，依构建方式）、Anime4K（MIT）、AndroidLiquidGlass（Apache-2.0）等组件，各自遵循其上游许可证；分发或修改这些组件时，请遵守其对应许可证的要求（如 GPL 组件的源代码提供义务）。各组件许可证以其上游仓库的声明为准。
