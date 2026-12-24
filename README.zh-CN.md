# SmartTube 双语字幕

[English](README.md) · 简体中文 · [日本語](README.ja.md) · [한국어](README.ko.md)

在 Android TV 的 SmartTube 上同时看原文和简体中文字幕，用遥控器切换显示方式。选装带补丁的 SmartTube 字幕版后，四个选项直接放在播放器的 CC 菜单最上方。

| SmartTube 播放界面里的 CC 菜单 | TED 原生字幕与中文同屏 |
| --- | --- |
| ![SmartTube 播放界面里的 CC 菜单](docs/screenshots/tv-cc-menu.png) | ![TED 原生字幕与中文同屏](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News 直播双语字幕** | **PBS 本地听写与中文翻译** |
| ![ABC News 直播双语字幕](docs/screenshots/tv-abc-live.png) | ![PBS 本地听写与中文翻译](docs/screenshots/tv-pbs-local.png) |

[查看六张电视实拍原图](docs/tv-screenshots.md)

## 字幕怎样显示

- **按顺序取字幕。** 优先使用影片或直播提供的字幕，其次是 YouTube 自动字幕。都取不到时，用电视上的 Kroko 模型听写英语。
- **随时切换。** 选双语、仅中文、仅原文或关闭。字幕版在 CC 菜单选好后直接回到当前视频和进度。
- **整句再显示。** 直播的字幕先合成一句话或较完整的分句，再翻译显示。录播字幕跟着播放进度走。
- **日语和韩语。** 能取到相应的字幕时，也可以显示日中或韩中双语。本地听写支持英语。

已在索尼 BRAVIA Android TV 10 上验证。电视测试覆盖了 TED 原生字幕、ABC News 自动字幕和直播、PBS 英语听写，以及四种 CC 显示方式。播放器补丁基于 SmartTube **32.99s**。

## 安装与使用

首个公开版本提供源码。按构建说明生成字幕助手 APK，再装到支持 32 位 ARM 应用的 Android TV 10 或更新版本的电视上。需要在播放界面切换时，再装同一签名构建的「SmartTube 字幕版」。两个播放器分别保存登录和设置。[源码发布](https://github.com/Reliable7650/smarttube-bilingual-captions/releases/tag/v1.7.0) · [构建步骤](README.md#build-from-source)

1. 打开「双语字幕」，按电视提示允许显示字幕、跟随播放进度和读取节目声音。
2. 用 SmartTube 原版时，从字幕助手选择模式。用字幕版时，播放中按遥控器下键唤出控制栏，选 **CC** 并按确认。
3. 在「双语」「仅中文」「仅原文」「关闭字幕」中任选一种。重新开启字幕时，在 Android 提示里选「立即开始」。

## 联网与权限

字幕助手用视频编号向 YouTube 查询字幕，通过电视的播放进度对齐显示。读取播放进度需要 Android 的通知使用权。显示中文时，当前字幕和前后文会发送给哔哩哔哩 Index-Translate。「仅原文」可以直接显示原字幕或本地听写。翻译接口目前无需登录或密钥，外部服务的可用情况会变化。[翻译项目](https://github.com/bilibili/Index-Translate) · [接口维护者说明](https://github.com/bilibili/Index-Translate/issues/28#issuecomment-6400998901)

节目声音只在电视上用于英语听写。关闭字幕会结束播放声音授权。直播的字幕可能晚到或暂缺，本地模型加载和在线翻译也需要时间。[Android 播放音频说明](https://developer.android.com/media/platform/av-capture)

## 开源许可

字幕助手基于 CodeDTX 的 Android TV Live Captions，项目代码使用 MIT 许可。SmartTube 补丁保留上游 MIT 声明。语音识别库、模型和在线翻译服务各有适用条款。[项目许可](LICENSE) · [SmartTube 许可](patches/LICENSE-SmartTube.txt) · [第三方组件说明](app/src/main/assets/licenses/NOTICE.txt)
