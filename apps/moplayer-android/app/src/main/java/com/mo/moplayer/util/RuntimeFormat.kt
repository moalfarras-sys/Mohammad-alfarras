package com.mo.moplayer.util

import android.content.Context
import com.mo.moplayer.R

private val CLOCK = Regex("""^\s*(\d{1,3}):(\d{1,2})(?::(\d{1,2}))?\s*$""")
private val HOURS_MINUTES = Regex("""(?i)^\s*(\d+)\s*h(?:ours?|rs?)?\s*(\d+)?\s*m?(?:in(?:utes?)?)?\s*$""")
private val MINUTES = Regex("""(?i)^\s*(\d+)\s*(?:m|min|mins|minutes)?\s*$""")

/** Runtime in minutes from provider data (seconds first, then strings like 01:42:00, 1h 42m, 102 min). */
fun runtimeMinutes(durationSeconds: Int?, raw: String?): Int? {
    durationSeconds?.takeIf { it > 0 }?.let { return (it + 30) / 60 }
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return null
    CLOCK.matchEntire(text)?.let { m ->
        val a = m.groupValues[1].toInt()
        val b = m.groupValues[2].toInt()
        val hasSeconds = m.groupValues[3].isNotEmpty()
        val minutes = if (hasSeconds) a * 60 + b else a // HH:MM:SS, or MM:SS
        return minutes.takeIf { it > 0 }
    }
    HOURS_MINUTES.matchEntire(text)?.let { m ->
        return (m.groupValues[1].toInt() * 60 + (m.groupValues[2].toIntOrNull() ?: 0)).takeIf { it > 0 }
    }
    MINUTES.matchEntire(text)?.let { m -> return m.groupValues[1].toInt().takeIf { it > 0 } }
    return null
}

/** "1h 42m" / "45 min", localized, Latin digits. */
fun formatRuntime(context: Context, minutes: Int): String =
    if (minutes >= 60) {
        context.getString(R.string.runtime_hours_minutes, minutes / 60, minutes % 60)
    } else {
        context.getString(R.string.runtime_minutes, minutes)
    }
