package com.nuvio.tv.ui.screens.search

import com.nuvio.tv.data.remote.api.TmdbDiscoverResponse
import com.nuvio.tv.data.remote.api.TmdbDiscoverResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudMetadataTest {
    private val movie = TmdbDiscoverResult(42, title = "The  Film", releaseDate = "2024-01-02")
    private val result = TmdbDiscoverResponse(results = listOf(movie), totalPages = 1)

    @Test fun requiresExactTypeYearAndTitle() {
        assertEquals(42, result.exactCloudId(" the film ", 2024, true))
        assertNull(result.exactCloudId("The Film", 2024, false))
        assertNull(result.exactCloudId("The Film", 2023, true))
        assertNull(result.exactCloudId("Film", 2024, true))
        assertNull(result.exactCloudId("The Film", 0, true))
    }

    @Test fun refusesAmbiguityAndIncompleteSearches() {
        val duplicates = result.copy(results = listOf(movie, movie.copy(id = 43)))
        assertNull(duplicates.exactCloudId("The Film", 2024, true))
        assertNull(result.copy(totalPages = 2).exactCloudId("The Film", 2024, true))
    }

    @Test fun matchesOriginalSeriesTitleAndPremiereYear() {
        val show = TmdbDiscoverResult(12, name = "Series", originalName = "Serie", firstAirDate = "2020-12-20")
        assertEquals(12, result.copy(results = listOf(show)).exactCloudId("Serie", 2020, false))
    }
}
