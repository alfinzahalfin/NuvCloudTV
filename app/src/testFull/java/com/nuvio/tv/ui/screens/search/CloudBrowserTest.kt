package com.nuvio.tv.ui.screens.search

import com.lagradost.cloudstream3.*
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class CloudBrowserTest {
    @Test fun playbackWaitsForFinalResultsAndRespectsManualSelection() {
        for (mode in listOf("smart", "manual", "auto")) {
            assertFalse(shouldAutoPlay(mode, 1, true))
            assertFalse(shouldAutoPlay(mode, 0, false))
        }
        assertTrue(shouldAutoPlay("smart", 1, false))
        assertFalse(shouldAutoPlay("smart", 2, false))
        assertFalse(shouldAutoPlay("manual", 1, false))
        assertTrue(shouldAutoPlay("auto", 3, false))
    }

    @Test fun usesSelectedProviderAndPageWithoutTmdb() = runBlocking {
        val first = mockk<MainAPI>()
        val second = mockk<MainAPI>()
        val result = mockk<SearchResponse>()
        val response = mockk<SearchResponseList>()
        every { response.items } returns listOf(result)
        every { response.hasNext } returns true
        coEvery { first.search("Demo", 1) } returns response
        coEvery { second.search("Demo", 2) } returns null
        assertEquals(CloudPage(listOf(result), true), browseCloud(first, " Demo ", 0, 1))
        assertEquals(CloudPage(emptyList(), false), browseCloud(second, "Demo", 0, 2))
        coVerify(exactly = 0) { first.search("Demo", 2) }
    }

    @Test fun opensCategoryAndDeduplicatesItems() = runBlocking {
        val provider = mockk<MainAPI>()
        val response = mockk<HomePageResponse>()
        val item = mockk<SearchResponse>()
        every { item.url } returns "https://example.org/demo"
        every { provider.hasMainPage } returns true
        every { provider.mainPage } returns listOf(MainPageData("New", "/new"))
        every { response.items } returns listOf(HomePageList("New", listOf(item, item)))
        every { response.hasNext } returns false
        coEvery { provider.getMainPage(1, any()) } returns response
        assertEquals(listOf(item), browseCloud(provider, "", 0, 1).hits)
        assertTrue(browseCloud(provider, "", 4, 1).hits.isEmpty())
    }
}
