package com.mo.moplayer

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.SystemClock
import android.view.View
import androidx.appcompat.widget.SwitchCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.login.LoginActivity
import com.mo.moplayer.ui.search.SearchActivity
import com.mo.moplayer.ui.settings.SettingsActivity
import com.mo.moplayer.ui.widgets.AnimatedBackground
import com.mo.moplayer.util.BackgroundManager
import com.mo.moplayer.util.ThemeManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ClassicAppearanceTest {
    @Test fun settingsColorWeatherAndReplacementWallpaperReachOtherScreens() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val directory = context.cacheDir.resolve("classic-appearance-qa").apply { mkdirs() }
        val red = photo(directory.resolve("red.png"), Color.RED)
        val green = photo(directory.resolve("green.png"), Color.GREEN)
        val invalid = directory.resolve("invalid.png").apply { writeText("No image") }
        lateinit var theme: ThemeManager
        lateinit var wallpaper: BackgroundManager
        lateinit var weather: WeatherService
        val settings = Intent(context, SettingsActivity::class.java).putExtra("open_panel", "INTERFACE")

        ActivityScenario.launch<SettingsActivity>(settings).use { scenario ->
            scenario.onActivity {
                theme = it.themeManager
                wallpaper = it.backgroundManager
                weather = it.weatherService
            }
            check(!wallpaper.hasCustomImage()) { "Use a clean debug profile for wallpaper QA" }
            val previousTheme = theme.currentThemeId.value
            val previousAccent = theme.currentAccentId.value
            val previousBackground = runBlocking { wallpaper.currentTheme.first() }
            val previousWeather = runBlocking { weather.weatherEnabled.first() }
            try {
                waitFor("appearance controls") {
                    var visible = false
                    scenario.onActivity { visible = it.findViewById<View>(R.id.colorChipGreen).isShown }
                    visible
                }
                scenario.onActivity { assertTrue(it.findViewById<View>(R.id.colorChipGreen).performClick()) }
                waitFor("selected green accent") { theme.currentAccentId.value == ThemeManager.AccentId.GREEN }
                waitFor("weather switch follows the saved accent") {
                    var tinted = false
                    scenario.onActivity {
                        val tint = it.findViewById<SwitchCompat>(R.id.switchWeatherEnabled).thumbTintList
                        val enabled = android.R.attr.state_enabled
                        tinted = tint?.getColorForState(intArrayOf(enabled, android.R.attr.state_checked), 0) ==
                            theme.currentAccentColor.value &&
                            tint.getColorForState(intArrayOf(enabled), 0) != theme.currentAccentColor.value
                    }
                    tinted
                }
                scenario.onActivity { assertTrue(it.findViewById<View>(R.id.optionWeatherEnabled).performClick()) }
                waitFor("saved weather toggle") { runBlocking { weather.weatherEnabled.first() } != previousWeather }

                runBlocking { assertTrue(wallpaper.setCustomImageFromPath(red.path)) }
                ActivityScenario.launch(SearchActivity::class.java).use { search ->
                    waitFor("first image on search") { hasColor(search, Color::red, Color::green) }
                    runBlocking { assertTrue(wallpaper.setCustomImageFromPath(green.path)) }
                    waitFor("replacement image without reopening search") { hasColor(search, Color::green, Color::red) }
                    runBlocking { assertFalse(wallpaper.setCustomImageFromPath(invalid.path)) }
                    assertTrue(hasColor(search, Color::green, Color::red))
                }
                val login = Intent(context, LoginActivity::class.java).putExtra("add_new_server", true)
                ActivityScenario.launch<LoginActivity>(login).use { source ->
                    waitFor("login source selection") {
                        var visible = false
                        source.onActivity { visible = it.findViewById<View>(R.id.btnChooseM3u).isShown }
                        visible
                    }
                    assertEquals(ThemeManager.AccentId.GREEN, theme.currentAccentId.value)
                    source.onActivity { assertTrue(it.findViewById<View>(R.id.btnChooseM3u).performClick()) }
                    source.onActivity { assertTrue(it.findViewById<View>(R.id.etM3uUrlClean).isShown) }
                }
            } finally {
                runBlocking {
                    weather.setWeatherEnabled(previousWeather)
                    wallpaper.clearCustomImage()
                    wallpaper.setTheme(previousBackground)
                    theme.setThemeAndAccent(previousTheme, previousAccent)
                }
                directory.deleteRecursively()
            }
        }
    }

    private fun hasColor(
        scenario: ActivityScenario<SearchActivity>,
        dominant: (Int) -> Int,
        other: (Int) -> Int
    ): Boolean {
        var match = false
        scenario.onActivity {
            val view = it.findViewById<AnimatedBackground>(R.id.animatedBackground)
            if (view.width <= 0 || view.height <= 0) return@onActivity
            val frame = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(frame)
            canvas.scale(32f / view.width, 32f / view.height)
            view.draw(canvas)
            val color = frame.getPixel(16, 16)
            match = dominant(color) > other(color) + 32
            frame.recycle()
        }
        return match
    }

    private fun photo(file: File, color: Int): File = file.also {
        val bitmap = Bitmap.createBitmap(400, 260, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
        bitmap.recycle()
    }

    private fun waitFor(label: String, condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (condition()) return
            SystemClock.sleep(80)
        }
        fail("Timed out waiting for $label")
    }
}
