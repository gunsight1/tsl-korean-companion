package kr.tsl.companion

import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/** Individual pages from the extracted mini-program, using their original list/card grammar. */
class OriginalFeatureActivity : AppCompatActivity() {
    private var batterySelect = 0
    private var rgbSelect = 0
    private var hostSearching = false
    private val sourceIconFont by lazy { Typeface.createFromAsset(assets, "iconfont.ttf") }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_original_feature)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.topHeader)) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                view.layoutParams = this
            }
            insets
        }
        findViewById<TextView>(R.id.backButton).setOnClickListener { finish() }
        val page = intent.getStringExtra(EXTRA_PAGE) ?: BLE_BUTTON
        findViewById<TextView>(R.id.titleText).text = when (page) {
            BLE_BUTTON -> "블루투스 버튼 설정"
            BACKUP -> "백업/복원"
            BATTERY -> "배터리 정보"
            SERVICE -> "테슬라 정비 모드"
            RGB -> "앰비언트 라이트 설정"
            GAUGE -> "휴대폰 계기판 설정"
            DEBUG -> "CAN 디버그"
            BLE_HOST -> "바인딩된 블루투스 기기"
            else -> "TSL 전자 모듈"
        }
        val content = findViewById<LinearLayout>(R.id.content)
        // Source page styles declare different body backgrounds.  Do not let
        // the activity's generic surface leak into pages that inherit white.
        val sourceSurface = when (page) {
            RGB, BATTERY -> getColor(R.color.colorSourceToolbarSurface)
            BLE_HOST -> getColor(R.color.colorSourceBleHostSurface)
            else -> getColor(R.color.colorWhite)
        }
        content.setBackgroundColor(sourceSurface)
        (content.parent as? View)?.setBackgroundColor(sourceSurface)
        when (page) {
            BLE_BUTTON -> bleButtonPage(content)
            BACKUP -> backupPage(content)
            BATTERY -> batteryPage(content)
            SERVICE -> page(content, "테슬라 정비 모드", listOf("정비 모드 진입", "정비 모드 해제"))
            RGB -> rgbPage(content)
            GAUGE -> gaugePage(content)
            DEBUG -> page(content, "CAN 디버그", listOf("CAN ID", "데이터 길이", "수신 필터", "표시 형식", "CAN 프레임 목록"))
            BLE_HOST -> bleHostPage(content)
        }
    }

    private fun page(content: LinearLayout, heading: String, rows: List<String>) {
        content.addView(TextView(this).apply {
            text = heading
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(getColor(R.color.colorText))
            setBackgroundColor(android.graphics.Color.rgb(240, 240, 240))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(58)).apply {
                setMargins(dp(10), dp(8), dp(10), 0)
            }
        })
        content.addView(TextView(this).apply {
            text = "이 데이터는 참고용이며, 차량 제조사 공식 데이터를 기준으로 하세요"
            textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.rgb(187,187,187))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34))
        })
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_ble_card)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                setMargins(dp(12), dp(10), dp(12), dp(12))
            }
        }
        rows.forEachIndexed { index, label ->
            card.addView(TextView(this).apply {
                text = label
                textSize = 16f
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(getColor(R.color.colorText))
                setPadding(dp(14), 0, dp(14), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
            })
            if (index < rows.lastIndex) card.addView(android.view.View(this).apply {
                setBackgroundColor(android.graphics.Color.rgb(221, 221, 221))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            })
        }
        content.addView(card)
    }

    private fun emptyListPage(content: LinearLayout, heading: String, empty: String, tools: String) {
        content.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            setBackgroundColor(android.graphics.Color.rgb(240, 240, 240))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply {
                setMargins(dp(10), dp(4), dp(10), 0)
            }
            addView(TextView(this@OriginalFeatureActivity).apply {
                text = heading
                textSize = 16f
                setTextColor(getColor(R.color.colorText))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(TextView(this@OriginalFeatureActivity).apply {
                text = tools
                textSize = 22f
                setTextColor(android.graphics.Color.rgb(119, 119, 119))
                setOnClickListener {
                    if (heading == "블루투스 버튼") {
                        startActivity(android.content.Intent(this@OriginalFeatureActivity, OriginalFeatureActivity::class.java).putExtra(EXTRA_PAGE, BLE_HOST))
                    }
                }
            })
        })
        content.addView(TextView(this).apply {
            text = empty
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(android.graphics.Color.rgb(246, 147, 31))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
        })
    }

    /* pages/bleHost: paired list followed by nearby-device scan list. */
    private fun bleHostPage(content: LinearLayout) {
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val bound = prefs.getString("ble_host_bound", "").orEmpty().split('\u001e').filter { it.isNotBlank() }.toMutableList()
        fun persist() = prefs.edit().putString("ble_host_bound", bound.joinToString("\u001e")).apply()
        fun refresh() { content.removeAllViews(); bleHostPage(content) }
        fun deviceRow(name: String, mac: String, paired: Boolean) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(1), 0, dp(1), 0); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(51))
            // Original bleHost WXML: iconfont lanya, blue for paired and gray for nearby devices.
            addView(TextView(this@OriginalFeatureActivity).apply {
                text = "\uE6B2"; typeface = sourceIconFont; textSize = 25f; gravity = Gravity.CENTER
                setTextColor(if (paired) Color.rgb(1,143,224) else Color.rgb(85,85,85))
                layoutParams = LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.MATCH_PARENT)
            })
            addView(LinearLayout(this@OriginalFeatureActivity).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_VERTICAL; layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                addView(TextView(this@OriginalFeatureActivity).apply { text = name; textSize = 16f; setTextColor(Color.rgb(85,85,85)) })
                val sourceMac = mac.split(':').reversed().joinToString(":")
                addView(TextView(this@OriginalFeatureActivity).apply { text = sourceMac + if (paired) "   (연결됨)" else "   -52dbm"; textSize = 12f; setTextColor(if (paired) Color.rgb(8,104,240) else Color.rgb(153,153,153)) })
            })
            // Original WXML renders six RSSI bars inside a 60x40 strip scaled to 53%.
            addView(FrameLayout(this@OriginalFeatureActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(32), dp(21)).apply { marginEnd = dp(3) }
                val barHeights = intArrayOf(5, 8, 11, 13, 16, 19)
                barHeights.forEachIndexed { index, height ->
                    addView(View(this@OriginalFeatureActivity).apply {
                        setBackgroundColor(Color.rgb(48,204,48))
                        layoutParams = FrameLayout.LayoutParams(dp(3), dp(height)).apply {
                            gravity = Gravity.BOTTOM or Gravity.START
                            leftMargin = dp(index * 5)
                        }
                    })
                }
            })
            if (paired) addView(TextView(this@OriginalFeatureActivity).apply {
                text = "\uE74B"; typeface = sourceIconFont; textSize = 19f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(85,85,85)); layoutParams = LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener { AlertDialog.Builder(this@OriginalFeatureActivity).setTitle("블루투스 기기 삭제").setMessage("이 블루투스 기기를 삭제할까요?").setNegativeButton("취소", null).setPositiveButton("삭제") { _, _ -> bound.remove("$name|$mac"); persist(); refresh() }.show() }
            }) else setOnClickListener { bound.add("$name|$mac"); persist(); hostSearching = false; refresh() }
        }
        content.addView(TextView(this).apply { text = "페어링된 기기"; textSize = 15f; setTextColor(Color.rgb(128,128,128)); setPadding(dp(24), dp(11), 0, 0) })
        val pairedCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = getDrawable(R.drawable.original_white_card); setPadding(dp(8), dp(8), dp(8), dp(8)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(22), dp(7), dp(22), 0) } }
        if (bound.isEmpty()) pairedCard.addView(TextView(this).apply { text = "목록이 비어 있습니다"; textSize = 16f; gravity = Gravity.CENTER; setTextColor(Color.rgb(153,153,153)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)) })
        else bound.forEachIndexed { index, item ->
            val parts = item.split('|')
            pairedCard.addView(deviceRow(parts.getOrElse(0){"TSL"}, parts.getOrElse(1){"--:--:--:--:--:--"}, true))
            if (index < bound.lastIndex) pairedCard.addView(View(this).apply { setBackgroundColor(Color.rgb(221,221,221)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply { setMargins(dp(32), 0, dp(8), 0) } })
        }
        content.addView(pairedCard)
        content.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(24), dp(14), dp(20), 0); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54))
            addView(TextView(this@OriginalFeatureActivity).apply { text = "주변 기기"; textSize = 15f; setTextColor(Color.rgb(128,128,128)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            addView(TextView(this@OriginalFeatureActivity).apply { text = if (hostSearching) "중지" else "검색"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(Color.rgb(8,104,240)); background = getDrawable(R.drawable.original_picker); layoutParams = LinearLayout.LayoutParams(dp(78), dp(36)); setOnClickListener { hostSearching = !hostSearching; refresh() } })
        })
        if (hostSearching) {
            val nearbyCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = getDrawable(R.drawable.original_white_card); setPadding(dp(8), dp(8), dp(8), dp(8)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(22), dp(7), dp(22), 0) } }
            nearbyCard.addView(deviceRow("TSL-DEBUG", "D0:00:00:FF:F0:01", false))
            content.addView(nearbyCard)
        }
    }

    /** pages/blebtn: toolbar plus per-button single/double-click assignments. */
    private fun bleButtonPage(content: LinearLayout) {
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val names = prefs.getStringSet("ble_button_names", emptySet())!!.toMutableList()
        // 원본은 funlist.js의 17개 "동작" 그룹을 2단계 선택기로 보여 준다.
        // 제공된 TSL 버튼·이벤트 할당 번역표(OTA V4.1.60)와 원본 서버의 항목 수를 대조했다.
        // 아래 값은 화면/로컬 미리보기 전용이며 BLE/CAN 명령을 전송하지 않는다.
        data class ActionGroup(val label: String, val actions: Array<String>)
        val actionGroups = arrayOf(
            ActionGroup("시트 조절", arrayOf("운전석 앞으로 이동", "운전석 뒤로 이동", "운전석 등받이가 앞으로 이동", "운전석 등받이가 뒤로 이동", "운전석 마사지 스위치", "운전석 마사지 끄기", "운전석 마사지 켜기", "조수석 앞으로 이동", "조수석 뒤로 이동", "조수석 등받이 앞으로 이동", "조수석 등받이가 뒤로 이동", "조수석 마사지 스위치", "조수석 마사지 끄기", "조수석 마사지 켜기")),
            ActionGroup("시트 메모리 (신형 Model S/X 지원 중)", arrayOf("운전석 메모리 1", "운전석 메모리 2", "운전석 메모리 3", "운전석 퀸 모드", "운전석 캠핑 모드", "조수석 메모리 1", "조수석 메모리 2", "조수석 메모리 3", "조수석 퀸 모드", "조수석 캠핑 모드")),
            ActionGroup("도어 제어", arrayOf("운전석 도어 스위치", "운전석 도어 닫힘", "운전석 도어 열림", "조수석 도어 스위치", "조수석 도어 닫힘", "조수석 도어 열림", "운전석 2열 도어 스위치", "운전석 2열 도어 닫힘", "운전석 2열 도어 열림", "조수석 2열 도어 스위치", "조수석 2열 도어 닫힘", "조수석 2열 도어 열림", "모든 도어 정지", "모든 도어 닫힘", "모든 도어 열림", "2열 모든 도어 스위치", "2열 모든 도어 닫힘", "2열 모든 도어 열림", "모든 도어 스위치 (운전석 제외)", "프렁크 스위치", "트렁크 스위치")),
            ActionGroup("오토파일럿 (운전자 보조)", arrayOf("AP 잔소리 스위치", "AP 잔소리 끄기", "AP 잔소리 켜기", "AP 보조운전 스위치", "AP 보조운전 끄기", "AP 보조운전 켜기", "원클릭 최대 속도 제한(AP인 경우)", "AP 자동 복구 스위치", "AP 자동 복구 끄기", "AP 자동 복구 AP따라가기", "속도 +1", "속도 +5", "속도 -1", "속도 -5", "차간 거리 +1", "차간 거리 -1")),
            ActionGroup("사이드미러", arrayOf("사이드미러 접기/펴기", "사이드미러 상하 뒤집음(기어 R 조건)", "사이드미러 디밍 스위치(기어 D 조건)")),
            ActionGroup("기어 제어", arrayOf("기어 D 변속", "기어 R 변속", "기어 P 변속", "기어 D/R 스위치")),
            ActionGroup("배터리&충전", arrayOf("프리컨디셔닝 스위치", "프리컨디셔닝 끄기", "프리컨디셔닝 켜기", "충전구 커버 스위치", "충전구 커버 닫기", "충전구 커버 열기", "충전 락 잠금 해제")),
            ActionGroup("잠금 / 잠금 해제", arrayOf("도어 잠금 및 해제", "도어 잠금", "도어 잠금 해제", "키즈락 장치 창문 잠금", "키즈락 장치 창문 해제", "키즈락 장치 창문 일시적 잠금 (10초)")),
            ActionGroup("차량 제어", arrayOf("글로브 박스 열기", "와이퍼 1회", "측/후면 카메라 스위치", "측/후면 카메라 끄기", "측/후면 카메라 켜기", "스포츠 모드 스위치", "스포츠 모드 끄기", "스포츠 모드 켜기", "후면 모터 스위치(기어 P 조건)", "전면 모터 스위치(기어 P 조건)", "ESP 스위치(드리프트 모드, 기어 P 조건)", "주차 브레이크(기어 P 조건)", "탈출/오프로드", "차량 시스템 재시작")),
            ActionGroup("정차 모드", arrayOf("정차 모드 차량 설정에 따름", "정차 모드 홀드", "정차 모드 저속 (크립)", "정차 모드 회전 (롤)")),
            ActionGroup("조명 제어", arrayOf("실내등 스위치", "실내등 끄기(차량 따라가기)", "실내등 켜짐", "좌측 방향 지시등 스위치", "좌측 방향 지시등 켜짐", "우측 방향 지시등 스위치", "우측 방향 지시등 켜짐", "모든 방향 지시등 꺼짐", "비상등 스위치", "비상등 꺼짐", "비상등 켜짐", "비상등 1회 깜빡임", "비상등 2회 깜빡임", "비상등 3회 깜빡임", "헤드라이트 자동", "헤드라이트 스위치", "헤드라이트 꺼짐", "헤드라이트 켜짐", "하이빔 스위치", "하이빔 꺼짐", "하이빔 켜짐", "하이빔 플래시 스위치", "하이빔 플래시 꺼짐", "하이빔 플래시 켜짐", "하이빔 3회 점멸")),
            ActionGroup("안개등 제어", arrayOf("전면 안개등 점멸 스위치", "전면 안개등 점멸 끄기", "전면 안개등 점멸 켜기", "전면 안개등 자동 스위치", "전면 안개등 자동 끄기", "전면 안개등 자동 켜기", "후면 안개등 점멸 스위치", "후면 안개등 점멸 끄기", "후면 안개등 점멸 켜기", "후면 안개등 자동 스위치", "후면 안개등 자동 끄기", "후면 안개등 자동 켜기")),
            ActionGroup("경적 제어", arrayOf("경적 스위치", "경적 끄기", "경적 켜기", "펄스 경적 스위치", "펄스 경적 끄기", "펄스 경적 켜기", "경적 인사1", "경적 인사2(차량 흔들기)", "경적 인사3(차량 흔들기)", "경적 가볍게 1회", "경적 가볍게 2회", "경적 가볍게 3회", "경적 가볍게 4회", "경적 가볍게 5회", "경적 1회", "경적 2회", "경적 3회", "경적 4회")),
            ActionGroup("미디어 제어", arrayOf("좌측 조그휠 버튼 누름 (음소거)", "재생/일시 정지", "볼륨 +1", "볼륨 -1", "이전 노래", "다음 노래", "음성 인식")),
            ActionGroup("모듈 제어", arrayOf("긴 방울 소리 재생", "긴 방울 소리 1회", "긴 방울 소리 2회", "긴 방울 소리 3회", "긴 방울 소리 4회", "긴 방울 소리 5회", "재생 알림음1", "재생 알림음2", "재생 알림음3", "재생 알림음4", "재생 알림음5", "재생 알림음6", "재생 알림음7", "모듈 활성화/비활성화(메인 모듈 스위치)", "모듈 비활성화(메인 모듈 스위치)", "모듈 활성화(메인 모듈 스위치)", "모듈 재부팅")),
            ActionGroup("셀룰러 제어 (4G)", arrayOf("4G 네트워크 켜기/끄기", "4G 네트워크 끄기", "4G 네트워크 켜짐")),
            ActionGroup("차량용 LED 디스플레이 (외부 액세서리)", arrayOf("LED 화면 전원/부저 스위치", "LED 화면 전원 끄기", "LED 화면 전원 켜기", "LED 화면 1번 키(전원)", "LED 화면 2번 키", "LED 화면 3번 키", "LED 화면 4번 키", "LED 화면 5번 키", "LED 화면 6번 키", "LED 화면 7번 키", "LED 화면 8번 키", "LED 화면 9번 키", "LED 화면 10번 키", "LED 화면 11번 키", "LED 화면 12번 키", "LED 화면 13번 키", "LED 화면 14번 키", "LED 화면 15번 키", "LED 화면 16번 키", "LED 화면 17번 키", "LED 화면 18번 키"))
        )
        lateinit var render: () -> Unit
        fun chooseAction(key: String) {
            val choices = arrayOf("작업 없음(기본값)") + actionGroups.map { it.label }
            AlertDialog.Builder(this).setTitle("블루투스 버튼 동작")
                .setItems(choices) { _, choice ->
                    if (choice == 0) {
                        prefs.edit().putString(key, choices[0]).apply(); render()
                    } else {
                        val group = actionGroups[choice - 1]
                        AlertDialog.Builder(this).setTitle(group.label)
                            .setItems(group.actions) { _, action ->
                                prefs.edit().putString(key, group.actions[action]).apply(); render()
                            }.show()
                    }
                }.show()
        }
        fun save() = prefs.edit().putStringSet("ble_button_names", LinkedHashSet(names)).apply()
        render = {
            content.removeAllViews()
            val toolbar = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), 0, dp(18), 0)
                setBackgroundColor(Color.rgb(240, 240, 240))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52)).apply { setMargins(dp(8), dp(4), dp(8), 0) }
            }
            toolbar.addView(TextView(this).apply {
                // Original WXML: iconfont ziyuan helpicon (E62C).
                text = "\uE62C"; typeface = sourceIconFont; textSize = 20f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(144, 144, 144)); layoutParams = LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener {
                    val entry = SourceHelp.features.getValue("ble_button")
                    AlertDialog.Builder(this@OriginalFeatureActivity)
                        .setTitle(entry.title)
                        .setMessage(entry.body)
                        .setPositiveButton("확인", null).show()
                }
            })
            toolbar.addView(TextView(this).apply {
                text = "블루투스 버튼"; textSize = 16f; setTextColor(getColor(R.color.colorText))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            fun tool(symbol: String, action: () -> Unit) = TextView(this).apply {
                text = symbol; typeface = sourceIconFont; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.rgb(100, 100, 100))
                layoutParams = LinearLayout.LayoutParams(dp(44), ViewGroup.LayoutParams.MATCH_PARENT)
                setOnClickListener { action() }
            }
            // Original WXML: tianjia / shanchu / bangding.
            toolbar.addView(tool("\uE615") {
                val input = EditText(this).apply { hint = "블루투스 버튼 이름"; setSingleLine() }
                AlertDialog.Builder(this).setTitle("블루투스 버튼 추가").setView(input)
                    .setNegativeButton("취소", null).setPositiveButton("추가") { _, _ ->
                        names.add(input.text.toString().ifBlank { "블루투스 버튼" }); save(); render()
                    }.show()
            })
            toolbar.addView(tool("\uE74B") {
                if (names.isNotEmpty()) AlertDialog.Builder(this).setTitle("블루투스 버튼 삭제")
                    .setMessage("등록된 버튼을 모두 삭제할까요?").setNegativeButton("취소", null)
                    .setPositiveButton("삭제") { _, _ -> names.clear(); save(); render() }.show()
            })
            toolbar.addView(tool("\uE618") {
                startActivity(android.content.Intent(this, OriginalFeatureActivity::class.java).putExtra(EXTRA_PAGE, BLE_HOST))
            })
            content.addView(toolbar)
            if (names.isEmpty()) {
                content.addView(TextView(this).apply {
                    text = "블루투스 버튼 목록이 비어 있습니다"; textSize = 19f; gravity = Gravity.CENTER
                    setTextColor(Color.rgb(246, 147, 31)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
                })
            } else names.forEachIndexed { index, name ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; background = getDrawable(R.drawable.ble_button_command_card)
                    setPadding(dp(1), dp(1), dp(1), dp(1))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(8), dp(11), dp(8), 0) }
                }
                // Original card header: title at left, then xiugai/remove icon actions at right.
                val header = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL
                    setBackgroundColor(Color.rgb(120, 195, 175)); setPadding(dp(14), 0, dp(8), 0)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
                }
                header.addView(TextView(this).apply {
                    text = "${index + 1}. $name"; textSize = 16f; setTypeface(null, Typeface.BOLD)
                    gravity = Gravity.CENTER_VERTICAL; setTextColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
                fun headerIcon(glyph: String, action: () -> Unit) = TextView(this).apply {
                    text = glyph; typeface = sourceIconFont; textSize = 21f; gravity = Gravity.CENTER
                    setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(dp(46), ViewGroup.LayoutParams.MATCH_PARENT)
                    setOnClickListener { action() }
                }
                header.addView(headerIcon("\uE8CF") {
                    val input = EditText(this).apply { setText(name); setSingleLine(); selectAll() }
                    AlertDialog.Builder(this).setTitle("블루투스 버튼 이름 변경").setView(input)
                        .setNegativeButton("취소", null).setPositiveButton("저장") { _, _ ->
                            val renamed = input.text.toString().trim()
                            if (renamed.isBlank() || (renamed != name && names.contains(renamed))) {
                                Toast.makeText(this, "사용할 수 없는 버튼 이름입니다", Toast.LENGTH_SHORT).show()
                            } else if (renamed != name) {
                                val oldSingle = "ble_button_click_$name"
                                val oldDouble = "ble_button_double_$name"
                                val editor = prefs.edit()
                                prefs.getString(oldSingle, null)?.let { editor.putString("ble_button_click_$renamed", it) }
                                prefs.getString(oldDouble, null)?.let { editor.putString("ble_button_double_$renamed", it) }
                                editor.remove(oldSingle).remove(oldDouble).apply()
                                names[index] = renamed; save(); render()
                            }
                        }.show()
                })
                header.addView(headerIcon("\uE74B") {
                    AlertDialog.Builder(this).setTitle("블루투스 버튼 삭제")
                        .setMessage("'$name' 버튼을 삭제할까요?").setNegativeButton("취소", null)
                        .setPositiveButton("삭제") { _, _ ->
                            names.removeAt(index); save()
                            prefs.edit().remove("ble_button_click_$name").remove("ble_button_double_$name").apply()
                            render()
                        }.show()
                })
                card.addView(header)
                fun actionRow(label: String, key: String) = LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(14), 0, dp(10), 0)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = label; textSize = 16f; setTextColor(Color.rgb(85, 85, 85))
                        layoutParams = LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.MATCH_PARENT)
                        gravity = Gravity.CENTER_VERTICAL
                    })
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "${prefs.getString(key, "작업 없음(기본값)")}   ›"
                        textSize = 16f; setTextColor(Color.rgb(68, 68, 68)); gravity = Gravity.CENTER_VERTICAL
                        background = getDrawable(R.drawable.original_picker); setPadding(dp(10), 0, dp(8), 0)
                        layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
                        setOnClickListener {
                            chooseAction(key)
                        }
                    })
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "테스트"; textSize = 14f; setTextColor(getColor(R.color.colorPrimary)); gravity = Gravity.CENTER
                        paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
                        layoutParams = LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.MATCH_PARENT)
                        setOnClickListener { android.widget.Toast.makeText(this@OriginalFeatureActivity, "로컬 미리보기: 차량에는 전송하지 않았습니다", android.widget.Toast.LENGTH_SHORT).show() }
                    })
                }
                card.addView(actionRow("한 번 클릭", "ble_button_click_$name"))
                card.addView(actionRow("더블 클릭", "ble_button_double_$name"))
                content.addView(card)
            }
        }
        render()
    }

    /* pages/batteryInfo: three underlined tabs and a centered white 84% rounded panel. */
    private fun batteryPage(content: LinearLayout) {
        val tabs = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(16) }
        }
        listOf("구동 배터리", "셀 전압", "DCDC 상태").forEachIndexed { index, label ->
            tabs.addView(TextView(this).apply {
                text = label; textSize = 16f; gravity = Gravity.CENTER
                setTextColor(if (index == batterySelect) getColor(R.color.colorPrimary) else Color.rgb(68,68,68))
                if (index == batterySelect) setTypeface(null, android.graphics.Typeface.BOLD)
                setOnClickListener {
                    batterySelect = index
                    content.removeAllViews()
                    batteryPage(content)
                }
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            })
        }
        content.addView(tabs)
        content.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3))
            repeat(3) { index ->
                addView(View(this@OriginalFeatureActivity).apply {
                    setBackgroundColor(if (index == batterySelect) getColor(R.color.colorPrimary) else Color.rgb(241, 241, 241))
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                })
            }
        })
        content.addView(TextView(this).apply {
            text = "이 데이터는 참고용이며 제조사 공식 데이터를 우선합니다"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(187, 187, 187))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)).apply { topMargin = dp(8) }
        })
        val sourcePanelWidth = (resources.displayMetrics.widthPixels / resources.displayMetrics.density * 0.84f).toInt()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = getDrawable(R.drawable.original_white_card)
            layoutParams = LinearLayout.LayoutParams(dp(sourcePanelWidth), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
                bottomMargin = dp(12)
            }
        }
        if (batterySelect == 0) card.addView(batteryRow("누적 주행거리", "0 KM", Color.rgb(68,68,68), bold = true))
        if (batterySelect == 1) card.addView(batteryRow("읽기 대기 중", "", Color.rgb(170,170,170), bold = true))
        if (batterySelect == 2) card.addView(batteryRow("차량 DCDC 컨버터 데이터", "", Color.rgb(68,68,68), bold = true))
        val rows = when (batterySelect) {
            1 -> listOf("최고" to "0 V", "최저" to "0 V", "평균" to "0 V", "전압 편차" to "0 mV")
            2 -> listOf("입력 전압" to "0 V", "출력 전압" to "0 V", "출력 전류" to "0 A", "출력 전력" to "0 W")
            else -> listOf(
                "총 전압" to "0 V", "총 전류" to "0 A", "총 전력" to "0 KW", "누적 충전량" to "0 KWH",
                "누적 방전량" to "0 KWH", "셀 최고" to "0 V", "셀 최저" to "0 V", "배터리 전압 편차" to "0 mV",
                "출고 용량" to "설정", "남은 전력량" to "0 KWH", "예비 전력량" to "0 KWH", "남은 주행거리" to "0 KM",
                "차량 시스템 SOC" to "0 %", "실제 SOC" to "0 %", "배터리 온도" to "0 ℃", "프리컨디셔닝 중" to "아니요"
            )
        }
        rows.forEach { (name, value) ->
            val color = when (name) {
                "최고" -> Color.rgb(246,147,31)
                "최저" -> Color.rgb(55,152,255)
                "평균" -> getColor(R.color.colorPrimary)
                else -> Color.rgb(68,68,68)
            }
            card.addView(batteryRow(name, value, color))
        }
        content.addView(card)
    }

    private fun batteryRow(name: String, value: String, color: Int, bold: Boolean = false) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(36))
        addView(TextView(this@OriginalFeatureActivity).apply {
            text = name
            textSize = 16f
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            gravity = Gravity.CENTER_VERTICAL
        })
        addView(TextView(this@OriginalFeatureActivity).apply {
            text = value
            textSize = 16f
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        })
    }

    /* pages/backup/backup: query bar, backup cards, share state, restore and delete. */
    private fun backupPage(content: LinearLayout) {
        data class BackupEntry(val name: String, val time: String, var share: Boolean)
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val entries = prefs.getString("backup_entries", "")
            .orEmpty().split('\u001e').filter { it.isNotBlank() }.mapNotNull { row ->
                val parts = row.split('\u001f')
                if (parts.size == 3) BackupEntry(parts[0], parts[1], parts[2] == "1") else null
            }.toMutableList()
        fun persist() = prefs.edit().putString("backup_entries", entries.joinToString("\u001e") { "${it.name}\u001f${it.time}\u001f${if (it.share) 1 else 0}" }).apply()
        fun renderList(list: LinearLayout) {
            list.removeAllViews()
            if (entries.isNotEmpty()) entries.forEachIndexed { index, item ->
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; background = getDrawable(R.drawable.original_ble_card)
                    setPadding(dp(1), dp(1), dp(1), dp(1))
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(8), dp(8), dp(8), 0) }
                }
                card.addView(LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(2))
                    addView(TextView(this@OriginalFeatureActivity).apply { text = item.name; textSize = 16f; setTextColor(Color.rgb(85,85,85)) })
                    addView(TextView(this@OriginalFeatureActivity).apply { text = item.time; textSize = 13f; setTextColor(Color.rgb(102,102,102)) })
                })
                card.addView(LinearLayout(this).apply {
                    gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(2), dp(12), dp(8))
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "백업"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(getColor(R.color.colorPrimary))
                        layoutParams = LinearLayout.LayoutParams(dp(64), dp(36)); setOnClickListener { Toast.makeText(this@OriginalFeatureActivity, "설정 백업을 갱신했습니다", Toast.LENGTH_SHORT).show() }
                    })
                    addView(android.widget.CheckBox(this@OriginalFeatureActivity).apply {
                        text = "공유 허용"; textSize = 14f; isChecked = item.share
                        layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(10) }
                        setOnCheckedChangeListener { _, checked -> item.share = checked; persist() }
                    })
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "복원"; textSize = 15f; gravity = Gravity.CENTER; setTextColor(Color.rgb(51,166,233)); background = getDrawable(R.drawable.original_picker)
                        layoutParams = LinearLayout.LayoutParams(dp(64), dp(36)); setOnClickListener { Toast.makeText(this@OriginalFeatureActivity, "디버그 모드: '${item.name}' 복원을 준비했습니다", Toast.LENGTH_SHORT).show() }
                    })
                })
                list.addView(card)
            }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = getDrawable(R.drawable.original_ble_card)
            setPadding(dp(1), dp(1), dp(1), dp(1))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(dp(8), dp(8), dp(8), 0) }
        }
        card.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), 0, dp(14), 0)
            addView(TextView(this@OriginalFeatureActivity).apply { text = "백업 조회(내 기기 ID)"; textSize = 16f; setTypeface(null, android.graphics.Typeface.BOLD); setTextColor(Color.rgb(102,102,102)); layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f); gravity = Gravity.CENTER_VERTICAL })
            addView(TextView(this@OriginalFeatureActivity).apply { text = "비워 두면 현재 기기 ID를 사용합니다"; textSize = 12f; setTextColor(Color.rgb(102,102,102)); gravity = Gravity.CENTER_VERTICAL })
        })
        val queryRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(4), dp(14), dp(8)); orientation = LinearLayout.HORIZONTAL
            addView(TextView(this@OriginalFeatureActivity).apply { text="기기 ID"; textSize=16f; layoutParams=LinearLayout.LayoutParams(dp(92),dp(42)); gravity=Gravity.CENTER_VERTICAL })
        }
        val deviceInput = android.widget.EditText(this).apply { hint="기기 ID"; maxLines = 1; setTextColor(getColor(R.color.colorPrimary)); layoutParams=LinearLayout.LayoutParams(0,dp(42),1f) }
        queryRow.addView(deviceInput)
        val backupList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        queryRow.addView(TextView(this).apply {
            text="조회"; textSize=16f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); setBackgroundColor(getColor(R.color.colorPrimary)); layoutParams=LinearLayout.LayoutParams(dp(66),dp(42)).apply { marginStart=dp(8) }
            setOnClickListener {
                if (entries.isEmpty()) {
                    val id = deviceInput.text.toString().trim().ifBlank { "내 기기" }
                    val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.KOREA).format(java.util.Date())
                    entries.add(BackupEntry("$id 설정", time, false)); persist()
                }
                renderList(backupList)
            }
        })
        card.addView(queryRow)
        content.addView(card)
        content.addView(backupList)
        content.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(dp(18), 0, dp(18), 0)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50))
            addView(TextView(this@OriginalFeatureActivity).apply { text = ""; textSize = 15f; setTextColor(Color.rgb(102,102,102)); layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
            addView(TextView(this@OriginalFeatureActivity).apply {
                text="백업 삭제"; textSize=16f; gravity=Gravity.CENTER; setTextColor(Color.rgb(246,147,31)); layoutParams=LinearLayout.LayoutParams(dp(96),dp(42))
                setOnClickListener { if (entries.isNotEmpty()) AlertDialog.Builder(this@OriginalFeatureActivity).setTitle("백업 삭제").setMessage("모든 백업을 삭제할까요?").setNegativeButton("취소", null).setPositiveButton("삭제") { _, _ -> entries.clear(); persist(); renderList(backupList) }.show() }
            })
        })
        renderList(backupList)
    }

    /* pages/rgb: fixed two-tab command editor, not a generic settings list. */
    private fun rgbPage(content: LinearLayout) {
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        val countKey = "rgb_card_count_$rgbSelect"
        var cardCount = prefs.getInt(countKey, 1)
        fun refresh() { content.removeAllViews(); rgbPage(content) }
        val top = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(Color.rgb(241,241,241)); setPadding(0,dp(8),0,0) }
        top.addView(LinearLayout(this).apply {
            gravity=Gravity.CENTER; orientation=LinearLayout.HORIZONTAL; layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(48))
            listOf("구역 연동", "차량 전체 효과").forEachIndexed { i, t -> addView(TextView(this@OriginalFeatureActivity).apply {
                text=t; textSize=16f; gravity=Gravity.CENTER; setTextColor(if(i==rgbSelect)getColor(R.color.colorPrimary) else Color.rgb(68,68,68)); if(i==rgbSelect)setTypeface(null,android.graphics.Typeface.BOLD)
                setOnClickListener { rgbSelect=i; content.removeAllViews(); rgbPage(content) }
                layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1f)
            }) }
        })
        // Original rgb.wxml: visible help_RGB glyph overlays the first tab row.
        top.addView(TextView(this).apply {
            text = "\uE62C"; typeface = sourceIconFont; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(102, 102, 102))
            setOnClickListener {
                val entry = SourceHelp.features.getValue("rgb")
                AlertDialog.Builder(this@OriginalFeatureActivity)
                    .setTitle(entry.title).setMessage(entry.body).setPositiveButton("확인", null).show()
            }
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply {
                marginStart = dp(20); topMargin = -dp(34)
            }
        })
        top.addView(LinearLayout(this).apply {
            gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL; setPadding(0,0,dp(18),0); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(42))
            addView(TextView(this@OriginalFeatureActivity).apply { text="\uE615"; typeface=sourceIconFont; textSize=25f; gravity=Gravity.CENTER; setTextColor(Color.rgb(68,68,68)); layoutParams=LinearLayout.LayoutParams(dp(54),ViewGroup.LayoutParams.MATCH_PARENT); setOnClickListener { prefs.edit().putInt(countKey, cardCount + 1).apply(); refresh() } })
            addView(TextView(this@OriginalFeatureActivity).apply { text="\uE74B"; typeface=sourceIconFont; textSize=20f; gravity=Gravity.CENTER; setTextColor(Color.rgb(102,102,102)); layoutParams=LinearLayout.LayoutParams(dp(54),ViewGroup.LayoutParams.MATCH_PARENT); setOnClickListener { if (cardCount > 0) AlertDialog.Builder(this@OriginalFeatureActivity).setTitle("모든 명령을 삭제하시겠습니까?").setNegativeButton("취소", null).setPositiveButton("삭제") { _, _ -> prefs.edit().putInt(countKey, 0).apply(); refresh() }.show() } })
        })
        top.addView(TextView(this).apply {
            text=if(rgbSelect==0) "이 기능을 사용하려면 앰비언트 라이트 모듈이 필요합니다" else "차량에 순정 앰비언트 라이트가 있어야 합니다"
            textSize=13f; gravity=Gravity.CENTER; setTextColor(Color.rgb(187,187,187)); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(40))
        })
        content.addView(top)
        if (cardCount == 0) content.addView(TextView(this).apply { text="효과 목록이 비어 있습니다"; textSize=19f; gravity=Gravity.CENTER; setTextColor(Color.rgb(246,147,31)); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(48)) })
        repeat(cardCount) { index ->
            val card=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=getDrawable(R.drawable.original_ble_card); setPadding(dp(1),dp(1),dp(1),dp(1)); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT).apply{setMargins(dp(8),dp(11),dp(8),0)} }
            card.addView(LinearLayout(this).apply {
                gravity=Gravity.CENTER_VERTICAL; setPadding(dp(14),0,dp(8),0); setBackgroundColor(Color.rgb(230,230,230)); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(48))
                val commandName = if (index == 0) {
                    if (rgbSelect == 0) "방향지시등 연동" else "기본 효과"
                } else "빠른 명령을 선택하세요"
                addView(TextView(this@OriginalFeatureActivity).apply { text="${index + 1}. $commandName"; textSize=17f; setTypeface(null,android.graphics.Typeface.BOLD); setTextColor(Color.rgb(85,85,85)); layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f) })
                addView(TextView(this@OriginalFeatureActivity).apply {
                    text="\uE62C"; typeface=sourceIconFont; textSize=18f; gravity=Gravity.CENTER; setTextColor(Color.rgb(102,102,102))
                    layoutParams=LinearLayout.LayoutParams(dp(34),ViewGroup.LayoutParams.MATCH_PARENT)
                    setOnClickListener {
                        val entry = SourceHelp.features.getValue("rgb_effect")
                        AlertDialog.Builder(this@OriginalFeatureActivity)
                            .setTitle(entry.title).setMessage(entry.body).setPositiveButton("확인", null).show()
                    }
                })
                addView(TextView(this@OriginalFeatureActivity).apply { text="\uE74B"; typeface=sourceIconFont; textSize=19f; gravity=Gravity.CENTER; setTextColor(Color.rgb(85,85,85)); layoutParams=LinearLayout.LayoutParams(dp(40),ViewGroup.LayoutParams.MATCH_PARENT); setOnClickListener { AlertDialog.Builder(this@OriginalFeatureActivity).setTitle("이 명령을 삭제하시겠습니까?").setNegativeButton("취소", null).setPositiveButton("삭제") { _, _ -> prefs.edit().putInt(countKey, (cardCount - 1).coerceAtLeast(0)).apply(); refresh() }.show() } })
            })
            fun settingRow(label: String, value: String, test: Boolean = false) {
                card.addView(LinearLayout(this@OriginalFeatureActivity).apply {
                    gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), 0, dp(12), 0)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = label; textSize = 16f; setTextColor(Color.rgb(85,85,85)); gravity = Gravity.CENTER_VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                    })
                    if (test) addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "테스트"; textSize = 14f; gravity = Gravity.CENTER; setTextColor(getColor(R.color.colorPrimary))
                        background = getDrawable(R.drawable.original_picker)
                        layoutParams = LinearLayout.LayoutParams(dp(62), dp(32)).apply { marginEnd = dp(9) }
                        setOnClickListener { Toast.makeText(this@OriginalFeatureActivity, "로컬 미리보기: 차량에는 전송하지 않았습니다", Toast.LENGTH_SHORT).show() }
                    })
                    addView(TextView(this@OriginalFeatureActivity).apply {
                        text = "$value  ›"; textSize = 14f; setTextColor(Color.rgb(85,85,85)); gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
                        layoutParams = LinearLayout.LayoutParams(if (test) dp(150) else dp(222), ViewGroup.LayoutParams.MATCH_PARENT)
                        setOnClickListener { Toast.makeText(this@OriginalFeatureActivity, "로컬 화면 미리보기입니다", Toast.LENGTH_SHORT).show() }
                    })
                })
            }
            settingRow("앰비언트 라이트", if (rgbSelect == 0) "오른쪽 앰비언트 라이트" else "왼쪽 앰비언트 라이트")
            settingRow("효과", "사용자 설정", test = true)
            card.addView(LinearLayout(this@OriginalFeatureActivity).apply {
                gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL; setPadding(dp(14), 0, dp(12), 0)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52))
                addView(TextView(this@OriginalFeatureActivity).apply { text="색상"; textSize=16f; setTextColor(Color.rgb(85,85,85)); layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.MATCH_PARENT,1f); gravity=Gravity.CENTER_VERTICAL })
                addView(TextView(this@OriginalFeatureActivity).apply { text=""; setBackgroundColor(Color.rgb(255,0,255)); layoutParams=LinearLayout.LayoutParams(dp(28),dp(28)).apply { marginEnd=dp(9) } })
                addView(TextView(this@OriginalFeatureActivity).apply { text="FF00FF  ›"; textSize=14f; setTextColor(Color.rgb(85,85,85)); gravity=Gravity.CENTER_VERTICAL or Gravity.RIGHT; layoutParams=LinearLayout.LayoutParams(dp(92),ViewGroup.LayoutParams.MATCH_PARENT) })
            })
            settingRow("밝기", "고정 밝기 100%")
            settingRow("그라데이션 속도", "끄기(기본값)")
            if (index >= 1) settingRow("점멸 속도", "끄기(기본값)")
            content.addView(card)
        }
    }

    private fun gaugePage(content: LinearLayout) {
        data class GaugeOption(val id: String, val title: String, val options: List<String>)
        val settings = listOf(
            GaugeOption("gaugeType", "계기판 스타일", listOf("전체 기능 계기판(기본값)", "간편 계기판", "새 계기판")),
            GaugeOption("gaugeAspect", "계기판 테마", listOf("차량 시스템 연동(기본값)", "다크 테마", "라이트 테마")),
            GaugeOption("gaugeAspectBackground", "어두운 배경", listOf("검정 배경 이미지(기본값)", "순수 검정 배경")),
            GaugeOption("gaugeLeftBottom", "왼쪽 아래 표시", listOf("누적 주행거리(기본값)", "고도", "베이징 시간", "주행 시간", "자동 순환 표시")),
            GaugeOption("gaugeRightBottom", "오른쪽 아래 표시", listOf("배터리 잔량(기본값)", "남은 주행거리", "배터리 셀 전압", "구동 배터리 온도", "자동 순환 표시")),
            GaugeOption("gaugeTurnSignalStyle", "방향지시등 스타일", listOf("그라데이션 배경(기본값)", "화살표 표시")),
            GaugeOption("gaugeBrakeLight", "브레이크등 표시", listOf("켜기(기본값)", "끄기")),
            GaugeOption("gaugeHandsOn", "스티어링 휠 잡기 알림", listOf("켜기(기본값)", "끄기")),
            GaugeOption("gaugeRainbow", "AP 레인보우 로드", listOf("끄기(기본값)", "켜기")),
            GaugeOption("gaugeAir", "공조 데이터 표시", listOf("켜기(기본값)", "끄기"))
        )
        val prefs = getSharedPreferences("original_a3_profile", MODE_PRIVATE)
        settings.forEach { setting ->
            content.addView(LinearLayout(this).apply {
                orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(14),0,dp(14),0)
                layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(54))
                addView(TextView(this@OriginalFeatureActivity).apply { text=setting.title; textSize=17f; setTextColor(Color.rgb(85,85,85)); layoutParams=LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f) })
                addView(TextView(this@OriginalFeatureActivity).apply {
                    fun render() { text = setting.options[prefs.getInt("gauge_${setting.id}", 0).coerceIn(0, setting.options.lastIndex)] + "  ›" }
                    textSize=16f; gravity=Gravity.CENTER; setTextColor(Color.rgb(68,68,68)); background=getDrawable(R.drawable.original_picker); layoutParams=LinearLayout.LayoutParams(dp(220),dp(38)); render()
                    setOnClickListener { AlertDialog.Builder(this@OriginalFeatureActivity).setTitle(setting.title).setSingleChoiceItems(setting.options.toTypedArray(), prefs.getInt("gauge_${setting.id}", 0)) { dialog, which -> prefs.edit().putInt("gauge_${setting.id}", which).apply(); render(); dialog.dismiss() }.show() }
                })
            })
        }
        content.addView(TextView(this).apply {
            text="기본값 복원"; textSize=16f; gravity=Gravity.CENTER; setTextColor(Color.rgb(246,147,31)); layoutParams=LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,dp(54))
            setOnClickListener { AlertDialog.Builder(this@OriginalFeatureActivity).setTitle("휴대폰 계기판 설정").setMessage("계기판 설정을 기본값으로 복원할까요?").setNegativeButton("취소", null).setPositiveButton("복원") { _, _ -> prefs.edit().apply { settings.forEach { remove("gauge_${it.id}") } }.apply(); content.removeAllViews(); gaugePage(content) }.show() }
        })
    }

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
