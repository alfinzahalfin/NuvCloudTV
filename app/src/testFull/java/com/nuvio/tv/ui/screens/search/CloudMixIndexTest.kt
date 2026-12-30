package com.nuvio.tv.ui.screens.search

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieSearchResponse
import com.lagradost.cloudstream3.TvType
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.*
import org.junit.Test

class CloudMixIndexTest {
    @Test fun exactEpisodeRequiresSeasonNumberAndMatchingTrack() {
        assertNull(episodeKey(null, 1, ""))
        assertNull(episodeKey(1, null, ""))
        assertNull(episodeKey(0, 1, ""))
        assertNotEquals(episodeKey(1, 2, "Dubbed"), episodeKey(1, 2, "Subbed"))
        assertNotEquals(episodeKey(1, 2, ""), episodeKey(2, 2, ""))
    }

    private fun entry(label: String, date: Int?, key: String, provider: MainAPI = mockk()): Match {
        val hit = mockk<MovieSearchResponse>(relaxed = true) {
            every { name } returns label
            every { type } returns TvType.Movie
            every { year } returns date
            every { url } returns "https://example.org/$key"
        }
        return Match(provider, hit, key)
    }

    @Test fun lateResultsAppendWithoutMovingFocusOrChangingPreviousSnapshot() {
        val index = MixIndex()
        val first = entry("One Film", 2022, "a")
        val second = entry("Another", 2023, "b")
        val third = entry("One Film", 1998, "c")
        val alternative = entry("  one   FILM ", 2022, "d")
        index.add(listOf(first, second))
        val before = index.snapshot()
        index.add(listOf(third, alternative, first))
        assertEquals(listOf(listOf(first), listOf(second)), before)
        assertEquals(listOf(listOf(first, alternative), listOf(second), listOf(third)), index.snapshot())
    }

    @Test fun unknownYearStaysLocalAndCannotAutoSwitch() {
        val one = entry("Film", null, "a")
        val two = entry("Film", null, "b")
        assertEquals(2, groupMatches(listOf(listOf(one, two))).size)
        assertNull(nextMixMovie(listOf(one, two), setOf(one)) { 99 })
    }

    @Test fun failedApiCannotRepeatAndSwitchingStopsAfterThreeFailures() {
        val a = entry("Film", 2000, "a")
        val duplicate = entry("Film", 2000, "dup", a.api)
        val b = entry("Film", 2000, "b")
        val c = entry("Film", 2000, "c")
        val d = entry("Film", 2000, "d")
        val remake = entry("Film", 2019, "remake")
        val candidates = listOf(a, duplicate, b, c, d, remake)
        assertEquals(c, nextMixMovie(candidates, setOf(a)) {
            when (it) { duplicate, remake -> 100; c -> 90; else -> 70 }
        })
        assertNull(nextMixMovie(candidates, setOf(a, b, c)) { 100 })
    }
}
