package dev.gaferneira.notificapp.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import dev.gaferneira.notificapp.core.designsystem.theme.NotificappTheme
import io.kotest.matchers.collections.shouldContainExactly
import org.junit.Rule
import org.junit.Test

/** Behaviour of the shared editor building blocks: [SheetScaffold] actions and [ChipSelector] selection. */
class EditorBuildingBlocksTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val clicks = mutableListOf<String>()

    @Test
    fun sheetScaffold_showsTitleSubtitleAndBody_andRoutesButtonClicks() {
        composeRule.setContent {
            NotificappTheme {
                SheetScaffold(
                    title = "Flash alert",
                    subtitle = "Blink the light",
                    primaryAction = SheetAction(label = "Add", onClick = { clicks += "add" }),
                    secondaryAction = SheetAction(label = "Cancel", onClick = { clicks += "cancel" }),
                ) { Text("Body") }
            }
        }

        composeRule.onNodeWithText("Flash alert").assertIsDisplayed()
        composeRule.onNodeWithText("Blink the light").assertIsDisplayed()
        composeRule.onNodeWithText("Body").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("Add").performClick()

        clicks shouldContainExactly listOf("cancel", "add")
    }

    @Test
    fun sheetScaffold_disabledPrimaryActionIgnoresClicks() {
        composeRule.setContent {
            NotificappTheme {
                SheetScaffold(
                    title = "Read aloud",
                    primaryAction = SheetAction(label = "Add", onClick = { clicks += "add" }, enabled = false),
                ) { Text("Body") }
            }
        }

        composeRule.onNodeWithText("Add").assertIsNotEnabled()
        composeRule.onNodeWithText("Add").performClick()

        clicks shouldContainExactly emptyList()
    }

    @Test
    fun chipSelector_marksTheSelectedPreset_andReportsTaps() {
        var selected by mutableStateOf(10)
        composeRule.setContent {
            NotificappTheme {
                ChipSelector(
                    label = "Snooze for",
                    options = listOf(ChipOption(5, "5 min"), ChipOption(10, "10 min")),
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
        }

        composeRule.onNodeWithText("Snooze for").assertIsDisplayed()
        composeRule.onNodeWithText("10 min").assertIsSelected()

        composeRule.onNodeWithText("5 min").performClick()

        composeRule.onNodeWithText("5 min").assertIsSelected()
    }

    @Test
    fun chipSelector_customChipIsSelectedInsteadOfPresets() {
        composeRule.setContent {
            NotificappTheme {
                ChipSelector(
                    label = "Window",
                    options = listOf(ChipOption(5, "5 min")),
                    selected = 5,
                    onSelect = {},
                    custom = CustomChip(label = "Custom", selected = true, onClick = { clicks += "custom" }),
                )
            }
        }

        composeRule.onNodeWithText("Custom").assertIsSelected().assertIsEnabled()
        composeRule.onNodeWithText("Custom").performClick()

        clicks shouldContainExactly listOf("custom")
    }
}
