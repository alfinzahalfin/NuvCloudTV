package com.nuvio.tv.ui.screens.plugin

import org.junit.Assert.*
import org.junit.Test

class ProviderChecksTest {
    @Test fun classifyFailures() {
        assertEquals("DNS", problem(java.net.UnknownHostException()))
        assertEquals("TLS", problem(javax.net.ssl.SSLException("handshake")))
        assertEquals("HTTP 403", problem(Exception("HTTP 403 Forbidden")))
        assertEquals("API", problem(NoSuchMethodError()))
        assertEquals("Timeout", problem(java.net.SocketTimeoutException()))
    }
}
