# Windows 개발환경

이 문서는 `gunsight1/tsl-korean-companion` 포크의 로컬 개발용 안내다.
`HANDOFF.md`, `NOTEBOOK_HANDOFF.md`, `DESIGN.md`, `PAGE_INVENTORY.md`를
참고하되, 과거 인수인계 문서와 현재 소스의 차이는 아래 내용을 우선 확인한다.

## 빠른 시작

저장소 루트의 PowerShell에서 실행한다.

```powershell
# JDK/SDK 설정 + 단위 테스트 + 디버그 APK 빌드
.\scripts\build.ps1

# 특정 Gradle 작업만 실행
.\scripts\build.ps1 :app:assembleDebug
.\scripts\build.ps1 :app:testDebugUnitTest

# 현재 PowerShell 세션에서 java, adb, gradlew를 직접 사용
. .\scripts\dev-env.ps1
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb devices -l
```

PowerShell 실행 정책이 스크립트를 차단하는 경우, 시스템 설정을 바꾸지 않고
한 번의 빌드에만 적용한다.

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\build.ps1
```

빌드 결과는 `app/build/outputs/apk/debug/app-debug.apk`다.
`artifacts/tsl-korean-companion-debug.apk`는 과거에 저장소에 올린 파일이므로
현재 빌드 결과와 혼동하지 않는다.

## 도구와 로컬 설정

| 구성요소 | 버전/위치 |
| --- | --- |
| 빌드 JDK | 17; 이 PC는 기존 Temurin 17.0.17 사용 |
| Gradle | Wrapper에 고정된 8.10.2 |
| Android Gradle Plugin | 8.8.2 |
| Kotlin | 2.0.21 |
| Android SDK | compile/target API 36, min API 26 |
| Build Tools | 35.0.0 (현재 AGP 기본값) |
| SDK 기본 경로 | `%LOCALAPPDATA%\Android\Sdk` |
| SDK 관리 도구 | Command-line Tools 22.0; 이 PC에서는 기존 JDK 21로 실행 |

`dev-env.ps1`은 기존 `JAVA_HOME`, 사용자 `.gradle/jdks`, `.jdks`,
표준 JDK 설치 폴더에서 JDK 17을 찾는다. 경로를 지정하려면:

```powershell
$env:TSL_JAVA_HOME = 'C:\path\to\jdk-17'
$env:ANDROID_HOME = 'C:\path\to\Android\Sdk'
.\scripts\build.ps1
```

스크립트는 현재 프로세스의 환경변수만 설정하며 시스템 Java/PATH는 바꾸지 않는다.
SDK 경로는 Git에서 제외된 `local.properties`에 생성한다.
JDK, SDK, Gradle 캐시와 빌드 결과물은 커밋하지 않는다.

이 PC의 저장소 경로에 한글이 있어 `gradle.properties`에
`android.overridePathCheck=true`를 설정했다. 이는 AGP의 초기 경로 차단을
해제하는 실험적 옵션이다. 다른 네이티브 빌드 도구에서 경로 문제가 생기면
한글·공백이 없는 로컬 폴더에 체크아웃한다.

Gradle JVM의 강제 `-Dfile.encoding=UTF-8`도 제거했다. JDK 17의 Windows
인수 파일 해석 인코딩(MS949)과 Gradle이 작성하는 테스트 클래스 경로가 달라
테스트 클래스 4개 모두 `ClassNotFoundException`으로 실패했기 때문이다.
Gradle은 시스템 기본 인코딩을 사용하며 Kotlin 소스 파일은 UTF-8을 유지한다.
[관련 Gradle 이슈](https://github.com/gradle/gradle/issues/30391)

새 PC에서는 [공식 Android SDK 도구](https://developer.android.com/studio#command-line-tools-only)를
설치하고 SDK 관리 도구를 실행할 수 있는 JDK를 사용해 다음 구성요소를 설치한다.
설치 중 SDK 라이선스 동의가 필요하다.

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\cmdline-tools\latest\bin\sdkmanager.bat" `
  "platform-tools" "platforms;android-36" "build-tools;35.0.0"
```

Android Studio IDE는 이 PC에 설치하지 않았다. CLI로 개발·테스트·APK 생성이
가능하다. IDE를 사용할 경우 이 저장소 루트를 열고 SDK 경로를 위와 동일하게,
Gradle JDK를 JDK 17로 지정한다.

## 기기에서 실행

2026-09-08 로컬 검증 결과:

- `.\scripts\build.ps1 clean :app:testDebugUnitTest :app:assembleDebug` 성공.
- 테스트 4개 클래스, 총 9개 테스트 통과(실패/오류 0).
- 새로 생성한 APK의 `apksigner verify --verbose` 성공(v2 서명).
- 테스트 보고서: `app/build/reports/tests/testDebugUnitTest/index.html`.
- 현재까지의 검증 범위는 CLI 빌드와 JVM 단위 테스트이며 기기 실행은 미검증.

테스트폰에서 개발자 옵션과 USB 디버깅을 켜고 PC의 RSA 연결을 허용한 후:

```powershell
. .\scripts\dev-env.ps1
adb devices -l
# 위 목록에서 확인한 기기를 명시한다.
adb -s <serial> install -r app\build\outputs\apk\debug\app-debug.apk
adb -s <serial> shell am start -n kr.tsl.companion/.MainActivity
adb -s <serial> logcat -s AndroidRuntime TSLBLE
```

Bluetooth 화면의 `?` 길게 누르기는 로컬 디버그 연결 UI 진입 경로다.
실차와 연결하지 않은 테스트폰/에뮬레이터에서 화면 검증에 사용한다.

현재 PC의 `adb devices -l`에는 연결 기기가 없었다. 에뮬레이터 실행 파일은
설치했지만 `emulator -accel-check`가 하이퍼바이저 드라이버 미설치를 보고했다.
이후 Android 16(API 36) 기본 x86_64 이미지와 `TSL_API_36` AVD를 생성했다.
소프트웨어 CPU 모드는 부팅 정지/에뮬레이터 비정상 종료로 실행 검증에 실패했다.
2026-09-08 관리자 승인 후 Windows Hypervisor Platform 활성화를 완료했다.
설정 결과는 `Enabled`, `restartNeeded: true`이며 Windows 재부팅을 기다리는 상태다.
재부팅 후 가속 모드로 다시 검증해야 한다.

관리자 PowerShell에서 다음 스크립트로 Windows Hypervisor Platform을 켤 수 있다.
이 PC에서는 실행을 완료했다. 스크립트는 자동 재부팅을 하지 않으며 실행 결과를
Git에서 제외된 `.tools/emulator-acceleration.json`에 기록한다.

```powershell
.\scripts\enable-emulator-acceleration.ps1
```

작업을 저장하고 Windows를 재부팅한 뒤 일반 PowerShell에서:

```powershell
.\scripts\start-emulator.ps1
```

실행 스크립트는 가속 상태를 확인하고 에뮬레이터 창을 연 뒤, 부팅 완료 후 최신
로컬 APK를 설치하고 `MainActivity`를 실행한다. 가속 환경에서의 실행은 아직 미검증이다.

## 인수인계 문서와 현재 코드의 차이

- 기존 문서의 GitHub 계정/원격은 원본 저장소 기준이다.
  현재 `origin`은 `https://github.com/gunsight1/tsl-korean-companion.git`이다.
- 원본 APK, `wxapkg-safe`, PDF가 가리키는 이전 PC의 `F:` 자료는 현재
  작업 폴더에 포함되지 않는다. 빌드에는 필요 없지만 원본 동작 대조에는 필요하다.
- 기존 문서의 `res/values/strings.xml`과 `VISUAL_QA.md`는 현재 체크아웃에 없다.
- 현재 코드에는 osmdroid/OSRM 지도, CameraX/ML Kit, BLE 속도 제어 경로가
  추가되어 있다. 현재 구현의 빌드에 별도 Naver API 키나 `.env`는 필요하지 않다.
- 과거 문서의 “모든 동작이 로컬 전용이고 BLE/CAN을 보내지 않는다”는 설명은
  현재 코드 전체에 적용되지 않는다. `BleLink.kt`에는 실제 GATT 쓰기가 있고,
  `BleConnection.kt`의 속도 명령 페이로드는 코드에서 placeholder로 표시되어 있다.
  빌드 성공은 이 명령의 실차 유효성이나 안전성 검증을 의미하지 않는다.
  실차 제어 개발 전에는 기존 인수인계 지침대로 실제 프레임과 원본 동작을 대조한다.
- AGP 8.8.2는 API 35까지 검증된 버전이므로 API 36 빌드에서 호환성 경고가 나온다.
  기존 버전 조합은 유지했다. SDK XML 버전 경고도 있으며, 추후 빌드 도구 업데이트 시
  함께 정리할 수 있다. [공식 AGP 8.8 안내](https://developer.android.com/build/releases/agp-8-8-0-release-notes)
