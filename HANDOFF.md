# TSL Korean Companion 작업 인수인계

이 문서는 다른 컴퓨터에서 이 프로젝트를 그대로 이어서 작업하기 위한 현재 상태 기록이다.

## 저장소

- GitHub: <https://github.com/kyn4910-wq/tsl-korean-companion>
- 계정: `kyn4910-wq`
- 저장소 공개 설정: 비공개
- 기본 브랜치: `main`
- 현재 기준 커밋: `6aaeb0c` (`Link handoff guide from README`)
- 로컬 원격: `https://github.com/kyn4910-wq/tsl-korean-companion.git`

## 다른 컴퓨터에서 시작

```powershell
git clone https://github.com/kyn4910-wq/tsl-korean-companion.git
Set-Location .\tsl-korean-companion
```

Android Studio에서 이 폴더를 열고 JDK 17과 Android SDK 36을 사용한다.

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
```

빌드 APK:

`app\build\outputs\apk\debug\app-debug.apk`

## 현재 구현 범위

- 원본 WeChat 미니프로그램의 상태, Bluetooth, 설정, 내 정보 화면을 한국어 네이티브 Android 화면으로 재현했다.
- 설정 화면의 원본 메뉴와 48개 설정 필드를 포함한다.
- Bluetooth 검색은 Samsung Android에서 광고가 누락되는 문제를 피하기 위해 넓게 스캔한 뒤 TSL/FFKJ 이름 또는 FFF0 서비스로 후필터링한다.
- Android 12+ Nearby devices와 위치 권한을 런타임에 요청한다.
- FFF0 서비스와 FFF1 특성 기반 GATT 연결 경로가 구현돼 있다.
- 연결 전에도 UI가 비어 있지 않도록 안전한 로컬 디버그 연결을 제공한다. Bluetooth 화면의 `?` 도움말 아이콘을 길게 누르면 된다.
- 디버그 연결은 로컬 UI 미리보기만 바꾸며 실제 BLE/CAN 프레임을 보내지 않는다.
- 원본의 버튼 이벤트/동작 선택 항목은 제공하지만, 실차량 명령 송신은 하지 않는다.
- 계기판, 배터리 정보, Bluetooth 버튼, 빠른 명령, RGB/앰비언트, 백업/복원, CAN 디버그 경로가 포함돼 있다.

## 실기기 테스트

기존 테스트폰은 Samsung S23이며 이전 ADB serial은 `R3CW3031KYF`였다. 다른 컴퓨터에서는 USB 디버깅을 켜고 다음으로 확인한다.

```powershell
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb logcat -c
adb logcat | Select-String 'TSL|Ble|Bluetooth|kr.tsl.companion'
```

실제 TSL6 광고가 보이지 않는 환경에서는 Bluetooth 화면이 검색 중으로 유지될 수 있다. 이 경우 `?` 길게 누르기로 로컬 연결 UI를 먼저 검증한다.

## 중요한 소스 파일

- `app\src\main\java\kr\tsl\companion\MainActivity.kt`: 화면, 네비게이션, BLE 검색/GATT, 디버그 상태
- `app\src\main\AndroidManifest.xml`: Bluetooth 및 위치 권한
- `app\src\main\res\values\strings.xml`: 한국어 문자열
- `app\src\main\assets\gauge-background.jpg`: 원본 계기판 배경
- `DESIGN.md`: 원본 화면의 색상/간격/타이포그래피 기준
- `PAGE_INVENTORY.md`: 원본 페이지와 복제 화면 진입 경로

## 원본 자료 위치

- 원본 APK: `F:\3D\TSL电子模块 1.2.7.apk`
- 번역/분석 작업 폴더: `F:\workspace\tsl-electronic-module-1.2.7-ko`
- 원본 미니프로그램 분석 결과: `F:\workspace\tsl-electronic-module-1.2.7-ko\work\wxapkg-safe`
- 원본 PDF 번역 자료: `TSL 버튼_이벤트 할당 번역 자료.pdf` (원래 제공된 작업 폴더에 보관)

## 다음 작업 시 주의

1. `local.properties`, SDK 경로, `build/` 결과물은 컴퓨터마다 다르므로 커밋하지 않는다.
2. 원본 앱은 수정하지 않고 별도 패키지 `kr.tsl.companion`만 사용한다.
3. BLE/CAN 실차량 송신을 추가하기 전에는 반드시 실제 TSL6에서 프레임을 캡처하고 원본 동작과 대조한다.
4. 변경 후에는 `testDebugUnitTest assembleDebug`를 실행하고 S23 또는 에뮬레이터에서 화면을 확인한다.
