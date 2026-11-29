package dev.gaferneira.notificapp.core.rulesharing

import dev.gaferneira.notificapp.core.common.Failure

/**
 * Reasons [RuleJsonCodec.decode] can reject a rule. Typed (ADR 006) so the presentation layer can
 * map each case to a localized message instead of surfacing the English [message], which is kept
 * only as a technical detail for logs.
 */
sealed class RuleImportFailure(
    override val message: String,
    cause: Throwable? = null,
) : Failure.FeatureFailure(cause) {

    /** The source is not valid JSON or doesn't match the rule envelope. */
    class InvalidFile(cause: Throwable? = null) : RuleImportFailure("This doesn't look like a valid rule file.", cause)

    /** The envelope was exported by a newer schema version than this app understands. */
    class UnsupportedSchemaVersion(val version: Int) : RuleImportFailure("This rule was exported from a newer version of Notificapp and can't be imported here.")

    /** The rule has a blank name. */
    class MissingName : RuleImportFailure("This rule has no name.")

    /** A condition type, operator or field type this app version doesn't recognize. */
    class UnknownValue(val label: String, val value: String) : RuleImportFailure("Unknown $label: \"$value\". This rule may require a newer version of Notificapp.")

    /** A rule's `conditionLogic` or a group's `combinator` isn't `ALL`/`ANY`; guessing would silently change the rule's logic. */
    class UnknownCombinator(val value: String) : RuleImportFailure("Unknown condition combinator: \"$value\". Expected ALL or ANY.")

    /** A condition group has no children; it can never match, so the rule is rejected instead of imported inert. */
    class EmptyGroup : RuleImportFailure("A condition group of this rule is empty.")

    /** A day-of-week or time-range condition holds a day name or time that doesn't parse. */
    class InvalidSchedule(val value: String, cause: Throwable? = null) : RuleImportFailure("A schedule condition of this rule has an invalid day or time: \"$value\".", cause)

    /** A content condition has a blank value, which would match everything (or nothing) by accident. */
    class BlankConditionValue : RuleImportFailure("A condition of this rule has no value to match.")

    /** A regex condition's pattern doesn't compile. */
    class InvalidRegex(val pattern: String) : RuleImportFailure("A condition of this rule has an invalid regular expression: \"$pattern\".")

    /** A regex condition uses syntax RE2 lacks (lookaround, backreference, possessive/atomic group). */
    class UnsupportedRegex(val pattern: String) : RuleImportFailure("A condition of this rule uses regex syntax that is not supported (lookarounds or backreferences): \"$pattern\".")

    /** A condition on an extracted value references a missing field, or uses a comparator/operand that does not fit it. */
    class InvalidExtractedValueCondition(val reason: String) : RuleImportFailure("A condition on an extracted value is invalid ($reason).")

    /** A detected-value condition has an unknown or disallowed detector/source/comparator, a bad occurrence, or an operand that is not a number. */
    class InvalidDetectedValueCondition(val reason: String) : RuleImportFailure("A condition on a detected number or amount is invalid ($reason).")

    /** Conditions are nested deeper than [maxDepth]. */
    class NestedTooDeeply(val maxDepth: Int) : RuleImportFailure("This rule's conditions are nested too deeply (max $maxDepth levels) and can't be imported.")

    /** The source is valid JSON but is not a Notificapp rules file (missing or different `format`). */
    class WrongFormat : RuleImportFailure("This file is not a Notificapp rules file.")

    /** A `send_webhook` action references a webhook ref that the file doesn't define. */
    class DanglingWebhookRef(val ref: String) : RuleImportFailure("A rule references the webhook \"$ref\", which is missing from this file.")

    /** A webhook in the file is malformed (blank name, bad URL, auth header collision). */
    class InvalidWebhook(val ref: String) : RuleImportFailure("The webhook \"$ref\" in this file is invalid.")
}
