package kr.tsl.companion

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** Live source-style settings editor. Values are merged into the A0 profile and sent as A3. */
class SettingsDetailActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }
    private val values = OriginalConfig.defaultValues()
    private lateinit var content: LinearLayout
    private var firstResume = true

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_settings_detail)
        content = findViewById(R.id.fieldContainer)
        findViewById<android.view.View>(R.id.statusTab).setOnClickListener { finish() }
        findViewById<android.view.View>(R.id.bleTab).setOnClickListener {
            finish()
            startActivity(Intent(this, MainActivity::class.java))
        }
        findViewById<android.view.View>(R.id.myTab).setOnClickListener {
            finish()
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.MY))
        }
        loadLiveValues()
        render()
        if (BleLink.isReady()) {
            BleLink.requestStatusInfo()
            content.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    loadLiveValues()
                    render()
                }
            }, 800L)
        }
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) {
            firstResume = false
            return
        }
        if (BleLink.isReady() && ::content.isInitialized) {
            BleLink.requestStatusInfo()
            content.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    loadLiveValues()
                    render()
                }
            }, 800L)
        }
    }

    private fun loadLiveValues() {
        val known = OriginalConfig.fields.map { it.id }.toSet()
        prefs.all.forEach { (key, value) ->
            if (key in known && value is Number) values[key] = value.toInt()
        }
    }

    private fun render() {
        content.removeAllViews()
        content.setPadding(0, 0, 0, 0)
        addTopActions()
        addSectionHeader("기본 기능 설정")
        val firstIds = listOf(
            "mianSwitch", "apAutoOpenType", "apAutoOpenTime", "oneClickOpenAP", "APSpeedExit", "fsd",
            "OffAPAutoWiper", "dynamicBrakeLight", "apHighBeam", "blinkHighBeam",
            "pluseHighBeam", "pluseHighBeamAndLowBeam", "pluseFrontFogLight",
            "pluseRearFogLight", "pluseHorn", "longPluseHorn", "hornLinkedHighBeam",
            "highBeamLinkedHorn", "turnLightPriority", "openDoorHazardLight",
            "backHazardLight", "backHazardRearFogLight", "steerAssistanceLighting",
            "frontLeftBuckle", "frontRightBuckle", "rearBuckle", "airAutoArid"
        )
        val fields = OriginalConfig.fieldsFor(OriginalConfig.ALL)
            .filter { !it.extendedOnly || it.id == "airAutoArid" || BleLink.supportsConfigByte(it.byteIndex) }
        val ordered = fields.sortedBy {
            val index = firstIds.indexOf(it.id)
            if (index < 0) firstIds.size + fields.indexOf(it) else index
        }
        ordered.forEach { field ->
            if (field.options.isNotEmpty() && field.id !in setOf("frontLeftBuckle", "frontRightBuckle", "rearBuckle")) addSettingRow(field)
        }
        OriginalConfig.fields
            .filter { it.id in setOf("frontLeftBuckle", "frontRightBuckle", "rearBuckle") }
            .forEach { addSettingRow(it) }
    }
    private fun addTopActions() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                setStroke(dp(2), getColor(R.color.colorPrimary))
                cornerRadius = dp(14).toFloat()
            }
        }
        val rows = listOf(
            listOf("기본값 복원" to Color.rgb(246, 147, 31), "백업/복원" to Color.rgb(177, 103, 216), "비밀번호 변경" to Color.rgb(55, 160, 224)),
            listOf("빠른 지시" to Color.rgb(0, 166, 91), "배터리 정보" to Color.rgb(120, 120, 120), "블루투스 버튼" to Color.rgb(55, 160, 224)),
            listOf("프리컨디셔닝" to Color.rgb(246, 147, 31), "원본 앰비언트 설정" to Color.rgb(177, 103, 216))
        )
        rows.forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { item ->
                val action = when (item.first) {
                    "기본값 복원" -> { { showFactoryReset() } }
                    "백업/복원" -> { { openFeature(OriginalFeatureActivity.BACKUP) } }
                    "비밀번호 변경" -> { { showPasswordPanel() } }
                    "빠른 지시" -> { { startActivity(Intent(this, ShortcutActivity::class.java)) } }
                    "배터리 정보" -> { { openFeature(OriginalFeatureActivity.BATTERY) } }
                    "블루투스 버튼" -> { { openFeature(OriginalFeatureActivity.BLE_BUTTON) } }
                    "프리컨디셔닝" -> { { startActivity(Intent(this, PreconditioningActivity::class.java)) } }
                    else -> { { openFeature(OriginalFeatureActivity.RGB) } }
                }
                line.addView(Button(this).apply {
                    text = item.first
                    textSize = 17f
                    setTextColor(item.second)
                    isAllCaps = false
                    gravity = Gravity.CENTER
                    background = getDrawable(R.drawable.original_picker)
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    setOnClickListener { action() }
                    layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                        setMargins(dp(3), dp(3), dp(3), dp(3))
                    }
                })
            }
            panel.addView(line)
        }
        content.addView(panel, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun addSectionHeader(title: String) {
        content.addView(TextView(this).apply {
            text = title
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setBackgroundColor(getColor(R.color.colorPrimary))
            layoutParams = LinearLayout.LayoutParams(-1, dp(56))
        })
    }

    private fun addSettingRow(field: ConfigField) {
        val selected = values[field.id] ?: field.options.first().value
        val label = if (field.id == "mianSwitch") {
            if (selected == 0) "켜짐" else "꺼짐"
        } else {
            localizedOption(field.options.firstOrNull { it.value == selected }?.label ?: selected.toString())
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(6))
            background = ColorDrawable(Color.WHITE)
        }
        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
        }
        titleBox.addView(TextView(this).apply {
            text = localizedTitleKorean(field.title)
            textSize = 14f
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            setTextColor(Color.rgb(85, 85, 85))
        })
        titleBox.addView(TextView(this).apply {
            text = "?"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = getDrawable(R.drawable.original_help_circle)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { setMargins(dp(5), 0, dp(12), 0) }
            setOnClickListener { showSettingHelp(field) }
        })
        val valueButton = Button(this).apply {
            text = label
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.rgb(70, 70, 70))
            gravity = Gravity.CENTER
            background = getDrawable(R.drawable.original_picker)
            setPadding(dp(3), 0, dp(3), 0)
            layoutParams = LinearLayout.LayoutParams(dp(122), dp(36))
        }
        val advance = {
            val current = values[field.id] ?: field.options.first().value
            val index = field.options.indexOfFirst { it.value == current }.let { if (it < 0) 0 else it }
            values[field.id] = field.options[(index + 1) % field.options.size].value
            sendValues()
            render()
        }
        valueButton.setOnClickListener { advance() }
        row.setOnClickListener { advance() }
        row.addView(titleBox)
        row.addView(valueButton)
        content.addView(row, LinearLayout.LayoutParams(-1, dp(64)).apply {
            setMargins(0, 0, 0, dp(1))
        })
    }

    private fun showFactoryReset() {
        AlertDialog.Builder(this).setTitle("기본값 복원")
            .setMessage("모듈 설정을 공장 기본값으로 복원할까요?")
            .setNegativeButton("취소", null)
            .setPositiveButton("복원") { _, _ ->
                values.clear()
                values.putAll(OriginalConfig.defaultValues())
                prefs.edit().apply { values.forEach { (key, value) -> putInt(key, value) } }.apply()
                if (BleLink.sendFactoryReset()) toast("공장 초기화 명령을 전송했습니다")
                else toast("TSL 모듈 연결을 확인하세요")
                render()
            }.show()
    }

    private fun showSettingHelp(field: ConfigField) {
        val description = when (field.id) {
            "beep" -> "모듈에서 나는 안내음과 경고음의 음량입니다. 0%는 무음이고 100%가 가장 큽니다."
            "led" -> "모듈 본체의 상태 LED를 켜거나 끕니다. 기능 자체는 계속 동작하고 LED 표시만 바뀝니다."
            "BLEPWR" -> "블루투스 신호 세기입니다. 강하게 설정하면 연결 안정성이 좋아질 수 있지만 전력 소모가 늘 수 있습니다."
            "automdr" -> "차량 탑승 후 AP 보조를 자동으로 시작할지 정합니다. 차량 조건과 모듈 지원 범위가 우선합니다."
            "ModeMDR" -> "AP 보조 방식입니다. 휠은 왼쪽 스티어링 휠의 조그휠 입력을 뜻합니다. 조그휠 보조, 핸즈오프 보조, 두 방식 모두 중에서 선택합니다."
            "lr" -> "자동으로 보낼 조그휠 입력 방향입니다. 좌측, 우측, 번갈아, 무작위 중에서 선택합니다. 차량 방향을 조향하는 설정이 아닙니다."
            "time" -> "조그휠 입력을 한 번 수행하는 시간 범위입니다. 차량과 모듈 상태에 따라 실제 동작 시간은 달라질 수 있습니다."
            "rand" -> "조그휠 입력 시간을 무작위로 바꿀지 정합니다. 켜면 매번 같은 시간에 동작하지 않습니다."
            "enable_save" -> "현재 설정을 모듈 재시작 후에도 유지할지 정합니다. 저장 안 함을 선택하면 재부팅 후 이전값과 달라질 수 있습니다."
            "jg" -> "자동 휠 동작에서 단계가 바뀌는 간격입니다. 값이 작을수록 단계가 빠르게 바뀝니다."
            "jj" -> "자동 휠 동작의 단계 변화 순서입니다. 증가 후 감소, 감소 후 증가, 번갈아, 무작위 중에서 선택합니다."
            "dblclickMDR" -> "스티어링 휠 더블 클릭으로 AP 보조 주행을 사용할지 정합니다. 차량 조건이 맞지 않으면 실행되지 않습니다."
            "mianSwitch" -> "TSL 모듈 전체 기능의 작동 여부입니다. 꺼짐이면 모듈이 차량 명령에 개입하지 않습니다."
            "apAutoOpenType" -> "방향지시등으로 차선 변경을 하면서 AP가 해제된 뒤, 차선 복귀와 방향지시등 해제를 감지하면 AP를 다시 요청하는 방식입니다. 끔, 오른쪽 조그휠 더블 클릭, 하단 레버 완전히 내리기, AP 따라가기 중에서 선택합니다."
            "apAutoOpenTime" -> "차선 복귀 조건을 감지한 뒤 AP를 다시 요청하기 전 기다리는 시간입니다. 즉시는 지연 없이 요청합니다."
            "oneClickOpenAP" -> "한 번의 입력으로 AP 보조를 요청할지 정합니다. 차량이 허용하지 않는 조건에서는 시작되지 않습니다."
            "APSpeedExit" -> "차량 속도가 약 140km/h를 넘으면 AP 보조를 자동 해제할지 정합니다. 실제 해제 시점은 차량과 모듈 조건이 우선합니다."
            "fsd" -> "EAP 관련 모듈 보조를 사용할지 정합니다. 순정 FSD 기능을 추가하거나 보장하는 설정은 아닙니다."
            "autoSportMode" -> "가속 페달을 설정 비율 이상 밟으면 스포츠 모드를 자동으로 사용할지 정합니다. 0%는 끄기입니다."
            "KERS" -> "회생제동 세기입니다. 차량 설정은 차의 현재 설정을 따르고, 퍼센트는 모듈이 지정한 세기를 요청합니다."
            "stoppingMode" -> "정차 방식을 정합니다. 차량 설정, 홀드, 크리프, 롤은 주행 특성에 직접 영향을 줍니다."
            "autoParkBrake" -> "정차 시 자동 주차 브레이크를 사용할지 정합니다. 경사로에서는 차량 표시 상태를 확인하세요."
            "frontRightEasyAccess" -> "조수석 승하차 보조 조건입니다. 안전벨트 해제 또는 조수석 문 열림을 조건으로 선택할 수 있습니다."
            "TimeOpenFrontBox" -> "손잡이 입력으로 프렁크를 여는 유지 시간입니다. 꺼짐이면 자동 열기를 사용하지 않습니다."
            "TimeOpenChargeDoor" -> "손잡이 입력으로 충전구를 여는 유지 시간입니다. 차량의 충전 상태와 잠금 조건이 우선합니다."
            "test" -> "실험실 기능 표시용 항목입니다. 검증되지 않은 테스트 패킷은 앱에서 전송하지 않습니다."
            "OffAPAutoWiper" -> "AP 동작 중 자동 와이퍼 기능을 끌지 정합니다. 비나 시야 조건에 영향을 줄 수 있습니다."
            "dynamicBrakeLight" -> "감속 정도에 따라 브레이크등 보조 점등을 사용할지 정합니다. 차량 순정 제동등 조건이 우선합니다."
            "apHighBeam" -> "AP 보조 중 하이빔 입력을 처리하는 방식입니다. 차량·모듈 세대에 따라 지원 범위가 다릅니다."
            "blinkHighBeam" -> "하이빔 입력을 3회 점멸로 바꿀지 정합니다. 다른 운전자가 오해할 수 있는 곳에서는 사용하지 마세요."
            "pluseHighBeam" -> "하이빔 점멸 속도입니다. 꺼짐은 점멸 기능을 사용하지 않습니다."
            "pluseHighBeamAndLowBeam" -> "하이빔 점멸 시 로우빔도 함께 연동할지 정합니다."
            "pluseFrontFogLight" -> "전면 안개등을 지정 입력과 함께 점멸할지 정합니다. 도로 규정과 시야 조건을 지켜 사용하세요."
            "pluseRearFogLight" -> "후면 안개등을 지정 입력과 함께 점멸할지 정합니다. 뒤 차량을 눈부시게 할 수 있습니다."
            "pluseHorn" -> "경적 펄스 동작의 속도입니다. 꺼짐은 펄스 동작을 사용하지 않습니다."
            "longPluseHorn" -> "경적을 길게 누를 때 펄스 경적을 사용할지 정합니다. 주거 지역에서는 주의하세요."
            "hornLinkedHighBeam" -> "하이빔 입력에 경적 동작을 연결할지 정합니다."
            "highBeamLinkedHorn" -> "경적 입력에 하이빔 동작을 연결할지 정합니다."
            "turnLightPriority" -> "여러 조명 명령이 동시에 들어왔을 때 방향지시등을 우선 처리하는 방식입니다."
            "openDoorHazardLight" -> "문을 열 때 비상등을 사용할지 정합니다."
            "backHazardLight" -> "후진 시 비상등을 사용할지 정합니다. 후진등과 별개로 비상등이 점멸합니다."
            "backHazardRearFogLight" -> "후진 시 후면 안개등을 함께 사용할지 정합니다. 후방 차량을 눈부시게 할 수 있어 안개 등 시야가 나쁠 때만 사용하세요."
            "steerAssistanceLighting" -> "방향 전환 시 코너링 보조 조명을 사용할지 정합니다. 매트릭스 헤드라이트가 없는 차량에서는 헤드라이트가 깜빡거릴 수 있습니다. 차량 장착 상태에 따라 효과가 다릅니다."
            "gentryHorn" -> "저속에서 사용할 부드러운 경적의 조건입니다. 꺼짐 또는 10·20·30km/h 이하 중에서 선택합니다."
            "gentryHornCount" -> "저속 부드러운 경적의 반복 횟수입니다. 주변 사람이나 차량이 있는 곳에서는 낮게 설정하세요."
            "frontLeftBuckle" -> "운전석 안전벨트 알림을 켜거나 끕니다. 끄면 안전벨트 경고가 표시되지 않을 수 있으므로 안전과 법규를 우선하세요."
            "frontRightBuckle" -> "조수석 안전벨트 알림을 켜거나 끕니다. 끄면 조수석 승객 경고가 표시되지 않을 수 있습니다."
            "rearBuckle" -> "뒷좌석 안전벨트 알림을 켜거나 끕니다. 끄면 뒷좌석 경고가 표시되지 않을 수 있습니다."
            "airAutoArid" -> "에어컨 사용 후 증발기와 덕트를 말리는 애프터블로우 시간입니다. 꺼짐, 1분, 5분, 10분 중에서 선택합니다. 모듈과 차량이 지원해야 실제로 실행됩니다."
            else -> "현재 값을 누르면 다음 선택값으로 바뀝니다. 변경 내용은 라이브 A0 프로필을 기준으로 A3 설정 패킷에 반영됩니다. 연결 전에는 대기열에 저장되고 연결 후 실제 프로필을 읽은 다음 전송됩니다."
        }
        AlertDialog.Builder(this)
            .setTitle(localizedTitleKorean(field.title))
            .setMessage(description)
            .setPositiveButton("확인", null)
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun addModuleInfo() {
        val name = prefs.getString("ble_device_name", null)
            ?.takeIf { it.isNotBlank() } ?: "TSL 모듈"
        val id = prefs.getString("module_id", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("debug_id", null)?.takeIf { it.isNotBlank() } ?: "-"
        val vin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("vin", null)?.takeIf { it.isNotBlank() } ?: "-"
        val vehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), vin, "TSL")
        val mac = prefs.getString("module_mac", null)?.takeIf { it.isNotBlank() }
            ?: prefs.getString("ble_device_mac", null)?.takeIf { it.isNotBlank() } ?: "-"
        content.addView(android.widget.TextView(this).apply {
            text = "연결된 모듈\n이름: $name\n차량: $vehicle\n모듈 ID: $id\nVIN: $vin\nMAC: $mac"
            textSize = 14f
            setPadding(24, 18, 24, 18)
        })
    }

    private fun localizedTitle(title: String): String = when (title) {
        "Beep volume" -> "경고음 볼륨"
        "Bluetooth signal strength" -> "블루투스 신호 세기"
        "AP assist mode" -> "AP 보조 주행 모드"
        "Automatic wheel action" -> "자동 조그휠 입력"
        "Wheel action duration" -> "조그휠 입력 시간"
        "Random wheel timing" -> "조그휠 시간 무작위"
        "Save state" -> "상태 저장"
        "Increment interval" -> "증가 간격"
        "Increment mode" -> "증가 방식"
        "AP recovery" -> "AP 복구 방식"
        "AP recovery delay" -> "AP 복귀 대기 시간"
        "Automatic sport mode" -> "자동 스포츠 모드"
        "Regenerative braking" -> "회생제동"
        "Stopping mode" -> "정차 모드"
        "Passenger easy entry" -> "조수석 승하차"
        "Handle frunk action" -> "손잡이 앞트렁크 동작"
        "Handle charge door action" -> "손잡이 충전구 동작"
        "Dynamic brake light" -> "다이내믹 브레이크등"
        "Manual high beam" -> "수동 하이빔"
        "High beam flash speed" -> "하이빔 점멸 속도"
        "Horn pulse speed" -> "경적 점멸 속도"
        "Turn signal priority" -> "방향지시등 우선순위"
        "Low-speed gentle horn" -> "저속 부드러운 경적"
        "Gentle horn count" -> "부드러운 경적 횟수"
        "Automatic air drying" -> "자동 에어컨 건조"
        else -> title
    }

    private fun localizedTitleKorean(title: String): String = when (title) {
        "Beep volume" -> "경고음 볼륨"
        "Bluetooth signal strength" -> "블루투스 신호 세기"
        "LED switch" -> "LED 스위치"
        "AP auto assist" -> "AP 자동 보조"
        "AP assist mode" -> "AP 보조 주행 모드"
        "Automatic wheel action" -> "자동 조그휠 입력"
        "Wheel action duration" -> "조그휠 입력 시간"
        "Random wheel timing" -> "조그휠 시간 무작위"
        "Save state" -> "상태 저장"
        "Increment interval" -> "증가 간격"
        "Increment mode" -> "증가 방식"
        "Double-click assist switch" -> "보조 주행 더블 클릭 스위치"
        "Main module switch" -> "메인 모듈 스위치"
        "AP recovery" -> "AP 복구 방식"
        "AP recovery delay" -> "AP 복귀 대기 시간"
        "One-click AP" -> "원클릭 AP"
        "Exit AP on overspeed" -> "AP 140km/h 초과 시 해제"
        "EAP assist" -> "EAP 보조 주행"
        "Automatic sport mode" -> "자동 스포츠 모드"
        "Regenerative braking" -> "회생제동"
        "Stopping mode" -> "정차 모드"
        "Passenger easy entry" -> "조수석 승하차 보조"
        "Handle frunk action" -> "손잡이 프렁크 동작"
        "Handle charge door action" -> "손잡이 충전구 동작"
        "Experimental features" -> "실험 기능"
        "Disable automatic wiper" -> "자동 와이퍼 끄기"
        "Dynamic brake light" -> "다이내믹 브레이크등"
        "Manual high beam" -> "수동 하이빔"
        "High beam flash speed" -> "하이빔 점멸 속도"
        "Three-flash high beam" -> "하이빔 3회 점멸"
        "Link low beam flash" -> "하향등 연동 점멸"
        "Front fog flash" -> "전면 안개등 점멸"
        "Rear fog flash" -> "후면 안개등 점멸"
        "Horn pulse speed" -> "경적 펄스 속도"
        "Long press pulse horn" -> "경적 길게 눌러 펄스"
        "Link horn to high beam" -> "경적과 하이빔 연동"
        "Link high beam to horn" -> "하이빔과 경적 연동"
        "Turn signal priority" -> "방향지시등 우선순위"
        "Hazard on door open" -> "문 열림 시 비상등"
        "Hazard on reverse" -> "후진 시 비상등"
        "Rear fog on reverse" -> "후진 시 후면 안개등"
        "Cornering assist light" -> "코너링 보조등"
        "Low-speed gentle horn" -> "저속 부드러운 경적"
        "Gentle horn count" -> "부드러운 경적 횟수"
        "Driver belt alert" -> "운전석 안전벨트 알림 끄기"
        "Passenger belt alert" -> "조수석 안전벨트 알림 끄기"
        "Rear belt alert" -> "뒷좌석 안전벨트 알림 끄기"
        "Automatic air drying" -> "자동 에어컨 건조"
        else -> localizedTitle(title)
    }

    private fun localizedOption(label: String): String = when (label) {
        "Off" -> "꺼짐"
        "On" -> "켜짐"
        "Strong" -> "강함"
        "Medium" -> "중간"
        "Weak" -> "약함"
        "Wheel assist" -> "휠 보조"
        "Hands-off assist" -> "핸즈오프 보조"
        "Wheel and hands-off" -> "휠·핸즈오프 보조"
        "Left" -> "왼쪽"
        "Right" -> "오른쪽"
        "Alternate" -> "번갈아"
        "Random" -> "무작위"
        "Do not save" -> "저장 안 함"
        "Save" -> "저장"
        "Increase then decrease" -> "증가 후 감소"
        "Decrease then increase" -> "감소 후 증가"
        "Vehicle setting" -> "차량 설정"
        "Hold" -> "홀드"
        "Creep" -> "크립"
        "Roll" -> "롤"
        "Legacy AP" -> "레거시 AP"
        "Free high beam" -> "자유 하이빔"
        "Immediate" -> "즉시"
        "Fast" -> "빠름"
        "Slow" -> "느림"
        "Light brake" -> "약한 제동"
        "Hard brake" -> "강한 제동"
        "Right wheel double-click" -> "오른쪽 휠 더블 클릭"
        "Lower stalk fully" -> "하단 레버 완전히 내리기"
        "Follow AP" -> "AP 따라가기"
        "Below 10" -> "10 이하"
        "Below 20" -> "20 이하"
        "Below 30" -> "30 이하"
        "Mode 1" -> "모드 1"
        "Mode 2" -> "모드 2"
        else -> label
    }

    private fun sendValues() {
        prefs.edit().apply { values.forEach { (key, value) -> putInt(key, value) } }.apply()
        val accepted = BleLink.sendConfig(values)
        when {
            !accepted -> Toast.makeText(this, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
            !BleLink.isReady() -> Toast.makeText(this, "TSL 모듈 연결 후 설정을 적용합니다", Toast.LENGTH_SHORT).show()
            !BleLink.hasLiveConfig() -> Toast.makeText(this, "A0 프로필을 읽은 뒤 설정을 적용합니다", Toast.LENGTH_SHORT).show()
            else -> Toast.makeText(this, "A3 설정을 전송했습니다", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openFeature(page: String) {
        startActivity(Intent(this, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, page))
    }

    private fun showPasswordPanel() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        val old = input("기존 비밀번호", box)
        val next = input("새 비밀번호", box)
        val confirm = input("새 비밀번호 확인", box)
        AlertDialog.Builder(this).setTitle("블루투스 비밀번호")
            .setView(box).setNegativeButton("취소", null).setPositiveButton("전송") { _, _ ->
            val a = old.text.toString(); val b = next.text.toString()
            when {
                a.length != 4 || b.length != 4 -> toast("비밀번호는 숫자 4자리여야 합니다")
                a == b -> toast("새 비밀번호는 기존 비밀번호와 달라야 합니다")
                b != confirm.text.toString() -> toast("새 비밀번호가 일치하지 않습니다")
                    BleLink.sendPasswordChange(a, b) -> {
                        prefs.edit().putString("ble_password", b).apply()
                    toast("A9 비밀번호 명령을 전송했습니다")
                }
                    else -> toast("먼저 라이브 A0 프로필을 읽어야 합니다")
                }
            }.show()
    }

    private fun input(hint: String, parent: LinearLayout) = EditText(this).apply {
        this.hint = hint; inputType = 2 or 16; setSingleLine(); parent.addView(this)
    }

    private fun showServiceWarning() {
        AlertDialog.Builder(this).setTitle("테슬라 서비스 모드")
            .setMessage("차량을 P에 두고 실행하세요. 이 명령은 차량 서비스 상태를 변경합니다.")
            .setNegativeButton("취소", null).setPositiveButton("A7 FF 전송") { _, _ ->
                if (BleLink.sendVehicleAction(0xFF)) toast("서비스 모드 명령을 전송했습니다") else toast("TSL 모듈 연결을 확인하세요")
            }.show()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        const val EXTRA_SECTION = "section"
        const val ALL_CONFIG = "all"
        private const val PREFS = "original_a3_profile"
    }
}
