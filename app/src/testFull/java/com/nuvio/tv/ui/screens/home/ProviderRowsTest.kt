package com.nuvio.tv.ui.screens.home

import com.lagradost.cloudstream3.*
import io.mockk.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ProviderRowsTest {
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
}
