package kr.tsl.companion

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Source counterparts: components/page_fdq_set/fdq.js and page_qdq_set/qdq.js.
 * This is a local debug preview only. It renders every source control but never sends
 * the source 0xA3/0xA1 BLE frames.
 */
class SpecialModuleSettingsActivity : AppCompatActivity() {
    private lateinit var container: LinearLayout
    private lateinit var prefs: android.content.SharedPreferences
    private var experimental = false
    private val isCharging get() = intent.getIntExtra(EXTRA_VARIANT, FDQ) == QDQ

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_settings_detail)
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        // The source components use the same app-level showTest state as the
        // normal settings page.  Do not give this page an unrelated local
        // bypass for fields which the original hides behind that gate.
        experimental = prefs.getBoolean("debug_show_test", false)
        applyInsets(findViewById(R.id.titleText), findViewById(R.id.navigationInsetFill))
        findViewById<TextView>(R.id.titleText).text = "TSL 설정 화면"
        findViewById<View>(R.id.statusTab).setOnClickListener { openRoot(RootInfoActivity.STATUS) }
        findViewById<View>(R.id.bleTab).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        findViewById<View>(R.id.myTab).setOnClickListener { openRoot(RootInfoActivity.MY) }
        container = findViewById(R.id.fieldContainer)
        render()
    }

    private fun openRoot(page: String) = startActivity(
        Intent(this, RootInfoActivity::class.java)
            .putExtra(RootInfoActivity.EXTRA_PAGE, page)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
    )

    private fun applyInsets(header: View, footer: View) {
        ViewCompat.setOnApplyWindowInsetsListener(header) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                view.layoutParams = this
            }
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(footer) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                height = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
                view.layoutParams = this
            }
            insets
        }
    }

    private fun render() {
        container.removeAllViews()
        addActionBar()
        header(if (isCharging) "QDQ 모듈 설정" else "FDQ 모듈 설정")
        if (isCharging) qdqFields() else fdqFields()
    }

    private fun addActionBar() {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(5))
        }
        row.addView(action("설정 초기화") { confirmReset() })
        row.addView(action(if (experimental) "테스트 모드 종료" else "테스트 모드") {
            requestExperimentalMode()
        })
        container.addView(row)
    }

    /** Source `btn(reset)` always asks before issuing the reset frame. */
    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setMessage("설정을 초기화하면 저장된 특수 모듈 값이 삭제됩니다. 진행할까요?")
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                val prefix = prefix()
                prefs.edit().apply {
                    prefs.all.keys.filter { it.startsWith(prefix) }.forEach { remove(it) }
                }.apply()
                render()
            }
            .show()
    }

    /** Source `btn(test)` requires a separate laboratory-code flow. */
    private fun requestExperimentalMode() {
        if (experimental) {
            AlertDialog.Builder(this)
                .setMessage("테스트 모드를 해제할까요?")
                .setNegativeButton("취소", null)
                .setPositiveButton("확인") { _, _ ->
                    experimental = false
                    prefs.edit().putBoolean("debug_show_test", false).putInt("test", 0).apply()
                    render()
                }
                .show()
            return
        }
        val code = EditText(this).apply {
            hint = "테스트 코드"
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("테스트 코드 입력(예: A1B2C3)")
            .setView(code)
            .setNegativeButton("취소", null)
            // The original verification service is retired.  The preview must
            // not silently accept an arbitrary code or call the vehicle.
            .setPositiveButton("확인") { _, _ ->
                android.widget.Toast.makeText(this, "현재 테스트 코드는 데모용으로 비활성화되어 있습니다.", android.widget.Toast.LENGTH_LONG).show()
            }
            .show()
    }

    private fun action(text: String, click: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(getColor(R.color.colorMuted))
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) }
        setOnClickListener { click() }
    }

    private fun header(text: String) = container.addView(TextView(this).apply {
        this.text = text
        textSize = 17f
        setTextColor(getColor(R.color.colorText))
        setPadding(dp(14), dp(10), dp(14), dp(4))
    })

    private fun fdqFields() {
        input("fdq_vin", "VIN", "--------", readOnly = true)
        input("qdq_ble_key", "블루투스 키", "----")
        input("qdq_ble_name", "블루투스 이름", "--------")
        input("fdq_max_vol", "최대 전압", "0.0V")
        input("fdq_min_vol", "최소 전압", "0.0V")
        input("fdq_max_cur", "최대 전류", "0.0A", experimentalOnly = true)
        input("fdq_min_cur", "최소 전류", "0.0A", experimentalOnly = true)
        select("fdq_temp_protection", "온도 보호", offThen(45..100 step 5, "°C"))
        select("fdq_stop_soc", "정차 SOC", offThen(5..80 step 5, "%"))
        select("fdq_lcd_sleep_time", "잠금 화면 끄기 시간", listOf("15초", "30초(기본값)", "1분", "2분"))
        select("fdq_charging_mode", "충전 모드", listOf("정전압", "정전류(기본값)"))
        select("fdq_dis_temp_index", "온도 인덱스", listOf("0A", "BMS 기준 전류", "최대 전류 기준(기본값)"), experimentalOnly = true)
    }

    private fun qdqFields() {
        input("qdq_vin", "VIN 설정", "--------")
        input("qdq_lcd_key", "LCD 키", "------", numeric = true)
        input("qdq_ble_key", "블루투스 키", "----")
        input("qdq_ble_name", "블루투스 이름", "--------")
        input("qdq_max_vol", "최대 전압", "0.0V", experimentalOnly = true)
        input("qdq_min_vol", "최소 전압", "0.0V", experimentalOnly = true)
        input("qdq_max_cur", "최대 전류", "0.0A", experimentalOnly = true)
        input("qdq_min_cur", "최소 전류", "0.0A", experimentalOnly = true)
        select("qdq_lcd_dir", "LCD 방향", listOf("0도", "90도(기본값)", "180도", "270도"))
        select("qdq_lcd_work_blK", "LCD 작업 밝기", percentOptions("100%(기본값)"))
        select("qdq_lcd_sleep_time", "자동 화면 잠금", listOf("꺼짐", "15초(기본값)", "30초", "1분", "2분", "3분", "4분"))
        select("qdq_lcd_sleep_blK", "LCD 절전 밝기", listOf("LCD 절전 끄기") + percentOptions("100%(기본값)"), nested = true)
        select("qdq_temp_protection", "온도 보호", offThen(45..100 step 5, "°C"))
        select("qdq_relay_enable", "자동 릴레이", listOf("꺼짐", "켜기(기본값)"))
        select("qdq_charging_mode", "충전 모드", listOf("정전압(기본값)", "정전류"), experimentalOnly = true)
        select("qdq_dis_temp_index", "LCD 온도 선택", listOf("내장형 온도(기본값)", "NTC1 온도", "NTC2 온도"))
        select("qdq_dis_wh_index", "LCD 이벤트 인덱스", if (prefs.getBoolean("debug_admin", false)) {
            listOf("기본값", "알림 모드", "DC 전압 알림")
        } else {
            listOf("기본값", "알림 모드")
        })
        select("qdq_start_page_time", "시작 화면 시간", listOf("꺼짐", "1초", "2초(기본값)", "3초", "4초", "5초", "6초", "7초"))
    }

    private fun input(id: String, title: String, default: String, numeric: Boolean = false, readOnly: Boolean = false, experimentalOnly: Boolean = false) {
        if (experimentalOnly && !experimental) return
        val key = key(id)
        val value = prefs.getString(key, default) ?: default
        val onClick: (() -> Unit)? = if (readOnly) null else {
            {
                val edit = EditText(this).apply {
                    setText(value)
                    setSingleLine()
                    inputType = if (numeric) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
                    setSelection(text.length)
                }
                AlertDialog.Builder(this).setTitle(title).setView(edit).setNegativeButton("취소", null)
                    .setPositiveButton("확인") { _, _ ->
                        val next = edit.text.toString()
                        val error = sourceInputError(id, next)
                        if (error == null) {
                            prefs.edit().putString(key, sourceCanonicalValue(id, next)).apply()
                            render()
                        } else {
                            android.widget.Toast.makeText(this, error, android.widget.Toast.LENGTH_LONG).show()
                        }
                    }.show()
            }
        }
        row(title, onClick, value, nested = false)
    }

    private fun select(id: String, title: String, options: List<String>, nested: Boolean = false, experimentalOnly: Boolean = false) {
        if (experimentalOnly && !experimental) return
        val key = key(id)
        val stored = prefs.getInt(key, defaultIndex(options))
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(if (nested) 28 else 14), dp(4), dp(14), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54))
        }
        row.addView(label(title))
        row.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@SpecialModuleSettingsActivity, android.R.layout.simple_spinner_dropdown_item, options)
            setSelection(stored.coerceIn(0, options.lastIndex))
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), .52f)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    prefs.edit().putInt(key, position).apply()
                }
            }
        })
        container.addView(row)
    }

    private fun row(title: String, click: (() -> Unit)?, value: String, nested: Boolean) {
        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(if (nested) 28 else 14), dp(4), dp(14), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54))
        }
        row.addView(label(title))
        row.addView(TextView(this).apply {
            text = value
            textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(getColor(R.color.colorMuted))
            setPadding(dp(10), 0, dp(10), 0)
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), .52f)
            if (click != null) setOnClickListener { click() }
        })
        container.addView(row)
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 16f
        setTextColor(getColor(R.color.colorText))
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, .48f)
    }

    private fun prefix() = if (isCharging) "qdq_" else "fdq_"
    private fun key(id: String) = "${prefix()}preview_$id"

    /** Validation follows the source components' save handlers, transport remains disabled. */
    private fun sourceInputError(id: String, value: String): String? = when (id) {
        "qdq_ble_key" -> if (value.matches(Regex("\\S{4}")) && value.isNotBlank()) null else "4자리 비밀번호여야 합니다"
        "qdq_lcd_key" -> if (value.matches(Regex("\\d{4,6}"))) null else "4~6자리 숫자여야 합니다"
        "qdq_ble_name" -> if (value.replace(Regex("[\\u4e00-\\u9fa5]"), "AAA").length in 1..18) null else "문자열은 1~18자여야 합니다"
        "qdq_vin" -> if (value.isEmpty() || value == "--------" || value == "설정 안 됨" || value.matches(Regex("[A-Z0-9]{17}"))) null else "VIN 형식 또는 17자리 대문자 영숫자여야 합니다"
        "fdq_max_vol" -> numericRange(value, 100.0, 700.0, "최대 전압 범위: 100~700V")
        "fdq_min_vol" -> numericRange(value, 30.0, 400.0, "최소 전압 범위: 30~400V")
        "fdq_max_cur" -> numericRange(value, 1.0, 400.0, "최대 전류 범위: 1~400A")
        "fdq_min_cur" -> numericRange(value, 0.0, 200.0, "최소 전류 범위: 0~200A")
        "qdq_max_vol" -> numericRange(value, 100.0, 500.0, "최대 전압 범위: 100~500V")
        "qdq_min_vol" -> numericRange(value, 30.0, 200.0, "최소 전압 범위: 30~200V")
        "qdq_max_cur" -> numericRange(value, 1.0, 400.0, "최대 전류 범위: 1~400A")
        "qdq_min_cur" -> numericRange(value, 0.0, 200.0, "최소 전류 범위: 0~200A")
        else -> null
    }

    private fun numericRange(value: String, min: Double, max: Double, message: String): String? =
        value.toDoubleOrNull()?.takeIf { it in min..max }?.let { null } ?: message

    private fun sourceCanonicalValue(id: String, value: String): String = when (id) {
        "fdq_max_vol", "fdq_min_vol", "qdq_max_vol", "qdq_min_vol" -> "%.1fV".format(java.util.Locale.US, value.toDouble())
        "fdq_max_cur", "fdq_min_cur", "qdq_max_cur", "qdq_min_cur" -> "%.1fA".format(java.util.Locale.US, value.toDouble())
        else -> value
    }
    private fun defaultIndex(options: List<String>) = options.indexOfFirst { it.contains("기본값") }.coerceAtLeast(0)
    private fun offThen(values: IntProgression, suffix: String) = listOf("꺼짐(기본값)") + values.map { "$it$suffix" }
    private fun percentOptions(last: String) = listOf("10%", "20%", "30%", "40%", "50%", "60%", "70%", "80%", "90%", last)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_VARIANT = "variant"
        const val FDQ = 12
        const val QDQ = 13
        private const val PREFS = "original_a3_profile"
    }
}
