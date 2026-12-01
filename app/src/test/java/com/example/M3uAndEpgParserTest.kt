package com.example

import com.example.data.local.ChannelEntity
import com.example.data.local.EpgProgramEntity
import com.example.data.parser.CatchUpUrlBuilder
import com.example.data.parser.M3uParser
import com.example.data.parser.XmltvParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uAndEpgParserTest {
    @Test
    fun parsesExtendedM3uWithEpgAndCatchUpTags() {
        val m3u = """
            #EXTM3U url-tvg="https://example.com/epg.xml.gz"
            #EXTINF:-1 tvg-id="sports.hd" tvg-name="Sports 1" tvg-logo="https://example.com/s1.png" tvg-chno="10" group-title="Sports" catchup="default" catchup-days="7" catchup-source="https://cdn.example.com/archive.m3u8?start=${'$'}{start}&end=${'$'}{end}",Sports 1 HD
            #EXTVLCOPT:http-user-agent=CustomTVAgent/1.0
            https://cdn.example.com/live/sports1.m3u8
            #EXTINF:-1 group-title="News",World News 24
            https://cdn.example.com/live/news24.m3u8
        """.trimIndent()

        val parsed = M3uParser.parseText(m3u)
        assertEquals("https://example.com/epg.xml.gz", parsed.epgUrl)
        assertEquals(2, parsed.channels.size)

        val ch1 = parsed.channels[0]
        assertEquals("Sports 1 HD", ch1.name)
        assertEquals("Sports", ch1.groupTitle)
        assertEquals("sports.hd", ch1.tvgId)
        assertEquals(10, ch1.channelNumber)
        assertEquals("default", ch1.catchupType)
        assertEquals(7, ch1.catchupDays)
        assertEquals("CustomTVAgent/1.0", ch1.userAgent)

        val ch2 = parsed.channels[1]
        assertEquals("World News 24", ch2.name)
        assertEquals("News", ch2.groupTitle)
    }

    @Test
    fun buildsCatchUpUrlFromTemplate() {
        val channel = ChannelEntity(
            id = 1L,
            playlistId = 1L,
            name = "Sports 1 HD",
            streamUrl = "https://cdn.example.com/live.m3u8",
            catchupType = "default",
            catchupDays = 7,
            catchupSource = "https://cdn.example.com/archive.m3u8?utc={utc}&duration={duration}"
        )
        val program = EpgProgramEntity(
            channelTvgId = "sports.hd",
            title = "Championship Final",
            startTimeMs = 1_700_000_000_000L,
            endTimeMs = 1_700_003_600_000L
        )
        val url = CatchUpUrlBuilder.buildCatchUpUrl(channel, program)
        assertTrue(url.contains("utc=1700000000"))
        assertTrue(url.contains("duration=3600"))
    }

    @Test
    fun parsesXmltvTimestamp() {
        val ts = XmltvParser.parseXmltvTime("20261201143000 +0000")
        assertTrue(ts > 0L)
    }
}
