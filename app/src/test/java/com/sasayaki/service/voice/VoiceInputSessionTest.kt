package com.sasayaki.service.voice

import com.sasayaki.R
import com.sasayaki.data.preferences.UserPreferences
import com.sasayaki.domain.model.AppContext
import com.sasayaki.domain.model.Profile
import com.sasayaki.domain.transcription.DictationFailure
import com.sasayaki.service.AudioRecorder
import com.sasayaki.service.bubble.BubblePhase
import com.sasayaki.service.dictation.ProcessedRecording
import com.sasayaki.service.dictation.ProcessesRecordings
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceInputSessionTest {
    @get:Rule
    val cache = TemporaryFolder()

    private val target = VoiceInputTarget(appContext = null, sensitive = false, micAllowed = true, incognito = false)
    private val enabled = UserPreferences(returnToKeyboardAfterTyping = true)
    private val events = mutableListOf<String>()
    private val retried = mutableListOf<Long>()
    private val sent = CompletableDeferred<Unit>()
    private var commit: (String) -> String? = { it }
    private var editor = ""
    private var beforeCursor: suspend (Int) -> String? = { editor.takeLast(it) }
    private var reportSelection = true
    private var outcome: ProcessedRecording = ProcessedRecording.Transcribed(Result.success("Яблоки."))
    private var retryResult: suspend () -> Result<String> = { Result.success("Ещё одна фраза.") }

    private val processor = object : ProcessesRecordings {
        override suspend fun process(
            pcm: File,
            durationMs: Long,
            appContext: AppContext?,
            profile: Profile?,
            onPostProcessing: () -> Unit,
            incognito: Boolean
        ) = outcome

        override suspend fun retry(entryId: Long, onPostProcessing: () -> Unit): Result<String> {
            retried += entryId
            onPostProcessing()
            return retryResult()
        }
    }

    private fun TestScope.session(prefs: Flow<UserPreferences> = flowOf(UserPreferences())): VoiceInputSession {
        lateinit var session: VoiceInputSession
        session = VoiceInputSession(
            scope = backgroundScope,
            processor = processor,
            preferences = prefs,
            activeProfile = { Profile(name = "Chat") },
            pickProfile = { _, id -> Profile(id = id, name = "Email") },
            cacheDir = cache.root,
            now = { testScheduler.currentTime },
            onRecordingChanged = {},
            onText = { text ->
                events += "commit: $text"
                sent.complete(Unit)
                commit(text)?.let { inserted ->
                    val start = editor.length
                    editor += inserted
                    val end = editor.length
                    if (reportSelection) backgroundScope.launch { session.onSelectionChanged(start, start, end, end) }
                    VoiceInputCommit(inserted, beforeCursor)
                }
            },
            onCompletionHaptic = { events += "buzz" },
            onReturnToKeyboard = { events += "switch" },
            getString = { resId -> "string $resId" },
            describeError = { error -> "failed: ${error.message}" },
            // The processor supplies the outcome. A pre-stopped recorder never opens the microphone.
            newRecorder = { AudioRecorder().apply { stop() } }
        )
        return session
    }

    private suspend fun VoiceInputSession.dictate() {
        start(target)
        stop()
        state.first { it.phase !is BubblePhase.Processing }
    }

    @Test
    fun `the default leaves the panel ready for a second phrase`() = runTest {
        reportSelection = false
        beforeCursor = { error("Disabled return must not read the field again") }
        val session = session()
        session.dictate()
        assertTrue(session.state.value.justInserted)
        session.retry()
        assertTrue(session.state.value.phase is BubblePhase.Recording)
        session.stop()
        session.state.first { it.justInserted }

        assertEquals(listOf("commit: Яблоки.", "buzz", "commit: Яблоки.", "buzz"), events)
    }

    @Test
    fun `one successful insertion returns once after the completion haptic`() = runTest {
        val session = session(flowOf(enabled))
        session.start(target)
        session.stop()
        session.stop()
        session.state.first { it.justInserted }
        session.cancel()
        runCurrent()

        assertEquals(listOf("commit: Яблоки.", "buzz", "switch"), events)
    }

    @Test
    fun `switching does not require vibration`() = runTest {
        val session = session(flowOf(enabled.copy(vibrateOnRecord = false)))
        session.dictate()
        assertEquals(listOf("commit: Яблоки.", "switch"), events)
    }

    @Test
    fun `the same panel picks up the new choice before the next insertion`() = runTest {
        val settings = MutableStateFlow(UserPreferences())
        val session = session(settings)
        session.dictate()
        settings.value = enabled
        session.dictate()

        assertEquals(listOf("commit: Яблоки.", "buzz", "commit: Яблоки.", "buzz", "switch"), events)
    }

    @Test
    fun `discarding a recording before the automatic stop leaves the keyboard alone`() = runTest {
        val session = session(flowOf(enabled))
        session.start(target)
        session.cancel()
        session.stop()
        runCurrent()

        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `a field restart immediately after stop deletes the old audio even before processing starts`() = runTest {
        val session = session(flowOf(enabled))
        session.start(target)
        val recorded = cache.newFile("voice_input_${testScheduler.currentTime}.pcm")
        session.stop()
        session.prepare(target.copy())
        backgroundScope.coroutineContext.job.children.toList().joinAll()

        assertFalse(recorded.exists())
        assertTrue(events.isEmpty())
    }

    @Test
    fun `a closed field gets neither completion feedback nor a switch`() = runTest {
        commit = { null }
        val session = session(flowOf(enabled))
        session.dictate()

        assertEquals(listOf("commit: Яблоки."), events)
        assertEquals(BubblePhase.Failed("string ${R.string.voice_error_field_closed}", canRetry = false), session.state.value.phase)
        assertFalse(session.state.value.justInserted)
    }

    @Test
    fun `a sent command without a cursor update stays on the panel even if an old or late update matches`() = runTest {
        reportSelection = false
        val session = session(flowOf(enabled))
        val end = "Яблоки.".length
        session.onSelectionChanged(0, 0, end, end)
        session.dictate()
        session.onSelectionChanged(0, 0, end, end)
        runCurrent()

        assertEquals(BubblePhase.Failed("string ${R.string.voice_error_insertion_unconfirmed}", false), session.state.value.phase)
        assertEquals(listOf("commit: Яблоки."), events)
        assertFalse(session.state.value.justInserted)
    }

    @Test
    fun `replacing a reversed selection confirms the fitted length exactly once`() = runTest {
        reportSelection = false
        commit = { " $it" }
        val session = session(flowOf(enabled))
        session.start(target)
        session.stop()
        sent.await()
        assertEquals(listOf("commit: Яблоки."), events)
        val end = 5 + " Яблоки.".length
        session.onSelectionChanged(13, 5, end, end)
        session.onSelectionChanged(13, 5, end, end)
        runCurrent()

        assertEquals(listOf("commit: Яблоки.", "buzz", "switch"), events)
    }

    @Test
    fun `a matching cursor move over existing text cannot confirm a refused insertion`() = runTest {
        beforeCursor = { "Пример." }
        val session = session(flowOf(enabled))
        session.dictate()

        assertEquals(BubblePhase.Failed("string ${R.string.voice_error_insertion_unconfirmed}", false), session.state.value.phase)
        assertEquals(listOf("commit: Яблоки."), events)
    }

    @Test
    fun `confirmation reads at most the last sixteen UTF-16 units sent`() = runTest {
        for (text in listOf("Да.", "В саду растут зелёные яблоки. 🍏")) {
            outcome = ProcessedRecording.Transcribed(Result.success(text))
            beforeCursor = { count ->
                assertEquals(minOf(16, text.length), count)
                editor.takeLast(count)
            }
            val session = session(flowOf(enabled))
            session.dictate()
            assertTrue(session.state.value.justInserted)
        }
    }

    @Test
    fun `a slow editor cannot trigger a late return after the cursor moved`() = runTest {
        beforeCursor = { count ->
            delay(1100L)
            editor.takeLast(count)
        }
        val session = session(flowOf(enabled))
        session.dictate()

        assertEquals(BubblePhase.Failed("string ${R.string.voice_error_insertion_unconfirmed}", false), session.state.value.phase)
        assertEquals(listOf("commit: Яблоки."), events)
    }

    @Test
    fun `a late confirmation cannot switch keyboards in another field`() = runTest {
        changeFieldDuringConfirmation { it.complete(editor) }
    }

    @Test
    fun `a disconnected editor cannot overwrite the warning for the new field`() = runTest {
        changeFieldDuringConfirmation { it.completeExceptionally(IllegalStateException("Editor disconnected")) }
    }

    private suspend fun TestScope.changeFieldDuringConfirmation(finish: (CompletableDeferred<String>) -> Unit) {
        val reading = CompletableDeferred<Unit>()
        val answer = CompletableDeferred<String>()
        beforeCursor = {
            reading.complete(Unit)
            withContext(NonCancellable) { answer.await() }
        }
        val session = session(flowOf(enabled))
        session.start(target)
        session.stop()
        reading.await()
        session.prepare(target.copy(sensitive = true))
        finish(answer)
        runCurrent()

        assertEquals(BubblePhase.Failed("string ${R.string.dictation_error_sensitive_field}", false), session.state.value.phase)
        assertEquals(listOf("commit: Яблоки."), events)
    }

    @Test
    fun `if an editor throws after a successful retry the saved audio cannot be resent`() = runTest {
        outcome = ProcessedRecording.Transcribed(Result.failure(DictationFailure(Exception("offline"), 7)))
        beforeCursor = { throw IllegalStateException("Editor disconnected") }
        val session = session(flowOf(enabled))
        session.dictate()
        session.retry()
        runCurrent()

        assertEquals(BubblePhase.Failed("string ${R.string.voice_error_insertion_unconfirmed}", false), session.state.value.phase)
        assertEquals(listOf("commit: Ещё одна фраза."), events)
        session.retry()
        runCurrent()
        assertEquals(listOf(7L), retried)
        assertTrue(session.state.value.phase is BubblePhase.Recording)
        session.cancel()
    }

    @Test
    fun `a different cursor move cannot trigger a delayed return`() = runTest {
        reportSelection = false
        beforeCursor = { throw AssertionError("Unexpected cursor movement must skip the text check") }
        val session = session(flowOf(enabled))
        session.start(target)
        session.stop()
        sent.await()
        session.onSelectionChanged(0, 0, 2, 2)
        runCurrent()
        session.onSelectionChanged(2, 2, 9, 9)
        runCurrent()

        assertTrue(session.state.value.phase is BubblePhase.Failed)
        assertEquals(listOf("commit: Яблоки."), events)
    }

    @Test
    fun `switching fields while waiting for the editor prevents a return`() = runTest {
        reportSelection = false
        val session = session(flowOf(enabled))
        session.start(target)
        session.stop()
        sent.await()
        session.prepare(target)
        session.onSelectionChanged(0, 0, 7, 7)
        runCurrent()

        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertEquals(listOf("commit: Яблоки."), events)
    }

    @Test
    fun `an input restart cancels recording even when two fields have the same attributes`() = runTest {
        val session = session(flowOf(enabled))
        session.start(target)
        assertTrue(session.prepare(target.copy()))
        session.stop()
        runCurrent()
        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertTrue(events.isEmpty())
        session.retry()
        assertTrue(session.state.value.phase is BubblePhase.Recording)
        session.cancel()
    }

    @Test
    fun `a field that becomes sensitive during retry cannot receive the result or switch keyboards`() = runTest {
        val response = CompletableDeferred<String>()
        outcome = ProcessedRecording.Transcribed(Result.failure(DictationFailure(Exception("offline"), 9)))
        retryResult = { withContext(NonCancellable) { Result.success(response.await()) } }
        val session = session(flowOf(enabled))
        session.dictate()
        session.retry()
        runCurrent()
        session.prepare(target.copy(sensitive = true))
        response.complete("Запоздалый ответ.")
        runCurrent()
        session.retry()
        runCurrent()

        assertEquals(listOf(9L), retried)
        assertEquals(BubblePhase.Failed("string ${R.string.dictation_error_sensitive_field}", false), session.state.value.phase)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `empty recordings silence blank transcripts and failures never return automatically`() = runTest {
        val session = session(flowOf(enabled))
        for (result in listOf(
            ProcessedRecording.Empty,
            ProcessedRecording.NoSpeech,
            ProcessedRecording.Transcribed(Result.success(" \n")),
            ProcessedRecording.Transcribed(Result.failure(Exception("offline")))
        )) {
            outcome = result
            session.dictate()
            assertFalse(session.state.value.justInserted)
            assertTrue(events.isEmpty())
        }
    }

    @Test
    fun `retry returns only after a saved result is inserted`() = runTest {
        outcome = ProcessedRecording.Transcribed(Result.failure(DictationFailure(Exception("offline"), 7)))
        val session = session(flowOf(enabled))
        session.dictate()
        assertTrue((session.state.value.phase as BubblePhase.Failed).canRetry)
        assertTrue(events.isEmpty())

        session.retry()
        session.retry()
        runCurrent()
        assertEquals(listOf(7L), retried)
        assertEquals(listOf("commit: Ещё одна фраза.", "buzz", "switch"), events)
        assertTrue(session.state.value.justInserted)
    }

    @Test
    fun `an unconfirmed insertion after retry never offers to send the same audio again`() = runTest {
        reportSelection = false
        outcome = ProcessedRecording.Transcribed(Result.failure(DictationFailure(Exception("offline"), 7)))
        val session = session(flowOf(enabled))
        session.dictate()
        session.retry()
        val failed = session.state.first { it.phase is BubblePhase.Failed }
        assertFalse((failed.phase as BubblePhase.Failed).canRetry)

        session.retry()
        runCurrent()
        assertTrue(session.state.value.phase is BubblePhase.Recording)
        assertEquals(listOf(7L), retried)
        assertEquals(listOf("commit: Ещё одна фраза."), events)
        session.cancel()
    }

    @Test
    fun `changing field during the settings read cancels insertion and return`() = runTest {
        val reading = CompletableDeferred<Unit>()
        val settings = CompletableDeferred<UserPreferences>()
        val session = session(
            flow {
                reading.complete(Unit)
                emit(settings.await())
            }
        )
        session.start(target)
        session.stop()
        reading.await()
        session.prepare(target.copy(appContext = AppContext(label = "Notes", packageName = "example.notes")))
        settings.complete(enabled)
        runCurrent()

        assertTrue(events.isEmpty())
        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertFalse(session.state.value.justInserted)
        session.dictate()
        assertEquals(listOf("commit: Яблоки.", "buzz", "switch"), events)
    }

    @Test
    fun `a late retry after manual cancellation cannot switch the new keyboard`() = runTest {
        val response = CompletableDeferred<String>()
        outcome = ProcessedRecording.Transcribed(Result.failure(DictationFailure(Exception("offline"), 9)))
        retryResult = { withContext(NonCancellable) { Result.success(response.await()) } }
        val session = session(flowOf(enabled))
        session.dictate()
        session.retry()
        runCurrent()
        assertEquals(listOf(9L), retried)
        session.cancel()
        response.complete("Запоздалый ответ.")
        runCurrent()

        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `password fields are refused without recording`() = runTest {
        val session = session()

        session.start(VoiceInputTarget(appContext = null, sensitive = true, micAllowed = true, incognito = false))

        val phase = session.state.value.phase as BubblePhase.Failed
        assertEquals("string ${R.string.dictation_error_sensitive_field}", phase.message)
        assertEquals(false, phase.canRetry)
    }

    @Test
    fun `a missing microphone permission is explained`() = runTest {
        val session = session()

        session.start(VoiceInputTarget(appContext = null, sensitive = false, micAllowed = false, incognito = false))

        assertEquals("string ${R.string.voice_error_microphone_permission}", (session.state.value.phase as BubblePhase.Failed).message)
    }

    @Test
    fun `a refused field cannot be retried into recording`() = runTest {
        val session = session()
        session.start(VoiceInputTarget(appContext = null, sensitive = true, micAllowed = true, incognito = false))

        session.retry()
        runCurrent()

        assertTrue(session.state.value.phase is BubblePhase.Failed)
        assertTrue(retried.isEmpty())
    }

    @Test
    fun `cancel leaves the field untouched`() = runTest {
        val session = session()
        session.start(VoiceInputTarget(appContext = null, sensitive = true, micAllowed = true, incognito = false))

        session.cancel()

        assertEquals(BubblePhase.Idle, session.state.value.phase)
        assertTrue(events.isEmpty())
    }

    @Test
    fun `prepare waits for a tap instead of recording`() = runTest {
        val session = session()

        val mayRecord = session.prepare(VoiceInputTarget(appContext = null, sensitive = false, micAllowed = true, incognito = false))

        assertTrue(mayRecord)
        assertEquals(BubblePhase.Idle, session.state.value.phase)
    }

    @Test
    fun `picking a profile shows it at once`() = runTest {
        val session = session()
        session.prepare(VoiceInputTarget(appContext = null, sensitive = false, micAllowed = true, incognito = false))

        session.selectProfile(2)
        runCurrent()

        assertEquals("Email", session.state.value.profileName)
    }
}
