package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

private const val GRID_FONT_SCALE = 1.5f
private const val GRID_COLUMNS = 2
private val NARROW_WIDTH = 280.dp
private val STAT_VALUE_SIZE = 24.sp
private val STAT_VALUE_LINE_HEIGHT = 28.sp

/**
 * One stat in a [StatStrip]. [contentDescription] replaces the visible text for screen readers
 * (e.g. the full figure behind a compact "12.5k"). With [onClick] the whole cell is a button.
 */
data class StatStripItem(
    val value: String,
    val label: String,
    val contentDescription: String? = null,
    val onClick: (() -> Unit)? = null,
)

/**
 * One card (card color + hairline) holding [items] side by side, split by vertical hairlines. At a
 * large font scale or on a very narrow width the cells wrap into a two-column grid instead.
 */
@Composable
fun StatStrip(
    items: List<StatStripItem>,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val largeFont = LocalDensity.current.fontScale >= GRID_FONT_SCALE
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.radius.card),
        color = tokens.colors.card,
        border = BorderStroke(tokens.border.hairline, tokens.colors.hairline),
    ) {
        BoxWithConstraints {
            if (largeFont || maxWidth < NARROW_WIDTH) {
                StatGrid(items)
            } else {
                StatCellsRow(items, Modifier.height(IntrinsicSize.Min))
            }
        }
    }
}

@Composable
private fun StatCellsRow(items: List<StatStripItem>, modifier: Modifier = Modifier, padEnd: Int = 0) {
    Row(modifier = modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            if (index > 0) VerticalDivider(color = NotificappTheme.tokens.colors.hairline, modifier = Modifier.fillMaxHeight())
            StatCell(item)
        }
        repeat(padEnd) {
            VerticalDivider(color = NotificappTheme.tokens.colors.hairline, modifier = Modifier.fillMaxHeight())
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatGrid(items: List<StatStripItem>) {
    val tokens = NotificappTheme.tokens
    val rows = items.chunked(GRID_COLUMNS)
    Column {
        rows.forEachIndexed { index, rowItems ->
            if (index > 0) HorizontalDivider(thickness = tokens.border.hairline, color = tokens.colors.hairline)
            StatCellsRow(rowItems, Modifier.height(IntrinsicSize.Min), padEnd = GRID_COLUMNS - rowItems.size)
        }
    }
}

@Composable
private fun RowScope.StatCell(item: StatStripItem) {
    val tokens = NotificappTheme.tokens
    val base = Modifier.weight(1f)
    val interaction = if (item.onClick != null) {
        base.clickable(role = Role.Button, onClick = item.onClick)
    } else {
        base
    }
    Column(
        modifier = interaction
            .heightIn(min = tokens.sizes.minTouchTarget)
            .semantics(mergeDescendants = true) {
                item.contentDescription?.let { contentDescription = "$it, ${item.label}" }
            }
            .padding(horizontal = tokens.spacing.sm, vertical = tokens.spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = item.value,
            style = tokens.textStyles.displayStat.copy(fontSize = STAT_VALUE_SIZE, lineHeight = STAT_VALUE_LINE_HEIGHT),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StatStripPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.padding(tokens.spacing.lg)) {
            StatStrip(
                items = listOf(
                    StatStripItem("128", "Captured", onClick = {}),
                    StatStripItem("94", "Handled", onClick = {}),
                    StatStripItem("12.5k", "Actions", contentDescription = "12,543", onClick = {}),
                    StatStripItem("7", "Values"),
                ),
            )
            StatStrip(items = listOf(StatStripItem("551.009 kWh", "Usage"), StatStripItem("199,81\$", "Cost")))
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun StatStripPreview() = StatStripPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatStripPreviewDark() = StatStripPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun StatStripPreviewLargeFont() = StatStripPreviewContent()
