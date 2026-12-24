# SmartTube Bilingual Captions

[English](README.md) · [简体中文](README.zh-CN.md) · 日本語 · [한국어](README.ko.md)

[![X · @Womanhood1877](https://img.shields.io/badge/X-%40Womanhood1877-18181B?style=flat-square&labelColor=27272A)](https://x.com/Womanhood1877)

SmartTube で再生中の動画に、原文と中国語（簡体字）の字幕を重ねて表示する Android TV 用の補助アプリです。取得できる字幕を優先し、英語字幕が見つからないときはテレビ上で英語の音声を認識します。

| テレビの SmartTube CC メニュー | TED の英語と中国語の字幕 |
| --- | --- |
| ![テレビの SmartTube CC メニュー](docs/screenshots/tv-cc-menu.png) | ![TED の英語と中国語の字幕](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News Live の二言語字幕** | **PBS のテレビ内音声認識** |
| ![ABC News Live の二言語字幕](docs/screenshots/tv-abc-live.png) | ![PBS のテレビ内音声認識](docs/screenshots/tv-pbs-local.png) |

[テレビ実機で撮影した全6枚を見る](docs/tv-screenshots.md)

## 字幕の取得と表示

1. YouTube で動画に提供されている字幕を取得します。対応するライブ配信では、配信に付いている字幕も使います。
2. 利用できる字幕がなければ、YouTube の自動生成字幕を探します。
3. 英語字幕が取得できないときは、Kroko を使って SmartTube の再生音声をテレビ上で認識します。音声認識の対応言語は英語です。

日本語や韓国語の字幕が取得できる動画では、日本語と中国語、または韓国語と中国語を表示できます。字幕は再生位置に合わせて表示します。ライブ配信では、更新途中の字幕をまとめ、なるべく文や意味のまとまりごとに訳します。取得できる字幕や表示の遅れは、動画や配信の状況によって変わります。

## テレビでの使い方

- **SmartTube 安定版**では、補助アプリの画面から表示モードを選びます。
- **CC メニュー対応版**は、SmartTube 32.99s をベースにしたオプションのプレーヤーです。標準版と同じテレビにインストールでき、ログイン情報と設定はアプリごとに保存されます。再生中にリモコンで **CC** を選ぶと、表示モードを切り替えられます。

テレビの画面では「双语」（二言語）、「仅中文」（中国語のみ）、「仅原文」（原文のみ）、「关闭字幕」（字幕オフ）から選べます。字幕をオフにしたあと再び有効にすると、Android が再生音声の利用について確認します。

補助アプリは Android TV 10 以降、ARMv7 向けです。Android 10 の Sony BRAVIA で動作を確認しています。CC メニュー対応版と補助アプリを自分でビルドする場合は、両方に同じ署名鍵を使ってください。 [インストール](README.md#install) · [ソースからビルド](README.md#build-from-source)

## 通信と権限

補助アプリは Android の通知アクセスを使い、SmartTube の再生セッションから動画 ID と再生位置を取得します。字幕の取得には、動画 ID で YouTube に問い合わせます。

中国語を表示する場合は、その字幕と前後の文脈を Bilibili の Index-Translate に送ります。翻訳にはネット接続が必要で、外部サービスの応答状況によって訳が表示されないことがあります。「原文のみ」では翻訳を呼び出さずに原文を表示します。

音声認識に使うのは SmartTube の再生音声で、処理はテレビ上で完結します。Android の録画・キャストの確認画面で、再生音声の利用を許可します。 [Android の再生音声の取得](https://developer.android.com/media/platform/av-capture) · [Bilibili Index-Translate](https://github.com/bilibili/Index-Translate)
