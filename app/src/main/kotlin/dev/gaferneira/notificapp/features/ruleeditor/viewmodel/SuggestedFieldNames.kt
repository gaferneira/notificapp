package dev.gaferneira.notificapp.features.ruleeditor.viewmodel

import androidx.annotation.StringRes
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.extraction.FieldSuggester

/** The localized default name of a field proposed for [this] kind of detected value. */
@StringRes
internal fun FieldSuggester.Kind.suggestedFieldNameRes(): Int = when (this) {
    FieldSuggester.Kind.AMOUNT -> R.string.suggested_field_amount
    FieldSuggester.Kind.DATE -> R.string.suggested_field_date
    FieldSuggester.Kind.TIME -> R.string.suggested_field_time
    FieldSuggester.Kind.CODE -> R.string.suggested_field_code
    FieldSuggester.Kind.QUANTITY -> R.string.suggested_field_quantity
}
