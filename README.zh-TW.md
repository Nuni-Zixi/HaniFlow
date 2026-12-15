<div align="center">

# HaniFlow

**原生 Android 液態玻璃多媒體用戶端**  
真實光學折射 · Anime4K v4.0.1 即時超分 · 多核心播放器 · 內建 Mihomo / Sing-box 代理核心

[English](README.md) · [简体中文](README.zh-CN.md) · **繁體中文** · [日本語](README.ja.md)

[![Build HaniFlow APK](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml/badge.svg)](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases)

</div>

---

## ✨ 核心特色

### 1. 純淨無色真液態玻璃 & 120Hz 滿幀動效
- 採用 **Kyant0/AndroidLiquidGlass** 實現真實光學折射、鏡面高光描邊與內陰影，呈現純淨無色晶透玻璃質感。
- 支援 **莫內動態取色（Material You）** 與自訂色票面板、淺色 / 深色 / 跟隨系統主題，完整內建 **繁體中文 / 简体中文 / English / 日本語** 四國語言。
- 全局高刷（`120Hz / 144Hz`）果凍彈性回饋、支援按住拖曳即時預覽切頁的懸浮液態底欄、絲滑無抽搐的分離式頂欄與分類欄。

### 2. 多核心播放器 & Anime4K v4.0.1 即時超分
- **三核心自由切換**：`libmpv`（預設，完整支援 GLSL 超分與插幀）、`Media3 / ExoPlayer`、系統 `MediaPlayer`；播放失敗時支援**僅本次影片暫時切換核心重試**，不覆寫預設設定。
- **Anime4K v4.0.1 外掛注入**：內建 7 組抗鋸齒優化檔位與自訂 `.glsl` 外掛鏈匯入，播放中熱切換不掉幀。
- **即時插幀與幀率同步**：播放器頂欄直接切換原生 / 滿幀同步 / 流暢插幀 / 絲滑樣條補幀。
- **進階播控體驗**：螢幕中央 2/3 防誤觸亮度與音量手勢、雙指縮放還原、即時 `↑/↓` 網速、純淨無 UI 截圖、右側防挖孔安全距邊按鈕，以及**平板橫向雙欄分屏播放**。

### 3. 多站點獨立適配 & 漫畫圖集閱讀器
- 統一支援 **Hanime1**、**JavChu**、**PornBest**、**HentaiClub**、**DaraDara** 五大站點，登入 Cookie、雲端片單、收藏、歷史與下載目錄完全依站點隔離。
- 內建**漫畫 / 圖集閱讀器**，支援條漫直滑、左翻與可開關日漫右翻，支援單圖儲存與整本 **PDF / ZIP** 匯出。

### 4. 內建原生 Mihomo / Sing-box 代理核心與直連優化
- 內建官方 ARM64 **Mihomo (Clash.Meta)** 與 **Sing-box** 原生核心，亦支援 **HTTP / SOCKS5** 代理，免 VPN 權限與 Root 即可轉發網頁、圖片、下載與全核心影片串流。
- 支援匯入 `vless://`、`vmess://`、`trojan://`、`ss://`、`hysteria2://`、`tuic://`、`socks5://`、`http://` 節點連結、遠端訂閱與自訂 YAML/JSON 設定。
- **一鍵連通性實測**：實測延遲、出口 IP、國家地區、DNS 與 **IP 類型（家寬 IP / 廣播·機房 IP）**，頂部狀態卡提供**一鍵打碼**隱藏敏感資訊；測試結果保留至下次測試，重啟軟體後自動清除。
- 支援站點內建加密 DoH 與 Cloudflare 優選 Host 直連加速，不支援站點自動反灰停用。

### 5. 下載管理 & 應用程式內線上更新
- 支援直鏈 **MP4** 與嗅探 **HLS（`.m3u8` + AES-128 解密）** 下載，進度條下方即時顯示 `已下載 / 總大小 · 下載速度`，支援複製下載連結、長按畫質複製直鏈與分站點自訂儲存目錄。
- 內建**線上更新**：支援 **穩定版（Release）** 與 **CI 測試版（工作流程非 Debug 建置）** 雙通道，支援啟動自動偵測更新彈窗（可於設定內手動關閉），全程採用固定正式簽章確保每次更新無縫覆蓋安裝。

---

## 📦 下載安裝

- **穩定版**：[GitHub Releases](https://github.com/Nuni-Zixi/HaniFlow/releases)
- **CI 測試版（非 Debug）**：[ci-latest 預發佈](https://github.com/Nuni-Zixi/HaniFlow/releases/tag/ci-latest) 或 [GitHub Actions](https://github.com/Nuni-Zixi/HaniFlow/actions)

> 需 Android 8.0 以上裝置（`arm64-v8a`）。

---

## 🛠️ 原始碼建置

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 致謝

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K)
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/)
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box)
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer)

---

## ⚖️ 免責聲明與授權條款

HaniFlow 為依 **Apache License 2.0** 釋出的獨立第三方開源用戶端，**與任何第三方內容網站無官方關聯或合作關係**。所有內容皆由使用者裝置直接自公開網頁擷取，請遵守當地法規與目標網站服務條款。
