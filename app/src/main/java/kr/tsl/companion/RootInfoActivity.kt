package kr.tsl.companion

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Root pages pages/index/index and pages/my/my reconstructed from the original WXML. */
class RootInfoActivity : AppCompatActivity() {
    /** Original WeChat iconfont, extracted from the bundled mini-program. */
    private val sourceIconFont by lazy { Typeface.createFromAsset(assets, "iconfont.ttf") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_root_info)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.titleText)) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                view.layoutParams = this
            }
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.navigationInsetFill)) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                height = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                view.layoutParams = this
            }
            insets
        }
        val page = intent.getStringExtra(EXTRA_PAGE) ?: STATUS
        val previewHardware = getSharedPreferences("original_a3_profile", MODE_PRIVATE).getInt("debug_hardware", 6)
        if (page == STATUS && (previewHardware == SpecialModuleSettingsActivity.FDQ || previewHardware == SpecialModuleSettingsActivity.QDQ)) {
            startActivity(Intent(this, SpecialModuleStatusActivity::class.java)
                .putExtra(SpecialModuleStatusActivity.EXTRA_VARIANT, previewHardware))
            finish()
            return
        }
        // The source mini-program keeps its navigation title fixed while the
        // Bluetooth state changes inside the page content.
        findViewById<TextView>(R.id.titleText).text = "TSL 전자 모듈"
        val frame = findViewById<FrameLayout>(R.id.contentFrame)
        if (page == STATUS) makeStatus(frame) else makeSourceMy(frame)
        findViewById<View>(R.id.bleTab).setOnClickListener { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)) }
        findViewById<View>(R.id.settingsTab).setOnClickListener { startActivity(Intent(this, SettingsDetailActivity::class.java)) }
        findViewById<View>(R.id.statusTab).setOnClickListener { if (page != STATUS) recreateAs(STATUS) }
        findViewById<View>(R.id.myTab).setOnClickListener { if (page != MY) recreateAs(MY) }
        if (page == STATUS) activateStatus() else activateMy()
    }

    private fun recreateAs(page: String) = startActivity(Intent(this, RootInfoActivity::class.java).putExtra(EXTRA_PAGE, page).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))

    private fun activateStatus() {
        findViewById<android.widget.ImageView>(R.id.statusIcon).setImageResource(R.drawable.index_select)
        findViewById<TextView>(R.id.statusLabel).setTextColor(getColor(R.color.colorPrimary))
    }
    private fun activateMy() {
        findViewById<android.widget.ImageView>(R.id.myIcon).setImageResource(R.drawable.my_select)
        findViewById<TextView>(R.id.myLabel).setTextColor(getColor(R.color.colorPrimary))
    }

    private fun makeStatus(frame: FrameLayout) {
        val previewHardware = getSharedPreferences("original_a3_profile", MODE_PRIVATE).getInt("debug_hardware", 6)
        if (!getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("debug_connection", false)) {
            // The source index tab is not blank while BLE is disconnected.  It
            // keeps the same centered connection notice used by the source
            // settings tab, at the same measured top gap and row height.
            frame.addView(disconnectedSourceNotice(), FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            return
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_status_background)
            // The normal index outer container uses `.topcss { margin:.5em }`.
            // Keep the card's 8dp top margin as the only top offset.
            setPadding(dp(8), 0, dp(8), dp(8))
        }
        val generalHardware = previewHardware in intArrayOf(3, 5, 6, 7, 8, 19)
        if (generalHardware) {
        // `components/page_fdq_index/fdq.wxml` owns the output/BMS dashboard.
        // Hardware 3/5/6/7/8/19 instead begins directly with the index control groups.
        body.addView(settingPanel())
        // Both blocks are conditional in the source: the wheel is shown only
        // while the vehicle is on, and the countdown only while AP assist is on.
        if (getSharedPreferences("original_a3_profile", MODE_PRIVATE).getBoolean("quick_ap_assist", false)) {
            body.addView(countdownPanel())
        }
        } else {
            body.addView(hardwareStatusPanel(previewHardware))
        }
        frame.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(body)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun disconnectedSourceNotice() = FrameLayout(this).apply {
        setBackgroundColor(Color.WHITE)
        addView(TextView(this@RootInfoActivity).apply {
            text = "먼저 블루투스를 연결하세요"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(135, 135, 135))
            background = getDrawable(R.drawable.original_picker)
        }, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(52),
            Gravity.TOP
        ).apply {
            setMargins(dp(8), dp(11), dp(8), 0)
        })
    }

    /** Source index WXML has dedicated branches for SIM (4/10), WL4 RGB (9), and BLE-key hardware (20). */
    private fun hardwareStatusPanel(hardware: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        clipToOutline = true
        setPadding(dp(1), dp(1), dp(1), dp(1))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        fun row(label: String, control: View, helpId: String? = null) = LinearLayout(this@RootInfoActivity).apply {
            gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), 0, dp(10), 0); setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { bottomMargin = dp(1) }
            addView(LinearLayout(this@RootInfoActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(this@RootInfoActivity).apply { text = label; textSize = 16f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                if (helpId != null) addView(sourceHelpIcon(helpId))
            })
            addView(control)
        }
        fun sourceValue(value: String) = TextView(this@RootInfoActivity).apply {
            text = value; textSize = 15f; gravity = Gravity.CENTER; setTextColor(getColor(R.color.colorPrimary))
            background = getDrawable(R.drawable.original_picker); layoutParams = LinearLayout.LayoutParams(dp(158), dp(36))
        }
        when (hardware) {
            // The source `pages/index/index.wxml` binds only the first switch.
            // `SIM 카드 전원` carries the source value but is rendered with
            // `disabled="true"`, so it must remain visibly read-only here too.
            4, 10 -> {
                addView(row("SIM 카드 스위치", quickSwitch("sim_on_off", prefs), "sim_on_off"))
                addView(row("SIM 카드 전원", quickSwitch("sim_power", prefs, enabled = false), "sim_power"))
                // The following voltage row is behind `isAdmin` in the original WXML.
                if (prefs.getBoolean("debug_admin", false)) {
                    addView(row("배터리 전압", sourceValue("0.000 V"), "power_voltage"))
                }
            }
            9 -> {
                addView(row("WL4 앰비언트 라이트 밝기", sourceValue("0 %")))
                addView(row("WL4 앰비언트 라이트 색상", sourceValue("#EEEEEE")))
            }
            20 -> addView(TextView(this@RootInfoActivity).apply {
                text = "블루투스 버튼 모드는 설정 탭에서 관리합니다."
                textSize = 17f
                gravity = Gravity.CENTER
                setTextColor(getColor(R.color.colorSourceHint))
                setPadding(dp(12), dp(28), dp(12), dp(28))
            })
            else -> addView(row("모듈 상태", sourceValue("대기")))
        }
    }

    private fun outputMeter(value: String, unit: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        background = getDrawable(R.drawable.source_status_meter)
        layoutParams = LinearLayout.LayoutParams(0, dp(132), 1f).apply { setMargins(dp(4), dp(2), dp(4), dp(2)) }
        addView(TextView(this@RootInfoActivity).apply { text = value; textSize = 30f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
        addView(TextView(this@RootInfoActivity).apply { text = unit; textSize = 13f; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
    }

    private fun sourcePanel(title: String) = LinearLayout(this).apply {
        gravity = Gravity.CENTER
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { topMargin = dp(4) }
        addView(TextView(this@RootInfoActivity).apply { text = title; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.rgb(246, 147, 31)) })
    }

    private fun metricPanel(title: String, values: List<Pair<String, String>>) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(8), dp(7), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        addView(TextView(this@RootInfoActivity).apply { text = title; textSize = 15f; setTextColor(Color.rgb(85, 85, 85)); setPadding(dp(8), 0, 0, dp(2)) })
        values.chunked(2).forEach { pair ->
            val row = LinearLayout(this@RootInfoActivity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
            pair.forEach { (value, label) -> row.addView(metricCell(value, label)) }
            if (pair.size == 1) row.addView(Space(this@RootInfoActivity), LinearLayout.LayoutParams(0, dp(58), 1f))
            addView(row)
        }
    }

    private fun metricCell(value: String, label: String) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(0, dp(58), 1f)
        addView(TextView(this@RootInfoActivity).apply { text = value; textSize = 17f; gravity = Gravity.CENTER; setTextColor(Color.rgb(246, 147, 31)) })
        addView(TextView(this@RootInfoActivity).apply { text = label; textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.rgb(85, 85, 85)) })
    }

    private fun showSourceHelp(id: String) {
        val entry = SourceHelp.status[id] ?: return
        AlertDialog.Builder(this)
            .setTitle(entry.title)
            .setMessage(entry.body)
            .setPositiveButton("확인", null)
            .show()
    }

    private fun sourceHelpIcon(id: String) = TextView(this).apply {
        text = "?"
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        background = getDrawable(R.drawable.original_help_circle)
        contentDescription = "${SourceHelp.status[id]?.title ?: ""} 도움말"
        layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { marginEnd = dp(8) }
        setOnClickListener { showSourceHelp(id) }
    }

    private fun settingPanel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        clipToOutline = true
        setPadding(dp(1), dp(1), dp(1), dp(1))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        fun quickRow(label: String, right: View, helpId: String? = null) = LinearLayout(this@RootInfoActivity).apply {
            gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), 0, dp(10), 0); setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)).apply { bottomMargin = dp(1) }
            addView(LinearLayout(this@RootInfoActivity).apply {
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(this@RootInfoActivity).apply { text = label; textSize = 16f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                if (helpId != null) addView(sourceHelpIcon(helpId))
            })
            addView(right)
        }
        addView(quickRow("차량 유형", sourceStatusValue("인식 안 됨"), "vehicle_type"))
        addView(quickRow("계기판 자동 열기", quickSwitch("quick_auto_gauge", prefs), "auto_gauge"))
        addView(quickRow("계기판", TextView(this@RootInfoActivity).apply { text = "계기판"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(getColor(R.color.colorPrimary)); background = getDrawable(R.drawable.original_picker); layoutParams = LinearLayout.LayoutParams(dp(118), dp(36)); setOnClickListener { startActivity(Intent(this@RootInfoActivity, GaugeActivity::class.java)) }; setOnLongClickListener { startActivity(Intent(this@RootInfoActivity, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, OriginalFeatureActivity.GAUGE)); true } }))
        listOf(
            Triple("차량 AP 상태", "quick_vehicle_ap", "vehicle_ap"), Triple("AP 보조 주행 상태", "quick_ap_assist", "ap_assist"),
            Triple("AP 복구 상태", "quick_ap_restore", "ap_recovery"), Triple("프리컨디셔닝", "quick_battery_heat", "battery_heat"),
            Triple("충전구 커버", "quick_charge_door", "charge_door"), Triple("펄스 경적", "quick_pulse_horn", "pulse_horn")
        ).forEach { (label, key, helpId) -> addView(quickRow(label, quickSwitch(key, prefs), helpId)) }
        listOf(
            Triple("하이빔 플래시", "quick_high_beam", "pulse_high_beam"), Triple("전면 안개등 점멸", "quick_front_fog_flash", "pulse_front_fog"), Triple("전면 안개등 자동", "quick_front_fog_pilot", "pilot_front_fog"),
            Triple("후면 안개등 점멸", "quick_rear_fog_flash", "pulse_rear_fog"), Triple("후면 안개등 자동", "quick_rear_fog_pilot", "pilot_rear_fog"), Triple("스포츠 모드", "quick_sport", "sport"),
            Triple("후면 모터 끄기", "quick_rear_motor", "motor_off"), Triple("전면 모터 끄기", "quick_front_motor", "motor_off"), Triple("ESP 끄기 (드리프트 모드)", "quick_esp", "esp_off"),
            Triple("운전석 마사지", "quick_driver_massage", "driver_massage"), Triple("조수석 마사지", "quick_passenger_massage", "passenger_massage")
        ).forEach { (label, key, helpId) -> addView(quickRow(label, quickSwitch(key, prefs), helpId)) }
        addView(sourceControlPanel("운전석 시트", listOf("↑" to "앞으로", "↓" to "뒤로", "←" to "왼쪽", "→" to "오른쪽"), "driver_seat"))
        addView(sourceControlPanel("운전석 메모리", listOf("캠핑" to "캠핑", "여왕" to "여왕", "1" to "메모리 1", "2" to "메모리 2", "3" to "메모리 3"), "seat_memory"))
        addView(sourceControlPanel("조수석 시트", listOf("↑" to "앞으로", "↓" to "뒤로", "←" to "왼쪽", "→" to "오른쪽"), "passenger_seat"))
        addView(sourceControlPanel("조수석 메모리", listOf("캠핑" to "캠핑", "여왕" to "여왕", "1" to "메모리 1", "2" to "메모리 2", "3" to "메모리 3"), "seat_memory"))
        addView(sourceControlPanel("도어 열기", listOf("좌앞" to "왼쪽 앞문", "우앞" to "오른쪽 앞문", "좌뒤" to "왼쪽 뒷문", "우뒤" to "오른쪽 뒷문"), "doors"))
        addView(sourceControlPanel("제어", listOf("앞트렁크" to "앞트렁크", "트렁크" to "뒷트렁크", "충전구" to "충전 포트", "미러" to "사이드미러", "전원" to "전원 끄기", "잠금해제" to "차량 잠금 해제", "잠금" to "차량 잠금"), "other_controls"))
        when (prefs.getInt("debug_hardware", 6)) {
            4, 10 -> {
                addView(quickRow("SIM 카드 스위치", quickSwitch("sim_on_off", prefs), "sim_on_off"))
                addView(quickRow("SIM 카드 전원", sourceStatusValue("차단됨"), "sim_power"))
                if (prefs.getBoolean("debug_admin", false)) {
                    addView(quickRow("배터리 전압", sourceStatusValue("0.000 V"), "power_voltage"))
                }
            }
            9 -> {
                addView(quickRow("앰비언트 라이트 밝기", sourceStatusValue("0 %")))
                addView(quickRow("앰비언트 라이트 색상", sourceStatusValue("#EEEEEE")))
            }
        }
    }

    private fun sourceControlPanel(title: String, actions: List<Pair<String, String>>, helpId: String? = null) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(8), dp(7), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        addView(LinearLayout(this@RootInfoActivity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, dp(0), dp(6))
            addView(TextView(this@RootInfoActivity).apply { text = title; textSize = 16f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            if (helpId != null) addView(sourceHelpIcon(helpId))
        })
        actions.chunked(4).forEach { group ->
            addView(LinearLayout(this@RootInfoActivity).apply {
                gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL
                group.forEach { (caption, description) ->
                    addView(TextView(this@RootInfoActivity).apply {
                        text = caption; textSize = if (caption.length > 3) 13f else 17f; gravity = Gravity.CENTER
                        setTextColor(Color.rgb(85,85,85)); background = getDrawable(R.drawable.original_picker)
                        contentDescription = description
                        layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) }
                        // The source page sends a momentary command and does not leave an
                        // Android toast over the control panel.  Keep the local preview
                        // transport-free, but retain the same pressed affordance.
                        isClickable = true
                        setOnTouchListener { view, event ->
                            when (event.actionMasked) {
                                MotionEvent.ACTION_DOWN -> view.alpha = 0.58f
                                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.alpha = 1f
                            }
                            false
                        }
                        setOnClickListener { /* local preview: intentionally no transport or overlay */ }
                    })
                }
                repeat(4 - group.size) { addView(Space(this@RootInfoActivity), LinearLayout.LayoutParams(0, dp(42), 1f)) }
            })
        }
    }

    private fun sourceStatusValue(value: String) = TextView(this).apply {
        text = value; textSize = 15f; gravity = Gravity.CENTER; setTextColor(getColor(R.color.colorPrimary))
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(dp(158), dp(36))
    }

    /** Source `help_simulate`: the old TSL hardware's left-scroll-wheel command pad. */
    private fun simulatedWheelPanel() = sourceControlPanel(
        "휠 조작 시뮬레이션",
        listOf("↑" to "위", "↓" to "아래", "←" to "왼쪽", "→" to "오른쪽", "확인" to "확인"),
        "simulate"
    )

    /** Source only exposes this while AP assistance is enabled. */
    private fun countdownPanel() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = getDrawable(R.drawable.source_status_panel)
        setPadding(dp(8), dp(7), dp(8), dp(8))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) }
        addView(LinearLayout(this@RootInfoActivity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), 0, 0, dp(4))
            addView(TextView(this@RootInfoActivity).apply { text = "다음 자동 조작"; textSize = 16f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            addView(sourceHelpIcon("countdown"))
        })
        addView(TextView(this@RootInfoActivity).apply {
            text = "00:00.0"; textSize = 46f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(246,147,31)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(118))
        })
    }

    private fun quickSwitch(
        key: String,
        prefs: android.content.SharedPreferences,
        enabled: Boolean = true
    ) = android.widget.Switch(this).apply {
        val active = getColor(R.color.colorPrimary)
        val inactive = getColor(R.color.colorSourceDivider)
        isChecked = prefs.getBoolean(key, false)
        isEnabled = enabled
        contentDescription = key
        layoutParams = LinearLayout.LayoutParams(dp(64), dp(42))
        thumbTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(active, getColor(R.color.colorWhite))
        )
        trackTintList = ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
            intArrayOf(Color.argb(150, Color.red(active), Color.green(active), Color.blue(active)), inactive)
        )
        setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean(key, checked).apply() }
    }

    private fun makeSourceMy(frame: FrameLayout) {
        val profile = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        // The original `pages/my/my` keeps the information area empty until a
        // module is connected.  The rows below are its connected-state view.
        if (!profile.getBoolean("debug_connection", false)) {
            frame.addView(FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            return
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(241, 241, 241))
            setPadding(0, 0, 0, 0)
        }
        body.addView(sourceMyRow("\uE6C5", Color.rgb(246, 147, 31), "기기 이름", "- - - -").apply {
            setOnLongClickListener { startActivity(Intent(this@RootInfoActivity, DebugActivity::class.java)); true }
        })
        body.addView(sourceMyRow("\uE64D", Color.rgb(246, 147, 31), "기기 ID", "- - - -"))
        body.addView(sourceMyRow("\uE6B6", Color.rgb(246, 147, 31), "기기 MAC", "- - - -"))
        // VIN and authorization time are conditional in the source WXML.
        (profile.getString("debug_vin", "") ?: "").takeIf { it.isNotBlank() }?.let {
            body.addView(sourceMyRow("\uE60E", Color.rgb(246, 147, 31), "차량 VIN", it))
        }
        (profile.getString("debug_auth_time", "") ?: "").takeIf { it.isNotBlank() && it != "0000-00-00 00:00:00" }?.let {
            body.addView(sourceMyRow("\uE61E", Color.rgb(92, 190, 142), "활성화 시간", it))
        }
        // Source `bt_on` means administrator access or an available BOOT update.
        if (profile.getBoolean("debug_admin", false) || profile.getBoolean("debug_boot_update", false)) body.addView(sourceMyBootRow())
        body.addView(sourceMyFirmwareRow())
        body.addView(sourceMyRow("\uE63E", Color.rgb(92, 190, 142), "APP 업데이트 날짜", "2026-03-12"))
        body.addView(Space(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)))
        // `reboot` and `clear` are outside the source isAdmin block.
        if (profile.getBoolean("debug_admin", false)) {
            body.addView(sourceMyAction("\uE618", Color.rgb(0, 150, 221), "블루투스 페어링") {
                startActivity(Intent(this@RootInfoActivity, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, OriginalFeatureActivity.BLE_HOST))
            })
        }
        body.addView(sourceMyAction("\uE652", Color.rgb(0, 150, 221), "모듈 재부팅") {
            confirm("모듈 재부팅", "모듈을 재부팅할까요?") { Toast.makeText(this, "디버그 모드: 재시작 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show() }
        })
        body.addView(sourceMyAction("\uE61F", Color.rgb(246, 147, 31), "캐시 삭제") {
            confirm("캐시 삭제", "정말 APP 캐시를 지울까요?") {
                profile.edit().clear().apply()
                Toast.makeText(this, "캐시 삭제 완료", Toast.LENGTH_SHORT).show()
            }
        })
        // The remaining service/warehouse operations are a second source isAdmin block.
        if (profile.getBoolean("debug_admin", false)) {
            body.addView(Space(this), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(10)))
            body.addView(sourceMyAction("\uE64D", Color.rgb(0, 150, 221), "기기 조회") {
                choose("기기 조회", arrayOf("연결된 기기 없음"))
            })
            if (profile.getInt("debug_admin_level", 1) == 2) {
                body.addView(sourceMyAction("\uE697", Color.rgb(136, 136, 136), "기기 차단") {
                    choose("기기 차단", arrayOf("등록된 기기 없음"))
                })
            }
            body.addView(sourceMyAction("\uE697", Color.rgb(0, 150, 221), "기기 차단 해제") {
                choose("기기 차단 해제", arrayOf("해제할 기기가 없습니다"))
            })
            body.addView(sourceMyAction("\uE69A", Color.rgb(0, 150, 221), "재고 등록·연결 해제") {
                confirm("재고 등록·연결 해제", "현재 기기 연결을 해제할까요?") { Toast.makeText(this, "디버그 모드: 기기 상태를 변경하지 않았습니다", Toast.LENGTH_SHORT).show() }
            })
            body.addView(sourceMyAction("\uE60F", Color.rgb(246, 147, 31), "서버 설정") {
                showServerDomainInput(profile)
            })
            body.addView(sourceMyAction("\uE69A", Color.rgb(246, 147, 31), "모듈 재고 등록") {
                confirm("모듈 재고 등록", "현재 모듈을 재고 등록할까요?") { Toast.makeText(this, "디버그 모드: 재고 등록 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show() }
            })
            body.addView(sourceMyAction("\uE601", Color.rgb(0, 150, 221), "기기 활성화") {
                confirm("기기 활성화", "현재 기기를 활성화할까요?") { Toast.makeText(this, "디버그 모드: 활성화 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show() }
            })
        }
        normalizeSourceMyPanel(body)
        frame.addView(ScrollView(this).apply {
            setBackgroundColor(Color.rgb(241, 241, 241))
            addView(body)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun sourceMyRow(icon: String, iconColor: Int, label: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(16), 0, dp(16), 0)
        // The source mini-program uses a compact 100rpx information row.
        // 50dp matches its measured height on the reference 1080px surface.
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { bottomMargin = dp(1) }
        addView(TextView(this@RootInfoActivity).apply { text = icon; typeface = sourceIconFont; textSize = 25f; gravity = Gravity.CENTER; setTextColor(iconColor); layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT) })
        addView(TextView(this@RootInfoActivity).apply { text = label; textSize = 20f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        addView(TextView(this@RootInfoActivity).apply { text = value; textSize = 16f; setTextColor(Color.rgb(135,135,135)); gravity = Gravity.END })
    }

    private fun sourceMyFirmwareRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(16), 0, dp(16), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { bottomMargin = dp(1) }
        addView(TextView(this@RootInfoActivity).apply { text = "\uE607"; typeface = sourceIconFont; textSize = 27f; gravity = Gravity.CENTER; setTextColor(Color.rgb(92,190,142)); layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT) })
        addView(TextView(this@RootInfoActivity).apply { text = "펌웨어 버전"; textSize = 20f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        addView(TextView(this@RootInfoActivity).apply { text = "?"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); background = getDrawable(R.drawable.original_help_circle); layoutParams = LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(9) } })
        addView(TextView(this@RootInfoActivity).apply { text = "최신: - - - -\n현재: - - - -"; textSize = 15f; setTextColor(Color.rgb(92,190,142)); gravity = Gravity.CENTER_VERTICAL })
    }

    /** Separate source BOOT-version row rendered whenever Bluetooth is connected. */
    private fun sourceMyBootRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(16), 0, dp(16), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { bottomMargin = dp(1) }
        addView(TextView(this@RootInfoActivity).apply { text = "\uE607"; typeface = sourceIconFont; textSize = 27f; gravity = Gravity.CENTER; setTextColor(Color.rgb(1,143,224)); layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT) })
        addView(TextView(this@RootInfoActivity).apply { text = "BOOT 버전"; textSize = 20f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        addView(TextView(this@RootInfoActivity).apply { text = "최신: - - - -\n현재: - - - -"; textSize = 15f; setTextColor(Color.rgb(92,190,142)); gravity = Gravity.CENTER_VERTICAL })
    }

    private fun sourceMyAction(icon: String, iconColor: Int, label: String, action: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.WHITE)
        setPadding(dp(16), 0, dp(18), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply { bottomMargin = dp(1) }
        addView(TextView(this@RootInfoActivity).apply { text = icon; typeface = sourceIconFont; textSize = 28f; gravity = Gravity.CENTER; setTextColor(iconColor); layoutParams = LinearLayout.LayoutParams(dp(48), ViewGroup.LayoutParams.MATCH_PARENT) })
        addView(TextView(this@RootInfoActivity).apply { text = label; textSize = 20f; setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        addView(TextView(this@RootInfoActivity).apply { text = "›"; textSize = 30f; setTextColor(Color.rgb(135,135,135)); gravity = Gravity.CENTER })
        setOnClickListener { action() }
    }

    /**
     * Source `pages/my/my.wxss` uses one `.tp` panel: a 0.5em vertical margin,
     * 2.8em rows, and inset `.pl` dividers.  Keep action and information rows
     * in the same panel; the source WXML does not insert section gaps here.
     */
    private fun normalizeSourceMyPanel(body: LinearLayout) {
        val rows = (0 until body.childCount)
            .map { body.getChildAt(it) }
            .filterNot { it is Space }
        body.removeAllViews()
        body.setPadding(0, 0, 0, 0)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(9)
                bottomMargin = dp(9)
            }
        }
        rows.forEachIndexed { index, row ->
            if (index > 0) panel.addView(sourceMyDivider())
            panel.addView(row, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)))
        }
        body.addView(panel)
    }

    private fun sourceMyDivider() = View(this).apply {
        setBackgroundColor(Color.rgb(221, 221, 221))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply {
            marginStart = dp(16)
            marginEnd = dp(16)
        }
    }

    private fun makeMy(frame: FrameLayout) {
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(241,241,241)); setPadding(0, dp(10), 0, 0) }
        body.addView(infoRow("기기 이름", "연결된 모듈 없음").apply {
            setOnLongClickListener { startActivity(Intent(this@RootInfoActivity, DebugActivity::class.java)); true }
        })
        listOf("기기 ID" to "-", "기기 MAC" to "-", "차량 VIN" to "-", "활성화 시간" to "연결 후 확인").forEach { (name, value) -> body.addView(infoRow(name, value)) }
        body.addView(infoRow("BOOT 버전", "최신: -   현재: -"))
        body.addView(infoRow("펌웨어 버전", "최신: -   현재: -"))
        body.addView(infoRow("APP 업데이트 날짜", "2026-03-12"))
        body.addView(myAction("블루투스 페어링") {
            startActivity(Intent(this@RootInfoActivity, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, OriginalFeatureActivity.BLE_HOST))
        })
        body.addView(myAction("모듈 재부팅") {
            confirm("모듈 재부팅", "모듈을 재부팅할까요?") { Toast.makeText(this, "재시작 요청을 보냈습니다", Toast.LENGTH_SHORT).show() }
        })
        body.addView(myAction("캐시 삭제") {
            confirm("캐시 삭제", "정말 APP 캐시를 지울까요?") {
                getSharedPreferences("original_a3_profile", MODE_PRIVATE).edit().clear().apply()
                Toast.makeText(this, "캐시를 비웠습니다", Toast.LENGTH_SHORT).show()
            }
        })
        body.addView(myAction("기기 조회") { choose("기기 조회", arrayOf("연결된 기기 없음")) })
        body.addView(myAction("기기 차단") { choose("기기 차단", arrayOf("등록된 기기 없음")) })
        body.addView(myAction("기기 차단 해제") { choose("기기 차단 해제", arrayOf("해제할 기기가 없습니다")) })
        body.addView(myAction("재고 등록·연결 해제") { confirm("재고 등록·연결 해제", "현재 기기 연결을 해제할까요?") { Toast.makeText(this, "디버그 모드: 기기 상태를 변경하지 않았습니다", Toast.LENGTH_SHORT).show() } })
        body.addView(myAction("서버 설정") {
            startActivity(Intent(this@RootInfoActivity, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, OriginalFeatureActivity.BLE_HOST))
        })
        body.addView(myAction("모듈 입고") { confirm("모듈 입고", "현재 모듈을 입고 처리할까요?") { Toast.makeText(this, "디버그 모드: 입고 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show() } })
        body.addView(myAction("기기 활성화") { confirm("기기 활성화", "현재 기기를 활성화할까요?") { Toast.makeText(this, "디버그 모드: 활성화 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show() } })
        frame.addView(ScrollView(this).apply {
            setBackgroundColor(Color.rgb(241, 241, 241))
            addView(body)
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    private fun infoRow(name: String, value: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.WHITE); setPadding(dp(16), 0, dp(16), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { bottomMargin = dp(1) }
        addView(TextView(this@RootInfoActivity).apply { text = name; textSize = 16f; setTextColor(getColor(R.color.colorText)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        addView(TextView(this@RootInfoActivity).apply { text = value; textSize = 15f; setTextColor(getColor(R.color.colorMuted)) })
    }

    private fun myAction(label: String, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 16f
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), 0, dp(16), 0)
        setTextColor(getColor(R.color.colorText))
        setBackgroundColor(Color.WHITE)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54)).apply { bottomMargin = dp(1) }
        setOnClickListener { action() }
    }

    private fun confirm(title: String, message: String, accept: () -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("취소", null).setPositiveButton("확인") { _, _ -> accept() }.show()
    }

    private fun choose(title: String, items: Array<String>) {
        AlertDialog.Builder(this).setTitle(title).setItems(items, null).show()
    }

    /** Source `hostset`: retain the local domain field without contacting that server. */
    private fun showServerDomainInput(profile: android.content.SharedPreferences) {
        val field = EditText(this).apply {
            hint = "서버 도메인"
            setText(profile.getString("server_domain", "") ?: "")
            setSingleLine(true)
            setSelectAllOnFocus(false)
            setPadding(dp(24), 0, dp(24), 0)
        }
        AlertDialog.Builder(this)
            .setTitle("서버 도메인")
            .setView(field)
            .setNegativeButton("취소", null)
            .setPositiveButton("저장") { _, _ ->
                val domain = field.text.toString().trim()
                if (domain.isEmpty()) {
                    profile.edit().remove("server_domain").apply()
                } else {
                    profile.edit().putString("server_domain", domain).apply()
                    Toast.makeText(this, "도메인을 저장했습니다", Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    companion object { const val EXTRA_PAGE = "page"; const val STATUS = "status"; const val MY = "my" }
}
