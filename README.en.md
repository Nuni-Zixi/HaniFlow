<div align="center">

# HaniFlow

**HaniFlow is an unofficial third-party Hanime1.me client combining multi-site support with built-in node/subscription proxy playback.**

Multi-Site Adapters · Manga Reader · Built-in Mihomo / Sing-box Proxy · Multi-Core Upscaling · Direct MP4 & Sniffed HLS

[简体中文](README.md) · **English** · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

---

## ✨ Key Features

### 1. 🌐 Multi-Site Independent Adapters & Manga/Gallery Reader
- **5 Fully Isolated Sites**: Native adapters for **Hanime1**, **JavChu**, **PornBest**, **HentaiClub**, and **HentaiCity** with per-site cookies, login sessions, cloud lists (favorites, likes, following, playlists), watch history, upscaling preferences, and custom download directories.
- **Tailored Discovery Experience**: Features the **Hanime1 Seasonal Preview Timeline** (browse by year/month/day and jump straight into playback), **JavChu Daily Picks Carousel**, and instant live search suggestions with cover thumbnails.
- **Built-in Manga / Gallery Reader**: Supports vertical webtoon scrolling, LTR paging, and toggleable RTL manga paging, pinch-to-zoom, single-image saving, full-book **PDF / ZIP** export, plus one-tap official URL and direct image URL sharing/copying for external downloaders.

### 2. 🛡️ Multi-Mode Proxy & Node/Subscription Kernels
- **5 Proxy Modes**: Bundles official ARM64 **Mihomo (Clash.Meta v1.19)** and **Sing-box (v1.14.9)** kernels alongside **Direct / HTTP / SOCKS5** modes—routing web requests, cover art, downloads, and video streams without Root or Android VPN permissions.
- **Universal Subscription & Protocol Support**: Imports Clash YAML, Sing-box JSON, Base64 remote subscriptions, single-node URIs, and custom configs with full bidirectional support for **AnyTLS, Hysteria2, VLESS (TLS & Reality), VMess, Trojan, Shadowsocks, and TUIC**.
- **Per-Node Probing & Permanent Status Card**: Concurrent availability and latency probing across all nodes, isolated one-click connectivity test (without auto-enabling proxy), permanent top card showing node name, country, IP:port, DNS, and **IP type (Residential vs. Broadcast/Datacenter)**, with a master ON/OFF switch and **one-tap privacy mask**.
- **Per-Video Temporary Proxy Override**: Switch proxy state or node directly inside the player for the current video only; exiting playback automatically restores your global proxy settings.

### 3. 🎬 Multi-Core Player & Anime4K Real-Time Upscaling
- **3 Switchable Player Cores**: Choose between **libmpv** (full GLSL upscaling, frame interpolation, and debanding), **ExoPlayer (Media3)** (low-power fast hardware decoding), and **Android System Player**—with temporary per-video core switching that preserves playback progress and restores your global default on exit.
- **Anime4K v4.0.1 & Adaptive Max Refresh Rate**: Includes curated anti-aliasing shader presets, custom `.glsl` shader chains, frame-sync / interpolation controls, and automatic detection & locking of the highest hardware refresh rate supported by your device's screen.
- **Colorless Liquid Glass & Privacy Protection**:
  - Real optical refraction powered by **Kyant0/AndroidLiquidGlass**, Material You Monet dynamic colors + custom Monet palette, Light/Dark themes, and 4 languages (Simplified Chinese, Traditional Chinese, English, Japanese).
  - **Global Cover Privacy Blur**: Enabled by default with zero per-frame GPU blur overhead via cached Coil transformation; toggle discreetly via **rapid multi-tap (off)** or **long-press (on)** on the Home tab, customizable from the side drawer card.
  - **Refined Controls & Picture-in-Picture**: Supports floating **Picture-in-Picture (PiP) mini-window playback** (one-tap PiP button right below Rotate Screen + remote play/pause/seek actions), collapsible player action bar, customizable gesture settings, real-time `↑/↓` network speed HUD, clean UI-free video screenshots, cutout-safe controls, and **tablet landscape split-screen playback**.

### 4. ⬇️ Direct MP4, Sniffed HLS & External Downloader Handoff
- **Versatile Download Engine**: Supports both **Direct MP4** and **Sniffed HLS (`.m3u8` + AES-128 decryption)** streaming and downloading with live `downloaded / total · speed` metrics, per-site save folders, batch select/delete (with optional local file deletion), and built-in or external viewer playback.
- **Official & Direct Link Sharing**: Share dialog on both video and gallery screens exposes both the **official page URL** and **direct media URLs** (per quality or all gallery pages) to copy or hand off directly to **ADM, 1DM, IDM+, or browser downloaders**.
- **Direct Acceleration & Background In-App Updates**: Built-in encrypted DoH, preferred Cloudflare Host, and Backup Media CDN (with temporary per-video CDN override in the player); in-app updater supports **background downloading** with live notification progress and automatic install prompt, using permanent release signing for seamless upgrades.

---

## 📦 Download & Install

- **Latest Official Release (Recommended)**: Download `arm64-v8a` (64-bit) or `armeabi-v7a` (32-bit) signed APKs from [GitHub Releases (Latest)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest).
- **All Releases**: Browse [GitHub Releases](https://github.com/Nuni-Zixi/HaniFlow/releases).

> Requires Android 8.0+ (`arm64-v8a` / `armeabi-v7a` split APKs).

---

## 🛠️ Build from Source

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 Acknowledgments

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — Real optical Liquid Glass engine
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K) — Real-time anime upscaling GLSL shaders
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/) — Core video rendering engine
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — Built-in native proxy kernels
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — Open-source community reference

---

## ⚖️ Disclaimer & License

HaniFlow is an independent, unofficial third-party open-source client licensed under **Apache License 2.0**. It is **not affiliated with, endorsed by, or officially connected to Hanime1.me or any third-party content provider**. All content is fetched directly by the user's device from publicly accessible web pages. Please comply with applicable local laws and target site terms of service.
