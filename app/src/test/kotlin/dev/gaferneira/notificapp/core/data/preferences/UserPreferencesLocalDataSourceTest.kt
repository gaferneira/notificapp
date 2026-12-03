package dev.gaferneira.notificapp.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import dev.gaferneira.notificapp.core.data.preferences.datastore.PreferenceKeys
import dev.gaferneira.notificapp.domain.model.preferences.RetentionPeriod
import dev.gaferneira.notificapp.domain.model.preferences.RulesStatusFilter
import dev.gaferneira.notificapp.domain.model.preferences.ThemePreference
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class UserPreferencesLocalDataSourceTest {

    @TempDir
    lateinit var dir: File

    private suspend fun readWith(storedJson: String) = run {
        val store = PreferenceDataStoreFactory.create(produceFile = { File(dir, "prefs.preferences_pb") })
        store.edit { it[PreferenceKeys.USER_PREFERENCES] = storedJson }
        UserPreferencesLocalDataSource(store).observeUserPreferences().first()
    }

    @Test
    fun `a known rules status value restores as saved`() = runTest {
        val prefs = readWith("""{"rulesFilterSettings":{"status":"DRY_RUN"}}""")

        prefs.rulesFilterSettings.status shouldBe RulesStatusFilter.DRY_RUN
    }

    @Test
    fun `an unknown rules status value falls back to ALL and keeps the other preferences`() = runTest {
        val prefs = readWith("""{"themePreference":"DARK","rulesFilterSettings":{"status":"SOMETHING_NEW","selectedCategories":["Finance"]}}""")

        prefs.rulesFilterSettings.status shouldBe RulesStatusFilter.ALL
        prefs.rulesFilterSettings.selectedCategories shouldBe listOf("Finance")
        prefs.themePreference shouldBe ThemePreference.DARK
    }

    // Retention defaults to 90 days for new installs via onboarding (it writes the choice); the stored
    // decode default must stay NEVER so no existing install silently starts deleting data (ADR 015).

    @Test
    fun `no stored preferences yields NEVER retention`() = runTest {
        val store = PreferenceDataStoreFactory.create(produceFile = { File(dir, "empty.preferences_pb") })

        UserPreferencesLocalDataSource(store).observeUserPreferences().first().retentionPeriod shouldBe RetentionPeriod.NEVER
    }

    @Test
    fun `a stored blob without the retention field yields NEVER`() = runTest {
        readWith("""{"themePreference":"DARK"}""").retentionPeriod shouldBe RetentionPeriod.NEVER
    }

    @Test
    fun `a stored blob with NEVER retention keeps NEVER`() = runTest {
        readWith("""{"retentionPeriod":"NEVER"}""").retentionPeriod shouldBe RetentionPeriod.NEVER
    }

    @Test
    fun `a stored blob with an unknown retention value falls back to NEVER`() = runTest {
        readWith("""{"retentionPeriod":"DAYS_7"}""").retentionPeriod shouldBe RetentionPeriod.NEVER
    }

    @Test
    fun `a stored 90 day retention is kept`() = runTest {
        readWith("""{"retentionPeriod":"DAYS_90"}""").retentionPeriod shouldBe RetentionPeriod.DAYS_90
    }
}
