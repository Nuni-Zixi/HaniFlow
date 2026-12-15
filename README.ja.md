<div align="center">

# HaniFlow

**HaniFlow は非公式のサードパーティ Hanime1.me クライアントであり、マルチサイト対応とノード／サブスクリプションによるプロキシ再生を統合しています。**

マルチサイト独立対応 · 漫画リーダー · 内蔵 Mihomo / Sing-box プロキシ · マルチコア超解像再生 · 直リンク MP4 & HLS スニッフィング

[简体中文](README.md) · [English](README.en.md) · [繁體中文](README.zh-TW.md) · **日本語**

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://www.apache.org/licenses/LICENSE-2.0)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

---

## ✨ 主な機能

### 1. 🌐 マルチサイト独立対応 & 漫画・ギャラリーリーダー
- **5 サイト完全分離設計**：**Hanime1**・**JavChu**・**PornBest**・**HentaiClub**・**HentaiCity** に独立対応。サイトごとにログイン状態、Cookie、クラウドお気に入り／高評価／フォロー／プレイリスト、視聴履歴、超解像設定、ダウンロード保存先を完全に分離。
- **サイト別ブラウジング体験**：**Hanime1 新作予告タイムライン**（年・月・日別一覧から直接再生）、**JavChu デイリーピックアップカルーセル**、サムネイル付きリアルタイム検索サジェストを搭載。
- **専用漫画・ギャラリーリーダー**：縦スクロール（Webtoon）、左めくり、切替可能な右めくり（日本式漫画）モードに対応。ピンチズーム、単一画像保存、全ページ **PDF / ZIP** エクスポート、公式リンクおよび全画像直リンクの一括コピー・外部ダウンローダー連携に対応。

### 2. 🛡️ マルチモードプロキシ & ノード／サブスクリプションコア
- **5 種類のプロキシモード**：公式 ARM64 ネイティブ **Mihomo (Clash.Meta v1.19)** および **Sing-box (v1.14.9)** コアを内蔵し、**直接接続 / HTTP / SOCKS5** にも対応。Root や Android VPN 権限不要で、Web・サムネイル・ダウンロード・全再生コアの通信を完結。
- **幅広いプロトコル・サブスクリプション互換**：Clash YAML、Sing-box JSON、Base64 リモートサブスクリプション、単体 URI、カスタム設定に対応し、**AnyTLS / Hysteria2 / VLESS (TLS & Reality) / VMess / Trojan / Shadowsocks / TUIC** を両コア間で相互利用可能。
- **全ノード並列疎通テスト & 常駐ステータスカード**：全ノードの稼働状況・実測レイテンシを並列計測。ワンクリック疎通テスト（自動有効化せず計測のみ）に加え、上部常駐カードで現在ノード・国地域・IP:ポート・DNS・**IP 種別（住宅用 / ブロードキャスト IP）**を表示し、独立 ON/OFF スイッチと**ワンタップマスク**を搭載。
- **再生画面の一時プロキシ切替**：再生画面内から現在視聴中の動画のみ一時的にプロキシ ON/OFF やノード変更が可能。再生画面を閉じると自動で全体設定に復元。

### 3. 🎬 マルチコアプレーヤー & Anime4K リアルタイム超解像
- **3 種類の再生コア**：**libmpv**（Anime4K GLSL 超解像・フレーム補間・バンディング低減対応）、**ExoPlayer (Media3)**（省電力ハードウェアデコード高速起動）、**Android 標準プレーヤー**を自由に切替可能。再生画面からの一時切替は現在の再生位置を維持し、終了時に既定コアへ自動復元。
- **Anime4K v4.0.1 シェーダー注入 & 最高リフレッシュレート自動検出**：ジャギーを抑えた精選プリセットおよびカスタム `.glsl` チェーンの即時切替、フレーム同期・補間調整に対応し、端末ディスプレイがサポートする最高リフレッシュレートを自動検出してフルフレーム駆動します。
- **無色リキッドグラス UI & プライバシー保護**：
  - **Kyant0/AndroidLiquidGlass** によるリアルな光学屈折ガラス UI、Material You Monet 動的配色・カスタムパレット、ライト／ダーク切替、4 言語 UI に対応。
  - **全体カバーぼかしマスク（既定有効）**：キャッシュ型ぼかし変換によりフレーム低下ゼロでサムネイルを保護。下部バーの「ホーム」ボタン**連続タップで解除／長押しで再有効化**でき、サイドバーの小カードから回数・秒数を自由にカスタマイズ可能。
  - **快適な操作性 & ピクチャーインピクチャー小窓再生**：**小窓（PiP）フローティング再生**（画面回転ボタン直下からワンタップ起動・小窓内リモコン操作対応）、操作ボタン一括折りたたみ、ジェスチャー設定パネル、リアルタイム `↑/↓` 通信速度表示、UI なしの純粋スクリーンショット、パンチホール回避配置、**タブレット横画面 2 ペイン表示**に対応。

### 4. ⬇️ 直リンク MP4・スニッフィング HLS・外部ダウンローダー連携
- **多彩なダウンロード機能**：**直リンク MP4** および **スニッフィング HLS（`.m3u8` + AES-128 自動復号）** の再生・高速ダウンロードに対応。進捗バー下部に `取得済み / 総サイズ · 速度` をリアルタイム表示し、サイト別保存先指定、一括選択削除（ローカルファイル同時削除対応）、内蔵／外部プレーヤー起動に対応。
- **公式リンク & 直リンク共有**：動画・漫画画面の共有ダイアログから**公式ページ URL** と**画質別メディア直リンク**をコピー・共有できるほか、**ADM / 1DM / IDM+ / ブラウザ** などの外部ダウンローダーへ直接渡してダウンロード可能。
- **直接接続最適化 & バックグラウンド更新**：内蔵暗号化 DoH・Cloudflare 優先ホスト・予備メディア CDN に対応（再生画面で動画ごとの一時切替可）。アプリ内更新ダイアログから**バックグラウンドダウンロード**へ移行でき、通知バーで進捗を確認しつつ完了時に自動でインストール画面を起動します（同一の正式署名で上書き更新可能）。

---

## 📦 ダウンロード & インストール

- **最新正式リリース（推奨）**：[GitHub Releases 最新版](https://github.com/Nuni-Zixi/HaniFlow/releases/latest) から `arm64-v8a`（64bit）または `armeabi-v7a`（32bit）正式署名 APK をダウンロード。
- **すべてのリリース**：[GitHub Releases 一覧](https://github.com/Nuni-Zixi/HaniFlow/releases)。

> 対応環境：Android 8.0 以上（`arm64-v8a` / `armeabi-v7a` 両対応 APK）。

---

## 🛠️ ソースからビルド

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 謝辞

- [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) — 光学リキッドグラスエンジン
- [bloc97/Anime4K](https://github.com/bloc97/Anime4K) — リアルタイムアニメ超解像 GLSL シェーダー
- [mpv-android](https://github.com/mpv-android/mpv-android) / [libmpv](https://mpv.io/) — コア動画レンダリングエンジン
- [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) & [SagerNet/sing-box](https://github.com/SagerNet/sing-box) — 内蔵ネイティブプロキシコア
- [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) — オープンソースコミュニティ参考

---

## ⚖️ 免責事項 & ライセンス

HaniFlow は **Apache License 2.0** に基づき公開されている独立した非公式サードパーティ製オープンソースクライアントであり、**Hanime1.me およびその他すべての外部コンテンツサイトと公式な関係・提携はありません**。すべてのデータは利用者端末から公開 Web ページへ直接アクセスして取得されます。各地域の法令および対象サイトの利用規約を遵守してご利用ください。
