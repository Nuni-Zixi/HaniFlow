<div align="center">

<img src="docs/assets/header.svg" alt="HaniFlow" width="100%">

<h1>HaniFlow</h1>

**HaniFlow は非公式のサードパーティ製マルチサイトクライアントです。ノード／サブスクリプション対応プロキシと、Anime4K リアルタイム画質向上に対応したマルチコアプレーヤーを内蔵しています。**

マルチサイト独立対応 · 漫画リーダー · 内蔵 Mihomo / Sing-box プロキシ · Anime4K 画質向上 · 直リンク MP4 & HLS スニッフィング

[简体中文](README.md) · [English](README.en.md) · [繁體中文](README.zh-TW.md) · **日本語**

[![GitHub Release](https://img.shields.io/github/v/release/Nuni-Zixi/HaniFlow?label=Release&color=blue)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(ARM64%20%7C%20ARMv7)-3DDC84.svg)](https://github.com/Nuni-Zixi/HaniFlow/releases/latest)

</div>

> ⚠️ **ご利用前に末尾の[免責事項](#️-免責事項)をお読みください**：本アプリは非公式のサードパーティ製クライアントであり、対応する各サイトとの提携・公認関係は一切ありません。18 歳以上（または居住地の法定成人年齢以上）の方のみご利用いただけます。

---

## 📸 スクリーンショット

<table>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/home-site-switch.jpg" width="180" height="393" alt="ホームとサイト切替"><br><sub>ホーム · サイト</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/search-discover.jpg" width="180" height="393" alt="発見・検索"><br><sub>発見 · 検索</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-history.jpg" width="180" height="393" alt="ライブラリ履歴"><br><sub>ライブラリ · 履歴</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/library-followed-authors.jpg" width="180" height="393" alt="フォロー中の作者"><br><sub>ライブラリ · 作者</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/privacy-mask.jpg" width="180" height="393" alt="全体カバープライバシーマスク"><br><sub>プライバシー</sub></td>
  </tr>
  <tr>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-account.jpg" width="180" height="393" alt="アカウント設定"><br><sub>設定 · アカウント</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-anime4k.jpg" width="180" height="393" alt="Anime4K プリセット"><br><sub>設定 · Anime4K</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-mpv.jpg" width="180" height="393" alt="MPV デコードとレンダリング"><br><sub>設定 · MPV</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-network.jpg" width="180" height="393" alt="プロキシとネットワーク設定"><br><sub>設定 · プロキシ</sub></td>
    <td width="20%" align="center" valign="top"><img src="docs/screenshots/settings-update.jpg" width="180" height="393" alt="アプリ内更新"><br><sub>設定 · 更新</sub></td>
  </tr>
</table>

<sub>v3.14.10 の実機スクリーンショットです。カバーは既定のプライバシーマスクでぼかされ、アカウント情報は伏せられています。</sub>

---

## ✨ 主な機能

### 1. 🌐 マルチサイト独立対応 & 漫画・ギャラリーリーダー
- **5 サイト完全分離**：**Hanime1**・**JavChu**・**PornBest**・**HentaiClub**・**HentaiCity** に対応し、サイトごとにログイン状態、Cookie、ローカル履歴とお気に入り、超解像設定、ダウンロード保存先を分離。機能は各サイトの実際の対応状況に従います。たとえばクラウドリスト（お気に入り／高評価／フォロー／プレイリスト）は Hanime1 と JavChu のみ、ログインは Hanime1・JavChu・HentaiCity のみ対応で、非対応の入口は非表示またはグレーアウトされ、見せかけの機能はありません。
- **検索と発見**：サムネイル付きキーワードサジェスト、ジャンル・並び替えチップ、下部近傍での自動ページ読み込み。古いリクエストは自動キャンセルされ、サイト切替や入力変更で旧結果が混ざることはありません。
- **漫画・ギャラリーリーダー**（HentaiClub などのギャラリーサイト）：縦スクロール、左めくりと切替可能な右めくり、ピンチズーム、単一画像保存、全ページ **PDF / ZIP** エクスポート、公式リンクと画像直リンクのワンタップコピー。

### 2. 🛡️ マルチモードプロキシ & ノード／サブスクリプションコア
- **5 種類のプロキシモード**：**Mihomo** と **Sing-box** の両コアを内蔵し、**直接接続 / HTTP / SOCKS5** にも対応。Root や Android VPN 権限なしで、ブラウジング・カバー・ダウンロード・動画ストリームをカバーします。
- **コアごとの独立データ**：Mihomo と Sing-box のノード、サブスクリプション、カスタム設定は**分離して保存され、互いに上書きしません**。サブスクリプション更新では購読ノードのみが置換され、手動追加したノードは保持されます。
- **プロトコルとサブスクリプション**：Clash YAML、Sing-box JSON、Base64 サブスクリプション、単体 URI、カスタム設定に対応し、AnyTLS / Hysteria2 / VLESS（TLS & Reality）/ VMess / Trojan / Shadowsocks / TUIC などを利用できます。
- **疎通テストとステータス**：全ノード一括レイテンシ計測（失敗時は具体的なエラーを表示）、ワンクリック疎通テスト、コア・出口国／地域・レイテンシを示すルートラベル。再生画面での一時プロキシ切替は終了時に全体設定へ復元されます。

### 3. 🎬 マルチコアプレーヤー & Anime4K リアルタイム超解像
- **3 種類の再生コア**：**libmpv**（GLSL 超解像・バンディング低減）、**ExoPlayer (Media3)**（省電力ハードウェアデコード）、**Android 標準プレーヤー**。再生画面からの一時切替は位置を維持し、終了時に既定コアへ復元します。
- **Anime4K 超解像**（アニメサイト）：分かりやすい名称のプリセット——自動（ソース解像度による）/ オフ / 軽量修復 / 修復+超解像 / 柔らかい修復+超解像 / ノイズ除去超解像 / 線画強調・細線化（スタイル）/ カスタムシェーダーチェーン——各プリセットに対象ソースと GPU 負荷を明記。外部 `.glsl` チェーンのインポートにも対応します。
- **フレーム同期とフレームブレンド**：ネイティブフレームレート出力、ディスプレイリフレッシュレートへのフレーム同期、および mpv のフレームブレンド（隣接フレームのクロスフェード平滑化。**モーション推定による補間でも AI フレーム生成でもありません**）。効果はソースにより異なります。
- **リキッドグラス UI & プライバシー**：Kyant0/AndroidLiquidGlass による光学リキッドグラス UI、Monet 動的配色、ライト／ダーク切替、4 言語 UI。**全体カバーぼかしマスクは既定で有効**で、下部バーの「ホーム」連続タップで解除／長押しで再有効化できます。小窓（PiP）再生、カスタムジェスチャー、リアルタイム通信速度、タブレット横画面 2 ペイン表示にも対応。

### 4. ⬇️ ダウンロード & アプリ内更新
- **ダウンロードエンジン**：直リンク MP4 と HLS（`.m3u8` 解析・AES-128 復号）の再生とオフライン保存、サイト別保存先、一括管理。公式ページとメディア直リンクはコピー・共有・外部ダウンローダーへの引き渡しが可能です。
- **直接接続最適化**：内蔵暗号化 DoH。Cloudflare 優先ホストと予備メディア CDN は対応サイトでのみ提供されます。
- **2 チャンネル更新**：アプリ内で **CI テスト版** と **正式 Release 安定版** を確認でき、バックグラウンドダウンロード・通知進捗・完了時のインストール起動に対応。同一の正式署名で上書き更新できます。

---

## 📦 ダウンロード & インストール

- **最新正式リリース（推奨）**：[GitHub Releases 最新版](https://github.com/Nuni-Zixi/HaniFlow/releases/latest) から `arm64-v8a`（64bit）または `armeabi-v7a`（32bit）の正式署名 APK をダウンロードしてください。
- **すべてのリリース**：[GitHub Releases 一覧](https://github.com/Nuni-Zixi/HaniFlow/releases) をご覧ください。

> 対応環境：Android 8.0 以上（`arm64-v8a` / `armeabi-v7a` 両対応 APK）。

---

## 🛠️ ソースからビルド

```bash
git clone https://github.com/Nuni-Zixi/HaniFlow.git
cd HaniFlow
./gradlew :app:assembleRelease
```

---

## 🙏 謝辞 & サードパーティコンポーネント

本プロジェクトは以下のオープンソースコンポーネントを使用しており、各コンポーネントはそれぞれのライセンスに従います（[ライセンス](#-ライセンス)参照）：

| コンポーネント | 用途 | ライセンス |
| --- | --- | --- |
| [Kyant0/AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | リキッドグラス UI エンジン | Apache-2.0 |
| [bloc97/Anime4K](https://github.com/bloc97/Anime4K) | リアルタイムアニメ超解像 GLSL シェーダー | MIT |
| [mpv / libmpv](https://mpv.io/)（mpv-android 経由） | コア動画レンダリングエンジン | LGPL-2.1-or-later / GPL-2.0-or-later（ビルド方式による。上流参照） |
| [MetaCubeX/mihomo](https://github.com/MetaCubeX/mihomo) | 内蔵プロキシコア | GPL-3.0 |
| [SagerNet/sing-box](https://github.com/SagerNet/sing-box) | 内蔵プロキシコア | GPL-3.0 |
| AndroidX / Jetpack Compose / Media3、OkHttp、Coil | UI・再生・ネットワーク・画像読み込み | Apache-2.0 |
| [jsoup](https://jsoup.org/) | HTML 解析 | MIT |
| [misaka10032w/Han1meViewer](https://github.com/misaka10032w/Han1meViewer) | オープンソースコミュニティ参考 | 上流リポジトリ参照 |

---

## ⚖️ 免責事項

**ご利用前に以下をよくお読みください。本アプリをダウンロード、インストール、または使用することにより、本免責事項に同意したものとみなされます。**

1. **非公式サードパーティクライアント**：HaniFlow は独立して開発された非公式のサードパーティ製クライアントであり、**Hanime1、JavChu、PornBest、HentaiClub、HentaiCity** および各運営者との**提携、協力、許諾、後援、公認の関係は一切ありません**。各サイト名、商標、ロゴ、およびコンテンツに関する一切の権利は各権利者に帰属します。本プロジェクトでこれらの名称に言及するのは、対応対象を示すためだけです。
2. **コンテンツをホストしません**：本アプリは動画、画像、漫画、その他のメディアを**ホスト、保存、アップロード、配布せず**、コンテンツ索引も提供しません。すべてのコンテンツは、ユーザーの操作によりユーザーの端末からサードパーティサイトへ直接リクエストされて表示されます。コンテンツの著作権と合法性は、原作者および各サイトの責任です。
3. **年齢制限**：対応サイトには成人向けコンテンツが含まれます。本アプリは**18 歳以上（または居住地の法定成人年齢以上）の方のみ**ご利用いただけます。未成年者はダウンロード、インストール、使用しないでください。
4. **法令遵守と自己責任**：ご利用にあたっては、居住国／地域の法令および各対象サイトの利用規約を遵守してください。使用に伴うアカウント停止、通信料金、ネットワークや法的な問題など、あらゆるリスクと結果はユーザーが負うものとします。
5. **アカウントと Cookie**：ログイン機能では、ユーザー自身の認証情報または Cookie を任意で提供していただきます。これらは端末内のアプリ専用ストレージにのみ保存され（サイトごとに分離）、開発者のサーバーへアップロードされることはありません。認証情報は決して他人と共有しないでください。漏洩による損失について本プロジェクトは責任を負いません。
6. **プロキシとノード**：内蔵の Mihomo / Sing-box および HTTP / SOCKS5 プロキシ機能は汎用ネットワークツールであり、ノードとサブスクリプションはすべてユーザーがインポートするものです。使用するノードの出所、合法性、用途についてはユーザーが全責任を負います。違法行為にプロキシ機能を使用しないでください。
7. **ダウンロードと著作権**：ダウンロード機能は個人的な学習と公正利用のみを目的としています。コンテンツの著作権を尊重し、権利者の許可なく複製、再配布、公衆送信、商業利用を行わないでください。
8. **可用性と保証**：サードパーティサイトの改変、ブロック、閉鎖により、一部または全部の機能が使えなくなる場合があります。**継続的な可用性は保証されません**。本ソフトウェアは「現状のまま」（AS IS）提供され、**明示・黙示を問わずいかなる保証もありません**。法律で認められる最大限の範囲において、開発者と貢献者は、本ソフトウェアの使用または使用不能から生じる直接的・間接的損害について責任を負いません（Apache-2.0 第 7 条・第 8 条に準拠）。
9. **権利侵害に関する連絡**：権利者であり、本プロジェクトが権利を侵害していると考える場合は、[GitHub Issues](https://github.com/Nuni-Zixi/HaniFlow/issues) からご連絡ください。確認のうえ速やかに対応します。

---

## 📜 ライセンス

本プロジェクトの**自社ソースコード**は [Apache License 2.0](LICENSE) のもとで公開されています：

- 商用利用を含め、本コードを自由に使用、複製、改変、結合、公開、配布できます；
- 再配布の際は、著作権表示、ライセンス表示、帰属表示を保持し、Apache-2.0 ライセンス文を添付してください；
- 改変したファイルには、改変した旨を明示してください；
- 本ソフトウェアは無保証で提供され、開発者と貢献者はその使用について責任を負いません（[LICENSE](LICENSE) 第 7 条・第 8 条参照）。

**サードパーティコンポーネントは上記 Apache-2.0 の許諾範囲外です**：Mihomo、Sing-box（GPL-3.0）、libmpv（ビルド方式により LGPL/GPL）、Anime4K（MIT）、AndroidLiquidGlass（Apache-2.0）など、バンドルされるコンポーネントはそれぞれ上流のライセンスに従います。これらを再配布・改変する場合は、対応するライセンスの要件（GPL コンポーネントのソースコード提供義務など）を遵守してください。各コンポーネントのライセンスは上流リポジトリの宣言によります。
