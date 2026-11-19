package dev.gaferneira.notificapp.core.extraction

import java.util.Collections

/**
 * Bounded, thread-safe cache of compiled [Regex] instances, keyed by pattern string.
 *
 * Shared by [FieldExtractor] and [RuleMatcher] so user-supplied patterns (rule regex conditions,
 * field regex extraction methods) are compiled once and reused across every notification/backtest
 * candidate, instead of paying `Pattern.compile` on every extraction/match call.
 */
internal object RegexCache {

    private const val CACHE_MAX = 64

    private data class Key(val pattern: String, val ignoreCase: Boolean)

    private val cache: MutableMap<Key, Regex> =
        Collections.synchronizedMap(
            object : LinkedHashMap<Key, Regex>(16, 0.75f, true) {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, Regex>) = size > CACHE_MAX
            },
        )

    fun compiled(pattern: String, ignoreCase: Boolean = false): Regex = cache.getOrPut(Key(pattern, ignoreCase)) {
        if (ignoreCase) pattern.toRegex(RegexOption.IGNORE_CASE) else pattern.toRegex()
    }
}
