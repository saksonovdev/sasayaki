package com.sasayaki.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeechPanelTest {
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
