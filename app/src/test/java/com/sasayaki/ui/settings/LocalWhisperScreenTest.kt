package com.sasayaki.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.api.Health
import com.sasayaki.data.db.entity.ProfileEntity
import com.sasayaki.data.repository.LocalWhisperPlan
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.ui.onboarding.DictationMethod
import com.sasayaki.ui.onboarding.OnboardingActions
import com.sasayaki.ui.onboarding.OnboardingScreen
import com.sasayaki.ui.onboarding.OnboardingSetup
import com.sasayaki.ui.onboarding.OnboardingStep
import com.sasayaki.ui.theme.SasayakiTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w320dp-h672dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocalWhisperScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val initialFontScale = RuntimeEnvironment.getFontScale()
    private val plan = LocalWhisperPlan(ProfileEntity(1, "Заметки"), null, LocalWhisper.NAME, conflict = false)
    private var confirmed: LocalWhisperPlan? = null
    private var state by mutableStateOf(ProviderEditorUiState(loaded = true))
    private var form by mutableStateOf(ProviderForm("", "", "", null, null))
    private val actions = ProviderEditorActions(
        onNameChange = {},
        onUrlChange = {},
        onApiKeyChange = {},
        onSpeechModel = {},
        onCleanupModel = {},
        onTest = { state = state.copy(localHealth = Health.ONLINE) },
        onLocalWhisper = {
            form = ProviderForm(LocalWhisper.NAME, LocalWhisper.URL, "", LocalWhisper.MODEL, null)
            state = state.copy(localHealth = Health.LOADING)
        },
        onManual = { state = state.copy(localHealth = null) },
        onDismissConfirmation = { state = state.copy(confirmation = null) },
        onAdd = { if (it == null) state = state.copy(confirmation = plan) else confirmed = it },
        onDelete = {},
        onBack = {}
    )

    @After
    fun restoreFontScale() = RuntimeEnvironment.setFontScale(initialFontScale)

    private fun show(onboarding: Boolean, isNew: Boolean = true) {
        // The confirmation dialog has its own window and reads the system font scale.
        RuntimeEnvironment.setFontScale(2f)
        compose.setContent {
            SasayakiTheme(darkTheme = onboarding) {
                if (onboarding) {
                    OnboardingScreen(
                        OnboardingStep.PROVIDER,
                        form,
                        state,
                        actions,
                        OnboardingSetup(DictationMethod.KEYBOARD, emptyList(), false, false),
                        OnboardingActions({}, {}, {})
                    )
                } else {
                    ProviderEditorScreen(isNew, form, state, actions)
                }
            }
        }
    }

    @Test
    fun `onboarding allows retry then confirms the named profile in Russian at double font size`() {
        show(onboarding = true)
        compose.onNodeWithText("Whisper на этом телефоне").assertIsDisplayed().performClick()
        compose.onNodeWithText("Загрузка модели", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Проверить ещё раз").performScrollTo().performClick()
        compose.onNodeWithText("Сервер доступен", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Продолжить").performClick()
        compose.onNodeWithText("«Заметки»", substring = true).assertIsDisplayed()
        compose.onNode(hasAnyAncestor(isDialog()) and hasText("Обработка текста выключена", substring = true))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertNull(confirmed) }
        compose.onNodeWithText("Продолжить").performClick()
        compose.onNodeWithText("Применить").performClick()
        compose.runOnIdle { assertEquals(plan, confirmed) }
    }

    @Test
    fun `adding a provider can return to the editable prefilled address`() {
        show(onboarding = false)
        compose.onNodeWithText("Whisper на этом телефоне").performScrollTo().performClick()
        compose.onNodeWithText("Проверить подключение").assertDoesNotExist()
        compose.onNodeWithText("Настроить вручную").performScrollTo().performClick()
        compose.onNodeWithText(LocalWhisper.URL).assertIsDisplayed()
        compose.runOnIdle { assertNull(confirmed) }
    }

    @Test
    fun `a changed review opens at the warning and confirms only the new profile`() {
        show(onboarding = false)
        compose.onNodeWithText("Whisper на этом телефоне").performScrollTo().performClick()
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Продолжить"))
        compose.onNodeWithText("Продолжить").performClick()
        val summary = hasAnyAncestor(isDialog()) and hasText("Без ключа API", substring = true)
        compose.onNode(summary).performScrollTo()

        val revised = LocalWhisperPlan(ProfileEntity(2, "Личные заметки после встречи"), null, "Whisper (Termux) 2", conflict = true)
        compose.runOnIdle { state = state.copy(confirmation = revised, confirmationChanged = true) }
        compose.onNodeWithText("Профиль или провайдер изменился", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Личные заметки после встречи", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("отдельного провайдера", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNode(summary).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Применить").assertDoesNotExist()
        compose.onNodeWithText("Создать").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(revised, confirmed) }
    }

    @Test
    fun `an existing provider has no preset action`() {
        show(onboarding = false, isNew = false)
        compose.onNodeWithText("Адрес сервера").assertIsDisplayed()
        compose.onNodeWithText("Whisper на этом телефоне").assertDoesNotExist()
    }
}
