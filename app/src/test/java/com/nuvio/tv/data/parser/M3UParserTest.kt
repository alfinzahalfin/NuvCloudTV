package com.nuvio.tv.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3UParserTest {

    @Test
    fun parsesStandardIptvOrgEntry() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="ANTV.id@SD" tvg-logo="https://img.example/logo.png" group-title="General",ANTV (720p)
            https://stream.example/antv.m3u8
        """.trimIndent()

        val channels = M3UParser.parse(playlist, "pl1")

        assertEquals(1, channels.size)
        val channel = channels.first()
        assertEquals("ANTV.id@SD", channel.id)
        assertEquals("ANTV (720p)", channel.name)
        assertEquals("https://img.example/logo.png", channel.logo)
        assertEquals("General", channel.group)
        assertEquals("https://stream.example/antv.m3u8", channel.url)
        assertEquals("720P", channel.quality)
        assertEquals("pl1", channel.playlistId)
    }

    @Test
    fun parsesHttpReferrerAndUserAgentFromExtInf() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="X.id" http-referrer="https://site.example/" http-user-agent="Mozilla/5.0",Channel X (1080p)
            https://stream.example/x.m3u8
        """.trimIndent()

        val channel = M3UParser.parse(playlist).first()

        assertEquals("https://site.example/", channel.headers["Referer"])
        assertEquals("Mozilla/5.0", channel.headers["User-Agent"])
        assertEquals("1080P", channel.quality)
    }

    @Test
    fun parsesExtVlcOptHeaders() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="Y.id" group-title="News",Channel Y
            #EXTVLCOPT:http-referrer=https://news.example/
            #EXTVLCOPT:http-user-agent=CustomAgent/1.0
            https://stream.example/y.m3u8
        """.trimIndent()

        val channel = M3UParser.parse(playlist, "pl2").first()

        assertEquals("https://news.example/", channel.headers["Referer"])
        assertEquals("CustomAgent/1.0", channel.headers["User-Agent"])
        assertEquals("News", channel.group)
        assertEquals("pl2", channel.playlistId)
    }

    @Test
    fun handlesCrlfLineEndings() {
        val playlist = "#EXTM3U\r\n#EXTINF:-1 tvg-id=\"Z.id\" group-title=\"Kids\",Channel Z (4K)\r\nhttps://stream.example/z.m3u8\r\n"

        val channel = M3UParser.parse(playlist).first()

        assertEquals("Z.id", channel.id)
        assertEquals("Channel Z (4K)", channel.name)
        assertEquals("Kids", channel.group)
        assertEquals("4K", channel.quality)
    }

    @Test
    fun usesFallbackIdWhenTvgIdMissing() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 group-title="Music",Radio Hits
            https://stream.example/radio.m3u8
        """.trimIndent()

        val channel = M3UParser.parse(playlist).first()

        // Falls back to name + url so it is still unique within the list.
        assertTrue(channel.id.isNotEmpty())
        assertEquals("Radio Hits", channel.name)
    }

    @Test
    fun skipsEntryWithoutUrl() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="Broken.id",Broken Entry
            #EXTINF:-1 tvg-id="Good.id",Good Entry
            https://stream.example/good.m3u8
        """.trimIndent()

        val channels = M3UParser.parse(playlist)

        assertEquals(1, channels.size)
        assertEquals("Good.id", channels.first().id)
    }

    @Test
    fun blankInputReturnsEmptyList() {
        assertTrue(M3UParser.parse("").isEmpty())
        assertTrue(M3UParser.parse("   \n  ").isEmpty())
    }

    @Test
    fun missingGroupFallsBackToOther() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="N.id",Channel N
            https://stream.example/n.m3u8
        """.trimIndent()

        val channel = M3UParser.parse(playlist).first()
        assertEquals("Other", channel.group)
    }

    @Test
    fun parsesMultipleChannels() {
        val playlist = """
            #EXTM3U
            #EXTINF:-1 tvg-id="A.id" group-title="General",Channel A
            https://stream.example/a.m3u8
            #EXTINF:-1 tvg-id="B.id" group-title="News",Channel B
            https://stream.example/b.m3u8
        """.trimIndent()

        val channels = M3UParser.parse(playlist)

        assertEquals(2, channels.size)
        assertEquals("A.id", channels[0].id)
        assertEquals("B.id", channels[1].id)
        assertEquals("General", channels[0].group)
        assertEquals("News", channels[1].group)
    }
}
