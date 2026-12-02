package dev.gaferneira.notificapp.features.ruletemplates.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplateInfo
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplateItem
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesEvent
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesUiState
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.collections.immutable.toImmutableList
import org.junit.Rule
import org.junit.Test

/**
 * Stateless template gallery driven by fake [RuleTemplatesUiState] built from the real catalog. Strings come from
 * resources so the tests are locale-independent; `RuleTemplatesViewModel` logic has its own unit tests.
 */
class RuleTemplatesScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private val events = mutableListOf<RuleTemplatesEvent>()
    private var backClicks = 0

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private val finance = RuleTemplates.all.first { it.category == "Finance" }
    private val noise = RuleTemplates.all.first { it.category == "Reminders" }

    private fun state(
        templates: List<RuleTemplateItem> = RuleTemplates.all.map { RuleTemplateItem(it) },
        selectedCategory: String? = null,
    ) = RuleTemplatesUiState(
        categories = RuleTemplates.all.map { it.category }.distinct().toImmutableList(),
        selectedCategory = selectedCategory,
        templates = templates.toImmutableList(),
    )

    private fun setContent(uiState: RuleTemplatesUiState) {
        composeRule.setContent {
            NotificappTheme {
                RuleTemplatesContent(uiState = uiState, onEvent = { events += it }, navigateBack = { backClicks++ })
            }
        }
    }

    private fun chip(label: String) = composeRule.onNode(hasText(label) and isSelectable())

    private fun card(template: RuleTemplateInfo) = composeRule.onNode(hasText(str(template.nameRes)) and hasClickAction())

    @Test
    fun showsTitleSubtitleAndBackNavigation() {
        setContent(state())

        composeRule.onNodeWithText(str(R.string.templates_title)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.templates_subtitle)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription(str(R.string.action_back)).performClick()

        backClicks shouldBe 1
    }

    @Test
    fun categoryChips_showAllFirstAndEachCategory_withAllSelectedByDefault() {
        setContent(state())

        chip(str(R.string.templates_filter_all)).assertIsSelected()
        chip(str(finance.categoryRes)).assertIsNotSelected()
        chip(str(noise.categoryRes)).assertIsNotSelected()
    }

    @Test
    fun selectedCategoryChip_isMarkedSelected() {
        setContent(state(selectedCategory = "Finance"))

        chip(str(finance.categoryRes)).assertIsSelected()
        chip(str(R.string.templates_filter_all)).assertIsNotSelected()
    }

    @Test
    fun categoryChips_sendTheMatchingSelection() {
        setContent(state(selectedCategory = "Finance"))

        chip(str(R.string.templates_filter_all)).performClick()
        chip(str(noise.categoryRes)).performClick()

        events shouldContainExactly listOf(
            RuleTemplatesEvent.OnCategorySelected(null),
            RuleTemplatesEvent.OnCategorySelected("Reminders"),
        )
    }

    @Test
    fun templateCards_showNameAndDescription() {
        setContent(state(templates = listOf(RuleTemplateItem(finance))))

        card(finance).assertIsDisplayed()
        composeRule.onNodeWithText(str(finance.descriptionRes)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(noise.nameRes)).assertCountEquals(0)
    }

    @Test
    fun templateCard_click_sendsTemplate() {
        setContent(state(templates = listOf(RuleTemplateItem(finance), RuleTemplateItem(noise))))

        card(noise).performClick()

        events shouldContainExactly listOf(RuleTemplatesEvent.OnTemplateClick(noise))
    }

    @Test
    fun templateCard_showsAddedAndEvidenceStatus() {
        setContent(state(templates = listOf(RuleTemplateItem(finance, isAdded = true), RuleTemplateItem(noise, matchCount = 7))))

        composeRule.onNodeWithText(str(R.string.templates_added)).assertIsDisplayed()
        composeRule.onNodeWithText(resources.getQuantityString(R.plurals.templates_evidence_matches, 7, 7)).assertIsDisplayed()
    }

    @Test
    fun startFromScratch_sendsEvent() {
        setContent(state())

        composeRule.onNodeWithText(str(R.string.home_create_rule_from_scratch)).performClick()

        events shouldContainExactly listOf(RuleTemplatesEvent.OnStartFromScratch)
    }

    @Test
    fun noTemplates_stillOffersFiltersAndStartFromScratch() {
        setContent(state(templates = emptyList()))

        chip(str(R.string.templates_filter_all)).assertIsDisplayed()
        composeRule.onNodeWithText(str(R.string.home_create_rule_from_scratch)).assertIsDisplayed()
        composeRule.onAllNodesWithText(str(finance.nameRes)).assertCountEquals(0)
    }
}
