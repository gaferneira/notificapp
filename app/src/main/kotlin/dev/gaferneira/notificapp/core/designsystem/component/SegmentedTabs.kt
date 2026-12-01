package dev.gaferneira.notificapp.core.designsystem.component

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/**
 * A segmented control: [labels] share a tonal track equally and the segment at [selectedIndex] is a
 * raised pill. Labels stay on one line and ellipsize, so four tabs fit a 360dp phone. Each segment
 * is a selectable tab with a 48dp minimum touch target.
 */
@Composable
fun SegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.tileContainer, CircleShape)
            .padding(tokens.spacing.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            Segment(label = label, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}

@Composable
private fun RowScope.Segment(label: String, selected: Boolean, onClick: () -> Unit) {
    val tokens = NotificappTheme.tokens
    val surface = if (selected) {
        Modifier
            .background(tokens.colors.card, CircleShape)
            .border(BorderStroke(tokens.border.hairline, tokens.colors.hairline), CircleShape)
    } else {
        Modifier
    }
    Row(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = tokens.sizes.minTouchTarget - tokens.spacing.sm)
            .clip(CircleShape)
            .then(surface)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = tokens.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SegmentedTabsPreviewContent() {
    NotificappTheme {
        val tokens = NotificappTheme.tokens
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md), modifier = Modifier.padding(tokens.spacing.lg)) {
            SegmentedTabs(labels = listOf("All", "Income", "Spendings"), selectedIndex = 0, onSelect = {})
            SegmentedTabs(labels = listOf("Rules", "Apps", "Actions", "Values"), selectedIndex = 2, onSelect = {})
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun SegmentedTabsPreview() = SegmentedTabsPreviewContent()

@Preview(showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SegmentedTabsPreviewDark() = SegmentedTabsPreviewContent()

@Preview(showBackground = true, widthDp = 360, fontScale = 2f)
@Composable
private fun SegmentedTabsPreviewLargeFont() = SegmentedTabsPreviewContent()
