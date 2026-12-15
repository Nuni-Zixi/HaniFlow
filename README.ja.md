<div align="center">

# HaniFlow

**ネイティブ Android リキッドグラス・メディアクライアント**  
リアル光学屈折 · Anime4K v4.0.1 リアルタイム超解像 · マルチコア再生 · Mihomo / Sing-box プロキシコア内蔵

[English](README.md) · [简体中文](README.zh-CN.md) · [繁體中文](README.zh-TW.md) · **日本語**

[![Build HaniFlow APK](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml/badge.svg)](https://github.com/Nuni-Zixi/HaniFlow/actions/workflows/build.yml)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases)

</div>

---

## ✨ 主な機能

### 1. 無色透明リキッドグラス UI & 120Hz スムーズアニメーション
- **Kyant0/AndroidLiquidGlass** によるリアルな光学屈折・スペキュラハイライト・インナーシャドウを採用。濁りのない透明ガラス表現を実現。
- **Material You（モネ動的配色）** とカスタムカラーパネル、ライト / ダーク / システム連動テーマ、**日本語 / English / 简体中文 / 繁體中文** の 4 言語を標準搭載。
- `120Hz / 144Hz` 高リフレッシュレート対応のゼリー弾性フィードバック、ドラッグ切替対応のフローティングナビバー、スクロール連動ヘッダーを搭載。

### 2. マルチコアプレイヤー & Anime4K v4.0.1 リアルタイム超解像
- **3 種類の再生コア切替**：`libmpv`（標準・GLSL シェーダー＆フレーム補間対応）、`Media3 / ExoPlayer`、システム `MediaPlayer`。再生エラー時は**その動画のみ一時的に別コアへ切替**でき、設定の標準コアは変更しません。
- **Anime4K v4.0.1 シェーダー注入**：アンチエイリアス最適化済み 7 プリセットと外部 `.glsl` チェーン読み込みに対応し、再生中のリアルタイム切替も快適。
- **フレーム補間・同期**：プレイヤー上部から原画 / 画面同期 / スムーズ補間 / スプライン補間を即時切替。
- **充実の再生コントロール**：誤操作防止の中央 2/3 輝度・音量ジェスチャー、ピンチズーム、リアルタイム `↑/↓` 通信速度表示、UI なし純粋フレームスクリーンショット、パンチホール回避の右側配置ボタン、**タブレット横画面 2 ペイン分割表示**に対応。

### 3. マルチサイト対応 & 専用コミックリーダー
- **Hanime1**・**JavChu**・**PornBest**・**HentaiClub**・**DaraDara** の 5 サイトに対応。ログインセッション、クラウドリスト、お気に入り、履歴、保存先フォルダをサイトごとに完全分離管理。
- 縦スクロール・左開き・切替可能な右開き（日本の漫画向け）対応の**コミック / ギャラリーリーダー**と、単一画像保存・一括 **PDF / ZIP** エクスポート機能を搭載。

### 4. Mihomo / Sing-box 原生プロキシコア内蔵 & 直接接続最適化
- 公式 ARM64 版 **Mihomo (Clash.Meta)** と **Sing-box** コアをアプリ内に内蔵し、**HTTP / SOCKS5** プロキシにも対応。VPN 権限や Root 不要でアプリ内の全通信・画像・ダウンロード・動画再生をプロキシ経由で実行可能。
- `vless://`、`vmess://`、`trojan://`、`ss://`、`hysteria2://`、`tuic://`、`socks5://`、`http://` リンク、サブスクリプション URL、カスタム YAML/JSON をインポート可能。
- **ワンタップ接続テスト**：実測レイテンシ、出口 IP、国・地域、DNS、**IP 種別（家庭用回線 IP / データセンター・ブロードキャスト IP）** を表示。上部ステータスカードには**一括マスク**ボタンを搭載し、テスト結果はアプリ再起動時に自動クリアされます。

### 5. 高機能ダウンローダー & アプリ内オンラインアップデート
- 直リンク **MP4** および **HLS（`.m3u8` + AES-128 復号）** に対応。プログレスバー下に `ダウンロード済み / 合計サイズ · 速度` をリアルタイム表示し、リンクコピーや画質ボタン長押しによる直リンクコピーにも対応。
- **オンラインアップデート**：**安定版（GitHub Releases）** と **CI ベータ版（非 Debug ビルド）** を選択可能。起動時自動チェック＆ポップアップ通知（設定からオン/オフ可能）と固定署名により、毎回スムーズに上書き更新できます。

---

## 📦 ダウンロード

- **安定版**：[GitHub Releases](https://github.com/Nuni-Zixi/HaniFlow/releases)
- **CI ベータ版（非 Debug）**：[ci-latest プレリリース](https://github.com/Nuni-Zixi/HaniFlow/releases/tag/ci-latest) / [GitHub Actions](https://github.com/Nuni-Zixi/HaniFlow/actions)

> 対応環境：Android 8.0 以上（`arm64-v8a`）

---

## 🛠️ ビルド方法

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 クレジット

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K)
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/)
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box)
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer)

---

## ⚖️ 免責事項・ライセンス

HaniFlow は **Apache License 2.0** のもとで公開される独立したサードパーティ製オープンソースクライアントであり、**いかなる外部コンテンツサイトとも公式な関係・提携はありません**。すべてのコンテンツは利用者の端末から公開ウェブページへ直接アクセスして取得されます。各地域の法令および各サイトの利用規約を遵守してご利用ください。
