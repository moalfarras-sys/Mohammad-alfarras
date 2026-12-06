package com.mo.moplayer.ui.series

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.SurfaceView
import com.mo.moplayer.util.NativeVlcLoader
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

/**
 * Manages video preview playback for episode previews
 * Features:
 * - Auto-play preview after focus delay
 * - Automatic stop after preview duration
 * - Memory management
 * - Error handling
 */
class VideoPreviewManager(private val context: Context) {

    private var libVLC: LibVLC? = null
    private var mediaPlayer: MediaPlayer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var previewRunnable: Runnable? = null
    private var stopRunnable: Runnable? = null
    @Volatile
    private var released = false

    companion object {
        private const val PREVIEW_DELAY_MS = 2000L // 2 seconds delay before starting preview
        private const val PREVIEW_DURATION_MS = 15000L // 15 seconds preview duration
        private const val PREVIEW_VOLUME = 0 // Muted by default
    }

    interface PreviewListener {
        fun onPreviewStarted()
        fun onPreviewStopped()
        fun onPreviewError(error: String)
    }

    private var listener: PreviewListener? = null

    fun setListener(listener: PreviewListener?) {
        this.listener = listener
    }

    /**
     * Initialize VLC player if not already initialized
     */
    private fun initializePlayer() {
        if (released) return
        if (libVLC == null) {
            try {
                val nativeVlc = NativeVlcLoader.ensureAvailable(context)
                if (!nativeVlc.available) {
                    listener?.onPreviewError("Video preview unavailable.")
                    return
                }

                val options = arrayListOf(
                    "--quiet",
                    "--no-audio", // No audio for preview
                    "--no-stats",
                    "--no-video-title-show",
                    "--network-caching=1000",
                    "--live-caching=1000"
                )
                libVLC = LibVLC(context, options)
                mediaPlayer = MediaPlayer(libVLC)
                mediaPlayer?.setVolume(PREVIEW_VOLUME)
            } catch (e: Exception) {
                listener?.onPreviewError("Failed to initialize player: ${e.message}")
            }
        }
    }

    /**
     * Schedule a preview to start after delay
     */
    fun schedulePreview(previewUrl: String?, surfaceView: SurfaceView?) {
        cancelScheduledPreview()
        if (released) return

        if (previewUrl.isNullOrEmpty() || surfaceView == null) {
            return
        }

        previewRunnable = Runnable {
            startPreview(previewUrl, surfaceView)
        }

        handler.postDelayed(previewRunnable!!, PREVIEW_DELAY_MS)
    }

    /**
     * Start playing preview immediately
     */
    private fun startPreview(previewUrl: String, surfaceView: SurfaceView) {
        if (released) return
        try {
            initializePlayer()
            if (released) return

            mediaPlayer?.let { player ->
                // Attach surface safely
                player.vlcVout.apply {
                    if (areViewsAttached()) detachViews()
                    setVideoView(surfaceView)
                    attachViews()
                }

                // Create media and play
                val media = Media(libVLC, Uri.parse(previewUrl))
                player.media = media
                media.release()
                player.play()

                listener?.onPreviewStarted()

                // Schedule auto-stop after preview duration
                stopRunnable = Runnable {
                    stopPreview()
                }
                handler.postDelayed(stopRunnable!!, PREVIEW_DURATION_MS)
            }
        } catch (e: Exception) {
            listener?.onPreviewError("Preview playback error: ${e.message}")
        }
    }

    /**
     * Stop current preview
     */
    fun stopPreview() {
        cancelScheduledPreview()
        
        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching {
                if (player.vlcVout.areViewsAttached()) {
                    player.vlcVout.detachViews()
                }
            }
        }

        listener?.onPreviewStopped()
    }

    /**
     * Cancel any scheduled preview
     */
    fun cancelScheduledPreview() {
        previewRunnable?.let { handler.removeCallbacks(it) }
        stopRunnable?.let { handler.removeCallbacks(it) }
        previewRunnable = null
        stopRunnable = null
    }

    /**
     * Toggle preview audio (mute/unmute)
     */
    fun toggleAudio(): Boolean {
        mediaPlayer?.let { player ->
            val currentVolume = player.volume
            val newVolume = if (currentVolume == 0) 100 else 0
            player.setVolume(newVolume)
            return newVolume > 0
        }
        return false
    }

    /**
     * Check if preview is currently playing
     */
    fun isPlaying(): Boolean {
        return mediaPlayer?.isPlaying ?: false
    }

    /**
     * Release all resources
     * Must be called when the manager is no longer needed
     */
    fun release() {
        if (released) return
        released = true
        stopPreview()
        handler.removeCallbacksAndMessages(null)
        listener = null

        val player = mediaPlayer
        val vlc = libVLC
        mediaPlayer = null
        libVLC = null

        Thread({
            runCatching { player?.stop() }
            runCatching { player?.release() }
            runCatching { vlc?.release() }
        }, "ClassicPreviewVlcRelease").start()
    }

    /**
     * Pause current preview (without releasing resources)
     */
    fun pause() {
        if (released) return
        mediaPlayer?.pause()
    }

    /**
     * Resume paused preview
     */
    fun resume() {
        if (released) return
        mediaPlayer?.play()
    }
}
