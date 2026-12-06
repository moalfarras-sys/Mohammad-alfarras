package com.mo.moplayer

import com.mo.moplayer.ui.player.engine.LiveStreamRouting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * LibVLC 3.6+ (upstream builds) aborts the whole app when a live HLS playlist refresh skips
 * media-sequence numbers (adaptive SegmentList::updateWith, assert(duration)). Live streams
 * must therefore reach LibVLC as MPEG-TS whenever the provider offers it.
 */
class LiveStreamRoutingTest {

    private val both = setOf("m3u8", "ts", "rtmp")

    @Test
    fun xtreamLiveHlsBecomesTransportStreamForLibVlc() {
        assertEquals(
            "http://iptv.example:8080/live/user/pass/1234.ts",
            LiveStreamRouting.forLibVlc("http://iptv.example:8080/live/user/pass/1234.m3u8", both)
        )
    }

    @Test
    fun keepsQueryStringAndIgnoresExtensionCase() {
        assertEquals(
            "https://iptv.example/live/u/p/77.ts?token=a1",
            LiveStreamRouting.forLibVlc("https://iptv.example/live/u/p/77.M3U8?token=a1", both)
        )
    }

    @Test
    fun unknownProviderFormatsStillPreferTransportStream() {
        // Xtream panels always serve live TS natively; HLS output is the optional one.
        assertEquals(
            "http://h/live/u/p/9.ts",
            LiveStreamRouting.forLibVlc("http://h/live/u/p/9.m3u8", null)
        )
        assertEquals("http://h/live/u/p/9.ts", LiveStreamRouting.forLibVlc("http://h/live/u/p/9.m3u8", emptySet()))
    }

    @Test
    fun hlsOnlyLineStaysHlsAndIsFlaggedForMedia3() {
        val url = "http://h/live/u/p/9.m3u8"
        assertEquals(url, LiveStreamRouting.forLibVlc(url, setOf("m3u8")))
        assertTrue(LiveStreamRouting.needsMedia3(url, setOf("m3u8")))
        assertFalse(LiveStreamRouting.needsMedia3(url, both))
    }

    @Test
    fun nonXtreamHlsIsNeverRewrittenButIsFlaggedForMedia3() {
        val cdn = "https://cdn.example.com/live/news/index.m3u8"
        assertEquals(cdn, LiveStreamRouting.forLibVlc(cdn, both))
        assertTrue(LiveStreamRouting.needsMedia3(cdn, both))
    }

    @Test
    fun transportStreamsAndFilesPassThrough() {
        listOf(
            "http://h/live/u/p/9.ts",
            "http://h/u/p/9",
            "http://h/movie/u/p/5.mp4",
            "rtmp://h/live/u/p/9"
        ).forEach {
            assertEquals(it, LiveStreamRouting.forLibVlc(it, both))
            assertFalse(it, LiveStreamRouting.needsMedia3(it, both))
        }
    }

    @Test
    fun readsAllowedFormatsFromStoredServerInfo() {
        val json = """{"allowed_output_formats":["m3u8","ts"],"timezone":"Europe/Berlin"}"""
        assertEquals(setOf("m3u8", "ts"), LiveStreamRouting.allowedFormats(json))
        assertEquals(setOf("ts"), LiveStreamRouting.allowedFormats("""{"allowed_output_formats":["mpegts"]}"""))
        assertNull(LiveStreamRouting.allowedFormats(null))
        assertNull(LiveStreamRouting.allowedFormats("not json"))
        assertNull(LiveStreamRouting.allowedFormats("""{"timezone":"UTC"}"""))
    }
}
