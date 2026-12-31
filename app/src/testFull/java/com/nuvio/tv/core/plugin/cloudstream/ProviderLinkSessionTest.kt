package com.nuvio.tv.core.plugin.cloudstream

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test

class ProviderLinkSessionTest {
    @Test fun detectsMissingApiAcrossBlockBoundary() {
        val loader = requireNotNull(javaClass.classLoader)
        val dex = "x".repeat(32760) + "Lcom/lagradost/cloudstream3/AbsentBetaApi;"
        assertEquals("AbsentBetaApi", missingExtensionClass(dex.byteInputStream(), loader))
        assertNull(missingExtensionClass("Lother/package/Ignore;".byteInputStream(), loader))
    }

    @Test fun normalizesOnlyWebLinksWithoutChangingSignedPaths() {
        assertEquals("https://cdn.example/A?x=%2F", playbackUrl(" HTTPS://cdn.example/A?x=%2F "))
        assertEquals("https://cdn.example/v", playbackUrl("//cdn.example/v"))
        for (raw in listOf("error", "null", "https://", "http:///path", "file:///tmp/a", "javascript:bad"))
            assertNull(playbackUrl(raw))
    }

    @Test fun providerHintAllowsSlowLinksWithinTheCap() = runTest {
        assertEquals(120_000L, providerTimeout(999_000, 60_000))
        assertEquals(60_000L, providerTimeout(-1, 60_000))
        val issue = runLinkSession(providerTimeout(90_000, 60_000)) { delay(70_000) }
        assertNull(issue)
    }

    @Test fun timeoutKeepsEarlierCallbacksAndClassifiesFailures() = runTest {
        val links = mutableListOf<String>()
        val issue = runLinkSession(1000) { links.add("first"); delay(2000); links.add("late") }
        assertEquals(LinkIssue.TIMEOUT, issue)
        assertEquals(listOf("first"), links)
        assertEquals(LinkIssue.INCOMPATIBLE, runLinkSession(1000) { throw NoSuchMethodError() })
        assertEquals(LinkIssue.DNS, runLinkSession(1000) { throw java.net.UnknownHostException() })
    }

    @Test fun leavingDetailsCancelsTheLookup() = runTest {
        var finished = false
        val job = launch { runLinkSession(1000) { delay(800) }; finished = true }
        yield()
        job.cancel()
        job.join()
        assertFalse(finished)
    }
}
