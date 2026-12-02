package dev.gaferneira.notificapp.core.ui.text

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import dev.gaferneira.notificapp.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** "Today", "Yesterday", or a locale-aware "Mon, 30 Nov" (with the year when it is not this one), for list day headers. */
@Composable
fun dayLabel(epochDay: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    val today = remember { LocalDate.now() }
    val day = LocalDate.ofEpochDay(epochDay)
    val todayLabel = stringResource(R.string.inbox_day_today)
    val yesterdayLabel = stringResource(R.string.inbox_day_yesterday)
    return remember(epochDay, locale, todayLabel, yesterdayLabel) { formatDayLabel(day, today, locale, todayLabel, yesterdayLabel) }
}

fun formatDayLabel(day: LocalDate, today: LocalDate, locale: Locale, todayLabel: String, yesterdayLabel: String): String = when (day) {
    today -> todayLabel
    today.minusDays(1) -> yesterdayLabel
    else -> {
        val skeleton = if (day.year == today.year) "EEEd MMM" else "EEEd MMM y"
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale).format(day)
    }
}

/** Locale short time (e.g. 21:56 or 9:56 PM); the day header above a row carries the date. */
@Composable
fun rememberRowTime(timestamp: Long): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(timestamp, locale) { formatRowTime(timestamp, locale, ZoneId.systemDefault()) }
}

fun formatRowTime(timestamp: Long, locale: Locale, zone: ZoneId): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(Instant.ofEpochMilli(timestamp).atZone(zone))
