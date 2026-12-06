package com.moalfarras.moplayer.ui

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.compose.runtime.SideEffect
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.moalfarras.moplayer.MainActivity
import com.moalfarras.moplayer.core.AppGraph
import com.moalfarras.moplayer.ui.components.PreviewTrailer
import com.moalfarras.moplayer.ui.components.PreviewTrailerHost
import com.moalfarras.moplayerpro.BuildConfig
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class PlayTrailerSurfaceInstrumentedTest {
    @Test fun restoredTrailerPreferenceCannotCreateAWebViewInPlay() {
        assumeFalse("Store distribution regression", BuildConfig.SIDELOAD_UPDATES)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val settings = AppGraph.get(instrumentation.targetContext).settingsRepository
        val previous = runBlocking { settings.settings.first().showTrailerPreviews }
        runBlocking { settings.setShowTrailerPreviews(true) }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val committed = CountDownLatch(1)
                scenario.onActivity { activity ->
                    activity.setContent {
                        // Deliberately supply a well-formed id. The store guard must prevent
                        // WebView creation before any iframe or player script can be loaded.
                        PreviewTrailerHost(PreviewTrailer("synthetic", "abcdefghijk"))
                        SideEffect { committed.countDown() }
                    }
                }
                assertTrue("Trailer surface did not compose", committed.await(10, TimeUnit.SECONDS))
                scenario.onActivity { activity ->
                    assertEquals("Play created a YouTube-capable WebView", 0, webViews(activity.window.decorView))
                }
            }
        } finally {
            runBlocking { settings.setShowTrailerPreviews(previous) }
        }
    }

    private fun webViews(view: View): Int = when (view) {
        is WebView -> 1
        is ViewGroup -> (0 until view.childCount).sumOf { webViews(view.getChildAt(it)) }
        else -> 0
    }
}
