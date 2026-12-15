<div align="center">

# HaniFlow

**HaniFlow 是一個非官方第三方 Hanime1.me 客戶端，本客戶端結合多站點以及支援節點/訂閱代理播放。**

多站點獨立適配 · 漫畫閱讀器 · 內建 Mihomo / Sing-box 代理核心 · 多核心超分播放 · 直連 MP4 與嗅探 HLS

[简体中文](README.md) · [English](README.en.md) · **繁體中文** · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

---

## ✨ 核心特性

### 1. 🌐 多站點獨立適配 & 漫畫圖集閱讀器
- **五站獨立隔離架構**：深度適配 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**HentaiCity** 五大站點；各站點的登入工作階段、Cookie、雲端收藏 / 點讚 / 關注 / 播放清單、本地歷史、超分策略與自訂下載目錄完全隔離，切換站點不掉登入。
- **站點專屬瀏覽體驗**：主頁支援 **Hanime1 新番預告時間軸**（按年 / 月 / 日瀏覽並直達播放）、**JavChu 每日精選連續輪播**，以及即時聯想搜尋下拉（含縮圖封面與標題直達）。
- **專業漫畫 / 圖集閱讀器**：原生支援條漫直滑、左翻與可切換日漫右翻模式，支援雙指縮放與雙擊放大，提供單圖高清儲存、整本 **PDF / ZIP** 打包匯出，以及官方原頁連結與全部圖片直連的一鍵複製和外置下載器喚起。

### 2. 🛡️ 多模式代理 & 節點/訂閱核心
- **五大代理模式**：原生內建官方 ARM64 **Mihomo (Clash.Meta v1.19)** 與 **Sing-box (v1.14.9)** 雙核心，並支援 **直連 / HTTP / SOCKS5** 代理，無需 Root 或系統 VPN 權限即可完整接管網頁瀏覽、封面載入、資源下載與全核心影片串流播放。
- **全協定訂閱與互通**：無縫解析 Clash YAML、Sing-box JSON、Base64 遠端訂閱、單行節點連結與自訂設定，完整支援並在雙核心間互通 **AnyTLS / Hysteria2 / VLESS (TLS & Reality) / VMess / Trojan / Shadowsocks / TUIC** 等熱門協定。
- **節點測速與隱私狀態列**：支援全節點併發可用性與延遲實測、獨立一鍵連通性檢測（僅測速不自動開啟代理），頂部常駐卡片即時顯示目前節點、國家地區、IP:連接埠、DNS 與 **IP 類型（家寬 / 廣播 IP）**，內建獨立代理總開關與**一鍵打碼**。
- **單影片臨時代理覆蓋**：播放頁內建快捷代理彈窗，可僅為目前影片臨時開關代理或切換節點，退出目前播放頁面後自動恢復全域代理設定。

### 3. 🎬 多核心播放器 & Anime4K 即時超分
- **三核心自由切換**：整合 **libmpv**（完整支援 GLSL 超分、補幀與去色帶）、**ExoPlayer (Media3)**（原生低功耗硬解快啟）與 **Android 系統播放器**；播放頁支援**僅針對目前影片臨時切換核心並無縫續播**，退出自動恢復全域預設核心。
- **Anime4K v4.0.1 外掛注入與高刷自適應**：內建多檔精調無鋸齒超分管線及自訂 `.glsl` 外掛鏈熱切換，支援即時幀率同步 / 插幀調節，並自動識別裝置螢幕支援的最高重新整理率動態鎖定滿幀運作。
- **純淨液態玻璃 & 防社死隱私保護**：
  - 基於 **Kyant0/AndroidLiquidGlass** 打造的純淨無色光學液態玻璃介面，支援莫奈動態取色、自訂莫奈調色板、深淺色主題與中簡 / 中繁 / 英 / 日四國語言。
  - **全域封面預設模糊遮罩**：採用零逐幀 GPU 開銷的預快取模糊機制，預設開啟防社死保護；支援底欄「首頁」按鍵**快速多次點擊關閉 / 長按開啟**，並可在左側邊欄小卡片自由自訂點擊次數與長按時長。
  - **精細化播控與小窗子母畫面**：支援**子母畫面（PiP）懸浮小窗播放**（播放頁旋轉螢幕按鈕下方一鍵開啟，支援小窗播控與切回桌面無縫續播）、功能按鈕一鍵摺疊、自訂手勢面板、即時 `↑/↓` 網速顯示、無 UI 純淨截圖、右側防挖孔安全距邊控制項，以及**平板橫螢幕左右雙欄分屏播放**。

### 4. ⬇️ 直連 MP4、嗅探 HLS 與高速下載
- **全格式下載引擎**：原生支援 **直連 MP4** 與 **嗅探 HLS（`.m3u8` 自動解析與 AES-128 解密）** 播放與離線下載；下載任務即時顯示 `已下載 / 總大小 · 下載速度`，支援分站點自訂儲存目錄、全選批次刪除（可選同步刪除本地檔案）以及內建 / 第三方播放器與圖庫開啟。
- **官方連結與直連外置下載**：播放頁與漫畫頁內建分享卡片，同時提供**官方原頁連結**與**多畫質媒體直連**，支援一鍵複製、系統分享，或直接呼叫 **ADM / 1DM / IDM+ / 瀏覽器** 等外置下載器下載影片與圖片。
- **智慧直連與背景線上更新**：支援內建加密 DoH、Cloudflare 優選 Host 與備用媒體 CDN（播放頁內可針對單影片臨時調整線路，退出自動恢復全域設定）；應用內更新彈窗支援**一鍵轉入背景下載升級**（通知列即時進度，下載完成自動喚起安裝），全程保持固定正式簽章平滑覆蓋安裝。

---

## 📦 下載安裝

- **正式發行版（推薦）**：前往 [GitHub Releases 最新版本](https://github.com/Nuni-Zixi/HaniFlow/releases/latest) 下載 `arm64-v8a`（主流 64 位元）或 `armeabi-v7a`（32 位元）正式簽章安裝包。
- **所有歷史版本**：瀏覽 [GitHub Releases 列表](https://github.com/Nuni-Zixi/HaniFlow/releases)。

> 執行需求：Android 8.0 及以上系統（提供 `arm64-v8a` / `armeabi-v7a` 雙架構安裝包）。

---

## 🛠️ 原始碼建置

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 致謝

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — 真實光學液態玻璃引擎
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K) — 即時動漫超分 GLSL 著色器
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/) — 核心影片算繪引擎
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — 內建原生代理核心
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — 開源社群參考

---

## ⚖️ 免責聲明與開源協議

HaniFlow 為基於 **Apache License 2.0** 發布的獨立非官方第三方開源客戶端，**與 Hanime1.me 及任何第三方內容網站無任何官方關聯或背書**。所有資料均由使用者裝置直接存取公開網路資源取得，請自覺遵守所在地法律法規及目標網站服務條款。
