package com.sasayaki.data.repository

import androidx.room.withTransaction
import com.sasayaki.data.api.EndpointPolicy
import com.sasayaki.data.api.InvalidServerAddressException
import com.sasayaki.data.db.SasayakiDatabase
import com.sasayaki.data.db.entity.ProfileEntity
import com.sasayaki.data.db.entity.ProviderEntity
import com.sasayaki.domain.provider.LocalWhisper

/** Compare the rows themselves: detaching a deleted provider doesn't change the profile timestamp. */
data class LocalWhisperPlan(
    private val profile: ProfileEntity,
    private val existing: ProviderEntity?,
    val providerName: String,
    val conflict: Boolean
) {
    val profileId get() = profile.id
    val profileName get() = profile.name
    val existingProviderId get() = existing?.id

    // Keep profile prompts and server details out of diagnostics.
    override fun toString() = "LocalWhisperPlan(profileId=$profileId, existingProviderId=$existingProviderId, conflict=$conflict)"
}

/**
 * Return the proposal until the exact current one has been confirmed. A null result means it was applied.
 * Reading the active profile again in the write transaction also covers switches from the keyboard.
 */
internal suspend fun SasayakiDatabase.configureLocalWhisper(confirmed: LocalWhisperPlan?, hasKey: (Long) -> Boolean): LocalWhisperPlan? =
    withTransaction {
        val profile = checkNotNull(profileDao().getActiveProfile())
        val providers = providerDao().getAll()
        val local = providers.filter { it.usesLocalWhisperServer() }
        val compatible = local.filter { it.speechModel == LocalWhisper.MODEL && !hasKey(it.id) }
        val existing = compatible.firstOrNull { it.id == profile.speechProviderId } ?: compatible.firstOrNull()
        val plan = LocalWhisperPlan(
            profile = profile,
            existing = existing,
            providerName = existing?.name ?: availableName(providers),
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

private fun ProviderEntity.usesLocalWhisperServer(): Boolean = try {
    EndpointPolicy.normalizeBaseUrl(baseUrl) == "${LocalWhisper.URL}/"
} catch (_: InvalidServerAddressException) {
    false
}

private fun availableName(providers: List<ProviderEntity>): String {
    val names = providers.map { it.name }.toSet()
    var name = LocalWhisper.NAME
    var suffix = 2
    while (name in names) name = "${LocalWhisper.NAME} ${suffix++}"
    return name
}
