package com.mo.moplayer.ui.weather

import android.content.Context
import android.graphics.Color
import android.text.format.DateUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import com.mo.moplayer.R
import com.mo.moplayer.data.weather.WeatherService
import com.mo.moplayer.ui.common.BaseThemedActivity
import com.mo.moplayer.ui.common.design.ClassicAppearance
import com.mo.moplayer.util.DisplayScale
import com.mo.moplayer.util.FocusStyleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class WeatherDetailsOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    private var inflated = false
    private lateinit var ivIcon: ImageView
    private lateinit var tvCity: TextView
    private lateinit var tvCondition: TextView
    private lateinit var tvTemp: TextView
    private lateinit var tvHighLow: TextView
    private lateinit var tvFeelsLike: TextView
    private lateinit var tvHumidity: TextView
    private lateinit var tvWind: TextView
    private lateinit var tvGust: TextView
    private lateinit var tvPrecip: TextView
    private lateinit var tvCloud: TextView
    private lateinit var tvSun: TextView
    private lateinit var forecastStripContainer: LinearLayout
    private lateinit var tvUpdated: TextView
    private lateinit var tvCredit: TextView
    private lateinit var btnChangeCity: Button
    private lateinit var btnRefresh: Button
    private lateinit var btnClose: Button

    private var onDismiss: (() -> Unit)? = null
    private var onChangeCity: (() -> Unit)? = null
    private var onRefresh: (() -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true
        descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        visibility = GONE
        alpha = 0f
    }

    private fun ensureInflated() {
        if (inflated) return
        inflated = true
        LayoutInflater.from(context).inflate(R.layout.overlay_weather_details, this, true)

        ivIcon = findViewById(R.id.ivWeatherDetailsIcon)
        tvCity = findViewById(R.id.tvWeatherDetailsCity)
        tvCondition = findViewById(R.id.tvWeatherDetailsCondition)
        tvTemp = findViewById(R.id.tvWeatherDetailsTemp)
        tvHighLow = findViewById(R.id.tvWeatherDetailsHighLow)
        tvFeelsLike = findViewById(R.id.tvWeatherDetailsFeelsLike)
        tvHumidity = findViewById(R.id.tvWeatherDetailsHumidity)
        tvWind = findViewById(R.id.tvWeatherDetailsWind)
        tvGust = findViewById(R.id.tvWeatherDetailsGust)
        tvPrecip = findViewById(R.id.tvWeatherDetailsPrecip)
        tvCloud = findViewById(R.id.tvWeatherDetailsCloud)
        tvSun = findViewById(R.id.tvWeatherDetailsSun)
        forecastStripContainer = findViewById(R.id.forecastStripContainer)
        tvUpdated = findViewById(R.id.tvWeatherDetailsUpdated)
        tvCredit = findViewById(R.id.tvWeatherDetailsCredit)
        btnChangeCity = findViewById(R.id.btnWeatherDetailsChangeCity)
        btnRefresh = findViewById(R.id.btnWeatherDetailsRefresh)
        btnClose = findViewById(R.id.btnWeatherDetailsClose)

        setOnClickListener { hide() }
        btnClose.setOnClickListener { hide() }
        btnChangeCity.setOnClickListener { onChangeCity?.invoke() }
        btnRefresh.setOnClickListener { onRefresh?.invoke() }

        val backHandler = OnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_UP) return@OnKeyListener false
            if (keyCode == KeyEvent.KEYCODE_BACK) {
                hide()
                true
            } else {
                false
            }
        }
        btnClose.setOnKeyListener(backHandler)
        btnChangeCity.setOnKeyListener(backHandler)
        btnRefresh.setOnKeyListener(backHandler)
        setOnKeyListener(backHandler)
    }

    fun setOnDismissListener(listener: (() -> Unit)?) {
        onDismiss = listener
    }

    fun setOnChangeCityListener(listener: (() -> Unit)?) {
        onChangeCity = listener
    }

    fun setOnRefreshListener(listener: (() -> Unit)?) {
        onRefresh = listener
    }

    fun showLoading() {
        ensureInflated()
        visibility = VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(180).start()
        tvCity.text = context.getString(R.string.loading)
        tvCondition.text = ""
        tvTemp.text = "--°"
        tvHighLow.isVisible = false
        tvFeelsLike.text = ""
        tvHumidity.text = ""
        tvWind.text = ""
        tvGust.text = ""
        tvPrecip.text = ""
        tvCloud.text = ""
        tvSun.isVisible = false
        forecastStripContainer.isVisible = false
        tvUpdated.text = ""
        tvCredit.isVisible = false
        post { btnClose.requestFocus() }
    }

    fun showError(message: String) {
        ensureInflated()
        if (!isVisible) {
            visibility = VISIBLE
            alpha = 0f
            animate().alpha(1f).setDuration(180).start()
        }
        tvCity.text = context.getString(R.string.weather_city_unavailable)
        tvCondition.text = message
        tvTemp.text = "--°"
        tvHighLow.isVisible = false
        tvSun.isVisible = false
        forecastStripContainer.isVisible = false
        post { btnRefresh.requestFocus() }
    }

    fun show(data: WeatherService.WeatherData) {
        ensureInflated()
        visibility = VISIBLE
        alpha = 0f
        animate().alpha(1f).setDuration(180).start()
        update(data)
        post { btnClose.requestFocus() }
    }

    fun update(data: WeatherService.WeatherData) {
        if (!inflated) return
        tvCity.text = data.regionLabel.ifBlank { data.cityName }
            .ifBlank { context.getString(R.string.weather_city_unavailable) }
        tvCondition.text = data.condition
        tvTemp.text = String.format(Locale.ROOT, "%d°", data.temperature)
        ivIcon.setImageResource(resolveWeatherIcon(data.conditionCode, data.isDay))

        if (data.tempMax != null && data.tempMin != null) {
            tvHighLow.isVisible = true
            tvHighLow.text = context.getString(
                R.string.weather_details_high_low_format,
                data.tempMax,
                data.tempMin
            )
        } else {
            tvHighLow.isVisible = false
        }

        tvFeelsLike.text = context.getString(R.string.weather_details_feels_like_format, data.feelsLike)
        tvHumidity.text = context.getString(R.string.weather_details_humidity_format, data.humidity)
        tvWind.text = context.getString(R.string.weather_details_wind_format, data.windSpeed, data.windDegree)
        tvGust.text = context.getString(R.string.weather_details_gust_format, data.gustSpeed)
        tvPrecip.text = context.getString(R.string.weather_details_precip_format, data.precipMm)
        tvCloud.text = context.getString(R.string.weather_details_cloud_format, data.cloud)

        if (data.sunriseEpochMs != null && data.sunsetEpochMs != null) {
            val timeFmt = SimpleDateFormat("HH:mm", Locale.ROOT).apply {
                if (data.timezone.isNotBlank()) {
                    timeZone = TimeZone.getTimeZone(data.timezone)
                }
            }
            tvSun.isVisible = true
            tvSun.text = context.getString(
                R.string.weather_details_sun_format,
                timeFmt.format(Date(data.sunriseEpochMs)),
                timeFmt.format(Date(data.sunsetEpochMs))
            )
        } else {
            tvSun.isVisible = false
        }

        renderForecast(data.forecast, data.timezone)

        val updatedRel = formatRelativeUpdateTime(data.lastUpdatedEpochMs)
        tvUpdated.text = if (updatedRel.isNotEmpty()) {
            context.getString(R.string.weather_details_updated_format, updatedRel)
        } else ""

        if (!data.providerCredit.isNullOrBlank()) {
            tvCredit.isVisible = true
            tvCredit.text = data.providerCredit
        } else {
            tvCredit.isVisible = false
        }
    }

    private fun renderForecast(forecast: List<WeatherService.DailyForecast>, timeZoneId: String) {
        forecastStripContainer.removeAllViews()
        if (forecast.isEmpty()) {
            forecastStripContainer.isVisible = false
            return
        }
        forecastStripContainer.isVisible = true
        val localizedConfig = DisplayScale.localized(context).resources.configuration
        val displayLocale = if (localizedConfig.locales.size() > 0) localizedConfig.locales[0] else Locale.getDefault()
        val dayFormat = SimpleDateFormat("EEE", displayLocale).apply {
            if (timeZoneId.isNotBlank()) {
                timeZone = TimeZone.getTimeZone(timeZoneId)
            }
        }
        val boldFont = ResourcesCompat.getFont(context, R.font.ui_body_bold)
        val density = resources.displayMetrics.density
        val pad = (6 * density).toInt()
        val gap = (6 * density).toInt()

        val themed = context as? BaseThemedActivity
        val accentColor = themed?.themeManager?.currentAccentColor?.value
            ?: ContextCompat.getColor(context, R.color.liquid_accent_primary)
        val appearance = themed?.themeManager?.appearance?.value ?: ClassicAppearance.LIVING

        forecast.take(5).forEachIndexed { index, day ->
            val tile = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = FocusStyleHelper.createCardSurface(context, accentColor, appearance)
                setPadding(pad, pad, pad, pad)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (index > 0) marginStart = gap
                }
            }

            val tvDay = TextView(context).apply {
                text = if (day.dateEpoch > 0L) dayFormat.format(Date(day.dateEpoch)) else ""
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 11f
                if (boldFont != null) typeface = boldFont
                gravity = Gravity.CENTER
            }
            val iv = ImageView(context).apply {
                setImageResource(resolveWeatherIcon(day.conditionCode, isDay = true))
                layoutParams = LinearLayout.LayoutParams((22 * density).toInt(), (22 * density).toInt()).apply {
                    topMargin = (4 * density).toInt()
                    bottomMargin = (4 * density).toInt()
                }
            }
            val tvTemps = TextView(context).apply {
                text = String.format(Locale.ROOT, "%d° / %d°", day.maxTemp, day.minTemp)
                setTextColor(Color.WHITE)
                textSize = 11f
                gravity = Gravity.CENTER
            }

            tile.addView(tvDay)
            tile.addView(iv)
            tile.addView(tvTemps)
            forecastStripContainer.addView(tile)
        }
    }

    private fun resolveWeatherIcon(conditionCode: Int, isDay: Boolean): Int {
        return when (conditionCode) {
            1000 -> if (isDay) R.drawable.ic_weather_sunny else R.drawable.ic_weather_clear_night
            1003 -> R.drawable.ic_weather_partly_cloudy
            1006, 1009 -> R.drawable.ic_weather_cloudy
            1030, 1135, 1147 -> R.drawable.ic_weather_foggy
            1087, 1273, 1276, 1279, 1282 -> R.drawable.ic_weather_thunderstorm
            1066, 1069, 1072, 1114, 1117, 1204, 1207, 1210, 1213, 1216, 1219, 1222, 1225,
            1237, 1255, 1258, 1261, 1264 -> R.drawable.ic_weather_snow
            else -> R.drawable.ic_weather_rainy
        }
    }

    fun hide() {
        if (!isVisible) return
        animate()
            .alpha(0f)
            .setDuration(160)
            .withEndAction {
                visibility = GONE
                onDismiss?.invoke()
            }
            .start()
    }

    private fun formatRelativeUpdateTime(updatedAtEpochMs: Long): CharSequence {
        if (updatedAtEpochMs <= 0L) return ""
        return DateUtils.getRelativeTimeSpanString(
            updatedAtEpochMs,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE
        )
    }
}
