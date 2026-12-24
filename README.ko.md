# SmartTube Bilingual Captions

[English](README.md) · [简体中文](README.zh-CN.md) · [日本語](README.ja.md) · 한국어

[![X · @Womanhood1877](https://img.shields.io/badge/X-%40Womanhood1877-18181B?style=flat-square&labelColor=27272A)](https://x.com/Womanhood1877)

SmartTube에서 재생하는 영상에 원문과 중국어 간체 자막을 함께 띄우는 Android TV용 보조 앱입니다. 영상에 제공되는 자막을 우선 사용하며, 영어 자막을 가져올 수 없을 때는 TV에서 영어 음성을 인식합니다.

| TV의 SmartTube CC 메뉴 | TED 영어·중국어 자막 |
| --- | --- |
| ![TV의 SmartTube CC 메뉴](docs/screenshots/tv-cc-menu.png) | ![TED 영어·중국어 자막](docs/screenshots/tv-ted-bilingual.png) |
| **ABC News Live 이중 자막** | **PBS의 TV 내 영어 음성 인식** |
| ![ABC News Live 이중 자막](docs/screenshots/tv-abc-live.png) | ![PBS의 TV 내 영어 음성 인식](docs/screenshots/tv-pbs-local.png) |

[실제 TV 화면 6장 모두 보기](docs/tv-screenshots.md)

## 자막을 가져오는 방식

1. YouTube 영상에 제공되는 자막을 먼저 사용합니다. 지원되는 라이브 방송에서는 방송에 포함된 자막도 가져옵니다.
2. 제공 자막을 가져올 수 없으면 YouTube 자동 생성 자막을 찾습니다.
3. 영어 자막을 사용할 수 없으면 Kroko로 SmartTube의 재생 음성을 TV에서 인식합니다. TV의 음성 인식은 영어 전용입니다.

일본어 또는 한국어 자막을 가져올 수 있는 영상에서는 해당 원문과 중국어를 함께 볼 수 있습니다. 자막은 영상의 재생 위치에 맞춰 표시합니다. 라이브 방송에서는 아직 갱신 중인 자막을 모아 가능한 한 문장 또는 의미 단위로 번역합니다. 자막 제공 여부와 표시 지연은 영상이나 방송 상황에 따라 다릅니다.

## TV에서 사용하기

- **SmartTube 안정 버전**에서는 보조 앱을 열어 자막 표시 모드를 고릅니다.
- **CC 메뉴 지원 버전**은 SmartTube 32.99s 기반의 선택 설치용 플레이어입니다. 기존 버전과 같은 TV에 설치할 수 있고 로그인과 설정은 앱별로 관리됩니다. 재생 중에 리모컨으로 **CC**를 선택하면 표시 모드를 바꿀 수 있습니다.

TV에 표시되는 메뉴는 「双语」(이중 자막), 「仅中文」(중국어만), 「仅原文」(원문만), 「关闭字幕」(자막 끄기)입니다. 자막을 끈 뒤 다시 켜면 Android에서 재생 음성 사용을 허용할지 묻습니다.

보조 앱은 Android TV 10 이상을 대상으로 하며 ARMv7용으로 빌드합니다. Android 10을 탑재한 Sony BRAVIA에서 동작을 확인했습니다. CC 메뉴 지원 버전과 보조 앱을 직접 빌드할 때는 같은 서명 키를 사용하세요. [설치 방법](README.md#install) · [소스에서 빌드](README.md#build-from-source)

## 네트워크와 권한

보조 앱은 Android의 알림 접근 권한으로 SmartTube의 재생 세션에서 동영상 ID와 재생 위치를 읽습니다. 이 ID로 YouTube에 자막을 요청합니다.

중국어 자막을 표시할 때는 현재 자막과 인접한 문맥을 Bilibili의 Index-Translate에 보냅니다. 이 기능에는 인터넷 연결이 필요하며, 외부 서비스가 지연되면 일부 번역이 표시되지 않을 수 있습니다. 「원문만」을 선택하면 원문 자막을 바로 표시합니다.

음성 인식에는 SmartTube에서 재생되는 소리만 사용하며 TV에서 처리합니다. Android의 화면 녹화·전송 확인 창에서 재생 음성 사용을 허용하세요. [Android 재생 음성 캡처](https://developer.android.com/media/platform/av-capture) · [Bilibili Index-Translate](https://github.com/bilibili/Index-Translate)
