package dev.gaferneira.notificapp.features.onboarding.ui

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AppLogo
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.component.FlowStepRow
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.component.PagerDot
import dev.gaferneira.notificapp.core.designsystem.component.rememberFlowChipWidth
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingContract.UiEvent
import dev.gaferneira.notificapp.features.onboarding.contract.OnboardingHighlight
import dev.gaferneira.notificapp.features.onboarding.contract.onboardingHighlights

/**
 * Value Statement screen - First step of onboarding.
 * A brand hero, a swipeable carousel of When -> Do value props, and the "Get started" call to action.
 */
@Composable
internal fun FirstStepContent(
    onEvent: (UiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    // BoxWithConstraints exposes the viewport height so the scrollable Column below can be given
    // `heightIn(min = viewport height)`: the footer stays at the bottom when the content fits, and
    // the screen scrolls (instead of clipping) on small screens or at large font scales.
    BoxWithConstraints(modifier = modifier) {
        val minHeight = this.maxHeight
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .heightIn(min = minHeight)
                .padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.lg),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sectionGap)) {
                StepProgressIndicator(currentStep = 0, totalSteps = OnboardingContract.TOTAL_SETUP_STEPS)
                FirstStepHero()
                HighlightCarousel()
            }
            FirstStepFooter(onEvent = onEvent, modifier = Modifier.padding(top = tokens.spacing.sectionGap))
        }
    }
}

/** The brand hero: logo and name over the headline and description. */
@Composable
private fun FirstStepHero() {
    val tokens = NotificappTheme.tokens
    BrandHeroContainer {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            AppLogo(size = tokens.sizes.actionButton)
            Text(
                text = stringResource(R.string.onboarding_brand_name),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            Text(
                text = stringResource(R.string.onboarding_headline),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.onboarding_description),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.onBrandSecondary,
            )
        }
    }
}

/** Bottom section: CTA button, privacy line, and privacy policy link. */
@Composable
private fun FirstStepFooter(onEvent: (UiEvent) -> Unit, modifier: Modifier = Modifier) {
    val tokens = NotificappTheme.tokens
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
    ) {
        Button(
            onClick = { onEvent(UiEvent.OnGetStartedClicked) },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.onboarding_get_started))
        }
        ProcessedLocallyLine()
        PrivacyPolicyLink()
    }
}

/** Swipeable carousel walking new users through the app's key capabilities. */
@Composable
private fun HighlightCarousel() {
    val tokens = NotificappTheme.tokens
    val pagerState = rememberPagerState(pageCount = { onboardingHighlights.size })
    val pageState = stringResource(
        R.string.onboarding_carousel_page_state,
        pagerState.currentPage + 1,
        onboardingHighlights.size,
    )

    Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = tokens.spacing.md,
        ) { page ->
            HighlightCard(highlight = onboardingHighlights[page])
        }

        // The dots are decorative: expose one "Page X of Y" state instead of N unlabeled boxes.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics { stateDescription = pageState },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(onboardingHighlights.size) { page ->
                PagerDot(selected = page == pagerState.currentPage)
            }
        }
    }
}

/** A single carousel page: icon, title, description, and the When -> Do pair it illustrates. */
@Composable
private fun HighlightCard(
    highlight: OnboardingHighlight,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val chipWidth = rememberFlowChipWidth()
    NotificappCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
            ) {
                IconBadge(icon = highlight.icon)
                Text(
                    text = stringResource(highlight.titleRes),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
            }
            Text(
                text = stringResource(highlight.descriptionRes),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.colors.textSecondary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
                FlowStepRow(
                    label = stringResource(R.string.onboarding_highlight_when_label),
                    container = tokens.colorScheme.primaryContainer,
                    content = tokens.colorScheme.onPrimaryContainer,
                    chipMinWidth = chipWidth.width,
                    onChipMeasured = chipWidth::onMeasured,
                    showConnector = true,
                ) { FlowText(stringResource(highlight.triggerLabelRes)) }
                FlowStepRow(
                    label = stringResource(R.string.onboarding_highlight_do_label),
                    container = tokens.colors.accentContainer,
                    content = tokens.colors.onAccentContainer,
                    chipMinWidth = chipWidth.width,
                    onChipMeasured = chipWidth::onMeasured,
                    showConnector = false,
                ) { FlowText(stringResource(highlight.actionLabelRes)) }
            }
        }
    }
}

@Composable
private fun FlowText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = NotificappTheme.tokens.colors.textPrimary,
    )
}

@Composable
private fun FirstStepPreviewContent() {
    NotificappTheme { FirstStepContent(onEvent = {}) }
}

@Preview(showBackground = true, device = "id:pixel_5")
@Composable
private fun FirstStepContentPreview() = FirstStepPreviewContent()

@Preview(showBackground = true, device = "id:pixel_5", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FirstStepContentPreviewDark() = FirstStepPreviewContent()

@Preview(showBackground = true, device = "id:pixel_5", fontScale = 2f)
@Composable
private fun FirstStepContentPreviewLargeFont() = FirstStepPreviewContent()
