package com.sasayaki.data.api

import android.app.Application
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentLinkedQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], application = Application::class)
class WhisperHealthTest {
    @Test
    fun `successive health checks do not reuse an idle Whisper connection`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val clients = ConcurrentLinkedQueue<InetSocketAddress>()
        server.createContext("/health") { exchange ->
            clients.add(exchange.remoteAddress)
            val body = """{"status":"ok"}""".toByteArray()
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val url = "http://127.0.0.1:${server.address.port}/health"
            repeat(2) { assertEquals(Health.ONLINE, probeHealth(url)) }
            assertEquals(2, clients.distinct().size)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `only an unauthenticated GET is sent even on redirects and unsupported responses`() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val url = "http://127.0.0.1:${server.address.port}/health"
        val requests = ConcurrentLinkedQueue<String>()
        val replies = listOf(503 to "", 302 to "", 404 to "", 200 to "{}", 200 to "html", 200 to """{"status":"ok"}""")
        server.createContext("/") { exchange ->
            val auth = exchange.requestHeaders.getFirst("Authorization")
            val bodySize = exchange.requestBody.use { it.readBytes().size }
            val (code, response) = replies[requests.size]
            requests.add("${exchange.requestMethod} ${exchange.requestURI} $auth $bodySize")
            if (code == 302) exchange.responseHeaders.add("Location", "/v1/models")
            val body = response.toByteArray()
            exchange.sendResponseHeaders(code, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            assertEquals(Health.LOADING, probeHealth(url))
            repeat(4) { assertEquals(Health.OFFLINE, probeHealth(url)) }
            assertEquals(Health.ONLINE, probeHealth(url))
            assertEquals(List(replies.size) { "GET /health null 0" }, requests.toList())
        } finally {
            server.stop(0)
        }
        assertEquals(Health.OFFLINE, probeHealth(url))
    }

    @Test
    fun `health checks use only the local server root and carry no credentials`() {
        assertEquals("http://127.0.0.1:18765/health", localHealthUrl("http://127.0.0.1:18765"))
        assertEquals("http://localhost:18765/health", localHealthUrl("http://user:pass@LOCALHOST:18765/v1/?key=test#extra"))
        assertEquals("http://[::1]:18765/health", localHealthUrl("http://[::1]:18765/v1"))
    }

    @Test
    fun `other endpoints are never probed automatically`() {
        assertNull(localHealthUrl("http://localhost:8000"))
        assertNull(localHealthUrl("https://localhost:18765"))
        assertNull(localHealthUrl("http://127.0.0.1:18765/other"))
        assertNull(localHealthUrl("http://localhost.example.org:18765"))
        assertNull(localHealthUrl("http://192.168.0.1:18765"))
    }
}
