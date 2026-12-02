package dev.gaferneira.notificapp.features.settings.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.gaferneira.notificapp.BuildConfig
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.AppLogo
import dev.gaferneira.notificapp.core.designsystem.component.BrandHeroContainer
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.IconBadge
import dev.gaferneira.notificapp.core.designsystem.component.NotificappCard
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.AppLinks
import dev.gaferneira.notificapp.core.ui.mvi.CollectOneOffEffects
import dev.gaferneira.notificapp.core.ui.navigation.NavOptions
import dev.gaferneira.notificapp.core.ui.navigation.Routes
import dev.gaferneira.notificapp.core.ui.navigation.Screen
import dev.gaferneira.notificapp.features.settings.contract.SettingsContract.UiEffect
import dev.gaferneira.notificapp.features.settings.contract.SettingsContract.UiEvent
import dev.gaferneira.notificapp.features.settings.ui.components.SettingsRow
import dev.gaferneira.notificapp.features.settings.ui.components.rememberUrlOpener
import dev.gaferneira.notificapp.features.settings.viewmodel.SettingsViewModel

/**
 * About sub-screen of Settings: brand hero, privacy policy, open-source licenses and (only while
 * one exists) the last crash report. Uses its own [SettingsViewModel] instance.
 */
@Composable
fun AboutScreen(
    onBackClick: () -> Unit,
    navigateTo: (Screen, NavOptions?) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    CollectOneOffEffects(viewModel.effect) { effect ->
        when (effect) {
            is UiEffect.NavigateToLicenses -> navigateTo(Routes.openSourceLicenses(), null)
            is UiEffect.ShareCrashReport -> shareCrashReport(context, effect.report)
            is UiEffect.ShowError -> snackbarHostState.showSnackbar(effect.message)
            // Raised by the hub and Data & storage, which have their own ViewModel instances.
            is UiEffect.NavigateToAppSelection,
            is UiEffect.NavigateToBackup,
            is UiEffect.NavigateToWebhookList,
            is UiEffect.NavigateToDataStorage,
            is UiEffect.NavigateToAbout,
            is UiEffect.OpenBatteryOptimizationSettings,
            is UiEffect.DataCleared,
            is UiEffect.ClearDataFailed,
            -> Unit
        }
    }

    AboutContent(
        hasCrashReport = uiState.hasCrashReport,
        onEvent = viewModel::onEvent,
        onBackClick = onBackClick,
        snackbarHostState = snackbarHostState,
    )
}

@Composable
internal fun AboutContent(
    hasCrashReport: Boolean,
    onEvent: (UiEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    versionName: String = BuildConfig.VERSION_NAME,
) {
    val spacing = NotificappTheme.tokens.spacing
    val openUrl = rememberUrlOpener()
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsSubScreenTopBar(
                title = stringResource(R.string.settings_about_title),
                onBackClick = onBackClick,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.gutter, vertical = spacing.sm)
                .testTag(SettingsTestTags.ABOUT),
            verticalArrangement = Arrangement.spacedBy(spacing.cardGap),
        ) {
            AboutHero(versionName = versionName)
            GroupedListCard(items = AboutRow.entries) { row ->
                when (row) {
                    AboutRow.Privacy -> SettingsRow(
                        icon = Icons.Default.PrivacyTip,
                        title = stringResource(R.string.settings_privacy_policy),
                        onClick = { openUrl(AppLinks.PRIVACY_POLICY_URL) },
                        modifier = Modifier.testTag(SettingsTestTags.ROW_PRIVACY),
                    )
                    AboutRow.Licenses -> SettingsRow(
                        icon = Icons.Default.Description,
                        title = stringResource(R.string.settings_open_source_licenses),
                        onClick = { onEvent(UiEvent.OnLicensesClicked) },
                        modifier = Modifier.testTag(SettingsTestTags.ROW_LICENSES),
                    )
                }
            }
            if (hasCrashReport) {
                CrashReportCard(
                    onShare = { onEvent(UiEvent.OnShareCrashReportClicked) },
                    onDelete = { onEvent(UiEvent.OnDeleteCrashReportClicked) },
                )
            }
        }
    }
}

private enum class AboutRow { Privacy, Licenses }

/** The screen's single headline element: logo, name, version, what the app is and its promise. */
@Composable
private fun AboutHero(
    versionName: String,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    BrandHeroContainer(modifier = modifier.testTag(SettingsTestTags.ABOUT_HERO)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
        ) {
            AppLogo(size = tokens.sizes.actionButton)
            Column {
                Text(
                    text = stringResource(R.string.settings_about_app_name),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.settings_about_version, versionName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.colors.onBrandSecondary,
                )
            }
        }
        Text(
            text = stringResource(R.string.settings_about_description),
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.colors.onBrandSecondary,
        )
        Text(
            text = stringResource(R.string.settings_about_tagline),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** Local-only crash report the user may share or delete; shown only while one exists. */
@Composable
private fun CrashReportCard(
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    NotificappCard(modifier = modifier.testTag(SettingsTestTags.CRASH_REPORT_CARD)) {
        // The card style already pads its content.
        Column(verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacing.md),
            ) {
                IconBadge(icon = Icons.Default.BugReport)
                Text(
                    text = stringResource(R.string.settings_crash_report_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.colors.textPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }
            Text(
                text = stringResource(R.string.settings_crash_report_caption),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.settings_crash_report_delete)) }
                TextButton(onClick = onShare) { Text(stringResource(R.string.settings_crash_report_share)) }
            }
        }
    }
}

/** Opens the system share sheet with the report as plain text; the user picks the destination. */
private fun shareCrashReport(context: Context, report: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, report)
    }
    context.startActivity(
        Intent.createChooser(send, context.getString(R.string.settings_crash_report_share))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
