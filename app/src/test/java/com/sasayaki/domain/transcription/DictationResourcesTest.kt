package com.sasayaki.domain.transcription

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.R
import com.sasayaki.domain.provider.describeConnectionError
import java.net.ConnectException
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en-rUS", application = Application::class)
class DictationResourcesTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `voice input and saved errors follow the app language even in an English service`() {
        val manager = context.getSystemService(LocaleManager::class.java)
        val previous = manager.applicationLocales
        val default = Locale.getDefault()
        try {
            manager.applicationLocales = LocaleList.forLanguageTags("ru-RU")
            val strings = context.dictationResources()
            assertEquals("По умолчанию", strings.getString(R.string.profile_default_label))
            assertEquals("Не удалось подключиться к серверу.", describeConnectionError(ConnectException(), strings))
            assertEquals("Default", context.getString(R.string.profile_default_label))
            assertEquals(default, Locale.getDefault())

            manager.applicationLocales = LocaleList.getEmptyLocaleList()
            assertSame(context.resources, context.dictationResources())
        } finally {
            manager.applicationLocales = previous
        }
    }
}
