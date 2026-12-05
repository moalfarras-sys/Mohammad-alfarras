package com.mo.moplayer.ui.home.controllers

import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.mo.moplayer.BuildConfig
import com.mo.moplayer.R
import com.mo.moplayer.data.config.AppRemoteConfig
import com.mo.moplayer.data.config.AppRemoteConfigService
import com.mo.moplayer.data.update.AppUpdateInfo
import com.mo.moplayer.data.update.UpdateInstallResult
import com.mo.moplayer.data.update.UpdateRepository
import com.mo.moplayer.databinding.ActivityHomeBinding
import com.mo.moplayer.util.CrashGuard
import com.mo.moplayer.util.SmartRefreshManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeStartupController(
    private val activity: AppCompatActivity,
    private val binding: ActivityHomeBinding,
    private val appRemoteConfigService: AppRemoteConfigService,
    private val smartRefreshManager: SmartRefreshManager,
    private val isChromeInitialized: () -> Boolean,
    private val shouldUseReducedStartupVisuals: () -> Boolean,
    private val onInitializeChrome: () -> Unit,
    private val onVisualEffectsUnlocked: () -> Unit,
    private val onSilentRefreshStarted: () -> Unit,
    private val onFocusMapDirty: () -> Unit
) : DefaultLifecycleObserver {

    private val startupHandler = Handler(Looper.getMainLooper())
    private val _widgetConfig = MutableStateFlow(AppRemoteConfig())
    val widgetConfig: StateFlow<AppRemoteConfig> = _widgetConfig

    private var appRemoteConfig = AppRemoteConfig()
    private var appRemoteConfigUsingCached = true
    private var silentRefreshStarted = false
    private var updateCheckStarted = false

    var visualFxStarted: Boolean = false
        private set

    var deferHeavyVisuals: Boolean = true
        private set

    fun prepareDeferredStartupState() {
        binding.topSignalBar.visibility = View.GONE
        binding.weatherWidget.visibility = View.INVISIBLE
        binding.footballWidget.visibility = View.INVISIBLE
        binding.serverExpiryWidget.visibility = View.VISIBLE
        binding.flipClockContainer.visibility = View.INVISIBLE
        binding.weatherOverlay.visibility = View.GONE
        binding.animatedBackground.setAnimationEnabled(false)
        binding.weatherOverlay.pauseAnimation()
    }

    fun scheduleDeferredStartup() {
        startupHandler.removeCallbacksAndMessages(null)
        binding.root.post {
            startupHandler.postDelayed({ onInitializeChrome() }, 180L)
            startupHandler.postDelayed({ startVisualEffectsIfNeeded() }, 700L)
            startupHandler.postDelayed({ startSilentRefreshIfNeeded() }, 6000L)
            startupHandler.postDelayed({ CrashGuard.markStable(activity) }, 12_000L)
        }
    }

    fun applyRemoteConfig() {
        activity.lifecycleScope.launch {
            appRemoteConfig = withContext(Dispatchers.IO) { appRemoteConfigService.cachedConfig() }
            appRemoteConfigUsingCached = withContext(Dispatchers.IO) { appRemoteConfigService.isUsingCachedConfig() }
            applyRemoteConfigState()
            appRemoteConfig = appRemoteConfigService.fetchConfig()
            appRemoteConfigUsingCached = withContext(Dispatchers.IO) { appRemoteConfigService.isUsingCachedConfig() }
            applyRemoteConfigState()
        }
    }

    override fun onResume(owner: LifecycleOwner) {
        if (!isChromeInitialized()) {
            scheduleDeferredStartup()
        }
    }

    override fun onPause(owner: LifecycleOwner) {
        startupHandler.removeCallbacksAndMessages(null)
        if (silentRefreshStarted) {
            smartRefreshManager.stopForegroundRefresh()
            silentRefreshStarted = false
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        startupHandler.removeCallbacksAndMessages(null)
    }

    private fun applyRemoteConfigState() {
        _widgetConfig.value = appRemoteConfig

        val message = when {
            !appRemoteConfig.enabled -> appRemoteConfig.message.ifBlank { activity.getString(R.string.remote_config_unavailable) }
            appRemoteConfig.maintenanceMode -> appRemoteConfig.message.ifBlank { activity.getString(R.string.remote_config_maintenance) }
            appRemoteConfig.message.isNotBlank() -> appRemoteConfig.message
            else -> null
        }

        binding.tvHomeNotice.text = message.orEmpty()
        binding.tvHomeNotice.isVisible = !message.isNullOrBlank()
        if (!message.isNullOrBlank()) {
            binding.tvPreviewTitle.text = message
            binding.tvPreviewDescription.text = activity.getString(R.string.remote_config_managed_by_control_center)
            binding.tvPreviewDescription.isVisible = true
        } else if (appRemoteConfigUsingCached) {
            binding.tvPreviewDescription.text = activity.getString(R.string.remote_config_using_cached)
            binding.tvPreviewDescription.isVisible = true
        }
        binding.root.post { onFocusMapDirty() }
    }

    private fun startVisualEffectsIfNeeded() {
        deferHeavyVisuals = shouldUseReducedStartupVisuals()
        visualFxStarted = true
        onVisualEffectsUnlocked()
        if (binding.weatherOverlay.isShown) binding.weatherOverlay.startAnimation()
        binding.previewContainer.isVisible = false
        binding.previewInfoPanel.isVisible = false
        CrashGuard.markStable(activity)
    }

    private fun startSilentRefreshIfNeeded() {
        if (silentRefreshStarted) return
        silentRefreshStarted = true
        smartRefreshManager.startForegroundRefresh(activity.lifecycleScope)
        onSilentRefreshStarted()
        if (BuildConfig.SIDELOAD_UPDATES) {
            checkForAppUpdate()
        }
    }

    private fun checkForAppUpdate() {
        if (updateCheckStarted) return
        updateCheckStarted = true
        activity.lifecycleScope.launch {
            val repo = UpdateRepository(activity)
            val info = runCatching { repo.fetchUpdateInfo() }.getOrNull() ?: return@launch
            if (!info.updateAvailable || activity.isFinishing) return@launch
            showUpdateDialog(repo, info)
        }
    }

    private fun showUpdateDialog(repo: UpdateRepository, info: AppUpdateInfo) {
        val notes = info.releaseNotes.ifBlank {
            activity.getString(R.string.update_available_message, info.latestVersionName)
        }
        val dialogView = activity.layoutInflater.inflate(R.layout.dialog_app_update, null)
        dialogView.findViewById<TextView>(R.id.tvUpdateTitle).text =
            activity.getString(R.string.update_available_title, info.latestVersionName)
        dialogView.findViewById<TextView>(R.id.tvUpdateMessage).text = notes
        dialogView.findViewById<TextView>(R.id.tvUpdateVersion).text =
            activity.getString(R.string.update_version_compare, info.currentVersionCode, info.latestVersionCode)
        val laterButton = dialogView.findViewById<Button>(R.id.btnUpdateLater)
        val updateButton = dialogView.findViewById<Button>(R.id.btnUpdateNow)
        val buttonRow = dialogView.findViewById<View>(R.id.updateButtonRow)
        val progressContainer = dialogView.findViewById<View>(R.id.updateProgressContainer)
        val progressBar = dialogView.findViewById<ProgressBar>(R.id.updateProgressBar)
        val progressText = dialogView.findViewById<TextView>(R.id.tvUpdateProgress)
        laterButton.visibility = if (info.forceUpdate) View.GONE else View.VISIBLE

        val dialog = AlertDialog.Builder(activity, R.style.AlertDialogTheme)
            .setView(dialogView)
            .setCancelable(!info.forceUpdate)
            .create()
        dialog.setOnShowListener {
            dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
            laterButton.setOnClickListener { dialog.dismiss() }
            updateButton.setOnClickListener {
                buttonRow.visibility = View.GONE
                progressContainer.visibility = View.VISIBLE
                progressBar.progress = 0
                progressText.setText(R.string.update_downloading)
                dialog.setCancelable(false)
                startUpdateDownload(repo, info, dialog, progressBar, progressText)
            }
            updateButton.requestFocus()
        }
        dialog.show()
    }

    private fun startUpdateDownload(
        repo: UpdateRepository,
        info: AppUpdateInfo,
        dialog: AlertDialog,
        progressBar: ProgressBar,
        progressText: TextView
    ) {
        activity.lifecycleScope.launch {
            val result = repo.downloadAndOpenInstaller(info) { pct ->
                activity.runOnUiThread {
                    progressBar.progress = pct
                    progressText.text = activity.getString(R.string.update_downloading_percent, pct)
                }
            }
            if (dialog.isShowing) dialog.dismiss()
            when (result) {
                is UpdateInstallResult.InstallPermissionRequired ->
                    Toast.makeText(activity, R.string.update_permission_required, Toast.LENGTH_LONG).show()
                is UpdateInstallResult.Failed ->
                    Toast.makeText(activity, activity.getString(R.string.update_failed, result.message), Toast.LENGTH_LONG).show()
                UpdateInstallResult.InstallerOpened -> Unit
            }
        }
    }
}
