package kr.tsl.companion

/**
 * 원본 미니프로그램 pages/set/set.js의 0xA3 설정 블록을 그대로 모델링한다.
 * 이 객체는 값을 계산하거나 표시할 뿐이며 BLE 전송 기능은 포함하지 않는다.
 */
data class ConfigOption(val value: Int, val label: String)

data class ConfigField(
    val id: String,
    val title: String,
    val options: List<ConfigOption>,
    val byteIndex: Int,
    val shift: Int,
    val width: Int,
    val group: String,
    val extendedOnly: Boolean = false
)

object OriginalConfig {
    const val ALL = "all"
    const val BASIC = "basic"
    const val AUTOMATION = "automation"
    const val DRIVING = "driving"
    const val LIGHTING = "lighting"
    const val ADVANCED = "advanced"

    private fun options(vararg labels: String): List<ConfigOption> =
        labels.mapIndexed { index, label -> ConfigOption(index, label) }

    private fun values(vararg entries: Pair<Int, String>): List<ConfigOption> =
        entries.map { ConfigOption(it.first, it.second) }

    // Hardware 3/5/6/7/8/19: original set.js encodes these into bytes 24..34.
    val fields: List<ConfigField> = listOf(
        ConfigField("beep", "알림음 음량", values(
            0 to "0%", 1 to "5%", 2 to "10%", 3 to "15%", 4 to "20%", 5 to "25%",
            6 to "30%", 7 to "35%", 8 to "40%", 9 to "45%", 10 to "50%", 20 to "55%",
            30 to "60%", 50 to "65%", 70 to "70%", 90 to "75%", 110 to "80%",
            130 to "85%", 150 to "90%", 170 to "95%", 255 to "100%(기본값)"
        ), 26, 0, 8, BASIC),
        ConfigField("led", "LED 조명 스위치", options("켜기(기본값)", "끄기"), 27, 4, 1, BASIC),
        ConfigField("BLEPWR", "블루투스 신호 강도", options("강함(기본값)", "중간", "약함"), 31, 0, 2, BASIC),

        ConfigField("automdr", "AP 자동 보조운전", options("끄기(기본값)", "AP따라가기"), 28, 4, 1, AUTOMATION),
        ConfigField("ModeMDR", "AP 보조운전 방식", options("스티어링 휠 보조(기본값)", "무조작 보조", "스티어링 휠+무조작"), 29, 0, 2, AUTOMATION),
        ConfigField("lr", "모듈 자동 조작", options("좌측 스티어링 휠(기본값)", "우측 스티어링 휠", "좌우 스티어링 휠 교대", "좌우 스티어링 휠 무작위"), 28, 6, 2, AUTOMATION),
        ConfigField("time", "스티어링 휠 조작 시간", values(
            1 to "2-3초마다 무작위(기본값)", 2 to "3-5초마다 무작위", 3 to "5-10초마다 무작위", 4 to "10-15초마다 무작위",
            5 to "15-20초마다 무작위", 6 to "20-25초마다 무작위", 7 to "25-30초마다 무작위", 8 to "30-35초마다 무작위", 15 to "고정점 보조"
        ), 27, 0, 4, AUTOMATION),
        ConfigField("rand", "스티어링 휠 무작위 시간", options("끄기", "켜기(기본값)"), 28, 0, 1, AUTOMATION),
        ConfigField("enable_save", "상태 저장", options("저장 안 함(기본값)", "저장"), 30, 0, 1, AUTOMATION),
        ConfigField("jg", "증감 시간 간격", values(
            1 to "0.1초(기본값)", 2 to "0.2초", 3 to "0.3초", 4 to "0.4초", 5 to "0.5초",
            6 to "0.6초", 7 to "0.7초", 8 to "0.8초", 9 to "0.9초", 10 to "1.0초"
        ), 32, 0, 4, AUTOMATION),
        ConfigField("jj", "자동 증감 방식", options("증가 후 감소", "감소 후 증가(기본값)", "증가/감소 교대", "증가/감소 무작위"), 33, 0, 2, AUTOMATION),
        ConfigField("dblclickMDR", "더블 클릭으로 보조 전환", options("켜기(기본값)", "끄기"), 32, 7, 1, AUTOMATION),

        ConfigField("mianSwitch", "메인 모듈 스위치", options("모듈 활성화(기본값)", "모듈 비활성화"), 28, 3, 1, DRIVING),
        ConfigField("apAutoOpenType", "AP 복구", options("끄기(기본값)", "우측 스티어링 휠 더블 클릭", "변속 레버 끝까지 내리기", "AP따라가기"), 28, 1, 2, DRIVING),
        ConfigField("apAutoOpenTime", "AP 복구 지연 시간", options("AP 즉시 복구(기본값)", "1초 후 AP 복구", "2초 후 AP 복구", "3초 후 AP 복구", "4초 후 AP 복구", "5초 후 AP 복구", "6초 후 AP 복구", "7초 후 AP 복구"), 30, 1, 3, DRIVING),
        ConfigField("oneClickOpenAP", "원클릭 AP", options("끄기(기본값)", "켜기"), 31, 3, 1, DRIVING),
        ConfigField("APSpeedExit", "과속 시 AP 종료", options("끄기(기본값)", "켜기"), 31, 2, 1, DRIVING),
        ConfigField("fsd", "EAP 보조", options("끄기(기본값)", "켜기"), 28, 5, 1, DRIVING),
        ConfigField("autoSportMode", "자동 스포츠 모드", options("끄기(기본값)", "가속 페달≥20%일 때", "가속 페달≥30%일 때", "가속 페달≥40%일 때", "가속 페달≥50%일 때", "가속 페달≥60%일 때", "가속 페달≥70%일 때", "가속 페달≥80%일 때"), 24, 0, 3, DRIVING),
        ConfigField("KERS", "회생 제동", options("차량 설정에 따름(기본값)", "0%", "25%", "50%", "75%", "100%"), 24, 5, 3, DRIVING),
        ConfigField("stoppingMode", "정차 모드 설정", options("차량 설정에 따름(기본값)", "홀드", "저속 (크립)", "회전 (롤)"), 25, 5, 2, DRIVING),
        ConfigField("autoParkBrake", "자동 주차 브레이크", options("끄기(기본값)", "켜기"), 24, 4, 1, DRIVING),
        ConfigField("frontRightEasyAccess", "조수석 이지 엔트리", options("끄기(기본값)", "조수석 안전벨트 해제 시", "조수석 문 작동 시"), 25, 3, 2, DRIVING),
        ConfigField("TimeOpenFrontBox", "도어 핸들로 프렁크 열기/닫기", options("끄기(기본값)", "1초 길게 당기기", "2초 길게 당기기", "3초 길게 당기기", "4초 길게 당기기", "5초 길게 당기기", "6초 길게 당기기", "7초 길게 당기기"), 29, 2, 3, DRIVING),
        ConfigField("TimeOpenChargeDoor", "도어 핸들로 충전구 열기/닫기", options("끄기(기본값)", "1초 길게 당기기", "2초 길게 당기기", "3초 길게 당기기", "4초 길게 당기기", "5초 길게 당기기", "6초 길게 당기기", "7초 길게 당기기"), 29, 5, 3, DRIVING),
        // `test` is the original's experimental-lab authorization state, not a 0xA3 bitfield.
        ConfigField("test", "실험실 기능", options("끄기(기본값)", "켜기"), -1, 0, 0, ADVANCED),

        ConfigField("OffAPAutoWiper", "자동 와이퍼 끄기", options("끄기(기본값)", "켜기"), 25, 7, 1, LIGHTING),
        ConfigField("dynamicBrakeLight", "다이내믹 브레이크등", options("끄기(기본값)", "브레이크 페달 살짝 밟기", "브레이크 페달 깊게 밟기"), 33, 6, 2, LIGHTING),
        ConfigField("apHighBeam", "수동 하이빔", options("끄기(기본값)", "구형-AP 수동 하이빔", "신형-자유 하이빔"), 31, 4, 2, LIGHTING),
        ConfigField("blinkHighBeam", "하이빔 3회 점멸", options("끄기(기본값)", "켜기"), 30, 6, 1, LIGHTING),
        ConfigField("pluseHighBeam", "하이빔 플래시 속도", options("끄기(기본값)", "빠름", "중간", "느림"), 25, 0, 2, LIGHTING),
        ConfigField("pluseHighBeamAndLowBeam", "하향등을 하이빔 플래시에 연동", options("끄기(기본값)", "켜기"), 25, 2, 1, LIGHTING),
        ConfigField("pluseFrontFogLight", "전면 안개등 점멸", options("끄기(기본값)", "켜기"), 30, 5, 1, LIGHTING),
        ConfigField("pluseRearFogLight", "후면 안개등 점멸", options("끄기(기본값)", "켜기"), 31, 6, 1, LIGHTING),
        ConfigField("pluseHorn", "펄스 경적 속도", options("끄기(기본값)", "빠름", "중간", "느림"), 27, 6, 2, LIGHTING),
        ConfigField("longPluseHorn", "경적 길게 누르기->펄스 경적 켜기", options("끄기(기본값)", "켜기"), 27, 5, 1, LIGHTING),
        ConfigField("hornLinkedHighBeam", "경적에 하이빔 연동", options("끄기(기본값)", "켜기"), 32, 5, 1, LIGHTING),
        ConfigField("highBeamLinkedHorn", "하이빔에 경적 연동", options("끄기(기본값)", "켜기"), 32, 6, 1, LIGHTING),
        ConfigField("turnLightPriority", "방향지시등 우선", options("끄기(기본값)", "모드 1", "모드 2"), 33, 2, 2, LIGHTING),
        ConfigField("openDoorHazardLight", "문 열림 시 비상등", options("끄기(기본값)", "켜기"), 30, 4, 1, LIGHTING),
        ConfigField("backHazardLight", "후진 시 비상등", options("끄기(기본값)", "켜기"), 30, 7, 1, LIGHTING),
        ConfigField("backHazardRearFogLight", "후진 시 후면 안개등 점등", options("끄기(기본값)", "켜기"), 24, 3, 1, LIGHTING),
        ConfigField("steerAssistanceLighting", "코너링 보조 조명", options("끄기(기본값)", "켜기"), 31, 7, 1, LIGHTING),

        ConfigField("gentryHorn", "저속 경적 가볍게", options("끄기(기본값)", "차량 속도 10 미만일 때", "차량 속도 20 미만일 때", "차량 속도 30 미만일 때"), 34, 4, 2, ADVANCED),
        ConfigField("gentryHornCount", "가벼운 경적 횟수", options("경적 가볍게 1회", "경적 가볍게 2회", "경적 가볍게 3회", "경적 가볍게 4회"), 34, 6, 2, ADVANCED),
        ConfigField("frontLeftBuckle", "운전석 안전벨트 알림", options("켜기(기본값)", "알림 끄기"), 34, 1, 1, ADVANCED),
        ConfigField("frontRightBuckle", "조수석 안전벨트 알림", options("켜기(기본값)", "알림 끄기"), 34, 2, 1, ADVANCED),
        ConfigField("rearBuckle", "뒷좌석 안전벨트 알림", options("켜기(기본값)", "알림 끄기"), 34, 3, 1, ADVANCED),
        ConfigField("airAutoArid", "에어컨 자동 건조", options("끄기(기본값)", "1분 건조", "5분 건조", "10분 건조"), 59, 6, 2, ADVANCED, extendedOnly = true)
    )

    fun fieldsFor(group: String): List<ConfigField> =
        if (group == ALL) fields else fields.filter { it.group == group }

    fun defaultValues(): MutableMap<String, Int> = fields.associate { it.id to it.options.first().value }.toMutableMap()

    /** Returns an original-style config buffer. Callers must merge it into a live read buffer before any real write. */
    fun encode(values: Map<String, Int>, length: Int = 76): ByteArray {
        require(length >= 35) { "TSL 설정 블록은 최소 35바이트가 필요합니다." }
        return ByteArray(length).also { buffer ->
            fields.forEach { field ->
                if (field.byteIndex >= 0 && (!field.extendedOnly || length == 76)) {
                    val value = values[field.id] ?: field.options.first().value
                    val mask = (1 shl field.width) - 1
                    val existing = buffer[field.byteIndex].toInt() and 0xFF
                    buffer[field.byteIndex] = (existing or ((value and mask) shl field.shift)).toByte()
                }
            }
        }
    }

    fun configPreview(buffer: ByteArray): String =
        (24..34).joinToString(" ") { index -> "%02X".format(buffer[index].toInt() and 0xFF) }
}
