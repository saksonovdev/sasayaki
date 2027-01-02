package com.sasayaki.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.sasayaki.R
import com.sasayaki.data.api.Health
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.ui.common.languageLabel
import com.sasayaki.ui.common.profileLabel
import com.sasayaki.ui.components.WhisperStatus
import com.sasayaki.ui.theme.Spacing

/** Show the result after a retry. In both manual forms the address follows the intro and the shortcut. */
@Composable
internal fun rememberProviderListState(health: Health?): LazyListState {
    val list = rememberLazyListState()
    var previous by remember { mutableStateOf(health) }
    LaunchedEffect(health) {
        if (previous != health) {
            previous = health
            list.scrollToItem(if (health == null) 2 else 0)
        }
    }
    return list
}

@Composable
internal fun LocalWhisperOption(state: ProviderEditorUiState, actions: ProviderEditorActions) {
    val focus = LocalFocusManager.current
    val health = state.localHealth
    if (health == null) {
        FilledTonalButton(
            onClick = {
                focus.clearFocus()
                actions.onLocalWhisper()
            },
            enabled = !state.saving,
            modifier = Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight)
        ) {
            Text(stringResource(R.string.local_whisper_phone), textAlign = TextAlign.Center)
        }
        return
    }

    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceBright) {
        Column(Modifier.fillMaxWidth().padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            WhisperStatus(health)
            WhisperSummary()
            TextButton(onClick = actions.onTest, enabled = !state.saving && health != Health.CHECKING) {
                Text(stringResource(R.string.provider_test_again))
            }
            TextButton(onClick = actions.onManual, enabled = !state.saving) {
                Text(stringResource(R.string.local_whisper_manual))
            }
        }
    }
}

@Composable
private fun WhisperSummary() {
    val language = LocalWhisper.LANGUAGE
    Text(
        listOf(
            LocalWhisper.URL,
            stringResource(R.string.asr_model_label, LocalWhisper.MODEL),
            stringResource(R.string.asr_lang_label, "${languageLabel(language)} ($language)"),
            stringResource(R.string.local_whisper_no_key),
            stringResource(R.string.local_whisper_cleanup_off)
        ).joinToString("\n"),
        style = MaterialTheme.typography.bodyMedium
    )
}

@Composable
internal fun LocalWhisperConfirmation(state: ProviderEditorUiState, actions: ProviderEditorActions) {
    val plan = state.confirmation ?: return
    key(plan) {
        AlertDialog(
            onDismissRequest = { if (!state.saving) actions.onDismissConfirmation() },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    if (state.confirmationChanged) {
                        Text(stringResource(R.string.local_whisper_changed), color = MaterialTheme.colorScheme.error)
                    }
                    Text(
                        stringResource(R.string.local_whisper_profile, profileLabel(plan.profileName)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    val provider = when {
                        plan.conflict -> R.string.local_whisper_conflict
                        plan.existingProviderId != null -> R.string.local_whisper_reuse
                        else -> R.string.local_whisper_new
                    }
                    Text(stringResource(provider, plan.providerName))
                    WhisperSummary()
                }
            },
            confirmButton = {
                TextButton(onClick = { actions.onAdd(plan) }, enabled = !state.saving) {
                    Text(stringResource(if (plan.conflict) R.string.local_whisper_create else R.string.local_whisper_apply))
                }
            },
            dismissButton = {
                TextButton(onClick = actions.onDismissConfirmation, enabled = !state.saving) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
