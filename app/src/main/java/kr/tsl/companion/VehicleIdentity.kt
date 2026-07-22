package kr.tsl.companion

object VehicleIdentity {
    fun fromVin(vin: String?): String? = when (vin?.getOrNull(3)?.uppercaseChar()) {
        '3' -> "Model 3"
        'Y' -> "Model Y"
        'S' -> "Model S"
        'X' -> "Model X"
        else -> null
    }

    fun display(stored: String?, vin: String?, fallback: String = "확인 중"): String =
        fromVin(vin) ?: stored?.takeIf { it.isNotBlank() } ?: fallback
}
