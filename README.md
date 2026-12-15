<div align="center">

# HaniFlow

**Native Android Liquid Glass Media Client**  
Real Optical Refraction · Anime4K v4.0.1 Real-Time Super-Resolution · Multi-Core Player · Built-in Mihomo / Sing-box Proxy Kernels

**English** · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · [日本語](README.ja.md)

[![Build HaniFlow APK](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml/badge.svg)](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases)

</div>

---

## ✨ Highlights

### 1. True Optical Liquid Glass & 120Hz Fluid Motion
- Powered by **Kyant0/AndroidLiquidGlass** (`backdrop`) with real optical refraction, specular rim highlights, and inner shadows — pure colorless glass with zero muddy tinting.
- **Material You (Monet)** dynamic accent color extraction + custom seed color palette, Light / Dark / System themes, and 4 built-in languages (**English**, **简体中文**, **繁體中文**, **日本語**).
- Full-refresh-rate (`120Hz / 144Hz`) jelly physics, drag-to-preview floating bottom navigation bar, and smooth scroll-aware headers.

### 2. Multi-Core Player & Anime4K v4.0.1 Real-Time Shaders
- **3 Switchable Player Cores**: `libmpv` (default, full GLSL shader & frame-sync support), `Media3 / ExoPlayer`, and Android `System MediaPlayer`. Playback errors offer temporary one-video fallback without overwriting your permanent default.
- **Anime4K v4.0.1 Injection**: 7 curated presets (UltraLite / Eco, Soft B, Balanced A+A, Denoise C, High-Quality Art, Detail C+A, Line Art) plus custom `.glsl` shader chain import and live switching without frame drops.
- **Real-Time Frame Interpolation & Sync**: Live VSync / Oversample / Smooth Spline controls right in the player HUD.
- **Rich Player Experience**: Middle-2/3 safe-zone brightness/volume gestures, pinch-to-zoom, live `↑/↓` network speed indicator, pure video-frame screenshot (zero UI), display-cutout-safe right controls, and **tablet landscape 2-pane split-screen**.

### 3. Multi-Site Support & Dedicated Comic Reader
- Built-in isolated site adapters for **Hanime1**, **JavChu**, **PornBest**, **HentaiClub**, and **DaraDara** — with per-site isolated login cookies, cloud lists, favorites, watch history, download folders, and feature capability badges.
- Dedicated **Comic / Gallery Reader** supporting vertical webtoon scroll, left-to-right, and toggleable right-to-left manga pagination, plus single-image save and full-book **PDF / ZIP** export.

### 4. Built-in Native Proxy Kernels & Direct Connect
- Bundles official Android ARM64 **Mihomo (Clash.Meta)** and **Sing-box** native kernels plus **HTTP** and **SOCKS5** proxy modes — zero VPN permission or root required.
- Import `vless://`, `vmess://`, `trojan://`, `ss://`, `hysteria2://`, `tuic://`, `socks5://`, `http://` links, remote subscriptions, or raw YAML/JSON configs.
- **One-click proxy test** measuring real latency, exit IP, country/region, DNS, and IP type (Residential vs. Datacenter/Broadcast) with one-tap info masking.
- Built-in encrypted DoH & Cloudflare edge optimization for supported sites (Hanime1 / JavChu / DaraDara).

### 5. Downloader & In-App Online Updater
- Supports both direct **MP4** and **HLS (`.m3u8` + AES-128)** stream sniffing & downloading with live `downloaded / total · speed` metrics, copy link, long-press quality to copy direct stream URL, and SAF custom directories.
- Built-in **Online Updater** supporting **Stable (GitHub Releases)** and **CI Beta (Non-Debug workflow builds)** channels, optional auto-check on launch, and consistent permanent release signing for seamless in-place upgrades.

---

## 📦 Download & Install

- **Stable Releases**: [GitHub Releases](https://github.com/Nuni-Zixi/HaniFlow/releases)
- **CI Beta Builds (Non-Debug)**: [ci-latest Pre-release](https://github.com/Nuni-Zixi/HaniFlow/releases/tag/ci-latest) or [GitHub Actions](https://github.com/Nuni-Zixi/HaniFlow/actions)

> Requires Android 8.0+ (`arm64-v8a`).

---

## 🛠️ Build from Source

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 Acknowledgements & Credits

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — Optical Liquid Glass Backdrop engine
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K) — Real-time anime upscaling GLSL shaders
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/) — Core video rendering engine
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — Built-in proxy kernels
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — Community reference

---

## ⚖️ Disclaimer & License

HaniFlow is an independent open-source third-party client licensed under the **Apache License 2.0**. It is **not affiliated with, endorsed by, or officially connected to** any third-party content websites. All content is fetched directly from public web pages by the user's device; please comply with local laws and website terms of service.
