package com.mo.moplayer

import android.graphics.Bitmap
import android.os.SystemClock
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.view.FrameMetrics
import android.view.Window
import android.view.KeyEvent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mo.moplayer.ui.appearance.AppearanceActivity
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.settings.SettingsActivity
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.ThemeManager
import com.mo.moplayer.util.TvUiPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ClassicComposeAppearanceTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun remotePreviewsThenPersistsAppearanceAcrossReopen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        lateinit var theme: ThemeManager
        ActivityScenario.launch(SettingsActivity::class.java).use { settings ->
            settings.onActivity { theme = it.themeManager }
        }
        val preferences = TvUiPreferences(context)
        val previousMode = theme.appearance.value
        val previousLanguage = DisplayScale.language(context)
        val previousMotion = runBlocking { preferences.animationsEnabled.first() }
        val previousClock = runBlocking { preferences.clockFormat.first() }
        try {
            for (language in listOf("en", "ar")) {
                DisplayScale.setLanguage(context, language)
                runBlocking { theme.setAppearance(ClassicAppearance.LIVING) }
                ActivityScenario.launch<AppearanceActivity>(AppearanceActivity.intent(context)).use { scenario ->
                    val localized = DisplayScale.localized(context)
                    waitForText(localized.getString(R.string.appearance_title))
                    val logged = InstrumentationRegistry.getArguments().getString("screenshots") == "true"
                    measurePreview(scenario, language, logged) {
                        waitForText(localized.getString(R.string.appearance_living_desc))
                        capture(language, ClassicAppearance.LIVING)
                        ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_UP)
                        waitForText(localized.getString(R.string.appearance_cinema_desc))
                        capture(language, ClassicAppearance.CINEMA)
                        ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                        ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                        waitForText(localized.getString(R.string.appearance_glass_desc))
                        capture(language, ClassicAppearance.GLASS)
                        ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                        waitForText(localized.getString(R.string.appearance_pure_desc))
                        for (mode in listOf(ClassicAppearance.NOIR, ClassicAppearance.SUNSET, ClassicAppearance.NEON)) {
                            ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                            waitForText(localized.getString(mode.description))
                            capture(language, mode)
                        }
                        repeat(3) { ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_UP) }
                        waitForText(localized.getString(R.string.appearance_pure_desc))
                    }
                    assertEquals(ClassicAppearance.LIVING, theme.appearance.value)
                    ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    waitForText(localized.getString(R.string.appearance_pure_desc))
                    capture(language, ClassicAppearance.PURE)
                    compose.onNodeWithText(localized.getString(R.string.appearance_apply)).performClick()
                    val deadline = SystemClock.elapsedRealtime() + 6_000
                    while (theme.appearance.value != ClassicAppearance.PURE && SystemClock.elapsedRealtime() < deadline) {
                        SystemClock.sleep(60)
                    }
                    assertEquals(ClassicAppearance.PURE, theme.appearance.value)
                    assertEquals(ClassicAppearance.PURE, ThemeManager(context).appearance.value)
                }
            }
        } finally {
            DisplayScale.setLanguage(context, previousLanguage)
            runBlocking {
                theme.setAppearance(previousMode)
                preferences.setAnimationsEnabled(previousMotion)
                preferences.setClockFormat(previousClock)
            }
        }
    }

    private fun measurePreview(
        scenario: ActivityScenario<AppearanceActivity>,
        language: String,
        enabled: Boolean,
        browse: () -> Unit
    ) {
        if (!enabled) {
            browse()
            return
        }
        val metricsThread = HandlerThread("classic-compose-frame-metrics").apply { start() }
        val durations = java.util.Collections.synchronizedList(mutableListOf<Long>())
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            val duration = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (duration > 0) durations += duration
        }
        scenario.onActivity { it.window.addOnFrameMetricsAvailableListener(listener, Handler(metricsThread.looper)) }
        try {
            browse()
        } finally {
            scenario.onActivity { it.window.removeOnFrameMetricsAvailableListener(listener) }
            metricsThread.quitSafely()
            metricsThread.join(2_000)
        }
        val samples = synchronized(durations) { durations.sorted() }
        val p95 = samples.getOrNull((samples.size * 0.95).toInt())?.div(1_000_000.0)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        File(context.getExternalFilesDir(null), "classic-compose-metrics-$language.txt").writeText(
            "frames=${samples.size}\np95_ms=$p95\npss_kib=${Debug.getPss()}\n"
        )
    }

    private fun capture(language: String, mode: ClassicAppearance) {
        if (InstrumentationRegistry.getArguments().getString("screenshots") != "true") return
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // The description cross-fades; let the new scene settle before the shot.
        compose.waitForIdle()
        SystemClock.sleep(700)
        val shot = instrumentation.uiAutomation.takeScreenshot()
        val file = File(instrumentation.targetContext.getExternalFilesDir(null),
            "classic-compose-${mode.name.lowercase(java.util.Locale.ROOT)}-$language.png")
        file.outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shot.recycle()
    }

    private fun waitForText(text: String) {
        compose.waitUntil(12_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(text).assertExists()
    }
}
