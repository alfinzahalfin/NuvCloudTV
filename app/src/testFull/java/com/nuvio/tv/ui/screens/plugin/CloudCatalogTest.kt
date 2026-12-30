package com.nuvio.tv.ui.screens.plugin

import com.nuvio.tv.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class CloudCatalogTest {
    @Test fun sameExtensionInTwoReposHasIndependentInstallationAndUpdateState() {
        val first = ExternalPluginEntry("Demo", "demo", version = 2, language = "id",
            tvTypes = listOf("AnimeMovie", "TvSeries"), url = "https://example.org/demo.cs3")
        val repo = PluginRepository("a", "A", "https://example.org/repo.json",
            type = RepositoryType.EXTERNAL_DEX, catalog = listOf(first, first))
        val local = ScraperInfo("a:demo", "Demo", "", "1", first.url, emptyList(), true, true,
            null, emptyList(), "a", null, RepositoryType.EXTERNAL_DEX)
        val cards = extensionCards(listOf(repo, repo.copy(id = "b")), listOf(local))
        assertEquals(2, cards.size)
        assertTrue(cards.single { it.key == "a:demo" }.update)
        assertNull(cards.single { it.key == "b:demo" }.installed)
        assertTrue(cards.all { it.matches(1) && it.matches(2) && it.matches(3) && !it.matches(4) })
        assertEquals("id", cards.first().language)
        assertEquals(local, extensionCards(listOf(repo.copy(catalog = emptyList())), listOf(local)).single().installed)
    }
}
