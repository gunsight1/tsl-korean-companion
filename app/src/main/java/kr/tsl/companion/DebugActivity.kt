package kr.tsl.companion

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.core.view.WindowCompat

/** Layout matched to pages/debug/debug: fixed RX strip, log body, fixed TX strip. */
class DebugActivity : AppCompatActivity() {
    private lateinit var log: TextView
    private var index = 0
    private var paused = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(makePage())
        append("0. 0x0000, 00 00 00 00 00 00 00 00, 0ms")
    }

    private fun makePage() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(getColor(R.color.colorPrimary))
        addView(TextView(this@DebugActivity).apply {
            text = "‹   데이터 디버그 모드"
            textSize = 18f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)
            setTextColor(Color.WHITE)
            setBackgroundColor(getColor(R.color.colorPrimary))
            setOnClickListener { finish() }
            setOnLongClickListener { showHardwarePreviewPicker(); true }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
        })
        addView(FrameLayout(this@DebugActivity).apply {
            setBackgroundColor(Color.WHITE)
            addView(rxStrip().apply { layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.TOP) })
            addView(ScrollView(this@DebugActivity).apply {
                setBackgroundColor(Color.WHITE)
                log = TextView(this@DebugActivity).apply {
                    textSize = 13f
                    setTextColor(Color.rgb(68, 68, 68))
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    typeface = android.graphics.Typeface.MONOSPACE
                }
                addView(log)
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    topMargin = dp(56); bottomMargin = dp(56)
                }
            })
            addView(txStrip().apply { layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56), Gravity.BOTTOM) })
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        })
    }

    private fun rxStrip() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(6), dp(10), dp(5))
        setBackgroundColor(Color.rgb(244, 244, 244))
        addView(entry("데이터 ID", Color.rgb(85, 85, 85)).apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) })
        addView(button("비우기", Color.rgb(1, 143, 224)) { log.text = "" })
        addView(button("일시정지", Color.rgb(246, 147, 31)) { paused = !paused })
        addView(button("수신") { append("${++index}. 0x07DF, 02 01 00 00 00 00 00 00, 20ms") })
    }

    private fun txStrip() = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), dp(6), dp(10), dp(5))
        setBackgroundColor(Color.rgb(244, 244, 244))
        addView(entry("데이터 ID와 데이터는 쉼표로 구분", Color.rgb(92, 190, 142)).apply { layoutParams = LinearLayout.LayoutParams(0, dp(38), 1f) })
        addView(button("전송") { append("${++index}. 0x0123, 01 02 03, 전송") })
    }

    private fun entry(hint: String, color: Int) = EditText(this).apply {
        this.hint = hint; textSize = 14f; setHintTextColor(color); setTextColor(Color.rgb(68, 68, 68))
        inputType = InputType.TYPE_CLASS_TEXT; setSingleLine(); setPadding(dp(8), 0, dp(8), 0)
        setBackgroundColor(Color.WHITE)
    }

    private fun button(text: String, textColor: Int = Color.rgb(68, 68, 68), click: (Button) -> Unit) = Button(this).apply {
        this.text = text; textSize = 12f; setTextColor(textColor); setPadding(dp(4), 0, dp(4), 0)
        setOnClickListener { click(this) }
        layoutParams = LinearLayout.LayoutParams(dp(56), dp(38)).apply { marginStart = dp(5) }
    }

    private fun append(line: String) { if (!paused) log.append("$line\n") }

    /** Debug-only entry: lets the emulator review every hardware branch found in the source. */
    private fun showHardwarePreviewPicker() {
        val values = intArrayOf(3, 4, 5, 6, 7, 8, 9, 10, SpecialModuleSettingsActivity.FDQ, SpecialModuleSettingsActivity.QDQ, 19, 20)
        val current = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("debug_hardware", 6)
        val checked = values.indexOf(current).coerceAtLeast(0)
        val allLabels = arrayOf(
            "일반 TSL 휠 제어(3)", "SIM 모듈(4)", "일반 TSL 휠 제어(5)", "일반 TSL 휠 제어(6)",
            "일반 TSL 휠 제어(7)", "일반 TSL 휠 제어(8)", "WL4 앰비언트 라이트 상태(9)", "SIM 모듈(10)",
            "방전 모듈 설정 미리보기", "충전 모듈 설정 미리보기", "일반 TSL 휠 제어(19)", "블루투스 버튼 모듈(20)"
        )
        AlertDialog.Builder(this)
            .setTitle("하드웨어 설정 미리보기")
            .setSingleChoiceItems(allLabels, checked) { dialog, which ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("debug_hardware", values[which]).apply()
                append("${++index}. 하드웨어 미리보기: ${allLabels[which]}")
                dialog.dismiss()
            }
            .setNeutralButton("권한 미리보기") { _, _ -> showSourceAccessPreview() }
            .setNegativeButton("취소", null)
            .setPositiveButton("계기판 신호") { _, _ -> showGaugeSignalPreview() }
            .show()
    }

    /** Local-only visual test of decoded gauge bits. No BLE or CAN transport is used. */
    private fun showGaugeSignalPreview() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val turn = prefs.getInt("gauge_preview_turn", 0)
        val states = booleanArrayOf(
            turn and 1 != 0,
            turn and 2 != 0,
            prefs.getInt("gauge_gaugeTurnSignalStyle", 0) == 1,
            prefs.getInt("gauge_preview_auto_pilot", 0) in 1..2,
            prefs.getBoolean("gauge_preview_brake_light", false),
            prefs.getBoolean("gauge_preview_hands_on", false),
            prefs.getInt("gauge_gaugeRainbow", 0) == 1,
            prefs.getInt("gauge_preview_battery_heat", 0) == 1,
            prefs.getBoolean("gauge_preview_sport", false),
            prefs.getInt("gauge_preview_door", 0) and 1 != 0,
            prefs.getInt("gauge_preview_door", 0) and 4 != 0,
            prefs.getInt("gauge_preview_door", 0) and 2 != 0,
            prefs.getInt("gauge_preview_door", 0) and 8 != 0,
            prefs.getInt("gauge_preview_light", 0) and 4 != 0,
            prefs.getInt("gauge_preview_light", 0) and 2 != 0,
            prefs.getInt("gauge_preview_light", 0) and 1 != 0,
            prefs.getBoolean("gauge_preview_frunk_open", false),
            prefs.getBoolean("gauge_preview_trunk_open", false)
        )
        AlertDialog.Builder(this)
            .setTitle("계기판 신호 미리보기")
            .setMultiChoiceItems(arrayOf("왼쪽 방향지시등", "오른쪽 방향지시등", "화살표 표시", "AP 상태", "브레이크등", "핸즈온 알림", "AP 레인보우 로드", "배터리 예열", "스포츠 모드", "왼쪽 앞문", "오른쪽 앞문", "왼쪽 뒷문", "오른쪽 뒷문", "차폭등", "하향등", "상향등", "앞트렁크 열림", "후트렁크 열림"), states) { _, which, checked -> states[which] = checked }
            .setNegativeButton("취소", null)
            .setPositiveButton("적용") { _, _ ->
                val nextTurn = (if (states[0]) 1 else 0) or (if (states[1]) 2 else 0)
                val nextDoor = (if (states[9]) 1 else 0) or (if (states[10]) 4 else 0) or (if (states[11]) 2 else 0) or (if (states[12]) 8 else 0)
                val nextLight = (if (states[13]) 4 else 0) or (if (states[14]) 2 else 0) or (if (states[15]) 1 else 0)
                prefs.edit()
                    .putInt("gauge_preview_turn", nextTurn)
                    .putInt("gauge_gaugeTurnSignalStyle", if (states[2]) 1 else 0)
                    .putInt("gauge_preview_auto_pilot", if (states[3]) 1 else 0)
                    .putBoolean("gauge_preview_brake_light", states[4])
                    .putBoolean("gauge_preview_hands_on", states[5])
                    .putInt("gauge_gaugeRainbow", if (states[6]) 1 else 0)
                    .putInt("gauge_preview_battery_heat", if (states[7]) 1 else 0)
                    .putBoolean("gauge_preview_sport", states[8])
                    .putInt("gauge_preview_door", nextDoor)
                    .putInt("gauge_preview_light", nextLight)
                    .putBoolean("gauge_preview_frunk_open", states[16])
                    .putBoolean("gauge_preview_trunk_open", states[17])
                    .apply()
                append("${++index}. 계기판 신호 미리보기: turn=$nextTurn, AP=${states[3]}, brake=${states[4]}, hands=${states[5]}")
            }
            .show()
    }

    /** Internal QA only: mirrors source `isAdmin`/`showTest` without exposing either in normal use. */
    private fun showSourceAccessPreview() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val states = booleanArrayOf(
            prefs.getBoolean("debug_admin", false),
            prefs.getBoolean("debug_show_test", false),
            prefs.getInt("debug_admin_level", 0) == 2
        )
        AlertDialog.Builder(this)
            .setTitle("원본 권한 미리보기")
            .setMultiChoiceItems(arrayOf("관리자 권한", "테스트 항목 표시", "고급 관리자 권한"), states) { _, which, checked -> states[which] = checked }
            .setNegativeButton("취소", null)
            .setPositiveButton("적용") { _, _ ->
                val isAdmin = states[0] || states[2]
                prefs.edit()
                    .putBoolean("debug_admin", isAdmin)
                    .putBoolean("debug_show_test", states[1])
                    .putInt("test", if (states[1]) 1 else 0)
                    .putInt("debug_admin_level", if (states[2]) 2 else if (isAdmin) 1 else 0)
                    .apply()
                append("${++index}. 원본 권한 미리보기: 관리자=$isAdmin, 테스트=${states[1]}, 고급=${states[2]}")
            }
            .show()
    }

    private val PREFS = "original_a3_profile"
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
