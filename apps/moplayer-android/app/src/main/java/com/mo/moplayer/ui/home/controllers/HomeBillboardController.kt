package com.mo.moplayer.ui.home.controllers

import android.animation.ValueAnimator
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.request.target.CustomTarget
import com.bumptech.glide.request.transition.Transition
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.ui.common.design.HomeStyle
import com.mo.moplayer.ui.home.ContentItem
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.GlideHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Billboard looks (Cinema, Noir): the focused title fills the whole stage behind Home and
 * cross-fades as the remote moves. A wide backdrop is shown sharp; a title with only a portrait
 * poster becomes a soft ambient wash (decoded tiny and stretched) rather than a blurry crop.
 * Two image layers alternate so the previous picture stays until the next one is ready.
 */
class HomeBillboardController(
    private val activity: AppCompatActivity,
    private val layerA: ImageView,
    private val layerB: ImageView,
    private val scrim: View,
    private val animationsEnabled: () -> Boolean,
    private val onActiveChanged: (Boolean) -> Unit
) : DefaultLifecycleObserver {
    private data class Artwork(val url: String, val wide: Boolean)

    private val low = DevicePerformance.isLow(activity)
    private val requests = Glide.with(activity)
    private var active = false
    private var started = false
    private var look: ClassicAppearance? = null
    private var front: ImageView = layerA
    private var shown: Artwork? = null
    private var desired: Artwork? = null
    private var pending: Job? = null
    private var inFlight: CustomTarget<Bitmap>? = null
    private val layerTargets = mutableMapOf<ImageView, CustomTarget<Bitmap>>()

    val isActive: Boolean get() = active

    fun applyLook(look: ClassicAppearance) {
        if (this.look == look) return
        this.look = look
        val next = look.homeStyle == HomeStyle.BILLBOARD
        if (next) scrim.background = scrimFor(look)
        if (next == active) return
        active = next
        scrim.visibility = if (active) View.VISIBLE else View.GONE
        if (active) scheduleLoad() else clear()
        onActiveChanged(active)
    }

    /** Loads the artwork once focus settles and cancels work owned by the previous title. */
    fun showItem(item: ContentItem?) {
        val backdrop = item?.backdropUrl?.takeIf(String::isNotBlank)
        val next = backdrop?.let { Artwork(it, wide = true) }
            ?: item?.posterUrl?.takeIf(String::isNotBlank)?.let { Artwork(it, wide = false) }
        if (next == desired) return
        desired = next
        scheduleLoad()
    }

    override fun onStart(owner: LifecycleOwner) {
        started = true
        scheduleLoad()
    }

    override fun onStop(owner: LifecycleOwner) {
        started = false
        cancelPending()
        settleLayers()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        clear()
    }

    private fun scheduleLoad() {
        cancelPending()
        if (!active || !started || desired == shown) return
        val artwork = desired
        pending = activity.lifecycleScope.launch {
            delay(if (low) 420L else 260L)
            pending = null
            if (artwork == null) clear() else load(artwork)
        }
    }

    private fun load(artwork: Artwork) {
        if (!GlideHelper.isValidContextForGlide(activity)) return
        settleLayers()
        val back = if (front === layerA) layerB else layerA
        val (w, h) = when {
            !artwork.wide -> 96 to 54
            low -> 960 to 540
            else -> 1280 to 720
        }
        val next = object : CustomTarget<Bitmap>(w, h) {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (!active || !started || desired != artwork || inFlight !== this) return
                inFlight = null
                layerTargets[back] = this
                val old = front
                front = back
                shown = artwork
                back.setImageBitmap(resource)
                back.visibility = View.VISIBLE
                val opacity = if (artwork.wide) 1f else 0.75f
                val animate = !low && animationsEnabled() &&
                    (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())
                if (animate) {
                    back.alpha = 0f
                    old.animate().alpha(0f).setDuration(320L).start()
                    back.animate().alpha(opacity).setDuration(320L)
                        .withEndAction { if (front === back) clearLayer(old) }.start()
                } else {
                    back.alpha = opacity
                    clearLayer(old)
                }
            }

            override fun onLoadFailed(errorDrawable: Drawable?) {
                if (inFlight !== this) return
                // A failed request must not keep showing another title's artwork.
                clearLayer(front)
                shown = null
            }

            override fun onLoadCleared(placeholder: Drawable?) {
                if (layerTargets[back] === this) back.setImageDrawable(null)
            }
        }
        inFlight = next
        requests.asBitmap().load(artwork.url)
            .format(if (low || !artwork.wide) DecodeFormat.PREFER_RGB_565 else DecodeFormat.PREFER_ARGB_8888)
            .centerCrop()
            .into(next)
    }

    private fun cancelPending() {
        pending?.cancel()
        pending = null
        inFlight?.let(requests::clear)
        inFlight = null
    }

    private fun settleLayers() {
        front.animate().cancel()
        front.alpha = if (shown?.wide == false) 0.75f else 1f
        clearLayer(if (front === layerA) layerB else layerA)
    }

    private fun clearLayer(layer: ImageView) {
        layer.animate().cancel()
        layer.visibility = View.GONE
        layer.setImageDrawable(null)
        layerTargets.remove(layer)?.let(requests::clear)
    }

    private fun clear() {
        cancelPending()
        clearLayer(layerA)
        clearLayer(layerB)
        shown = null
    }

    /** Darkens behind the rows and the text column so posters and titles stay legible. */
    private fun scrimFor(look: ClassicAppearance): Drawable {
        val ground = look.background
        val side = GradientDrawable(
            if (scrim.layoutDirection == View.LAYOUT_DIRECTION_RTL) GradientDrawable.Orientation.RIGHT_LEFT
            else GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(
                ColorUtils.setAlphaComponent(ground, 0xE6),
                ColorUtils.setAlphaComponent(ground, 0x99),
                ColorUtils.setAlphaComponent(ground, 0x26)
            )
        )
        val bottom = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                ColorUtils.setAlphaComponent(ground, 0x33),
                ColorUtils.setAlphaComponent(ground, 0x8C),
                ColorUtils.setAlphaComponent(ground, 0xF2)
            )
        )
        return LayerDrawable(arrayOf(side, bottom))
    }
}
