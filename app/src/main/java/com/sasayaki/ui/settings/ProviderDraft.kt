package com.sasayaki.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sasayaki.data.api.Health
import com.sasayaki.data.api.ServerAddressProblem
import com.sasayaki.data.api.localHealthUrl
import com.sasayaki.data.api.probeHealth
import com.sasayaki.data.repository.ConnectionResult
import com.sasayaki.data.repository.LocalWhisperPlan
import com.sasayaki.data.repository.ProviderRepository
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.domain.provider.ModelInfo
import com.sasayaki.domain.provider.ModelKind
import com.sasayaki.domain.provider.Provider
import com.sasayaki.domain.provider.isUnencryptedAddress
import com.sasayaki.domain.provider.serverAddressError
import com.sasayaki.domain.provider.suggestProviderName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ProviderDraft holds one provider while it is edited. Its fields are snapshot state so
 * text fields bound to them never lag a flow.
 */
class ProviderDraft(
    private val repository: ProviderRepository,
    private val scope: CoroutineScope,
    val id: Long = 0,
    private val checkHealth: suspend (String) -> Health = { withContext(Dispatchers.IO) { probeHealth(it) } }
) {
    var name by mutableStateOf("")
        private set
    var url by mutableStateOf("")
        private set
    var apiKey by mutableStateOf("")
        private set
    var speechModel by mutableStateOf<String?>(null)
        private set
    var cleanupModel by mutableStateOf<String?>(null)
        private set
    private var nameEdited = false
    private var speechModelChosen = false
    private var checkJob: Job? = null

    // Onboarding can return to this step. Only update the provider created by the same manual draft.
    private var savedManualId = 0L

    private val _state = MutableStateFlow(ProviderEditorUiState(loaded = id == 0L))
    val state: StateFlow<ProviderEditorUiState> = _state.asStateFlow()

    val form: ProviderForm get() = ProviderForm(name, url, apiKey, speechModel, cleanupModel)

    /** load fills the draft from the saved provider and returns false when it no longer exists. */
    suspend fun load(): Boolean {
        val provider = repository.get(id) ?: return false
        name = provider.name
        nameEdited = true
        url = provider.baseUrl
        apiKey = provider.apiKey
        speechModel = provider.speechModel
        cleanupModel = provider.cleanupModel
        speechModelChosen = true
        _state.update {
            it.copy(
                loaded = true,
                loadingModels = true,
                models = repository.models.value[id].orEmpty(),
                unencrypted = isUnencryptedAddress(provider.baseUrl)
            )
        }
        val models = repository.refreshModels(id)
        if (url == provider.baseUrl && apiKey == provider.apiKey) {
            _state.update { it.copy(loadingModels = false, models = models) }
        }
        return true
    }

    fun useLocalWhisper() {
        if (id != 0L || state.value.saving) return
        checkJob?.cancel()
        savedManualId = 0L
        name = LocalWhisper.NAME
        nameEdited = false
        url = LocalWhisper.URL
        apiKey = ""
        speechModel = LocalWhisper.MODEL
        speechModelChosen = true
        cleanupModel = null
        _state.value = ProviderEditorUiState(loaded = true, localHealth = Health.CHECKING)
        checkJob = scope.launch {
            val health = checkHealth(checkNotNull(localHealthUrl(LocalWhisper.URL)))
            ensureActive()
            _state.update { it.copy(localHealth = health) }
        }
    }

    /** Keep the prefilled values, but leave the one-tap profile changes behind. */
    fun editManually() {
        checkJob?.cancel()
        _state.update {
            it.copy(
                localHealth = null,
                confirmation = null,
                confirmationChanged = false,
                saveFailed = false,
                testing = false,
                result = null,
                unencrypted = isUnencryptedAddress(url)
            )
        }
    }

    fun onNameChange(value: String) {
        if (state.value.localHealth != null) editManually()
        name = value
        nameEdited = value.isNotBlank()
    }

    fun onUrlChange(value: String) {
        url = value
        if (!nameEdited) name = suggestProviderName(value).orEmpty()
        editManually()
        _state.update { it.copy(urlError = null, loadingModels = false, models = emptyList()) }
    }

    fun onApiKeyChange(value: String) {
        apiKey = value
        editManually()
        _state.update { it.copy(loadingModels = false, models = emptyList()) }
    }

    fun onSpeechModel(model: String?) {
        if (state.value.localHealth != null || state.value.testing) editManually()
        speechModel = model
        speechModelChosen = true
    }

    fun onCleanupModel(model: String?) {
        if (state.value.localHealth != null || state.value.testing) editManually()
        cleanupModel = model
    }

    fun test() {
        if (state.value.localHealth != null) return useLocalWhisper()
        if (!validateUrl()) return
        checkJob?.cancel()
        val input = form
        _state.update { it.copy(testing = true, result = null) }
        checkJob = scope.launch {
            val result = repository.test(input.url, input.apiKey, input.speechModel, input.cleanupModel, id.takeIf { it != 0L })
            ensureActive()
            val models = (result as? ConnectionResult.Connected)?.models.orEmpty()
            // On a saved provider null means "not used for speech", which a test must not undo.
            if (!speechModelChosen) speechModel = suggestSpeechModel(models)
            _state.update { it.copy(testing = false, result = result, models = models.ifEmpty { it.models }) }
        }
    }

    fun dismissConfirmation() {
        _state.update { it.copy(confirmation = null, confirmationChanged = false) }
    }

    /** Both new-provider screens must go through the same review before applying the preset. */
    fun saveNew(confirmed: LocalWhisperPlan?, onSaved: () -> Unit, saveManual: suspend (Provider) -> Long = { repository.save(it) }) {
        val current = state.value
        if (id != 0L || !current.canSave || current.confirmation != confirmed || !validateUrl()) return
        val manual = if (current.localHealth == null) toProvider().copy(id = savedManualId) else null
        _state.update { it.copy(saving = true, saveFailed = false) }
        scope.launch {
            val review = try {
                if (manual == null) {
                    repository.configureLocalWhisper(confirmed)
                } else {
                    savedManualId = saveManual(manual)
                    check(savedManualId != 0L)
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(saving = false, confirmation = null, saveFailed = true) }
                return@launch
            }
            _state.update {
                it.copy(saving = false, confirmation = review, confirmationChanged = review != null && confirmed != null)
            }
            if (review == null) onSaved()
        }
    }

    fun validateUrl(): Boolean {
        val error = if (url.isBlank()) ServerAddressProblem.EMPTY else serverAddressError(url)
        _state.update { it.copy(urlError = error?.message) }
        return error == null
    }

    fun showUrlError(error: ServerAddressProblem?) {
        _state.update { it.copy(urlError = error?.message) }
    }

    fun markFinished() {
        _state.update { it.copy(finished = true) }
    }

    fun toProvider() = Provider(
        id = id,
        name = name.trim().ifEmpty { suggestProviderName(url) ?: "Server" },
        baseUrl = url.trim(),
        apiKey = apiKey.trim(),
        speechModel = speechModel,
        cleanupModel = cleanupModel
    )

    private companion object {
        val preferredSpeechModels = listOf("large-v3-turbo", "large-v3", "whisper-1", "gpt-4o-mini-transcribe")

        fun suggestSpeechModel(models: List<ModelInfo>): String? {
            val speech = models.filter { it.kind == ModelKind.SPEECH }.map(ModelInfo::id)
            return preferredSpeechModels.firstNotNullOfOrNull { hint -> speech.firstOrNull { hint in it.lowercase() } }
                ?: speech.firstOrNull()
        }
    }
}
