package com.sasayaki.ui.home

import android.app.Application
import android.content.res.Configuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.db.entity.DictationStats
import com.sasayaki.domain.model.Profile
import com.sasayaki.ui.common.dictationTime
import com.sasayaki.ui.theme.SasayakiTheme
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w320dp-h900dp-xhdpi", application = Application::class)
class HomeLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the same recording follows a change of app language`() {
        val timestamp = LocalDate.of(2026, 10, 15).atTime(17, 30).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val locale = mutableStateOf(Locale.US)
        compose.setContent {
            val config = Configuration(LocalConfiguration.current).apply { setLocale(locale.value) }
            CompositionLocalProvider(LocalConfiguration provides config) {
                Text(dictationTime(timestamp))
            }
        }
        compose.onNodeWithText("5:30", substring = true).assertIsDisplayed()
        compose.onNodeWithText("PM", substring = true).assertIsDisplayed()
        compose.runOnIdle { locale.value = Locale.forLanguageTag("ru-RU") }
        compose.onNodeWithText("17:30").assertIsDisplayed()
    }

    @Test
    fun `wordmark and statistics fit beside a usable profile selector with large Russian text`() {
        val state = HomeUiState(
            loaded = true,
            speechProviderConfigured = true,
            speech = SpeechInfo(1, "Whisper", "whisper-1", "ru", healthUrl = null),
            profiles = listOf(Profile(id = 1, name = "Default", isActive = true, language = "ru")) +
                (2L..12L).map { Profile(id = it, name = "Профиль $it", isActive = false) },
            today = DictationStats(12, 12_400, 6_000_000)
        )
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.5f)) {
                SasayakiTheme(darkTheme = true) {
                    HomeScreen(
                        state = state,
                        setupSteps = emptyList(),
                        voiceInputEnabled = true,
                        restrictedSettingsLikely = false,
                        snackbarHostState = SnackbarHostState(),
                        onStartService = {},
                        onStopService = {},
                        onSelectProfile = {},
                        onOpenProfiles = {},
                        onOpenHistory = {},
                        onOpenDictation = {},
                        onCopy = {}
                    )
                }
            }
        }

        compose.onNodeWithText("Язык: Русский", substring = true).assertIsDisplayed()
        for (text in listOf("SasayakiRU", "По умолчанию", "12,4K", "Задержка", "слов/мин")) {
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text, useUnmergedTree = true)
                .assertIsDisplayed()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertFalse(text, layouts.single().hasVisualOverflow)
        }
        compose.onNodeWithContentDescription("Сменить профиль").performClick()
        compose.onNodeWithText("Активный профиль").assertIsDisplayed()
        compose.onNodeWithText("Управление профилями").performScrollTo().assertIsDisplayed()
    }
}
