package com.mo.moplayer

import com.mo.moplayer.util.runtimeMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Provider runtimes arrive as seconds or as loosely formatted strings. */
class RuntimeMinutesTest {

    @Test
    fun secondsWin() {
        assertEquals(102, runtimeMinutes(6120, "00:10:00"))
    }

    @Test
    fun parsesClockStrings() {
        assertEquals(102, runtimeMinutes(null, "01:42:00"))
        assertEquals(45, runtimeMinutes(null, "45:00"))
        assertEquals(125, runtimeMinutes(null, "2:05:30"))
    }

    @Test
    fun parsesWordyStrings() {
        assertEquals(102, runtimeMinutes(null, "102 min"))
        assertEquals(102, runtimeMinutes(null, "1h 42m"))
        assertEquals(90, runtimeMinutes(null, "90"))
    }

    @Test
    fun unknownOrEmptyGivesNull() {
        assertNull(runtimeMinutes(null, null))
        assertNull(runtimeMinutes(0, ""))
        assertNull(runtimeMinutes(null, "N/A"))
        assertNull(runtimeMinutes(null, "00:00:00"))
    }
}
