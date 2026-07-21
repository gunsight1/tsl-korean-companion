# TSL Korean Companion — laptop handoff

## What to copy

Copy this whole folder unchanged:

`F:\workspace\tsl-korean-companion`

The two source references are outside this project and are useful for further
visual comparison:

- `F:\3D\TSL电子模块 1.2.7.apk`
- `F:\workspace\tsl-electronic-module-1.2.7-ko\work\wxapkg-safe`

The original WeChat host app is never modified.  The companion app uses the
separate package name `kr.tsl.companion`.

## Open on the laptop

1. Install Android Studio and its bundled JBR.
2. Open `F:\workspace\tsl-korean-companion` as the Gradle project.
3. Build with:

   ```powershell
   $env:JAVA_HOME='D:\Program Files\Android\Android Studio\jbr'
   .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
   ```

4. APK output:

   `app\build\outputs\apk\debug\app-debug.apk`

## Current runtime state

- Emulator previously used: `emulator-5554`.
- Test phone serial on this computer: `R3CW3031KYF` (not connected at the last
  check; USB debugging needs to be enabled again on the new computer).
- The app contains a safe, hidden simulated connection: long-press the `?`
  help icon on the Bluetooth page.  It only changes local UI state; it does not
  open a GATT connection or transmit a BLE/CAN command.
- The debug state persists through a cold app restart so connected-only source
  screens can be reviewed on an emulator.

## Verified work at handoff

- Korean source strings contain no remaining CJK Han characters under
  `app\src`.
- Unit tests and a debug build passed after the persisted debug-connection fix.
- Emulator checks passed for the safe simulated device row, connected status
  panel, connected general settings, and routes to Bluetooth-button, shortcut,
  battery-information, and RGB/mood-light pages.
- Bluetooth-button default state remains empty like the source program. Its
  post-add assignment picker was verified with the Korean action/event
  categories from the supplied PDF; no selection sends a vehicle command.
- The current emulator audit confirmed all 48 source configuration fields:
  36 driving/lighting/advanced controls, 3 basic controls, and 9 AP-assist
  controls. All source menus are reachable from the recreated settings panel.
- The phone-gauge route is verified end to end: the Status-page `계기판` row
  opens the landscape gauge, and its on-screen source `shezhi` glyph opens all
  10 original gauge-menu settings. The Korean gauge-menu title is `휴대폰
  계기판 설정`, matching the source title `手机仪表设置`.
- `app\src\main\assets\gauge-background.jpg` is a byte-identical copy of
  the original mini-program gauge background and is rendered as the landscape
  gauge background.
- The disconnected Status and My pages were rechecked against fresh original
  captures. Status has only the fixed app header and blank body when not
  connected, while My retains the original fixed mint app header above its
  source row sequence.
- The hidden source CAN-debug route now uses the original page title meaning
  (`데이터 디버그 모드`) and source button emphasis: clear is blue, pause is
  orange, and pause keeps its static label while gating only local test logs.
- Settings now also reproduce the source long-press path on `바로가기 명령`:
  it toggles the local `실험실 기능` row after the original advanced rows.
  The source AP 복귀/EAP 보조 mutual exclusion is likewise reproduced in
  local preferences and was emulator-verified as `AP_FSD_MUTEX_UI_OK`.
- Hardware 12/13 source components are no longer omitted. A hidden debug-title
  long press offers local previews for the original Fdq/Qdq module variants;
  choosing one routes the Status and Settings tabs to the corresponding
  reconstructed panel. The exact source control inventories from
  `page_fdq_*` and `page_qdq_*` are present, but all button actions are
  local-only and the special-status source contains no BLE/CAN transport code.
- The Fdq source's additional `batVolAdj` workflow is present as the Korean
  `내장 배터리 전압 보정` input (3400~5000mV), and the Qdq source voltage and
  current setup actions open local confirmation/input flows. These are
  debug-only display paths, never real transport commands.
- The special Fdq/Qdq Status panels intentionally activate the Status tab,
  rather than inheriting the Settings-tab selection from the shared layout.
  Fresh evidence: `avd-fdq-status-tab-active.png`.
- Original disconnected status/settings and original My page were captured in:

  `.superloopy\evidence\frontend\20260719-original-clone`

## Useful original-program evidence

The unpacked mini-program contains the original page code and its embedded
iconfont data.  The iconfont class mappings are in:

`F:\workspace\tsl-electronic-module-1.2.7-ko\work\wxapkg-safe\app-service.js`

It has the original glyph classes such as `shebeimingcheng`, `id`, `macdizhi`,
`banben1`, `gengxin`, `zhongqi`, and `qingchu`.
