package com.nuvio.tv.core.plugin.cloudstream

import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudStreamUrlTest {
    private val manifest = "https://example.org/tv/repo.json?revision=2"

    @Test fun resolvesNestedListsAndExtensions() {
        val list = requireNotNull(resolveExtensionUrl(manifest, "lists/plugins.json"))
        assertEquals("https://example.org/tv/lists/plugins.json", list)
        assertEquals("https://example.org/tv/files/demo.cs3", resolveExtensionUrl(list, "../files/demo.cs3"))
        assertEquals("https://example.org/demo.cs3", resolveExtensionUrl(list, "/demo.cs3"))
        val absolute = "https://cdn.example.org/demo.cs3?v=1"
        assertEquals(absolute, resolveExtensionUrl(list, absolute))
    }

    @Test fun resolvesRedirectedManifestAndList() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", "/tv/repo.json"))
            server.enqueue(MockResponse().setBody("""{"name":"Demo","pluginLists":["lists/plugins.json"]}"""))
            server.enqueue(MockResponse().setBody("""[{"name":"Demo","internalName":"demo","url":"../files/demo.cs3"}]"""))
            val parser = ExternalRepoParser(Moshi.Builder().build())
            val parsed = requireNotNull(parser.tryParse(server.url("/short").toString()))
            assertEquals(server.url("/tv/files/demo.cs3").toString(), parsed.plugins.single().url)
            assertEquals("/short", server.takeRequest().path)
            assertEquals("/tv/repo.json", server.takeRequest().path)
            assertEquals("/tv/lists/plugins.json", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }

    @Test fun rejectsInvalidOrDowngradedReferences() {
        listOf("", "  ", "file:///demo.cs3", "http://example.org/demo.cs3").forEach {
            assertNull(resolveExtensionUrl(manifest, it))
        }
    }
}
