# SmartTube Bilingual Captions

English · [简体中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md)

[![X · @Womanhood1877](https://img.shields.io/badge/X-%40Womanhood1877-18181B?style=flat-square&labelColor=27272A)](https://x.com/Womanhood1877)

I wanted to keep the English on screen with Simplified Chinese underneath while watching ABC News Live on a Sony TV. This app adds those two lines to SmartTube. If you build the patched player, you can also change the subtitles from its CC menu.

| SmartTube CC menu on the TV | TED with English and Chinese |
| --- | --- |
| ![SmartTube CC menu on the TV](docs/screenshots/tv-cc-menu.png) | ![TED with English and Chinese](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News Live with bilingual subtitles** | **PBS with on-device English transcription** |
| ![ABC News Live with bilingual subtitles](docs/screenshots/tv-abc-live.png) | ![PBS with on-device English transcription](docs/screenshots/tv-pbs-local.png) |

[See all six TV screenshots](docs/tv-screenshots.md)

## Where the subtitles come from

The app tries the captions that came with the video or live stream first, then YouTube's automatic captions. If neither is available, Kroko transcribes the English playback audio on the TV. Japanese and Korean work when the video has a caption track in that language.

Live captions sometimes come in a few words at a time. The app waits for a sentence or a phrase before translating it. For recorded videos, the subtitles follow the playhead when you pause or skip ahead.

On a Sony BRAVIA with Android TV 10, I switched through all four CC options on the same paused frame of a TED talk. I also tried the live captions on ABC News and the English transcription on a PBS report without an available caption track.

## Install

Build the companion APK using the steps below. It needs Android TV 10 or later and a TV that can run 32-bit ARM apps (`armeabi-v7a`). Open **双语字幕** on the TV and follow the prompts for overlay, notification access, and playback audio.

With SmartTube Stable, pick the mode in the subtitle app. To switch while watching, install **SmartTube 字幕版**, built with the patch below. Sign both APKs with the same key. The two versions of SmartTube keep their own accounts and settings.

On the patched player, press Down to bring up the controls and open **CC**. The first four items are **双语** (bilingual), **仅中文** (Chinese only), **仅原文** (original only), and **关闭字幕** (off). Choose **Start now** when Android asks for capture permission. You'll see that prompt again after turning captions off and back on.

## Build from source

For the companion, you'll need JDK 21, Android SDK platform 37.0, Python 3, and curl. Set `JAVA_HOME` and `ANDROID_HOME` for your Android SDK installation.

~~~sh
sdkmanager "platforms;android-37.0"
python3 scripts/prepare-dependencies.py
./gradlew :app:testReleaseUnitTest :app:assembleRelease
~~~

The script fetches sherpa-onnx and the Kroko English model from their publishers. It checks the downloaded files before using them. Use `--aar-only` if you only need to run the JVM tests.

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

The player APK to install on the tested TV is `smarttubetv/build/outputs/apk/ststable/debug/SmartTube_stable_32.99_armeabi-v7a.apk` inside the SmartTube checkout. Use the same Android debug keystore for both builds. Look for **SmartTube 字幕版** in the TV's app list. To update it, install a new build of the patched player.

## What goes over the network

Android calls it notification access. The app uses it to read the current video ID and position from SmartTube's media session. It sends the ID to YouTube to look up captions.

When Chinese is on, the app sends the subtitle line and a little surrounding text to Bilibili Index-Translate. Choose Original only to see the source text as it arrives. The current Bilibili service works without an account or API key. When it times out, a line can appear without Chinese. [Index-Translate](https://github.com/bilibili/Index-Translate) · [Service notes from the maintainer](https://github.com/bilibili/Index-Translate/issues/28#issuecomment-6400998901)

Android's capture permission gives the app access to the selected SmartTube player's audio. When the app needs to transcribe English, it does that on the TV. The model took about 17 seconds to load on the test TV. Closing captions ends the capture session. [Android playback audio capture](https://developer.android.com/media/platform/av-capture)

## Credits and license

The companion builds on CodeDTX's Android TV Live Captions. The CC patch is for yuliskov's SmartTube 32.99s. The project code is under MIT. The audio runtime, model, and translation service each have their own terms. [Project license](LICENSE) · [SmartTube license](patches/LICENSE-SmartTube.txt) · [Dependency notices](app/src/main/assets/licenses/NOTICE.txt) · [CodeDTX upstream](https://github.com/CodeDTX/android-tv-live-captions/tree/57d7ea05df3a32ad5faa9755aed7f9d07b9e7e76) · [SmartTube upstream](https://github.com/yuliskov/SmartTube/tree/32.99s)
