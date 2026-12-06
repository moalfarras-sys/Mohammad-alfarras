package com.mo.moplayer

import com.mo.moplayer.data.util.XtreamEpgText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Xtream `get_short_epg` sends title and description base64-encoded; some panels send plain text. */
class XtreamEpgTextTest {

    @Test
    fun decodesBase64TitlesAndDescriptions() {
        assertEquals("Documentary: Oceans", XtreamEpgText.decode("RG9jdW1lbnRhcnk6IE9jZWFucw=="))
        assertEquals("Match Day Live", XtreamEpgText.decode("TWF0Y2ggRGF5IExpdmU="))
    }

    @Test
    fun decodesArabicUtf8() {
        assertEquals("نشرة الأخبار", XtreamEpgText.decode("2YbYtNix2Kkg2KfZhNij2K7YqNin2LE="))
    }

    @Test
    fun keepsPlainTextThatHappensToLookLikeBase64() {
        listOf("News", "Test", "abcd", "Kids", "Sport 24", "Evening News", "BBC1", "AAAA").forEach {
            assertEquals(it, XtreamEpgText.decode(it))
        }
    }

    @Test
    fun keepsPlainArabicAndPunctuatedText() {
        assertEquals("نشرة الأخبار", XtreamEpgText.decode("نشرة الأخبار"))
        assertEquals("Live: Real Madrid vs Barcelona", XtreamEpgText.decode("Live: Real Madrid vs Barcelona"))
    }

    @Test
    fun aResponseIsTreatedAsEncodedOnlyWhenMostTitlesDecode() {
        val encoded = listOf("RG9jdW1lbnRhcnk6IE9jZWFucw==", "TWF0Y2ggRGF5IExpdmU=", null, "2YbYtNix2Kkg2KfZhNij2K7YqNin2LE=")
        val plain = listOf("Documentary: Oceans", "acid", "Match Day Live", "News at Ten")
        assertEquals(true, XtreamEpgText.looksEncoded(encoded))
        assertEquals(false, XtreamEpgText.looksEncoded(plain))
        assertEquals(false, XtreamEpgText.looksEncoded(listOf(null, " ")))
    }

    @Test
    fun blankStaysNull() {
        assertNull(XtreamEpgText.decode(null))
        assertNull(XtreamEpgText.decode("   "))
    }
}
