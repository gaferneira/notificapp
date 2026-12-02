package dev.gaferneira.notificapp.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme

/** The widest label sets the width of every chip, so stacked steps align. */
private const val LABEL_WIDTH_UNITS = 2

/**
 * Shares one chip width between the [FlowStepRow]s of a flow: each chip reports its width and all
 * of them grow to the widest (measured, so translated labels fit).
 */
@Stable
class FlowChipWidth internal constructor(private val density: androidx.compose.ui.unit.Density) {
    private var px by mutableIntStateOf(0)

    /** The width every chip should be at least. */
    val width: Dp get() = with(density) { px.toDp() }

    /** Reports a measured chip width. */
    fun onMeasured(measuredPx: Int) {
        if (measuredPx > px) px = measuredPx
    }
}

/** Remembers a [FlowChipWidth] to pass to every [FlowStepRow] of one flow. */
@Composable
fun rememberFlowChipWidth(): FlowChipWidth {
    val density = LocalDensity.current
    return remember(density) { FlowChipWidth(density) }
}

/**
 * One step of a flow: a pill [label] (uppercased) beside its [body]. With [showConnector] the row
 * takes the body's height and the space under the chip holds a down arrow that fills it, linking
 * this step to the next one. With [onClick] the whole step is one button.
 */
@Composable
@Suppress("LongParameterList") // A layout primitive: every argument is a distinct visual input
fun FlowStepRow(
    label: String,
    container: Color,
    content: Color,
    chipMinWidth: Dp,
    onChipMeasured: (Int) -> Unit,
    showConnector: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    body: @Composable ColumnScope.() -> Unit,
) {
    val tokens = NotificappTheme.tokens
    val clickable = if (onClick != null) {
        Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickable)
            .then(if (showConnector) Modifier.height(IntrinsicSize.Min) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        verticalAlignment = Alignment.Top,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label.uppercase(Locale.current.platformLocale),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = content,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .widthIn(min = maxOf(chipMinWidth, tokens.spacing.xxl * LABEL_WIDTH_UNITS))
                    .onSizeChanged { onChipMeasured(it.width) }
                    .background(container, CircleShape)
                    .padding(horizontal = tokens.spacing.md, vertical = tokens.spacing.xs),
            )
            if (showConnector) {
                ConnectorArrow(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = tokens.spacing.xl)
                        .padding(top = tokens.spacing.xs),
                )
            }
        }
        Column(modifier = Modifier.weight(1f), content = body)
    }
}

/** A vertical line with an arrowhead at the bottom, drawn to whatever height it is given. */
@Composable
fun ConnectorArrow(modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    val color = tokens.colors.textMuted
    Spacer(
        modifier = modifier
            .width(tokens.spacing.lg)
            .clearAndSetSemantics {}
            .drawBehind {
                val stroke = tokens.spacing.xxs.toPx()
                val head = tokens.spacing.xs.toPx() + stroke
                val centerX = size.width / 2
                val bottom = size.height - stroke / 2
                drawLine(color, Offset(centerX, 0f), Offset(centerX, bottom), stroke, StrokeCap.Round)
                drawLine(color, Offset(centerX - head, bottom - head), Offset(centerX, bottom), stroke, StrokeCap.Round)
                drawLine(color, Offset(centerX + head, bottom - head), Offset(centerX, bottom), stroke, StrokeCap.Round)
            },
    )
}
