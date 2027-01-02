package com.sasayaki.service.voice

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.R
import com.sasayaki.service.bubble.BubbleActions
import com.sasayaki.service.bubble.BubbleAppearance
import com.sasayaki.service.bubble.BubblePhase
import com.sasayaki.service.bubble.BubbleUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class VoiceInputPanelTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h568dp-xhdpi")
    fun `the Russian prompt fits at double font size and the keyboard button works`() {
        checkUnconfirmedInsertion("Проверьте, появился ли текст.", "Вернуться к клавиатуре")
    }

    @Test
    @Config(qualifiers = "en-rUS-w320dp-h568dp-xhdpi")
    fun `the English prompt fits at double font size and the keyboard button works`() {
        checkUnconfirmedInsertion("Check if the text was inserted.", "Back to keyboard")
    }

    private fun checkUnconfirmedInsertion(message: String, keyboard: String) {
        var switches = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                val error = stringResource(R.string.voice_error_insertion_unconfirmed)
                VoiceInputPanel(
                    state = BubbleUiState(BubblePhase.Failed(error, canRetry = false)),
                    levels = { emptyList() },
                    profiles = emptyList(),
                    actions = BubbleActions({}, {}, {}, {}, {}, {}, {}),
                    appearance = BubbleAppearance(),
                    onSelectProfile = {},
                    onSwitchKeyboard = { switches++ }
                )
            }
        }

        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(message).assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(layout.hasVisualOverflow)
        assertFalse(layout.isLineEllipsized(layout.lineCount - 1))
        compose.onNodeWithContentDescription(keyboard).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, switches) }
    }
}
