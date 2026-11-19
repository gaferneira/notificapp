package dev.gaferneira.notificapp.core.extraction

/**
 * Curated table of measurement units recognized next to a number (data, distance, weight, temperature,
 * energy, time, volume and a few common counters). Shared by [SmartNumberDetector] and
 * [UnitResolver] so detection and stored units use the same canonical spelling. Pure Kotlin.
 */
internal object UnitTable {

    private class Entry(val token: String, val canonical: String, val ignoreCase: Boolean = true)

    private val ENTRIES: List<Entry> = listOf(
        // Data ("B" alone is not a unit: "Gate 5 B" is a gate)
        Entry("KB", "KB"),
        Entry("MB", "MB"),
        Entry("GB", "GB"),
        Entry("TB", "TB"),
        Entry("Mbps", "Mbps"),
        Entry("%", "%"),
        // Distance
        Entry("km", "km"),
        Entry("mi", "mi", ignoreCase = false),
        Entry("m", "m", ignoreCase = false),
        // Weight
        Entry("kg", "kg"),
        Entry("g", "g", ignoreCase = false),
        Entry("lb", "lb"),
        Entry("lbs", "lb"),
        // Temperature
        Entry("°C", "°C"),
        Entry("°F", "°F"),
        Entry("ºC", "°C"),
        Entry("ºF", "°F"),
        // Energy
        Entry("kWh", "kWh"),
        Entry("Wh", "Wh"),
        // Time
        Entry("min", "min"),
        Entry("mins", "min"),
        Entry("h", "h", ignoreCase = false),
        Entry("hr", "h"),
        Entry("hrs", "h"),
        Entry("s", "s", ignoreCase = false),
        Entry("sec", "s"),
        // Volume
        Entry("L", "L", ignoreCase = false),
        Entry("l", "L", ignoreCase = false),
        Entry("ml", "ml"),
        // Misc
        Entry("steps", "steps"),
        Entry("kcal", "kcal"),
        Entry("cal", "cal"),
        Entry("bpm", "bpm"),
        Entry("points", "points"),
        Entry("pts", "pts"),
    )

    /** Counters whose "1.250" is a thousands grouping, unlike measurements where a single dot is a decimal point. */
    private val COUNT_UNITS = setOf("steps", "points", "pts", "kcal", "cal", "bpm")

    /** True for a canonical unit that counts discrete things (steps, points, calories, beats). */
    fun isCountUnit(canonical: String?): Boolean = canonical != null && (canonicalOrSelf(canonical) in COUNT_UNITS)

    private fun canonicalOrSelf(unit: String): String = canonical(unit.trim()) ?: unit.trim().lowercase()

    private val EXACT: Map<String, String> = ENTRIES.filterNot { it.ignoreCase }.associate { it.token to it.canonical }

    private val FOLDED: Map<String, String> = ENTRIES.filter { it.ignoreCase }.associate { it.token.lowercase() to it.canonical }

    /**
     * Regex source matching any unit token; longest tokens first. Letter-ending units are guarded so
     * they never end inside a longer word ("5 messages" is not "5 m"); `%` needs no guard.
     */
    val PATTERN: String = ENTRIES
        .filterNot { it.token == "%" }
        .sortedByDescending { it.token.length }
        .joinToString(separator = "|", prefix = "%|(?:", postfix = ")(?![\\p{L}\\d])") { entry ->
            val escaped = Regex.escape(entry.token)
            if (entry.ignoreCase) "(?i:$escaped)" else escaped
        }

    /** Canonical spelling of a matched unit [token] ("gb" -> "GB", "ºC" -> "°C"); null when unknown. */
    fun canonical(token: String): String? = EXACT[token] ?: FOLDED[token.lowercase()]
}
