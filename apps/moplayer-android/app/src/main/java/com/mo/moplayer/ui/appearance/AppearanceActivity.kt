package com.mo.moplayer.ui.appearance

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.mo.moplayer.R
import kotlinx.coroutines.CancellationException
import com.mo.moplayer.util.ThemeManager
import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.lifecycleScope
import com.mo.moplayer.ui.common.BaseTvActivity
import com.mo.moplayer.ui.home.HomeActivity
import com.mo.moplayer.ui.settings.SettingsActivity
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.TvUiPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AppearanceActivity : BaseTvActivity() {
    override val screenId = "appearance"
    override val restoreFocusOnResume = false
    @Inject lateinit var preferences: TvUiPreferences

    private val firstSetup by lazy { intent.getBooleanExtra(FIRST_SETUP, false) }
    private var saving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val compose = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
        }
        setContentView(compose)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!saving) leave()
            }
        })
        lifecycleScope.launch {
            val current = AppearanceDraft(
                themeManager.appearance.value,
                preferences.clockFormat.first(),
                preferences.animationsEnabled.first(),
                themeManager.currentAccentId.value
            )
            compose.setContent {
                AppearanceScreen(
                    initial = current,
                    accentColors = ThemeManager.AccentId.entries.associateWith {
                        themeManager.getAccentOption(it)?.color ?: themeManager.currentAccentColor.value
                    },
                    canAnimate = DevicePerformance.allowAnimatedBackground(this@AppearanceActivity),
                    firstSetup = firstSetup,
                    onApply = { draft ->
                        if (!saving) {
                            saving = true
                            lifecycleScope.launch {
                                try {
                                    preferences.setClockFormat(draft.clock)
                                    preferences.setAnimationsEnabled(draft.motion)
                                    backgroundManager.setAnimationEnabled(draft.motion)
                                    themeManager.setAppearance(draft.mode)
                                    if (draft.accent != current.accent) themeManager.setAccentPreset(draft.accent)
                                    leave()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    saving = false
                                    Toast.makeText(this@AppearanceActivity, R.string.appearance_save_error, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onAdvanced = {
                        if (firstSetup) {
                            startActivity(SettingsActivity.personalizationIntent(this@AppearanceActivity))
                            finish()
                        } else finish()
                    },
                    onCancel = ::leave
                )
            }
        }
    }

    private fun leave() {
        if (firstSetup) {
            SettingsActivity.completePersonalization(this)
            startActivity(Intent(this, HomeActivity::class.java))
        }
        finish()
    }

    companion object {
        private const val FIRST_SETUP = "first_setup"

        fun intent(context: Context, firstSetup: Boolean = false): Intent =
            Intent(context, AppearanceActivity::class.java).putExtra(FIRST_SETUP, firstSetup)
    }
}
