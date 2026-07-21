# TSL 한국어 동반 앱 디자인

## 1. 분위기
- 차량 모듈 상태를 빠르게 확인하는 조밀한 계기판형 유틸리티.
- 장식보다 상태, 신호, 오류 원인을 먼저 보여 준다.

## 2. 색상
- `colorPrimary`: `#78C3AF`
- `colorPrimaryDark`: `#286B5A`
- `colorPanel`: `#F6F6F6`
- `colorText`: `#1C2421`
- `colorMuted`: `#66736D`
- `colorDanger`: `#B64040`
- `colorWhite`: `#FFFFFF`
- `colorStatusGradientEnd`: `#EFEFEF` (원본 상태 탭 배경 하단)
- `colorSignalOrange`: `#F6931F` (원본의 미연결 값과 경고)
- `colorSourceGreen`: `#5CBE8E` (원본의 정상 상태)
- `colorPanelText`: `#555555` (원본 상태 패널 본문)
- `colorSourceBorder`: `#78C3AF` (원본 상태/설정 카드 테두리)

## 3. 타이포그래피
- 기본 글꼴은 Android 시스템 한글 산세리프를 사용한다.
- 제목은 20sp, 상태 제목은 16sp, 설명은 14sp, 로그는 12sp를 기준으로 한다.

## 4. 간격
- 기본 단위는 4dp다.
- 화면 좌우는 20dp, 카드 내부는 16dp, 상태 행 간격은 12dp를 사용한다. 그 밖의 간격도 4dp의 배수로만 쓴다.

## 5. 구성 요소
- 상단에는 앱 이름과 현재 Bluetooth 상태를 둔다.
- 검색 결과는 이름, 신호 세기, 식별자를 한 행에 표시한다.
- 연결 후에는 서비스/특성 발견 상태와 마지막 수신 프레임만 표시한다.
- 가상 설정 화면은 원본에서 확인된 공통 항목과 CAN 상태를 카드로 묶고, 실제 송신 여부를 항상 문구로 구분한다.
- 차량 또는 모듈에 명령을 보내는 제어 버튼은 실기기 검증 전까지 제공하지 않는다.
- 상태 탭은 원본 WXML의 순서대로 출력 전압/전류, 상태 문구, 출력 범위, BMS 요구 데이터, BMS 배터리 상태, 방전 건 상태, 차량 설정을 표시한다.
- 상태 카드의 모서리는 원본의 8dp이며, 민트 테두리와 약한 그림자만 사용한다. 값 블록은 4dp, 6dp, 8dp 토큰을 따른다.

## 6. 동작
- 검색 상태는 텍스트와 작은 진행 표시만 사용한다.
- 카드 이동, 과도한 애니메이션, 글로우, 그라디언트는 사용하지 않는다.

## 7. 접근성
- 상태는 색상만으로 구분하지 않고 문구도 함께 제공한다.
- 모든 버튼에는 명확한 한국어 레이블을 제공한다.

## Source-exact supporting colors
- `colorSourceMutedPanel`: `#F0F0F0`
- `colorSourceDivider`: `#DDDDDD`
- `colorSourceLightSurface`: `#FAFAFA`
- `colorSourceToolbarSurface`: `#F1F1F1`
- `colorSourceInactive`: `#8A8A8A`
- `colorSourceSecondary`: `#777777`
- `colorSourceHint`: `#888888`
- `colorSourceHelp`: `#969696`
- `colorSourceStopSurface`: `#E5E5E5`
- `colorSourceGauge`: `#0A0A0A`
- `colorGaugeTurn`: `#0DCD0D` (source gauge turn-arrow foreground)
- `colorGaugeTurnGradient`: `#00FF00` (source gauge turn-background endpoint)
- `colorGaugeBrake`: `#FF0000` (source brake-light gradient endpoint)
- `colorGaugeHandsOnDark`: `#2323FF` (source dark hands-on gradient endpoint)
- `colorGaugeHandsOnLight`: `#0A0AFF` (source light hands-on gradient endpoint)
- `colorGaugeAutopilotBlue`: `#4176FA` (source AP / rainbow-road blue)
- `colorGaugeRainbowRed`: `#FF5028` (source rainbow-road red)
- `colorGaugeRainbowYellow`: `#FFFF00` (source rainbow-road yellow)
- `colorGaugeRainbowGreen`: `#64FA32` (source rainbow-road green)
- `colorGaugeRainbowMagenta`: `#FF00FF` (source rainbow-road magenta)
- `colorGaugeType2Panel`: `#1E1E1E` (source Type2 telemetry chassis)
- `colorGaugeType2Border`: `#78BE5E` (source Type2 normal circular-gauge border)
- `colorGaugeSport`: `#F6931F` (source Type2 sport-mode circular-gauge border and battery-heat state)
- `colorGaugeTelemetryDivider`: `#353535` (source Type2 telemetry divider)
- `colorGaugeTelemetryText`: `#FDFDFD` (source Type2 telemetry value text)
- `colorGaugeType2LowerText`: `#DDDDDD` (source Type2 `LeftBottom` and `RightBottom` text)
- `colorGaugeInactive`: `#999999` (source inactive vehicle-state glyph)
- `colorGaugeDoorOpen`: `#FF2222` (source open-door / overspeed alert)
- `colorGaugeLamp`: `#22FF60` (source active exterior-lamp glyph)
- `colorGaugeHighBeam`: `#1B66FF` (source active high-beam glyph)
- `colorGaugeType2Idle`: `#333333` (source inactive Type2 status-disc background)
- `colorGaugeType2Icon`: `#FEFEFE` (source Type2 status-disc icon foreground)
- `colorGaugeSpeedLimitBorder`: `#EA4B3C` (source Type2 speed-limit disc border)
- `colorGaugeSpeedLimitText`: `#505050` (source Type2 speed-limit disc text)
- `colorSourcePurpleAction`: `#C36FE4`
- `colorSourceBlueAction`: `#33A6E9`
- `colorSourceScanGreen`: `#49A54D`
- `colorSourceRgbDefault`: `#EEEEEE`
- `colorSourceBleHostSurface`: `#F3F4F6`
- `colorSourceBluetoothBlue`: `#018FE0` (source BLE row Bluetooth glyph)
- `colorSourceSignalGreen`: `#30CC30` (source active RSSI bar)
- `colorSourceSignalIdle`: `#4D000000` (source inactive RSSI bar)

## Source-exact geometry exceptions

- `sizeStatusSourceGroupRow`: `56dp` (source index `gp` row uses `height:3.5em` at the cloned runtime scale)
- `sizeSpecialModuleHero`: `138dp` (source FDQ/QDQ hero `height:8.6em` at the cloned runtime scale)
- `sizeSpecialModuleHeroRing`: `122dp` (source FDQ/QDQ `type2_BG2`: 7em content plus 5px circular border)
- `spaceSpecialModuleHeroRingTop`: `8dp` (source `type2_BG2` `margin-top:.5em`)
- `sizeSourceBleDeviceRow`: `48dp` (source `conn` row `height:3em`)
- `sizeSourceBleSignalWidth`: `60dp` (source RSSI strip width)
- `sizeSourceBleSignalHeight`: `40dp` (source RSSI strip height)
- `sizeSourceBleSignalVisualWidth`: `32dp` (source RSSI strip after its `scale(.53)` transform)
- `sizeSourceBleSignalVisualHeight`: `21dp` (source RSSI strip after its `scale(.53)` transform)
- `sizeSourceBleSignalBar`: `3dp` (source RSSI bar width after scaling)
- `sizeSourceBleHostRow`: `51dp` (source `bleHost` paired-device `conn` row, `height:3.2em`)
- `sizeSourceBleHostEmptyRow`: `48dp` (source `bleHost` empty list, `height:3em`)
- `sizeSourceBleMainHeader`: `54dp` (source main BLE header `height:3.4em`)
- `sizeSourceBleMainEmptyRow`: `48dp` (source main BLE empty list `height:3em`)
- `spaceSourceBleHostPanelSide`: `22dp` (source paired/nearby panel `width:88%`)
- `spaceSourceBleHostPanelTop`: `7dp` (source paired/nearby panel `margin-top:.4em`)
- `spaceSourceRgbPanelSide`: `8dp` (source RGB `topcss` horizontal `.5em` margin)
- `spaceSourceRgbPanelTop`: `11dp` (source RGB card `margin-top:.7em`)
- `sizeSourceRgbEmptyRow`: `48dp` (source RGB `listempty` `height:3em`)
- `spaceSourceBleButtonToolbarSide`: `8dp` (source BLE-button toolbar `width:96%`)
- `spaceSourceBleButtonPanelSide`: `8dp` (source BLE-button card `topcss` horizontal `.5em` margin)
- `spaceSourceBleButtonPanelTop`: `11dp` (source BLE-button card `margin-top:.7em`)
- `spaceSourceShortcutToolbarSide`: `8dp` (source quick-command toolbar `width:96%`)
- `spaceSourceShortcutPanelSide`: `8dp` (source quick-command card `topcss` horizontal `.5em` margin)
- `spaceSourceShortcutPanelTop`: `14dp` (source quick-command card `margin-top:.9em`)
- `spaceSourceBackupPanelMargin`: `8dp` (source backup cards `topcss{margin:.5em}`)
- `spaceSourceSettingsActionPanelMargin`: `8dp` (source Settings action/factory `topcss{margin:.5em}`)
- `spaceSourceTabBarSideInset`: `0dp` (original WeChat tab bar divides the full width into four equal cells)
- `sizeSourceTabIcon`: `30dp` (original tab glyph visual box)
- `textSourceTab`: `14sp` (original tab caption size)

- `spaceDisconnectedSettingsTop`: `11dp` (measured source gap between settings content and its disconnected card)
- `sizeDisconnectedSettingsRow`: `52dp` (measured source card height)
- `radiusStatusSourcePanel`: `6dp` (normal index WXML outer card uses `border-radius:6px`)
- `spaceStatusSourceBorder`: `1dp` (normal index WXML outer card's visible 1px mint border)
- `spaceStatusSourceTopCssMargin`: `8dp` (normal index WXML `.topcss` uses `margin:.5em`)
- `colorSourceMySurface`: `#FFFFFF` (source `pages/my/my.wxss` `.tp` surface)
- `colorSourceMyBackground`: `#F1F1F1` (source `pages/my/my.wxss` body surface)
- `colorSourceMyDivider`: `#DDDDDD` (source `.pl` divider)
- `spaceSourceMyPanelMargin`: `9dp` (source `.tp` `margin:.5em auto` at 18px)
- `spaceSourceMyRowSideInset`: `16dp` (source `.gp` / `.pl` `padding|margin:0 .9em`)
- `sizeSourceMyRow`: `50dp` (source `.gp` `height:2.8em` at 18px)
- `sizeSourceBatteryPanelWidth`: `84%` (source `batteryInfo` scroll panel width)
- `radiusSourceBatteryPanel`: `15dp` (source `batteryInfo` scroll panel radius)
- `spaceSourceBatteryTabsTop`: `16dp` (source battery tab strip `margin-top:1em`)
- `sizeSourceBatteryTabIndicator`: `3dp` (source battery tab marker `height:.2em`)
- `spaceSourceBatteryPanelTop`: `8dp` (source battery panel `margin-top:.5em`)
- `sizeGaugeType2`: `240dp` (source Type2 `15em` circular gauge at the cloned runtime scale)
- `radiusGaugeType2`: `120dp` (source Type2 circular gauge radius)
- `sizeGaugeType2ChassisWidth`: `660dp` (source 85% Type2 telemetry chassis at the clone landscape scale)
- `sizeGaugeType2ChassisHeight`: `216dp` (source 13.5em Type2 telemetry chassis at the clone runtime scale)
- `radiusGaugeType2Chassis`: `26dp` (source Type2 telemetry chassis radius)
- `sizeGaugeType2RangeWidth`: `120dp` (source Type2 inner output bar, 50% of the circle)
- `spaceGaugeType2RangeBottom`: `19dp` (source Type2 output bar `1.2em` bottom inset)
- `spaceGaugeType2ValueTop`: `24dp` (source Type2 telemetry value baseline at `top:1.5em`)
- `spaceGaugeType2CaptionTop`: `45dp` (source Type2 telemetry captions at `top:2.8em`)
- `sizeGaugeType2TelemetryColumn`: `72dp` (source Type2 second value/caption `left:4.5em`)
- `sizeGaugeType2TelemetryValueHeight`: `30dp` (source Type2 telemetry value line box)
- `sizeGaugeType2TelemetryCaptionHeight`: `18dp` (source Type2 telemetry caption line box)
- `sizeGaugeType2StatusDisc`: `50dp` (source Type2 `battHeat` and `autoPilot` status discs)
- `sizeGaugeType2SpeedLimitDisc`: `45dp` (source Type2 `fusedSpeedLimit0` disc)
- `spaceGaugeType2StatusTop`: `6dp` (source Type2 status-disc `top:0.5em` and `margin-top:-0.15em`)
- `spaceGaugeType2BatteryDiscStart`: `31dp` (source Type2 battery-disc center offset `margin-left:-4em`)
- `spaceGaugeType2AutopilotDiscStart`: `95dp` (source Type2 autopilot-disc center position)
- `spaceGaugeType2SpeedLimitDiscStart`: `204dp` (source Type2 speed-limit disc `margin-left:6.7em` and center transform)
- `spaceGaugeType2LowerSideInset`: `56dp` (source Type2 lower values `left/right:3.5em`)
- `spaceGaugeType2LowerBottom`: `11dp` (source Type2 lower values `bottom:0.7em`)
- `spaceGaugeType0DoorInset`: `22dp` (source Type0 door glyph `1.4em` edge inset)
- `spaceGaugeType0DoorVertical`: `48dp` (source Type0 door glyph `3em` vertical inset)
- `spaceGaugeType0ControlInset`: `57dp` (source stationary-control `3.55em` horizontal inset)
- `spaceGaugeType0ControlBottom`: `29dp` (source stationary-control `1.8em` bottom inset)
- `spaceGaugeType0GearBottom`: `24dp` (source Type0 bottom gear band, adjusted only for the native gesture-safe inset)
- `spaceGaugeType0AcceleratorBottom`: `70dp` (source Type0 accelerator readout `4.4em` above the bottom edge)
