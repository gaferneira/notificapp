@file:Suppress("UnusedPrivateMember", "unused")

package dev.gaferneira.notificapp.screenshot.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.android.tools.screenshot.PreviewTest
import dev.gaferneira.notificapp.core.designsystem.component.BarChart
import dev.gaferneira.notificapp.core.designsystem.component.BarChartEntry
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.screenshot.LightDark
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@PreviewTest
@LightDark
@Composable
fun ShotBarChart() = BarChartPreview()

private fun previewEntries(count: Int, value: (Int) -> Int) = List(count) { BarChartEntry(label = "D${it + 1}", value = value(it)) }.toImmutableList()

@Composable
private fun BarChartPreviewContent() {
    NotificappTheme {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(16.dp)) {
            BarChart(entries = previewEntries(7) { 0 }, contentDescription = "No activity")
            BarChart(entries = previewEntries(7) { (it * 3) % 5 + 1 }, contentDescription = "7 days", maxLabel = "Max 5")
            BarChart(entries = previewEntries(30) { (it * 7) % 11 }, contentDescription = "30 days", maxLabel = "Max 10", selectionLabel = { "Day ${it.label}: ${it.value} runs" })
            BarChart(entries = persistentListOf(), contentDescription = "Empty")
        }
    }
}

@Composable
private fun BarChartPreview() = BarChartPreviewContent()

@Composable
private fun BarChartPreviewDark() = BarChartPreviewContent()
