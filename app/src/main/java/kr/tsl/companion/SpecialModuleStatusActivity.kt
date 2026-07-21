package kr.tsl.companion

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Safe visual reconstruction of source page_fdq_index/fdq.js and page_qdq_index/qdq.js. */
class SpecialModuleStatusActivity : AppCompatActivity() {
    private lateinit var body: LinearLayout
    private val isCharging get() = intent.getIntExtra(EXTRA_VARIANT, SpecialModuleSettingsActivity.FDQ) == SpecialModuleSettingsActivity.QDQ

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_settings_detail)
        applyInsets(findViewById(R.id.titleText), findViewById(R.id.navigationInsetFill))
        findViewById<TextView>(R.id.titleText).text = "TSL 전자 모듈"
        // The source Fdq/Qdq components replace the Status page, so Status, not Settings, stays active.
        findViewById<android.widget.ImageView>(R.id.statusIcon).setImageResource(R.drawable.index_select)
        findViewById<TextView>(R.id.statusLabel).setTextColor(getColor(R.color.colorPrimary))
        findViewById<android.widget.ImageView>(R.id.settingsIcon).setImageResource(R.drawable.set)
        findViewById<TextView>(R.id.settingsLabel).setTextColor(getColor(R.color.colorMuted))
        findViewById<View>(R.id.bleTab).setOnClickListener { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
        findViewById<View>(R.id.settingsTab).setOnClickListener { startActivity(Intent(this, SpecialModuleSettingsActivity::class.java).putExtra(SpecialModuleSettingsActivity.EXTRA_VARIANT, if (isCharging) SpecialModuleSettingsActivity.QDQ else SpecialModuleSettingsActivity.FDQ)) }
        findViewById<View>(R.id.myTab).setOnClickListener { startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.MY)) }
        body = findViewById(R.id.fieldContainer)
        render()
    }

    private fun applyInsets(header: View, footer: View) {
        ViewCompat.setOnApplyWindowInsetsListener(header) { v, insets ->
            (v.layoutParams as LinearLayout.LayoutParams).apply { topMargin = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top; v.layoutParams = this }; insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(footer) { v, insets ->
            (v.layoutParams as LinearLayout.LayoutParams).apply { height = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom; v.layoutParams = this }; insets
        }
    }

    private fun render() {
        body.removeAllViews()
        // `page_fdq_index` and `page_qdq_index` replace the normal list page
        // with a fixed mint-to-gray dashboard.  They are not generic field lists.
        body.background = getDrawable(R.drawable.original_status_background)
        if (isCharging) renderQdqDashboard() else renderFdqDashboard()
    }

    private fun renderFdqDashboard() {
        body.addView(sourceHero(
            leftLabel = "출력 전압 V", leftValue = "0",
            leftAction = "방전 시작", leftClick = { confirmLocal("방전 시작") },
            secondaryAction = "전원 끄기", secondaryClick = { confirmLocal("방전 커넥터 전원 끄기") },
            rightLabel = "출력 전류 A", rightValue = "0"
        ))
        body.addView(sourceInfo("시 작 중 ..."))
        body.addView(sourceMetricBlock("방전 커넥터 출력 범위", listOf(
            "0 V" to "최고 전압", "0 V" to "최저 전압", "0 A" to "최대 전류", "0 A" to "최소 전류"
        )))
        body.addView(sourceMetricBlock("BMS 요구 데이터", listOf(
            "0 V" to "요구 전압", "0 A" to "요구 전류"
        )))
        body.addView(sourceMetricBlock("BMS 배터리 상태", listOf(
            "0 %" to "차량 충전량(SOC)", "0 W" to "현재 출력", "0 KWh" to "정격 전력량", "0 V" to "현재 전압",
            "0 Ah" to "정격 용량", "0 V" to "정격 전압", "0 °C" to "배터리 온도", "00:00:00" to "방전 시간"
        )))
        body.addView(sourceMetricBlock("방전 커넥터 상태", listOf(
            "0 °C" to "방전 커넥터 온도", "0.0 V" to "내장 배터리"
        )))
        body.addView(sourceLocalButton("내장 배터리 전압 보정") { numberInput("내장 배터리 전압 보정", "3400~5000mV", "3400~5000mV 범위의 숫자를 입력하세요") })
        body.addView(sourceLocalButton("이전 방전 중단 원인") {
            AlertDialog.Builder(this).setTitle("이전 방전 중단 원인").setMessage("없음").setPositiveButton("확인", null).show()
        })
    }

    private fun renderQdqDashboard() {
        body.addView(sourceHero(
            leftLabel = "출력 전압 V", leftValue = "0",
            leftAction = "릴레이 꺼짐", leftClick = { confirmLocal("릴레이 켜기") },
            secondaryAction = "충전 중지", secondaryClick = { confirmLocal("충전 중지") },
            rightLabel = "출력 전류 A", rightValue = "0"
        ))
        body.addView(sourceInfo("시 작 중 ..."))
        body.addView(sourcePresetBlock())
        body.addView(sourceMetricBlock("충전기 출력 범위", listOf(
            "0 V" to "최고 전압", "0 V" to "최저 전압", "0 A" to "최대 전류", "0 A" to "최소 전류"
        )))
        body.addView(sourceMetricBlock("설정 가능 범위", listOf(
            "0 V" to "최고 전압", "0 V" to "최저 전압", "0 A" to "최대 전류", "0 A" to "최소 전류"
        )))
        body.addView(sourceMetricBlock("충전 데이터", listOf(
            "0 W" to "출력", "0 Wh" to "전력량", "00:00:00" to "시간", "0 %" to "SOC",
            "0 °C" to "메인보드 온도", "현재 꺼짐" to "릴레이"
        )))
        if (getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("debug_admin", false)) {
            body.addView(sourceMetricBlock("관리자 데이터", listOf("0.0 V" to "전압 측정", "0 °C" to "NTC1 온도", "0 °C" to "NTC2 온도")))
        }
    }

    private fun sourceHero(
        leftLabel: String, leftValue: String, leftAction: String, leftClick: () -> Unit,
        secondaryAction: String, secondaryClick: () -> Unit,
        rightLabel: String, rightValue: String
    ) = FrameLayout(this).apply {
        // Source: the 8.6em hero contains two `type2_BG2` rings.  Its 7em
        // content box plus 5px stroke yields a 122dp visual circle here.
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(138)).apply { setMargins(dp(8), dp(4), dp(8), 0) }
        addView(sourceHeroMeter(leftValue, leftLabel).apply {
            layoutParams = FrameLayout.LayoutParams(dp(122), dp(122), Gravity.START or Gravity.TOP).apply {
                setMargins(dp(8), dp(8), 0, 0)
            }
            addView(sourceHeroAction(leftAction, leftClick).apply {
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(24), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(43) }
            })
            addView(sourceHeroAction(secondaryAction, secondaryClick).apply {
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(24), Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply { topMargin = dp(68) }
            })
        })
        addView(sourceHeroMeter(rightValue, rightLabel).apply {
            layoutParams = FrameLayout.LayoutParams(dp(122), dp(122), Gravity.END or Gravity.TOP).apply {
                setMargins(0, dp(8), dp(8), 0)
            }
        })
    }

    private fun sourceHeroMeter(value: String, labelText: String) = FrameLayout(this).apply {
        background = getDrawable(R.drawable.source_status_meter)
        addView(label(value, 30f, Color.WHITE, Gravity.CENTER).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44), Gravity.TOP).apply { topMargin = dp(8) }
        })
        addView(label(labelText, 13f, Color.rgb(239,239,239), Gravity.CENTER).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(20), Gravity.TOP).apply { topMargin = dp(82) }
        })
    }

    private fun sourceHeroAction(text: String, click: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 13f
        gravity = Gravity.CENTER
        setTextColor(Color.rgb(85,85,85))
        background = getDrawable(R.drawable.original_stop_button)
        minWidth = 0
        minimumWidth = 0
        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(24))
        setPadding(dp(7), 0, dp(7), 0)
        setOnClickListener { click() }
    }

    private fun sourceInfo(text: String) = label(text, 21f, Color.rgb(112,112,112), Gravity.CENTER).apply {
        background = getDrawable(R.drawable.source_status_panel)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { setMargins(dp(8), dp(8), dp(8), 0) }
    }

    private fun sourceMetricBlock(title: String, rows: List<Pair<String, String>>) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(8), dp(8), dp(8), 0) }
        addView(label(title, 15f, Color.rgb(85,85,85), Gravity.START).apply { setPadding(dp(8), 0, 0, dp(2)) })
        rows.chunked(2).forEach { row ->
            addView(LinearLayout(this@SpecialModuleStatusActivity).apply {
                gravity = Gravity.CENTER
                row.forEach { (value, caption) -> addView(sourceMetricCell(value, caption)) }
                if (row.size == 1) addView(View(this@SpecialModuleStatusActivity), LinearLayout.LayoutParams(0, dp(58), 1f))
            })
        }
    }

    private fun sourceMetricCell(value: String, caption: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f)
        addView(label(value, 17f, Color.rgb(246,147,31), Gravity.CENTER))
        addView(label(caption, 12f, Color.rgb(85,85,85), Gravity.CENTER))
    }

    private fun sourcePresetBlock() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(8), dp(8), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(8), dp(8), dp(8), 0) }
        addView(label("요구 전압·전류 프리셋", 15f, Color.rgb(85,85,85), Gravity.START).apply { setPadding(dp(8), 0, 0, dp(2)) })
        val row = LinearLayout(this@SpecialModuleStatusActivity).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        (1..4).forEach { item -> row.addView(TextView(this@SpecialModuleStatusActivity).apply {
            text = "0 V\n0 A"
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(128,128,128))
            background = getDrawable(R.drawable.original_stop_button)
            layoutParams = LinearLayout.LayoutParams(0, dp(68), 1f).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            setOnClickListener { confirmLocal("프리셋 $item") }
        }) }
        addView(row)
    }

    private fun sourceLocalButton(text: String, click: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(Color.rgb(85,85,85))
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { setMargins(dp(12), dp(6), dp(12), 0) }
        setOnClickListener { click() }
    }

    private fun dischargeRows() = listOf(
        "출력 전압" to "0.0 V", "출력 전류" to "0.0 A", "출력 전력" to "0 W", "최저 전압" to "0.0 V", "최소 전류" to "0.0 A", "최대 전압" to "0.0 V", "최대 전류" to "0.0 A", "BMS 정격 전압" to "0.0 V", "방전량" to "0.0 Ah", "방전 에너지" to "0.0 kWh", "방전 시간" to "00:00:00", "차량 SOC" to "0%", "모듈 온도" to "0°C", "BMS 온도" to "0°C", "내장 배터리" to "0.0V"
    )

    private fun chargingRows() = buildList {
        addAll(listOf(
            "출력 전압" to "0.0 V", "출력 전류" to "0.0 A", "출력 전력" to "0 W", "최저 전압" to "0.0 V", "최소 전류" to "0.0 A", "최대 전압" to "0.0 V", "최대 전류" to "0.0 A", "설정 최저 전압" to "0.0 V", "설정 최소 전류" to "0.0 A", "설정 최대 전압" to "0.0 V", "설정 최대 전류" to "0.0 A", "충전량" to "0 Wh", "충전 시간" to "00:00:00", "차량 SOC" to "0%", "릴레이 상태" to "꺼짐"
        ))
        // `outVolADC` is supplied with source isAdmin state and is not part of
        // the ordinary QDQ status surface.
        if (getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("debug_admin", false)) {
            add("DC 측정 전압" to "0.0 V")
        }
    }

    private fun panel(rows: List<Pair<String, String>>) {
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = getDrawable(R.drawable.original_ble_card); setPadding(dp(1),dp(1),dp(1),dp(1)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(12), 0, dp(12), dp(4)) } }
        rows.forEachIndexed { index, (name, value) ->
            panel.addView(LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14),0,dp(14),0); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(44)); addView(label(name,16f,getColor(R.color.colorText),Gravity.START).apply { layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1f) }); addView(label(value,16f,getColor(R.color.colorMuted),Gravity.END).apply { layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1f) }) })
            if (index != rows.lastIndex) panel.addView(View(this).apply { setBackgroundColor(Color.rgb(221,221,221)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(1)) })
        }
        body.addView(panel)
    }

    private fun control(name: String) = body.addView(label(name,16f,getColor(R.color.colorMuted),Gravity.CENTER).apply {
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(44)).apply { setMargins(dp(12),dp(3),dp(12),0) }
        setOnClickListener {
            when (name) {
                "지난 방전 중지 원인" -> AlertDialog.Builder(this@SpecialModuleStatusActivity).setTitle(name).setMessage("없음").setPositiveButton("확인",null).show()
                "내장 배터리 전압 보정" -> numberInput(name, "3400~5000mV", "3400~5000mV 범위의 숫자를 입력하세요")
                "전압 설정" -> numberInput(name, "전압(V)", "설정 가능한 전압 범위 안의 숫자를 입력하세요")
                "전류 설정" -> numberInput(name, "전류(A)", "설정 가능한 전류 범위 안의 숫자를 입력하세요")
                else -> confirmLocal(name)
            }
        }
    })

    private fun numberInput(title: String, hint: String, message: String) {
        val input = EditText(this).apply { this.hint = hint; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL }
        AlertDialog.Builder(this).setTitle(title).setView(input).setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ -> Toast.makeText(this, "디버그 미리보기: $message (전송 안 함)", Toast.LENGTH_SHORT).show() }.show()
    }

    private fun confirmLocal(name: String) = AlertDialog.Builder(this).setTitle(name)
        .setMessage("$name 동작을 실행할까요?")
        .setNegativeButton("취소", null)
        .setPositiveButton("확인") { _, _ -> Toast.makeText(this, "디버그 미리보기: $name (전송 안 함)", Toast.LENGTH_SHORT).show() }
        .show()

    private fun presetButtons() {
        val row = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; setPadding(dp(12),dp(4),dp(12),dp(4)) }
        (1..4).forEach { item -> row.addView(label("프리셋 $item",15f,getColor(R.color.colorMuted),Gravity.CENTER).apply { background=getDrawable(R.drawable.original_picker); layoutParams=LinearLayout.LayoutParams(0,dp(40),1f).apply { marginEnd=dp(5) }; setOnClickListener { confirmLocal("프리셋 $item") } }) }
        body.addView(row)
    }

    private fun section(value: String) = body.addView(label(value,17f,getColor(R.color.colorText),Gravity.START).apply { setPadding(dp(14),dp(10),dp(14),dp(4)) })
    private fun label(value: String, size: Float, color: Int, gravity: Int) = TextView(this).apply { text=value; textSize=size; setTextColor(color); this.gravity=gravity or Gravity.CENTER_VERTICAL }
    private fun dp(value: Int) = (value*resources.displayMetrics.density).toInt()
    companion object { const val EXTRA_VARIANT = "variant" }
}
