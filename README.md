# SmartTube Bilingual Captions

English · [简体中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md)

An Android TV companion that puts the original subtitle above its Simplified Chinese translation in SmartTube. Pick a display mode with the TV remote. The optional SmartTube patch puts all four modes at the top of the player's CC menu.

| SmartTube CC menu on the TV | TED with English and Chinese |
| --- | --- |
| ![SmartTube CC menu on the TV](docs/screenshots/tv-cc-menu.png) | ![TED with English and Chinese](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News Live with bilingual subtitles** | **PBS with on-device English transcription** |
| ![ABC News Live with bilingual subtitles](docs/screenshots/tv-abc-live.png) | ![PBS with on-device English transcription](docs/screenshots/tv-pbs-local.png) |

[See all six TV screenshots](docs/tv-screenshots.md)

## What it does

- **Uses available subtitles first.** The companion looks for captions supplied with the video or live feed, then for YouTube's automatic captions. When neither is available, Kroko transcribes English playback audio on the TV.
- **Changes modes during playback.** Choose bilingual, Chinese only, original only, or off. The patched player opens these choices when you press CC and returns to the current playback position after a choice.
- **Shows stable lines.** Live captions are grouped into sentences or readable phrases before translation. Timed captions follow the playback position.
- **Supports several source languages.** English, Japanese, and Korean caption tracks can be paired with Chinese when available. On-device transcription is English-only.

The companion was tested on a Sony BRAVIA running Android TV 10 with 32-bit ARM app support. The CC patch is based on SmartTube **32.99s**. Tests on the TV covered native and automatic subtitles, ABC News Live, local English transcription, and all four CC choices at the same playback position.

## Install

The initial public release contains the [source](https://github.com/Reliable7650/smarttube-bilingual-captions/releases/tag/v1.7.0). Build the companion with the steps below and install its APK on an Android TV 10 or later device with support for **armeabi-v7a**.

1. Open **双语字幕** on the TV and allow it to display over apps, read playback progress through notification access, and use playback audio.
2. With **SmartTube Stable**, choose the subtitle mode in the companion. For the in-player **CC** choices, also install the optional **SmartTube 字幕版** player built using the patch below. Both APKs must be signed with the same local Android signing key.
3. In the patched player, press Down on the remote to show the playback controls. Select **CC**, then choose **双语** (bilingual), **仅中文** (Chinese only), **仅原文** (original only), or **关闭字幕** (off).

Choose **Start now** in Android's capture dialog when enabling subtitles after they were off. The two SmartTube installations keep separate accounts and settings. A video can also contain text in the picture itself.

## Build from source

Requirements for the companion are **JDK 21**, Android SDK platform **37.0**, **Python 3**, and **curl**. Set `JAVA_HOME` and `ANDROID_HOME` for your Android SDK installation.

~~~sh
sdkmanager "platforms;android-37.0"
python3 scripts/prepare-dependencies.py
./gradlew :app:testReleaseUnitTest :app:assembleRelease
~~~

The setup script downloads the pinned sherpa-onnx runtime and Kroko English Community model from their publishers and verifies their SHA-256 checksums. Use `--aar-only` if you only need to run the JVM tests.

The companion APK is written to `app/build/outputs/apk/release/app-release.apk`. This build uses the debug signing key generated on your build machine.

### Optional SmartTube CC build

With **JDK 17** selected, install Android SDK platform **34** and build-tools **30.0.3**. Run these commands from this repository's root.

~~~sh
sdkmanager "platforms;android-34" "build-tools;30.0.3"
git clone --depth 1 --branch 32.99s https://github.com/yuliskov/SmartTube.git ../SmartTube-32.99-cc
git -C ../SmartTube-32.99-cc submodule update --init --recursive --depth 1
git -C ../SmartTube-32.99-cc -c core.whitespace=cr-at-eol apply "$PWD/patches/SmartTube-32.99-CC.patch"
(cd ../SmartTube-32.99-cc && ./gradlew :smarttubetv:assembleStstableDebug)
~~~

The player APK to install on the tested TV is `smarttubetv/build/outputs/apk/ststable/debug/SmartTube_stable_32.99_armeabi-v7a.apk` inside the SmartTube checkout. Use the same Android debug keystore for both builds. The Android app list displays the patched player as **SmartTube 字幕版**. Updates to this player are installed separately using a build of the patch.

## Privacy and availability

- **Playback progress.** The notification-access service reads the selected SmartTube player's media session for video ID and timing. Its service has no notification-content callbacks. Caption lookup sends the video ID to YouTube.
- **Translation.** Chinese modes send the subtitle and nearby text to Bilibili Index-Translate. Original-only mode uses the available source text without a new translation request. The experimental translation endpoint currently works without an account or API key. Its availability and limits can change. [Bilibili Index-Translate](https://github.com/bilibili/Index-Translate) · [Maintainer's usage notes](https://github.com/bilibili/Index-Translate/issues/28#issuecomment-6400998901)
- **Audio.** Android's capture authorization opens a playback audio channel for the selected SmartTube app. The listener uses it for English transcription when caption text is unavailable. Processing happens on the TV. Captions Off ends the capture session. [Android playback audio capture](https://developer.android.com/media/platform/av-capture)
- **Timing.** YouTube can offer different captions depending on the programme and region. A live feed can lag or omit captions. The local English model takes time to load on a TV, and online translation can time out.

## Credits and license

The companion is MIT-licensed and builds on CodeDTX's Android TV Live Captions. The optional player patch targets yuliskov's MIT-licensed SmartTube source. The speech runtime, model, and translation service have their own terms. [MIT license](LICENSE) · [SmartTube license](patches/LICENSE-SmartTube.txt) · [Dependency notices](app/src/main/assets/licenses/NOTICE.txt) · [CodeDTX upstream](https://github.com/CodeDTX/android-tv-live-captions/tree/57d7ea05df3a32ad5faa9755aed7f9d07b9e7e76) · [SmartTube upstream](https://github.com/yuliskov/SmartTube/tree/32.99s)
