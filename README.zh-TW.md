<div align="center">

<img src="docs/assets/header.svg" alt="HaniFlow" width="100%">

<h1>HaniFlow</h1>

**HaniFlow 是一個非官方第三方多站點客戶端，內建節點/訂閱代理與多核心播放器，支援 Anime4K 即時畫質增強。**

多站點獨立適配 · 漫畫閱讀器 · 內建 Mihomo / Sing-box 代理核心 · Anime4K 畫質增強 · 直連 MP4 與嗅探 HLS

[简体中文](README.md) · [English](README.en.md) · **繁體中文** · [日本語](README.ja.md)

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

> ⚠️ **使用前請先閱讀文末[免責聲明](#️-免責聲明)**：本應用為非官方第三方客戶端，與所適配的各站點無任何隸屬、合作或背書關係；僅供年滿 18 歲（或所在地法定成年年齡）的使用者使用。

---

## 📸 介面截圖

<table>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/home-site-switch.jpg" width="180" height="393" alt="首頁五站切換"><br><sub>首頁 · 五站</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/search-discover.jpg" width="180" height="393" alt="發現搜尋頁"><br><sub>發現 · 搜尋</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-history.jpg" width="180" height="393" alt="片庫歷史"><br><sub>片庫 · 歷史</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-followed-authors.jpg" width="180" height="393" alt="關注的作者"><br><sub>片庫 · 作者</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/privacy-mask.jpg" width="180" height="393" alt="全域封面隱私遮罩"><br><sub>隱私遮罩</sub></td>
  </tr>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-account.jpg" width="180" height="393" alt="設定帳號"><br><sub>設定 · 帳號</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-anime4k.jpg" width="180" height="393" alt="Anime4K 超分檔位"><br><sub>設定 · Anime4K</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-mpv.jpg" width="180" height="393" alt="MPV 解碼與算繪"><br><sub>設定 · MPV</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-network.jpg" width="180" height="393" alt="代理與網路"><br><sub>設定 · 代理</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-update.jpg" width="180" height="393" alt="線上更新"><br><sub>設定 · 更新</sub></td>
  </tr>
</table>

<sub>截圖為 v3.14.10 真機介面，封面預設模糊遮罩、帳號資訊已打碼。</sub>

---

## ✨ 核心特性

### 1. 🌐 多站點獨立適配 & 漫畫圖集閱讀器
- **五站獨立隔離**：適配 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**HentaiCity** 五個站點；各站的登入工作階段、Cookie、本地歷史與收藏、超分偏好、下載目錄按站點隔離，切換站點不串資料。雲端清單（收藏 / 點讚 / 關注 / 播放清單）等功能按各站點實際能力提供——例如雲端清單僅 Hanime1 與 JavChu 支援，登入支援 Hanime1、JavChu 與 HentaiCity，不支援的入口在介面上隱藏或置灰，不做假功能。
- **搜尋與發現**：關鍵字聯想下拉（帶封面縮圖）、分類與排序膠囊、捲動近底自動分頁；過期請求自動取消，切站或改詞不會串出舊結果。
- **漫畫 / 圖集閱讀器**（HentaiClub 等圖集站）：條漫直滑、左翻與可切換日漫右翻、雙指縮放，單圖儲存、整本 **PDF / ZIP** 匯出，官方原頁與圖片直連一鍵複製。

### 2. 🛡️ 多模式代理 & 節點/訂閱核心
- **五種代理模式**：內建 **Mihomo** 與 **Sing-box** 雙核心，並支援**直連 / HTTP / SOCKS5**；無需 Root 或系統 VPN 權限，代理涵蓋瀏覽、封面、下載與影片串流。
- **雙核心資料獨立**：Mihomo 與 Sing-box 的節點、訂閱、自訂設定**分開儲存、互不干擾**，切換核心不會覆蓋另一邊的資料；訂閱重新整理只替換訂閱節點，手動新增的節點保留。
- **協定與訂閱**：解析 Clash YAML、Sing-box JSON、Base64 訂閱、單行節點連結與自訂設定，支援 AnyTLS / Hysteria2 / VLESS（TLS & Reality）/ VMess / Trojan / Shadowsocks / TUIC 等協定。
- **節點測速與狀態**：全節點批次延遲測速（失敗時顯示具體錯誤）、一鍵連通性檢測；線路標籤顯示核心、出口國家/地區與延遲；單影片臨時代理覆蓋，退出播放自動恢復全域設定。

### 3. 🎬 多核心播放器 & Anime4K 即時超分
- **三核心切換**：**libmpv**（GLSL 超分、去色帶）、**ExoPlayer (Media3)**（低功耗硬解）、**Android 系統播放器**；播放頁可臨時切換核心並續播，退出恢復全域預設。
- **Anime4K 超分**（動漫站點）：檔位用樸素命名——自動（按源解析度）/ 關閉 / 輕量修復 / 修復+超分 / 柔和修復+超分 / 降噪超分 / 線條加深變細（風格）/ 自訂著色器鏈，說明裡寫清適用源與 GPU 開銷；支援匯入外部 `.glsl` 外掛鏈。
- **幀率同步與幀混合**：提供原生幀率直出、對齊螢幕重新整理率的幀同步，以及 mpv 的幀混合平滑（相鄰幀疊化，**不是運動估計補幀，也不是 AI 插幀**），效果因片源而異。
- **液態玻璃介面 & 隱私**：基於 Kyant0/AndroidLiquidGlass 的液態玻璃 UI，莫奈動態取色、深淺色主題、四語言介面（簡中 / 繁中 / 英 / 日）；**全域封面模糊遮罩預設開啟**防社死，底欄「首頁」快速連點關閉、長按開啟；支援子母畫面小窗、自訂手勢、即時網速顯示、平板橫螢幕雙欄。

### 4. ⬇️ 下載與線上更新
- **下載引擎**：直連 MP4 與 HLS（`.m3u8` 解析、AES-128 解密）播放與離線下載，分站點儲存目錄、批次管理；官方原頁與媒體直連可複製、分享或交給外部下載器。
- **直連加速**：內建加密 DoH；Cloudflare 優選 Host 與備用媒體 CDN 按站點能力提供（僅支援的站點顯示入口）。
- **線上更新雙通道**：應用內檢測 **CI 測試版** 與 **正式 Release 穩定版**，背景下載、通知列進度、完成喚起安裝；全程固定正式簽章，可直接覆蓋升級。

---

## 📦 下載安裝

- **正式發行版（推薦）**：前往 [GitHub Releases 最新版本](https://github.com/Nuni-Zixi/HaniFlow/releases/latest) 下載 `arm64-v8a`（主流 64 位元）或 `armeabi-v7a`（32 位元）正式簽章安裝包。
- **所有歷史版本**：查看 [GitHub Releases 列表](https://github.com/Nuni-Zixi/HaniFlow/releases)。

> 執行需求：Android 8.0 及以上系統（提供 `arm64-v8a` / `armeabi-v7a` 雙架構安裝包）。

---

## 🛠️ 原始碼建置

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 致謝與第三方元件

本專案使用了以下開源元件，各元件遵循其自身授權（詳見[開源協議](#-開源協議)）：

| 元件 | 用途 | 授權 |
| --- | --- | --- |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | 液態玻璃介面引擎 | Apache-2.0 |
| [bloc97/Anime4K](https://github.com/bloc97/Anime4K) | 即時動漫超分 GLSL 著色器 | MIT |
| [mpv / libmpv](https://mpv.io/)（經 mpv-android） | 核心影片算繪引擎 | LGPL-2.1-or-later / GPL-2.0-or-later（依建置方式，以上游為準） |
| [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) | 內建代理核心 | GPL-3.0 |
| [SagerNet/sing-box](https://github.com/SagerNet/sing-box) | 內建代理核心 | GPL-3.0 |
| AndroidX / Jetpack Compose / Media3、OkHttp、Coil | UI、播放、網路與圖片載入 | Apache-2.0 |
| [jsoup](https://jsoup.org/) | HTML 解析 | MIT |
| [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) | 開源社群參考 | 以其上游倉庫為準 |

---

## ⚖️ 免責聲明

**請在使用本應用前仔細閱讀以下條款。下載、安裝或使用本應用，即視為你已理解並同意本聲明。**

1. **非官方第三方客戶端**：HaniFlow 是獨立開發的非官方第三方客戶端，與 **Hanime1、JavChu、PornBest、HentaiClub、HentaiCity** 及其各自營運方**無任何隸屬、合作、授權、贊助或背書關係**。上述站名、商標、標識及其內容的一切權利歸各自權利人所有；本專案提及這些名稱僅為說明適配對象。
2. **不託管任何內容**：本應用**不託管、不儲存、不上傳、不分發**任何影片、圖片、漫畫或其他媒體內容，也不提供內容索引服務。所有內容均由使用者裝置在使用者操作下直接向第三方站點請求並呈現，內容的版權與合法性由原作者及站點負責。
3. **年齡限制**：本應用適配的站點包含成人內容，**僅供年滿 18 歲（或你所在地法定成年年齡）的使用者使用**。未成年使用者請勿下載、安裝或使用。
4. **合規與風險自負**：你須自行確保使用行為符合你所在國家/地區的法律法規，並遵守各目標站點的服務條款。因使用本應用產生的帳號封禁、流量費用、網路與法律等一切風險與後果，由使用者自行承擔。
5. **帳號與 Cookie**：登入功能需要你自願提供自己的帳號憑證或 Cookie；這些資訊僅保存在本機應用私有儲存中（按站點隔離），本應用不會將其上傳至開發者伺服器。請勿向任何人分享你的帳號憑證；因憑證洩露造成的損失與本專案無關。
6. **代理與節點**：內建 Mihomo / Sing-box 及 HTTP / SOCKS5 等代理功能僅為通用網路工具，節點與訂閱均由使用者自行匯入。你對所用節點的來源、合法性及其用途負全部責任；請勿將代理功能用於任何違法活動。
7. **下載與版權**：下載功能僅供個人學習與合理使用。請尊重內容版權，未經權利人許可不得複製、傳播、公開放映或用於商業用途。
8. **可用性與擔保**：第三方站點改版、封禁或下線都可能導致部分或全部功能失效，本專案**不保證持續可用**，也不承諾適配所有站點變更。本軟體按「現狀」（AS IS）提供，**不附帶任何明示或默示擔保**；在適用法律允許的最大範圍內，開發者與貢獻者不對因使用或無法使用本軟體造成的任何直接或間接損失負責（與 Apache-2.0 第 7、8 條一致）。
9. **侵權聯繫**：如你是相關權利人，認為本專案涉及侵權，請透過 [GitHub Issues](https://github.com/Nuni-Zixi/HaniFlow/issues) 聯繫，我們會在核實後及時處理。

---

## 📜 開源協議

本專案**自有原始碼**以 [Apache License 2.0](LICENSE) 發布：

- 你可以自由使用、複製、修改、合併、發布與分發本專案程式碼，包括商業用途；
- 再分發時須保留版權聲明、授權聲明與歸屬聲明，並隨附一份 Apache-2.0 授權文本；
- 修改過的檔案須作出顯著標註，說明你改動了該檔案；
- 本軟體按「現狀」提供，無任何擔保，開發者與貢獻者不承擔使用責任（詳見 [LICENSE](LICENSE) 第 7、8 條）。

**第三方元件不在上述 Apache-2.0 授權範圍內**：安裝包中包含的 Mihomo、Sing-box（GPL-3.0）、libmpv（LGPL/GPL，依建置方式）、Anime4K（MIT）、AndroidLiquidGlass（Apache-2.0）等元件，各自遵循其上游授權；分發或修改這些元件時，請遵守其對應授權的要求（如 GPL 元件的原始碼提供義務）。各元件授權以其上游倉庫的聲明為準。
