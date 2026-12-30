package com.nuvio.tv.core.network

import org.junit.Assert.*
import org.junit.Test

class CatalogDnsTest {
    @Test fun privateAddressesStayOnSystem() {
        for (host in listOf("router", "box.LAN.", "a.local", "::1", "192.168.0.1", "server.internal"))
            assertTrue(host, CatalogDns.local(host))
        assertFalse(CatalogDns.local("example.org"))
        assertEquals("host:example.org", CatalogDns.hostKey("ExAmPle.ORG"))
        assertEquals("Google", CatalogDns.alternate("Cloudflare"))
        assertEquals("Cloudflare", CatalogDns.alternate("Google"))
    }

    @Test fun providerFailuresBecomeDnsErrors() {
        for (cause in listOf(SecurityException(), IllegalStateException(), NoSuchMethodError())) {
            val failure = runCatching { CatalogDns.checkedLookup("example.org") { throw cause } }.exceptionOrNull()
            assertTrue(failure is java.net.UnknownHostException)
            assertSame(cause, failure?.cause)
        }
    }

    @Test fun httpsOnlyWithoutCredentials() {
        assertFalse(CatalogDns.validAddress("http://example.org/dns"))
        assertFalse(CatalogDns.validAddress("https://user@example.org/dns"))
        assertTrue(CatalogDns.validAddress("https://example.org/dns-query"))
    }
}
