package com.sasayaki.service

import android.app.Application
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.preferences.UserPreferences
import com.sasayaki.ui.settings.RecordingSettingsScreen
import com.sasayaki.ui.theme.SasayakiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class RecordingSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var view: View

    @Test
    fun `the screen timeout setting reflects its value and reports changes`() {
        val prefs = mutableStateOf(UserPreferences())
        val changes = mutableListOf<Boolean>()
        compose.setContent {
            RecordingSettingsScreen(
                loaded = true,
                prefs = prefs.value,
                onSilenceThreshold = {},
                onPauseOtherAudio = {},
                onKeepScreenOnWhileRecording = { enabled ->
                    changes += enabled
                    prefs.value = prefs.value.copy(keepScreenOnWhileRecording = enabled)
                },
                onVibrateOnRecord = {},
                onReturnToKeyboardAfterTyping = {},
                onBack = {}
            )
        }

        val setting = compose.onNodeWithText("Keep screen on while recording")
        setting.assertIsOn().performClick().assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { assertEquals(listOf(false, true), changes) }
    }

    @Test
    fun `the keyboard switch shows what happens after insertion and reports both choices`() {
        val changes = showKeyboardSwitch()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Return to keyboard"))
        val setting = compose.onNodeWithText("Return to keyboard")
        setting.assertIsOff()
        compose.onNodeWithText("The voice panel stays open").assertIsDisplayed()
        setting.performClick().assertIsOn()
        compose.onNodeWithText("Continue typing right away").assertIsDisplayed()
        setting.performClick().assertIsOff()
        compose.runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test
    @Config(qualifiers = "ru-rRU-w320dp-h568dp-xhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `both keyboard choices fit on a narrow phone with large Russian text`() {
        showKeyboardSwitch(fontScale = 2f)
        val title = "Возвращать клавиатуру"
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(title))
        assertFits("После вставки текста", 2)
        assertFits(title, 2)
        assertFits("Панель остаётся открытой", 3)
        compose.onNodeWithText(title).performScrollTo().assertIsOff().performClick().assertIsOn()
        assertFits("Можно сразу печатать", 3)
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h400dp-land-xhdpi")
    fun `the keyboard switch stays clear of side navigation in landscape`() {
        showKeyboardSwitch()
        val label = "Return to keyboard"
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(label))

        fun boundsWithBar(left: Int, right: Int) = compose.onNodeWithText(label).run {
            compose.runOnIdle {
                val bars = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(left, 0, right, 0))
                    .build()
                ViewCompat.dispatchApplyWindowInsets(view, bars)
            }
            fetchSemanticsNode().boundsInRoot
        }

        val normal = boundsWithBar(0, 0)
        assertEquals(normal.right - 96, boundsWithBar(0, 96).right, 1f)
        assertEquals(normal.left + 96, boundsWithBar(96, 0).left, 1f)
    }

    private fun assertFits(text: String, maxLines: Int) {
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertFalse(text, layout.hasVisualOverflow)
        assertTrue("$text: ${layout.lineCount} lines", layout.lineCount <= maxLines)
    }

    private fun showKeyboardSwitch(fontScale: Float = 1f): List<Boolean> {
        val prefs = mutableStateOf(UserPreferences())
        val changes = mutableListOf<Boolean>()
        compose.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                SasayakiTheme {
                    RecordingSettingsScreen(
                        loaded = true,
                        prefs = prefs.value,
                        onSilenceThreshold = {},
                        onPauseOtherAudio = {},
                        onKeepScreenOnWhileRecording = {},
                        onVibrateOnRecord = {},
                        onReturnToKeyboardAfterTyping = { enabled ->
                            changes += enabled
                            prefs.value = prefs.value.copy(returnToKeyboardAfterTyping = enabled)
                        },
                        onBack = {}
                    )
                }
            }
        }
        return changes
    }
}
