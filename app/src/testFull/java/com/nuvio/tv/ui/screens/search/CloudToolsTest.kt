package com.nuvio.tv.ui.screens.search

import com.lagradost.cloudstream3.MainAPI
import com.lagradost.cloudstream3.MovieSearchResponse
import com.nuvio.tv.ui.screens.player.*
import io.mockk.*
import org.junit.Assert.*
import org.junit.Test

class CloudToolsTest {
    @Test fun groupsAlternativesWithoutMergingRemakes() {
        fun movie(label: String, date: Int) = mockk<MovieSearchResponse>(relaxed = true) {
            every { name } returns label
            every { type } returns com.lagradost.cloudstream3.TvType.Movie
            every { year } returns date
            every { url } returns "https://example.org/$date"
        }
        val a = mockk<MainAPI>()
        val b = mockk<MainAPI>()
        val first = Match(a, movie("Demo", 1999))
        val other = Match(b, movie(" demo ", 1999))
        val remake = Match(a, movie("Demo", 2024))
        val groups = groupMatches(listOf(listOf(first, remake), listOf(other)))
        assertEquals(listOf(first, other), groups.first())
        assertEquals(listOf(remake), groups.last())
    }

    @Test fun rewindIsBounded() {
        assertEquals(0L, resumeWithContext(4000, 10))
        assertEquals(62000L, resumeWithContext(72000, 10))
        assertEquals(72000L, resumeWithContext(72000, 0))
    }

    @Test fun subtitleSupportsCrLfAndRejectsNegativeIntervals() {
        val text = "1\r\n00:00:05,100 --> 00:00:07,500\r\none\r\ntwo\r\n\r\n2\r\n00:00:07,000 --> 00:00:06,000\r\nbad"
        assertEquals(listOf(ExtraCue(5100, 7500, "one\ntwo")), readSrt(text))
    }
}
