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

    @Test fun arabicSystemLocaleKeepsRegionButUsesLatinDigits() {
        val locale = DisplayScale.withLatinDigits(java.util.Locale.forLanguageTag("ar-SA"))
        assertEquals("SA", locale.country)
        assertEquals("177 يوم", String.format(locale, "%d يوم", 177))
    }
}
