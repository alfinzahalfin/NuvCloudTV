package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.domain.model.LocalScraperResult
import com.nuvio.tv.domain.model.toStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderSourcesTest {
    @Test fun progressMatchesAcrossProvidersButDoesNotMergeRemakes() {
        val key = cloudTitleKey(" My  Film ", "Movie", 2000, "one")
        assertEquals(key, cloudTitleKey("my film", "Movie", 2000, "two"))
        assertTrue(key != cloudTitleKey("my film", "Movie", 2020, "one"))
        assertTrue(key != cloudTitleKey("my film", "TvSeries", 2000, "one"))
        assertTrue(cloudTitleKey("A", "Movie", null, "one") != cloudTitleKey("A", "Movie", null, "two"))
        val mark = CloudMark(10000, 50000, 12345)
        assertEquals(mark, CloudMark.parse(mark.encode()))
        assertEquals(20, mark.percent)
        assertTrue(CloudMark.parse("123,0,999") == null)
    }

    @Test fun subtitleAliasesRespectKnownTracks() {
        assertEquals("id", PlayerSubtitleUtils.normalizeLanguageCode("Sub Indo"))
        assertEquals("id", PlayerSubtitleUtils.detectTrackLanguageVariant("und", "Bahasa Indonesia", null))
        assertEquals("en", PlayerSubtitleUtils.detectTrackLanguageVariant("en", "English", null))
    }

    @Test fun fallbackStopsWhenHttpChoicesRunOut() {
        val urls = listOf("https://example.org/a", "file:///invalid", "https://example.org/b")
        val streams = urls.map { LocalScraperResult(title = "Movie", url = it).toStream("test", "Test") }
        assertEquals(urls.last(), nextCloudSource(streams, setOf(urls.first()))?.url)
        assertTrue(nextCloudSource(streams, setOf(urls.first(), urls.last())) == null)
    }

    @Test fun fastHealthyProvidersRankAboveSlowOrFailedOnes() {
        val fast = com.nuvio.tv.ui.screens.search.providerScore(65, true, 200)
        val slow = com.nuvio.tv.ui.screens.search.providerScore(65, true, 9000)
        val failed = com.nuvio.tv.ui.screens.search.providerScore(65, false, 200)
        assertTrue(fast > slow && slow > failed)
    }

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
