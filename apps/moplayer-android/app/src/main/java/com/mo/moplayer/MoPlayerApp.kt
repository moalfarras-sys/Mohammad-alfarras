package com.mo.moplayer

import android.app.Application
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mo.moplayer.data.repository.IptvRepository
import com.mo.moplayer.util.CrashGuard
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.ImageCacheManager
import com.mo.moplayer.util.RecyclerViewOptimizer
import com.mo.moplayer.util.TvNavigationManager
import com.mo.moplayer.worker.ServerSyncWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MoPlayerApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactoryLazy: dagger.Lazy<HiltWorkerFactory>

    @Inject
    lateinit var iptvRepositoryLazy: dagger.Lazy<IptvRepository>

    @Inject
    lateinit var imageCacheManagerLazy: dagger.Lazy<ImageCacheManager>

    @Inject
    lateinit var recyclerViewOptimizerLazy: dagger.Lazy<RecyclerViewOptimizer>

    val iptvRepository: IptvRepository
        get() = iptvRepositoryLazy.get()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        CrashGuard.install(this)
        installDebugStrictMode()

        // Prewarm tiny UI prefs off main thread, and defer heavy Keystore/Room/WorkManager
        // initialization briefly so the first activity launch doesn't fight eMMC flash I/O.
        appScope.launch(Dispatchers.IO) {
            runCatching { DisplayScale.prewarm(this@MoPlayerApp) }
            runCatching { CrashGuard.prewarm(this@MoPlayerApp) }
            runCatching { com.mo.moplayer.util.ThemeManager.prewarm(this@MoPlayerApp) }
            runCatching { TvNavigationManager.init(this@MoPlayerApp) }
                .onFailure { android.util.Log.e("MoPlayerApp", "TV navigation init failed: ${it.message}", it) }
            delay(1_500L)
            try {
                iptvRepository.migrateCredentialsIfNeeded()
            } catch (throwable: Throwable) {
                android.util.Log.e("MoPlayerApp", "Credential migration failed: ${throwable.message}", throwable)
            }
            runCatching { ServerSyncWorker.schedule(this@MoPlayerApp) }
                .onFailure { android.util.Log.e("MoPlayerApp", "Server sync schedule failed: ${it.message}", it) }
            refreshLibraryAfterUpdate()
            // Live TV plays through LibVLC for most providers. Loading its ~40 MB native libraries here, once
            // start-up has settled, keeps that one-time cost off the main thread of the first
            // channel open, which froze the screen on slow TVs.
            delay(3_500L)
            runCatching { com.mo.moplayer.util.NativeVlcLoader.ensureAvailable(this@MoPlayerApp) }
        }
    }

    /**
     * 2.5.0 stores ratings on a 10-point scale and cleans provider plots. Libraries synced by an
     * older version are refreshed once on the first launch after the update so every screen shows
     * the corrected data right away instead of after the next scheduled sync.
     */
    private fun refreshLibraryAfterUpdate() {
        val prefs = getSharedPreferences("app_version", MODE_PRIVATE)
        val lastCode = prefs.getInt("last_version_code", 0)
        val current = BuildConfig.VERSION_CODE
        if (lastCode in 1 until LIBRARY_FORMAT_VERSION_CODE || (lastCode == 0 && hasExistingInstallData())) {
            runCatching { ServerSyncWorker.syncNow(this, force = true) }
        }
        if (lastCode in 1 until EPG_TEXT_VERSION_CODE || (lastCode == 0 && hasExistingInstallData())) {
            appScope.launch(Dispatchers.IO) {
                runCatching { iptvRepository.repairEncodedEpgText() }
                    .onSuccess { if (it > 0) android.util.Log.i("MoPlayerApp", "Decoded $it stored EPG titles") }
                    .onFailure { android.util.Log.e("MoPlayerApp", "EPG text repair failed: ${it.message}", it) }
                runCatching { iptvRepository.pruneOrphanedPersonalData() }
                    .onSuccess { if (it > 0) android.util.Log.i("MoPlayerApp", "Removed $it entries of deleted sources") }
                    .onFailure { android.util.Log.e("MoPlayerApp", "Orphan cleanup failed: ${it.message}", it) }
            }
        }
        if (lastCode != current) prefs.edit().putInt("last_version_code", current).apply()
    }

    /** An update from a version that did not record its code still has the Room database. */
    private fun hasExistingInstallData(): Boolean = getDatabasePath("moplayer_database").exists()

    private companion object {
        const val LIBRARY_FORMAT_VERSION_CODE = 25
        /** 3.1.0 (code 36) decodes Xtream short-EPG text; older installs hold encoded rows. */
        const val EPG_TEXT_VERSION_CODE = 36
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactoryLazy.get())
            .build()

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        imageCacheManagerLazy.get().trimMemory(level)
        if (level >= TRIM_MEMORY_BACKGROUND) {
            recyclerViewOptimizerLazy.get().clearPools()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        imageCacheManagerLazy.get().clearMemory()
        recyclerViewOptimizerLazy.get().clearPools()
    }

    private fun installDebugStrictMode() {
        if (!BuildConfig.DEBUG) return
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectDiskReads()
                .detectDiskWrites()
                .detectNetwork()
                .penaltyLog()
                .build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectActivityLeaks()
                .detectLeakedClosableObjects()
                .detectLeakedRegistrationObjects()
                .detectLeakedSqlLiteObjects()
                .penaltyLog()
                .build()
        )
    }
}
