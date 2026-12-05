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

    companion object {
        fun fromStorage(value: String?): ClassicAppearance = entries.firstOrNull { it.name == value } ?: LIVING
    }
}
