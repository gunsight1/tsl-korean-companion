package kr.tsl.companion

import android.graphics.Color
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
import java.util.Locale

/** Source-matching feature pages backed by the live module profile. */
class OriginalFeatureActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("original_a3_profile", MODE_PRIVATE) }
    private var page = ""
    private var batteryRefreshUsed = false
    private var bleButtonRefreshUsed = false
    private var hostRefreshUsed = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_original_feature)
        findViewById<TextView>(R.id.backButton).setOnClickListener { finish() }
        render(intent.getStringExtra(EXTRA_PAGE) ?: BATTERY)
    }

    override fun onResume() {
        super.onResume()
        if (page == BATTERY || page == BLE_BUTTON) render(page)
    }

    private fun render(page: String) {
        this.page = page
        if (page != BATTERY) batteryRefreshUsed = false
        if (page != BLE_BUTTON) bleButtonRefreshUsed = false
        if (page != BLE_HOST) hostRefreshUsed = false
        val title = findViewById<TextView>(R.id.titleText)
        val content = findViewById<LinearLayout>(R.id.content)
        content.removeAllViews()
        title.text = when (page) {
            BLE_BUTTON -> "블루투스 버튼 설정"
            BLE_HOST -> "블루투스 호스트"
            BATTERY -> "배터리 정보"
            BACKUP -> "백업/복원"
            RGB -> "순정 앰비언트 라이트 설정"
            GAUGE -> "계기판 설정"
            DEBUG -> "디버그"
            SERVICE -> "서비스 설정"
            else -> "TSL 전자 모듈"
        }
        when (page) {
            BLE_BUTTON -> bleButtonPage(content)
            BLE_HOST -> hostPage(content)
            BATTERY -> batteryPage(content)
            BACKUP -> backupPage(content)
            RGB -> rgbPage(content)
            GAUGE -> gaugePage(content)
            DEBUG -> debugPage(content)
            SERVICE -> textPage(content, "서비스", "TSL 서비스 모듈 연결 상태를 확인합니다.")
            else -> textPage(content, "TSL 전자 모듈", "설정 메뉴에서 기능을 선택하세요.")
        }
    }

    private fun batteryPage(content: LinearLayout) {
        val connected = BleLink.isReady()
        val value: (String?) -> String = { if (connected) it.orEmpty() else "" }
        val rows = listOf(
            "차량 유형" to if (connected) prefs.getString("vehicle_type", "").orEmpty() else "",
            "모듈 이름" to value(prefs.getString("ble_device_name", null)),
            "모듈 ID" to value(prefs.getString("module_id", null)),
            "VIN" to value(prefs.getString("module_vin", null) ?: prefs.getString("debug_vin", null)),
            "MAC 주소" to value(prefs.getString("ble_device_mac", null)),
            "총 전압" to value(prefs.getString("battery_voltage", null)),
            "총 전류" to value(prefs.getString("battery_current", null)),
            "충전/방전 전력" to value(prefs.getString("battery_power", null)),
            "총 충전량" to value(prefs.getString("battery_charge", null)),
            "총 방전량" to value(prefs.getString("battery_discharge", null)),
            "출고 배터리 용량" to value(prefs.getString("battery_total", null)),
            "실제 배터리량" to value(prefs.getString("battery_remaining", null)),
            "보류 전량" to value(prefs.getString("battery_reserve", null)),
            "실제 SOC" to value(prefs.getString("battery_actual_soc", null)),
            "차량 표시 SOC" to value(prefs.getString("battery_soc", null)),
            "배터리 온도" to value(prefs.getString("battery_temperature", null)),
            "셀 최고 전압" to value(prefs.getString("battery_cell_max", null)),
            "셀 최저 전압" to value(prefs.getString("battery_cell_min", null)),
            "셀 전압 평균" to value(prefs.getString("battery_cell_avg", null)),
            "셀 전압차" to value(prefs.getString("battery_cell_diff", null))
        )
        rows.forEach { (name, value) ->
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(12), dp(18), dp(12))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58))
            }
            row.addView(TextView(this).apply { text = name; textSize = 16f; setTextColor(Color.DKGRAY); layoutParams = LinearLayout.LayoutParams(0, -1, 1f) })
            row.addView(TextView(this).apply { text = value; textSize = 17f; setTextColor(Color.BLACK); gravity = Gravity.CENTER_VERTICAL })
            content.addView(row)
        }
        val cells = if (connected) prefs.getString("battery_cells", null).orEmpty() else ""
        if (cells.isNotBlank()) {
            content.addView(TextView(this).apply {
                text = "셀별 전압"
                textSize = 16f
                setTextColor(Color.GRAY)
                setPadding(dp(18), dp(16), dp(18), dp(8))
            })
            cells.split(';').forEach { item ->
                val parts = item.split('=')
                if (parts.size == 2) {
                    val row = LinearLayout(this).apply {
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(18), dp(8), dp(18), dp(8))
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
                    }
                    row.addView(TextView(this).apply {
                        text = "셀 ${parts[0]}"
                        textSize = 15f
                        setTextColor(Color.DKGRAY)
                        layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
                    })
                    row.addView(TextView(this).apply {
                        text = "${parts[1]} V"
                        textSize = 15f
                        setTextColor(Color.BLACK)
                        gravity = Gravity.CENTER_VERTICAL
                    })
                    content.addView(row)
                }
            }
        }
        content.addView(TextView(this).apply {
            text = "모듈에서 수신한 현재 값"
            setPadding(dp(18), dp(16), dp(18), dp(8)); setTextColor(Color.GRAY)
        })
        BleLink.requestBatteryInfo()
        if (!batteryRefreshUsed) {
            batteryRefreshUsed = true
            content.postDelayed({
                if (!isFinishing && page == BATTERY) {
                    batteryRefreshUsed = false
                    render(BATTERY)
                }
            }, 1500L)
        }
    }

    private fun bleButtonPage(content: LinearLayout) {
        val buffer = moduleBleButtonBuffer()
        if (buffer == null) {
            content.addView(TextView(this).apply { text = "블루투스 버튼 데이터를 기다리는 중입니다."; setPadding(dp(18), dp(20), dp(18), dp(20)) })
            BleLink.requestBleButtonInfo()
            if (!bleButtonRefreshUsed) {
                bleButtonRefreshUsed = true
                content.postDelayed({
                    if (!isFinishing && page == BLE_BUTTON) {
                        bleButtonRefreshUsed = false
                        render(BLE_BUTTON)
                    }
                }, 900L)
            }
            return
        }
        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(62))
            setPadding(dp(12), dp(6), dp(12), dp(6))
        }
        toolbar.addView(featureButton("블루투스 버튼 추가") { addBleButton(buffer) }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(dp(6), 0, dp(6), 0)
            }
        })
        toolbar.addView(featureButton("전체 새로고침") {
            BleLink.requestBleButtonInfo()
            render(BLE_BUTTON)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                setMargins(dp(6), 0, dp(6), 0)
            }
        })
        content.addView(toolbar)
        var count = 0
        var slot = 0
        while (slot < 42 && slot * 6 + 5 < buffer.size - 4) {
            val offset = slot * 6
            val id = ((buffer[offset + 2].toLong() and 255) shl 24) or
                ((buffer[offset + 3].toLong() and 255) shl 16) or
                ((buffer[offset + 4].toLong() and 255) shl 8) or
                (buffer[offset + 5].toLong() and 255)
            if (id != 0L) {
                val recordSlot = slot
                count++
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(12), dp(18), dp(12))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
                card.addView(TextView(this).apply { text = "$count. 블루투스 버튼 (ID %08X)".format(id); textSize = 17f; setTextColor(Color.BLACK) })
                addButtonAction(card, "싱글 클릭", buffer, offset, 0)
                addButtonAction(card, "더블 클릭", buffer, offset, 1)
                card.addView(TextView(this).apply {
                    text = "동작 테스트 (모듈 슬롯 $slot)"
                    textSize = 15f; setTextColor(Color.rgb(30, 105, 180)); setPadding(dp(8), dp(8), dp(8), dp(8))
                    setOnClickListener {
                        val sent = BleLink.testModuleAction(recordSlot.toLong())
                        Toast.makeText(this@OriginalFeatureActivity,
                            if (sent) "모듈에 테스트 명령을 보냈습니다" else "TSL 모듈 연결을 확인하세요",
                            Toast.LENGTH_SHORT).show()
                    }
                })
                card.addView(featureButton("이 버튼 삭제") { deleteBleButton(buffer, recordSlot) })
                content.addView(card)
            }
            slot++
        }
        if (count == 0) content.addView(TextView(this).apply { text = "블루투스 버튼 목록이 비어 있습니다."; setPadding(dp(18), dp(20), dp(18), dp(20)) })
        BleLink.requestBleButtonInfo()
        if (!bleButtonRefreshUsed) {
            bleButtonRefreshUsed = true
            content.postDelayed({
                if (!isFinishing && page == BLE_BUTTON && prefs.getString("ble_button_module_raw", null) != null) render(BLE_BUTTON)
            }, 900L)
        }
    }

    private fun addBleButton(buffer: ByteArray) {
        val input = android.widget.EditText(this).apply {
            hint = "물리 버튼 ID (예: 31004DDF)"
            setSingleLine()
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        AlertDialog.Builder(this)
            .setTitle("블루투스 버튼 추가")
            .setMessage("원본 앱에서 확인한 8자리 HEX 버튼 ID를 입력하세요.")
            .setView(input)
            .setNegativeButton("취소", null)
            .setPositiveButton("추가") { _, _ ->
                val id = input.text.toString().trim().removePrefix("0x").toLongOrNull(16)
                val slot = (0 until 42).firstOrNull { buttonId(buffer, it) == 0L }
                if (id == null || id == 0L || id > 0xFFFFFFFFL || slot == null) {
                    Toast.makeText(this, "ID 형식 또는 빈 슬롯을 확인하세요", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                val offset = slot * 6
                buffer[offset] = 0
                buffer[offset + 1] = 0
                buffer[offset + 2] = (id shr 24).toByte()
                buffer[offset + 3] = (id shr 16).toByte()
                buffer[offset + 4] = (id shr 8).toByte()
                buffer[offset + 5] = id.toByte()
                saveBleButtonBuffer(buffer)
            }
            .show()
    }

    private fun deleteBleButton(buffer: ByteArray, slot: Int) {
        val compacted = ByteArray(256)
        var outputSlot = 0
        for (inputSlot in 0 until 42) {
            if (inputSlot == slot || buttonId(buffer, inputSlot) == 0L) continue
            buffer.copyOfRange(inputSlot * 6, inputSlot * 6 + 6).copyInto(compacted, outputSlot * 6)
            outputSlot++
        }
        buffer.copyOfRange(252, 256).copyInto(compacted, 252)
        saveBleButtonBuffer(compacted)
    }

    private fun saveBleButtonBuffer(buffer: ByteArray) {
        prefs.edit().putString("ble_button_module_raw", buffer.hexString()).apply()
        val sent = BleLink.sendBleButtonBuffer(buffer)
        Toast.makeText(this, if (sent) "모듈에 저장했습니다" else "로컬 설정을 저장했습니다(모듈 연결 대기)", Toast.LENGTH_SHORT).show()
        render(BLE_BUTTON)
    }

    private fun buttonId(buffer: ByteArray, slot: Int): Long {
        val offset = slot * 6
        return ((buffer[offset + 2].toLong() and 255) shl 24) or
            ((buffer[offset + 3].toLong() and 255) shl 16) or
            ((buffer[offset + 4].toLong() and 255) shl 8) or
            (buffer[offset + 5].toLong() and 255)
    }

    private fun addButtonAction(parent: LinearLayout, title: String, buffer: ByteArray, offset: Int, byteOffset: Int) {
        val code = buffer[offset + byteOffset].toInt() and 255
        parent.addView(TextView(this).apply {
            text = "$title: ${moduleActionLabel(code)}"
            textSize = 16f; setTextColor(Color.DKGRAY); setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener { chooseModuleAction(buffer, offset, byteOffset, title) }
        })
    }

    private fun chooseModuleAction(buffer: ByteArray, offset: Int, byteOffset: Int, title: String) {
        val items = ModuleActionCatalog.items
        AlertDialog.Builder(this).setTitle(title)
            .setItems(items.map { it.label }.toTypedArray()) { _, which ->
                buffer[offset + byteOffset] = items[which].code.toByte()
                prefs.edit().putString("ble_button_module_raw", buffer.hexString()).apply()
                val sent = BleLink.sendBleButtonBuffer(buffer)
                Toast.makeText(
                    this,
                    if (sent) "Bluetooth 버튼 동작을 저장했습니다" else "TSL 모듈 연결을 확인하세요",
                    Toast.LENGTH_SHORT
                ).show()
                render(BLE_BUTTON)
            }.show()
    }
    private fun hostPage(content: LinearLayout) {
        BleLink.sendBleHostCommand(byteArrayOf(1))
        content.postDelayed({
            if (!isFinishing && page == BLE_HOST) {
                BleLink.sendBleHostCommand(byteArrayOf(4))
                if (!hostRefreshUsed) {
                    hostRefreshUsed = true
                    content.postDelayed({ if (!isFinishing && page == BLE_HOST) render(BLE_HOST) }, 700L)
                }
            }
        }, 500L)
        val hostVin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() } ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
        val hostVehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), hostVin, "TSL")
        content.addView(TextView(this).apply {
            text = "저장된 모듈\n\n이름: ${prefs.getString("ble_device_name", "TSL6")}\n모듈 ID: ${prefs.getString("module_id", "확인 중")}\n차량: ${hostVehicle}\nVIN: ${prefs.getString("module_vin", prefs.getString("debug_vin", "확인 중"))}\nMAC: ${prefs.getString("ble_device_mac", "확인 중")}"
            textSize = 17f; setPadding(dp(18), dp(20), dp(18), dp(12))
        })
        content.addView(featureButton("호스트 BLE 검색") {
            if (!BleLink.sendBleHostCommand(byteArrayOf(1))) Toast.makeText(this, "TSL 모듈 A0 프로필이 준비되지 않았습니다", Toast.LENGTH_SHORT).show()
            else Toast.makeText(this, "호스트 검색을 시작했습니다", Toast.LENGTH_SHORT).show()
        })
        content.addView(featureButton("호스트 검색 중지") {
            if (!BleLink.sendBleHostCommand(byteArrayOf(2))) Toast.makeText(this, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
        })
        content.addView(featureButton("본딩된 BLE 새로고침") {
            if (!BleLink.sendBleHostCommand(byteArrayOf(4))) Toast.makeText(this, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
        })
        prefs.getString("ble_host_module_raw", null)?.let { raw ->
        val hostVin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() } ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
        val hostVehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), hostVin, "TSL")
        content.addView(TextView(this).apply {
                text = "최근 F0 응답:\n$raw"; textSize = 13f; setPadding(dp(18), dp(12), dp(18), dp(12))
            })
        }
        prefs.getString("ble_host_bonded_raw", null)?.let { raw ->
        val hostVin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() } ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
        val hostVehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), hostVin, "TSL")
        content.addView(TextView(this).apply {
                text = "본딩된 BLE 응답:\n$raw"; textSize = 13f; setPadding(dp(18), dp(8), dp(18), dp(12))
            })
        }
        prefs.getString("ble_host_last", null)?.let { parsed ->
        val hostVin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() } ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
        val hostVehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), hostVin, "TSL")
        content.addView(TextView(this).apply {
                text = "해석 결과:\n$parsed"; textSize = 15f; setPadding(dp(18), dp(8), dp(18), dp(12))
            })
        }
        val hostName = prefs.getString("ble_host_device_name", "").orEmpty()
        val hostMac = prefs.getString("ble_host_device_mac", "").orEmpty()
        if (hostName.isNotBlank() && hostMac.isNotBlank()) {
        val hostVin = prefs.getString("module_vin", null)?.takeIf { it.isNotBlank() } ?: prefs.getString("debug_vin", null)?.takeIf { it.isNotBlank() }
        val hostVehicle = VehicleIdentity.display(prefs.getString("vehicle_type", null), hostVin, "TSL")
        content.addView(TextView(this).apply {
                text = "검색된 호스트\n$hostName\n$hostMac"
                textSize = 16f
                setPadding(dp(18), dp(14), dp(18), dp(8))
            })
            content.addView(featureButton("호스트 BLE 연결") {
                val command = hostCommand(5, hostName, hostMac)
                if (!BleLink.sendBleHostCommand(command)) Toast.makeText(this, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
            })
            content.addView(featureButton("호스트 BLE 삭제") {
                val command = hostCommand(7, hostName, hostMac)
                if (!BleLink.sendBleHostCommand(command)) Toast.makeText(this, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
            })
        }
    }

    private fun hostCommand(op: Int, name: String, mac: String): ByteArray {
        val addressType = prefs.getInt("ble_host_device_addr_type", 0)
        val macBytes = mac.split(":").mapNotNull { it.toIntOrNull(16)?.toByte() }
        if (macBytes.size != 6) return byteArrayOf(op.toByte(), addressType.toByte())
        val nameBytes = if (op == 5) name.toByteArray(Charsets.UTF_8).copyOf(24) else ByteArray(0)
        return byteArrayOf(op.toByte(), addressType.toByte()) + macBytes.toByteArray() + nameBytes
    }
    private fun backupPage(content: LinearLayout) {
        val file = File(filesDir, "tsl_profile_backup.json")
        content.addView(TextView(this).apply {
            text = if (file.exists()) "백업 파일이 있습니다.\n${file.name}" else "저장된 백업 파일이 없습니다."
            textSize = 16f; setTextColor(Color.DKGRAY)
            setPadding(dp(18), dp(20), dp(18), dp(12))
        })
        content.addView(featureButton("현재 설정 백업") {
            file.writeText(JSONObject(prefs.all).toString())
            Toast.makeText(this, "현재 설정을 백업했습니다", Toast.LENGTH_SHORT).show()
            render(BACKUP)
        })
        content.addView(featureButton("백업 파일 삭제") {
            if (file.delete()) {
                Toast.makeText(this, "백업 파일을 삭제했습니다", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "삭제할 백업 파일이 없습니다", Toast.LENGTH_SHORT).show()
            }
            render(BACKUP)
        })
        content.addView(featureButton("백업 복원") {
            if (!file.exists()) {
                Toast.makeText(this, "백업 파일이 없습니다", Toast.LENGTH_SHORT).show()
                return@featureButton
            }
            AlertDialog.Builder(this)
                .setTitle("백업 복원")
                .setMessage("저장된 설정을 복원하고 모듈에 적용할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("복원") { _, _ -> restoreProfile(file) }
                .show()
        })
    }

    private fun rgbPage(content: LinearLayout) {
        val effects = arrayOf("기본 효과", "무지개", "경고등 연동", "좌우 동기화", "사용자 지정")
        val selectedEffect = prefs.getInt("rgb_effect", 0).coerceIn(0, effects.lastIndex)
        content.addView(featureButton("앰비언트 효과: ${effects[selectedEffect]}") {
            AlertDialog.Builder(this)
                .setTitle("앰비언트 라이트 효과")
                .setSingleChoiceItems(effects, prefs.getInt("rgb_effect", 0).coerceIn(0, effects.lastIndex)) { dialog, which ->
                    prefs.edit().putInt("rgb_effect", which).apply()
                    dialog.dismiss()
                    render(RGB)
                }
                .setNegativeButton("취소", null)
                .show()
        })
        content.addView(TextView(this).apply {
            text = "이 페이지 기능은 앰비언트 라이트 모듈 설치가 필요합니다."
            textSize = 16f; setTextColor(Color.DKGRAY)
            setPadding(dp(18), dp(20), dp(18), dp(16))
        })
        val turnSignal = prefs.getBoolean("rgb_turn_signal", false)
        content.addView(featureButton("턴 시그널 연동: ${if (turnSignal) "켜짐" else "꺼짐"}") {
            prefs.edit().putBoolean("rgb_turn_signal", !turnSignal).apply()
            render(RGB)
        })
        val colorNames = arrayOf("순백색", "빨간색", "주황색", "파란색", "초록색")
        val colorIndex = prefs.getInt("rgb_color_index", 0).coerceIn(0, colorNames.lastIndex)
        content.addView(featureButton("색상: ${colorNames[colorIndex]}") {
            AlertDialog.Builder(this)
                .setTitle("앰비언트 라이트 색상")
                .setSingleChoiceItems(colorNames, colorIndex) { dialog, which ->
                    prefs.edit().putInt("rgb_color_index", which).apply()
                    dialog.dismiss()
                    render(RGB)
                }
                .setNegativeButton("취소", null)
                .show()
        })
        val brightnessValues = intArrayOf(25, 50, 75, 100)
        val brightness = prefs.getInt("rgb_brightness", 100).coerceIn(25, 100)
        content.addView(featureButton("밝기: ${brightness}%") {
            AlertDialog.Builder(this)
                .setTitle("앰비언트 라이트 밝기")
                .setSingleChoiceItems(brightnessValues.map { "${it}%" }.toTypedArray(), brightnessValues.indexOf(brightness).coerceAtLeast(0)) { dialog, which ->
                    prefs.edit().putInt("rgb_brightness", brightnessValues[which]).apply()
                    dialog.dismiss()
                    render(RGB)
                }
                .setNegativeButton("취소", null)
                .show()
        })
        val speedNames = arrayOf("꺼짐(기본값)", "느림", "빠름")
        val speed = prefs.getInt("rgb_gradient_speed", 0).coerceIn(0, speedNames.lastIndex)
        content.addView(featureButton("그라데이션 속도: ${speedNames[speed]}") {
            AlertDialog.Builder(this)
                .setTitle("그라데이션 속도")
                .setSingleChoiceItems(speedNames, speed) { dialog, which ->
                    prefs.edit().putInt("rgb_gradient_speed", which).apply()
                    dialog.dismiss()
                    render(RGB)
                }
                .setNegativeButton("취소", null)
                .show()
        })
    }

    private fun gaugePage(content: LinearLayout) {
        content.addView(TextView(this).apply {
            text = "차량 모듈의 현재 상태를 계기판 화면으로 표시합니다."
            textSize = 17f; setTextColor(Color.DKGRAY)
            setPadding(dp(18), dp(20), dp(18), dp(12))
        })
        content.addView(featureButton("계기판 열기") {
            startActivity(Intent(this, GaugeActivity::class.java))
        })
    }

    private fun debugPage(content: LinearLayout) {
        val status = if (BleLink.isReady()) "GATT 준비됨" else "GATT 연결 대기"
        val raw = prefs.getString("battery_raw", "수신된 배터리 프레임 없음") ?: "수신된 배터리 프레임 없음"
        content.addView(TextView(this).apply {
            text = "연결 상태: $status\n차량 유형: ${prefs.getString("vehicle_type", "확인 중")}\n최근 배터리 프레임:\n$raw"
            textSize = 15f; setTextColor(Color.DKGRAY)
            setPadding(dp(18), dp(20), dp(18), dp(12))
        })
        content.addView(featureButton("디버그 화면 열기") {
            startActivity(Intent(this, DebugActivity::class.java))
        })
    }

    private fun featureButton(label: String, click: () -> Unit) = TextView(this).apply {
        text = label; textSize = 17f; gravity = Gravity.CENTER
        setTextColor(Color.rgb(30, 105, 180)); setPadding(dp(18), dp(15), dp(18), dp(15))
        setOnClickListener { click() }
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)).apply {
            setMargins(dp(18), dp(6), dp(18), dp(6))
        }
    }

    private fun restoreProfile(file: File) {
        try {
            val json = JSONObject(file.readText())
            val edit = prefs.edit().clear()
            json.keys().forEach { key ->
                when (val value = json.get(key)) {
                    is Boolean -> edit.putBoolean(key, value)
                    is Int -> edit.putInt(key, value)
                    is Long -> edit.putLong(key, value)
                    is Double -> edit.putFloat(key, value.toFloat())
                    JSONObject.NULL -> Unit
                    else -> edit.putString(key, value.toString())
                }
            }
            edit.apply()
            val numeric = prefs.all.mapNotNull { (key, value) ->
                (value as? Number)?.toInt()?.let { key to it }
            }.toMap()
            val sent = BleLink.sendConfig(numeric)
            Toast.makeText(this, if (sent) "백업을 복원하고 모듈에 저장했습니다" else "백업을 복원했습니다(모듈 연결 대기)", Toast.LENGTH_LONG).show()
            render(BACKUP)
        } catch (_: Exception) {
            Toast.makeText(this, "백업 파일을 읽을 수 없습니다", Toast.LENGTH_LONG).show()
        }
    }

    private fun textPage(content: LinearLayout, heading: String, body: String) {
        content.addView(TextView(this).apply { text = "$heading\n\n$body"; textSize = 17f; setPadding(dp(18), dp(20), dp(18), dp(20)) })
    }

    private fun moduleBleButtonBuffer(): ByteArray? {
        val raw = prefs.getString("ble_button_module_raw", null) ?: return null
        val bytes = raw.trim().split(Regex("\\s+")).mapNotNull {
            it.takeIf { token -> token.length == 2 }?.toIntOrNull(16)?.toByte()
        }.toByteArray()
        return bytes.takeIf { it.size == 256 }
    }

    private fun moduleActionLabel(code: Int): String = when (code) {
        0 -> "작업 없음(기본값)"
        0x82 -> "비상등 켜기/끄기"
        0x5F -> "후방 안개등 연동 켜기/끄기"
        0x15 -> "AP 보조 운전 켜기/끄기"
        0x18 -> "원클릭 최고속도 제한(AP 시)"
        0x2B -> "사이드미러 접기/펼치기"
        0x2C -> "사이드미러 위/아래 전환(R단 조건)"
        0x2A -> "글로브박스 열기"
        0x0B -> "오른쪽 앞문 열기/닫기"
        0x0C -> "왼쪽 앞문 열기/닫기"
        0x0D -> "왼쪽 뒷문 열기/닫기"
        0x0E -> "오른쪽 뒷문 열기/닫기"
        else -> "모듈 동작 0x%02X".format(code)
    }

    private fun ByteArray.hexString() = joinToString(" ") { "%02X".format(it.toInt() and 255) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_PAGE = "page"
        const val BLE_BUTTON = "ble_button"
        const val BACKUP = "backup"
        const val BATTERY = "battery"
        const val SERVICE = "service"
        const val RGB = "rgb"
        const val GAUGE = "gauge"
        const val DEBUG = "debug"
        const val BLE_HOST = "ble_host"
    }
}
