# SmartTube 双语字幕

[English](README.md) · 简体中文 · [日本語](README.ja.md) · [한국어](README.ko.md)

[![X · @Womanhood1877](https://img.shields.io/badge/X-%40Womanhood1877-18181B?style=flat-square&labelColor=27272A)](https://x.com/Womanhood1877)

在索尼电视上看 ABC News 直播和 TED 时，我想同时看到原文和简体中文。这个工具在 SmartTube 的画面上叠两行字幕，原文在上，中文在下。用带补丁的播放器，按遥控器选 CC 就能切换，选完接着看。

| SmartTube 播放界面里的 CC 菜单 | TED 原生字幕与中文同屏 |
| --- | --- |
| ![SmartTube 播放界面里的 CC 菜单](docs/screenshots/tv-cc-menu.png) | ![TED 原生字幕与中文同屏](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News 直播双语字幕** | **PBS 本地听写与中文翻译** |
| ![ABC News 直播双语字幕](docs/screenshots/tv-abc-live.png) | ![PBS 本地听写与中文翻译](docs/screenshots/tv-pbs-local.png) |

[查看六张电视实拍原图](docs/tv-screenshots.md)

## 字幕从哪来

节目有现成字幕就直接用，直播随节目播出的字幕也可以读。取不到时查 YouTube 的自动字幕，两种都没有才让电视用 Kroko 听写英语。日语和韩语能取到字幕时，也可以配中文一起看。

直播字幕经常几个词几个词地发过来。助手会等到一句话或一段意思大致完整，再送去翻译。看录播时，字幕跟着视频走，暂停或快进也会对上。

实测用的是一台 Android TV 10 的索尼 BRAVIA。TED 停在同一帧切过四种模式，也用 ABC 直播试了随节目播出的字幕，用 PBS 没有可用字幕的报道试了本地听写。

## 装到电视上

这个版本提供源码。按构建说明生成字幕助手的 APK，装到支持 32 位 ARM 应用的 Android TV 10 或更新版本的电视上。要从播放界面切换，再装用同一签名构建的「SmartTube 字幕版」。两个播放器分别保存账号和设置。[源码发布](https://github.com/Reliable7650/smarttube-bilingual-captions/releases/tag/v1.7.0) · [构建步骤](README.md#build-from-source)

1. 在电视上打开「双语字幕」，按提示允许它显示字幕、读取播放进度和节目声音。
2. 用 SmartTube 原版时，在助手里选显示方式。用字幕版时，播放中按遥控器下键打开控制栏，选 **CC**。
3. CC 菜单最上面是「双语」「仅中文」「仅原文」「关闭字幕」。首次开启或关掉后重开，在系统提示里选「立即开始」。

## 哪些内容会联网

系统把读播放进度用的权限叫作「通知使用权」。助手用它读取 SmartTube 当前的视频编号和播放位置，再用编号向 YouTube 查字幕。

选了带中文的方式，助手会把当前字幕和前后几句发给哔哩哔哩翻译。只看原文时，取到字幕就能显示。这个翻译接口目前不用账号或密钥，遇到超时可能会缺几条中文。[哔哩哔哩翻译项目](https://github.com/bilibili/Index-Translate) · [维护者说明](https://github.com/bilibili/Index-Translate/issues/28#issuecomment-6400998901)

用到英语听写时，节目声音在电视上处理。关闭字幕会结束节目声音授权。在这台电视上，听写模型首次加载约 17 秒。直播字幕也可能晚到。[Android 播放音频说明](https://developer.android.com/media/platform/av-capture)

## 开源许可

字幕助手从 CodeDTX 的 Android TV Live Captions 改来，播放器补丁基于 yuliskov 的 SmartTube 32.99s。项目代码用 MIT 许可。语音库、模型和在线翻译服务各有自己的条款。[项目许可](LICENSE) · [SmartTube 许可](patches/LICENSE-SmartTube.txt) · [第三方组件说明](app/src/main/assets/licenses/NOTICE.txt)
