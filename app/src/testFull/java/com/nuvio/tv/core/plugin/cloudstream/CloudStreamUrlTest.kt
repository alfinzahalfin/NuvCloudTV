package com.nuvio.tv.core.plugin.cloudstream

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

    @Test fun rejectsInvalidOrDowngradedReferences() {
        listOf("", "  ", "file:///demo.cs3", "http://example.org/demo.cs3").forEach {
            assertNull(resolveExtensionUrl(manifest, it))
        }
    }
}
