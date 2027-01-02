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
import com.sasayaki.data.api.Health
import com.sasayaki.data.api.probeHealth
import com.sasayaki.ui.common.languageLabel
import com.sasayaki.ui.components.WhisperStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

// Never include API keys or credentials in the UI state or in health requests.
data class SpeechInfo(val id: Long, val name: String, val model: String, val language: String?, val healthUrl: String?)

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
            WhisperStatus(health)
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
