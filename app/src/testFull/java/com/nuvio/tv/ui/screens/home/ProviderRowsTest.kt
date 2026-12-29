package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.*
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProviderRowsTest {
    @Test fun dnsKeepsLanNamesLocalAndRejectsUnencryptedEndpoints() {
        val resolver = com.nuvio.tv.core.network.CatalogDns
        assertTrue(resolver.local("tv.local"))
        assertTrue(resolver.local("192.168.1.4"))
        assertTrue(resolver.local("printer"))
        assertFalse(resolver.local("example.org"))
        assertFalse(resolver.validAddress("http://example.org/dns-query"))
        assertFalse(resolver.validAddress("https://user:pwd@example.org/dns-query"))
        assertTrue(resolver.validAddress("https://example.org/dns-query"))
    }

    private fun hit(link: String) = mockk<SearchResponse> { every { url } returns link }

    @Test fun keepsSeparateRailsAndAppendsUniquePosters() = runBlocking {
        val api = mockk<MainAPI>()
        val first = hit("a")
        val series = hit("b")
        val next = hit("c")
        every { api.mainPage } returns listOf(MainPageData("Home", "/"))
        val response = mockk<HomePageResponse>()
        every { response.items } returns listOf(HomePageList("Movies", listOf(first, first)), HomePageList("Shows", listOf(series)))
        every { response.hasNext } returns true
        coEvery { api.getMainPage(1, any()) } returns response
        val initial = ProviderSection().append(loadProviderBatch(api, 0, 1))
        assertEquals(listOf("Movies", "Shows"), initial.rows.map { it.name })
        assertEquals(2, initial.next)
        val batch = ProviderBatch(listOf(ProviderRow("Movies", listOf(first, next))), true)
        val appended = initial.append(batch)
        assertEquals(listOf(first, next), appended.rows.first().hits)
        assertEquals(listOf(series), appended.rows.last().hits)
        assertFalse(appended.append(batch).more)
    }

    @Test fun aTimeoutCanRetryWithoutLosingTheCurrentPage() {
        val prior = ProviderSection(listOf(ProviderRow("Popular", listOf(hit("a")))), 2)
        val failed = prior.copy(loading = true).append(null)
        assertTrue(failed.failed)
        assertEquals(prior.rows, failed.rows)
        assertEquals(2, failed.next)
        assertFalse(failed.append(ProviderBatch(emptyList(), false)).more)
    }

    @Test fun temporaryEmptyCatalogRetriesTheSamePage() = runBlocking {
        val calls = mutableListOf<Int>()
        val valid = ProviderBatch(listOf(ProviderRow("OK", listOf(hit("a")))), false, 1)
        val result = recoverCatalog(1, {}) { page ->
            calls.add(page)
            when (calls.size) {
                1 -> null
                2 -> ProviderBatch(listOf(ProviderRow("Empty", listOf(hit("")))), false, 1)
                else -> valid
            }
        }
        assertEquals(listOf(1, 1, 1), calls)
        assertEquals(valid, result)
    }

    @Test fun skipsAdvertisedEmptyPageAndKeepsActualCursor() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = recoverCatalog(1, {}) { page ->
            calls.add(page)
            if (page == 1) ProviderBatch(emptyList(), true, page)
            else ProviderBatch(listOf(ProviderRow("New", listOf(hit("a")))), true, page)
        }
        assertEquals(listOf(1, 2), calls)
        assertEquals(3, ProviderSection().afterRequest(result).next)
    }

    @Test fun permanentEmptyCatalogStopsAndDoesNotAdvanceWithoutPermission() = runBlocking {
        val calls = mutableListOf<Int>()
        val result = recoverCatalog(1, {}) { page ->
            calls.add(page)
            ProviderBatch(emptyList(), false, page)
        }
        assertEquals(listOf(1, 1, 1), calls)
        assertFalse(ProviderSection().afterRequest(result).more)
        calls.clear()
        recoverCatalog(1, {}) { page -> calls.add(page); ProviderBatch(emptyList(), true, page) }
        assertEquals(listOf(1, 2, 3), calls)
        calls.clear()
        recoverCatalog(2, {}) { page -> calls.add(page); ProviderBatch(emptyList(), false, page) }
        assertEquals(listOf(2), calls)
    }

    @Test fun cachedRowsSurviveFailureButAreIsolatedAndExpire() {
        val cache = RecentCatalogs(1)
        val key = CatalogKey(1, "ext", mockk<MainAPI>(), 0, "Movies")
        val prior = ProviderSection(listOf(ProviderRow("Old", listOf(hit("a")))), 2)
        cache.save(key, prior, 0L)
        assertNull(cache.get(key.copy(profile = 2), 1L))
        assertNull(cache.get(key.copy(category = 1), 1L))
        val stale = requireNotNull(cache.get(key, 2L))
        val failed = stale.afterRequest(ProviderBatch(emptyList(), false))
        assertTrue(failed.stale && failed.failed)
        assertEquals(prior.rows, failed.rows)
        val fresh = failed.afterRequest(ProviderBatch(listOf(ProviderRow("Fresh", listOf(hit("b")))), false, 1))
        assertFalse(fresh.stale)
        assertEquals("Fresh", fresh.rows.single().name)
        assertNull(cache.get(key, 600001L))
    }
}
