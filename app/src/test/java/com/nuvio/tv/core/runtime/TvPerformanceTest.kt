package com.nuvio.tv.core.runtime

import com.nuvio.tv.core.runtime.TvPerformance.Limits
import com.nuvio.tv.core.runtime.TvPerformance.Mode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvPerformanceTest {
    @Test fun `absent and unknown modes preserve legacy limits`() {
        for (value in listOf(null, "unknown", "AUTO")) {
            val mode = Mode.from(value)
            assertEquals(Mode.AUTO, mode)
            assertEquals(Limits(8, 3, true), TvPerformance.resolve(mode, false))
            assertEquals(Limits(3, 1, true), TvPerformance.resolve(mode, true))
        }
    }

    @Test fun `manual modes scale fanout and rotation`() {
        assertEquals(Limits(2, 1, false), TvPerformance.resolve(Mode.ULTRA_LITE, false))
        assertEquals(Limits(5, 2, true), TvPerformance.resolve(Mode.BALANCED, false))
        assertEquals(Limits(8, 3, true), TvPerformance.resolve(Mode.QUALITY, false))
    }

    @Test fun `all persisted modes respect low RAM limits`() {
        for (mode in Mode.entries) {
            assertEquals(mode, Mode.from(mode.name))
            val limits = TvPerformance.resolve(mode, true)
            assertTrue(limits.maxSources in 1..3)
            assertEquals(1, limits.parallelism)
            assertEquals(mode != Mode.ULTRA_LITE, limits.autoRotate)
        }
    }
}
