# Home Extension (홈 익스텐션)

> **베타 버전입니다.** 사용자 피드백을 받는 중입니다. 써 보시고 문제나 의견이 있으면 [이슈](https://github.com/novasound6945/rp-duo-extension/issues)에 남겨 주세요.
>
> **Beta.** Collecting user feedback. If you hit a problem or have a suggestion, please open an [issue](https://github.com/novasound6945/rp-duo-extension/issues).

예전 이름: Duo Swipe Home

[한국어](#한국어) | [English](#english)

## 한국어

### 한눈에 보기
Retroid Pocket Duo 의 아래 화면을 위 화면처럼 쓰게 해 주는 앱입니다. 아래 화면에 홈 제스처와 최근 앱 패널을 붙이고,
두 화면을 같이 쓸 때 불편한 점(회전, 앱 옮기기 등)을 메웁니다.

<img src="docs/panel.png" alt="아래 화면 최근 앱 패널" width="360"> <img src="docs/settings.png" alt="설정 화면" width="300">

- **아래 화면 제스처**: 맨 아래를 짧게 쓸어올리면 홈, 길게 쓸어올리거나 쓸고 멈추면 최근 앱.
- **아래 화면 최근 앱 패널**: 최근에 쓴 앱을 아래 화면에서 바로 엽니다. 게임패드로도 조작합니다.
- **화면 맞바꾸기**: 패널 가운데 ⇅ 버튼으로 위·아래 화면의 앱 자리를 바꿉니다.
- **회전 모드**: 자동 / 강제 가로 / 강제 세로를 패널 버튼·빠른 설정 타일·설정 화면에서 바꿉니다.
- **시계·와이파이·배터리**: 패널 맨 위에 보여 줍니다.
- **앱 안에서 업데이트**: GitHub 릴리즈에 새 버전이 있으면 패널 맨 위에 "새 버전"이 뜨고, 설정 화면에서 받아 설치합니다(아래 '업데이트').

**설치 3단계**
1. [릴리즈](https://github.com/novasound6945/rp-duo-extension/releases)에서 APK 를 받습니다.
2. 기기에서 APK 를 열어 설치합니다.
3. 앱 서랍의 **홈 익스텐션** 을 열고 **접근성 설정 열기** → 홈 익스텐션을 켭니다(스위치가 회색이면 아래 '설치' 참고).

아래는 자세한 설명입니다.

### 무엇을 하나요
Retroid Pocket Duo(듀얼 화면) 아래 화면에 위 화면과 같은 홈 제스처를 붙이고, 두 화면을 같이 쓸 때 불편한 점 몇 가지를 메우는
접근성 서비스 앱입니다. 기능마다 설정 화면에서 따로 켜고 끕니다.

- **제스처 띠와 홈 핸들**: 아래 화면 맨 아래에 얇은 띠와 흰 핸들을 붙입니다. 띠에서 짧게 쓸어올리고 떼면 아래 화면 홈,
  길게 쓸어올리거나 쓸어올린 채 잠깐 멈추면 최근 앱이 뜹니다. 아래 화면이 이미 홈이면 짧게 쓸어도 최근 앱이 뜹니다.
  띠를 짧게 탭하면 그 탭은 아래 앱에 그대로 전달됩니다.
- **아래 화면 최근 앱 패널**: 시스템 최근 앱 화면은 위 화면에만 나옵니다. 그래서 이 앱이 기록한 최근 앱 목록을 아래 화면에 직접 그립니다.
  항목을 누르면 그 앱을 아래 화면에서 엽니다(위 화면에서 돌던 앱도 아래로 옮겨 옵니다). 끄면 위 화면에 시스템 최근 앱이 뜹니다.
- **두 화면 회전 통일**: 아래 화면이 위 화면의 회전을 따라가고, 위 화면은 전체 화면 앱이 아니면 홈을 포함해 기기 방향을 따라 돕니다.
- **굳은 띠 자동 지우기**: 위 화면 아래쪽에 반투명 띠가 계속 남는 펌웨어 문제를 이 앱이 자동으로 풉니다.
- **아래 화면 PIP 닫기 버튼**: 이 펌웨어에서는 아래 화면의 PIP 창을 눌러도 메뉴가 뜨지 않아 닫을 수 없습니다. PIP 창 모서리에 ✕ 버튼을 붙입니다.
- **회전 모드**: 자동 / 강제 가로 / 강제 세로. 빠른 설정 타일·패널 버튼·설정 화면에서 바꿉니다. 강제 모드는 두 화면을 그 방향으로 고정합니다.
- **최근 앱 패널 상태 줄**: 패널 맨 위에 시계, 와이파이, 배터리(충전기가 꽂혀 있으면 번개)를 보여 줍니다.
- **화면 맞바꾸기**: 패널 가운데 버튼으로 위 화면 앱과 아래 화면 앱의 자리를 바꿉니다.
- **Duo 배경화면**: 가로·세로 어느 방향에서도 그림이 가운데 오도록 직접 그리는 라이브 배경화면(아래 '배경화면' 참고).

### 확인한 기기
- 모델: `Retroid Pocket Duo`
- 펌웨어: `RPDuo_V1.0.0.157_20261114_082914_user`
- Android 16

이 한 대에서만 확인했습니다. 다른 기기·펌웨어에서는 확인하지 않았습니다.

### 설치
1. 릴리즈의 APK 를 기기에서 열어 설치합니다. PC 가 있으면 `adb install <APK 파일>` 로도 됩니다.
   - 확인한 경로: 파일 앱의 다운로드 폴더에서 APK 를 누름 → "보안상의 이유로 현재 이 출처의 알 수 없는 앱을 … 설치할 수 없습니다"(다운로드 관리자)
     → **설정** → **이 소스에서 가져온 앱 설치 허용** 켜기 → 뒤로 → "이 앱을 설치하시겠습니까?" **설치** → "앱이 설치되었습니다" **열기**.
     Play 프로텍트 경고는 나오지 않았습니다. 처음 한 번 허용한 뒤에는 바로 설치 확인이 나옵니다.
2. 앱 서랍에서 **홈 익스텐션** 을 엽니다(설치 화면의 **열기** 도 같음). **접근성 설정 열기** → 목록의 **홈 익스텐션** → **홈 익스텐션 사용** 스위치 →
   "홈 익스텐션에서 기기를 완전히 제어하도록 허용하시겠습니까?" 창을 아래로 넘겨 **허용**. 돌아오면 설정 화면 맨 위가 "접근성 서비스: 켜짐"이 됩니다.
3. 그 스위치가 회색으로 막혀 있으면: 안드로이드는 브라우저·파일 관리자로 설치한 앱의 접근성 권한을 '제한된 설정'으로 막을 수 있습니다.
   앱 정보 화면(설정 > 앱 > 홈 익스텐션) 오른쪽 위 메뉴에서 **제한된 설정 허용** 을 누른 뒤 2번을 다시 합니다.
   (확인한 기기·펌웨어에서는 파일 앱으로 설치했는데도 스위치가 막히지 않아 이 단계가 필요 없었습니다. 막힌 경우의 화면은 확인하지 못했습니다.)

업데이트: 같은 키로 서명된 새 APK 를 덮어 설치하면(`adb install -r`) 접근성 서비스가 켜진 채로, 설정도 그대로 남는 것을 확인했습니다.
서명 키가 다른 APK 는 덮어 설치되지 않으니 먼저 지워야 합니다.

### 설정 화면
앱 서랍의 **홈 익스텐션** 아이콘(또는 접근성 설정의 이 앱 항목에 있는 설정)으로 엽니다. 위에서부터:

1. 접근성 서비스 상태(켜짐/꺼짐)와 **접근성 설정 열기** 버튼. 꺼져 있으면 켜는 법이 함께 나옵니다.
2. 기능 스위치 여섯 개. 바꾸면 서비스 재시작 없이 바로 적용됩니다.

   | 스위치 | 새로 설치했을 때 |
   |---|---|
   | 제스처 띠와 홈 핸들 | 켜짐 |
   | 아래 화면 최근 앱 패널 | 켜짐 |
   | 두 화면 회전 통일 | 꺼짐 |
   | 굳은 띠 자동 지우기 | 켜짐 |
   | PIP 닫기 버튼 | 꺼짐 |
   | 두 화면 앱은 위 화면에서 열기 (1.26) | 꺼짐 |

   이전 판을 쓰던 기기(설정 값이 남아 있는 경우)는 업데이트 뒤에도 앞의 다섯 개가 모두 켜진 채로 유지됩니다. '두 화면 앱은 위 화면에서 열기'는
   업데이트해도 꺼져 있습니다(직접 켭니다).
   새로 설치했을 때의 기본값은 기기에서 지웠다 새로 설치해 확인했습니다(회전 모드는 자동, 제스처 값은 기본값).
3. **회전 모드** (자동 / 강제 가로 / 강제 세로). 빠른 설정 타일·패널 버튼과 같은 상태이고, 다른 곳에서 바꾸면 이 화면도 따라 바뀝니다.
4. **Duo 배경화면 설정** 버튼: 이 앱의 라이브 배경화면 미리보기를 엽니다. 미리보기에서 배경화면으로 설정합니다.
5. **업데이트**: 지금 버전, 새 버전 확인 결과, **지금 확인**·**업데이트**·**릴리즈 페이지 열기** 버튼, **새 버전 자동 확인** 스위치(아래 '업데이트').

"두 화면 회전 통일"을 끄면 이 앱은 화면 방향을 요구하지 않습니다(위·아래 모두 기기 기본 동작). 회전 모드가 강제 가로·강제 세로인
동안은 이 스위치와 상관없이 두 화면이 그 방향으로 맞춰집니다.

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
| 짧게 쓸어올리고 뗌 | 아래 화면 홈 |
| 길게 쓸어올림(약 180dp 이상) | 최근 앱 (패널이 켜져 있으면 아래 화면 패널, 꺼져 있으면 위 화면 시스템 최근 앱). 손을 떼기 전에 뜹니다 |
| 쓸어올린 채 잠깐 멈춤(약 0.12초) | 최근 앱 |
| 아래 화면이 홈일 때 쓸어올림 | 최근 앱 |
| 짧게 탭 | 아래 앱에 그대로 전달 |

- **두 화면을 함께 쓰는 앱 중**(위·아래에 같은 앱, 아래 화면을 터치 화면으로 쓰는 에뮬레이터·게임 등)에는 **두 단계 쓸기**가 됩니다(1.26).
  - 핸들이 숨고 띠가 화면 맨 끝의 얇은 줄(6dp)로 줄어듭니다. 그 위쪽은 모두 게임이 받습니다.
  - 그 줄에서 위로 쓸면(24dp 이상) **핸들만 나타납니다**(아무 동작 없음). 줄에서 시작한 탭·옆으로 긋기는 게임에 그대로 넘깁니다.
  - 핸들이 보이는 동안(2.5초, 만지면 연장) 다시 쓸면 평소 제스처입니다: 길게 쓸거나 쓸고 멈추면 최근 앱 패널,
    짧게 쓸고 떼면 **위·아래 두 화면 모두 홈**(게임에서 나가기). 게임으로 돌아오면 다시 얇은 줄이 됩니다.
    핸들이 나타난 직후 0.3초 동안의 터치는 무시합니다(나타내기 쓸기를 이어서 한 번 더 해 바로 게임에서 나가는 실수 방지).
  - 확인한 앱: Azahar·SKULL(3DS), melonDualDS(DS) — 게임 실행 중. 위 화면에 PIP 가 떠 있어도 같습니다. 에뮬레이터 메뉴 화면처럼 아래 화면을
    쓰지 않는 동안은 평소 띠입니다. 줄에서 시작한 드래그가 게임에 들어가는 것은 기록으로만 확인했습니다(탭은 화면으로 확인).
  - 값은 `gesture thin|reveal|show <값>` 으로 바꿀 수 있습니다(아래 adb 절). 제스처 스위치를 끄면 없습니다.
- 아래 화면 앱이 전체 화면이면 핸들만 숨깁니다. 띠 제스처는 그대로 됩니다.

**최근 앱 패널** (아래 화면)
- 항목을 누르면 그 앱을 아래 화면에서 엽니다. **아래로 쓸면 닫힙니다**(1.29, 패널 어디서 시작해도 됨: 손가락을 따라 내려가다가 48dp 넘게
  끌거나 빠르게 튕기면 닫히고, 덜 끌면 제자리로). 예전처럼 **화면 맨 아래 가장자리에서 위로 한 번 더 쓸어도** 닫힙니다(가로 전체, 맨 아래 버튼의 아래쪽 절반에서 시작해도 —
  홈으로 가려다 패널이 떠 버렸을 때). 패널 중간에서 위·옆으로 쓸면 아무 일도 없고, 움직인 터치는 버튼·앱을 누르지 않습니다.
  빈 곳 탭, BACK, 게임패드 B 로도 닫힙니다. 아래쪽 버튼은 둘레를 살짝 빗나가게 눌러도(12dp 안)
  그 버튼이 눌리고, 버튼 묶음 바로 아래를 눌러도 패널이 닫히지 않습니다(묶음 사이 가운데 빈 곳은 닫힘). 화면이 돌면(기기를 돌리거나 빠른 설정 타일 등으로 회전 모드를 바꿈) 닫힙니다.
  단 패널의 회전 버튼으로 바꾼 경우는 닫히지 않습니다(아래 버튼 설명).
- 게임패드: D패드로 이동, A 로 누르기, B 로 닫기.
- 맨 위 줄: 가운데 "최근 앱" 제목, 왼쪽 시계(기기의 12/24시간 설정을 따름), 오른쪽 와이파이(연결 안 되면 흐리게 + 사선)와 배터리
  잔량(충전기가 꽂혀 있으면 번개). 와이파이 이름(SSID)은 위치 권한이 필요해 보여 주지 않습니다.
  새 버전이 확인돼 있으면 시계 옆에 초록색 **새 버전** 표시가 붙고, 누르면 패널이 닫히며 아래 화면에 설정 화면의 업데이트 항목이 열립니다
  (터치로만 누를 수 있고 게임패드 이동에는 끼지 않습니다).
- 왼쪽 아래 아이콘 버튼 두 개:
  - **위 화면 최근 앱**(위 화면이 굵게 그려진 두 화면 기기 아이콘): 위 화면에 시스템 최근 앱을 띄우고 게임패드 입력을 위 화면으로.
  - **포커스 위로**(게임패드 + 위 화살표 아이콘): 게임패드 입력을 위 화면으로.
  - 이 두 버튼은 눌러도 패널이 닫히지 않고, 누른 버튼 옆에 설명이 잠깐 떴다 사라집니다(1.28).
- 오른쪽 아래:
  - **볼륨 동기화: 켜짐/꺼짐** 글자 버튼(Duo Vol Sync 가 설치되어 있을 때만, 아래 부록 참고).
  - **회전 모드** 아이콘 버튼. 자동은 회전 화살표 아이콘, 강제 가로는 누운 기기 + 자물쇠, 강제 세로는 선 기기 + 자물쇠입니다.
    누를 때마다 다음 모드로 갑니다. 패널은 열린 채로 남습니다: 방향이 그대로면 아이콘만 바뀌고, 화면이 돌면 돈 뒤 새 방향 배치로 바로 다시 열립니다.
    게임패드 선택은 이 버튼에 남아 연달아 누를 수 있습니다.
- **아이콘 설명 라벨**: 아이콘 버튼(맞바꾸기 ⇅ 포함) 옆에 작은 설명이 뜹니다.
  - 게임패드로 그 버튼을 고르고 있는 동안.
  - 길게 눌렀을 때(길게 누르면 버튼이 눌리지 않습니다).
  - 회전 버튼을 누른 직후 새 모드 이름.
  - 패널을 처음 세 번 열 때 모두 잠깐.
  - 맨 아래 줄 가운데의 **(?) 버튼**을 누를 때 모두 4초. 다시 누르거나 다른 곳을 누르면 바로 사라지고, 패널은 닫히지 않습니다.
- **화면 맞바꾸기** (가운데): 위 화면 앱 아이콘, 교환 버튼(⇅), 아래 화면 앱 아이콘이 실제 화면처럼 세로로 놓입니다. 교환 버튼을 누르면
  위 화면 앱은 아래로, 아래 화면 앱은 위로 옮기고 패널을 닫습니다. 한쪽이 홈이면 앱만 반대쪽으로 옮기고 앱이 있던 화면은 홈으로 갑니다.
  둘 다 홈이거나, 같은 앱이 두 화면을 함께 쓰는 중이면(아래 화면에 그 앱의 창이 떠 있는 듀얼 화면 게임 등) 버튼이 흐리게 바뀌고
  눌리지 않습니다. 게임패드로도 버튼에 갈 수 있습니다. 맞바꾼 뒤 게임패드·키 입력은, 두 앱을 바꾼 경우 위 화면으로, 한쪽이 홈이었던
  경우 앱을 옮겨 간 화면으로 갑니다(기기에서 확인).

**빠른 설정 타일 "회전 모드"**: 빠른 설정 편집에서 타일을 추가합니다(1.22 까지 "강제 세로"로 추가해 둔 타일은 그대로 "회전 모드"가 됩니다).
누를 때마다 자동 → 강제 가로 → 강제 세로 → 자동으로 바뀌고, 타일 아래 줄에 지금 모드가 나옵니다. 상태는 저장되어 서비스가 다시 시작돼도 유지됩니다.

**adb 로 상태 보기** (이 기기는 logcat 으로 앱 로그가 거의 보이지 않아 상태를 dumpsys 로 읽습니다)
```
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService defaults
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService set feat_rotation on
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService heal
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService panel show
```
첫 줄은 상태(`features ...` 줄에 스위치 여섯 개)와 최근 기록, `defaults` 는 새 설치 기본값 표, `set <키> on|off` 는 스위치 변경
(`feat_gestures`, `feat_recents_panel`, `feat_rotation`, `feat_auto_heal`, `feat_pip_close`, `feat_dual_top`), `dualapps` 는 기억된 두 화면 앱 목록(`dualapps clear` 로 지움), `heal` 은 굳은 띠 지우기 한 번(시험용), `handlefix` 는 아래 '회전 뒤 남는 시스템 핸들' 정리 한 번(시험용),
`panel show|hide` 는 아래 화면 패널 열기/닫기, `rotmode auto|landscape|portrait|next` 는 회전 모드 변경입니다.
`gesture hold|slop|long <값>` 은 최근 앱 판정 값, `gesture thin|reveal|show <값>` 은 두 화면 앱 중 두 단계 쓸기 값(얇은 줄 dp, 나타내기 거리 dp, 핸들 유지 ms), `gesture reset` 은 기본값으로.
`update check|status|install|clear` 는 업데이트 시험용입니다(`update check tag <태그>` 는 그 태그의 릴리즈로 확인, `update force` 는 확인한 릴리즈를
버전과 상관없이 새 버전으로 취급).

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

### 업데이트
이 앱은 GitHub 릴리즈(https://github.com/novasound6945/rp-duo-extension/releases)에서 새 버전을 확인하고 앱 안에서 설치할 수 있습니다.

- **확인**: 설정 화면의 **지금 확인** 을 누르거나, **새 버전 자동 확인** 이 켜져 있으면(기본 켜짐) 설정 화면을 열 때(최대 6시간에 한 번),
  최근 앱 패널을 열 때(최대 하루에 한 번) 저절로 확인합니다. 패널을 여는 동작은 기다리지 않습니다(확인은 뒤에서 합니다).
  실패하면(인터넷 없음, GitHub 요청 한도 등) 설정 화면에 그 사유만 보여 주고 끝납니다.
- **새 버전이 있으면**: 설정 화면에 "새 버전 X 가 있습니다"와 릴리즈 설명 앞부분, **업데이트** 버튼이 나오고, 패널 맨 위에 **새 버전** 표시가 뜹니다.
- **업데이트**: 누르면 APK 를 받아(진행률 표시) 이 앱이 맞는지(패키지 이름, 버전, 서명 키) 확인한 뒤 안드로이드 설치 화면으로 넘깁니다.
  - 처음에는 안드로이드가 이 앱의 **알 수 없는 앱 설치** 허용을 묻습니다. 허용하고 돌아오면 이어서 진행합니다.
  - **마지막 설치 확인은 안드로이드가 묻습니다**("이 앱을 업데이트하시겠습니까?"). 이 앱이 대신 누르지 않습니다.
  - 설치에 실패하면(취소, 서명 키가 다름, 더 낮은 버전 등) 설정 화면에 사유가 나옵니다. 받은 파일은 설치에 넘긴 뒤 바로 지웁니다.
- **끄는 법**: 설정 화면의 **새 버전 자동 확인** 을 끕니다. 끄면 이 앱은 사용자가 **지금 확인**·**업데이트** 를 누를 때 말고는 인터넷에 접속하지 않습니다.
- 서명 키가 다른 APK(직접 빌드한 판 등)는 덮어 설치되지 않습니다. 그때는 앱을 지우고 새로 설치해야 합니다.
- 확인한 것(기기): 새 버전 확인, 패널 표시, '알 수 없는 앱 설치' 허용 흐름, 내려받기와 크기 확인, 낮은 버전이 거부되고 그 사유가 보이는 것,
  그리고 앱 안에서 실제로 설치되는 것. 새로 설치한 1.24 에서 1.25 릴리즈로 올라가는 것을 확인했습니다(설치 뒤 접근성 서비스가 켜진 채 다시 붙고
  설정이 그대로, 설정 화면에 "1.25 로 업데이트했습니다").
- **설치 확인은 매번 나옵니다**: 이 앱으로 한 번 설치한 뒤에도 두 번째 업데이트에서 안드로이드가 다시 물었습니다. 확인 없이 업데이트되는 조건은
  이 기기에서 맞지 않았습니다.

### 권한
- **인터넷**(`INTERNET`): GitHub 에 새 버전을 묻고(`api.github.com`) APK 를 받는 데만 씁니다. 그 밖의 통신은 없고, 사용 기록이나 기기 정보를
  보내거나 모으지 않습니다. GitHub 에 보내는 것은 일반적인 HTTPS 요청(앱 이름 "HomeExtension" 이 든 User-Agent)뿐입니다.
- **앱 설치 요청**(`REQUEST_INSTALL_PACKAGES`): 받은 새 버전 APK 를 설치 화면에 넘기는 데만 씁니다. 사용자가 '알 수 없는 앱 설치'를 허용해야 동작합니다.
- **확인 없이 업데이트**(`UPDATE_PACKAGES_WITHOUT_USER_ACTION`): 안드로이드 조건이 맞을 때 이 앱이 설치한 판을 다시 업데이트하면서 확인 화면을 줄이려는
  권한입니다. 확인한 기기에서는 조건이 맞지 않아 매번 물었습니다.
- **네트워크 상태**(`ACCESS_NETWORK_STATE`): 패널 상태 줄의 와이파이 연결 여부 표시용입니다(와이파이 이름은 읽지 않음).
- 기기의 앱 정보에 **알림** 권한이 보일 수 있지만 이 앱의 매니페스트에는 없습니다(안드로이드가 예전 대상 버전 앱에 붙이는 항목). 이 앱은 알림을 보내지 않습니다.

### 두 화면 앱은 위 화면에서 열기 (1.26, 선택 기능, 기본 꺼짐)
두 화면을 함께 쓰는 앱(3DS 에뮬레이터 Azahar 등)은 본 화면이 아래 화면에서 시작되면 위 화면을 쓰지 않고, 위 화면 최근 앱에서 골라도
아래 화면에서만 앞으로 옵니다(기기에서 확인). 설정 화면에서 이 스위치를 켜면:
- 이 앱이 두 화면을 쓰는 것을 한 번이라도 본 앱(스위치와 상관없이 기억해 둡니다)을 패널에서 누르면 아래가 아니라 **위 화면**에서 엽니다.
- 그런 앱이 아래 화면에만 떠 있고 1초쯤 지나도 그대로면 **위 화면으로 옮깁니다**(위 화면에 있던 다른 앱은 뒤로 갑니다). 같은 앱은 30초 안에 다시 옮기지 않습니다.
- 그런 앱을 아래 화면으로 내리는 맞바꾸기는 막습니다(버튼이 흐려짐). 아래에만 뜬 그 앱을 위로 올리는 맞바꾸기는 됩니다.
- 끄면 1.25 와 같습니다. 확인한 앱: Azahar(게임 실행 중). 한 번도 두 화면을 쓴 적이 없는 앱은 기억되지 않아 해당하지 않습니다.

### 알려진 한계
- Retroid Pocket Duo 한 대, 위 펌웨어에서만 확인했습니다.
- **아래 화면 PIP**: 펌웨어가 아래 화면 PIP 창의 터치를 처리하지 않습니다(눌러도 메뉴가 뜨지 않음). ✕ 버튼으로 닫으면 그 앱은
  뒤로 가서 멈춥니다(종료되지는 않음).
- **아래 화면 '반대 가로'**: 아래 화면은 180도 돌아간 가로가 되지 않습니다. 이 방향을 요구해도 펌웨어가 기본 가로로 둡니다.
- **레트로이드 '강제 가로'**: 켜져 있는 동안 아래 화면 방향이 고정되어, 회전 통일·회전 모드로 아래 화면을 돌릴 수 없습니다.
- **회전 뒤 남는 시스템 핸들**: 위 화면 핸들에서 앱 빠른 전환이 시작됐다 취소되면, 런처가 그때의 방향을 기억한 채로 남아 화면이 돈 뒤
  예전 방향 자리(왼쪽 가장자리 등)에 시스템 핸들이 하나 더 그려질 수 있습니다(위·아래 화면 모두). 이 앱이 만드는 것이 아니고 런처 동작입니다.
  이 상태는 앱에서 알아낼 수 없어서, 이 앱은 회전 모드를 바꿀 때 위 화면에 잠깐 투명 화면을 띄우고 홈으로 쓸어 올리는 정리를 합니다
  (위 화면이 홈 화면이면 바로, 앱이 떠 있으면 위 화면이 홈 화면으로 돌아왔을 때 한 번. 최근 앱 화면을 보는 동안에는 하지 않습니다). 정리는 0.6~0.7초쯤 걸리고, 그동안 위 화면이 투명 화면 위에서
  홈으로 넘어가는 모습이 잠깐 보입니다. 위 화면에 앱이 떠 있는 동안은 핸들이 남아 있을 수 있고, 홈 버튼만으로는 풀리지 않습니다(기기에서 확인).
  핸들을 보이게 만드는 쪽으로 이 앱이 아는 것은 이 경우뿐이며, 그 상태는 이 앱이 볼 수 있는 창 목록에 나타나지 않습니다.
- **굳은 띠 지우기**: 한 번에 0.65초쯤 걸립니다. 그동안 위 화면 홈 핸들이 잠깐 사라졌다 나타나고, 위 화면 키 입력(게임패드 포함)은
  이 앱의 임시 창으로 갑니다.
- **자동 지우기 조건**: 전체 화면 앱을 나와 다른 앱이나 홈이 앞에 왔을 때만 자동으로 합니다. 같은 앱 안에서 굳은 경우, 내비 바만 숨기는 앱에서
  굳은 경우는 자동으로 풀지 않습니다(다른 앱이나 홈으로 나갔다 오면 풉니다).
- **회전 통일**: 위 화면 전체 화면 앱(게임, 전체 화면 영상)에서는 방향 요구를 풀어 앱이 정한 방향을 따릅니다. 이때 회전이 가로↔세로로 왕복하는 앱
  (확인한 예: YouTube)은 기억해 두고 전체 화면에서도 계속 기기 방향을 따르게 합니다. 시스템 자동 회전이 꺼져 있으면 위 화면 방향은 요구하지 않습니다.
- **최근 앱 패널**: 서비스가 켜져 있는 동안 화면 앞에 나온 앱만 기록합니다(최대 24개). 화면에 들어가는 칸 수까지만 보이고, 앱을 종료하는 기능은 없습니다.
- **화면 맞바꾸기**: 앱을 그 앱의 실행 아이콘과 같은 방법으로 반대 화면에 다시 여는 방식입니다. 확인한 앱(설정, 시계, Chrome)은 프로세스와 화면이 그대로
  옮겨졌고 다시 시작하지 않았습니다. 다만 앱 아이콘이 아닌 다른 경로로 열린 화면(다른 앱의 링크로 연 화면 등)은 옮길 때 그 앱의 첫 화면이 하나 더
  열릴 수 있습니다(기기에서 확인). 그 밖의 앱은 확인하지 않았습니다.
  자기 화면 위에 특수한 전체 화면 창을 띄우는 앱(StarDroid Duo 등)도 아래 화면에 있으면 그 앱으로 알아봅니다(1.30, 예전에는 '홈'으로 보였음).
- **강제 세로 + 레트로이드 '강제 가로'**: 회전 모드가 강제 세로인 채로 레트로이드 '강제 가로'를 켜면 위 화면은 세로, 아래 화면은 가로가
  될 수 있습니다. 레트로이드 '강제 가로'는 꺼 두고 이 앱의 회전 모드를 쓰세요.
- **전체 화면 판정**: 아래 화면 앱이 같은 창 안에서 전체 화면으로 바뀌는 경우(영상 앱의 전체 화면 버튼 등)는 2초마다 다시 읽어서,
  핸들이 숨는 데 최대 2초쯤 늦을 수 있습니다.

### 부록: 볼륨 동기화 (Duo Vol Sync)
아래 화면 앱 볼륨을 물리 볼륨 키(메인 볼륨)에 맞추는 기능은 별도 앱 **Duo Vol Sync** 에 있습니다: https://github.com/novasound6945/rp-duo-vol-sync

- PC 와 adb 가 필요한 고급 사용자용입니다(설치 방법은 그 앱의 안내를 따릅니다).
- Duo Vol Sync 가 설치되어 있으면 최근 앱 패널에 **볼륨 동기화: 켜짐/꺼짐** 버튼이 나타나 거기서 켜고 끌 수 있습니다.
- **두 APK 가 같은 키로 서명돼야 볼륨 버튼이 동작합니다.** 키가 다르면 버튼만 숨고, 설치가 막히지는 않습니다
  (Duo Vol Sync 가 실행 중에 호출한 앱의 서명을 검사합니다). 직접 빌드한다면 두 앱의 `build.sh` 에 같은
  `KEYSTORE` / `KEY_ALIAS` / `KEY_PASS` 를 줍니다.
- Duo Vol Sync 를 사용 중지해 앱을 찾을 수 없는 상태에서 버튼이 숨는 것은 기기에서 확인했고, 서명이 다른 경우는 코드로만 확인했습니다.

### 빌드
Gradle 없이 Android SDK 의 build-tools 와 JDK 만 씁니다.
```
./build.sh                    # out/duo-swipe-home.apk (res-local/ 이 있으면 함께 넣음)
NO_LOCAL_RES=1 ./build.sh     # out/duo-swipe-home-public.apk (res-local/ 빼고)
```
- SDK: `ANDROID_SDK_ROOT`(기본 `$HOME/Library/Android/sdk`, 없으면 `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS`(기본: `32.1.0-rc1` 이 있으면 그것, 없으면 설치된 것 중 가장 높은 버전), android.jar: `PLATFORM`(기본: `android-32` 가 있으면 그것, 없으면 가장 높은 `platforms/android-*`). 릴리즈는 고정 버전으로 만듭니다.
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

### At a glance
An app that makes the lower screen of the Retroid Pocket Duo work like the top screen. It adds a home gesture and a recent apps panel to
the lower screen, and smooths over a few rough edges of using both screens (rotation, moving apps between screens).

<img src="docs/panel.png" alt="Recent apps panel on the lower screen" width="360"> <img src="docs/settings.png" alt="Settings screen" width="300">

(The screenshots show the Korean interface; on an English device the text is in English.)

- **Lower-screen gestures**: a short swipe up from the bottom goes home; a long swipe or swipe-and-hold opens recent apps.
- **Recent apps panel on the lower screen**: open recently used apps right on the lower screen. Works with the gamepad too.
- **Swap screens**: the ⇅ button in the middle of the panel swaps the top and lower screen apps.
- **Rotation mode**: Auto / Landscape / Portrait from the panel button, a quick settings tile or the settings screen.
- **Clock, Wi-Fi and battery** at the top of the panel.
- **In-app updates**: when GitHub Releases has a newer version, the panel shows "Update" at the top and the settings screen downloads and
  installs it (see Updates below).

**Install in three steps**
1. Download the APK from [Releases](https://github.com/novasound6945/rp-duo-extension/releases).
2. Open the APK on the device to install it.
3. Open **Home Extension** from the app drawer, tap **Open accessibility settings** and turn Home Extension on (if the switch is greyed
   out, see Install below).

Details follow.

### What it does
An accessibility service for the Retroid Pocket Duo (dual screen). It adds a top-screen-style home gesture to the lower screen and fills
a few gaps when using both screens. Each feature can be turned on or off in the settings screen.

- **Gesture bar and home handle**: a thin bar with a white handle at the bottom of the lower screen. A short swipe up goes to the lower
  screen's home; a long swipe up or swipe-and-hold opens recent apps. If the lower screen is already at home, a short swipe also opens
  recent apps.
  A short tap on the bar is passed through to the app underneath.
- **Recent apps panel on the lower screen**: the system recent apps screen only appears on the top screen, so this app draws its own list
  of recently used apps on the lower screen. Tapping an item opens that app on the lower screen (an app running on the top screen is moved
  down). When off, swipe-and-hold opens the system recent apps on the top screen.
- **Rotate both screens together**: the lower screen follows the top screen's rotation, and the top screen (home included) rotates with the
  device unless a full-screen app is in front.
- **Clear stuck bar automatically**: fixes a firmware problem where a translucent bar stays at the bottom of the top screen,
  automatically.
- **PIP close button on the lower screen**: on this firmware a picture-in-picture window on the lower screen does not react to touch, so it
  cannot be closed. This adds a ✕ button at its corner.
- **Rotation mode**: Auto / Landscape / Portrait, changed from a quick settings tile, the panel button or the settings screen. The forced
  modes lock both screens to that orientation.
- **Status row in the recent apps panel**: clock, Wi-Fi and battery (with a bolt while a charger is plugged in) at the top of the panel.
- **Swap screens**: a button in the middle of the panel swaps the top-screen and lower-screen apps.
- **Duo wallpaper**: a live wallpaper that keeps its picture centred in landscape and portrait (see Wallpaper below).

### Tested on
- Model: `Retroid Pocket Duo`
- Firmware: `RPDuo_V1.0.0.157_20261114_082914_user`
- Android 16

Tested on this one device only. Not tested on other devices or firmware.

### Install
1. Open the APK from the release on the device to install it, or from a computer run `adb install <APK file>`.
   - Tested path: tap the APK in the Files app's Downloads folder → "For your security, your phone currently isn't allowed to install
     unknown apps from this source" (Download Manager) → **Settings** → turn on **Allow from this source** → back → "Do you want to install
     this app?" **Install** → "App installed" **Open**. No Play Protect warning appeared. After allowing it once, the install prompt comes
     straight away. (The tested device was in Korean; the English wording of these system screens is approximate.)
2. Open **Home Extension** from the app drawer (or **Open** on the install screen). Tap **Open accessibility settings** → **Home Extension**
   in the list → the **Use Home Extension** switch → scroll down the "Allow Home Extension to have full control of your device?" dialog and
   tap **Allow**. Back in the app, the top of the settings screen reads "Accessibility service: on".
3. If that switch is greyed out: Android can block accessibility for apps installed from a browser or file manager ("restricted settings").
   Open the app info screen (Settings > Apps > Home Extension), tap the menu at the top right, choose **Allow restricted settings**, then
   repeat step 2. (On the tested device and firmware the switch was not blocked even after installing from the Files app, so this step was
   not needed; the blocked case has not been seen.)

Updating: installing a newer APK signed with the same key over the old one (`adb install -r`) was checked to keep the accessibility service
on and the settings intact. An APK signed with a different key cannot be installed over it; uninstall first.

### Settings screen
Open it with the **Home Extension** icon in the app drawer (or the settings entry of this app in accessibility settings). From the top:

1. Accessibility service state (on/off) and an **Open accessibility settings** button. When off, short instructions are shown.
2. Six feature switches. Changes apply immediately without restarting the service.

   | Switch | New install |
   |---|---|
   | Gesture bar and home handle | on |
   | Recent apps panel on the lower screen | on |
   | Rotate both screens together | off |
   | Clear stuck bar automatically | on |
   | PIP close button | off |
   | Open dual-screen apps on the top screen (1.26) | off |

   A device that used an earlier version (with its settings still present) keeps the first five on after the update. "Open dual-screen
   apps on the top screen" stays off after an update too (turn it on yourself).
   The new-install defaults were checked on the device by uninstalling and installing fresh (rotation mode Auto, gesture values at defaults).
3. **Rotation mode** (Auto / Landscape / Portrait). Same state as the quick settings tile and the panel button; follows changes made elsewhere.
4. **Set Duo wallpaper**: opens this app's live wallpaper preview, where you set it as wallpaper.
5. **Update**: installed version, result of the last check, **Check now** / **Update** / **Open releases page** buttons and the
   **Check for new versions automatically** switch (see Updates below).

With "Rotate both screens together" off, this app does not request any screen orientation (both screens behave as the device normally does).
While the rotation mode is Landscape or Portrait, both screens are kept in that orientation regardless of that switch.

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
| Short swipe up and let go | Lower screen home |
| Long swipe up (about 180 dp or more) | Recent apps (lower-screen panel if enabled, otherwise system recents on the top screen), shown before you let go |
| Swipe up and hold briefly (about 0.12 s) | Recent apps |
| Swipe up while the lower screen is at home | Recent apps |
| Short tap | Passed through to the app underneath |

- **While an app uses both screens** (the same app on top and bottom, e.g. emulators and games that use the lower screen as a touch
  screen) the bar works in **two steps** (1.26):
  - the handle hides and the bar shrinks to a thin line (6dp) at the very bottom edge; everything above it goes to the game;
  - swiping up from that line (24dp or more) **only shows the handle** (nothing else happens). Taps and sideways drags that start on the
    line are passed on to the game;
  - while the handle is shown (2.5 seconds, extended while you touch it), swipe again for the usual gestures: a long swipe or
    swipe-and-hold opens the recent apps panel, a short swipe sends **both screens home** (leaving the game). Back in the game the bar is
    a thin line again. Touches within 0.3 seconds after the handle appears are ignored (so repeating the reveal swipe does not leave the
    game by accident);
  - tested with Azahar and SKULL (3DS) and melonDualDS (DS) with a game running, also with a PIP window on the top screen. While the
    emulator only shows its menu (not using the lower screen) the bar is the usual one. Drags that start on the line were checked to be
    passed on only in the log (taps were checked on screen);
  - the values can be changed with `gesture thin|reveal|show <value>` (see the adb section). Not active when the gesture switch is off.
- When the lower-screen app is full screen, only the handle is hidden; the gesture still works.

**Recent apps panel** (lower screen)
- Tap an item to open it on the lower screen. **Swipe down to close** (1.29, starting anywhere on the panel: it follows your finger
  and closes if dragged more than 48dp or flicked down, otherwise it springs back). As before, **swiping up once more from the very bottom
  edge** also closes it (across the whole width, also when starting on the lower half of a bottom button — handy when the panel opened
  while you meant to go home). Swiping up or sideways in the middle of the panel does nothing, and a touch that moves never presses a
  button or an app. Tapping an empty area, BACK or gamepad B also closes it.
  A tap that just misses one of the bottom buttons (within 12dp) presses that button, and a tap just under a button group does not
  close the panel (the empty space between the groups does). The panel also closes when the screen rotates
  (turning the device, or changing the rotation mode from the quick settings tile etc.), except when the panel's own rotation button
  did it (see the buttons below).
- Gamepad: D-pad to move, A to press, B to close.
- Top row: "Recent apps" title in the middle, the clock on the left (follows the device's 12/24-hour setting), Wi-Fi (dimmed with a slash
  when not connected) and battery level (with a bolt while a charger is plugged in) on the right. The Wi-Fi name (SSID) is not shown
  because reading it needs location permission. When a newer version has been found, a green **Update** badge appears next to the clock;
  tapping it closes the panel and opens the update section of the settings screen on the lower screen (touch only; it is not part of the
  gamepad navigation).
- Two icon buttons at the bottom left:
  - **Top screen recents** (a two-screen device with the top screen drawn bold): system recents on the top screen, gamepad input moved to
    the top screen.
  - **Focus to top** (a gamepad with an up arrow): moves gamepad input to the top screen.
  - Neither of these two buttons closes the panel; a label appears next to the pressed button for a moment (1.28).
- At the bottom right:
  - The **rotation mode** icon button: rotating arrows for Auto, a device lying down with a lock for Landscape, a device standing up with a
    lock for Portrait. Each press goes to the next mode. The panel stays open: if the orientation does not change only the icon changes,
    and if the screen rotates the panel reopens right away in the new layout. The gamepad selection stays on the button so it can be
    pressed again.
- **Icon labels**: a small label appears next to an icon button (including the swap button ⇅):
  - while the gamepad selection is on it,
  - when you long-press it (a long press does not activate the button),
  - right after the rotation button is pressed (the new mode),
  - for all of them briefly the first three times the panel opens,
  - for all of them for 4 seconds when you press the **(?) button** in the middle of the bottom row (press it again or touch anywhere
    else to hide them; the panel stays open).
- At the bottom right, above the rotation button: **Volume sync: on/off** (only when
  Duo Vol Sync is installed, see the appendix).
- **Swap screens** (middle): the top-screen app icon, a swap button (⇅) and the lower-screen app icon, stacked like the real screens. The
  swap button moves the top app to the lower screen and the lower app to the top screen, then closes the panel. If one side is at home,
  only the app moves and the screen it left goes home. When both are at home, or one app is using both screens (for example a dual-screen
  game with a window on the lower screen), the button is dimmed and does nothing. The button can be reached with the gamepad too. After a
  swap, gamepad and key input goes to the top screen when two apps were swapped, and to the screen the app moved to when one side was at
  home (checked on the device).

**Quick settings tile "Rotation"**: add it from the quick settings editor (a tile added as "Force portrait" in 1.22 or earlier becomes
"Rotation"). Each press goes Auto → Landscape → Portrait → Auto, and the tile's second line shows the current mode. The state is saved
and survives a service restart.

**Checking state with adb** (on this device app logs hardly show in logcat, so state is read with dumpsys)
```
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService defaults
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService set feat_rotation on
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService heal
adb shell dumpsys activity service org.duo.swipehome/.SwipeHomeService panel show
```
The first prints state (the `features ...` line lists the six switches) and recent log lines; `defaults` prints the new-install defaults;
`set <key> on|off` changes a switch (`feat_gestures`, `feat_recents_panel`, `feat_rotation`, `feat_auto_heal`, `feat_pip_close`,
`feat_dual_top`); `dualapps` lists the remembered dual-screen apps (`dualapps clear` forgets them);
`heal` clears the stuck bar once (for testing); `handlefix` clears the leftover system handle once (for testing, see Known limitations);
`panel show|hide` opens or closes the lower-screen panel; `rotmode auto|landscape|portrait|next` changes
the rotation mode. `gesture hold|slop|long <value>` tunes the recent-apps gesture, `gesture thin|reveal|show <value>` the two-step
swipe in dual-screen apps (line height dp, reveal distance dp, handle time ms), `gesture reset` restores the defaults.
`update check|status|install|clear` are for testing updates (`update check tag <tag>` checks that tag's release,
`update force` treats the checked release as new regardless of its version).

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

### Updates
The app can check GitHub Releases (https://github.com/novasound6945/rp-duo-extension/releases) for a new version and install it from
inside the app.

- **Checking**: tap **Check now** in the settings screen. With **Check for new versions automatically** on (the default) it also checks
  when the settings screen opens (at most every 6 hours) and when the recent apps panel opens (at most once a day). Opening the panel does
  not wait for it; the check runs in the background. If it fails (no internet, GitHub request limit, ...) the reason is shown in the
  settings screen and nothing else happens.
- **When there is a new version**: the settings screen shows "Version X is available", the start of the release notes and an **Update**
  button, and the panel shows an **Update** badge at the top.
- **Update**: downloads the APK (with progress), checks that it is this app (package name, version, signing key) and hands it to the
  Android installer.
  - The first time, Android asks you to allow **Install unknown apps** for this app. Allow it and come back; the update continues.
  - **Android asks for the final confirmation** ("Do you want to update this app?"). This app does not tap it for you.
  - If the installation fails (cancelled, different signing key, older version, ...) the reason is shown in the settings screen. The
    downloaded file is deleted as soon as it has been handed to the installer.
- **Turning it off**: turn off **Check for new versions automatically**. Then this app connects to the internet only when you tap
  **Check now** or **Update**.
- An APK signed with a different key (your own build, for example) cannot be installed over it; uninstall first.
- Tested on the device: checking, the panel badge, the "Install unknown apps" flow, downloading with the size check, an older version
  being refused with the reason shown, and an actual in-app update from a fresh 1.24 install to the 1.25 release (afterwards the
  accessibility service came back on by itself, the settings were kept and the settings screen said "Updated to 1.25.").
- **Android asks for confirmation every time**: even after the app had installed itself once, Android asked again on the second update.
  The conditions for updating without confirmation were not met on this device.

### Permissions
- **Internet** (`INTERNET`): only to ask GitHub for a new version (`api.github.com`) and download the APK. There is no other network
  traffic, and no usage data or device information is sent or collected. GitHub only receives ordinary HTTPS requests (with a User-Agent
  naming the app, "HomeExtension").
- **Request install packages** (`REQUEST_INSTALL_PACKAGES`): only to hand a downloaded new version to the installer. Works only after
  you allow "Install unknown apps".
- **Update without user action** (`UPDATE_PACKAGES_WITHOUT_USER_ACTION`): lets Android skip the confirmation when it updates a version
  this app installed, if Android's conditions are met. On the tested device they were not met, so Android asked every time.
- **Network state** (`ACCESS_NETWORK_STATE`): for the Wi-Fi indicator in the panel's top row (the Wi-Fi name is not read).
- The app info screen may list a **Notifications** permission; it is not in this app's manifest (Android adds it for apps targeting
  older versions). This app does not post notifications.

### Open dual-screen apps on the top screen (1.26, optional, off by default)
An app that uses both screens (the 3DS emulator Azahar, for example) does not use the top screen if its main screen starts on the lower
screen, and choosing it in the top screen's recent apps only brings it forward on the lower screen (checked on the device). With this
switch on in the settings screen:
- an app that this app has seen using both screens (remembered whether or not the switch is on) opens on the **top screen** when chosen in
  the panel, instead of the lower screen;
- if such an app is open only on the lower screen and stays that way for about a second, it is **moved to the top screen** (whatever app
  was on the top screen goes behind it). The same app is not moved again within 30 seconds;
- swapping such an app down to the lower screen is blocked (the button is dimmed); swapping it up from the lower screen still works.
- With the switch off everything works as in 1.25. Tested with Azahar (with a game running). An app never seen using both screens is not
  remembered and is not affected.

### Known limitations
- Tested only on one Retroid Pocket Duo with the firmware above.
- **Lower-screen PIP**: the firmware does not handle touches on PIP windows on the lower screen (no menu appears). Closing with the ✕ button
  sends the app to the background and stops it (it is not killed).
- **Lower screen reverse landscape**: the lower screen does not rotate to 180-degree landscape. The firmware keeps normal landscape even when
  that orientation is requested.
- **Leftover system handle after rotation**: if an app quick-switch starts from the top-screen handle and is cancelled, the launcher keeps
  the orientation from that moment, and after the screen rotates an extra system handle can be drawn where the old orientation's handle
  was (for example along the left edge), on both screens. This is launcher behaviour, not something this app draws. The app cannot see
  this state, so when you change the rotation mode it briefly shows a transparent screen on the top screen and swipes up to home there
  (right away if the top screen shows the home screen, otherwise once it is back on the home screen; never while the recent apps screen is
  open). This takes about 0.6-0.7 s, during which the
  top screen is briefly seen going home over the transparent screen. While an app stays on the top screen the handle may remain, and the
  home button alone does not clear it (checked on the device). This is the only cause of the extra handle this app knows of, and that
  state does not show up in the window list this app can see.
- **Retroid's Force landscape**: while it is on, the lower screen's orientation is fixed, so neither rotation sync nor the rotation mode
  can rotate the lower screen.
- **Clearing the stuck bar** takes about 0.65 s. During that time the top-screen home handle briefly disappears and key input on the top
  screen (gamepad included) goes to this app's temporary window.
- **When automatic clearing runs**: only when you leave a full-screen app and another app or the home screen comes to the front. A bar stuck
  within the same app, or in an app that hides only the navigation bar, is not cleared automatically (leaving to another app or home and
  coming back clears it).
- **Rotation**: with a full-screen app on the top screen (games, full-screen video) the orientation request is released so the app decides.
  Apps that then flip between landscape and portrait (seen with YouTube) are remembered and keep following the device in full screen. When
  system auto-rotate is off, no orientation is requested for the top screen.
- **Recent apps panel**: only apps that came to the front while the service was running are recorded (up to 24). Only as many as fit on the
  screen are shown, and there is no way to close apps from it.
- **Swap screens** reopens each app on the other screen the same way its launcher icon does. The apps checked (Settings, Clock, Chrome) moved
  with their process and screen intact and did not restart. A screen that was opened some other way than the app icon (for example from a
  link in another app) can get an extra copy of the app's first screen on top when moved (seen on the device). Other apps were not checked.
  An app that covers its own screen with a special full-screen window (StarDroid Duo, for example) is recognised on the lower screen too
  (1.30; earlier it showed as "home").
- **Portrait mode plus Retroid's Force landscape**: if Retroid's Force landscape is turned on while the rotation mode is Portrait, the top
  screen can end up portrait and the lower screen landscape. Keep Retroid's Force landscape off and use this app's rotation mode.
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
- That the button is hidden when Duo Vol Sync is disabled (cannot be found) was checked on the device; the different-signing-key case was
  checked in code only.

### Build
No Gradle; only the Android SDK build-tools and a JDK.
```
./build.sh                    # out/duo-swipe-home.apk (includes res-local/ if present)
NO_LOCAL_RES=1 ./build.sh     # out/duo-swipe-home-public.apk (without res-local/)
```
- SDK: `ANDROID_SDK_ROOT` (default `$HOME/Library/Android/sdk`, then `ANDROID_HOME`)
- build-tools: `BUILD_TOOLS` (default: `32.1.0-rc1` if installed, otherwise the highest installed), android.jar: `PLATFORM` (default: `android-32` if installed, otherwise the highest `platforms/android-*`). Releases are built with the pinned versions.
- Signing: `KEYSTORE` (default `./debug.keystore`, created if missing), `KEY_ALIAS` (default `duoswipe`), `KEY_PASS` (default `duoswipe-debug`)
- minSdk 30, targetSdk 32. Built with build-tools 32.1.0-rc1, android-32 and JDK 25.

### Uninstall
```
adb uninstall org.duo.swipehome
```
or remove it from Settings > Apps. If you use the Duo wallpaper, switch to another wallpaper first.

### License
MIT License. You are free to use, modify and redistribute it. See [LICENSE](LICENSE).
