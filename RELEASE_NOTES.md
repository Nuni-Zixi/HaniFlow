# HaniFlow v3.12.0

**HaniFlow 是一个非官方第三方 Hanime1.me 客户端，本客户端结合多站点以及支持节点/订阅代理播放。**

---

## ✨ 核心功能与特色

- **🌐 多站点独立适配 & 漫画阅读器**：深度适配 **Hanime1 / JavChu / PornBest / HentaiClub / DaraDara** 五大站点，登录会话、收藏、播放列表与下载目录完全隔离；内置漫画/图集阅读器（条漫 / 左翻 / 日漫右翻、单图保存、整本 PDF / ZIP 导出）。
- **🛡️ 多模式代理 & 内置内核**：原生集成 **Mihomo (v1.19.35)** 与 **Sing-box (v1.14.9)** 双内核，并支持直连 / HTTP / SOCKS5；兼容 Clash YAML / Sing-box JSON / Base64 订阅与 AnyTLS / Hysteria2 / VLESS / VMess / Trojan / SS / TUIC 等协议，支持全节点并发测速、独立代理开关、一键打码，以及播放页单视频临时代理覆盖。
- **🎬 多内核播放 & Anime4K 实时超分**：支持 **libmpv / ExoPlayer (Media3) / 系统播放器** 三核自由及单视频临时切换；内置 **Anime4K v4.0.1** 超分管线与实时插帧调节，支持高刷满帧锁定、纯净无色真液态玻璃 UI（莫奈取色 + 四国语言）与默认开启的**零开销全局封面防社死模糊遮罩**（支持底栏主页键连点关闭 / 长按开启，并可在侧边栏自定义手势）。
- **⬇️ 直链 MP4、嗅探 HLS & 分享下载**：原生支持直链 MP4 与嗅探 HLS（`.m3u8` + AES-128 解密）播放与离线下载，支持官方原页链接与媒体直链复制、拉起外置下载器（ADM / 1DM / IDM+ 等），以及内置 DoH / CF 优选 Host / 双通道在线更新。

---

## 📦 安装包架构说明

- `HaniFlow-v3.12.0-arm64-v8a-release.apk`：适用于绝大多数现代 64 位 Android 设备（**推荐**）。
- `HaniFlow-v3.12.0-armeabi-v7a-release.apk`：适用于旧款 32 位 ARM Android 设备。

> 两个安装包均使用同一永久正式签名，支持旧版本平滑覆盖升级；需 Android 8.0 及以上系统。

---

## ⚖️ 免责声明

HaniFlow 为基于 **Apache License 2.0** 协议发布的独立非官方第三方开源客户端，**与 hanime1.me、javchu.com、pornbest.org、hentaiclub.net、daradara.me 等所有适配站点及其运营方均无任何隶属、合作或官方授权关系**。所有视频、漫画、封面及文字版权均归原网站及原作者所有。本软件不存储、不分发任何版权媒体内容，仅用于技术研究与移动端播放体验优化。仅限年满 18 周岁成年人使用，请自觉遵守当地法律法规。
