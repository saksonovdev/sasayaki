package com.sasayaki.data.repository

import androidx.room.withTransaction
import com.sasayaki.data.db.SasayakiDatabase
import com.sasayaki.data.db.entity.ProviderEntity
import com.sasayaki.domain.provider.LocalWhisper
import com.sasayaki.domain.provider.sameServer

/** Everything the user approves, including identities when two names happen to match. Never contains a key. */
data class LocalWhisperPlan(
    val profileId: Long,
    val profileName: String,
    val profileUpdatedAt: Long,
    val providerName: String,
    val existingProviderId: Long?,
    val conflict: Boolean
)

/**
 * Return the proposal until the exact current one has been confirmed. A null result means it was applied.
 * Reading the active profile again in the write transaction also covers switches from the keyboard.
 */
internal suspend fun SasayakiDatabase.configureLocalWhisper(confirmed: LocalWhisperPlan?, hasKey: (Long) -> Boolean): LocalWhisperPlan? =
    withTransaction {
        val profile = checkNotNull(profileDao().getActiveProfile())
        val providers = providerDao().getAll()
        val local = providers.filter { sameServer(it.baseUrl, LocalWhisper.URL) }
        val compatible = local.filter { it.speechModel == LocalWhisper.MODEL && !hasKey(it.id) }
        val existing = compatible.firstOrNull { it.id == profile.speechProviderId } ?: compatible.firstOrNull()
        val plan = LocalWhisperPlan(
            profileId = profile.id,
            profileName = profile.name,
            profileUpdatedAt = profile.updatedAt,
            providerName = existing?.name ?: availableName(providers),
            existingProviderId = existing?.id,
            conflict = existing == null && local.isNotEmpty()
        )
        if (confirmed != plan) return@withTransaction plan

        // AUTOINCREMENT gives a new provider a fresh key slot. Never update a saved provider or write any key.
        val id = existing?.id ?: providerDao().insert(
            ProviderEntity(name = plan.providerName, baseUrl = LocalWhisper.URL, speechModel = LocalWhisper.MODEL)
        )
        val configured = profile.copy(
            speechProviderId = id,
            asrModel = "",
            language = LocalWhisper.LANGUAGE,
            llmEnabled = false
        )
        if (configured != profile) profileDao().update(configured.copy(updatedAt = System.currentTimeMillis()))
        null
    }

private fun availableName(providers: List<ProviderEntity>): String {
    val names = providers.map { it.name }.toSet()
    var name = LocalWhisper.NAME
    var suffix = 2
    while (name in names) name = "${LocalWhisper.NAME} ${suffix++}"
    return name
}
