package dev.gaferneira.notificapp.features.insights.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** A bottom sheet with a heading; [content] fills the space below it. Rows inside own their horizontal padding. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InsightsSheet(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = NotificappTheme.tokens
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier, containerColor = tokens.colors.canvas) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = tokens.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier.padding(horizontal = tokens.spacing.gutter).semantics { heading() },
            )
            content()
        }
    }
}
