<div align="center">

<img src="docs/assets/header.svg" alt="HaniFlow" width="100%">

<h1>HaniFlow</h1>

**HaniFlow is an unofficial third-party multi-site client with a built-in node/subscription proxy and a multi-core player featuring real-time Anime4K picture enhancement.**

Multi-Site Adapters · Manga Reader · Built-in Mihomo / Sing-box Proxy · Anime4K Picture Enhancement · Direct MP4 & Sniffed HLS

[简体中文](README.md) · **English** · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

> ⚠️ **Please read the [Disclaimer](#️-disclaimer) at the end of this document before use**: this is an unofficial third-party client with no affiliation with, or endorsement by, any of the sites it adapts to, and it is intended only for users aged 18 or older (or the legal adult age in your jurisdiction).

---

## 📸 Screenshots

<table>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/home-site-switch.jpg" width="180" height="393" alt="Home with site switcher"><br><sub>Home · Sites</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/search-discover.jpg" width="180" height="393" alt="Discover and search"><br><sub>Discover · Search</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-history.jpg" width="180" height="393" alt="Library history"><br><sub>Library · History</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-followed-authors.jpg" width="180" height="393" alt="Followed authors"><br><sub>Library · Authors</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/privacy-mask.jpg" width="180" height="393" alt="Global cover privacy mask"><br><sub>Privacy mask</sub></td>
  </tr>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-account.jpg" width="180" height="393" alt="Account settings"><br><sub>Settings · Account</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-anime4k.jpg" width="180" height="393" alt="Anime4K presets"><br><sub>Settings · Anime4K</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-mpv.jpg" width="180" height="393" alt="MPV decoding and rendering"><br><sub>Settings · MPV</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-network.jpg" width="180" height="393" alt="Proxy and network settings"><br><sub>Settings · Proxy</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-update.jpg" width="180" height="393" alt="In-app updates"><br><sub>Settings · Updates</sub></td>
  </tr>
</table>

<sub>Screenshots from v3.14.10 on a real device; covers are blurred by the default privacy mask and account details are redacted.</sub>

---

## ✨ Key Features

### 1. 🌐 Multi-Site Adapters & Manga/Gallery Reader
- **5 isolated sites**: adapters for **Hanime1**, **JavChu**, **PornBest**, **HentaiClub**, and **HentaiCity**, with per-site login sessions, cookies, local history and favorites, upscaling preferences, and download folders. Features follow each site's actual capabilities — for example cloud lists (favorites / likes / following / playlists) are available only on Hanime1 and JavChu, and login only on Hanime1, JavChu, and HentaiCity; unsupported entries are hidden or greyed out rather than faked.
- **Search & discovery**: live keyword suggestions with cover thumbnails, genre and sorting chips, and automatic pagination near the bottom; stale requests are cancelled so switching sites or editing the query never mixes in old results.
- **Manga / gallery reader** (for gallery sites such as HentaiClub): vertical webtoon scrolling, LTR and toggleable RTL paging, pinch zoom, single-image saving, full-book **PDF / ZIP** export, and one-tap copying of official and direct image links.

### 2. 🛡️ Multi-Mode Proxy & Node/Subscription Kernels
- **5 proxy modes**: built-in **Mihomo** and **Sing-box** kernels plus **Direct / HTTP / SOCKS5**, covering browsing, covers, downloads, and video streams without Root or Android VPN permission.
- **Independent per-kernel data**: Mihomo and Sing-box nodes, subscriptions, and custom configs are **stored separately and never overwrite each other**; subscription refresh replaces only subscription nodes and keeps manually added ones.
- **Protocols & subscriptions**: Clash YAML, Sing-box JSON, Base64 subscriptions, single-node URIs, and custom configs; AnyTLS / Hysteria2 / VLESS (TLS & Reality) / VMess / Trojan / Shadowsocks / TUIC and more.
- **Probing & status**: batch latency probing for all nodes (with concrete error messages on failure), one-click connectivity test, route label showing kernel, exit country/region, and latency; per-video temporary proxy override that restores global settings on exit.

### 3. 🎬 Multi-Core Player & Anime4K Upscaling
- **3 switchable cores**: **libmpv** (GLSL upscaling, debanding), **ExoPlayer (Media3)** (low-power hardware decoding), and the **Android system player**; temporary per-video core switching with resume, restoring your default on exit.
- **Anime4K upscaling** (anime sites): plainly named presets — Auto (by source resolution) / Off / Light repair / Repair+upscale / Soft repair+upscale / Denoise upscale / Line darkening & thinning (style) / Custom shader chain — each stating its intended source and GPU cost; external `.glsl` chains can be imported.
- **Frame sync & frame blending**: native frame-rate output, display-refresh frame sync, and mpv frame blending (adjacent-frame crossfade smoothing — **not motion-estimation interpolation and not AI frame generation**); results vary by source.
- **Liquid Glass UI & privacy**: optical Liquid Glass interface powered by Kyant0/AndroidLiquidGlass, Monet dynamic color, light/dark themes, 4 UI languages; **global cover blur mask enabled by default**, toggled by rapid multi-tap (off) or long-press (on) on the Home tab; picture-in-picture, custom gestures, live network speed, tablet landscape two-pane layout.

### 4. ⬇️ Downloads & In-App Updates
- **Download engine**: direct MP4 and HLS (`.m3u8` parsing, AES-128 decryption) playback and offline download, per-site save folders, batch management; official page and direct media links can be copied, shared, or handed to external downloaders.
- **Direct acceleration**: built-in encrypted DoH; Cloudflare preferred host and backup media CDN only where the site supports them.
- **Dual-channel updates**: in-app checks for **CI test builds** and **stable Releases**, background download with notification progress and install prompt; permanent release signing allows direct overlay upgrades.

---

## 📦 Download & Install

- **Latest official release (recommended)**: download the `arm64-v8a` (64-bit) or `armeabi-v7a` (32-bit) signed APK from [GitHub Releases (Latest)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest).
- **All releases**: browse the [GitHub Releases list](https://github.com/Nuni-Zixi/HaniFlow/releases).

> Requires Android 8.0 or later (`arm64-v8a` / `armeabi-v7a` split APKs).

---

## 🛠️ Build from Source

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 Acknowledgments & Third-Party Components

This project uses the following open-source components, each under its own license (see [License](#-license)):

| Component | Purpose | License |
| --- | --- | --- |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | Liquid Glass UI engine | Apache-2.0 |
| [bloc97/Anime4K](https://github.com/bloc97/Anime4K) | Real-time anime upscaling GLSL shaders | MIT |
| [mpv / libmpv](https://mpv.io/) (via mpv-android) | Core video rendering engine | LGPL-2.1-or-later / GPL-2.0-or-later (depending on build; see upstream) |
| [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) | Built-in proxy kernel | GPL-3.0 |
| [SagerNet/sing-box](https://github.com/SagerNet/sing-box) | Built-in proxy kernel | GPL-3.0 |
| AndroidX / Jetpack Compose / Media3, OkHttp, Coil | UI, playback, networking, image loading | Apache-2.0 |
| [jsoup](https://jsoup.org/) | HTML parsing | MIT |
| [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) | Open-source community reference | See its upstream repository |

---

## ⚖️ Disclaimer

**Please read the following carefully before using this app. By downloading, installing, or using it, you acknowledge and agree to this disclaimer.**

1. **Unofficial third-party client**: HaniFlow is an independently developed, unofficial third-party client. It has **no affiliation, partnership, authorization, sponsorship, or endorsement** relationship with **Hanime1, JavChu, PornBest, HentaiClub, HentaiCity**, or their respective operators. All site names, trademarks, logos, and content belong to their respective owners; they are mentioned here only to identify the sites this client adapts to.
2. **No content hosting**: this app **does not host, store, upload, or distribute** any videos, images, manga, or other media, and provides no content index. All content is requested directly from third-party sites by the user's device at the user's direction; copyright and legality of that content are the responsibility of its original creators and the sites.
3. **Age restriction**: the adapted sites contain adult content. This app is **only for users aged 18 or older** (or the legal adult age in your jurisdiction). Minors must not download, install, or use it.
4. **Compliance and risk**: you are responsible for ensuring your use complies with the laws of your country/region and with each target site's terms of service. Any account bans, data charges, network, or legal consequences arising from use are borne solely by the user.
5. **Accounts and cookies**: login features require you to voluntarily provide your own credentials or cookies. They are stored only in the app's private on-device storage (isolated per site) and are not uploaded to any developer server. Never share your credentials; losses caused by leaked credentials are not the responsibility of this project.
6. **Proxy and nodes**: the built-in Mihomo / Sing-box and HTTP / SOCKS5 proxy features are general-purpose networking tools; all nodes and subscriptions are imported by the user. You are fully responsible for the origin, legality, and use of your nodes. Do not use the proxy features for any unlawful activity.
7. **Downloads and copyright**: the download feature is for personal study and fair use only. Respect content copyright; do not copy, redistribute, publicly perform, or commercially exploit content without the rights holder's permission.
8. **Availability and warranty**: third-party sites may change, block, or shut down at any time, which may break some or all features; **continued availability is not guaranteed**. This software is provided "AS IS", **without warranties of any kind**, express or implied; to the maximum extent permitted by law, the developers and contributors are not liable for any direct or indirect damages arising from use or inability to use the software (consistent with Sections 7 and 8 of Apache-2.0).
9. **Copyright contact**: if you are a rights holder and believe this project infringes your rights, please contact us via [GitHub Issues](https://github.com/Nuni-Zixi/HaniFlow/issues); verified reports will be handled promptly.

---

## 📜 License

This project's **own source code** is released under the [Apache License 2.0](LICENSE):

- You may freely use, copy, modify, merge, publish, and distribute this code, including for commercial purposes;
- Redistribution must retain copyright, license, and attribution notices and include a copy of the Apache-2.0 license;
- Modified files must carry prominent notices stating that you changed them;
- The software is provided "AS IS" without warranty, and the developers and contributors accept no liability for its use (see Sections 7 and 8 of the [LICENSE](LICENSE)).

**Third-party components are not covered by the Apache-2.0 grant above**: Mihomo and Sing-box (GPL-3.0), libmpv (LGPL/GPL depending on build), Anime4K (MIT), AndroidLiquidGlass (Apache-2.0), and other bundled components each remain under their upstream licenses. When redistributing or modifying those components, comply with their respective licenses (including source-code obligations for GPL components). Each component's license is as declared by its upstream repository.
