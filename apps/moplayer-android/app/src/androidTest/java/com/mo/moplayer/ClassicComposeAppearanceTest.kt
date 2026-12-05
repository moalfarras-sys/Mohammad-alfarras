package com.mo.moplayer

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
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
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ClassicComposeAppearanceTest {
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
                ActivityScenario.launch<AppearanceActivity>(AppearanceActivity.intent(context)).use {
                    val localized = DisplayScale.localized(context)
                    waitForText(localized.getString(R.string.appearance_title))
                    tapText(localized.getString(R.string.appearance_living))
                    ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                    waitForText(localized.getString(R.string.appearance_glass_desc))
                    ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_DOWN)
                    waitForText(localized.getString(R.string.appearance_pure_desc))
                    assertEquals(ClassicAppearance.LIVING, theme.appearance.value)
                    ClassicRemoteInput.press(KeyEvent.KEYCODE_DPAD_CENTER)
                    waitForText(localized.getString(R.string.appearance_pure_desc))
                    if (InstrumentationRegistry.getArguments().getString("screenshots") == "true") {
                        val shot = instrumentation.uiAutomation.takeScreenshot()
                        File(context.getExternalFilesDir(null), "classic-compose-pure-$language.png").outputStream()
                            .use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                        shot.recycle()
                    }
                    tapText(localized.getString(R.string.appearance_apply))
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

    private fun waitForText(text: String): AccessibilityNodeInfo {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val deadline = SystemClock.elapsedRealtime() + 8_000
        while (SystemClock.elapsedRealtime() < deadline) {
            automation.rootInActiveWindow?.findAccessibilityNodeInfosByText(text)
                ?.firstOrNull { it.isVisibleToUser }?.let { return it }
            SystemClock.sleep(70)
        }
        throw AssertionError("Missing or off-screen: $text")
    }

    private fun tapText(text: String) {
        var node = waitForText(text)
        while (!node.isClickable) node = node.parent ?: throw AssertionError("No clickable ancestor for $text")
        if (!node.isFocused) node.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        assertTrue("Could not activate $text", node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
    }
}
