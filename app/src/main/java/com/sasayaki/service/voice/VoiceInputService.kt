package com.sasayaki.service.voice

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Resources
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sasayaki.data.preferences.PreferencesDataStore
import com.sasayaki.data.preferences.UserPreferences
import com.sasayaki.data.repository.ProfileRepository
import com.sasayaki.domain.model.AppContext
import com.sasayaki.domain.provider.describeConnectionError
import com.sasayaki.domain.transcription.dictationResources
import com.sasayaki.service.HapticFeedback
import com.sasayaki.service.bubble.BubbleActions
import com.sasayaki.service.bubble.BubbleAppearance
import com.sasayaki.service.bubble.OverlayLifecycleOwner
import com.sasayaki.service.dictation.RecordingProcessor
import com.sasayaki.service.fitToCursor
import com.sasayaki.service.isBankingPackage
import com.sasayaki.service.isSensitiveInputType
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * VoiceInputService is a voice-only input method. Its auxiliary voice subtype is what keyboards
 * look for when their mic key hands off to voice input. By default the panel stays open
 * after insertion so another dictation can follow.
 */
@AndroidEntryPoint
class VoiceInputService : InputMethodService() {
    @Inject lateinit var recordingProcessor: RecordingProcessor

    @Inject lateinit var preferencesDataStore: PreferencesDataStore

    @Inject lateinit var profileRepository: ProfileRepository

    private val scope = MainScope()
    private val lifecycleOwner = OverlayLifecycleOwner()
    private lateinit var session: VoiceInputSession
    private var hapticFeedback: HapticFeedback? = null
    private var panelResources by mutableStateOf<Resources?>(null)
    private val strings: Resources get() = panelResources ?: resources

    // canSwitchBack turns false when no previous keyboard exists, for example after Sasayaki
    // was picked as the keyboard; recording then waits for a tap instead of starting on focus.
    private var canSwitchBack = true

    private val preferences by lazy {
        preferencesDataStore.preferences.stateIn(scope, SharingStarted.Eagerly, UserPreferences())
    }

    override fun onCreate() {
        super.onCreate()
        lifecycleOwner.start()
        hapticFeedback = HapticFeedback(this)
        session = VoiceInputSession(
            scope = scope,
            processor = recordingProcessor,
            preferences = preferencesDataStore.preferences,
            activeProfile = { packageName ->
                profileRepository.switchToRememberedProfile(packageName)
                profileRepository.getActiveProfile()
            },
            pickProfile = { packageName, profileId ->
                profileRepository.activate(profileId)
                profileRepository.rememberProfileForApp(packageName, profileId)
                profileRepository.getActiveProfile()
            },
            waveformBars = KEYBOARD_WAVEFORM_BARS,
            cacheDir = cacheDir,
            onRecordingChanged = ::buzz,
            onText = ::insert,
            onCompletionHaptic = { hapticFeedback?.complete() },
            onReturnToKeyboard = ::switchBack,
            getString = { resId -> strings.getString(resId) },
            describeError = { error -> describeConnectionError(error, strings) }
        )
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let(lifecycleOwner::attachTo)
        return ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                val state by session.state.collectAsStateWithLifecycle()
                val levels = session.levels.collectAsStateWithLifecycle()
                val prefs by preferences.collectAsStateWithLifecycle()
                val profiles by profileRepository.profiles.collectAsStateWithLifecycle(emptyList())
                CompositionLocalProvider(LocalResources provides strings) {
                    VoiceInputPanel(
                        state = state,
                        levels = { levels.value },
                        profiles = profiles,
                        actions = BubbleActions(
                            onStart = session::retry,
                            onStop = session::stop,
                            onCancel = ::cancelAndSwitchBack,
                            onTogglePause = session::togglePause,
                            onCancelProcessing = ::cancelAndSwitchBack,
                            onRetry = session::retry,
                            onDismissError = ::cancelAndSwitchBack
                        ),
                        appearance = BubbleAppearance(prefs.wallpaperColors, prefs.bubbleTranslucent, prefs.bubbleMonochrome),
                        onSelectProfile = session::selectProfile,
                        onSwitchKeyboard = ::cancelAndSwitchBack,
                        keepScreenOnWhileRecording = prefs.keepScreenOnWhileRecording
                    )
                }
            }
        }
    }

    // The mic key expects dictation to start at once, so the panel opens recording.
    override fun onStartInputView(editorInfo: EditorInfo, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        panelResources = dictationResources()
        val target = target(editorInfo)
        // A restart can move focus between Compose fields with the same fieldId, or turn the
        // current field into a password field. Drop the old dictation and wait for a tap.
        if (restarting || !canSwitchBack) session.prepare(target) else session.start(target)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        session.cancel()
        super.onFinishInputView(finishingInput)
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        session.onSelectionChanged(oldSelStart, oldSelEnd, newSelStart, newSelEnd)
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onDestroy() {
        session.cancel()
        scope.cancel()
        lifecycleOwner.destroy()
        super.onDestroy()
    }

    private fun target(editorInfo: EditorInfo): VoiceInputTarget {
        val packageName = editorInfo.packageName
        val label = packageName?.let { name ->
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(name, 0)).toString() }.getOrNull()
        }
        return VoiceInputTarget(
            appContext = AppContext(label = label, packageName = packageName).takeIf { it.hasData },
            sensitive = isSensitiveInputType(editorInfo.inputType) || isBankingPackage(packageName),
            micAllowed = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
            incognito = editorInfo.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
        )
    }

    private suspend fun insert(text: String): VoiceInputCommit? {
        val connection = currentInputConnection ?: return null
        val fitted = fitToCursor(connection.beforeCursor(CURSOR_CONTEXT_CHARS), text)
        if (connection !== currentInputConnection || !connection.commitText(fitted, 1)) return null
        return VoiceInputCommit(fitted) { length -> connection.beforeCursor(length) }
    }

    // Both reads can wait for an editor in another process. Keep the keyboard responsive to cancellation.
    private suspend fun InputConnection.beforeCursor(length: Int) = withContext(Dispatchers.IO) {
        getTextBeforeCursor(length, 0)?.toString()
    }

    private fun cancelAndSwitchBack() {
        session.cancel()
        switchBack()
    }

    private fun switchBack() {
        canSwitchBack = switchToPreviousInputMethod()
        if (!canSwitchBack) requestHideSelf(0)
    }

    private fun buzz(recording: Boolean) {
        scope.launch {
            if (!preferencesDataStore.preferences.first().vibrateOnRecord) return@launch
            if (recording) hapticFeedback?.recordStart() else hapticFeedback?.recordStop()
        }
    }
}
