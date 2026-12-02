package dev.gaferneira.notificapp.features.settings.viewmodel

import android.content.Context
import android.content.res.Resources
import dev.gaferneira.notificapp.R
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream

/**
 * Runs under Robolectric (JUnit 4 runner, Vintage engine) only because AboutLibraries' Android parser
 * uses `org.json`, which is a stub on the plain JVM. The raw resource itself is faked through a mocked Context.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LicensesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val context: Context = mockk()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun rawJson(json: String) {
        every { context.resources.openRawResource(R.raw.aboutlibraries) } answers { ByteArrayInputStream(json.toByteArray()) }
    }

    @Test
    fun `starts loading before the first parse completes`() = runTest(testDispatcher) {
        rawJson(LIBRARIES_JSON)

        val viewModel = LicensesViewModel(context, testDispatcher)

        viewModel.uiState.value.isLoading shouldBe true
        viewModel.uiState.value.libraries shouldBe emptyList()
    }

    @Test
    fun `loads libraries sorted by name ignoring case`() = runTest(testDispatcher) {
        rawJson(LIBRARIES_JSON)

        val viewModel = LicensesViewModel(context, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.isLoading shouldBe false
        viewModel.uiState.value.hasError shouldBe false
        viewModel.uiState.value.libraries.map { it.name }.shouldContainExactly("alpha", "Bravo", "charlie")
    }

    @Test
    fun `unreadable bundle reports an error and retry recovers`() = runTest(testDispatcher) {
        every { context.resources.openRawResource(R.raw.aboutlibraries) } throws Resources.NotFoundException()
        val viewModel = LicensesViewModel(context, testDispatcher)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.hasError shouldBe true
        viewModel.uiState.value.isLoading shouldBe false

        rawJson(LIBRARIES_JSON)
        viewModel.load()
        viewModel.uiState.value.isLoading shouldBe true
        viewModel.uiState.value.hasError shouldBe false
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.value.hasError shouldBe false
        viewModel.uiState.value.libraries.size shouldBe 3
    }

    private companion object {
        const val LIBRARIES_JSON = """{"libraries":[
            {"uniqueId":"org.b:bravo","name":"Bravo","developers":[],"licenses":[],"funding":[]},
            {"uniqueId":"org.c:charlie","name":"charlie","developers":[],"licenses":[],"funding":[]},
            {"uniqueId":"org.a:alpha","name":"alpha","developers":[],"licenses":[],"funding":[]}
        ],"licenses":{}}"""
    }
}
