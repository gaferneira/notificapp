package dev.gaferneira.notificapp.features.databrowser.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val VALUE_LABEL_FRACTION_DIGITS = 6

/**
 * Localized "start – end" label of the date range, a single date when both bounds fall on one day, or
 * "Since start" for an open-ended range (only a lower bound, e.g. seeded from an Insights window).
 */
@Composable
internal fun dateRangeLabel(dateFrom: Long?, dateTo: Long?): String {
    val locale = LocalConfiguration.current.locales[0]
    val zone = remember { ZoneId.systemDefault() }
    val formatter = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale) }
    fun Long.format(): String = formatter.format(Instant.ofEpochMilli(this).atZone(zone).toLocalDate())
    val from = (dateFrom ?: dateTo)?.format()
    val to = (dateTo ?: dateFrom)?.format()
    return when {
        from == null || to == null -> ""
        dateTo == null -> stringResource(R.string.data_filter_date_since_chip, from)
        from == to -> from
        else -> stringResource(R.string.data_filter_date_range_chip, from, to)
    }
}

/** "At least min", "At most max" or "min – max", numbers in the display locale. */
@Composable
internal fun valueRangeLabel(valueMin: Double?, valueMax: Double?): String {
    val locale = LocalConfiguration.current.locales[0]
    val format = remember(locale) { NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = VALUE_LABEL_FRACTION_DIGITS } }
    return when {
        valueMin != null && valueMax != null -> stringResource(R.string.data_filter_value_chip_between, format.format(valueMin), format.format(valueMax))
        valueMin != null -> stringResource(R.string.data_filter_value_chip_min, format.format(valueMin))
        valueMax != null -> stringResource(R.string.data_filter_value_chip_max, format.format(valueMax))
        else -> ""
    }
}
