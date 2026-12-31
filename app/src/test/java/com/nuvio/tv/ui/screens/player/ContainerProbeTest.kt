package com.nuvio.tv.ui.screens.player

import org.junit.Assert.*
import org.junit.Test

class ContainerProbeTest {
    @Test fun recognizesHeadersAndRejectsShortBuffers() {
        assertEquals("text/html", detectContainer("  <!DOCTYPE HTML>".toByteArray()))
        assertEquals("video/mp4", detectContainer("....ftypisom".toByteArray()))
        assertEquals("video/x-matroska", detectContainer(byteArrayOf(26, 69, -33, -93)))
        assertEquals("video/mp2t", detectContainer(ByteArray(377) { if (it % 188 == 0) 71 else 0 }))
        assertNull(detectContainer(byteArrayOf(71)))
        assertNull(detectContainer(byteArrayOf()))
    }
}
