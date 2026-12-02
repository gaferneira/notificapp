package dev.gaferneira.notificapp.e2e

import androidx.test.uiautomator.By
import dev.gaferneira.notificapp.R
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test

/**
 * Settings redesign: the hub, its sub-screens (Data & storage, About, Open-source licenses) and the theme sheet,
 * driven through the real UI. The theme is restored to whatever it was, so the device is left as found.
 */
class SettingsNavigationE2ETest {

    @get:Rule
    internal val e2e = E2eRule()

    @Test
    fun hubAndSubScreensAreReachable_andThemeSwitchesAndRestores() {
        val ui = e2e.ui
        val app = e2e.app
        // Section headers render their title uppercased.
        val hub = By.text(ui.str(R.string.settings_section_general).uppercase())

        // Given the Settings hub
        app.launch()
        app.openTab(R.string.settings_title)

        // Then it shows the status card, General and More, with the About row visible without scrolling
        ui.waitForAny(
            "the monitoring status card",
            ui.text(R.string.settings_status_active),
            ui.text(R.string.settings_status_paused),
            ui.text(R.string.settings_status_no_access),
        )
        ui.require(hub, "the General card")
        ui.require(By.text(ui.str(R.string.settings_section_more).uppercase()), "the More card")
        val about = ui.require(ui.text(R.string.settings_about_title), "the About row")
        val settingsTab = ui.bottomMost(ui.text(R.string.settings_title), "the Settings tab")
        about.visibleBounds.bottom shouldBeLessThanOrEqual settingsTab.visibleBounds.top

        // When Data & storage is opened, then storage stats (loaded, not placeholders) and Backup are shown
        ui.click(ui.text(R.string.settings_data_storage_title), "Data & storage row")
        ui.require(ui.text(R.string.settings_storage_database_size), "the database size stat")
        ui.require(ui.text(R.string.settings_storage_notifications), "the notifications stat")
        ui.waitGone(ui.text(R.string.settings_storage_unavailable), "storage stats to load")
        ui.scrollTo(ui.text(R.string.settings_backup_title), "the Backup row")
        app.back(hub, "the Settings hub after Data & storage")

        // When About and then Open-source licenses are opened, then a known library is listed
        ui.click(ui.text(R.string.settings_about_title), "About row")
        ui.require(ui.text(R.string.settings_about_tagline), "the About hero")
        ui.click(ui.text(R.string.settings_open_source_licenses), "Open-source licenses row")
        // Sorted by name, so "Activity" is among the first rows; waiting (not swiping) also covers the list still loading.
        ui.require(By.text(KNOWN_LIBRARY), "library '$KNOWN_LIBRARY' in the licenses list")

        // And tapping it opens its license sheet; back closes the sheet, then the screens, up to the hub
        ui.click(By.text(KNOWN_LIBRARY), "library row '$KNOWN_LIBRARY'")
        ui.require(ui.text(R.string.settings_license_website), "the license sheet")
        app.back(ui.text(R.string.settings_open_source_licenses), "the licenses list after closing the sheet")
        app.back(ui.text(R.string.settings_about_tagline), "About after the licenses list")
        app.back(hub, "the Settings hub after About")

        // When the theme is switched through the sheet, then the row's value follows; the original theme is restored
        val original = currentTheme()
        val target = if (original == R.string.settings_theme_dark) R.string.settings_theme_light else R.string.settings_theme_dark
        try {
            app.openThemeSheet()
            app.pickTheme(target)
            ui.require(ui.text(target), "the theme row showing '${ui.str(target)}'")
        } finally {
            if (currentTheme() != original) {
                app.openThemeSheet()
                app.pickTheme(original)
            }
        }
        currentTheme() shouldBe original
    }

    /** The theme row's current value: Light/Dark are unique on the hub (language values never read that way). */
    private fun currentTheme(): Int = when {
        e2e.ui.has(e2e.ui.text(R.string.settings_theme_dark)) -> R.string.settings_theme_dark
        e2e.ui.has(e2e.ui.text(R.string.settings_theme_light)) -> R.string.settings_theme_light
        else -> R.string.settings_theme_system
    }

    private companion object {
        const val KNOWN_LIBRARY = "Activity"
    }
}
