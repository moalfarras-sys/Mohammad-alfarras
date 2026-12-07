package com.mo.moplayer.ui.home.controllers

import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.ColorUtils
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
    private val onActiveChanged: (Boolean) -> Unit
) {
    private val low = DevicePerformance.isLow(activity)
    private var active = false
    private var front: ImageView = layerA
    private var shownUrl: String? = null
    private var pending: Job? = null
    private var target: CustomTarget<Bitmap>? = null
    private var backTarget: CustomTarget<Bitmap>? = null

    val isActive: Boolean get() = active

    fun applyLook(look: ClassicAppearance) {
        val next = look.homeStyle == HomeStyle.BILLBOARD
        scrim.background = scrimFor(look)
        if (next == active) return
        active = next
        scrim.visibility = if (active) View.VISIBLE else View.GONE
        if (!active) clear()
        onActiveChanged(active)
    }

    /** Called for every focused card; loads after the remote settles so fast scrolling stays light. */
    fun onFocused(item: ContentItem?) {
        if (!active || item == null) return
        val wide = item.backdropUrl?.takeIf { it.isNotBlank() }
        val url = wide ?: item.posterUrl?.takeIf { it.isNotBlank() } ?: return
        if (url == shownUrl) return
        pending?.cancel()
        pending = activity.lifecycleScope.launch {
            delay(if (low) 420L else 260L)
            load(url, sharp = wide != null)
        }
    }

    private fun load(url: String, sharp: Boolean) {
        if (!GlideHelper.isValidContextForGlide(activity)) return
        val back = if (front === layerA) layerB else layerA
        // Sharp backdrops at screen-ish size; posters as a tiny decode the GPU stretches into a wash.
        val (w, h) = when {
            !sharp -> 96 to 54
            low -> 960 to 540
            else -> 1280 to 720
        }
        backTarget?.let { Glide.with(activity).clear(it) }
        val next = object : CustomTarget<Bitmap>(w, h) {
            override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                if (!active) return
                back.setImageBitmap(resource)
                back.alpha = 0f
                back.visibility = View.VISIBLE
                back.bringToFront()
                scrim.bringToFront()
                // Keep Home's content above the stage layers.
                (scrim.parent as? android.view.ViewGroup)?.let { parent ->
                    val anchor = parent.indexOfChild(scrim)
                    for (i in parent.childCount - 1 downTo 0) {
                        val child = parent.getChildAt(i)
                        if (child !== layerA && child !== layerB && child !== scrim && parent.indexOfChild(child) < anchor) Unit
                    }
                }
                back.animate().alpha(if (sharp) 1f else 0.85f).setDuration(if (low) 0L else 520L).withEndAction {
                    val old = front
                    old.visibility = View.GONE
                    old.setImageDrawable(null)
                    target?.let { Glide.with(activity).clear(it) }
                    target = backTarget
                    backTarget = null
                    front = back
                }.start()
                shownUrl = url
            }

            override fun onLoadCleared(placeholder: Drawable?) = Unit
        }
        backTarget = next
        Glide.with(activity).asBitmap().load(url)
            .format(if (low || !sharp) DecodeFormat.PREFER_RGB_565 else DecodeFormat.PREFER_ARGB_8888)
            .centerCrop()
            .into(next)
    }

    private fun clear() {
        pending?.cancel()
        listOf(layerA, layerB).forEach { it.animate().cancel(); it.visibility = View.GONE; it.setImageDrawable(null) }
        target?.let { Glide.with(activity).clear(it) }
        backTarget?.let { Glide.with(activity).clear(it) }
        target = null
        backTarget = null
        shownUrl = null
    }

    /** Darkens behind the rows and the text column so posters and titles stay legible. */
    private fun scrimFor(look: ClassicAppearance): Drawable {
        val ground = look.background
        val side = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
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
        return LayerDrawable(arrayOf(side, bottom)).apply { isAutoMirrored = true }
    }
}
