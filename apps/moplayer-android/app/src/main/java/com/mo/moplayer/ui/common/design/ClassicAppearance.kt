package com.mo.moplayer.ui.common.design

import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import com.mo.moplayer.R

enum class ClassicAppearance(
    @StringRes val title: Int,
    @StringRes val description: Int,
    @ColorInt val background: Int,
    @ColorInt val surface: Int,
    val photoShade: Float,
    val atmosphere: Float
) {
    CINEMA(R.string.appearance_cinema, R.string.appearance_cinema_desc, 0xff090b12.toInt(), 0xff202332.toInt(), 0.54f, 0.32f),
    LIVING(R.string.appearance_living, R.string.appearance_living_desc, 0xff081625.toInt(), 0xff172d43.toInt(), 0.38f, 0.68f),
    GLASS(R.string.appearance_glass, R.string.appearance_glass_desc, 0xff0a221f.toInt(), 0xff1d403b.toInt(), 0.28f, 0.58f),
    PURE(R.string.appearance_pure, R.string.appearance_pure_desc, 0xff101217.toInt(), 0xff212329.toInt(), 0.58f, 0f);

    @get:ColorInt
    val panelBackground: Int
        get() = when (this) {
            CINEMA -> 0xDA0E111B.toInt()
            LIVING -> 0xCC0D1E32.toInt()
            GLASS -> 0xB8163231.toInt()
            PURE -> 0xE8161920.toInt()
        }

    @get:ColorInt
    val cardBackground: Int
        get() = when (this) {
            CINEMA -> 0xAD191D2B.toInt()
            LIVING -> 0x9C152B42.toInt()
            GLASS -> 0x8F1E423E.toInt()
            PURE -> 0xC420242C.toInt()
        }

    val panelBorderAlpha: Float
        get() = when (this) {
            CINEMA -> 0.24f
            LIVING -> 0.28f
            GLASS -> 0.42f
            PURE -> 0.18f
        }

    val panelCornerDp: Float
        get() = when (this) {
            CINEMA -> 14f
            LIVING -> 18f
            GLASS -> 20f
            PURE -> 12f
        }

    val accentTintStrength: Float
        get() = when (this) {
            CINEMA -> 0.05f
            LIVING -> 0.08f
            GLASS -> 0.12f
            PURE -> 0.03f
        }

    companion object {
        fun fromStorage(value: String?): ClassicAppearance = entries.firstOrNull { it.name == value } ?: LIVING
    }
}
