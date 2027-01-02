package com.sasayaki.service.voice

import android.util.Log
import com.sasayaki.R
import com.sasayaki.data.preferences.UserPreferences
import com.sasayaki.domain.model.AppContext
import com.sasayaki.domain.model.Profile
import com.sasayaki.domain.transcription.DictationFailure
import com.sasayaki.service.AudioRecorder
import com.sasayaki.service.SilenceDetector
import com.sasayaki.service.bubble.BubblePhase
import com.sasayaki.service.bubble.BubbleUiState
import com.sasayaki.service.bubble.WAVEFORM_BARS
import com.sasayaki.service.dictation.ProcessedRecording
import com.sasayaki.service.dictation.ProcessesRecordings
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

internal const val CURSOR_CONTEXT_CHARS = 16

data class VoiceInputTarget(val appContext: AppContext?, val sensitive: Boolean, val micAllowed: Boolean, val incognito: Boolean)

/** A command sent to one editor. A remote commitText can succeed even when that editor refuses the text. */
class VoiceInputCommit(private val text: String, private val beforeCursor: suspend (Int) -> String?) {
    suspend fun matches(cursorMovement: Int): Boolean {
        if (cursorMovement != text.length) return false
        // The editor can move over existing text. Check a short suffix of what we sent on the same connection.
        val ending = text.takeLast(CURSOR_CONTEXT_CHARS)
        return beforeCursor(ending.length) == ending
    }
}

/**
 * VoiceInputSession records one dictation for the voice-input keyboard, using the same
 * processing as the bubble. It reports progress in the bubble's own states, so the keyboard
 * can draw the bubble's controls.
 */
class VoiceInputSession(
    private val scope: CoroutineScope,
    private val processor: ProcessesRecordings,
    private val preferences: Flow<UserPreferences>,
    private val activeProfile: suspend (packageName: String?) -> Profile,
    private val pickProfile: suspend (packageName: String?, profileId: Long) -> Profile,
    private val cacheDir: File,
    private val onRecordingChanged: (recording: Boolean) -> Unit,
    private val onText: suspend (String) -> VoiceInputCommit?,
    private val onCompletionHaptic: () -> Unit,
    private val onReturnToKeyboard: () -> Unit,
    private val getString: (resId: Int) -> String,
    private val describeError: (Throwable) -> String,
    private val waveformBars: Int = WAVEFORM_BARS,
    private val newRecorder: () -> AudioRecorder = ::AudioRecorder,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(BubbleUiState())
    val state: StateFlow<BubbleUiState> = _state.asStateFlow()

    private val _levels = MutableStateFlow<List<Float>>(emptyList())
    val levels: StateFlow<List<Float>> = _levels.asStateFlow()

    // No replay: a cursor move before this commit cannot confirm it.
    private val cursorChanges = MutableSharedFlow<Int>(extraBufferCapacity = 1)
    private var target: VoiceInputTarget? = null
    private var recorder: AudioRecorder? = null
    private var pcm: File? = null
    private var recordingJob: Job? = null
    private var watchJob: Job? = null
    private var processingJob: Job? = null
    private var profile: Deferred<Profile>? = null
    private var startedAt = 0L
    private var pausedAt = 0L
    private var pausedMs = 0L
    private var retryEntryId: Long? = null

    private val phase: BubblePhase get() = _state.value.phase

    fun start(target: VoiceInputTarget) {
        if (prepare(target)) record(target)
    }

    fun onSelectionChanged(oldStart: Int, oldEnd: Int, newStart: Int, newEnd: Int) {
        val start = minOf(oldStart, oldEnd)
        cursorChanges.tryEmit(if (start >= 0 && newStart == newEnd) newStart - start else 0)
    }

    /** prepare waits for a tap instead of recording, and reports whether recording may start. */
    fun prepare(target: VoiceInputTarget): Boolean {
        if (phase is BubblePhase.Processing || phase is BubblePhase.Recording) cancel()
        this.target = target
        when {
            target.sensitive -> fail(getString(R.string.dictation_error_sensitive_field))

            !target.micAllowed -> fail(getString(R.string.voice_error_microphone_permission))

            else -> {
                setPhase(BubblePhase.Idle)
                return true
            }
        }
        return false
    }

    fun stop() {
        if (phase !is BubblePhase.Recording) return
        val durationMs = recordedMs()
        val recordedPcm = pcm ?: return
        val job = recordingJob
        stopRecorder()
        setPhase(BubblePhase.Processing(cleaningUp = false))
        processingJob = scope.launch {
            try {
                job?.join()
                val outcome = processor.process(
                    pcm = recordedPcm,
                    durationMs = durationMs,
                    appContext = target?.appContext,
                    profile = profile?.await(),
                    onPostProcessing = ::showCleaningUp,
                    incognito = target?.incognito == true
                )
                currentCoroutineContext().ensureActive()
                when (outcome) {
                    ProcessedRecording.Empty -> setPhase(BubblePhase.Idle)
                    ProcessedRecording.NoSpeech -> setPhase(BubblePhase.NoSpeech)
                    is ProcessedRecording.Transcribed -> deliver(outcome.result)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                Log.e(TAG, "Voice input failed", e)
                fail(describeError(e))
            }
        }
        // A field restart can cancel the job before its body (and any finally block) runs.
        processingJob?.invokeOnCompletion { deleteAfterRecording(recordedPcm, job) }
    }

    /** cancel drops whatever is in progress and leaves the field untouched. */
    fun cancel() {
        processingJob?.cancel()
        processingJob = null
        if (phase is BubblePhase.Recording) {
            stopRecorder()
            recordingJob?.cancel()
            pcm?.let { deleteAfterRecording(it, recordingJob) }
        }
        setPhase(BubblePhase.Idle)
    }

    fun togglePause() {
        val recording = phase as? BubblePhase.Recording ?: return
        if (recording.paused) {
            pausedMs += now() - pausedAt
            recorder?.resume()
        } else {
            pausedAt = now()
            recorder?.pause()
        }
        setPhase(BubblePhase.Recording(paused = !recording.paused))
    }

    /** retry sends a saved failure again, or records anew when nothing was heard. */
    fun retry() {
        val entryId = retryEntryId
        when {
            phase is BubblePhase.Failed && entryId != null -> {
                setPhase(BubblePhase.Processing(cleaningUp = false))
                processingJob = scope.launch {
                    try {
                        deliver(processor.retry(entryId, ::showCleaningUp))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        currentCoroutineContext().ensureActive()
                        Log.e(TAG, "Voice input retry failed", e)
                        fail(describeError(e), retryEntryId)
                    }
                }
            }

            phase is BubblePhase.Failed || phase is BubblePhase.NoSpeech || phase is BubblePhase.Idle -> target?.let(::start)
        }
    }

    /** selectProfile switches the active profile, remembers it for the app, and applies it to a recording in progress. */
    fun selectProfile(profileId: Long) {
        val selection = scope.async { pickProfile(target?.appContext?.packageName, profileId) }
        if (phase is BubblePhase.Recording) profile = selection
        showProfileName(selection)
    }

    private fun record(target: VoiceInputTarget) {
        val newRecorder = newRecorder()
        val file = File(cacheDir, "voice_input_${now()}.pcm")
        recorder = newRecorder
        pcm = file
        retryEntryId = null
        startedAt = now()
        pausedMs = 0
        _levels.value = emptyList()
        val recordingProfile = scope.async { activeProfile(target.appContext?.packageName) }
        profile = recordingProfile
        showProfileName(recordingProfile)
        _state.update { it.copy(elapsedSeconds = 0) }
        setPhase(BubblePhase.Recording(paused = false))
        onRecordingChanged(true)
        recordingJob = scope.launch(Dispatchers.IO) {
            try {
                newRecorder.record(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice input recording failed", e)
            }
        }
        watchJob = scope.launch { watch(newRecorder) }
    }

    private suspend fun watch(recorder: AudioRecorder) {
        val detector = SilenceDetector(recorder.audioLevel, preferences.first().silenceThresholdMs)
        val levelsJob = scope.launch {
            recorder.audioLevel.collect { level -> _levels.update { (it + level).takeLast(waveformBars) } }
        }
        try {
            delay(SILENCE_GRACE_MS)
            while (true) {
                val recording = phase as? BubblePhase.Recording ?: break
                _state.update { it.copy(elapsedSeconds = recordedMs() / 1000) }
                if (recording.paused) {
                    detector.reset()
                } else if (detector.checkSilence()) {
                    stop()
                    break
                }
                delay(TICK_MS)
            }
        } finally {
            levelsJob.cancel()
        }
    }

    private fun showProfileName(selection: Deferred<Profile>) {
        scope.launch {
            val name = try {
                selection.await().name
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not load the profile", e)
                return@launch
            }
            _state.update { it.copy(profileName = name) }
        }
    }

    private fun stopRecorder() {
        recorder?.stop()
        watchJob?.cancel()
        onRecordingChanged(false)
    }

    private fun deleteAfterRecording(file: File, job: Job?) {
        // A recorder still starting up could open the file after cancellation.
        if (job == null) file.delete() else job.invokeOnCompletion { file.delete() }
    }

    private suspend fun deliver(result: Result<String>) {
        currentCoroutineContext().ensureActive()
        val text = result.getOrElse { error ->
            val failure = error as? DictationFailure
            return fail(describeError(failure?.cause ?: error), failure?.retryEntryId)
        }
        // Recognition succeeded. A later editor error must never offer to send this recording again.
        retryEntryId = null
        if (text.isBlank()) return setPhase(BubblePhase.Idle)

        val prefs = preferences.first()
        currentCoroutineContext().ensureActive()
        val sent = onText(text)
        currentCoroutineContext().ensureActive()
        if (sent == null) return fail(getString(R.string.voice_error_field_closed))
        if (prefs.returnToKeyboardAfterTyping && !confirmed(sent)) {
            return fail(getString(R.string.voice_error_insertion_unconfirmed))
        }
        _state.update { it.copy(phase = BubblePhase.Idle, justInserted = true) }
        if (prefs.vibrateOnRecord) onCompletionHaptic()
        if (prefs.returnToKeyboardAfterTyping) onReturnToKeyboard()
    }

    private suspend fun confirmed(sent: VoiceInputCommit): Boolean = try {
        withTimeoutOrNull(CURSOR_UPDATE_TIMEOUT_MS) { sent.matches(cursorChanges.first()) } == true
    } catch (e: CancellationException) {
        throw e
    } catch (_: RuntimeException) {
        // The editor can disconnect while we check the insertion.
        currentCoroutineContext().ensureActive()
        false
    }

    private fun fail(message: String, entryId: Long? = null) {
        retryEntryId = entryId
        setPhase(BubblePhase.Failed(message, canRetry = entryId != null))
    }

    // showCleaningUp is called from the processing thread, after a cancel may already have
    // returned the session to idle.
    private fun showCleaningUp() {
        _state.update { current ->
            if (current.phase is BubblePhase.Processing) current.copy(phase = BubblePhase.Processing(cleaningUp = true)) else current
        }
    }

    private fun setPhase(phase: BubblePhase) {
        _state.update { it.copy(phase = phase, justInserted = false) }
    }

    private fun recordedMs(): Long {
        val currentPause = if ((phase as? BubblePhase.Recording)?.paused == true) now() - pausedAt else 0L
        return (now() - startedAt - pausedMs - currentPause).coerceAtLeast(0L)
    }

    private companion object {
        const val TAG = "VoiceInputSession"
        const val CURSOR_UPDATE_TIMEOUT_MS = 1000L
        const val SILENCE_GRACE_MS = 1000L
        const val TICK_MS = 100L
    }
}
