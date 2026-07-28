package kr.tsl.companion

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.Locale

class RootInfoActivity : Activity() {
    companion object {
        const val EXTRA_PAGE = "page"
        const val STATUS = "status"
        const val MY = "my"
        private const val OPEN_MODULE = "open_module"
    }

    private val prefs by lazy { getSharedPreferences("original_a3_profile", MODE_PRIVATE) }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = getColor(R.color.colorPrimary)
        val page = intent.getStringExtra(EXTRA_PAGE) ?: STATUS
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(241, 241, 241))
            fitsSystemWindows = true
        }
        root.addView(TextView(this).apply {
            text = if (page == MY) "내 정보" else "상태"
            textSize = 23f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.WHITE)
            setBackgroundColor(getColor(R.color.colorPrimary))
            setPadding(dp(22), dp(12), dp(22), dp(12))
            layoutParams = LinearLayout.LayoutParams(-1, dp(70))
        })
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(241, 241, 241))
        }
        root.addView(ScrollView(this).apply {
            addView(body)
            setFillViewport(true)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(buildNav(page), LinearLayout.LayoutParams(-1, dp(62)))
        setContentView(root)
        if (page == MY) makeMy(body) else makeStatus(body)
        if (BleLink.isReady()) BleLink.requestStatusInfo()
    }

    private fun buildNav(page: String): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        setBackgroundColor(Color.WHITE)
        addNavTab(R.drawable.index, "상태", page == STATUS) {
            showPage(STATUS)
        }
        addNavTab(R.drawable.ble, "블루투스", false) {
            finish()
            startActivity(Intent(this@RootInfoActivity, MainActivity::class.java).putExtra(OPEN_MODULE, true))
        }
        addNavTab(R.drawable.set, "설정", false) {
            finish()
            startActivity(Intent(this@RootInfoActivity, SettingsDetailActivity::class.java))
        }
        addNavTab(R.drawable.my, "내 정보", page == MY) {
            showPage(MY)
        }
    }

    private fun LinearLayout.addNavTab(icon: Int, label: String, active: Boolean, action: () -> Unit) {
        val tab = LinearLayout(this@RootInfoActivity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setOnClickListener { action() }
        }
        tab.addView(ImageView(this@RootInfoActivity).apply {
            setImageResource(icon)
            alpha = if (active) 1f else 0.65f
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
        })
        tab.addView(TextView(this@RootInfoActivity).apply {
            text = label
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(if (active) getColor(R.color.colorPrimary) else Color.GRAY)
        })
        addView(tab, LinearLayout.LayoutParams(0, -1, 1f))
    }

    private fun showPage(page: String) {
        startActivity(Intent(this, RootInfoActivity::class.java).putExtra(EXTRA_PAGE, page))
        finish()
    }

    private fun makeStatus(body: LinearLayout) {
        val connected = BleLink.isReady() && prefs.getBoolean("module_profile_loaded", false)
        val vin = if (connected) prefs.getString("module_vin", null) ?: prefs.getString("debug_vin", null) else null
        val family = if (connected) prefs.getString("module_family", null)
            ?: ModuleFamily.fromName(prefs.getString("ble_device_name", null))
            else ""
        val vehicle = if (connected) VehicleIdentity.display(prefs.getString("vehicle_type", null), vin, "확인 중") else ""
        addInfo(body, "연결 상태", if (connected) "$family 연결됨" else "연결 대기 중")
        addInfo(body, "차량 종류", vehicle)
        addInfo(body, "모듈 이름", if (connected) prefs.getString("ble_device_name", null).orEmpty() else "")
        addInfo(body, "모듈 ID", if (connected) prefs.getString("module_id", null).orEmpty() else "")
        addInfo(body, "VIN", vin.orEmpty())
        addInfo(body, "MAC", if (connected) prefs.getString("module_mac", null).orEmpty() else "")
        addSection(body, "차량/모듈 빠른 제어")
        addSwitch(body, "계기판 자동 열기", "quick_auto_gauge", commandType = 0xA1)
        addSwitch(body, "차량 AP 상태", "quick_vehicle_ap", commandBase = 42)
        addSwitch(body, "AP 보조 주행", "quick_ap_assist", commandType = 0xA1)
        addSwitch(body, "AP 복구", "quick_ap_restore", commandType = 0xA6)
        addSwitch(body, "배터리 예열", "quick_battery_heat", commandBase = 4)
        addSwitch(body, "충전구 커버", "quick_charge_door", commandBase = 6)
        addSwitch(body, "펄스 경적", "quick_pulse_horn", commandBase = 40)
        addSwitch(body, "하이빔", "quick_high_beam", commandBase = 38)
        addSwitch(body, "스포츠 모드", "quick_sport", onCommand = 152, offCommand = 151)
        body.addView(actionButton("계기판 열기") { startActivity(Intent(this, GaugeActivity::class.java)) })
    }

    private fun makeMy(body: LinearLayout) {
        val connected = BleLink.isReady()
        val value: (String?) -> String = { if (connected) it.orEmpty() else "" }
        val vin = if (connected) prefs.getString("module_vin", null)
            ?: prefs.getString("debug_vin", null) else null
        addInfo(body, "기기 이름", value(prefs.getString("ble_device_name", null)))
        addInfo(body, "모듈 세대", value(prefs.getString("module_family", null)
            ?: ModuleFamily.fromName(prefs.getString("ble_device_name", null))))
        addInfo(body, "차량", if (connected) VehicleIdentity.display(
            prefs.getString("vehicle_type", null), vin, ""
        ) else "")
        addInfo(body, "기기 ID", value(prefs.getString("module_id", null)))
        addInfo(body, "차량 VIN", value(vin))
        addInfo(body, "기기 MAC", value(prefs.getString("module_mac", null)))
        addInfo(body, "활성화 시간", value(prefs.getString("activation_time", null)))
        addSection(body, "기능")
        body.addView(actionButton("블루투스 호스트") { openFeature(OriginalFeatureActivity.BLE_HOST) })
        body.addView(actionButton("캐시 삭제") {
            prefs.edit().clear().apply()
            Toast.makeText(this, "로컬 캐시를 삭제했습니다", Toast.LENGTH_SHORT).show()
        })
        body.addView(actionButton("서버 설정") {
            Toast.makeText(this, "서버 설정은 로컬에 저장됩니다", Toast.LENGTH_SHORT).show()
        })
    }

    private fun openFeature(page: String) {
        startActivity(Intent(this, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, page))
    }

    private fun addSection(body: LinearLayout, title: String) {
        body.addView(TextView(this).apply {
            text = title
            textSize = 18f
            setTextColor(Color.rgb(30, 105, 180))
            setBackgroundColor(Color.rgb(241, 241, 241))
            setPadding(dp(18), dp(18), dp(18), dp(8))
        })
    }

    private fun addInfo(body: LinearLayout, label: String, value: String) {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(18), 0, dp(18), 0)
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 17f
            setTextColor(Color.DKGRAY)
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            gravity = Gravity.CENTER_VERTICAL
        })
        row.addView(TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER_VERTICAL or Gravity.END
        })
        body.addView(row, LinearLayout.LayoutParams(-1, dp(68)).apply { bottomMargin = dp(1) })
    }

    private fun actionButton(label: String, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 17f
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(Color.rgb(30, 105, 180))
        setBackgroundColor(Color.WHITE)
        setPadding(dp(18), 0, dp(18), 0)
        layoutParams = LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(1) }
        setOnClickListener { action() }
    }

    private fun addSwitch(body: LinearLayout, label: String, key: String, commandBase: Int? = null, commandType: Int? = null, onCommand: Int? = null, offCommand: Int? = null) {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(18), 0, dp(18), 0)
            layoutParams = LinearLayout.LayoutParams(-1, dp(64)).apply { bottomMargin = dp(1) }
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 17f
            setTextColor(Color.DKGRAY)
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f)
            gravity = Gravity.CENTER_VERTICAL
        })
        row.addView(Switch(this).apply {
            isChecked = prefs.getBoolean(key, false)
            setOnCheckedChangeListener { _, enabled ->
                prefs.edit().putBoolean(key, enabled).apply()
                val action = if (enabled) onCommand else offCommand
                val sent = when {
                    action != null -> BleLink.sendVehicleAction(action)
                    commandBase != null -> BleLink.sendVehicleAction(commandBase)
                    commandType != null -> BleLink.send(FrameCodec.encode(commandType, byteArrayOf(if (enabled) 1 else 0)))
                    else -> false
                }
                if (!sent) Toast.makeText(this@RootInfoActivity, "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
            }
        })
        body.addView(row)
    }
}
