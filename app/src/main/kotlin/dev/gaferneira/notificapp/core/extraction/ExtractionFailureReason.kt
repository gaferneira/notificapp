package dev.gaferneira.notificapp.core.extraction

/**
 * Why an extraction did not produce a value. Typed (instead of an English string) so the UI can
 * localize it; [message] is a stable English description for logs and debugging only.
 * Pure Kotlin: no Android resources here.
 */
sealed interface ExtractionFailureReason {
    val message: String

    data object StartAnchorEmpty : ExtractionFailureReason {
        override val message = "Start anchor must not be empty"
    }

    data object EndAnchorEmpty : ExtractionFailureReason {
        override val message = "End anchor must not be empty"
    }

    data class StartAnchorNotFound(val anchor: String) : ExtractionFailureReason {
        override val message get() = "Start anchor not found: $anchor"
    }

    data class EndAnchorNotFound(val anchor: String) : ExtractionFailureReason {
        override val message get() = "End anchor not found: $anchor"
    }

    data object TermsEmpty : ExtractionFailureReason {
        override val message = "Terms must not be empty"
    }

    data class InvalidRegex(val description: String) : ExtractionFailureReason {
        override val message get() = "Invalid regex: $description"
    }

    data object UnsupportedRegex : ExtractionFailureReason {
        override val message = "Unsupported regex syntax (lookarounds and backreferences)"
    }

    data object PatternTooComplex : ExtractionFailureReason {
        override val message = "Pattern too complex"
    }

    data class CaptureGroupMissing(val group: Int) : ExtractionFailureReason {
        override val message get() = "Capture group $group does not exist in pattern"
    }

    data object PatternNoMatch : ExtractionFailureReason {
        override val message = "Pattern did not match"
    }

    data class CaptureGroupEmpty(val group: Int) : ExtractionFailureReason {
        override val message get() = "Capture group $group not found"
    }

    data object KeywordEmpty : ExtractionFailureReason {
        override val message = "Keyword must not be empty"
    }

    data object MaxLengthInvalid : ExtractionFailureReason {
        override val message = "Max length must be greater than zero"
    }

    data class KeywordNotFound(val keyword: String) : ExtractionFailureReason {
        override val message get() = "Keyword not found: $keyword"
    }

    data object LineNumberInvalid : ExtractionFailureReason {
        override val message = "Line number must be at least 1"
    }

    data class LineNotFound(val line: Int, val lineCount: Int) : ExtractionFailureReason {
        override val message get() = "Line $line not found (text has $lineCount lines)"
    }

    data object DelimiterEmpty : ExtractionFailureReason {
        override val message = "Delimiter must not be empty"
    }

    data class PartOutOfRange(val index: Int, val partCount: Int) : ExtractionFailureReason {
        override val message get() = "Part index $index out of range (text has $partCount parts)"
    }

    data object NoAmount : ExtractionFailureReason {
        override val message = "No amount detected"
    }

    data object NoDate : ExtractionFailureReason {
        override val message = "No date detected"
    }

    data object NoTime : ExtractionFailureReason {
        override val message = "No time detected"
    }

    data object NoNumber : ExtractionFailureReason {
        override val message = "No number detected"
    }

    data object NoCode : ExtractionFailureReason {
        override val message = "No code detected"
    }

    data class OccurrenceNotFound(val occurrence: Int, val candidateCount: Int) : ExtractionFailureReason {
        override val message get() = "Occurrence $occurrence not found (text has $candidateCount)"
    }

    data object EmptyValue : ExtractionFailureReason {
        override val message = "Extracted value is empty"
    }

    data class NotANumber(val value: String) : ExtractionFailureReason {
        override val message get() = "Extracted value is not a number: $value"
    }

    /** Unexpected exception while extracting; [detail] is the exception message (English, for logs). */
    data class Unexpected(val detail: String?) : ExtractionFailureReason {
        override val message get() = "Extraction error: $detail"
    }
}
