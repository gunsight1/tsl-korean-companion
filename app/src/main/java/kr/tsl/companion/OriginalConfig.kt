package kr.tsl.companion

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

/** Source pages/set/set.js A3 profile layout. */
object OriginalConfig {
    const val ALL = "all"
    const val BASIC = "basic"
    const val AUTOMATION = "automation"
    const val DRIVING = "driving"
    const val LIGHTING = "lighting"
    const val ADVANCED = "advanced"

    private fun options(vararg labels: String) = labels.mapIndexed { i, label -> ConfigOption(i, label) }
    private fun values(vararg entries: Pair<Int, String>) = entries.map { ConfigOption(it.first, it.second) }
    private fun yn() = options("Off", "On")
    private fun bit(id: String, title: String, byte: Int, shift: Int, group: String) = ConfigField(id, title, yn(), byte, shift, 1, group)

    val fields: List<ConfigField> = listOf(
        ConfigField("beep", "Beep volume", values(0 to "0%", 1 to "5%", 2 to "10%", 3 to "15%", 4 to "20%", 5 to "25%", 6 to "30%", 7 to "35%", 8 to "40%", 9 to "45%", 10 to "50%", 20 to "55%", 30 to "60%", 50 to "65%", 70 to "70%", 90 to "75%", 110 to "80%", 130 to "85%", 150 to "90%", 170 to "95%", 255 to "100%"), 26, 0, 8, BASIC),
        bit("led", "LED switch", 27, 4, BASIC),
        ConfigField("BLEPWR", "Bluetooth signal strength", options("Strong", "Medium", "Weak"), 31, 0, 2, BASIC),
        bit("automdr", "AP auto assist", 28, 4, AUTOMATION),
        ConfigField("ModeMDR", "AP assist mode", options("Wheel assist", "Hands-off assist", "Wheel and hands-off"), 29, 0, 2, AUTOMATION),
        ConfigField("lr", "Automatic wheel action", options("Left", "Right", "Alternate", "Random"), 28, 6, 2, AUTOMATION),
        ConfigField("time", "Wheel action duration", values(1 to "2-3 sec", 2 to "3-5 sec", 3 to "5-10 sec", 4 to "10-15 sec", 5 to "15-20 sec", 6 to "20-25 sec", 7 to "25-30 sec", 8 to "30-35 sec", 15 to "Fixed"), 27, 0, 4, AUTOMATION),
        ConfigField("rand", "Random wheel timing", options("Off", "On"), 28, 0, 1, AUTOMATION),
        ConfigField("enable_save", "Save state", options("Do not save", "Save"), 30, 0, 1, AUTOMATION),
        ConfigField("jg", "Increment interval", (1..10).map { ConfigOption(it, "${it / 10.0} sec") }, 32, 0, 4, AUTOMATION),
        ConfigField("jj", "Increment mode", options("Increase then decrease", "Decrease then increase", "Alternate", "Random"), 33, 0, 2, AUTOMATION),
        bit("dblclickMDR", "Double-click assist switch", 32, 7, AUTOMATION),
        bit("mianSwitch", "Main module switch", 28, 3, DRIVING),
        ConfigField("apAutoOpenType", "AP recovery", options("Off", "Right wheel double-click", "Lower stalk fully", "Follow AP"), 28, 1, 2, DRIVING),
        ConfigField("apAutoOpenTime", "AP recovery delay", (0..7).map { ConfigOption(it, if (it == 0) "Immediate" else "$it sec") }, 30, 1, 3, DRIVING),
        bit("oneClickOpenAP", "One-click AP", 31, 3, DRIVING),
        bit("APSpeedExit", "Exit AP on overspeed", 31, 2, DRIVING),
        bit("fsd", "EAP assist", 28, 5, DRIVING),
        ConfigField("autoSportMode", "Automatic sport mode", (0..7).map { ConfigOption(it, if (it == 0) "Off" else "Accelerator >= ${it * 10}%") }, 24, 0, 3, DRIVING),
        ConfigField("KERS", "Regenerative braking", options("Vehicle setting", "0%", "25%", "50%", "75%", "100%"), 24, 5, 3, DRIVING),
        ConfigField("stoppingMode", "Stopping mode", options("Vehicle setting", "Hold", "Creep", "Roll"), 25, 5, 2, DRIVING),
        bit("autoParkBrake", "Automatic parking brake", 24, 4, DRIVING),
        ConfigField("frontRightEasyAccess", "Passenger easy entry", options("Off", "Seatbelt release", "Passenger door"), 25, 3, 2, DRIVING),
        ConfigField("TimeOpenFrontBox", "Handle frunk action", (0..7).map { ConfigOption(it, if (it == 0) "Off" else "$it sec") }, 29, 2, 3, DRIVING),
        ConfigField("TimeOpenChargeDoor", "Handle charge door action", (0..7).map { ConfigOption(it, if (it == 0) "Off" else "$it sec") }, 29, 5, 3, DRIVING),
        ConfigField("test", "Experimental features", yn(), -1, 0, 0, ADVANCED),
        bit("OffAPAutoWiper", "Disable automatic wiper", 25, 7, LIGHTING),
        ConfigField("dynamicBrakeLight", "Dynamic brake light", options("Off", "Light brake", "Hard brake"), 33, 6, 2, LIGHTING),
        ConfigField("apHighBeam", "Manual high beam", options("Off", "Legacy AP", "Free high beam"), 31, 4, 2, LIGHTING),
        bit("blinkHighBeam", "Three-flash high beam", 30, 6, LIGHTING),
        ConfigField("pluseHighBeam", "High beam flash speed", options("Off", "Fast", "Medium", "Slow"), 25, 0, 2, LIGHTING),
        bit("pluseHighBeamAndLowBeam", "Link low beam flash", 25, 2, LIGHTING),
        bit("pluseFrontFogLight", "Front fog flash", 30, 5, LIGHTING),
        bit("pluseRearFogLight", "Rear fog flash", 31, 6, LIGHTING),
        ConfigField("pluseHorn", "Horn pulse speed", options("Off", "Fast", "Medium", "Slow"), 27, 6, 2, LIGHTING),
        bit("longPluseHorn", "Long press pulse horn", 27, 5, LIGHTING),
        bit("hornLinkedHighBeam", "Link horn to high beam", 32, 5, LIGHTING),
        bit("highBeamLinkedHorn", "Link high beam to horn", 32, 6, LIGHTING),
        ConfigField("turnLightPriority", "Turn signal priority", options("Off", "Mode 1", "Mode 2"), 33, 2, 2, LIGHTING),
        bit("openDoorHazardLight", "Hazard on door open", 30, 4, LIGHTING),
        bit("backHazardLight", "Hazard on reverse", 30, 7, LIGHTING),
        bit("backHazardRearFogLight", "Rear fog on reverse", 24, 3, LIGHTING),
        bit("steerAssistanceLighting", "Cornering assist light", 31, 7, LIGHTING),
        ConfigField("gentryHorn", "Low-speed gentle horn", options("Off", "Below 10", "Below 20", "Below 30"), 34, 4, 2, ADVANCED),
        ConfigField("gentryHornCount", "Gentle horn count", options("1", "2", "3", "4"), 34, 6, 2, ADVANCED),
        bit("frontLeftBuckle", "Driver belt alert", 34, 1, ADVANCED),
        bit("frontRightBuckle", "Passenger belt alert", 34, 2, ADVANCED),
        bit("rearBuckle", "Rear belt alert", 34, 3, ADVANCED),
        ConfigField("airAutoArid", "Automatic air drying", options("Off", "1 min", "5 min", "10 min"), 59, 6, 2, ADVANCED, true)
    )

    fun fieldsFor(group: String): List<ConfigField> = if (group == ALL) fields else fields.filter { it.group == group }
    fun defaultValues(): MutableMap<String, Int> = fields.associate { it.id to it.options.first().value }.toMutableMap()

    fun merge(buffer: ByteArray, values: Map<String, Int>): ByteArray = buffer.copyOf().also { output ->
        fields.forEach { field ->
            if (field.byteIndex in output.indices && field.width > 0) {
                val mask = ((1 shl field.width) - 1) shl field.shift
                val current = output[field.byteIndex].toInt() and 0xff
                val value = values[field.id] ?: ((current shr field.shift) and ((1 shl field.width) - 1))
                output[field.byteIndex] = ((current and mask.inv()) or ((value shl field.shift) and mask)).toByte()
            }
        }
    }

    fun decode(buffer: ByteArray): MutableMap<String, Int> = defaultValues().also { result ->
        fields.forEach { field ->
            if (field.byteIndex in buffer.indices && field.width > 0) {
                result[field.id] = ((buffer[field.byteIndex].toInt() and 0xff) shr field.shift) and ((1 shl field.width) - 1)
            }
        }
    }
}
