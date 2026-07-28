package kr.tsl.companion

/** Identifies the TSL generation from the advertised module name. */
object ModuleFamily {
    private val tslPattern = Regex("TSL\\s*([6-9])", RegexOption.IGNORE_CASE)

    fun fromName(name: String?): String {
        val match = name?.let { tslPattern.find(it) }
        return match?.groupValues?.getOrNull(1)?.let { "TSL$it" } ?: "TSL6"
    }

    fun isSupportedName(name: String?): Boolean {
        if (name.isNullOrBlank()) return false
        return tslPattern.containsMatchIn(name) || name.contains("FFKJ", ignoreCase = true)
    }

    fun displayName(name: String?, family: String? = null): String {
        val resolved = family?.takeIf { it.matches(Regex("TSL[6-9]")) } ?: fromName(name)
        return if (name.isNullOrBlank()) resolved else name
    }
}
