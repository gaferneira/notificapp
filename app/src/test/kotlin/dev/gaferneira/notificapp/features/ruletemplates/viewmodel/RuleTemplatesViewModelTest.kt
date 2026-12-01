package dev.gaferneira.notificapp.features.ruletemplates.viewmodel

import app.cash.turbine.test
import dev.gaferneira.notificapp.core.extraction.RuleEngine
import dev.gaferneira.notificapp.core.rulesharing.RuleTemplates
import dev.gaferneira.notificapp.core.ui.StringResolver
import dev.gaferneira.notificapp.domain.repository.RuleTemplateRepository
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesEffect
import dev.gaferneira.notificapp.features.ruletemplates.contract.RuleTemplatesEvent
import dev.gaferneira.notificapp.features.ruletemplates.domain.RankRuleTemplatesUseCase
import dev.gaferneira.notificapp.features.ruletemplates.domain.TemplateRanker
import dev.gaferneira.notificapp.testutil.createTestNotification
import dev.gaferneira.notificapp.testutil.createTestRule
import dev.gaferneira.notificapp.testutil.fakes.FakeNotificationRepository
import dev.gaferneira.notificapp.testutil.fakes.FakeRuleRepository
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RuleTemplatesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: RuleTemplatesViewModel
    private val notificationRepository = FakeNotificationRepository()
    private val ruleRepository = FakeRuleRepository()
    private val strings = StringResolver { "" }
    private val templateRepository = mockk<RuleTemplateRepository> {
        coEvery { getTemplateText(any()) } answers { Result.success(readAsset(firstArg())) }
    }

    private fun readAsset(name: String): String = checkNotNull(javaClass.classLoader?.getResourceAsStream("rules/$name")).bufferedReader().use { it.readText() }

    private val bankPayment = RuleTemplates.find("bank-payment-tracker.json")!!

    private fun bankPaymentNotification() = createTestNotification(
        title = "Card purchase",
        content = "Purchase of \$12.99 at Corner Market",
        timestamp = System.currentTimeMillis() - 1000,
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        viewModel = createViewModel()
    }

    private fun createViewModel(): RuleTemplatesViewModel {
        val useCase = RankRuleTemplatesUseCase(templateRepository, notificationRepository, ruleRepository, TemplateRanker(RuleEngine()), testDispatcher)
        return RuleTemplatesViewModel(useCase, strings)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state lists every template with distinct categories and no filter`() {
        // Given: a freshly created ViewModel

        // Then: all templates are shown, unfiltered, with one chip per distinct category
        val state = viewModel.uiState.value
        state.selectedCategory shouldBe null
        state.templates.map { it.info }.shouldContainExactly(RuleTemplates.all)
        state.categories.shouldContainExactly(RuleTemplates.all.map { it.category }.distinct())
    }

    @Test
    fun `selecting a category filters the templates to that category`() {
        // Given: a category present in the catalog
        val category = RuleTemplates.all.first().category

        // When: selecting it
        viewModel.onEvent(RuleTemplatesEvent.OnCategorySelected(category))

        // Then: only templates of that category remain
        val state = viewModel.uiState.value
        state.selectedCategory shouldBe category
        state.templates.map { it.info }.shouldContainExactly(RuleTemplates.all.filter { it.category == category })
    }

    @Test
    fun `selecting All restores the full list`() {
        // Given: an active category filter
        viewModel.onEvent(RuleTemplatesEvent.OnCategorySelected(RuleTemplates.all.first().category))

        // When: selecting "All" (null)
        viewModel.onEvent(RuleTemplatesEvent.OnCategorySelected(null))

        // Then: the unfiltered list is back
        val state = viewModel.uiState.value
        state.selectedCategory shouldBe null
        state.templates.map { it.info }.shouldContainExactly(RuleTemplates.all)
    }

    @Test
    fun `clicking a template opens the editor with its asset file name`() = runTest(testDispatcher) {
        val template = RuleTemplates.all.first()

        viewModel.effect.test {
            // When: clicking a template
            viewModel.onEvent(RuleTemplatesEvent.OnTemplateClick(template))
            testDispatcher.scheduler.advanceUntilIdle()

            // Then: the editor opens pre-populated from that template
            awaitItem() shouldBe RuleTemplatesEffect.OpenRuleEditor(template.assetFileName)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `start from scratch opens the editor without a template`() = runTest(testDispatcher) {
        viewModel.effect.test {
            // When: choosing to start from scratch
            viewModel.onEvent(RuleTemplatesEvent.OnStartFromScratch)
            testDispatcher.scheduler.advanceUntilIdle()

            // Then: the editor opens blank
            awaitItem() shouldBe RuleTemplatesEffect.OpenRuleEditor(null)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `ranking re-orders templates by recent matches once it arrives`() = runTest(testDispatcher) {
        // Given: recent notifications matching only the bank payment template
        notificationRepository.setNotifications(listOf(bankPaymentNotification()))

        // When: the ViewModel loads
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // Then: it leads the list with evidence and every other template follows in curated order
        val state = viewModel.uiState.value
        state.templates.first().info shouldBe bankPayment
        (state.templates.first().matchCount ?: 0) shouldBeGreaterThan 0
        state.templates.drop(1).map { it.info }.shouldContainExactly(RuleTemplates.all.filter { it != bankPayment })
    }

    @Test
    fun `category filter applies on top of the ranked order`() = runTest(testDispatcher) {
        // Given: evidence for a template that is not first in the curated order
        notificationRepository.setNotifications(listOf(bankPaymentNotification()))
        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        // When: filtering to the bank template's category
        viewModel.onEvent(RuleTemplatesEvent.OnCategorySelected(bankPayment.category))

        // Then: only that category remains and the ranked template still leads it
        val state = viewModel.uiState.value
        state.templates.all { it.info.category == bankPayment.category } shouldBe true
        state.templates.first().info shouldBe bankPayment
    }

    @Test
    fun `a rule named like a template marks it added and moves it to the end`() = runTest(testDispatcher) {
        ruleRepository.setRules(listOf(createTestRule(name = RuleTemplates.all.first().name)))

        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        state.templates.last().info shouldBe RuleTemplates.all.first()
        state.templates.last().isAdded shouldBe true
    }

    @Test
    fun `history failure keeps the curated order`() = runTest(testDispatcher) {
        notificationRepository.backtestError = IllegalStateException("db down")

        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.templates.map { it.info }.shouldContainExactly(RuleTemplates.all)
    }

    @Test
    fun `unreadable template assets degrade to curated order without crashing`() = runTest(testDispatcher) {
        coEvery { templateRepository.getTemplateText(any()) } returns Result.failure(java.io.IOException("missing"))
        notificationRepository.setNotifications(listOf(bankPaymentNotification()))

        viewModel = createViewModel()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.templates.map { it.info }.shouldContainExactly(RuleTemplates.all)
    }

    @Test
    fun `ranking use case throwing keeps the curated order without crashing`() = runTest(testDispatcher) {
        // Given: a ranking use case that fails unexpectedly
        val failingUseCase = mockk<RankRuleTemplatesUseCase> {
            coEvery { this@mockk.invoke(any(), any()) } throws IllegalStateException("boom")
        }

        // When: the ViewModel loads
        viewModel = RuleTemplatesViewModel(failingUseCase, strings)
        testDispatcher.scheduler.advanceUntilIdle()

        // Then: the curated order stays and nothing crashed
        viewModel.uiState.value.templates.map { it.info }.shouldContainExactly(RuleTemplates.all)
    }
}
