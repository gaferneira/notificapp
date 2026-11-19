package dev.gaferneira.notificapp.features.databrowser.ui

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.ui.components.TonalCard
import dev.gaferneira.notificapp.core.ui.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.DataRecord
import dev.gaferneira.notificapp.domain.model.DataRecordField
import dev.gaferneira.notificapp.domain.model.RuleField
import dev.gaferneira.notificapp.domain.model.prominentField
import dev.gaferneira.notificapp.util.formatNotificationTime
import java.time.LocalDate
import java.util.Date
import java.util.Locale

/**
 * One captured record: a "rule · app · time" header, the prominent field (first CURRENCY/NUMBER, else the
 * first field) as label + large value, then the remaining fields as label/value rows. Tapping opens the
 * source notification.
 */
@Composable
fun DataRecordCard(record: DataRecord, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val emptyValue = stringResource(R.string.data_row_value_empty)
    val time = remember(record.createdAt, locale) { Date(record.createdAt).formatNotificationTime(locale) }
    val meta = stringResource(R.string.data_row_meta, record.ruleName, record.appName, time)
    val prominent = record.prominentField()

    TonalCard(modifier = modifier.clip(MaterialTheme.shapes.large).clickable(onClick = onClick)) {
        Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(4.dp))
        prominent?.let { field ->
            Text(
                text = field.name,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = remember(field, locale) { formatDataValue(field, locale) } ?: emptyValue,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        record.fields.filter { it !== prominent }.forEach { field ->
            Spacer(modifier = Modifier.height(4.dp))
            DataFieldRow(field = field, emptyValue = emptyValue, locale = locale)
        }
    }
}

@Composable
private fun DataFieldRow(field: DataRecordField, emptyValue: String, locale: Locale) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = field.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = remember(field, locale) { formatDataValue(field, locale) } ?: emptyValue,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

internal fun previewRecord() = DataRecord(
    executionId = "e1",
    notificationId = "n1",
    ruleName = "ICA Purchase",
    packageName = "com.ica",
    appName = "ICA",
    createdAt = System.currentTimeMillis(),
    fields = listOf(
        DataRecordField("v1", "Merchant", RuleField.FieldType.STRING, "ICA Maxi", null, null),
        DataRecordField("v2", "Amount", RuleField.FieldType.CURRENCY, "249.90 kr", 249.9, null, "SEK"),
        DataRecordField("v3", "Date", RuleField.FieldType.DATE, null, null, LocalDate.of(2026, 10, 30)),
    ),
)

@Preview(showBackground = true)
@Composable
private fun DataRecordCardPreview() {
    NotificappTheme(darkTheme = false, dynamicColor = false) {
        DataRecordCard(record = previewRecord(), onClick = {})
    }
}

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES, fontScale = 1.5f)
@Composable
private fun DataRecordCardPreviewDark() {
    NotificappTheme(darkTheme = true, dynamicColor = false) {
        DataRecordCard(record = previewRecord(), onClick = {})
    }
}
