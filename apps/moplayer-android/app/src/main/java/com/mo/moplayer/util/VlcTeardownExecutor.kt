package com.mo.moplayer.util

import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.MediaPlayer
import java.util.concurrent.Executors

/**
 * Serializes LibVLC native teardown (`stop()` / `release()`) onto a single background daemon
 * thread so UI components can detach views on the main thread and immediately advance without
 * blocking Choreographer or triggering ANRs on stalled streams.
 */
object VlcTeardownExecutor {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "VlcTeardown").apply { isDaemon = true }
    }

    fun stopAndReleaseAsync(player: MediaPlayer?, libVlc: LibVLC? = null) {
        if (player == null && libVlc == null) return
        executor.execute {
            runCatching { player?.stop() }
            runCatching { player?.media = null }
            runCatching { player?.release() }
            runCatching { libVlc?.release() }
        }
    }
}
