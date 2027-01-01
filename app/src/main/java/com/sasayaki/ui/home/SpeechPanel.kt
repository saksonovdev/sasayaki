package com.sasayaki.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sasayaki.R
import com.sasayaki.data.api.isOnDevice
import com.sasayaki.ui.common.languageLabel
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

// Never include API keys or credentials in the UI state or in health requests.
data class SpeechInfo(val id: Long, val name: String, val model: String, val language: String?, val healthUrl: String?)

internal fun localHealthUrl(base: String): String? {
    val url = base.trim().toHttpUrlOrNull() ?: return null
    if (!url.isOnDevice || url.port != 18765 || url.scheme != "http") return null
    if (url.encodedPath.trimEnd('/') !in setOf("", "/v1")) return null
    return url.newBuilder().username("").password("").query(null).fragment(null).encodedPath("/health").build().toString()
}

private val probeClient by lazy {
    OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .callTimeout(2, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
}

internal enum class Health { CHECKING, ONLINE, LOADING, OFFLINE }

internal fun probeHealth(url: String): Health = try {
    // Whisper closes idle connections before the next 15-second check. Each probe needs a fresh socket.
    val request = Request.Builder().url(url).header("Connection", "close").build()
    probeClient.newCall(request).execute().use { response ->
        when {
            response.code == 503 -> Health.LOADING
            response.isSuccessful && JSONObject(response.peekBody(1024).string()).optString("status") == "ok" -> Health.ONLINE
            else -> Health.OFFLINE
        }
    }
} catch (_: IOException) {
    Health.OFFLINE
} catch (_: org.json.JSONException) {
    Health.OFFLINE
}

@Composable
internal fun SpeechPanel(speech: SpeechInfo?) {
    if (speech == null) {
        Text(stringResource(R.string.asr_missing))
        return
    }
    val endpoint = speech.healthUrl
    if (endpoint != null) {
        key(endpoint) {
            val checks = remember(endpoint) {
                flow {
                    emit(Health.CHECKING)
                    while (true) {
                        emit(probeHealth(endpoint))
                        delay(15000L)
                    }
                }.flowOn(Dispatchers.IO)
            }
            val health by checks.collectAsStateWithLifecycle(initialValue = Health.CHECKING)
            val label = when (health) {
                Health.CHECKING -> R.string.local_check
                Health.ONLINE -> R.string.local_ok
                Health.LOADING -> R.string.local_loading
                Health.OFFLINE -> R.string.local_down
            }
            Text(
                "●  " + stringResource(label),
                style = MaterialTheme.typography.titleMedium,
                color = when (health) {
                    Health.OFFLINE -> MaterialTheme.colorScheme.error
                    Health.ONLINE -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.tertiary
                }
            )
        }
    }
    val language = speech.language?.takeIf { it.isNotBlank() }?.let { languageLabel(it) } ?: stringResource(R.string.asr_auto)
    Text(
        listOf(
            stringResource(R.string.asr_provider_label, speech.name),
            stringResource(R.string.asr_model_label, speech.model),
            stringResource(R.string.asr_lang_label, language)
        ).joinToString("\n"),
        style = MaterialTheme.typography.bodyMedium
    )
}
