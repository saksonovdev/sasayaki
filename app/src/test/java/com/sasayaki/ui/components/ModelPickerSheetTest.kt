package com.sasayaki.ui.components

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.R
import com.sasayaki.ui.theme.SasayakiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w320dp-h672dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ModelPickerSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private fun picker(models: List<String>, onSelect: (String?) -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                SasayakiTheme {
                    ModelPickerSheet(
                        title = stringResource(R.string.provider_speech_model),
                        models = models,
                        selected = null,
                        noneLabel = stringResource(R.string.provider_no_speech_model),
                        loading = false,
                        note = if (models.isEmpty()) stringResource(R.string.provider_models_untested_note) else null,
                        onSelect = onSelect,
                        onDismiss = {}
                    )
                }
            }
        }
    }

    @Test
    fun `manual entry works at double font size when Whisper has no list of models`() {
        var selected: String? = null
        picker(emptyList()) { selected = it }

        compose.onNode(hasSetTextAction()).performScrollTo().assertIsDisplayed().assertHeightIsAtLeast(56.dp)
            .performTextInput("whisper-1")
        compose.onNodeWithText("Выбрать").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("whisper-1", selected) }
    }

    @Test
    fun `search and selection still work with a long list of models`() {
        var selected: String? = null
        picker((1..40).map { "model-$it" }) { selected = it }

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("39")
        compose.onNodeWithText("model-39").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("model-39", selected) }
    }
}
