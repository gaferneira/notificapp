package dev.gaferneira.notificapp.core.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import dev.gaferneira.notificapp.core.data.preferences.datastore.PreferenceKeys
import dev.gaferneira.notificapp.domain.model.preferences.MutedWarning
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

    @Test
    fun `preferences saved before muted warnings existed decode with none muted`() = runTest {
        val prefs = readWith("""{"themePreference":"DARK","version":1}""")

        prefs.mutedWarnings shouldBe emptyList()
        prefs.themePreference shouldBe ThemePreference.DARK
    }

    @Test
    fun `muted warnings round-trip including a mute without end`() = runTest {
        val prefs = readWith(
            """{"mutedWarnings":[{"type":"TOO_BROAD","ruleId":"r1","mutedUntil":99},{"type":"QUIET_RULE","ruleId":"r2"}]}""",
        )

        prefs.mutedWarnings shouldBe listOf(MutedWarning("TOO_BROAD", "r1", 99L), MutedWarning("QUIET_RULE", "r2", null))
    }
}
