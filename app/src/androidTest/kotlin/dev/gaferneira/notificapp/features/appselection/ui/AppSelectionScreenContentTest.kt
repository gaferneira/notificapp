package dev.gaferneira.notificapp.features.appselection.ui

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.ui.UiText
import dev.gaferneira.notificapp.domain.model.AppCategoryKey
import dev.gaferneira.notificapp.domain.model.AppInfo
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.AppFilter
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiEvent
import dev.gaferneira.notificapp.features.appselection.contract.AppSelectionContract.UiState
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test

/**
 * Stateless app-selection content driven by fake [UiState]. Strings come from resources so the tests are
 * locale-independent; `AppSelectionViewModel` logic has its own unit tests.
 */
class AppSelectionScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val events = mutableListOf<UiEvent>()

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private val apps = listOf(
        AppInfo("com.mail", "Mailbox", AppCategoryKey.EMAIL),
        AppInfo("com.chat", "Chatty", AppCategoryKey.MESSAGING),
        AppInfo("com.chat2", "Talkative", AppCategoryKey.MESSAGING),
        AppInfo("com.plain", "Plain", null),
    )

    @Suppress("LongParameterList") // test builder: one defaulted knob per scenario
    private fun state(
        selected: Set<String> = emptySet(),
        filter: AppFilter = AppFilter.All,
        query: String = "",
        isInitialSetup: Boolean? = true,
        isLoading: Boolean = false,
        error: UiText? = null,
        available: List<AppInfo> = apps,
    ) = UiState(
        availableApps = available.toImmutableList(),
        selectedPackageNames = selected,
        searchQuery = query,
        filter = filter,
        isLoading = isLoading,
        error = error,
        isInitialSetup = isInitialSetup,
    )

    private fun setContent(uiState: UiState) {
        composeRule.setContent {
            NotificappTheme { AppSelectionScreenContent(uiState = uiState, onEvent = { events += it }) }
        }
    }

    private fun chip(label: String) = composeRule.onNode(hasText(label) and isSelectable())

    // region modes

    @Test
    fun setupMode_showsTitleSubtitleAndContinue_withoutBackBar() {
        setContent(state(selected = setOf("com.mail")))

        composeRule.onNodeWithText(str(R.string.app_selection_header_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_header_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_continue)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.settings_monitored_apps_title)).assertCountEquals(0)
        composeRule.onAllNodesWithText(str(R.string.app_selection_save_count, 1)).assertCountEquals(0)
    }

    @Test
    fun settingsMode_showsBackBarAndSave_withoutSetupHeader() {
        setContent(state(selected = setOf("com.mail", "com.chat"), isInitialSetup = false))

        composeRule.onNodeWithText(str(R.string.settings_monitored_apps_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_save_count, 2)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.app_selection_header_title)).assertCountEquals(0)
        composeRule.onAllNodesWithText(str(R.string.app_selection_continue)).assertCountEquals(0)

        composeRule.onNodeWithContentDescription(str(R.string.app_selection_back_cd)).performClick()
        events shouldContainExactly listOf(UiEvent.OnBackClicked)
    }

    @Test
    fun continue_sendsEvent_whenSomethingIsSelected() {
        setContent(state(selected = setOf("com.mail")))

        composeRule.onNodeWithText(str(R.string.app_selection_continue)).assertIsEnabled().performClick()

        events shouldContainExactly listOf(UiEvent.OnContinueClicked)
    }

    // endregion

    // region search and filters

    @Test
    fun typingInSearch_sendsQueryEvent() {
        setContent(state())

        composeRule.onNode(hasSetTextAction()).performTextInput("mail")

        events shouldContain UiEvent.OnSearchQueryChanged("mail")
    }

    @Test
    fun filterChips_showAllSelectedAndCategoriesWithCounts() {
        setContent(state(selected = setOf("com.mail")))

        chip(str(R.string.status_all)).assertIsSelected().assert(hasText("4"))
        chip(str(R.string.app_selection_filter_selected)).assert(hasText("1"))
        chip(str(R.string.app_selection_category_email)).assert(hasText("1"))
        chip(str(R.string.app_selection_category_messaging)).assert(hasText("2"))
        composeRule.onAllNodesWithText(str(R.string.app_selection_category_shopping)).assertCountEquals(0)
    }

    @Test
    fun filterChips_sendTheMatchingFilter() {
        setContent(state())

        chip(str(R.string.app_selection_filter_selected)).performClick()
        chip(str(R.string.app_selection_category_messaging)).performClick()
        chip(str(R.string.status_all)).performClick()

        events shouldContainExactly listOf(
            UiEvent.OnFilterSelected(AppFilter.Selected),
            UiEvent.OnFilterSelected(AppFilter.Category(AppCategoryKey.MESSAGING)),
            UiEvent.OnFilterSelected(AppFilter.All),
        )
    }

    @Test
    fun activeCategoryChip_isSelected_andListIsNarrowed() {
        setContent(state(filter = AppFilter.Category(AppCategoryKey.MESSAGING)))

        chip(str(R.string.app_selection_category_messaging)).assertIsSelected()
        chip(str(R.string.status_all)).assertIsNotSelected()
        composeRule.onNodeWithText("Chatty").assertIsDisplayed()
        composeRule.onAllNodesWithText("Mailbox").assertCountEquals(0)
    }

    // endregion

    // region rows

    @Test
    fun rows_showNameAndCategory_andReflectSelection() {
        setContent(state(selected = setOf("com.mail")))

        composeRule.onNode(isToggleable() and hasText("Mailbox")).assertIsOn()
        composeRule.onNode(isToggleable() and hasText("Chatty")).assertIsOff()
    }

    @Test
    fun rowToggle_sendsEventWithNewValue() {
        setContent(state(selected = setOf("com.mail")))

        composeRule.onNode(isToggleable() and hasText("Chatty")).performClick()
        composeRule.onNode(isToggleable() and hasText("Mailbox")).performClick()

        events shouldContainExactly listOf(
            UiEvent.OnAppToggled("com.chat", true),
            UiEvent.OnAppToggled("com.mail", false),
        )
    }

    // endregion

    // region bottom bar

    @Test
    fun nothingSelected_showsHint_andDisablesContinue() {
        setContent(state())

        composeRule.onNodeWithText(str(R.string.app_selection_hint_select_one)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_continue)).assertIsNotEnabled()
    }

    @Test
    fun selection_showsCountText() {
        setContent(state(selected = setOf("com.mail", "com.chat")))

        composeRule.onNodeWithText(resources.getQuantityString(R.plurals.app_selection_selected_count, 2, 2)).assertIsDisplayed()
    }

    @Test
    fun selectAll_sendsToggle() {
        setContent(state())

        composeRule.onNodeWithText(str(R.string.app_selection_select_all)).performClick()

        events shouldContainExactly listOf(UiEvent.OnSelectAllToggled)
    }

    @Test
    fun allVisibleSelected_offersDeselectAll() {
        setContent(state(selected = apps.map { it.packageName }.toSet()))

        composeRule.onNodeWithText(str(R.string.app_selection_deselect_all)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(R.string.app_selection_select_all)).assertCountEquals(0)
    }

    @Test
    fun selectAll_isDisabledWhenNoAppIsVisible() {
        setContent(state(query = "zzz"))

        composeRule.onNodeWithText(str(R.string.app_selection_select_all)).assertIsNotEnabled()
    }

    @Test
    fun privacyNote_isShown() {
        setContent(state())

        composeRule.onNodeWithText(str(R.string.app_selection_footer_local)).assertIsDisplayed()
    }

    // endregion

    // region states

    @Test
    fun loading_showsSkeletonDescription_andNoRows() {
        setContent(state(isLoading = true, available = emptyList()))

        composeRule.onNodeWithContentDescription(str(R.string.app_selection_loading_description)).assertIsDisplayed()
        composeRule.onAllNodesWithText("Mailbox").assertCountEquals(0)
    }

    @Test
    fun error_showsMessage_andRetrySendsRefresh() {
        setContent(state(error = UiText.DynamicString("boom"), available = emptyList()))

        composeRule.onNodeWithText(str(R.string.app_selection_error_title)).assertIsDisplayed()
        composeRule.onNodeWithText("boom").assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_retry)).performClick()

        events shouldContainExactly listOf(UiEvent.OnRefresh)
    }

    @Test
    fun emptySearch_showsFilterEmptyState_andClearResetsSearchAndFilter() {
        setContent(state(query = "zzz"))

        composeRule.onNodeWithText(str(R.string.filter_empty_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.filter_empty_clear)).performClick()

        events shouldContainExactly listOf(UiEvent.OnSearchQueryChanged(""), UiEvent.OnFilterSelected(AppFilter.All))
    }

    @Test
    fun noInstalledApps_showsEmptyMessage() {
        setContent(state(available = emptyList()))

        composeRule.onNodeWithText(str(R.string.app_selection_empty)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.app_selection_empty_message)).assertIsDisplayed()
    }

    // endregion
}
