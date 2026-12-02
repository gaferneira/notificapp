package dev.gaferneira.notificapp.features.ruletrace.ui

import dev.gaferneira.notificapp.features.ruletrace.domain.TraceStepKind

/** Test tags for the rule trace screen. */
object RuleTraceTestTags {
    const val SKELETON = "rule_trace_skeleton"
    const val NOT_FOUND = "rule_trace_not_found"
    const val LOAD_ERROR = "rule_trace_load_error"
    const val VERDICT = "rule_trace_verdict"
    const val SOURCE = "rule_trace_source"
    const val EDIT = "rule_trace_edit"
    const val SHARE = "rule_trace_share"

    fun step(kind: TraceStepKind): String = "rule_trace_step_${kind.name.lowercase()}"
}
