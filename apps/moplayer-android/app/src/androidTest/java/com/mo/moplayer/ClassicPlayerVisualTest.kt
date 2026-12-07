package com.mo.moplayer

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mo.moplayer.ui.player.PlayerActivity
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.PlayerPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Visual QA for the Classic player chrome over real decoded video. The fixture is a local,
 * credential-free clip pushed to /data/local/tmp/classic-player-fixture.mp4 before the run.
 */
@RunWith(AndroidJUnit4::class)
class ClassicPlayerVisualTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val args = InstrumentationRegistry.getArguments()

    @Test fun playerChromeOverVideoForMovieLiveAndError() {
        val source = File("/data/local/tmp/classic-player-fixture.mp4")
        assumeTrue("Push a fixture video to ${source.path} to run player visual QA", source.canRead())
        val language = args.getString("language") ?: "en"
        val previousLanguage = DisplayScale.language(context)
        DisplayScale.setLanguage(context, language)
        val video = File(context.cacheDir, "classic-player-fixture.mp4")
        source.copyTo(video, overwrite = true)
        val preferences = PlayerPreferences(context)
        val previousEngine = runBlocking { preferences.getPlayerType() }
        instrumentation.setInTouchMode(false)
        try {
            runBlocking { preferences.setPlayerType(args.getString("engine")?.toIntOrNull() ?: PlayerPreferences.PLAYER_INTERNAL_EXOPLAYER) }
            launch(video, "MOVIE", "Blue Horizon", "Chapter 3 · The long night").use { scenario ->
                waitForVideo(scenario)
                revealControls(scenario)
                capture("$language-movie-controls", 900)
                scenario.onActivity { it.findViewById<View>(R.id.btnAudio).performClick() }
                capture("$language-movie-audio-sheet", 900)
                ClassicRemoteInput.press(KeyEvent.KEYCODE_BACK)
                SystemClock.sleep(7_000)
                capture("$language-movie-clean", 200)
            }
            launch(video, "CHANNEL", "MoPlayer Live 1", null).use { scenario ->
                waitForVideo(scenario)
                revealControls(scenario)
                capture("$language-live-controls", 900)
            }
            launch(File(context.cacheDir, "missing-classic-fixture.mp4"), "MOVIE", "Missing stream", null).use {
                SystemClock.sleep(9_000)
                capture("$language-error", 300)
            }
        } finally {
            // The player saves progress for these fixture titles; never leave them in Continue watching.
            runBlocking {
                val db = com.mo.moplayer.data.repository.IptvRepository::class.java.getDeclaredField("database").run {
                    isAccessible = true
                    get((context.applicationContext as MoPlayerApp).iptvRepository) as com.mo.moplayer.data.local.MoPlayerDatabase
                }
                for (type in listOf("MOVIE", "CHANNEL")) db.watchHistoryDao().deleteByContentId("classic-visual-$type")
            }
            runBlocking { preferences.setPlayerType(previousEngine) }
            DisplayScale.setLanguage(context, previousLanguage)
            video.delete()
        }
    }

    private fun launch(file: File, type: String, title: String, subtitle: String?): ActivityScenario<PlayerActivity> {
        val intent = Intent(context, PlayerActivity::class.java)
            .putExtra(PlayerActivity.EXTRA_STREAM_URL, android.net.Uri.fromFile(file).toString())
            .putExtra(PlayerActivity.EXTRA_TITLE, title)
            .putExtra(PlayerActivity.EXTRA_START_FROM_BEGINNING, true)
            .putExtra(PlayerActivity.EXTRA_TYPE, type)
            .putExtra(PlayerActivity.EXTRA_CONTENT_ID, "classic-visual-$type")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (subtitle != null) intent.putExtra(PlayerActivity.EXTRA_SERIES_NAME, subtitle)
        return ActivityScenario.launch(intent)
    }

    /**
     * Shows the chrome the way an OK/menu press does. D-pad Down is not used because on live
     * channels it zaps to the next channel while the chrome is hidden.
     */
    private fun revealControls(scenario: ActivityScenario<PlayerActivity>) {
        scenario.onActivity { activity ->
            PlayerActivity::class.java.getDeclaredMethod("showControls").apply { isAccessible = true }.invoke(activity)
        }
        instrumentation.waitForIdleSync()
        scenario.onActivity { assertTrue("Player chrome did not appear", it.findViewById<View>(R.id.topControlsBar).isShown) }
    }

    private fun waitForVideo(scenario: ActivityScenario<PlayerActivity>) {
        val deadline = SystemClock.elapsedRealtime() + 20_000
        var ready = false
        while (!ready && SystemClock.elapsedRealtime() < deadline) {
            scenario.onActivity { activity ->
                val playing = PlayerActivity::class.java.getDeclaredMethod("isPlaybackActive")
                playing.isAccessible = true
                ready = playing.invoke(activity) == true && activity.hasWindowFocus() &&
                    !activity.findViewById<View>(R.id.errorOverlay).isShown &&
                    !activity.findViewById<View>(R.id.loadingOverlay).isShown
            }
            if (!ready) SystemClock.sleep(200)
        }
        assertTrue("Fixture video did not start", ready)
        SystemClock.sleep(2_500)
    }

    private fun capture(name: String, settleMs: Long) {
        SystemClock.sleep(settleMs)
        if (args.getString("screenshots") != "true") return
        val frame = instrumentation.uiAutomation.takeScreenshot()
        File(context.getExternalFilesDir(null), "player-$name.png").outputStream().use { frame.compress(Bitmap.CompressFormat.PNG, 100, it) }
        frame.recycle()
    }
}
