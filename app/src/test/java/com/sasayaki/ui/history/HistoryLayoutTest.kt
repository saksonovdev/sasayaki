package com.sasayaki.ui.history

import android.app.Application
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.ui.theme.SasayakiTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "ru-rRU-w320dp-h672dp-xhdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HistoryLayoutTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a full Russian date leaves room for the word count at double font size`() {
        val date = LocalDate.of(2026, 12, 29)
        val group = DayGroup(date.toString(), DayLabel.Date(date), 7, emptyList())
        val state = HistoryUiState(loaded = true, hasHistory = true, groups = listOf(group))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                SasayakiTheme {
                    HistoryScreen(
                        state = state,
                        snackbarHostState = SnackbarHostState(),
                        onQueryChange = {},
                        onCopy = {},
                        onRetry = {},
                        onDelete = {},
                        onClearAll = {},
                        onEnableHistory = {},
                        loadRawText = { null }
                    )
                }
            }
        }

        compose.onNodeWithText("29 декабря", substring = true).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("7 слов", useUnmergedTree = true)
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val count = layouts.single()
        assertEquals(1, count.lineCount)
        assertFalse(count.isLineEllipsized(0))
        assertTrue(count.getLineRight(0) <= count.size.width)
        assertTrue(count.getLineBottom(0) <= count.size.height)
    }
}
