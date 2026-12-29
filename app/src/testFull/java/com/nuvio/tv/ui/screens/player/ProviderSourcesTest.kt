package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.LocalScraperResult
import com.nuvio.tv.domain.model.toStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderSourcesTest {
    @Test fun onlyMatchingPlaybackReceivesEpisodeSourcesOnce() {
        val url = "https://example.org/movie"
        val streams = listOf(url, "$url-alt").map {
            LocalScraperResult(title = "Movie", url = it).toStream("cloudstream/demo", "Demo")
        }
        ProviderSources.set(1, url, streams)
        assertTrue(ProviderSources.take(2, url).isEmpty())
        ProviderSources.set(1, url, streams)
        assertTrue(ProviderSources.take(1, "$url-other").isEmpty())
        ProviderSources.set(1, url, streams)
        assertEquals(streams, ProviderSources.take(1, url))
        assertTrue(ProviderSources.take(1, url).isEmpty())
    }
}
