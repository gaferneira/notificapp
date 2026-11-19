package dev.gaferneira.notificapp.core.extraction

/**
 * Picks the Nth candidate for the smart detectors: `N >= 1` is the Nth in text order, `-1` the last.
 * Pure Kotlin.
 */
internal object Occurrence {

    const val LAST = -1

    /** [build] turns the chosen candidate into a Success; any other [occurrence] value, or a miss, is a Failure. */
    fun <T> select(candidates: List<T>, occurrence: Int, build: (T) -> ExtractionResult.Success): ExtractionResult {
        val chosen = when {
            occurrence >= 1 -> candidates.getOrNull(occurrence - 1)
            occurrence == LAST -> candidates.lastOrNull()
            else -> null
        }
        return chosen?.let(build)
            ?: ExtractionResult.Failure(ExtractionFailureReason.OccurrenceNotFound(occurrence, candidates.size))
    }
}
