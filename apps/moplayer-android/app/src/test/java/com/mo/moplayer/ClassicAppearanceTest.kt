package com.mo.moplayer

import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.setup.ThemePack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Each look must differ in palette and in form, and its behaviour flags must agree. */
class ClassicAppearanceTest {

    @Test
    fun everyThemeHasItsOwnPaletteAndShape() {
        val all = ClassicAppearance.entries
        assertEquals(all.size, all.map { it.background }.toSet().size)
        assertEquals(all.size, all.map { it.panelBackground }.toSet().size)
        assertEquals(all.size, all.map { it.glow }.toSet().size)
        // No two themes share both corner radius and edge strength.
        assertEquals(all.size, all.map { it.panelCornerDp to it.panelBorderAlpha }.toSet().size)
    }

    @Test
    fun aLivingSkyIsAlwaysAVisibleSky() {
        ClassicAppearance.entries.filter { it.livingSky }.forEach { assertTrue(it.name, it.showsSky) }
    }

    @Test
    fun themesWithoutSkyHaveNoAtmosphere() {
        ClassicAppearance.entries.filter { !it.showsSky }.forEach { assertEquals(it.name, 0f, it.atmosphere) }
    }

    @Test
    fun noirIsTrueBlack() {
        assertEquals(0xff000000.toInt(), ClassicAppearance.NOIR.background)
        assertFalse(ClassicAppearance.NOIR.showsSky)
    }

    @Test
    fun everyThemeHasAPack() {
        assertEquals(ClassicAppearance.entries.toSet(), ThemePack.entries.map { it.mode }.toSet())
    }

    @Test
    fun unknownStoredValueFallsBackToLiving() {
        assertEquals(ClassicAppearance.LIVING, ClassicAppearance.fromStorage("RETIRED"))
        assertEquals(ClassicAppearance.NEON, ClassicAppearance.fromStorage("NEON"))
    }
}
