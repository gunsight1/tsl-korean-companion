package kr.tsl.companion

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class PreconditioningActivity : AppCompatActivity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var temperature: TextView
    private lateinit var cellTemperature: TextView
    private lateinit var heaterTemperature: TextView
    private lateinit var power: TextView
    private lateinit var toggle: Switch
    private var pendingHeating: Boolean? = null
    private var commandToken = 0
    private val prefs by lazy { getSharedPreferences("original_a3_profile", MODE_PRIVATE) }

    private val refresh = object : Runnable {
        override fun run() {
            BleLink.requestBatteryInfo()
            BleLink.requestGaugeInfo()
            updateValues()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        val header = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(120, 190, 174))
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        header.addView(TextView(this).apply {
            text = "‹"; textSize = 34f; setTextColor(Color.WHITE)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(54), dp(64)))
        header.addView(TextView(this).apply {
            text = "프리컨디셔닝"; textSize = 22f; setTextColor(Color.WHITE); gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(0, dp(64), 1f))
        root.addView(header)

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(18)) }
        toggle = Switch(this).apply {
            text = "배터리 프리컨디셔닝"
            textSize = 18f
            setPadding(dp(12), dp(18), dp(12), dp(18))
            setOnCheckedChangeListener { _, enabled ->
                pendingHeating = enabled
                val sent = sendPreconditioningCommand(enabled)
                Toast.makeText(this@PreconditioningActivity,
                    if (sent) "배터리 예열 ${if (enabled) "켜기" else "끄기"} 명령을 전송했습니다" else "TSL 모듈 연결을 확인하세요",
                    Toast.LENGTH_SHORT).show()
            }
        }
        content.addView(toggle)
        status = metric("상태")
        temperature = metric("배터리 온도")
        cellTemperature = metric("셀 최고 온도")
        heaterTemperature = metric("배터리 히터 온도")
        power = metric("현재 전력")
        content.addView(status)
        content.addView(temperature)
        content.addView(cellTemperature)
        content.addView(heaterTemperature)
        content.addView(power)
        content.addView(TextView(this).apply {
            text = "원본 앱과 동일하게 배터리 0xD0 상태 응답을 1초마다 읽습니다."
            textSize = 14f; setTextColor(Color.GRAY); setPadding(dp(12), dp(28), dp(12), dp(12))
        })
        root.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        updateValues()
    }

    override fun onResume() { super.onResume(); handler.post(refresh) }
    override fun onPause() { handler.removeCallbacks(refresh); super.onPause() }

    private fun updateValues() {
        val connected = BleLink.isReady()
        val heating = prefs.getInt("battery_preheating_state", 0) != 0
        if (pendingHeating == null || pendingHeating == heating) {
            commandToken++
            pendingHeating = null
            toggle.setOnCheckedChangeListener(null)
            toggle.isChecked = connected && heating
            toggle.setOnCheckedChangeListener { _, enabled ->
                pendingHeating = enabled
                val sent = sendPreconditioningCommand(enabled)
                Toast.makeText(this, if (sent) "배터리 예열 명령을 전송했습니다" else "TSL 모듈 연결을 확인하세요", Toast.LENGTH_SHORT).show()
            }
        }
        status.text = "상태: ${if (!connected) "연결 안 됨" else if (heating) "프리컨디셔닝 중" else "대기 중"}"
        temperature.text = "배터리 온도: ${if (connected) prefs.getString("battery_temperature", "") else ""}"
        cellTemperature.text = "셀 최고 온도: ${if (connected) prefs.getString("battery_cell_temperature", "수신 안 됨") else ""}"
        heaterTemperature.text = "배터리 히터 온도: ${if (connected) prefs.getString("battery_heater_temperature", "수신 안 됨") else ""}"
        power.text = "현재 전력: ${if (connected) prefs.getString("battery_power", "") else ""}"
    }

    private fun metric(label: String) = TextView(this).apply {
        text = "$label: "; textSize = 18f; setTextColor(Color.DKGRAY); setPadding(dp(12), dp(14), dp(12), dp(14))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58))
    }

    private fun sendPreconditioningCommand(enabled: Boolean): Boolean {
        val command = if (enabled) 0x05 else 0x04
        val token = ++commandToken
        val sent = BleLink.sendVehicleAction(command)
        listOf(350L, 700L, 1050L, 1400L, 1750L).forEach { delay ->
            handler.postDelayed({
                if (commandToken == token) BleLink.sendVehicleAction(command)
            }, delay)
        }
        return sent
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
