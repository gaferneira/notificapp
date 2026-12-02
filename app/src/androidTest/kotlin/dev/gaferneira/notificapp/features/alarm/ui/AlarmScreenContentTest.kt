package dev.gaferneira.notificapp.features.alarm.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.test.platform.app.InstrumentationRegistry
import dev.gaferneira.notificapp.R
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import dev.gaferneira.notificapp.domain.model.AlarmBackgroundType
import org.junit.Rule
import org.junit.Test

/**
 * Stateless full-screen alarm content driven by fake state. Strings come from resources so the
 * tests are locale-independent; window flags and service wiring stay in `AlarmActivity`.
 */
class AlarmScreenContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val resources get() = InstrumentationRegistry.getInstrumentation().targetContext.resources
    private var dismissClicks = 0
    private var snoozeClicks = 0

    private fun str(id: Int, vararg args: Any) = resources.getString(id, *args)

    private fun ui(
        snoozeEnabled: Boolean = true,
        snoozeCount: Int = 0,
        snoozeMaxCount: Int = 3,
        text: String = "You got \$50 from Alex",
        appName: String = "Bank",
    ) = AlarmCallUi(
        content = AlarmUi(title = "Payment received", text = text, appName = appName),
        snooze = AlarmSnoozeUi(enabled = snoozeEnabled, durationMinutes = 5, count = snoozeCount, maxCount = snoozeMaxCount),
        background = AlarmBackgroundUi(type = AlarmBackgroundType.NONE, presetId = null, imageUri = null, imageIsDark = true),
    )

    private fun setContent(ui: AlarmCallUi, fontScale: Float? = null) {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale ?: density.fontScale)) {
                NotificappTheme {
                    AlarmScreenContent(ui = ui, onDismiss = { dismissClicks++ }, onSnooze = { snoozeClicks++ })
                }
            }
        }
    }

    @Test
    fun showsTriggeringNotificationContent() {
        setContent(ui())

        composeRule.onNodeWithText("Payment received").assertIsDisplayed()
        composeRule.onNodeWithText("You got \$50 from Alex").assertIsDisplayed()
        composeRule.onNodeWithText("Bank").assertIsDisplayed()
    }

    @Test
    fun omitsBlankAppNameAndText() {
        setContent(ui(text = "", appName = ""))

        composeRule.onNodeWithText("Payment received").assertIsDisplayed()
        composeRule.onNodeWithText("Bank").assertDoesNotExist()
    }

    @Test
    fun dismissButtonFiresDismiss() {
        setContent(ui())

        composeRule.onNodeWithText(str(R.string.alarm_action_dismiss)).performClick()

        check(dismissClicks == 1 && snoozeClicks == 0)
    }

    @Test
    fun snoozeButtonShowsDurationAndFiresSnooze() {
        setContent(ui())

        composeRule.onNodeWithText(str(R.string.alarm_action_snooze_with_duration, 5)).performClick()

        check(snoozeClicks == 1 && dismissClicks == 0)
    }

    @Test
    fun snoozeHiddenWhenDisabled() {
        setContent(ui(snoozeEnabled = false))

        composeRule.onNodeWithTag(ALARM_SNOOZE_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(ALARM_DISMISS_TAG).assertIsDisplayed()
    }

    @Test
    fun snoozeHiddenWhenMaxSnoozesReached() {
        setContent(ui(snoozeCount = 3, snoozeMaxCount = 3))

        composeRule.onNodeWithTag(ALARM_SNOOZE_TAG).assertDoesNotExist()
        composeRule.onNodeWithTag(ALARM_DISMISS_TAG).assertIsDisplayed()
    }

    @Test
    fun actionsStayVisibleAtLargeFontScale() {
        setContent(ui(text = "A fairly long notification body ".repeat(12)), fontScale = 2f)

        composeRule.onNodeWithTag(ALARM_SNOOZE_TAG).assertIsDisplayed()
        composeRule.onNodeWithTag(ALARM_DISMISS_TAG).assertIsDisplayed()
    }
}
