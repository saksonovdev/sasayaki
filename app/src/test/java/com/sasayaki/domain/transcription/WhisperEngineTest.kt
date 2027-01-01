package com.sasayaki.domain.transcription

import android.app.Application
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.api.ApiClientFactory
import com.sasayaki.di.NetworkModule
import com.sasayaki.domain.provider.Endpoint
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetworkCapabilities

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class WhisperEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    private fun engine(online: Boolean): WhisperEngine {
        if (online) {
            val capabilities = ShadowNetworkCapabilities.newInstance()
            shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            shadowOf(connectivity).setNetworkCapabilities(checkNotNull(connectivity.activeNetwork), capabilities)
        } else {
            shadowOf(connectivity).clearAllNetworks()
        }
        return WhisperEngine(ApiClientFactory(NetworkModule.provideOkHttpClient()), NetworkMonitor(context))
    }

    private fun endpoint(url: String) = Endpoint(1, "Whisper", url, "", "whisper-1")

    @Test
    fun `on-device and external providers are available with a network`() {
        val engine = engine(online = true)
        assertTrue(engine.isAvailable(endpoint("http://127.0.0.1:18765")))
        assertTrue(engine.isAvailable(endpoint("http://192.168.1.10:8000")))
        assertTrue(engine.isAvailable(endpoint("https://speech.example.org")))
    }

    @Test
    fun `on-device transcription can start without a network or a health probe`() {
        val engine = engine(online = false)
        listOf(
            "http://127.0.0.1:18765",
            " http://LOCALHOST:8080/v1/ ",
            "http://[::1]:18765",
            "https://[0:0:0:0:0:0:0:1]/whisper"
        ).forEach { url -> assertTrue(url, engine.isAvailable(endpoint(url))) }
    }

    @Test
    fun `LAN and remote servers still need a network even when the URL mentions localhost`() {
        val engine = engine(online = false)
        listOf(
            "http://192.168.1.10:18765",
            "http://whisper.local",
            "http://[fd00::1]",
            "https://speech.example.org",
            "https://localhost.example.org",
            "https://127.0.0.1@other.example.org/v1",
            "https://other.example.org/localhost?host=127.0.0.1",
            "not a URL"
        ).forEach { url -> assertFalse(url, engine.isAvailable(endpoint(url))) }
    }
}
