package com.mo.moplayer

import com.mo.moplayer.util.DisplayScale
import org.junit.Assert.assertEquals
import org.junit.Test

class ArabicDigitsTest {
    @Test fun arabicInterfaceFormatsLatinDigitsButStaysArabic() {
        val locale = DisplayScale.appLocale(DisplayScale.LANGUAGE_ARABIC)
        assertEquals("ar", locale.language)
        assertEquals("48 قناة", String.format(locale, "%d قناة", 48))
    }
}
