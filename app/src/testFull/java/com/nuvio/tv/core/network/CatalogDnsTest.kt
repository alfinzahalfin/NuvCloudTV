package com.nuvio.tv.core.network

import org.junit.Assert.*
import org.junit.Test
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.ResponseBody.Companion.toResponseBody

class CatalogDnsTest {
    @Test fun privateAddressesStayOnSystem() {
        for (host in listOf("router", "box.LAN.", "a.local", "::1", "192.168.0.1", "server.internal"))
            assertTrue(host, CatalogDns.local(host))
        assertFalse(CatalogDns.local("example.org"))
        assertEquals("host:example.org", CatalogDns.hostKey("ExAmPle.ORG"))
        assertEquals("Google", CatalogDns.alternate("Cloudflare"))
        assertEquals("Cloudflare", CatalogDns.alternate("Google"))
    }

    @Test fun dohHandlesHttpFailureWithoutExternalNetwork() {
        val client = okhttp3.OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder().request(chain.request()).protocol(okhttp3.Protocol.HTTP_1_1)
                .code(503).message("Unavailable").body("".toResponseBody()).build()
        }.build()
        val resolver = okhttp3.dnsoverhttps.DnsOverHttps.Builder().client(client)
            .url("https://dns.example.org/query".toHttpUrl()).post(true).build()
        val error = runCatching { resolver.lookup("example.org") }.exceptionOrNull()
        assertTrue(error is java.net.UnknownHostException)
    }

    @Test fun httpsOnlyWithoutCredentials() {
        assertFalse(CatalogDns.validAddress("http://example.org/dns"))
        assertFalse(CatalogDns.validAddress("https://user@example.org/dns"))
        assertTrue(CatalogDns.validAddress("https://example.org/dns-query"))
    }
}
