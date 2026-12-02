# Home Extension (홈 익스텐션)

> **베타 버전입니다.** 사용자 피드백을 받는 중입니다. 써 보시고 문제나 의견이 있으면 [이슈](https://github.com/novasound6945/rp-duo-extension/issues)에 남겨 주세요.
>
> **Beta.** Collecting user feedback. If you hit a problem or have a suggestion, please open an [issue](https://github.com/novasound6945/rp-duo-extension/issues).

예전 이름: Duo Swipe Home

[한국어](#한국어) | [English](#english)

## 한국어

### 무엇을 하나요
Retroid Pocket Duo(듀얼 화면) 아래 화면에 위 화면과 같은 홈 제스처를 붙이고, 두 화면을 같이 쓸 때 불편한 점 몇 가지를 메우는
접근성 서비스 앱입니다. 기능마다 설정 화면에서 따로 켜고 끕니다.

- **제스처 띠와 홈 핸들**: 아래 화면 맨 아래에 얇은 띠와 흰 핸들을 붙입니다. 띠에서 위로 쓸어올리고 떼면 아래 화면 홈,
  쓸어올린 채 잠깐 멈추면 최근 앱이 뜹니다. 아래 화면이 이미 홈이면 빠르게 쓸어도 최근 앱이 뜹니다.
  띠를 짧게 탭하면 그 탭은 아래 앱에 그대로 전달됩니다.
- **아래 화면 최근 앱 패널**: 시스템 최근 앱 화면은 위 화면에만 나옵니다. 그래서 이 앱이 기록한 최근 앱 목록을 아래 화면에 직접 그립니다.
  항목을 누르면 그 앱을 아래 화면에서 엽니다(위 화면에서 돌던 앱도 아래로 옮겨 옵니다). 끄면 위 화면에 시스템 최근 앱이 뜹니다.
- **두 화면 회전 통일**: 아래 화면이 위 화면의 회전을 따라가고, 위 화면은 전체 화면 앱이 아니면 홈을 포함해 기기 방향을 따라 돕니다.
- **굳은 띠 자동 지우기**: 위 화면 아래쪽에 반투명 띠가 계속 남는 펌웨어 문제를 이 앱이 직접 풉니다. 런처의 "띠 지우기" 아이콘으로 손으로도 풉니다.
- **아래 화면 PIP 닫기 버튼**: 이 펌웨어에서는 아래 화면의 PIP 창을 눌러도 메뉴가 뜨지 않아 닫을 수 없습니다. PIP 창 모서리에 ✕ 버튼을 붙입니다.
- **회전 모드**: 자동 / 강제 가로 / 강제 세로. 빠른 설정 타일·패널 버튼·설정 화면에서 바꿉니다. 강제 모드는 두 화면을 그 방향으로 고정합니다.
- **최근 앱 패널 상태 줄**: 패널 맨 위에 시계, 와이파이, 배터리(충전 중이면 번개)를 보여 줍니다.
- **Duo 배경화면**: 가로·세로 어느 방향에서도 그림이 가운데 오도록 직접 그리는 라이브 배경화면(아래 '배경화면' 참고).

### 확인한 기기
- 모델: `Retroid Pocket Duo`
- 펌웨어: `RPDuo_V1.0.0.157_20261114_082914_user`
- Android 16

이 한 대에서만 확인했습니다. 다른 기기·펌웨어에서는 확인하지 않았습니다.

### 설치
1. 릴리즈의 APK 를 기기에서 열어 설치합니다. PC 가 있으면 `adb install <APK 파일>` 로도 됩니다.
   (개발 중에는 adb 로만 설치했습니다. 기기에서 APK 를 눌러 설치하는 절차는 직접 확인하지 않았습니다.)
2. 앱 서랍에서 **홈 익스텐션** 을 열고 **접근성 설정 열기** 를 누른 뒤, 목록에서 홈 익스텐션을 찾아 켭니다.
3. 그 스위치가 회색으로 막혀 있으면: 안드로이드는 브라우저·파일 관리자로 설치한 앱의 접근성 권한을 '제한된 설정'으로 막습니다.
   앱 정보 화면(설정 > 앱 > 홈 익스텐션) 오른쪽 위 메뉴에서 **제한된 설정 허용** 을 누른 뒤 2번을 다시 합니다.
   (adb 설치에는 이 제한이 걸리지 않아서, 이 단계는 직접 확인하지 않았습니다.)

업데이트: 같은 키로 서명된 새 APK 를 덮어 설치하면(`adb install -r`) 접근성 서비스가 켜진 채로, 설정도 그대로 남는 것을 확인했습니다.
서명 키가 다른 APK 는 덮어 설치되지 않으니 먼저 지워야 합니다.

### 설정 화면
앱 서랍의 **홈 익스텐션** 아이콘(또는 접근성 설정의 이 앱 항목에 있는 설정)으로 엽니다. 위에서부터:

1. 접근성 서비스 상태(켜짐/꺼짐)와 **접근성 설정 열기** 버튼. 꺼져 있으면 켜는 법이 함께 나옵니다.
2. 기능 스위치 다섯 개. 바꾸면 서비스 재시작 없이 바로 적용됩니다.

   | 스위치 | 새로 설치했을 때 |
   |---|---|
   | 제스처 띠와 홈 핸들 | 켜짐 |
   | 아래 화면 최근 앱 패널 | 켜짐 |
   | 두 화면 회전 통일 | 꺼짐 |
   | 굳은 띠 자동 지우기 | 꺼짐 |
   | PIP 닫기 버튼 | 꺼짐 |

   이전 판을 쓰던 기기(설정 값이 남아 있는 경우)는 업데이트 뒤에도 다섯 개가 모두 켜진 채로 유지됩니다.
   새로 설치했을 때의 기본값은 기기에서 직접 확인하지 않았습니다(코드와 아래 `defaults` 출력으로만 확인).
3. **회전 모드** (자동 / 강제 가로 / 강제 세로). 빠른 설정 타일·패널 버튼과 같은 상태이고, 다른 곳에서 바꾸면 이 화면도 따라 바뀝니다.
4. **Duo 배경화면 설정** 버튼: 이 앱의 라이브 배경화면 미리보기를 엽니다. 미리보기에서 배경화면으로 설정합니다.
5. 버전.

"두 화면 회전 통일"을 끄면 이 앱은 화면 방향을 요구하지 않습니다(위·아래 모두 기기 기본 동작). 회전 모드가 강제 가로·강제 세로인
동안은 이 스위치와 상관없이 두 화면이 그 방향으로 맞춰집니다. "굳은 띠 자동 지우기"를 꺼도 "띠 지우기" 아이콘은 동작합니다.

**회전 모드**
- **자동**: 기기 방향을 따릅니다("두 화면 회전 통일" 스위치에 따라 동작).
- **강제 가로**: 위 화면을 가로로 고정하고, 아래 화면도 가로로 맞춥니다.
- **강제 세로**: 위 화면을 세로로 고정하고, 아래 화면도 세로로 맞춥니다.
- 레트로이드 자체 '강제 가로'(레트로이드 설정·빠른 설정)는 **끄고 이 앱의 회전 모드를 쓰는 것을 권합니다.**
  레트로이드 '강제 가로'가 켜져 있으면 아래 화면 방향이 고정되어 이 앱이 아래 화면을 돌리지 못하고(기기에서 확인),
  강제 세로는 켤 수 없습니다("레트로이드 '강제 가로'를 먼저 꺼 주세요"). 타일·패널 버튼으로 넘길 때는 강제 세로를 건너뛰고 자동으로 갑니다.

### 쓰는 법
**제스처 띠** (아래 화면 맨 아래)

| 동작 | 결과 |
|---|---|
| 위로 쓸어올리고 바로 뗌 | 아래 화면 홈 |
| 위로 쓸어올린 채 잠깐 멈춤 | 최근 앱 (패널이 켜져 있으면 아래 화면 패널, 꺼져 있으면 위 화면 시스템 최근 앱) |
| 아래 화면이 홈일 때 쓸어올림 | 최근 앱 |
| 짧게 탭 | 아래 앱에 그대로 전달 |

- 위·아래 화면에 같은 앱이 떠 있으면(아래 화면을 터치 화면으로 쓰는 듀얼 화면 게임 등) 띠는 터치를 받지 않습니다.
- 아래 화면 앱이 전체 화면이면 핸들만 숨깁니다. 띠 제스처는 그대로 됩니다.

**최근 앱 패널** (아래 화면)
- 항목을 누르면 그 앱을 아래 화면에서 엽니다. 빈 곳 탭, BACK, 화면 회전이면 닫힙니다.
- 게임패드: D패드로 이동, A 로 누르기, B 로 닫기.
- 맨 위 줄: 가운데 "최근 앱" 제목, 왼쪽 시계(기기의 12/24시간 설정을 따름), 오른쪽 와이파이(연결 안 되면 흐리게 + 사선)와 배터리
  잔량(충전기가 꽂혀 있으면 번개). 와이파이 이름(SSID)은 위치 권한이 필요해 보여 주지 않습니다.
- 버튼: **위 화면 최근 앱**(위 화면에 시스템 최근 앱을 띄우고 게임패드 입력을 위 화면으로), **포커스 위로**(게임패드 입력을 위 화면으로),
  **회전: 자동/강제 가로/강제 세로**(누를 때마다 다음 모드), **볼륨 동기화: 켜짐/꺼짐**(Duo Vol Sync 가 설치되어 있을 때만, 아래 부록 참고).

**빠른 설정 타일 "회전 모드"**: 빠른 설정 편집에서 타일을 추가합니다(1.22 까지 "강제 세로"로 추가해 둔 타일은 그대로 "회전 모드"가 됩니다).
누를 때마다 자동 → 강제 가로 → 강제 세로 → 자동으로 바뀌고, 타일 아래 줄에 지금 모드가 나옵니다. 상태는 저장되어 서비스가 다시 시작돼도 유지됩니다.

**런처 아이콘 "띠 지우기"**: 위 화면 아래쪽에 굳은 반투명 띠를 한 번 지웁니다(화면 없이 바로 끝납니다).

**adb 로 상태 보기** (이 기기는 logcat 으로 앱 로그가 거의 보이지 않아 상태를 dumpsys 로 읽습니다)
```
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService defaults
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService set feat_rotation on
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService heal
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService panel show
```
첫 줄은 상태(`features ...` 줄에 스위치 다섯 개)와 최근 기록, `defaults` 는 새 설치 기본값 표, `set <키> on|off` 는 스위치 변경
(`feat_gestures`, `feat_recents_panel`, `feat_rotation`, `feat_auto_heal`, `feat_pip_close`), `heal` 은 띠 지우기 한 번,
`panel show|hide` 는 아래 화면 패널 열기/닫기, `rotmode auto|landscape|portrait|next` 는 회전 모드 변경입니다.

### 배경화면
기본 정지 배경은 위 화면을 세로로 돌리면 그림을 옆으로 밀어 보여 줘서 가운데 그림이 잘립니다. Duo 배경화면은 화면 크기·방향이 바뀔 때마다
검은 바탕 위에 로고를 가운데, 무늬를 아래쪽에 다시 그립니다. 위·아래 화면 모두에 같은 배경이 붙습니다.

- 공개 APK 와 이 저장소를 그대로 빌드한 APK 는 **검은 바탕만** 그립니다. 기기 기본 배경화면에서 따온 그림은 저장소에 넣지 않았습니다.
- 자기 그림을 넣으려면 PNG 두 개를 `res-local/drawable-nodpi/` 에 두고 빌드합니다.
  - `wp_logo.png`: 가운데에 그릴 그림
  - `wp_strip.png`: 화면 맨 아래에 가로로 이어 붙일 무늬
  - 크기는 1920x1080 화면 기준 픽셀로 만듭니다. 실제 크기는 (화면의 짧은 변 / 1080) 배입니다. 둘 중 하나만 있어도 됩니다.
  - `./build.sh` 가 `res-local/` 을 함께 넣어 APK 를 만듭니다(아래 '빌드' 참고).
- 적용: 설정 화면의 **Duo 배경화면 설정** → 미리보기에서 배경화면으로 설정. 되돌리려면 설정 > 배경화면에서 다른 배경을 고릅니다.

### 알려진 한계
- Retroid Pocket Duo 한 대, 위 펌웨어에서만 확인했습니다.
- **아래 화면 PIP**: 펌웨어가 아래 화면 PIP 창의 터치를 처리하지 않습니다(눌러도 메뉴가 뜨지 않음). ✕ 버튼으로 닫으면 그 앱은
  뒤로 가서 멈춥니다(종료되지는 않음).
- **아래 화면 '반대 가로'**: 아래 화면은 180도 돌아간 가로가 되지 않습니다. 이 방향을 요구해도 펌웨어가 기본 가로로 둡니다.
- **레트로이드 '강제 가로'**: 켜져 있는 동안 아래 화면 방향이 고정되어, 회전 통일·회전 모드로 아래 화면을 돌릴 수 없습니다.
- **굳은 띠 지우기**: 한 번에 0.65초쯤 걸립니다. 그동안 위 화면 홈 핸들이 잠깐 사라졌다 나타나고, 위 화면 키 입력(게임패드 포함)은
  이 앱의 임시 창으로 갑니다.
- **자동 지우기 조건**: 전체 화면 앱을 나와 다른 앱이나 홈이 앞에 왔을 때만 자동으로 합니다. 같은 앱 안에서 굳은 경우, 내비 바만 숨기는 앱에서
  굳은 경우는 자동으로 풀지 않으니 "띠 지우기" 아이콘을 씁니다.
- **회전 통일**: 위 화면 전체 화면 앱(게임, 전체 화면 영상)에서는 방향 요구를 풀어 앱이 정한 방향을 따릅니다. 이때 회전이 가로↔세로로 왕복하는 앱
  (확인한 예: YouTube)은 기억해 두고 전체 화면에서도 계속 기기 방향을 따르게 합니다. 시스템 자동 회전이 꺼져 있으면 위 화면 방향은 요구하지 않습니다.
- **최근 앱 패널**: 서비스가 켜져 있는 동안 화면 앞에 나온 앱만 기록합니다(최대 24개). 화면에 들어가는 칸 수까지만 보이고, 앱을 종료하는 기능은 없습니다.
- **전체 화면 판정**: 아래 화면 앱이 같은 창 안에서 전체 화면으로 바뀌는 경우(영상 앱의 전체 화면 버튼 등)는 2초마다 다시 읽어서,
  핸들이 숨는 데 최대 2초쯤 늦을 수 있습니다.

### 부록: 볼륨 동기화 (Duo Vol Sync)
아래 화면 앱 볼륨을 물리 볼륨 키(메인 볼륨)에 맞추는 기능은 별도 앱 **Duo Vol Sync** 에 있습니다: https://github.com/novasound6945/rp-duo-vol-sync

- PC 와 adb 가 필요한 고급 사용자용입니다(설치 방법은 그 앱의 안내를 따릅니다).
- Duo Vol Sync 가 설치되어 있으면 최근 앱 패널에 **볼륨 동기화: 켜짐/꺼짐** 버튼이 나타나 거기서 켜고 끌 수 있습니다.
- **두 APK 가 같은 키로 서명돼야 볼륨 버튼이 동작합니다.** 키가 다르면 버튼만 숨고, 설치가 막히지는 않습니다
  (Duo Vol Sync 가 실행 중에 호출한 앱의 서명을 검사합니다). 직접 빌드한다면 두 앱의 `build.sh` 에 같은
  `KEYSTORE` / `KEY_ALIAS` / `KEY_PASS` 를 줍니다.
- Duo Vol Sync 가 없거나 서명이 다를 때 버튼이 숨는 것은 코드로만 확인했습니다.

### 빌드
Gradle 없이 Android SDK 의 build-tools 와 JDK 만 씁니다.
```
./build.sh                    # out/duo-swipe-home.apk (res-local/ 이 있으면 함께 넣음)
NO_LOCAL_RES=1 ./build.sh     # out/duo-swipe-home-public.apk (res-local/ 빼고)
```
- SDK: `ANDROID_SDK_ROOT`(기본 `$HOME/Library/Android/sdk`, 없으면 `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS`(기본: 설치된 것 중 가장 높은 버전), android.jar: `PLATFORM`(기본: 가장 높은 `platforms/android-*`)
- 서명: `KEYSTORE`(기본 `./debug.keystore`, 없으면 만듦), `KEY_ALIAS`(기본 `duoswipe`), `KEY_PASS`(기본 `duoswipe-debug`)
- minSdk 30, targetSdk 32. build-tools 32.1.0-rc1, android-32, JDK 25 로 빌드했습니다.

### 삭제
```
adb uninstall org.duo.swipehome
```
또는 설정 > 앱에서 삭제합니다. Duo 배경화면을 쓰고 있었다면 다른 배경화면으로 먼저 바꿔 두는 것이 좋습니다.

---

### 라이선스
MIT 라이선스입니다. 자유롭게 쓰고, 고치고, 다시 배포해도 됩니다. 자세한 내용은 [LICENSE](LICENSE) 를 보세요.

## English

### What it does
An accessibility service for the Retroid Pocket Duo (dual screen). It adds a top-screen-style home gesture to the lower screen and fills
a few gaps when using both screens. Each feature can be turned on or off in the settings screen.

- **Gesture bar and home handle**: a thin bar with a white handle at the bottom of the lower screen. Swipe up and let go for the lower
  screen's home; swipe up and hold for recent apps. If the lower screen is already at home, a quick swipe also opens recent apps.
  A short tap on the bar is passed through to the app underneath.
- **Recent apps panel on the lower screen**: the system recent apps screen only appears on the top screen, so this app draws its own list
  of recently used apps on the lower screen. Tapping an item opens that app on the lower screen (an app running on the top screen is moved
  down). When off, swipe-and-hold opens the system recent apps on the top screen.
- **Rotate both screens together**: the lower screen follows the top screen's rotation, and the top screen (home included) rotates with the
  device unless a full-screen app is in front.
- **Clear stuck bar automatically**: fixes a firmware problem where a translucent bar stays at the bottom of the top screen. The launcher
  icon "Clear bar" does the same by hand.
- **PIP close button on the lower screen**: on this firmware a picture-in-picture window on the lower screen does not react to touch, so it
  cannot be closed. This adds a ✕ button at its corner.
- **Rotation mode**: Auto / Landscape / Portrait, changed from a quick settings tile, the panel button or the settings screen. The forced
  modes lock both screens to that orientation.
- **Status row in the recent apps panel**: clock, Wi-Fi and battery (with a bolt while charging) at the top of the panel.
- **Duo wallpaper**: a live wallpaper that keeps its picture centred in landscape and portrait (see Wallpaper below).

### Tested on
- Model: `Retroid Pocket Duo`
- Firmware: `RPDuo_V1.0.0.157_20261114_082914_user`
- Android 16

Tested on this one device only. Not tested on other devices or firmware.

### Install
1. Open the APK from the release on the device to install it, or from a computer run `adb install <APK file>`.
   (During development it was only installed with adb. Installing by tapping the APK on the device has not been tested.)
2. Open **Home Extension** from the app drawer, tap **Open accessibility settings**, find Home Extension and turn it on.
3. If that switch is greyed out: Android blocks accessibility for apps installed from a browser or file manager ("restricted settings").
   Open the app info screen (Settings > Apps > Home Extension), tap the menu at the top right, choose **Allow restricted settings**, then
   repeat step 2. (adb installs are not restricted, so this step has not been tested.)

Updating: installing a newer APK signed with the same key over the old one (`adb install -r`) was checked to keep the accessibility service
on and the settings intact. An APK signed with a different key cannot be installed over it; uninstall first.

### Settings screen
Open it with the **Home Extension** icon in the app drawer (or the settings entry of this app in accessibility settings). From the top:

1. Accessibility service state (on/off) and an **Open accessibility settings** button. When off, short instructions are shown.
2. Five feature switches. Changes apply immediately without restarting the service.

   | Switch | New install |
   |---|---|
   | Gesture bar and home handle | on |
   | Recent apps panel on the lower screen | on |
   | Rotate both screens together | off |
   | Clear stuck bar automatically | off |
   | PIP close button | off |

   A device that used an earlier version (with its settings still present) keeps all five on after the update.
   The new-install defaults were not tested on the device (checked in code and with the `defaults` output below).
3. **Rotation mode** (Auto / Landscape / Portrait). Same state as the quick settings tile and the panel button; follows changes made elsewhere.
4. **Set Duo wallpaper**: opens this app's live wallpaper preview, where you set it as wallpaper.
5. Version.

With "Rotate both screens together" off, this app does not request any screen orientation (both screens behave as the device normally does).
While the rotation mode is Landscape or Portrait, both screens are kept in that orientation regardless of that switch. With "Clear stuck
bar automatically" off, the "Clear bar" icon still works.

**Rotation mode**
- **Auto**: follows the device (as set by "Rotate both screens together").
- **Landscape**: locks the top screen to landscape and keeps the lower screen landscape too.
- **Portrait**: locks the top screen to portrait and keeps the lower screen portrait too.
- **It is recommended to turn off Retroid's own "Force landscape" and use this app's rotation mode instead.** While Retroid's Force
  landscape is on, the lower screen's orientation is fixed so this app cannot rotate it (checked on the device), and Portrait cannot be
  selected ("Turn off Retroid's Force landscape first"). Cycling from the tile or the panel button skips Portrait and goes to Auto.

### Usage
**Gesture bar** (bottom of the lower screen)

| Action | Result |
|---|---|
| Swipe up and let go | Lower screen home |
| Swipe up and hold briefly | Recent apps (lower-screen panel if enabled, otherwise system recents on the top screen) |
| Swipe up while the lower screen is at home | Recent apps |
| Short tap | Passed through to the app underneath |

- When the same app is in front on both screens (e.g. dual-screen games that use the lower screen as a touch screen), the bar ignores touches.
- When the lower-screen app is full screen, only the handle is hidden; the gesture still works.

**Recent apps panel** (lower screen)
- Tap an item to open it on the lower screen. Tap an empty area, press BACK, or rotate to close.
- Gamepad: D-pad to move, A to press, B to close.
- Top row: "Recent apps" title in the middle, the clock on the left (follows the device's 12/24-hour setting), Wi-Fi (dimmed with a slash
  when not connected) and battery level (with a bolt while a charger is plugged in) on the right. The Wi-Fi name (SSID) is not shown
  because reading it needs location permission.
- Buttons: **Top screen recents** (system recents on the top screen, gamepad input moved to the top screen), **Focus to top** (move gamepad
  input to the top screen), **Rotation: Auto/Landscape/Portrait** (each press goes to the next mode), **Volume sync: on/off** (only when
  Duo Vol Sync is installed, see the appendix).

**Quick settings tile "Rotation"**: add it from the quick settings editor (a tile added as "Force portrait" in 1.22 or earlier becomes
"Rotation"). Each press goes Auto → Landscape → Portrait → Auto, and the tile's second line shows the current mode. The state is saved
and survives a service restart.

**Launcher icon "Clear bar"**: clears the translucent bar stuck at the bottom of the top screen once (no screen is shown).

**Checking state with adb** (on this device app logs hardly show in logcat, so state is read with dumpsys)
```
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService defaults
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService set feat_rotation on
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService heal
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService panel show
```
The first prints state (the `features ...` line lists the five switches) and recent log lines; `defaults` prints the new-install defaults;
`set <key> on|off` changes a switch (`feat_gestures`, `feat_recents_panel`, `feat_rotation`, `feat_auto_heal`, `feat_pip_close`);
`heal` clears the bar once; `panel show|hide` opens or closes the lower-screen panel; `rotmode auto|landscape|portrait|next` changes
the rotation mode.

### Wallpaper
The stock still wallpaper is shifted sideways when the top screen is in portrait, so its centred picture gets cut off. The Duo wallpaper
redraws a black background with a centred logo and a pattern along the bottom whenever the screen size or orientation changes. The same
wallpaper is drawn on both screens.

- The public APK, and an APK built from this repository as is, draw **a plain black background**. The pictures taken from the device's stock
  wallpaper are not included in the repository.
- To use your own pictures, put two PNG files in `res-local/drawable-nodpi/` and build:
  - `wp_logo.png`: picture drawn in the centre
  - `wp_strip.png`: pattern repeated along the bottom edge
  - Size them in pixels for a 1920x1080 screen; they are drawn at (short screen side / 1080) times that size. Either one alone is fine.
  - `./build.sh` includes `res-local/` when building the APK (see Build below).
- To apply: **Set Duo wallpaper** in the settings screen, then set it from the preview. To undo, pick another wallpaper in Settings > Wallpaper.

### Known limitations
- Tested only on one Retroid Pocket Duo with the firmware above.
- **Lower-screen PIP**: the firmware does not handle touches on PIP windows on the lower screen (no menu appears). Closing with the ✕ button
  sends the app to the background and stops it (it is not killed).
- **Lower screen reverse landscape**: the lower screen does not rotate to 180-degree landscape. The firmware keeps normal landscape even when
  that orientation is requested.
- **Retroid's Force landscape**: while it is on, the lower screen's orientation is fixed, so neither rotation sync nor the rotation mode
  can rotate the lower screen.
- **Clearing the stuck bar** takes about 0.65 s. During that time the top-screen home handle briefly disappears and key input on the top
  screen (gamepad included) goes to this app's temporary window.
- **When automatic clearing runs**: only when you leave a full-screen app and another app or the home screen comes to the front. A bar stuck
  within the same app, or in an app that hides only the navigation bar, is not cleared automatically; use the "Clear bar" icon.
- **Rotation**: with a full-screen app on the top screen (games, full-screen video) the orientation request is released so the app decides.
  Apps that then flip between landscape and portrait (seen with YouTube) are remembered and keep following the device in full screen. When
  system auto-rotate is off, no orientation is requested for the top screen.
- **Recent apps panel**: only apps that came to the front while the service was running are recorded (up to 24). Only as many as fit on the
  screen are shown, and there is no way to close apps from it.
- **Full-screen detection**: when a lower-screen app switches to full screen inside the same window (e.g. a video player's full-screen
  button), it is re-checked every 2 seconds, so hiding the handle can lag by up to about 2 seconds.

### Appendix: volume sync (Duo Vol Sync)
Keeping the lower-screen app volume in step with the hardware volume keys (main volume) is done by a separate app, **Duo Vol Sync**:
https://github.com/novasound6945/rp-duo-vol-sync

- It is for advanced users and needs a computer with adb (follow that app's instructions to install it).
- When Duo Vol Sync is installed, a **Volume sync: on/off** button appears in the recent apps panel to turn it on or off.
- **The volume button works only if both APKs are signed with the same key.** With different keys the button is simply hidden;
  installation is not blocked (Duo Vol Sync checks the caller's signature at run time). If you build them yourself, pass the same
  `KEYSTORE` / `KEY_ALIAS` / `KEY_PASS` to both `build.sh` scripts.
- That the button is hidden without Duo Vol Sync, or with a different signing key, was checked in code only.

### Build
No Gradle; only the Android SDK build-tools and a JDK.
```
./build.sh                    # out/duo-swipe-home.apk (includes res-local/ if present)
NO_LOCAL_RES=1 ./build.sh     # out/duo-swipe-home-public.apk (without res-local/)
```
- SDK: `ANDROID_SDK_ROOT` (default `$HOME/Library/Android/sdk`, then `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS` (default: highest installed), android.jar: `PLATFORM` (default: highest `platforms/android-*`)
- Signing: `KEYSTORE` (default `./debug.keystore`, created if missing), `KEY_ALIAS` (default `duoswipe`), `KEY_PASS` (default `duoswipe-debug`)
- minSdk 30, targetSdk 32. Built with build-tools 32.1.0-rc1, android-32 and JDK 25.

### Uninstall
```
adb uninstall org.duo.swipehome
```
or remove it from Settings > Apps. If you use the Duo wallpaper, switch to another wallpaper first.

### License
MIT License. You are free to use, modify and redistribute it. See [LICENSE](LICENSE).
