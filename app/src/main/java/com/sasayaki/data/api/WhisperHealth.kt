package com.sasayaki.data.api

import com.sasayaki.domain.provider.LocalWhisper
import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

enum class Health { CHECKING, ONLINE, LOADING, OFFLINE }

internal fun localHealthUrl(base: String): String? {
    val url = base.trim().toHttpUrlOrNull() ?: return null
    if (!url.isOnDevice || url.port != LocalWhisper.PORT || url.scheme != "http") return null
    if (url.encodedPath.trimEnd('/') !in setOf("", "/v1")) return null
    return url.newBuilder().username("").password("").query(null).fragment(null).encodedPath("/health").build().toString()
}

private val probeClient by lazy {
    OkHttpClient.Builder().proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
        .callTimeout(2, TimeUnit.SECONDS).retryOnConnectionFailure(false).build()
}

internal fun probeHealth(url: String): Health = try {
    // Whisper closes idle connections before the next 15-second check. Each probe needs a fresh socket.
    val request = Request.Builder().url(url).header("Connection", "close").build()
    probeClient.newCall(request).execute().use { response ->
        when {
            response.code == 503 -> Health.LOADING
            response.isSuccessful && JSONObject(response.peekBody(1024).string()).optString("status") == "ok" -> Health.ONLINE
            else -> Health.OFFLINE
        }
    }
} catch (_: IOException) {
    Health.OFFLINE
} catch (_: org.json.JSONException) {
    Health.OFFLINE
}
