package dev.gaferneira.notificapp.core.designsystem.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.MutableStyleState
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import io.kotest.matchers.collections.shouldContain
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression: a theme switch must re-resolve an already-composed `Style`. Tokens were provided via
 * a static CompositionLocal, so `Style` blocks reading `currentValue` were never re-run and cards
 * kept their old colors until recreated.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThemeSwitchStyleTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun styleIsReResolvedWithNewTokensAfterThemeSwitch() {
        val resolved = mutableListOf<Color>()
        val probe = Style { resolved += tokens.colors.card }
        var dark by mutableStateOf(false)
        rule.setContent {
            NotificappTheme(darkTheme = dark) {
                val state = remember { MutableStyleState(null) }
                Box(Modifier.size(40.dp).styleable(state, probe))
            }
        }
        rule.waitForIdle()
        resolved shouldContain LightNotificappColors.card

        dark = true
        rule.waitForIdle()
        resolved shouldContain DarkNotificappColors.card
    }
}
