@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.moalfarras.moplayer.ui.player

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import androidx.media3.exoplayer.DecoderCounters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** Real JNI decoding of original sine waves, forced through FFmpeg rather than platform codecs. */
@RunWith(AndroidJUnit4::class)
class FfmpegCodecsInstrumentedTest {
    @Test fun aac() = decode("aac", "audio/mp4a-latm")
    @Test fun ac3() = decode("ac3", "audio/ac3")
    @Test fun eac3() = decode("eac3", "audio/eac3")
    @Test fun dts() = decode("dts", "audio/vnd.dts")
    @Test fun trueHd() = decode("truehd", "audio/true-hd")
    @Test fun trueHdSurround() = decode("truehd-surround", "audio/true-hd")
    @Test fun trueHdSeekRetainsStereoLayout() = decode("truehd", "audio/true-hd", seek = true)
    @Test fun flac() = decode("flac", "audio/flac")
    @Test fun mp3() = decode("mp3", "audio/mpeg")
    @Test fun opus() = decode("opus", "audio/opus")

    private fun decode(name: String, mime: String, seek: Boolean = false) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assertTrue("FFmpeg JNI could not load", FfmpegLibrary.isAvailable())
        // The upstream JNI reports LIBAVCODEC_IDENT, not the FFmpeg release tag.
        // The exact FFmpeg 6.1.6 source in our provenance uses libavcodec 60.31.102.
        assertEquals("Unexpected native codec build", "Lavc60.31.102", FfmpegLibrary.getVersion())
        assertTrue("Missing native decoder: $mime", FfmpegLibrary.supportsFormat(mime))
        val fixture = File.createTempFile("codec-$name-", ".mka", context.cacheDir)
        instrumentation.context.assets.open("ffmpeg-codecs/$name.mka").use { input ->
            fixture.outputStream().use { output -> input.copyTo(output) }
        }
        val completed = CountDownLatch(1)
        val errors = CopyOnWriteArrayList<String>()
        val decoder = AtomicReference("")
        val counters = AtomicReference<DecoderCounters?>()
        var sought = false
        var renderedBeforeSeek = 0
        var player: ExoPlayer? = null
        try {
            instrumentation.runOnMainSync {
                // No MediaCodec renderer is present, so a successful test cannot mask a missing
                // or incompatible FFmpeg decoder by silently using the emulator's platform codec.
                val factory = RenderersFactory { handler, _, listener, _, _ ->
                    arrayOf(FfmpegAudioRenderer(handler, listener, DefaultAudioSink.Builder(context).build()))
                }
                player = ExoPlayer.Builder(context, factory).build().apply {
                    volume = 0f
                    addAnalyticsListener(object : AnalyticsListener {
                        override fun onAudioDecoderInitialized(eventTime: AnalyticsListener.EventTime,
                            decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
                            decoder.set(decoderName)
                        }
                        override fun onAudioEnabled(eventTime: AnalyticsListener.EventTime, decoderCounters: DecoderCounters) {
                            counters.set(decoderCounters)
                        }
                    })
                    addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            if (seek && !sought && playbackState == Player.STATE_READY) {
                                sought = true
                                counters.get()?.let { it.ensureUpdated(); renderedBeforeSeek = it.renderedOutputBufferCount }
                                seekTo(400)
                            }
                            if (playbackState == Player.STATE_ENDED) completed.countDown()
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            errors.add("${error.errorCodeName}: ${error.message}")
                            completed.countDown()
                        }
                    })
                    setMediaItem(MediaItem.fromUri(fixture.toURI().toString()))
                    prepare()
                    play()
                }
            }
            assertTrue("$name did not finish decoding", completed.await(15, TimeUnit.SECONDS))
            assertTrue("$name playback failed: $errors", errors.isEmpty())
            assertTrue("$name used an unexpected decoder: ${decoder.get()}",
                decoder.get().startsWith("ffmpegLavc60.31.102-"))
            instrumentation.runOnMainSync {
                assertEquals("$name never reached end of stream", Player.STATE_ENDED, player!!.playbackState)
                val output = requireNotNull(counters.get()) { "No audio decoder counters: $name" }
                output.ensureUpdated()
                assertTrue("$name produced no decoded PCM buffers", output.renderedOutputBufferCount > 0)
                if (seek) {
                    assertTrue("TrueHD seek was not exercised", sought)
                    assertTrue("TrueHD produced no new PCM after seeking", output.renderedOutputBufferCount > renderedBeforeSeek)
                }
            }
        } finally {
            instrumentation.runOnMainSync { player?.release() }
            fixture.delete()
        }
    }
}
