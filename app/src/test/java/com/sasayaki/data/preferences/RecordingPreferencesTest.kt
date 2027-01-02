package com.sasayaki.data.preferences

import android.app.Application
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RecordingPreferencesTest {
    @Test
    fun `returning to the keyboard is opt-in and survives reopening and restoring preferences`() = runBlocking {
        withTimeout(5000) {
            val context = RuntimeEnvironment.getApplication()
            val secure = SecurePreferencesStore(context)
            val store = PreferencesDataStore(context, secure)
            assertFalse(UserPreferences().returnToKeyboardAfterTyping)
            assertFalse(store.preferences.first().returnToKeyboardAfterTyping)

            store.setReturnToKeyboardAfterTyping(true)
            val reopened = PreferencesDataStore(context, secure)
            val enabled = reopened.preferences.first()
            assertTrue(enabled.returnToKeyboardAfterTyping)

            reopened.setReturnToKeyboardAfterTyping(false)
            assertFalse(store.preferences.first().returnToKeyboardAfterTyping)
            store.restore(enabled)
            assertTrue(reopened.preferences.first().returnToKeyboardAfterTyping)
            store.restore(enabled.copy(returnToKeyboardAfterTyping = false))
            assertFalse(reopened.preferences.first().returnToKeyboardAfterTyping)
        }
    }

    @Test
    fun `keeping the screen on defaults to enabled and remembers changes`() = runBlocking {
        withTimeout(5000) {
            val context = RuntimeEnvironment.getApplication()
            val secure = SecurePreferencesStore(context)
            val store = PreferencesDataStore(context, secure)
            assertTrue(UserPreferences().keepScreenOnWhileRecording)
            assertTrue(store.preferences.first().keepScreenOnWhileRecording)

            store.setKeepScreenOnWhileRecording(false)
            val reopened = PreferencesDataStore(context, secure)
            assertFalse(reopened.preferences.first().keepScreenOnWhileRecording)

            reopened.setKeepScreenOnWhileRecording(true)
            assertTrue(store.preferences.first().keepScreenOnWhileRecording)
        }
    }
}
