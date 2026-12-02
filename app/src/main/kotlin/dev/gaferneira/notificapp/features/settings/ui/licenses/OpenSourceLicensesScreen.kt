package dev.gaferneira.notificapp.features.settings.ui.licenses

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.component.ErrorStateCard
import dev.gaferneira.notificapp.core.designsystem.component.GroupedListCard
import dev.gaferneira.notificapp.core.designsystem.component.SectionHeader
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.features.settings.ui.SettingsSubScreenTopBar
import dev.gaferneira.notificapp.features.settings.ui.SettingsTestTags
import dev.gaferneira.notificapp.features.settings.ui.components.rememberUrlOpener
import dev.gaferneira.notificapp.features.settings.viewmodel.LicensesUiState
import dev.gaferneira.notificapp.features.settings.viewmodel.LicensesViewModel

/**
 * Open-source licenses: the dependencies AboutLibraries' Gradle plugin bundled at build time
 * (offline and timestamp-free, so release builds stay reproducible), as design-system rows.
 * Tapping a row opens a sheet with the license details.
 */
@Composable
fun OpenSourceLicensesScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LicensesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    OpenSourceLicensesContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onRetry = viewModel::load,
        modifier = modifier,
    )
}

@Composable
internal fun OpenSourceLicensesContent(
    uiState: LicensesUiState,
    onBackClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    var selected by remember { mutableStateOf<Library?>(null) }
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            SettingsSubScreenTopBar(
                title = stringResource(R.string.settings_open_source_licenses),
                onBackClick = onBackClick,
            )
        },
    ) { innerPadding ->
        when {
            uiState.hasError -> ErrorStateCard(
                title = stringResource(R.string.settings_licenses_error_title),
                message = stringResource(R.string.settings_load_error_message),
                retryLabel = stringResource(R.string.settings_retry),
                onRetry = onRetry,
                isRetrying = false,
                modifier = Modifier.padding(innerPadding).padding(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm),
            )
            uiState.isLoading -> Unit
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .testTag(SettingsTestTags.LICENSES_LIST),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = tokens.spacing.gutter, vertical = tokens.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(tokens.spacing.headerGap),
            ) {
                item {
                    SectionHeader(
                        title = pluralStringResource(R.plurals.settings_licenses_count, uiState.libraries.size, uiState.libraries.size),
                    )
                }
                item {
                    GroupedListCard(items = uiState.libraries) { library ->
                        LicenseRow(library = library, onClick = { selected = library })
                    }
                }
            }
        }
    }
    selected?.let { LicenseSheet(library = it, onDismiss = { selected = null }) }
}

private fun Library.licenseNames(): String = licenses.joinToString(", ") { it.name }

@Composable
private fun LicenseRow(
    library: Library,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val details = listOfNotNull(library.artifactVersion, library.licenseNames().takeIf { it.isNotBlank() }).joinToString(" · ")
    Column(
        modifier = modifier
            .testTag(SettingsTestTags.LICENSE_ROW)
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = tokens.spacing.cardPadding, vertical = tokens.spacing.md),
    ) {
        Text(
            text = library.name,
            style = MaterialTheme.typography.titleSmall,
            color = tokens.colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (details.isNotEmpty()) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Sheet with a library's details: description, each license (its full text when the build bundled
 * it, otherwise a link to it) and the website link.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LicenseSheet(
    library: Library,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    val openUrl = rememberUrlOpener()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag(SettingsTestTags.LICENSE_SHEET),
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = tokens.colors.card,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = tokens.spacing.lg)
                .padding(bottom = tokens.spacing.lg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(tokens.spacing.sm),
        ) {
            Text(
                text = library.name,
                style = MaterialTheme.typography.titleLarge,
                color = tokens.colors.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
            library.artifactVersion?.let {
                Text(text = it, style = MaterialTheme.typography.labelMedium, color = tokens.colors.textSecondary)
            }
            library.description?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = tokens.colors.textSecondary)
            }
            library.licenses.forEach { license -> LicenseDetails(license = license) }
            LicenseActions(library = library, onOpenUrl = openUrl)
        }
    }
}

@Composable
private fun LicenseDetails(
    license: License,
    modifier: Modifier = Modifier,
) {
    val tokens = NotificappTheme.tokens
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(tokens.spacing.xs)) {
        Text(
            text = license.name,
            style = MaterialTheme.typography.titleSmall,
            color = tokens.colors.textPrimary,
        )
        license.licenseContent?.takeIf { it.isNotBlank() }?.let {
            Text(text = it, style = MaterialTheme.typography.bodySmall, color = tokens.colors.textSecondary)
        }
    }
}

/** The links (each license's page, the website) as one compact wrapping row. */
@Composable
private fun LicenseActions(
    library: Library,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(NotificappTheme.tokens.spacing.sm)) {
        library.licenses.forEach { license ->
            license.url?.takeIf { it.isNotBlank() }?.let { url ->
                TextButton(onClick = { onOpenUrl(url) }) { Text(stringResource(R.string.settings_license_view, license.name)) }
            }
        }
        library.website?.takeIf { it.isNotBlank() }?.let { site ->
            TextButton(onClick = { onOpenUrl(site) }) { Text(stringResource(R.string.settings_license_website)) }
        }
    }
}

private fun previewLicense(name: String, content: String? = null) = License(name = name, url = "https://example.org/$name", year = null, spdxId = name, licenseContent = content, hash = name)

private fun previewLibrary(
    name: String,
    version: String? = null,
    description: String? = null,
    licenses: Set<License> = emptySet(),
) = Library(
    uniqueId = "org.example:$name",
    artifactVersion = version,
    name = name,
    description = description,
    website = "https://example.org",
    developers = emptyList(),
    organization = null,
    scm = null,
    licenses = licenses,
)

private val previewLibraries = listOf(
    previewLibrary(
        name = "Core Kotlin Extensions",
        version = "1.19.0",
        description = "Kotlin extensions for the core artifact", // i18n-ignore: preview sample
        licenses = setOf(previewLicense("Apache-2.0", "Apache License, Version 2.0 ...")),
    ),
    previewLibrary(
        name = "A library with a very long name that has to wrap across more than a single line of the row",
        version = "2.0.0",
        licenses = setOf(previewLicense("BSD-3-Clause"), previewLicense("MIT")),
    ),
    previewLibrary(name = "Unlicensed sample"), // i18n-ignore: preview sample
)

@Composable
private fun LicensesPreviewContent(state: LicensesUiState) {
    NotificappTheme { OpenSourceLicensesContent(uiState = state, onBackClick = {}, onRetry = {}) }
}

@Preview(showBackground = true)
@Composable
private fun LicensesPreview() = LicensesPreviewContent(LicensesUiState(previewLibraries, isLoading = false))

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LicensesPreviewDark() = LicensesPreviewContent(LicensesUiState(previewLibraries, isLoading = false))

@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LicensesErrorPreviewDark() = LicensesPreviewContent(LicensesUiState(isLoading = false, hasError = true))
