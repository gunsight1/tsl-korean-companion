package kr.tsl.companion

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Root settings tab reconstructed from pages/set/set.wxml. */
class SettingsDetailActivity : AppCompatActivity() {
    private lateinit var container: LinearLayout
    private lateinit var values: MutableMap<String, Int>
    private var parameterTab = 0
    private var previewHardware = 6
    /** `xgblePass` in the original WL4 set page only exposes the inline fields on demand. */
    private var showWl4PasswordPanel = false
    /** Source `btn` long-press toggles beta visibility, separate from `showTest` test authorization. */
    private var showBetaPreview = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The source switches to dedicated components for hardware 12 (FDQ) and 13 (QDQ).
        previewHardware = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("debug_hardware", 6)
        if (previewHardware == SpecialModuleSettingsActivity.FDQ || previewHardware == SpecialModuleSettingsActivity.QDQ) {
            startActivity(Intent(this, SpecialModuleSettingsActivity::class.java)
                .putExtra(SpecialModuleSettingsActivity.EXTRA_VARIANT, previewHardware))
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_settings_detail)
        applySystemBars(findViewById(R.id.titleText), findViewById(R.id.navigationInsetFill))
        findViewById<TextView>(R.id.titleText).text = "TSL 전자 모듈"
        findViewById<View>(R.id.bleTab).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        findViewById<View>(R.id.statusTab).setOnClickListener {
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.STATUS).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        findViewById<View>(R.id.myTab).setOnClickListener {
            startActivity(Intent(this, RootInfoActivity::class.java).putExtra(RootInfoActivity.EXTRA_PAGE, RootInfoActivity.MY).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        }
        container = findViewById(R.id.fieldContainer)
        if (!getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("debug_connection", false)) {
            renderDisconnected()
            return
        }
        values = loadValues()
        showBetaPreview = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("show_beta_preview", false)
        renderFields()
    }

    private fun applySystemBars(header: View, footer: View) {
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

    private fun renderFields() {
        container.removeAllViews()
        addFactoryBatchPanel()
        addSourceActionPanel()
        addExperimentStatusRow()
        if (renderHardwareSpecificFields()) return
        addSectionHeader("기본 기능 설정")
        tsl6Fields().forEach { addField(it) }
        // Source WXML hides the remaining parameter blocks whenever the normal
        // module master switch is disabled. Hardware 7 has no master-switch row.
        if (previewHardware != 7 && values["mianSwitch"] == 1) return
        addParameterTabs()
        (if (parameterTab == 0) basicParameterFields() else apParameterFields()).forEach { addField(it) }
    }

    /** Source admin-only factory cache from the top block of `pages/set/set.wxml`. */
    private fun addFactoryBatchPanel() {
        if (!sourceIsAdmin() || previewHardware !in setOf(3, 4, 5, 6, 7, 8, 9, 10, 19, 20)) return
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_ble_card)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(8), dp(8), dp(8), dp(8))
            }
        }
        card.addView(TextView(this).apply {
            text = "공장 일괄 설정"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor("#78C3AF"))
                cornerRadii = floatArrayOf(dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat(), dp(6).toFloat(), 0f, 0f, 0f, 0f)
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42))
        })
        card.addView(sourceActionRow(listOf(
            SourceAction("설정 백업", "#C36FE4", action = { backupFactorySettings() }),
            SourceAction("설정 저장", "#555555", action = { restoreFactorySettings() })
        )))
        container.addView(card)
    }

    /** Source `writeSet`: save the current parameter bytes to a local factory cache. */
    private fun backupFactorySettings() {
        AlertDialog.Builder(this)
            .setMessage("현재 페이지의 설정을 공장 캐시에 백업할까요?")
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().apply {
                    OriginalConfig.fields.forEach { field -> putInt("factory_cache_${field.id}", values[field.id] ?: OriginalConfig.defaultValues().getValue(field.id)) }
                    putBoolean("factory_cache_present", true)
                }.apply()
                Toast.makeText(this, "설정 백업 완료", Toast.LENGTH_SHORT).show()
            }.show()
    }

    /** Source `saveSet`: load the saved configuration; this preview never transmits a frame. */
    private fun restoreFactorySettings() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (!prefs.getBoolean("factory_cache_present", false)) {
            Toast.makeText(this, "백업된 설정이 없습니다", Toast.LENGTH_SHORT).show()
            return
        }
        values = OriginalConfig.defaultValues().also { restored ->
            OriginalConfig.fields.forEach { field -> restored[field.id] = prefs.getInt("factory_cache_${field.id}", restored.getValue(field.id)) }
        }
        saveValues(values)
        renderFields()
        Toast.makeText(this, "설정 저장 완료", Toast.LENGTH_SHORT).show()
    }

    /**
     * `pages/set/set.js` has compact setting sets that do not use the normal
     * TSL 0xA3 bitfield: WL4 password (4), WL4 mood lighting (9), WL5 (10), and BLE-key hardware (20).
     * They are persisted only in this local preview, never encoded or transmitted.
     */
    private fun renderHardwareSpecificFields(): Boolean {
        if (previewHardware == 4) {
            if (showWl4PasswordPanel) addWl4PasswordPanel()
            return true
        }
        val fields = when (previewHardware) {
            9 -> listOf(
                variantField("rgbLinkage", "앰비언트 라이트 연동", listOf("켜기(기본값)", "끄기"), 25, 5, 1),
                variantField("rgbColor", "앰비언트 라이트 색상", listOf("차량 시스템 연동(기본값)", "좌우 동기 그라데이션", "좌우 무작위 그라데이션"), 24, 0, 8),
                variantField("rgbBright", "앰비언트 라이트 밝기", moodBrightness(), 25, 0, 5)
            )
            10 -> listOf(variantField("wl5Led", "LED 조명 스위치", listOf("켜기(기본값)", "끄기"), 24, 0, 1))
            20 -> listOf(
                variantField("btnmode", "블루투스 버튼 모드", listOf("싱글/더블 클릭(기본값)", "저지연 싱글 클릭"), 25, 0, 1),
                variantField("btnLed", "LED 조명 스위치", listOf("켜기(기본값)", "끄기"), 25, 1, 1)
            )
            else -> return false
        }
        addSectionHeader(when (previewHardware) {
            9 -> "WL4 앰비언트 라이트 설정"
            10 -> "WL5 설정"
            else -> "블루투스 버튼 모듈 설정"
        })
        fields.forEach {
            if (!values.containsKey(it.id)) values[it.id] = it.options.first().value
            addField(it)
        }
        return true
    }

    private fun variantField(id: String, title: String, labels: List<String>, byteIndex: Int, shift: Int, width: Int) =
        ConfigField(id, title, labels.mapIndexed { index, label -> ConfigOption(index, label) }, byteIndex, shift, width, OriginalConfig.BASIC)

    private fun moodBrightness() = buildList {
        add("차량 시스템 연동(기본값)")
        (10..100 step 10).forEach { add("차량 화면 밝기+$it%") }
        (10..100 step 10).forEach { add("고정 밝기 $it%") }
    }

    private fun renderDisconnected() {
        container.removeAllViews()
        // Measured against the source settings tab: its disconnected card starts
        // 11dp below the content edge and is 52dp high (not the generic 58dp row).
        container.setPadding(dp(8), dp(11), dp(8), 0)
        container.addView(TextView(this).apply {
            text = "먼저 블루투스를 연결하세요"
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(135, 135, 135))
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
        })
    }

    /** Exact action-strip branches decoded from `pages/set/set.wxml`. */
    private fun addSourceActionPanel() {
        val restoreSettings = SourceAction("기본 설정 복원", "#F6931F", action = {
            values = OriginalConfig.defaultValues()
            saveValues(values)
            renderFields()
            Toast.makeText(this, "기본 설정으로 복원했습니다", Toast.LENGTH_SHORT).show()
        })
        val restoreDefault = SourceAction("기본값 복원", "#F6931F", restoreSettings.action)
        val password = SourceAction("블루투스 비밀번호 변경", "#33A6E9", action = { showPasswordPanel() })
        val shortPassword = SourceAction("비밀번호 변경", "#33A6E9", action = { showPasswordPanel() })
        val bluetoothButtons = SourceAction("블루투스 버튼", "#C36FE4", action = {
            openFeature(OriginalFeatureActivity.BLE_BUTTON)
        })
        val rows = when (previewHardware) {
            3, 4, 5, 9 -> listOf(listOf(restoreSettings, password))
            10 -> listOf(listOf(restoreDefault, bluetoothButtons, shortPassword))
            20 -> listOf(listOf(restoreDefault))
            6, 7, 8, 19 -> buildList {
                add(listOf(restoreSettings))
                // Source only exposes the remaining operation rows on enabled 6/8/19 modules.
                if (previewHardware in setOf(6, 8, 19) && values["mianSwitch"] == 0) {
                    add(listOf(
                        SourceAction("백업/복원", "#C36FE4", action = { openFeature(OriginalFeatureActivity.BACKUP) }),
                        shortPassword
                    ))
                    add(listOf(
                        SourceAction("빠른 명령", "#555555", {
                            startActivity(Intent(this@SettingsDetailActivity, ShortcutActivity::class.java))
                        }, {
                            // Source toggles beta visibility here; that does not grant test authorization.
                            showBetaPreview = !showBetaPreview
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean("show_beta_preview", showBetaPreview).apply()
                            Toast.makeText(this@SettingsDetailActivity, if (showBetaPreview) "내부 베타 기능 켜짐" else "내부 베타 기능 꺼짐", Toast.LENGTH_SHORT).show()
                        }),
                        SourceAction("배터리 정보", "#777777", action = { openFeature(OriginalFeatureActivity.BATTERY) }),
                        bluetoothButtons
                    ))
                    add(listOf(
                        SourceAction("테슬라 정비 모드", "#F6931F", action = { showServiceWarning() }),
                        SourceAction("순정 앰비언트 라이트 설정", "#C36FE4", action = { openFeature(OriginalFeatureActivity.RGB) })
                    ))
                }
            }
            else -> emptyList()
        }
        if (rows.isEmpty()) return
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_ble_card)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(8), dp(8), dp(8), dp(8))
            }
        }
        rows.forEachIndexed { index, actions ->
            card.addView(sourceActionRow(actions))
            if (index != rows.lastIndex) card.addView(divider())
        }
        container.addView(card)
    }

    private data class SourceAction(
        val label: String,
        val color: String,
        val action: () -> Unit,
        val longAction: (() -> Unit)? = null
    )

    private fun sourceActionRow(actions: List<SourceAction>): LinearLayout =
        LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
            actions.forEachIndexed { index, item ->
                val gravity = when {
                    actions.size == 1 || index == 0 -> Gravity.START
                    index == actions.lastIndex -> Gravity.END
                    else -> Gravity.CENTER
                }
                addView(actionText(item.label, item.color, gravity, item.action, item.longAction))
            }
        }

    private fun openFeature(page: String) {
        startActivity(Intent(this, OriginalFeatureActivity::class.java).putExtra(OriginalFeatureActivity.EXTRA_PAGE, page))
    }

    private fun showPasswordPanel() {
        if (previewHardware == 4) {
            showWl4PasswordPanel = true
            renderFields()
            return
        }
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), 0)
        }
        listOf("기존 비밀번호", "새 비밀번호", "새 비밀번호 확인").forEach { hint ->
            body.addView(android.widget.EditText(this).apply {
                this.hint = hint
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            })
        }
        AlertDialog.Builder(this).setTitle("블루투스 비밀번호 변경 (기본값: 1234)")
            .setView(body).setNegativeButton("취소", null)
            .setPositiveButton("저장") { _, _ -> Toast.makeText(this, "비밀번호 변경은 실제 모듈에 전송하지 않습니다", Toast.LENGTH_SHORT).show() }.show()
    }

    /** Source `xgblePass` branch for hardware 4. It has no normal TSL parameter rows. */
    private fun addWl4PasswordPanel() {
        addSectionHeader("WL4 블루투스 비밀번호 변경")
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_ble_card)
            setPadding(dp(12), dp(8), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(12), dp(0), dp(12), dp(8))
            }
        }
        val oldKey = getSharedPreferences(PREFS, MODE_PRIVATE).getString("wl4_password", "1234") ?: "1234"
        val previous = passwordInput("기존 비밀번호", oldKey)
        val next = passwordInput("새 비밀번호", "")
        val confirm = passwordInput("새 비밀번호 확인", "")
        card.addView(previous)
        card.addView(next)
        card.addView(confirm)
        card.addView(TextView(this).apply {
            text = "저장"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.colorPrimary))
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(8) }
            setOnClickListener {
                val oldText = previous.text.toString()
                val nextText = next.text.toString()
                val confirmText = confirm.text.toString()
                val error = when {
                    oldText.length != 4 -> "기존 비밀번호는 4자리여야 합니다"
                    nextText.length != 4 -> "새 비밀번호는 4자리여야 합니다"
                    oldText == nextText -> "기존 비밀번호와 새 비밀번호가 같습니다"
                    nextText != confirmText -> "새 비밀번호 확인이 일치하지 않습니다"
                    else -> null
                }
                if (error != null) {
                    Toast.makeText(this@SettingsDetailActivity, error, Toast.LENGTH_SHORT).show()
                } else {
                    AlertDialog.Builder(this@SettingsDetailActivity)
                        .setMessage("블루투스 비밀번호를 변경할까요?")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("확인") { _, _ ->
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("wl4_password", nextText).apply()
                            showWl4PasswordPanel = false
                            renderFields()
                        }.show()
                }
            }
        })
        container.addView(card)
    }

    private fun passwordInput(hint: String, value: String) = android.widget.EditText(this).apply {
        this.hint = hint
        setText(value)
        setSingleLine()
        inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        textSize = 16f
        setPadding(dp(12), 0, dp(12), 0)
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46)).apply { topMargin = dp(6) }
    }

    /** Original pages/set/set service-mode warning; debug mode deliberately does not transmit CAN. */
    private fun showServiceWarning() {
        AlertDialog.Builder(this)
            .setTitle("테슬라 정비 모드")
            .setMessage("(모듈은 V4.0.45 이상으로 업데이트해야 합니다)\n차량이 P단이어야 합니다\n\n면책 조항:\n이 기능으로 테슬라 정비 모드에 진입하여 발생하는 모든 결과에 대한 책임은 사용자에게 있습니다.\n\n\"확인\"을 누르면 이 조항에 동의한 것으로 간주됩니다.")
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                if (sourceIsAdmin() || previewHardware == 19) {
                    Toast.makeText(this, "디버그 모드: 정비 모드 진입 명령을 전송하지 않았습니다", Toast.LENGTH_LONG).show()
                } else {
                    showServiceCodeRequired()
                }
            }.show()
    }

    /** The source retrieves a beta code for normal users before entering service mode. */
    private fun showServiceCodeRequired() {
        val codeInput = android.widget.EditText(this).apply {
            hint = "베타 코드를 입력하세요"
            setSingleLine()
            setPadding(dp(18), dp(6), dp(18), dp(6))
        }
        AlertDialog.Builder(this)
            .setTitle("테슬라 정비 모드")
            .setMessage("원본 앱은 일반 사용자에게 베타 코드를 확인한 뒤 정비 모드를 실행합니다.")
            .setView(codeInput)
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                val feedback = if (codeInput.text.toString().isBlank()) "베타 코드를 입력하세요" else "베타 코드 검증 서버를 사용할 수 없습니다"
                Toast.makeText(this, feedback, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun actionText(text: String, color: String, gravity: Int, click: (() -> Unit)?, longClick: (() -> Unit)? = null): TextView =
        TextView(this).apply {
            this.text = text
            // The source action strips are fixed-height mini buttons.  Korean
            // localization can be wider than the original Chinese label, so
            // preserve that one-line button grammar instead of wrapping.
            textSize = if (text.length >= 12) 13f else 16f
            maxLines = 1
            setTextColor(android.graphics.Color.parseColor(color))
            this.gravity = gravity or Gravity.CENTER_VERTICAL
            val sidePadding = if (text.length >= 12) 4 else 13
            setPadding(dp(sidePadding), 0, dp(sidePadding), 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            if (click != null) setOnClickListener { click() }
            if (longClick != null) setOnLongClickListener { longClick(); true }
        }

    private fun divider() = View(this).apply {
        setBackgroundColor(android.graphics.Color.rgb(221, 221, 221))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
    }

    private fun addSectionHeader(text: String) {
        container.addView(TextView(this).apply {
            this.text = text
            textSize = 17f
            setTextColor(getColor(R.color.colorText))
            setPadding(dp(14), dp(14), dp(14), dp(4))
        })
    }

    private fun addParameterTabs() {
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(14), dp(14), dp(6))
        }
        tabs.addView(tabText("기본 파라미터 설정", parameterTab == 0) { parameterTab = 0; renderFields() })
        tabs.addView(tabText("AP 보조 파라미터 설정", parameterTab == 1) { parameterTab = 1; renderFields() })
        container.addView(tabs)
    }

    private fun tabText(text: String, selected: Boolean, click: () -> Unit) = TextView(this).apply {
        this.text = text
        textSize = 16f
        gravity = Gravity.CENTER
        setTextColor(if (selected) getColor(R.color.colorPrimary) else getColor(R.color.colorMuted))
        background = getDrawable(R.drawable.original_picker)
        layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) }
        setOnClickListener { click() }
    }

    private fun addField(field: ConfigField) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(if (field.id in NESTED_FIELD_IDS) 28 else 14), dp(4), dp(14), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54))
        }
        row.addView(TextView(this).apply {
            text = field.title
            textSize = 16f
            setTextColor(getColor(R.color.colorText))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, .48f)
        })
        row.addView(Spinner(this).apply {
            adapter = ArrayAdapter(this@SettingsDetailActivity, android.R.layout.simple_spinner_dropdown_item, field.options.map { it.label })
            val selected = values[field.id] ?: field.options.first().value
            setSelection(field.options.indexOfFirst { it.value == selected }.coerceAtLeast(0))
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(0, dp(38), .52f)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    val nextValue = field.options[position].value
                    val changed = values[field.id] != nextValue
                    // The source keeps this outside its regular 0xA3 frame. Turning it on
                    // requires an experiment code unless the account is an administrator.
                    if (field.id == "test" && changed && nextValue == 1 && !sourceIsAdmin()) {
                        showExperimentCodeRequired()
                        setSelection(field.options.indexOfFirst { it.value == (values[field.id] ?: 0) }.coerceAtLeast(0))
                        return
                    }
                    values[field.id] = nextValue
                    if (field.id == "test") {
                        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                            .putBoolean("debug_show_test", nextValue == 1)
                            .apply()
                    }
                    // The original immediately clears the alternate AP-assist mode.
                    // This only changes the local preview state; it never writes a BLE frame.
                    val resetOther = when (field.id) {
                        "apAutoOpenType" -> values[field.id] != 0 && values["fsd"] != 0
                        "fsd" -> values[field.id] != 0 && values["apAutoOpenType"] != 0
                        else -> false
                    }
                    if (resetOther) {
                        if (field.id == "apAutoOpenType") values["fsd"] = 0 else values["apAutoOpenType"] = 0
                    }
                    saveValues(values)
                    if (changed && field.id == "BLEPWR") showBlePowerRestartWarning()
                    // set.js opens its modalview immediately when one of these source settings
                    // becomes active.  The upstream document endpoint is no longer available,
                    // so retain that interaction with the Korean local rendering below.
                    if (changed && nextValue > 0) showSourceSettingHelp(field.id)
                    // `testSub` in the source calls setData immediately, so changing the lab
                    // state must rebuild the list and update the test/admin visibility gates.
                    if (changed && (resetOther || field.id == "mianSwitch" || field.id == "test" || field.id == "rand")) renderFields()
                }
            }
        })
        container.addView(row)
    }

    /** Matches the source `help_<id>` modal flow that follows selected setting changes. */
    private fun showSourceSettingHelp(id: String) {
        val help = when (id) {
            "apAutoOpenType" -> """
                설정한 동작으로 AP 보조 상태를 다시 활성화합니다.

                AP 복귀를 켜면 EAP 보조는 원본과 동일하게 자동으로 꺼집니다. 복귀 지연 시간은 바로 아래의 AP 복귀 지연 시간에서 정합니다.
            """.trimIndent()
            "stoppingMode" -> """
                정지 모드는 차량 화면의 기본 설정, 유지, 크리프, 롤링 중 하나를 선택합니다.

                주행 중에는 변경하지 말고, 차량 화면의 현재 설정과 일치하는지 확인한 뒤 사용하세요.
            """.trimIndent()
            "steerAssistanceLighting" -> """
                저속에서 조향할 때 보조 조명을 켜는 실험실 기능입니다.

                실험실 기능은 차량 및 모듈 버전에 따라 동작이 다를 수 있습니다.
            """.trimIndent()
            "backHazardRearFogLight" -> """
                후진 시 후방 안개등을 보조 조명으로 켜는 실험실 기능입니다.

                주변 차량에 눈부심을 줄 수 있으므로 필요한 상황에서만 사용하세요.
            """.trimIndent()
            else -> return
        }
        AlertDialog.Builder(this)
            .setTitle(OriginalConfig.fields.firstOrNull { it.id == id }?.title ?: "설정 안내")
            .setMessage(help)
            .setPositiveButton("확인", null)
            .show()
    }

    /** The source renders a separate laboratory on/off status line above its setting list. */
    private fun addExperimentStatusRow() {
        val active = sourceShowTest()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), 0, dp(14), 0)
            background = getDrawable(R.drawable.original_picker)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
                setMargins(dp(12), dp(8), dp(12), dp(0))
            }
        }
        row.addView(TextView(this).apply {
            text = "실험실"
            textSize = 16f
            setTextColor(getColor(R.color.colorText))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        row.addView(TextView(this).apply {
            text = if (active) "켜짐" else "꺼짐"
            textSize = 16f
            setTextColor(if (active) android.graphics.Color.parseColor("#C36FE4") else getColor(R.color.colorMuted))
        })
        container.addView(row)
    }

    private fun tsl6Fields() = byId(
        "mianSwitch", "apAutoOpenType", "apAutoOpenTime", "oneClickOpenAP", "APSpeedExit", "fsd",
        "OffAPAutoWiper", "dynamicBrakeLight", "apHighBeam", "blinkHighBeam", "pluseHighBeam",
        "pluseHighBeamAndLowBeam", "pluseFrontFogLight", "pluseRearFogLight", "gentryHorn",
        "gentryHornCount", "pluseHorn", "longPluseHorn", "hornLinkedHighBeam", "highBeamLinkedHorn",
        "turnLightPriority", "openDoorHazardLight", "backHazardLight", "KERS", "stoppingMode",
        "autoSportMode", "autoParkBrake", "frontRightEasyAccess", "TimeOpenFrontBox", "TimeOpenChargeDoor", "test",
        "frontLeftBuckle", "frontRightBuckle", "rearBuckle", "airAutoArid", "backHazardRearFogLight", "steerAssistanceLighting"
    ).filter(::isSourceVisible)

    private fun basicParameterFields() = byId("beep", "led", "BLEPWR").filter {
        it.id != "BLEPWR" || previewHardware in BLE_POWER_HARDWARE
    }

    private fun apParameterFields() = byId("automdr", "ModeMDR", "lr", "time", "rand", "enable_save", "jg", "jj", "dblclickMDR")
        .map { field ->
            // Source set.js replaces the LR labels after decoding the 6/8/19 hardware branch.
            when {
                // Source set.js replaces the LR labels after decoding the 6/8/19 hardware branch.
                field.id == "lr" && previewHardware in LR_DRIVING_LABEL_HARDWARE -> field.copy(options = listOf(
                    ConfigOption(0, "왼쪽 휠 - 볼륨 (기본)"),
                    ConfigOption(1, "오른쪽 휠 - 속도"),
                    ConfigOption(2, "좌우 휠 교대"),
                    ConfigOption(3, "오른쪽 휠 - 차간 거리")
                ))
                // Source set.js chooses this list from the `rand` index every time settings are received.
                field.id == "time" -> field.copy(options = wheelTimeOptions(values["rand"] ?: 0))
                else -> field
            }
        }
        .filter { AUTOMATION_HARDWARE[it.id]?.contains(previewHardware) ?: true }

    private fun wheelTimeOptions(random: Int): List<ConfigOption> = if (random == 0) {
        listOf(
            ConfigOption(1, "2초마다"), ConfigOption(2, "3초마다"), ConfigOption(3, "5초마다"),
            ConfigOption(4, "10초마다"), ConfigOption(5, "15초마다"), ConfigOption(6, "20초마다"),
            ConfigOption(7, "25초마다"), ConfigOption(8, "30초마다"), ConfigOption(15, "고정 보조")
        )
    } else {
        listOf(
            ConfigOption(1, "2~3초마다 무작위 (기본)"), ConfigOption(2, "3~5초"), ConfigOption(3, "5~10초"),
            ConfigOption(4, "10~15초"), ConfigOption(5, "15~20초"), ConfigOption(6, "20~25초"),
            ConfigOption(7, "25~30초"), ConfigOption(8, "30~35초"), ConfigOption(15, "고정 보조")
        )
    }

    /** Source set.wxml gates fields by hardware, test/admin flags, and the module master switch. */
    private fun isSourceVisible(field: ConfigField): Boolean {
        if (previewHardware == 7) return field.id in TSL7_FIELD_IDS
        if (field.id in TSL7_FIELD_IDS) return false
        if (field.id in ADMIN_ONLY_FIELD_IDS) return sourceIsAdmin() && sourceShowTest()
        if (field.id in TEST_ONLY_FIELD_IDS) return sourceShowTest()
        return field.id == "mianSwitch" || values["mianSwitch"] != 1
    }

    /** These flags mirror source authorization state and are deliberately false in the normal preview. */
    private fun sourceIsAdmin() = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("debug_admin", false)
    private fun sourceShowTest() = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("debug_show_test", false)

    /** Source validates a server-issued experiment code; this clone never contacts that retired service. */
    private fun showExperimentCodeRequired() {
        val codeInput = android.widget.EditText(this).apply {
            hint = "실험 코드를 입력하세요"
            setSingleLine()
            setPadding(dp(18), dp(6), dp(18), dp(6))
        }
        AlertDialog.Builder(this)
            .setTitle("실험실 기능")
            .setMessage("실험 코드를 입력하세요(물음표에서 확인)\n실험실 기능은 신중히 사용하세요(불안정할 수 있음)")
            .setView(codeInput)
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                val feedback = if (codeInput.text.toString().isBlank()) {
                    "실험 코드를 입력하세요"
                } else {
                    "실험 코드 검증 서버를 사용할 수 없습니다"
                }
                Toast.makeText(this, feedback, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    /** Source asks whether to restart after changing the Bluetooth signal-strength setting. */
    private fun showBlePowerRestartWarning() {
        AlertDialog.Builder(this)
            .setMessage("블루투스 신호 세기를 변경하려면\n모듈을 재시작해야 적용됩니다.\n\n지금 재시작할까요?")
            .setNegativeButton("취소", null)
            .setPositiveButton("확인") { _, _ ->
                Toast.makeText(this, "디버그 모드: 모듈 재시작 명령을 전송하지 않았습니다", Toast.LENGTH_SHORT).show()
            }
            .show()
    }
    private fun byId(vararg ids: String) = ids.mapNotNull { id -> OriginalConfig.fields.firstOrNull { it.id == id } }

    private fun loadValues(): MutableMap<String, Int> {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        return OriginalConfig.defaultValues().also { defaults ->
            OriginalConfig.fields.forEach { field ->
                if (prefs.contains(field.id)) defaults[field.id] = prefs.getInt(field.id, defaults.getValue(field.id))
            }
            // Variant-module fields live outside OriginalConfig's normal 0xA3 set,
            // but the source page keeps their last locally received/selected value.
            VARIANT_FIELD_IDS.forEach { id ->
                if (prefs.contains(id)) defaults[id] = prefs.getInt(id, 0)
            }
            defaults["test"] = if (sourceShowTest()) 1 else 0
        }
    }

    private fun saveValues(newValues: Map<String, Int>) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().apply {
            newValues.forEach { (id, value) -> putInt(id, value) }
        }.apply()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_SECTION = "section"
        const val ALL_CONFIG = OriginalConfig.ALL
        private const val PREFS = "original_a3_profile"
        private val NESTED_FIELD_IDS = setOf(
            "apAutoOpenTime", "pluseHighBeamAndLowBeam", "gentryHornCount", "longPluseHorn"
        )
        private val VARIANT_FIELD_IDS = setOf("rgbLinkage", "rgbColor", "rgbBright", "wl5Led", "btnmode", "btnLed")
        private val TSL7_FIELD_IDS = setOf(
            "apAutoOpenType", "apAutoOpenTime", "apHighBeam", "pluseHighBeam", "pluseHighBeamAndLowBeam",
            "pluseFrontFogLight", "pluseRearFogLight", "pluseHorn", "longPluseHorn", "TimeOpenFrontBox",
            "steerAssistanceLighting"
        )
        private val TEST_ONLY_FIELD_IDS = setOf("airAutoArid", "backHazardRearFogLight", "steerAssistanceLighting")
        private val ADMIN_ONLY_FIELD_IDS = setOf("frontLeftBuckle", "frontRightBuckle", "rearBuckle")
        private val BLE_POWER_HARDWARE = setOf(3, 6, 8, 19)
        private val LR_DRIVING_LABEL_HARDWARE = setOf(6, 8, 19)
        private val AUTOMATION_HARDWARE = mapOf(
            "automdr" to setOf(6, 7, 8, 19),
            "ModeMDR" to setOf(19),
            "lr" to setOf(5, 6, 7, 8, 19),
            "enable_save" to setOf(3, 5),
            "dblclickMDR" to setOf(3, 5)
        )
    }
}
