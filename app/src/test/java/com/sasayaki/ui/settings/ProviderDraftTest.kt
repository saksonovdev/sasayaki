package com.sasayaki.ui.settings

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.api.ApiClientFactory
import com.sasayaki.data.api.Health
import com.sasayaki.data.db.SasayakiDatabase
import com.sasayaki.data.db.entity.ProfileEntity
import com.sasayaki.data.preferences.PreferencesDataStore
import com.sasayaki.data.preferences.SecurePreferencesStore
import com.sasayaki.data.repository.LocalWhisperPlan
import com.sasayaki.data.repository.ProviderRepository
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.domain.provider.Provider
import java.util.concurrent.ConcurrentLinkedQueue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class ProviderDraftTest {
    private lateinit var db: SasayakiDatabase
    private lateinit var repository: ProviderRepository
    private val manualRequests = ConcurrentLinkedQueue<String>()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(context, SasayakiDatabase::class.java).allowMainThreadQueries().build()
        val secure = SecurePreferencesStore(context)
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            manualRequests.add(chain.request().url.toString())
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"data":[{"id":"large-v3-turbo","task":"asr"}]}""".toResponseBody()).build()
        }.build()
        repository = ProviderRepository(
            context,
            db,
            db.providerDao(),
            db.profileDao(),
            secure,
            PreferencesDataStore(context, secure),
            ApiClientFactory(client)
        )
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `preset clears previous key models and result and retries only health`() = runBlocking {
        val probes = mutableListOf<String>()
        val statuses = listOf(Health.LOADING, Health.OFFLINE, Health.ONLINE)
        val draft = ProviderDraft(repository, this) { url ->
            probes.add(url)
            statuses[probes.lastIndex]
        }
        draft.onUrlChange("https://old.example.test")
        draft.onApiKeyChange("test-key")
        draft.onCleanupModel("old-chat")
        draft.test()
        withTimeout(5000) { draft.state.first { !it.testing } }
        assertEquals("large-v3-turbo", draft.speechModel)
        assertEquals(1, draft.state.value.models.size)

        draft.useLocalWhisper()
        assertEquals(Health.CHECKING, draft.state.value.localHealth)
        assertFalse(draft.state.value.canSave)
        statuses.forEachIndexed { index, status ->
            if (index > 0) draft.test()
            yield()
            assertEquals(status, draft.state.value.localHealth)
            assertTrue(draft.state.value.canSave)
        }
        assertEquals(List(3) { "http://127.0.0.1:18765/health" }, probes)
        assertEquals(listOf("https://old.example.test/v1/models"), manualRequests.toList())
        assertEquals(ProviderForm(LocalWhisper.NAME, "http://127.0.0.1:18765", "", "whisper-1", null), draft.form)
        assertTrue(draft.state.value.models.isEmpty())
        assertNull(draft.state.value.result)
        assertEquals(0, db.providerDao().count())
    }

    @Test
    fun `editing a port ignores a late successful check and keeps manual saving available`() = runBlocking {
        val response = CompletableDeferred<Health>()
        val draft = ProviderDraft(repository, this) { withContext(NonCancellable) { response.await() } }
        draft.useLocalWhisper()
        yield()
        draft.editManually()
        draft.onUrlChange("http://127.0.0.1:18800")
        response.complete(Health.ONLINE)
        yield()
        assertNull(draft.state.value.localHealth)
        var saved: Provider? = null
        draft.saveNew(null, {}) {
            saved = it
            1L
        }
        yield()
        assertEquals("http://127.0.0.1:18800", saved?.baseUrl)
        assertEquals("whisper-1", saved?.speechModel)
        assertNull(draft.state.value.confirmation)
        assertTrue(manualRequests.isEmpty())
    }

    @Test
    fun `going back in onboarding cannot overwrite a previously saved key after choosing the preset`() = runBlocking {
        val draft = ProviderDraft(repository, this) { Health.ONLINE }
        val ids = mutableListOf<Long>()
        suspend fun submit() {
            draft.saveNew(null, {}) {
                ids.add(it.id)
                7L
            }
            yield()
        }
        draft.onUrlChange("https://old.example.test")
        draft.onApiKeyChange("test-key")
        submit()
        draft.onNameChange("Renamed")
        submit()
        draft.useLocalWhisper()
        draft.editManually()
        submit()
        assertEquals(listOf(0L, 7L, 0L), ids)
        assertEquals("", draft.apiKey)
    }

    @Test
    fun `cancelling and switching profiles reject stale confirmation without running the manual save`() = runBlocking {
        val first = db.profileDao().insert(ProfileEntity(name = "First", isActive = true))
        val second = db.profileDao().insert(ProfileEntity(name = "Second", llmEnabled = true))
        val draft = ProviderDraft(repository, this) { Health.ONLINE }
        var saves = 0
        suspend fun submit(plan: LocalWhisperPlan? = null) {
            draft.saveNew(plan, { saves++ }) { error("Used manual save") }
            withTimeout(5000) { draft.state.first { !it.saving } }
            assertFalse(draft.state.value.saveFailed)
        }
        draft.useLocalWhisper()
        yield()
        submit()
        val original = checkNotNull(draft.state.value.confirmation)
        assertEquals(first, original.profileId)
        draft.dismissConfirmation()
        submit(original)
        assertNull(draft.state.value.confirmation)
        assertEquals(0, db.providerDao().count())
        submit()
        db.profileDao().activate(second)
        submit(original)
        val revised = checkNotNull(draft.state.value.confirmation)
        assertTrue(draft.state.value.confirmationChanged)
        assertEquals(second, revised.profileId)
        assertEquals(0, saves)
        assertEquals(0, db.providerDao().count())
        submit(revised)
        assertEquals(1, db.providerDao().count())
        assertEquals(1, saves)
        assertNull(db.profileDao().getProfile(first)?.speechProviderId)
        assertFalse(checkNotNull(db.profileDao().getProfile(second)).llmEnabled)
    }

    @Test
    fun `an unavailable server permits setup and a failed transaction requires a fresh confirmation`() = runBlocking {
        val draft = ProviderDraft(repository, this) { Health.OFFLINE }
        val profile = db.profileDao().insert(ProfileEntity(name = "Default", isActive = true))
        var saved = false
        suspend fun submit() {
            draft.saveNew(draft.state.value.confirmation, { saved = true })
            withTimeout(5000) { draft.state.first { !it.saving } }
        }
        draft.useLocalWhisper()
        yield()
        submit()
        assertEquals(profile, draft.state.value.confirmation?.profileId)
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_update BEFORE UPDATE ON profiles BEGIN SELECT RAISE(ABORT, 'test'); END"
        )
        submit()
        assertTrue(draft.state.value.saveFailed)
        assertNull(draft.state.value.confirmation)
        assertEquals(0, db.providerDao().count())
        assertFalse(saved)

        db.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_update")
        submit()
        assertFalse(draft.state.value.saveFailed)
        assertFalse(saved)
        assertEquals(profile, draft.state.value.confirmation?.profileId)
        submit()
        assertTrue(saved)
        assertEquals(1, db.providerDao().count())
        assertTrue(manualRequests.isEmpty())
    }

    @Test
    fun `a saved provider cannot enter quick setup`() = runBlocking {
        val draft = ProviderDraft(repository, this, id = 4) { error("Probed an existing provider") }
        draft.useLocalWhisper()
        assertNull(draft.state.value.localHealth)
        assertEquals("", draft.url)
    }
}
