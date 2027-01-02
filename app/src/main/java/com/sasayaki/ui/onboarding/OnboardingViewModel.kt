package com.sasayaki.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sasayaki.data.preferences.PreferencesDataStore
import com.sasayaki.data.repository.LocalWhisperPlan
import com.sasayaki.data.repository.ProviderRepository
import com.sasayaki.di.ApplicationScope
import com.sasayaki.service.BubbleServiceController
import com.sasayaki.ui.settings.ProviderDraft
import com.sasayaki.ui.settings.ProviderEditorUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val providerRepository: ProviderRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val serviceController: BubbleServiceController,
    @ApplicationScope private val applicationScope: CoroutineScope
) : ViewModel() {
    val draft = ProviderDraft(providerRepository, viewModelScope)
    val providerState: StateFlow<ProviderEditorUiState> = draft.state
    val serviceRunning: StateFlow<Boolean> = serviceController.running

    fun saveProvider(confirmed: LocalWhisperPlan?, onSaved: () -> Unit) {
        draft.saveNew(confirmed, onSaved) { providerRepository.save(it, forOnboarding = true) }
    }

    fun startBubble() = serviceController.start()

    fun complete(onDone: () -> Unit) {
        applicationScope.launch { preferencesDataStore.setOnboardingCompleted() }
        onDone()
    }
}
