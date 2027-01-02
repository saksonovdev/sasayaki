package com.sasayaki.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sasayaki.data.db.SasayakiDatabase
import com.sasayaki.data.db.entity.ProfileEntity
import com.sasayaki.data.db.entity.ProviderEntity
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.domain.provider.Provider
import com.sasayaki.domain.provider.Purpose
import com.sasayaki.domain.provider.Resolution
import com.sasayaki.domain.provider.resolveEndpoint
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class LocalWhisperSetupTest {
    private lateinit var db: SasayakiDatabase
    private val keys = mutableSetOf<Long>()
    private val remote = ProviderEntity(1, LocalWhisper.NAME, "https://example.test", "old-speech", "old-chat")
    private val local = ProviderEntity(2, "Phone", LocalWhisper.URL, LocalWhisper.MODEL)
    private val active = ProfileEntity(
        id = 1,
        name = "Notes",
        isActive = true,
        speechProviderId = remote.id,
        asrModel = "speech-override",
        language = "en",
        llmEnabled = true,
        cleanupProviderId = remote.id,
        llmModel = "cleanup-override",
        profilePrompt = "Test",
        selectedRuleIds = "5,7"
    )
    private val other = active.copy(id = 2, name = "Mail", isActive = false)

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SasayakiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            db.providerDao().insert(remote)
            keys.add(remote.id)
            db.profileDao().insert(active)
            db.profileDao().insert(other)
        }
    }

    @After
    fun tearDown() = db.close()

    private suspend fun setup(confirmed: LocalWhisperPlan? = null) = db.configureLocalWhisper(confirmed, keys::contains)

    @Test
    fun `preview writes nothing and confirmation changes only speech language and cleanup switch of the active profile`() = runBlocking {
        val plan = checkNotNull(setup())
        assertEquals(active.name, plan.profileName)
        assertNotEquals(remote.name, plan.providerName)
        assertNull(plan.existingProviderId)
        assertFalse(plan.conflict)
        assertEquals(listOf(remote), db.providerDao().getAll())
        assertEquals(active, db.profileDao().getActiveProfile())

        assertNull(setup(plan))
        val providers = db.providerDao().getAll()
        assertEquals(2, providers.size)
        assertEquals(remote, providers.first())
        val saved = providers.last()
        val profile = checkNotNull(db.profileDao().getActiveProfile())
        assertEquals(
            active.copy(speechProviderId = saved.id, asrModel = "", language = "ru", llmEnabled = false, updatedAt = profile.updatedAt),
            profile
        )
        assertEquals(other, db.profileDao().getProfile(other.id))
        val speech = resolveEndpoint(
            providers.map { Provider(it.id, it.name, it.baseUrl, speechModel = it.speechModel) },
            Purpose.SPEECH,
            profile.speechProviderId,
            profile.asrModel
        ) as Resolution.Ready
        assertEquals("http://127.0.0.1:18765", speech.endpoint.baseUrl)
        assertEquals("whisper-1", speech.endpoint.model)
    }

    @Test
    fun `compatible provider under another name and v1 path is reused without changing it`() = runBlocking {
        val existing = local.copy(baseUrl = "${LocalWhisper.URL}/v1/", cleanupModel = "chat")
        db.providerDao().insert(existing)
        repeat(2) {
            val plan = checkNotNull(setup())
            assertEquals(existing.name, plan.providerName)
            assertEquals(existing.id, plan.existingProviderId)
            assertNull(setup(plan))
        }
        assertEquals(listOf(remote, existing), db.providerDao().getAll())
        assertEquals(existing.id, db.profileDao().getActiveProfile()?.speechProviderId)
        assertFalse(checkNotNull(db.profileDao().getActiveProfile()).llmEnabled)
    }

    @Test
    fun `match the address the client actually uses and ignore unrelated invalid legacy addresses`() = runBlocking {
        val existing = local.copy(baseUrl = "HTTP://127.0.0.1:18765/v1/")
        db.providerDao().insert(local.copy(id = 3, baseUrl = "invalid"))
        db.providerDao().insert(existing)
        val plan = checkNotNull(setup())
        assertEquals(existing.id, plan.existingProviderId)
        assertNull(setup(plan))
        assertEquals(3, db.providerDao().count())
        assertEquals(existing, db.providerDao().getById(existing.id))
    }

    @Test
    fun `detaching the previous provider without changing the profile timestamp invalidates the review`() = runBlocking {
        db.providerDao().insert(local)
        val original = checkNotNull(setup())
        db.providerDao().delete(remote.id)
        val detached = checkNotNull(db.profileDao().getActiveProfile())
        assertEquals(active.updatedAt, detached.updatedAt)
        assertNull(detached.speechProviderId)
        val updated = checkNotNull(setup(original))
        assertEquals(original.existingProviderId, updated.existingProviderId)
        assertEquals(detached, db.profileDao().getActiveProfile())
        assertNull(setup(updated))
        assertEquals(local.id, db.profileDao().getActiveProfile()?.speechProviderId)
        assertNull(db.profileDao().getActiveProfile()?.cleanupProviderId)
    }

    @Test
    fun `an edited provider still needs a new review if its new address is equivalent`() = runBlocking {
        db.providerDao().insert(local)
        val original = checkNotNull(setup())
        val edited = local.copy(baseUrl = "${LocalWhisper.URL}/v1")
        db.providerDao().update(edited)
        val updated = checkNotNull(setup(original))
        assertEquals(original.existingProviderId, updated.existingProviderId)
        assertEquals(active, db.profileDao().getActiveProfile())
        assertNull(setup(updated))
        assertEquals(edited, db.providerDao().getById(edited.id))
    }

    @Test
    fun `prefer the selected compatible provider and review its replacement even when names match`() = runBlocking {
        val selected = local.copy(id = 3)
        db.providerDao().insert(local)
        db.providerDao().insert(selected)
        db.profileDao().update(active.copy(speechProviderId = selected.id))
        val original = checkNotNull(setup())
        assertEquals(selected.id, original.existingProviderId)

        db.providerDao().delete(selected.id)
        val changed = checkNotNull(setup(original))
        assertEquals(local.id, changed.existingProviderId)
        assertEquals(original.providerName, changed.providerName)
        assertNull(db.profileDao().getActiveProfile()?.speechProviderId)
        assertNull(setup(changed))
        assertEquals(local.id, db.profileDao().getActiveProfile()?.speechProviderId)
        assertEquals(2, db.providerDao().count())
    }

    @Test
    fun `a key added after review or a different model requires consent to create a separate entry`() = runBlocking {
        db.providerDao().insert(local)
        val different = local.copy(id = 3, name = "Other model", speechModel = "special")
        db.providerDao().insert(different)
        val reuse = checkNotNull(setup())
        keys.add(local.id)
        val separate = checkNotNull(setup(reuse))
        assertTrue(separate.conflict)
        assertNull(separate.existingProviderId)
        assertEquals(active, db.profileDao().getActiveProfile())
        assertEquals(3, db.providerDao().count())
        assertNull(setup(separate))
        val id = checkNotNull(db.profileDao().getActiveProfile()?.speechProviderId)
        assertFalse(id in keys)
        assertEquals(local, db.providerDao().getById(local.id))
        assertEquals(different, db.providerDao().getById(different.id))
        assertEquals(id, checkNotNull(setup()).existingProviderId)
        assertEquals(4, db.providerDao().count())
    }

    @Test
    fun `active profile switched between review and save must be confirmed again even with the same name`() = runBlocking {
        val first = checkNotNull(setup())
        db.profileDao().update(other.copy(name = active.name))
        db.profileDao().activate(other.id)
        val second = checkNotNull(setup(first))
        assertEquals(other.id, second.profileId)
        assertEquals(listOf(remote), db.providerDao().getAll())
        assertEquals("en", db.profileDao().getActiveProfile()?.language)
        assertNull(setup(second))
        assertEquals("ru", db.profileDao().getProfile(other.id)?.language)
        assertEquals(active.copy(isActive = false), db.profileDao().getProfile(active.id))
    }

    @Test
    fun `a profile edit needs a new review and reapplying the same settings performs no writes`() = runBlocking {
        val first = checkNotNull(setup())
        val edited = active.copy(language = "de", updatedAt = active.updatedAt + 1)
        db.profileDao().update(edited)
        val revised = checkNotNull(setup(first))
        assertEquals(edited, db.profileDao().getActiveProfile())
        assertEquals(1, db.providerDao().count())
        assertNull(setup(revised))
        val configured = db.profileDao().getActiveProfile()
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_update BEFORE UPDATE ON profiles BEGIN SELECT RAISE(ABORT, 'unexpected write'); END"
        )
        assertNull(setup(checkNotNull(setup())))
        assertEquals(configured, db.profileDao().getActiveProfile())
        assertEquals(2, db.providerDao().count())
    }

    @Test
    fun `concurrent confirmations create one provider and return an updated review for the second call`() = runBlocking {
        val plan = checkNotNull(setup())
        val results = List(2) { async { setup(plan) } }.awaitAll()
        assertEquals(1, results.count { it == null })
        assertEquals(db.profileDao().getActiveProfile()?.speechProviderId, results.filterNotNull().single().existingProviderId)
        assertEquals(2, db.providerDao().count())
    }

    @Test
    fun `manual setup after going back from the preset selects the new port only in onboarding`() = runBlocking {
        assertNull(setup(checkNotNull(setup())))
        val configured = checkNotNull(db.profileDao().getActiveProfile())
        val original = db.providerDao().getById(checkNotNull(configured.speechProviderId))
        val manual = local.copy(id = 0, baseUrl = "http://127.0.0.1:18800")
        val id = db.saveManualProvider(manual, forOnboarding = false)
        assertEquals(configured, db.profileDao().getActiveProfile())

        assertEquals(id, db.saveManualProvider(manual.copy(id = id), forOnboarding = true))
        val edited = checkNotNull(db.profileDao().getActiveProfile())
        assertEquals(configured.copy(speechProviderId = id, updatedAt = edited.updatedAt), edited)
        assertEquals(manual.baseUrl, db.providerDao().getById(id)?.baseUrl)
        assertEquals(original, db.providerDao().getById(checkNotNull(configured.speechProviderId)))
        assertEquals(other, db.profileDao().getProfile(other.id))

        db.saveManualProvider(manual.copy(id = id, cleanupModel = "chat"), forOnboarding = true)
        val cleanup = checkNotNull(db.profileDao().getActiveProfile())
        assertTrue(cleanup.llmEnabled)
        assertEquals(id, cleanup.cleanupProviderId)
        assertEquals("", cleanup.llmModel)
        assertNull(setup(checkNotNull(setup())))
        assertFalse(checkNotNull(db.profileDao().getActiveProfile()).llmEnabled)
        assertEquals(configured.speechProviderId, db.profileDao().getActiveProfile()?.speechProviderId)
        assertEquals(3, db.providerDao().count())
    }

    @Test
    fun `a stale manual save cannot resurrect a deleted provider or change a configured profile`() = runBlocking {
        assertNull(setup(checkNotNull(setup())))
        val configured = db.profileDao().getActiveProfile()
        val id = db.saveManualProvider(local.copy(id = 0), forOnboarding = false)
        db.providerDao().delete(id)
        assertEquals(0L, db.saveManualProvider(local.copy(id = id), forOnboarding = true))
        assertNull(db.providerDao().getById(id))
        assertEquals(configured, db.profileDao().getActiveProfile())
    }

    @Test
    fun `a failed profile update rolls the new provider back`() = runBlocking {
        val plan = checkNotNull(setup())
        db.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER reject_update BEFORE UPDATE ON profiles BEGIN SELECT RAISE(ABORT, 'test'); END"
        )
        assertTrue(runCatching { setup(plan) }.isFailure)
        assertEquals(listOf(remote), db.providerDao().getAll())
        assertEquals(active, db.profileDao().getActiveProfile())
    }
}
