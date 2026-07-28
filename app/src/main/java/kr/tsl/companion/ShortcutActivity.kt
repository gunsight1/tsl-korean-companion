package kr.tsl.companion

import android.graphics.Color
import android.graphics.Typeface
import android.content.SharedPreferences
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

/** Reconstructed pages/btn/btn list: add, delete, order and two source pickers per command. */
class ShortcutActivity : AppCompatActivity() {
    private data class Command(
        var binding: String,
        var action: String,
        val moduleIndex: Int? = null,
        val rawBinding: Int? = null,
        val rawAction: Int? = null
    )
    private val commands = mutableListOf<Command>()
    private var moduleCommands: List<Pair<Int, Int>> = emptyList()
    private var moduleSyncPending = true
    private val modulePrefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == "shortcut_module_raw") {
            runOnUiThread {
                loadModuleCommands()
                moduleSyncPending = false
                render()
            }
        }
    }
    private val moduleButtonNames = mapOf(
        38 to "왼쪽 앞 창문 올림 키 2회 당김",
        39 to "오른쪽 앞 창문 올림 키 2회 당김",
        58 to "왼쪽 뒷 창문 올림 키 2회 당김",
        59 to "오른쪽 뒷 창문 올림 키 2회 당김",
        66 to "왼쪽 앞 창문 올림 키 3회 당김",
        67 to "오른쪽 앞 창문 올림 키 3회 당김",
        68 to "왼쪽 뒷 창문 올림 키 3회 당김",
        69 to "오른쪽 뒷 창문 올림 키 3회 당김",
        10 to "왼쪽 앞 천장등 길게 누르기",
        12 to "오른쪽 앞 천장등 길게 누르기",
        14 to "왼쪽 뒷 천장등 길게 누르기",
        16 to "오른쪽 뒷 천장등 길게 누르기"
    )
    private val moduleActionNames = mapOf(
        0 to "작업 없음(기본값)",
        11 to "오른쪽 앞문 열기/닫기",
        12 to "왼쪽 뒷문 열기/닫기",
        13 to "오른쪽 뒷문 열기/닫기",
        43 to "사이드미러 접기/펼치기",
        44 to "사이드미러 위/아래 전환(R단 조건)",
        70 to "작업 없음(기본값)",
        127 to "오른쪽 앞문 열기"
    )
    private lateinit var list: LinearLayout
    private val sourceIconFont by lazy { Typeface.createFromAsset(assets, "iconfont.ttf") }
    private val bindings = arrayOf(
        "조명 버튼 (신형 Model S/X 지원 중)", "요추 지지 조절 버튼 (신형 Model S/X 지원 중)", "스티어링 휠 버튼", "커스텀 버튼 (조합 버튼)", "창문 버튼", "경적 버튼", "트렁크 접이식 버튼(구형 Model Y)", "하이빔 레버 (구형 Model 3/Y)", "하이빔 버튼 (신형 Model 3/Y/S/X)", "음성 명령 버튼 (신형 3/Y/S/X)", "카메라 버튼 (신형 3/Y/S/X)", "차량 이벤트", "속도 이벤트", "스티어링 휠 이벤트", "안전 이벤트 (TSL 8/9)", "조명 이벤트", "도어 이벤트", "기어 변경 이벤트", "안전벨트 이벤트 (신형 Model S/X 지원 중)", "시트 이벤트 (신형 Model S/X 지원 중)"
    )
    private val bindingEvents = linkedMapOf(
        "시트 조절" to arrayOf("운전석 앞으로 이동", "운전석 뒤로 이동", "조수석 앞으로 이동", "조수석 뒤로 이동"),
        "시트 메모리" to arrayOf("운전석 메모리 1", "운전석 메모리 2", "조수석 메모리 1", "조수석 퀸 모드"),
        "도어 제어" to arrayOf("운전석 도어 스위치", "조수석 도어 스위치", "프렁크 스위치", "트렁크 스위치"),
        "오토파일럿 (운전자 보조)" to arrayOf("AP 보조운전 스위치", "AP 자동 복구", "속도 +1", "차간 거리 +1"),
        "사이드미러" to arrayOf("사이드미러 접기/펼치기", "사이드미러 위/아래 전환(R단 조건)"),
        "기어 제어" to arrayOf("기어 D 변속", "기어 R 변속", "기어 P 변속", "기어 D/R 스위치"),
        "배터리&충전" to arrayOf("프리컨디셔닝 스위치", "충전구 커버 스위치", "충전 락 잠금 해제"),
        "잠금 / 잠금 해제" to arrayOf("도어 잠금 및 해제", "도어 잠금", "도어 잠금 해제", "키즈락 장치 창문 잠금"),
        "차량 제어" to arrayOf("글로브 박스 열기", "와이퍼 1회", "측/후면 카메라 스위치", "스포츠 모드 스위치"),
        "정차 모드" to arrayOf("정차 모드 차량 설정에 따름", "정차 모드 홀드", "정차 모드 저속 (크립)", "정차 모드 회전 (롤)"),
        "조명 제어" to arrayOf("실내등 스위치", "좌측 방향지시등 스위치", "우측 방향지시등 스위치", "비상등 스위치", "하이빔 스위치"),
        "안개등 제어" to arrayOf("전면 안개등 점멸 스위치", "전면 안개등 자동 스위치", "후면 안개등 점멸 스위치", "후면 안개등 자동 스위치"),
        "경적 제어" to arrayOf("경적 스위치", "펄스 경적 스위치", "경적 가볍게 1회", "경적 1회"),
        "미디어 제어" to arrayOf("재생/일시 정지", "볼륨 +1", "볼륨 -1", "이전 노래", "다음 노래"),
        "셀룰러 제어 (4G)" to arrayOf("4G 네트워크 켜기/끄기", "4G 네트워크 끄기", "4G 네트워크 켜짐"),
        "조명 버튼" to arrayOf("좌측 전면 실내등 더블 클릭", "우측 전면 실내등 더블 클릭", "비상등 버튼 길게 클릭"),
        "스티어링 휠 버튼" to arrayOf("좌측 스티어링 휠 더블 클릭", "우측 스티어링 휠 더블 클릭", "우측 스티어링 휠 위로", "우측 스티어링 휠 아래로"),
        "차량 이벤트" to arrayOf("차량 잠금 시", "차량 해제 시", "AP 보조 주행 켜짐", "차량 탑승 시", "차량 하차 시"),
        "속도 이벤트" to arrayOf("차량 속도 0일 때", "차량 속도 0보다 클 때", "차량 속도 5-10 구간", "과속 할 때"),
        "스티어링 휠 이벤트" to arrayOf("스티어링 휠 정면 복귀", "좌측 20도 이상 방향 전환", "우측 20도 이상 방향 전환"),
        "안전 이벤트" to arrayOf("AP 핸들 알림 시", "좌측 후방 사각지대 차량 있는 경우", "우측 후방 사각지대 차량 있는 경우"),
        "조명 이벤트" to arrayOf("하이빔 켜짐", "비상등 켜짐", "좌측 방향지시등 켜짐", "우측 방향지시등 켜짐"),
        "도어 이벤트" to arrayOf("운전석 도어 열릴 때", "조수석 도어 열릴 때", "모든 도어 닫을 때", "트렁크 열었을 때"),
        "기어 변경 이벤트" to arrayOf("P 변속 시", "R 변속 시", "N 변속 시", "D 변속 시"),
        "시트 이벤트 (신형 Model S/X 지원)" to arrayOf("운전석 시트 이동 시", "조수석 시트 이동 시", "운전석 시트 메모리 선택 시", "조수석 시트 메모리 선택 시"),
        "요추 지지 조절 버튼" to arrayOf("운전석 요추 지지 앞으로", "운전석 요추 지지 뒤로", "조수석 요추 지지 앞으로", "조수석 요추 지지 뒤로"),
        "커스텀 버튼 (조합 버튼)" to arrayOf("커스텀 버튼 1", "커스텀 버튼 2", "커스텀 버튼 길게 누르기", "커스텀 조합 버튼"),
        "창문 버튼" to arrayOf("운전석 창문 스위치", "조수석 창문 스위치", "후방 좌측 창문 스위치", "후방 우측 창문 스위치"),
        "경적 버튼" to arrayOf("경적 한 번 누르기", "경적 길게 누르기", "펄스 경적", "경적 연동 하이빔"),
        "하이빔 레버 / 버튼" to arrayOf("하이빔 점멸", "하이빔 켜기", "하이빔 끄기", "하이빔 연동 경적"),
        "음성 명령 버튼" to arrayOf("음성 명령 한 번 누르기", "음성 명령 길게 누르기"),
        "카메라 버튼" to arrayOf("카메라 열기", "후방 카메라 열기", "측면 카메라 열기"),
        "차량 LED 디스플레이" to arrayOf("LED 디스플레이 켜기", "LED 디스플레이 끄기", "LED 표시 전환")
    ).apply {
        put("스티어링 휠 버튼", arrayOf("좌측 스티어링 휠 더블 클릭", "우측 스티어링 휠 더블 클릭", "우측 스티어링 휠 위로", "우측 스티어링 휠 아래로", "우측 스티어링 휠 좌측으로 슬라이드", "우측 스티어링 휠 우측으로 슬라이드"))
        put("커스텀 버튼 (조합 버튼)", arrayOf("좌측 스티어링 휠 + 좌측 전면 실내등 클릭", "좌측 스티어링 휠 + 우측 전면 실내등 클릭", "좌측 스티어링 휠 + 비상등 버튼", "좌측 스티어링 휠 길게 클릭 + 좌측 스티어링 휠 위로 올리기", "좌측 스티어링 휠 길게 클릭 + 좌측 스티어링 휠 아래로 내리기", "우측 스티어링 휠 길게 클릭 + 우측 스티어링 휠 위로 올리기", "우측 스티어링 휠 길게 클릭 + 우측 스티어링 휠 아래로 내리기", "우측 스티어링 휠 클릭 + 좌측 도어 위로 당김", "우측 스티어링 휠 클릭 + 좌측 도어 아래로 누르기", "우측 스티어링 휠 클릭 + 우측 도어 위로 당김", "우측 스티어링 휠 클릭 + 우측 도어 아래로 누르기", "우측 스티어링 휠 클릭 + 좌측 2열 도어 위로 당김", "우측 스티어링 휠 클릭 + 좌측 2열 도어 아래로 누르기", "우측 스티어링 휠 클릭 + 우측 2열 도어 위로 당김", "우측 스티어링 휠 클릭 + 우측 2열 도어 아래로 누르기"))
        put("창문 버튼", arrayOf("좌측 도어 위로 버튼 2번 당김", "좌측 도어 위로 버튼 3번 당김", "우측 도어 위로 버튼 2번 당김", "우측 도어 위로 버튼 3번 당김", "좌측 2열 도어 위로 버튼 2번 당김", "좌측 2열 도어 위로 버튼 3번 당김", "우측 2열 도어 위로 버튼 2번 당김", "우측 2열 도어 위로 버튼 3번 당김"))
        put("경적 버튼", arrayOf("경적 버튼 1회", "경적 버튼 2회", "경적 버튼 3회", "경적 버튼 길게 누르기", "경적 버튼 길게 누르고 놓기", "경적 버튼 짧게 누르기 + 길게 누르기"))
        put("조명 버튼 (신형 Model S/X 지원 중)", arrayOf("좌측 전면 실내등 더블 클릭", "좌측 전면 실내등 길게 클릭", "좌측 전면 실내등 짧게 클릭+길게 클릭", "우측 전면 실내등 더블 클릭", "우측 전면 실내등 길게 클릭", "우측 전면 실내등 짧게 클릭+길게 클릭", "좌측 2열 실내등 더블 클릭", "좌측 2열 실내등 길게 클릭", "좌측 2열 실내등 짧게 클릭+길게 클릭", "우측 2열 실내등 더블 클릭", "우측 2열 실내등 길게 클릭", "우측 2열 실내등 짧게 클릭+길게 클릭", "비상등 버튼 길게 클릭"))
        put("요추 지지 조절 버튼 (신형 Model S/X 지원 중)", arrayOf("운전석 허리 받침 - 앞 버튼 더블 클릭", "운전석 허리 받침 - 앞 버튼 짧게 클릭+길게 클릭", "운전석 허리 받침 - 뒤 버튼 더블 클릭", "운전석 허리 받침 - 뒤 버튼 짧게 클릭+길게 클릭", "운전석 허리 받침 - 위 버튼 더블 클릭", "운전석 허리 받침 - 위 버튼 짧게 클릭+길게 클릭", "운전석 허리 받침 - 아래 버튼 더블 클릭", "운전석 허리 받침 - 아래 버튼 짧게 클릭+길게 클릭", "조수석 허리 받침 - 앞 버튼 더블 클릭", "조수석 허리 받침 - 앞 버튼 짧게 클릭+길게 클릭", "조수석 허리 받침 - 뒤 버튼 더블 클릭", "조수석 허리 받침 - 뒤 버튼 짧게 클릭+길게 클릭", "조수석 허리 받침 - 위 버튼 더블 클릭", "조수석 허리 받침 - 위 버튼 짧게 클릭+길게 클릭", "조수석 허리 받침 - 아래 버튼 더블 클릭", "조수석 허리 받침 - 아래 버튼 짧게 클릭+길게 클릭"))
        put("트렁크 접이식 버튼(구형 Model Y)", arrayOf("2열 좌측 접이식 버튼 1회 당김", "2열 좌측 접이식 버튼 2회 당김", "2열 좌측 접이식 버튼 길게 당김", "2열 좌측 접이식 버튼 짧게 당김 + 길게 당김", "2열 우측 접이식 버튼 1회 당김", "2열 우측 접이식 버튼 2회 당김", "2열 우측 접이식 버튼 길게 당김", "2열 우측 접이식 버튼 짧게 당김 + 길게 당김", "2열 좌측 접이식 버튼 1회 누르기", "2열 좌측 접이식 버튼 2회 누르기", "2열 좌측 접이식 버튼 길게 누르기", "2열 좌측 접이식 버튼 짧게 누르기 + 길게 누르기", "2열 중앙 접이식 버튼 1회 누르기", "2열 중앙 접이식 버튼 2회 누르기", "2열 중앙 접이식 버튼 길게 누르기", "2열 중앙 접이식 버튼 짧게 누르기 + 길게 누르기"))
        put("하이빔 레버 (구형 Model 3/Y)", arrayOf("상향등 레버 당김 1회", "상향등 레버 당김 2회", "상향등 레버 당김 3회", "상향등 레버 길게 당김", "상향등 레버 길게 당기고 놓을 때", "상향등 레버 짧게 당김 + 길게 당김"))
        put("하이빔 버튼 (신형 Model 3/Y/S/X)", arrayOf("상향등 버튼 1회 클릭", "상향등 버튼 2회 클릭", "상향등 버튼 3회 클릭"))
        put("음성 명령 버튼 (신형 3/Y/S/X)", arrayOf("음성 명령 버튼 1회 클릭", "음성 명령 버튼 2회 클릭", "음성 명령 버튼 3회 클릭", "음성 명령 버튼 길게 클릭", "음성 명령 버튼 짧게 클릭 + 길게 클릭"))
        put("카메라 버튼 (신형 3/Y/S/X)", arrayOf("카메라 버튼 1회 클릭", "카메라 버튼 2회 클릭", "카메라 버튼 3회 클릭", "카메라 버튼 길게 클릭", "카메라 버튼 짧게 클릭 + 길게 클릭"))
        put("차량 이벤트", arrayOf("차량 잠금 시", "차량 해제 시", "AP 보조 주행 켜짐", "AP 보조 주행 꺼짐", "주 전원이 켜지는 경우 (차량 탑승 시)", "주 전원이 꺼지는 경우 (차량 하차 시)", "충전 커버 열렸을 때", "충전 커버 닫았을 때", "브레이크 페달 깊게 밟았을 때", "브레이크 페달 밟았을 때", "브레이크 페달 놓을 때"))
        put("속도 이벤트", arrayOf("차량 속도 0일 때", "차량 속도 0보다 클 때", "차량 속도 5-10 구간", "차량 속도 15-20 구간", "차량 속도 25-30 구간", "차량 속도 35-40 구간", "차량 속도 45-50 구간", "차량 속도 55-60 구간", "지정 속도 일 때", "과속 할 때", "도로 제한 속도가 낮아진 경우", "도로 제한 속도가 높아진 경우"))
        put("스티어링 휠 이벤트", arrayOf("스티어링 휠 정면 복귀", "좌측 20도 이상 방향 전환", "좌측 45도 이상 방향 전환", "좌측 90도 이상 방향 전환", "우측 20도 이상 방향 전환", "우측 45도 이상 방향 전환", "우측 90도 이상 방향 전환"))
        put("안전 이벤트 (TSL 8/9)", arrayOf("AP 핸들 알림 시 (AP 잔소리 경고 TSL6 가능)", "AP 핸들 알림 해제 시", "좌측 후방 사각지대 차량 있는 경우", "좌측 후방 사각지대 차량 없는 경우", "우측 후방 사각지대 차량 있는 경우", "우측 후방 사각지대 차량 없는 경우"))
        put("조명 이벤트", arrayOf("헤드라이트 조명 켜져 있을 때", "헤드라이트 조명 꺼졌을 때", "브레이크등 켜졌을 때", "브레이크등 꺼질 때", "브레이크등 꺼진 경우(AP 상태)", "브레이크등 꺼진 경우(AP 아닌 상태)", "방향지시등 켜졌을 때", "좌측 방향지시등 켜졌을 때", "우측 방향지시등 켜졌을 때", "방향지시등 꺼졌을 때", "방향지시등 꺼졌을 때(AP 상태)", "방향지시등 꺼졌을 때(AP 아닌 상태)", "비상등 켜졌을 때", "비상등 꺼졌을 때"))
        put("도어 이벤트", arrayOf("좌측 도어 열릴 때", "좌측 도어 닫을 때", "우측 도어 열릴 때", "우측 도어 닫을 때", "좌측 2열 도어 열릴 때", "좌측 2열 도어 닫을 때", "우측 2열 도어 열릴 때", "우측 2열 도어 닫을 때", "어떠한 도어가 열릴 때", "모든 도어 닫을 때", "프렁크 열었을 때", "프렁크 닫았을 때", "트렁크 열었을 때", "트렁크 닫았을 때"))
        put("기어 변경 이벤트", arrayOf("P 변속 시", "R 변속 시", "N 변속 시", "D 변속 시"))
        put("안전벨트 이벤트 (신형 Model S/X 지원 중)", arrayOf("운전석 안전벨트 착용한 경우", "운전석 안전벨트 해제한 경우", "조수석 안전벨트 착용한 경우", "조수석 안전벨트 해제한 경우", "좌측 2열 안전벨트 착용한 경우", "좌측 2열 안전벨트 해제한 경우", "2열 안전벨트 착용한 경우", "2열 안전벨트 해제한 경우", "우측 2열 안전벨트 착용한 경우", "우측 2열 안전벨트 해제한 경우"))
        put("시트 이벤트 (신형 Model S/X 지원 중)", arrayOf("운전석 탑승 시", "운전석 하차 시", "조수석 탑승 시", "조수석 하차 시", "2열 좌석 탑승 시", "2열 좌석 하차 시"))
    }
    private data class ActionGroup(val label: String, val actions: List<String>)
    private fun actionGroup(label: String, actions: String) = ActionGroup(label, actions.split("|"))
    // Original funlist.js: full 17 action groups. Names are localized from the supplied OTA V4.1.60 table.
    private val actionGroups get() = ModuleActionCatalog.groups

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_shortcut)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.topHeader)) { view, insets ->
            (view.layoutParams as LinearLayout.LayoutParams).apply {
                topMargin = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
                view.layoutParams = this
            }
            insets
        }
        findViewById<TextView>(R.id.backButton).setOnClickListener { finish() }
        findViewById<TextView>(R.id.titleText).text = "빠른 명령 설정"
        findViewById<TextView>(R.id.shortcutHelp).apply {
            typeface = sourceIconFont
            setOnClickListener {
                val entry = SourceHelp.features.getValue("shortcut")
                AlertDialog.Builder(this@ShortcutActivity).setTitle(entry.title)
                    .setMessage(entry.body)
                    .setPositiveButton("확인", null).show()
            }
        }
        findViewById<TextView>(R.id.shortcutAdd).typeface = sourceIconFont
        findViewById<TextView>(R.id.shortcutDelete).typeface = sourceIconFont
        list = findViewById(R.id.shortcutList)
        load()
        list.postDelayed({ BleLink.requestShortcutInfo() }, 800)
        list.postDelayed({ BleLink.requestShortcutInfo() }, 2200)
        list.postDelayed({
            loadModuleCommands()
            moduleSyncPending = false
            render()
        }, 3200)
        findViewById<View>(R.id.shortcutAdd).setOnClickListener {
            commands += Command("빠른 명령을 선택하세요", "작업 없음(기본값)")
            save(); render()
        }
        findViewById<View>(R.id.shortcutDelete).setOnClickListener {
            if (commands.isNotEmpty()) AlertDialog.Builder(this).setTitle("빠른 명령 삭제")
                .setMessage("모든 빠른 명령을 삭제하시겠습니까?")
                .setNegativeButton("취소", null).setPositiveButton("삭제") { _, _ -> commands.clear(); save(); render() }.show()
        }
        findViewById<View>(R.id.shortcutBackup).setOnClickListener {
            Toast.makeText(this, "로컬 미리보기 설정을 저장했습니다", Toast.LENGTH_SHORT).show()
        }
        render()
    }

    override fun onStart() {
        super.onStart()
        getSharedPreferences(PREFS, MODE_PRIVATE).registerOnSharedPreferenceChangeListener(modulePrefsListener)
    }

    override fun onStop() {
        getSharedPreferences(PREFS, MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(modulePrefsListener)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        if (::list.isInitialized && !moduleSyncPending) {
            moduleSyncPending = true
            BleLink.requestShortcutInfo()
            list.postDelayed({
                if (!isFinishing && !isDestroyed) {
                    loadModuleCommands()
                    moduleSyncPending = false
                    render()
                }
            }, 1000L)
        }
    }

    private fun render() {
        list.removeAllViews()
        if (commands.isEmpty()) {
            if (moduleCommands.isNotEmpty()) {
                moduleCommands.forEachIndexed { index, (binding, action) ->
                    list.addView(TextView(this).apply {
                        text = "${index + 1}. ${moduleButtonLabel(binding)}  ->  ${moduleActionLabel(action)}"
                        textSize = 16f
                        setTextColor(Color.rgb(68, 68, 68))
                        setPadding(dp(18), dp(14), dp(18), dp(14))
                    })
                }
                return
            }
            list.addView(TextView(this).apply {
                text = if (moduleSyncPending) "모듈에서 빠른 명령을 불러오는 중입니다" else "빠른 명령 목록이 비어 있습니다"; textSize = 19f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(246, 147, 31)); layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
            })
            return
        }
        commands.forEachIndexed { index, command -> list.addView(commandCard(index, command)) }
    }

    private fun commandCard(index: Int, command: Command) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        // Source btn.wxss: 2px #78C3AF outline with 25px rounded corners.
        background = getDrawable(R.drawable.shortcut_command_card)
        setPadding(dp(2), dp(2), dp(2), dp(2))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(8), dp(14), dp(8), 0)
        }
        addView(commandRow("${index + 1}", command.binding, "\uE74B") {
            chooseBinding { value -> command.binding = value; save(); render() }
        }.apply {
            findViewWithTag<TextView>("remove").setOnClickListener { commands.removeAt(index); save(); render() }
        })
        val sourceAdmin = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("debug_admin", false)
        addView(commandRow("동작", command.action, if (sourceAdmin) "테스트" else "") {
            chooseAction { value -> command.action = value; save(); render() }
        }.apply {
            findViewWithTag<TextView>("remove")?.apply {
                text = "테스트"
                setTextColor(getColor(R.color.colorPrimary))
                setOnClickListener {
                    val sent = BleLink.testModuleAction(command.moduleIndex?.toLong() ?: index.toLong())
                    Toast.makeText(
                        this@ShortcutActivity,
                        if (sent) "모듈에 테스트 명령을 전송했습니다" else "모듈 연결을 확인하세요",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        })
    }

    private fun commandRow(label: String, value: String, tail: String, choose: () -> Unit) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(10), 0, dp(8), 0)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
        addView(TextView(this@ShortcutActivity).apply { text = label; textSize = 16f; setTextColor(Color.rgb(85, 85, 85)); gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(dp(42), ViewGroup.LayoutParams.MATCH_PARENT) })
        addView(TextView(this@ShortcutActivity).apply {
            text = "$value   ›"; textSize = 16f; setTextColor(Color.rgb(68, 68, 68)); gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            background = getDrawable(R.drawable.original_picker); setPadding(dp(10), 0, dp(8), 0); setOnClickListener { choose() }
            layoutParams = LinearLayout.LayoutParams(0, dp(34), 1f)
        })
        if (tail.isNotBlank()) {
            addView(TextView(this@ShortcutActivity).apply {
                tag = "remove"; text = tail; textSize = 16f; gravity = Gravity.CENTER; setTextColor(Color.rgb(85, 85, 85))
                if (tail == "\uE74B") typeface = sourceIconFont
                layoutParams = LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.MATCH_PARENT)
            })
        }
    }

    private fun choose(title: String, choices: Array<String>, select: (String) -> Unit) {
        AlertDialog.Builder(this).setTitle(title).setItems(choices) { _, which -> select(choices[which]) }.show()
    }

    private fun chooseAction(select: (String) -> Unit) {
        val choices = arrayOf("작업 없음(기본값)") + actionGroups.map { it.label }
        AlertDialog.Builder(this).setTitle("동작 선택").setItems(choices) { _, which ->
            if (which == 0) select(choices[0]) else {
                val group = actionGroups[which - 1]
                AlertDialog.Builder(this).setTitle(group.label).setItems(group.actions.toTypedArray()) { _, action ->
                    select(group.actions[action])
                }.show()
            }
        }.show()
    }

    private fun chooseBinding(select: (String) -> Unit) {
        AlertDialog.Builder(this).setTitle("버튼/이벤트 분류").setItems(bindings) { _, categoryIndex ->
            val category = bindings[categoryIndex]
            val events = bindingEvents.getValue(category)
            AlertDialog.Builder(this).setTitle(category).setItems(events) { _, eventIndex ->
                // Source `bytes2data()` stores the selected event's `name`, not
                // its parent group. Keeping this short is also what preserves
                // the original fixed-height 2.8em command row.
                select(events[eventIndex])
            }.show()
        }.show()
    }

    private fun load() {
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString(PREF_COMMANDS, "") ?: ""
        raw.split(RECORD).filter { it.isNotBlank() }.forEach { row ->
            val pair = row.split(FIELD, limit = 2)
            if (pair.size == 2) commands += Command(pair[0].substringAfter(" · ", pair[0]), pair[1])
        }
    }

    private fun save() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        prefs.edit().putString(PREF_COMMANDS, commands.joinToString(RECORD) { "${it.binding}$FIELD${it.action}" }).apply()
        val raw = prefs.getString("shortcut_module_raw", null) ?: return
        val bytes = raw.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull(16)?.toByte() }.toByteArray()
        if (bytes.size != 256) return
        // The module is authoritative: add/delete/reorder operations repack
        // the visible commands into slots 0..126 and clear removed slots.
        // The final two bytes are reserved by the source protocol and remain
        // untouched.
        for (slot in 0 until 127) {
            val offset = slot * 2
            if (slot < commands.size) {
                val command = commands[slot]
                // Preserve codes that exist in the module but are not yet in the
                // localized source table. Known labels still take precedence when
                // the user explicitly changes a picker value.
                val binding = moduleBindingCode(command.binding) ?: command.rawBinding
                val action = moduleActionCode(command.action) ?: command.rawAction
                bytes[offset] = (binding ?: 0).toByte()
                bytes[offset + 1] = (action ?: 0).toByte()
            } else {
                bytes[offset] = 0
                bytes[offset + 1] = 0
            }
        }
        val updated = bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xff) }
        prefs.edit().putString("shortcut_module_raw", updated).apply()
        BleLink.sendShortcutBuffer(bytes)
    }

    private fun loadModuleCommands() {
        val raw = getSharedPreferences(PREFS, MODE_PRIVATE).getString("shortcut_module_raw", null) ?: return
        val bytes = raw.trim().split(Regex("\\s+")).mapNotNull { it.toIntOrNull(16) }
        if (bytes.size < 256) return
        moduleCommands = (0 until 127).mapNotNull { slot ->
            val binding = bytes[slot * 2]
            val action = bytes[slot * 2 + 1]
            if (binding == 0) null else binding to action
        }
        // The module is authoritative, just like the original app. Do not let
        // an older local shortcut list hide the current module configuration.
        commands.clear()
        for (slot in 0 until 127) {
            val binding = bytes[slot * 2]
            val action = bytes[slot * 2 + 1]
            if (binding != 0) {
                commands += Command(
                    moduleButtonLabel(binding),
                    moduleActionLabel(action),
                    slot,
                    binding,
                    action
                )
            }
        }
    }

    private fun moduleButtonLabel(code: Int): String {
        moduleButtonNames[code]?.let { return it }
        val labels = bindingEvents.values.toList()
        ModuleCodes.buttonCodes.forEachIndexed { group, codes ->
            val at = codes.indexOf(code)
            if (at >= 0 && group < labels.size && at < labels[group].size) return labels[group][at]
        }
        return "TSL 버튼 0x%02X".format(code)
    }

    private fun moduleActionLabel(code: Int): String {
        ModuleActionCatalog.items.firstOrNull { it.code == code }?.let { return it.label }
        moduleActionNames[code]?.let { return it }
        ModuleCodes.actionCodes.forEachIndexed { group, codes ->
            val at = codes.indexOf(code)
            if (at >= 0 && group < actionGroups.size && at < actionGroups[group].actions.size) return actionGroups[group].actions[at]
        }
        return "모듈 동작 0x%02X".format(code)
    }

    private fun moduleBindingCode(label: String): Int? {
        moduleButtonNames.entries.firstOrNull { it.value == label }?.let { return it.key }
        bindingEvents.values.forEachIndexed { group, labels ->
            val at = labels.indexOf(label)
            if (at >= 0 && group < ModuleCodes.buttonCodes.size && at < ModuleCodes.buttonCodes[group].size) return ModuleCodes.buttonCodes[group][at]
        }
        return null
    }

    private fun moduleActionCode(label: String): Int? {
        ModuleActionCatalog.codeFor(label)?.let { return it }
        when (label) {
            "작업 없음(기본값)" -> return 0
            "오른쪽 앞문 열기/닫기" -> return 11
            "왼쪽 뒷문 열기/닫기" -> return 12
            "오른쪽 뒷문 열기/닫기" -> return 13
            "사이드미러 접기/펼치기" -> return 43
            "사이드미러 위/아래 전환(R단 조건)" -> return 44
            "오른쪽 앞문 열기" -> return 127
        }
        actionGroups.forEachIndexed { group, actions ->
            val at = actions.actions.indexOf(label)
            if (at >= 0 && group < ModuleCodes.actionCodes.size && at < ModuleCodes.actionCodes[group].size) return ModuleCodes.actionCodes[group][at]
        }
        return null
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
    companion object {
        private const val PREFS = "original_a3_profile"
        private const val PREF_COMMANDS = "shortcut_commands"
        private const val RECORD = "\u001e"
        private const val FIELD = "\u001f"
    }
}
