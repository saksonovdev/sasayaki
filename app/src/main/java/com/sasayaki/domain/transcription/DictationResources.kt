package com.sasayaki.domain.transcription

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build

// An IME may run with the system language even when Android has a language set for our app.
// Keep the panel and saved errors in the same language without changing the process locale.
internal fun Context.dictationResources(): Resources {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return resources
    val locales = getSystemService(LocaleManager::class.java)?.applicationLocales ?: return resources
    if (locales.isEmpty || locales[0] == resources.configuration.locales[0]) return resources
    return createConfigurationContext(Configuration().apply { setLocales(locales) }).resources
}
