package com.mo.moplayer.data.weather

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mo.moplayer.R
import com.mo.moplayer.data.location.IpLocationService
import com.mo.moplayer.util.DevicePerformance
import com.mo.moplayer.util.DisplayScale
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import javax.inject.Singleton

private val Context.weatherDataStore: DataStore<Preferences> by preferencesDataStore(name = "weather_settings")

/**
 * Weather Service combining the public website proxy (`/api/weather`) with exact-coordinate
 * Open-Meteo forecasts (5-day forecast, sunrise/sunset, WMO weather codes, and offline cache).
 */
@Singleton
class WeatherService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val locationService: IpLocationService
) {
    companion object {
        private const val TAG = "WeatherService"
        private val CACHED_TEMP_PREF = stringPreferencesKey("cached_temperature")
        private val CACHED_TEMP_MIN_PREF = intPreferencesKey("cached_temp_min")
        private val CACHED_TEMP_MAX_PREF = intPreferencesKey("cached_temp_max")
        private val CACHED_CONDITION_PREF = stringPreferencesKey("cached_condition")
        private val CACHED_CONDITION_CODE_PREF = intPreferencesKey("cached_condition_code")
        private val CACHED_ICON_PREF = stringPreferencesKey("cached_icon")
        private val CACHED_CITY_PREF = stringPreferencesKey("cached_city")
        private val CACHED_REGION_LABEL_PREF = stringPreferencesKey("cached_region_label")
        private val CACHED_TIMEZONE_PREF = stringPreferencesKey("cached_timezone")
        private val CACHED_WMO_CODE_PREF = intPreferencesKey("cached_wmo_code")
        private val CACHED_LAT_PREF = doublePreferencesKey("cached_lat")
        private val CACHED_LON_PREF = doublePreferencesKey("cached_lon")
        private val CACHED_IS_MANUAL_PREF = booleanPreferencesKey("cached_is_manual")
        private val CACHED_FEELS_LIKE_PREF = stringPreferencesKey("cached_feels_like")
        private val CACHED_HUMIDITY_PREF = stringPreferencesKey("cached_humidity")
        private val CACHED_WIND_SPEED_PREF = stringPreferencesKey("cached_wind_speed")
        private val CACHED_WIND_DEGREE_PREF = intPreferencesKey("cached_wind_degree")
        private val CACHED_GUST_SPEED_PREF = stringPreferencesKey("cached_gust_kph")
        private val CACHED_PRECIP_MM_PREF = stringPreferencesKey("cached_precip_mm")
        private val CACHED_CLOUD_PREF = intPreferencesKey("cached_cloud")
        private val CACHED_IS_DAY_PREF = booleanPreferencesKey("cached_is_day")
        private val CACHED_SUNRISE_PREF = longPreferencesKey("cached_sunrise_ms")
        private val CACHED_SUNSET_PREF = longPreferencesKey("cached_sunset_ms")
        private val CACHED_FORECAST_JSON_PREF = stringPreferencesKey("cached_forecast_json")
        private val CACHED_PROVIDER_CREDIT_PREF = stringPreferencesKey("cached_provider_credit")
        private val LAST_UPDATE_PREF = stringPreferencesKey("weather_last_update")
        private val WEATHER_ENABLED_PREF = booleanPreferencesKey("weather_enabled")
        private val WEATHER_EFFECTS_QUALITY_PREF = intPreferencesKey("weather_effects_quality")
        private val WEATHER_REDUCE_MOTION_PREF = booleanPreferencesKey("weather_reduce_motion")
        private val WEATHER_DISABLE_LIGHTNING_PREF = booleanPreferencesKey("weather_disable_lightning")

        // Weather effect quality: 0=Off, 1=Low, 2=Balanced, 3=High, 4=Auto
        const val EFFECT_QUALITY_OFF = 0
        const val EFFECT_QUALITY_LOW = 1
        const val EFFECT_QUALITY_MEDIUM = 2
        const val EFFECT_QUALITY_HIGH = 3
        const val EFFECT_QUALITY_AUTO = 4

        // Hidden debug overrides (for UI/FX testing)
        private val DEBUG_ENABLED_PREF = booleanPreferencesKey("weather_debug_enabled")
        private val DEBUG_CATEGORY_PREF = stringPreferencesKey("weather_debug_category")
        private val DEBUG_IS_DAY_PREF = booleanPreferencesKey("weather_debug_is_day")
        private val DEBUG_TEMP_PREF = intPreferencesKey("weather_debug_temp")
        private val DEBUG_FEELS_LIKE_PREF = intPreferencesKey("weather_debug_feels_like")
        private val DEBUG_HUMIDITY_PREF = intPreferencesKey("weather_debug_humidity")
        private val DEBUG_WIND_SPEED_PREF = doublePreferencesKey("weather_debug_wind_kph")
        private val DEBUG_WIND_DEGREE_PREF = intPreferencesKey("weather_debug_wind_degree")
        private val DEBUG_GUST_SPEED_PREF = doublePreferencesKey("weather_debug_gust_kph")
        private val DEBUG_PRECIP_MM_PREF = doublePreferencesKey("weather_debug_precip_mm")
        private val DEBUG_CLOUD_PREF = intPreferencesKey("weather_debug_cloud")
        private val DEBUG_CITY_PREF = stringPreferencesKey("weather_debug_city")
        private val DEBUG_CONDITION_PREF = stringPreferencesKey("weather_debug_condition")
        private val DEBUG_CONDITION_CODE_PREF = intPreferencesKey("weather_debug_condition_code")
        private val DEBUG_LAST_UPDATED_PREF = stringPreferencesKey("weather_debug_last_update")

        private const val OPEN_METEO_FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
        private const val OPEN_METEO_ATTRIBUTION = "Weather data by Open-Meteo.com"
        private const val CACHE_EXPIRATION_MS = 30 * 60 * 1000L
        private const val CONNECT_TIMEOUT_MS = 8_000
        private const val READ_TIMEOUT_MS = 8_000
    }

    val weatherEnabled: Flow<Boolean> = context.weatherDataStore.data.map { prefs ->
        prefs[WEATHER_ENABLED_PREF] ?: true
    }

    val weatherEffectsQuality: Flow<Int> = context.weatherDataStore.data.map { prefs ->
        prefs[WEATHER_EFFECTS_QUALITY_PREF] ?: EFFECT_QUALITY_AUTO
    }

    val weatherReduceMotion: Flow<Boolean> = context.weatherDataStore.data.map { prefs ->
        prefs[WEATHER_REDUCE_MOTION_PREF] ?: false
    }

    val weatherDisableLightning: Flow<Boolean> = context.weatherDataStore.data.map { prefs ->
        prefs[WEATHER_DISABLE_LIGHTNING_PREF] ?: false
    }

    fun resolveEffectiveQuality(configuredQuality: Int): Int {
        return if (configuredQuality == EFFECT_QUALITY_AUTO) {
            when (DevicePerformance.tier(context)) {
                DevicePerformance.Tier.LOW -> EFFECT_QUALITY_LOW
                DevicePerformance.Tier.MEDIUM -> EFFECT_QUALITY_MEDIUM
                DevicePerformance.Tier.HIGH -> EFFECT_QUALITY_HIGH
            }
        } else {
            configuredQuality.coerceIn(EFFECT_QUALITY_OFF, EFFECT_QUALITY_HIGH)
        }
    }

    val cachedWeather: Flow<WeatherData?> = context.weatherDataStore.data.map { prefs ->
        if (prefs[DEBUG_ENABLED_PREF] == true) {
            return@map buildDebugWeatherFromPrefs(prefs)
        }

        val temp = prefs[CACHED_TEMP_PREF]
        val condition = prefs[CACHED_CONDITION_PREF]
        val icon = prefs[CACHED_ICON_PREF]

        if (temp != null && condition != null) {
            val cachedConditionCode = prefs[CACHED_CONDITION_CODE_PREF]
            val resolvedCode = cachedConditionCode ?: getConditionCode(icon ?: "")
            val cachedWmoCode = prefs[CACHED_WMO_CODE_PREF]
            val localizedCondition = cachedWmoCode?.let { wmoDescription(it) }
                ?: localizedDescriptionForCode(resolvedCode).ifBlank { condition }
            val forecast = parseForecastJson(prefs[CACHED_FORECAST_JSON_PREF]).map { day ->
                val dayCondition = day.wmoCode?.let { wmoDescription(it) }
                    ?: localizedDescriptionForCode(day.conditionCode).ifBlank { day.conditionText }
                day.copy(conditionText = dayCondition)
            }
            WeatherData(
                temperature = temp.toIntOrNull() ?: 0,
                feelsLike = prefs[CACHED_FEELS_LIKE_PREF]?.toIntOrNull() ?: 0,
                condition = localizedCondition,
                conditionCode = resolvedCode,
                icon = icon ?: "",
                cityName = prefs[CACHED_CITY_PREF] ?: "",
                regionLabel = prefs[CACHED_REGION_LABEL_PREF] ?: (prefs[CACHED_CITY_PREF] ?: ""),
                timezone = prefs[CACHED_TIMEZONE_PREF] ?: "",
                wmoCode = cachedWmoCode,
                humidity = prefs[CACHED_HUMIDITY_PREF]?.toIntOrNull() ?: 0,
                windSpeed = prefs[CACHED_WIND_SPEED_PREF]?.toDoubleOrNull() ?: 0.0,
                windDegree = prefs[CACHED_WIND_DEGREE_PREF] ?: 0,
                gustSpeed = prefs[CACHED_GUST_SPEED_PREF]?.toDoubleOrNull() ?: 0.0,
                precipMm = prefs[CACHED_PRECIP_MM_PREF]?.toDoubleOrNull() ?: 0.0,
                cloud = prefs[CACHED_CLOUD_PREF] ?: 0,
                isDay = prefs[CACHED_IS_DAY_PREF] ?: true,
                lastUpdatedEpochMs = prefs[LAST_UPDATE_PREF]?.toLongOrNull() ?: 0L,
                forecast = forecast,
                tempMin = prefs[CACHED_TEMP_MIN_PREF],
                tempMax = prefs[CACHED_TEMP_MAX_PREF],
                sunriseEpochMs = prefs[CACHED_SUNRISE_PREF],
                sunsetEpochMs = prefs[CACHED_SUNSET_PREF],
                providerCredit = prefs[CACHED_PROVIDER_CREDIT_PREF]
            )
        } else {
            null
        }
    }

    val weatherDebugEnabled: Flow<Boolean> = context.weatherDataStore.data.map { prefs ->
        prefs[DEBUG_ENABLED_PREF] ?: false
    }

    suspend fun setWeatherEnabled(enabled: Boolean) {
        context.weatherDataStore.edit { prefs ->
            prefs[WEATHER_ENABLED_PREF] = enabled
        }
    }

    suspend fun setWeatherEffectsQuality(quality: Int) {
        context.weatherDataStore.edit { prefs ->
            prefs[WEATHER_EFFECTS_QUALITY_PREF] = quality.coerceIn(EFFECT_QUALITY_OFF, EFFECT_QUALITY_AUTO)
        }
    }

    suspend fun setWeatherReduceMotion(enabled: Boolean) {
        context.weatherDataStore.edit { prefs ->
            prefs[WEATHER_REDUCE_MOTION_PREF] = enabled
        }
    }

    suspend fun setWeatherDisableLightning(enabled: Boolean) {
        context.weatherDataStore.edit { prefs ->
            prefs[WEATHER_DISABLE_LIGHTNING_PREF] = enabled
        }
    }

    suspend fun setWeatherDebugEnabled(enabled: Boolean) {
        context.weatherDataStore.edit { prefs ->
            prefs[DEBUG_ENABLED_PREF] = enabled
            if (enabled && prefs[DEBUG_LAST_UPDATED_PREF].isNullOrEmpty()) {
                prefs[DEBUG_LAST_UPDATED_PREF] = System.currentTimeMillis().toString()
            }
        }
    }

    data class WeatherDebugOverride(
        val category: WeatherCategory,
        val isDay: Boolean,
        val temperature: Int,
        val feelsLike: Int,
        val humidity: Int,
        val windSpeedKph: Double,
        val windDegree: Int,
        val gustSpeedKph: Double,
        val precipMm: Double,
        val cloud: Int
    )

    suspend fun applyWeatherDebugOverride(override: WeatherDebugOverride) {
        context.weatherDataStore.edit { prefs ->
            prefs[DEBUG_ENABLED_PREF] = true
            prefs[DEBUG_CATEGORY_PREF] = override.category.name
            prefs[DEBUG_IS_DAY_PREF] = override.isDay
            prefs[DEBUG_TEMP_PREF] = override.temperature
            prefs[DEBUG_FEELS_LIKE_PREF] = override.feelsLike
            prefs[DEBUG_HUMIDITY_PREF] = override.humidity
            prefs[DEBUG_WIND_SPEED_PREF] = override.windSpeedKph
            prefs[DEBUG_WIND_DEGREE_PREF] = override.windDegree
            prefs[DEBUG_GUST_SPEED_PREF] = override.gustSpeedKph
            prefs[DEBUG_PRECIP_MM_PREF] = override.precipMm
            prefs[DEBUG_CLOUD_PREF] = override.cloud

            val preset = presetForCategory(override.category)
            prefs[DEBUG_CITY_PREF] = "Weather Lab"
            prefs[DEBUG_CONDITION_PREF] = preset.conditionText
            prefs[DEBUG_CONDITION_CODE_PREF] = preset.conditionCode
            prefs[DEBUG_LAST_UPDATED_PREF] = System.currentTimeMillis().toString()
        }
    }

    suspend fun clearWeatherDebugOverride() {
        context.weatherDataStore.edit { prefs ->
            prefs[DEBUG_ENABLED_PREF] = false
            prefs.remove(DEBUG_CATEGORY_PREF)
            prefs.remove(DEBUG_IS_DAY_PREF)
            prefs.remove(DEBUG_TEMP_PREF)
            prefs.remove(DEBUG_FEELS_LIKE_PREF)
            prefs.remove(DEBUG_HUMIDITY_PREF)
            prefs.remove(DEBUG_WIND_SPEED_PREF)
            prefs.remove(DEBUG_WIND_DEGREE_PREF)
            prefs.remove(DEBUG_GUST_SPEED_PREF)
            prefs.remove(DEBUG_PRECIP_MM_PREF)
            prefs.remove(DEBUG_CLOUD_PREF)
            prefs.remove(DEBUG_CITY_PREF)
            prefs.remove(DEBUG_CONDITION_PREF)
            prefs.remove(DEBUG_CONDITION_CODE_PREF)
            prefs.remove(DEBUG_LAST_UPDATED_PREF)
        }
    }

    /**
     * Fetch weather for the active location (manual city or auto IP), combining website proxy +
     * exact-coordinate Open-Meteo forecast & sunrise/sunset telemetry.
     */
    suspend fun fetchWeather(forceRefresh: Boolean = false): Result<WeatherData> = withContext(Dispatchers.IO) {
        try {
            val debugEnabled = weatherDebugEnabled.first()
            if (debugEnabled) {
                if (forceRefresh) {
                    context.weatherDataStore.edit { prefs ->
                        prefs[DEBUG_LAST_UPDATED_PREF] = System.currentTimeMillis().toString()
                    }
                }
                val prefs = context.weatherDataStore.data.first()
                return@withContext Result.success(buildDebugWeatherFromPrefs(prefs))
            }

            val enabled = weatherEnabled.first()
            if (!enabled) {
                return@withContext Result.failure(Exception("Weather is disabled"))
            }

            val location = locationService.fetchLocation(forceRefresh).getOrNull()
                ?: run {
                    val cached = cachedWeather.first()
                    if (cached != null) return@withContext Result.success(cached)
                    return@withContext Result.failure(Exception("Location not available"))
                }

            if (!forceRefresh) {
                val prefs = context.weatherDataStore.data.first()
                val lastUpdate = prefs[LAST_UPDATE_PREF]?.toLongOrNull() ?: 0L
                val now = System.currentTimeMillis()
                val sameLocation = isCachedLocationMatch(prefs, location)
                if (sameLocation && now - lastUpdate < CACHE_EXPIRATION_MS) {
                    val cached = cachedWeather.first()
                    if (cached != null) {
                        return@withContext Result.success(cached)
                    }
                }
            }

            val openMeteoWeather = runCatching { fetchOpenMeteoForecast(location) }.getOrNull()
            val merged = when {
                openMeteoWeather != null -> openMeteoWeather
                else -> runCatching { fetchProxyCurrent(location) }.getOrNull()
                    ?: throw IllegalStateException("Weather providers unavailable")
            }

            persistWeather(merged, location)
            Result.success(merged)
        } catch (e: Exception) {
            Log.w(TAG, "Weather refresh failed, using cached data when available: ${e.message}")
            val cached = cachedWeather.first()
            if (cached != null) return@withContext Result.success(cached)
            Result.failure(e)
        }
    }

    private fun isCachedLocationMatch(prefs: Preferences, location: IpLocationService.LocationData): Boolean {
        val cachedCity = prefs[CACHED_CITY_PREF] ?: return false
        if (!cachedCity.equals(location.city, ignoreCase = true)) return false
        val cachedManual = prefs[CACHED_IS_MANUAL_PREF]
        if (cachedManual != null && cachedManual != location.isManual) return false
        val cachedLat = prefs[CACHED_LAT_PREF] ?: return false
        val cachedLon = prefs[CACHED_LON_PREF] ?: return false
        return kotlin.math.abs(cachedLat - location.latitude) < 0.08 &&
            kotlin.math.abs(cachedLon - location.longitude) < 0.08
    }

    private suspend fun persistWeather(weatherData: WeatherData, location: IpLocationService.LocationData) {
        val forecastJson = serializeForecastJson(weatherData.forecast)
        context.weatherDataStore.edit { prefs ->
            prefs[CACHED_TEMP_PREF] = weatherData.temperature.toString()
            prefs[CACHED_FEELS_LIKE_PREF] = weatherData.feelsLike.toString()
            prefs[CACHED_CONDITION_PREF] = weatherData.condition
            prefs[CACHED_CONDITION_CODE_PREF] = weatherData.conditionCode
            prefs[CACHED_ICON_PREF] = weatherData.icon
            prefs[CACHED_CITY_PREF] = weatherData.cityName
            prefs[CACHED_REGION_LABEL_PREF] = weatherData.regionLabel.ifBlank { location.getDisplayName() }
            prefs[CACHED_TIMEZONE_PREF] = weatherData.timezone.ifBlank { location.timezone }
            prefs[CACHED_LAT_PREF] = location.latitude
            prefs[CACHED_LON_PREF] = location.longitude
            prefs[CACHED_IS_MANUAL_PREF] = location.isManual
            if (weatherData.wmoCode != null) prefs[CACHED_WMO_CODE_PREF] = weatherData.wmoCode else prefs.remove(CACHED_WMO_CODE_PREF)
            prefs[CACHED_HUMIDITY_PREF] = weatherData.humidity.toString()
            prefs[CACHED_WIND_SPEED_PREF] = weatherData.windSpeed.toString()
            prefs[CACHED_WIND_DEGREE_PREF] = weatherData.windDegree
            prefs[CACHED_GUST_SPEED_PREF] = weatherData.gustSpeed.toString()
            prefs[CACHED_PRECIP_MM_PREF] = weatherData.precipMm.toString()
            prefs[CACHED_CLOUD_PREF] = weatherData.cloud
            prefs[CACHED_IS_DAY_PREF] = weatherData.isDay
            prefs[LAST_UPDATE_PREF] = weatherData.lastUpdatedEpochMs.toString()
            prefs[CACHED_FORECAST_JSON_PREF] = forecastJson
            if (weatherData.tempMin != null) prefs[CACHED_TEMP_MIN_PREF] = weatherData.tempMin else prefs.remove(CACHED_TEMP_MIN_PREF)
            if (weatherData.tempMax != null) prefs[CACHED_TEMP_MAX_PREF] = weatherData.tempMax else prefs.remove(CACHED_TEMP_MAX_PREF)
            if (weatherData.sunriseEpochMs != null) prefs[CACHED_SUNRISE_PREF] = weatherData.sunriseEpochMs else prefs.remove(CACHED_SUNRISE_PREF)
            if (weatherData.sunsetEpochMs != null) prefs[CACHED_SUNSET_PREF] = weatherData.sunsetEpochMs else prefs.remove(CACHED_SUNSET_PREF)
            if (!weatherData.providerCredit.isNullOrBlank()) {
                prefs[CACHED_PROVIDER_CREDIT_PREF] = weatherData.providerCredit
            } else {
                prefs.remove(CACHED_PROVIDER_CREDIT_PREF)
            }
        }
    }

    private fun fetchProxyCurrent(location: IpLocationService.LocationData): WeatherData? {
        val cleanCity = location.city.trim()
        if (cleanCity.isBlank()) return null
        val response = fetchWeatherProxyJson("?city=${URLEncoder.encode(cleanCity, "UTF-8")}")
        val json = JSONObject(response)
        if (json.has("error")) return null
        val code = json.optInt("condition_code", getConditionCode(json.optString("icon", "")))
        return WeatherData(
            temperature = json.optDouble("temp_c", 0.0).toInt(),
            feelsLike = json.optDouble("feelslike_c", 0.0).toInt(),
            condition = localizedDescriptionForCode(code).ifBlank { json.optString("condition", "Weather unavailable") },
            conditionCode = code,
            icon = json.optString("icon", ""),
            cityName = json.optString("city", cleanCity).ifBlank { cleanCity },
            regionLabel = location.getDisplayName(),
            timezone = location.timezone,
            humidity = json.optInt("humidity", 0),
            windSpeed = json.optDouble("wind_kph", 0.0),
            windDegree = json.optInt("wind_degree", 0),
            gustSpeed = json.optDouble("gust_kph", 0.0),
            precipMm = json.optDouble("precip_mm", 0.0),
            cloud = json.optInt("cloud", 0),
            isDay = json.optInt("is_day", 1) == 1,
            lastUpdatedEpochMs = System.currentTimeMillis()
        )
    }

    private fun fetchOpenMeteoForecast(location: IpLocationService.LocationData): WeatherData {
        val url = String.format(
            Locale.US,
            "%s?latitude=%.4f&longitude=%.4f&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,cloud_cover,wind_speed_10m,wind_direction_10m,wind_gusts_10m&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset&timezone=auto&forecast_days=5",
            OPEN_METEO_FORECAST_URL,
            location.latitude,
            location.longitude
        )
        val body = httpGet(url)
        val json = JSONObject(body)
        val tzId = json.optString("timezone", location.timezone).ifBlank { TimeZone.getDefault().id }
        val tz = TimeZone.getTimeZone(tzId)

        val current = json.getJSONObject("current")
        val wmoCode = current.optInt("weather_code", 0)
        val mappedCode = mapWmoToConditionCode(wmoCode)
        val isDay = current.optInt("is_day", 1) == 1

        val daily = json.optJSONObject("daily")
        val forecast = mutableListOf<DailyForecast>()
        var todayMin: Int? = null
        var todayMax: Int? = null
        var sunriseMs: Long? = null
        var sunsetMs: Long? = null

        if (daily != null) {
            val dates = daily.optJSONArray("time")
            val codes = daily.optJSONArray("weather_code")
            val maxTemps = daily.optJSONArray("temperature_2m_max")
            val minTemps = daily.optJSONArray("temperature_2m_min")
            val sunrises = daily.optJSONArray("sunrise")
            val sunsets = daily.optJSONArray("sunset")

            val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }
            val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply { timeZone = tz }

            if (sunrises != null && sunrises.length() > 0) {
                sunriseMs = runCatching { dateTimeFmt.parse(sunrises.optString(0))?.time }.getOrNull()
            }
            if (sunsets != null && sunsets.length() > 0) {
                sunsetMs = runCatching { dateTimeFmt.parse(sunsets.optString(0))?.time }.getOrNull()
            }

            val count = dates?.length() ?: 0
            for (i in 0 until count) {
                val epoch = runCatching { dateFmt.parse(dates!!.optString(i))?.time ?: 0L }.getOrDefault(0L)
                val dayWmo = codes?.optInt(i, 0) ?: 0
                val dayCode = mapWmoToConditionCode(dayWmo)
                val maxT = maxTemps?.optDouble(i, 0.0)?.toInt() ?: 0
                val minT = minTemps?.optDouble(i, 0.0)?.toInt() ?: 0
                if (i == 0) {
                    todayMax = maxT
                    todayMin = minT
                }
                forecast += DailyForecast(
                    dateEpoch = epoch,
                    maxTemp = maxT,
                    minTemp = minT,
                    conditionText = wmoDescription(dayWmo),
                    conditionCode = dayCode,
                    icon = "",
                    wmoCode = dayWmo
                )
            }
        }

        return WeatherData(
            temperature = current.optDouble("temperature_2m", 0.0).toInt(),
            feelsLike = current.optDouble("apparent_temperature", 0.0).toInt(),
            condition = wmoDescription(wmoCode),
            conditionCode = mappedCode,
            icon = "",
            cityName = location.city,
            regionLabel = location.getDisplayName(),
            timezone = tzId,
            wmoCode = wmoCode,
            humidity = current.optInt("relative_humidity_2m", 0),
            windSpeed = current.optDouble("wind_speed_10m", 0.0),
            windDegree = current.optInt("wind_direction_10m", 0),
            gustSpeed = current.optDouble("wind_gusts_10m", 0.0),
            precipMm = current.optDouble("precipitation", 0.0),
            cloud = current.optInt("cloud_cover", 0),
            isDay = isDay,
            lastUpdatedEpochMs = System.currentTimeMillis(),
            forecast = forecast,
            tempMin = todayMin,
            tempMax = todayMax,
            sunriseEpochMs = sunriseMs,
            sunsetEpochMs = sunsetMs,
            providerCredit = OPEN_METEO_ATTRIBUTION
        )
    }

    private fun mapWmoToConditionCode(wmo: Int): Int {
        return when (wmo) {
            0 -> 1000 // Clear
            1, 2 -> 1003 // Partly cloudy
            3 -> 1009 // Overcast
            45, 48 -> 1135 // Fog
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> 1183 // Rain
            71, 73, 75, 77, 85, 86 -> 1210 // Snow
            95, 96, 99 -> 1276 // Thunderstorm
            else -> 1006
        }
    }

    private fun wmoDescription(wmo: Int): String {
        val localized = DisplayScale.localized(context)
        val resId = when (wmo) {
            0 -> R.string.weather_cond_clear
            1, 2 -> R.string.weather_cond_partly_cloudy
            3 -> R.string.weather_cond_cloudy
            45, 48 -> R.string.weather_cond_fog
            51, 53, 55, 56, 57 -> R.string.weather_cond_drizzle
            61, 63, 66, 80, 81 -> R.string.weather_cond_rain
            65, 67, 82 -> R.string.weather_cond_heavy_rain
            71, 73, 75, 77, 85, 86 -> R.string.weather_cond_snow
            95, 96, 99 -> R.string.weather_cond_storm
            else -> R.string.weather_cond_cloudy
        }
        return localized.getString(resId)
    }

    private fun localizedDescriptionForCode(conditionCode: Int): String {
        val localized = DisplayScale.localized(context)
        val resId = when (getWeatherCategory(conditionCode)) {
            WeatherCategory.CLEAR -> R.string.weather_cond_clear
            WeatherCategory.CLOUDY -> if (conditionCode == 1003) R.string.weather_cond_partly_cloudy else R.string.weather_cond_cloudy
            WeatherCategory.FOGGY -> R.string.weather_cond_fog
            WeatherCategory.RAINY -> R.string.weather_cond_rain
            WeatherCategory.SNOWY -> R.string.weather_cond_snow
            WeatherCategory.STORMY -> R.string.weather_cond_storm
        }
        return localized.getString(resId)
    }

    private fun serializeForecastJson(forecast: List<DailyForecast>): String {
        val arr = JSONArray()
        forecast.forEach { day ->
            arr.put(
                JSONObject().apply {
                    put("dateEpoch", day.dateEpoch)
                    put("maxTemp", day.maxTemp)
                    put("minTemp", day.minTemp)
                    put("conditionText", day.conditionText)
                    put("conditionCode", day.conditionCode)
                    put("icon", day.icon)
                    if (day.wmoCode != null) put("wmoCode", day.wmoCode)
                }
            )
        }
        return arr.toString()
    }

    private fun parseForecastJson(raw: String?): List<DailyForecast> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    add(
                        DailyForecast(
                            dateEpoch = obj.optLong("dateEpoch", 0L),
                            maxTemp = obj.optInt("maxTemp", 0),
                            minTemp = obj.optInt("minTemp", 0),
                            conditionText = obj.optString("conditionText", ""),
                            conditionCode = obj.optInt("conditionCode", 1000),
                            icon = obj.optString("icon", ""),
                            wmoCode = if (obj.has("wmoCode")) obj.optInt("wmoCode") else null
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw java.io.IOException("HTTP $code")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchWeatherProxyJson(queryString: String): String {
        var lastError: Throwable? = null
        com.mo.moplayer.util.WebApiEndpoint.candidateUrls("/api/weather$queryString").forEach { url ->
            try {
                return httpGet(url)
            } catch (e: Throwable) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Weather proxy unavailable")
    }

    private fun getConditionCode(icon: String): Int {
        return when {
            icon.contains("113") -> 1000
            icon.contains("116") -> 1003
            icon.contains("119") -> 1006
            icon.contains("122") -> 1009
            icon.contains("176") || icon.contains("293") -> 1063
            icon.contains("200") || icon.contains("386") -> 1087
            icon.contains("179") || icon.contains("227") -> 1066
            icon.contains("248") || icon.contains("260") -> 1135
            else -> 1006
        }
    }

    private data class CategoryPreset(
        val conditionCode: Int,
        val conditionText: String
    )

    private fun presetForCategory(category: WeatherCategory): CategoryPreset {
        return when (category) {
            WeatherCategory.CLEAR -> CategoryPreset(conditionCode = 1000, conditionText = "Clear")
            WeatherCategory.CLOUDY -> CategoryPreset(conditionCode = 1009, conditionText = "Cloudy")
            WeatherCategory.FOGGY -> CategoryPreset(conditionCode = 1135, conditionText = "Fog")
            WeatherCategory.RAINY -> CategoryPreset(conditionCode = 1183, conditionText = "Rain")
            WeatherCategory.SNOWY -> CategoryPreset(conditionCode = 1210, conditionText = "Snow")
            WeatherCategory.STORMY -> CategoryPreset(conditionCode = 1276, conditionText = "Storm")
        }
    }

    private fun buildDebugWeatherFromPrefs(prefs: Preferences): WeatherData {
        val categoryName = prefs[DEBUG_CATEGORY_PREF]
        val isDay = prefs[DEBUG_IS_DAY_PREF] ?: true

        val category = runCatching {
            if (categoryName.isNullOrBlank()) WeatherCategory.CLEAR else WeatherCategory.valueOf(categoryName)
        }.getOrDefault(WeatherCategory.CLEAR)

        val preset = presetForCategory(category)

        val temp = prefs[DEBUG_TEMP_PREF] ?: 22
        val feelsLike = prefs[DEBUG_FEELS_LIKE_PREF] ?: temp
        val humidity = prefs[DEBUG_HUMIDITY_PREF] ?: 55
        val windSpeed = prefs[DEBUG_WIND_SPEED_PREF] ?: 8.0
        val windDegree = prefs[DEBUG_WIND_DEGREE_PREF] ?: 0
        val gust = prefs[DEBUG_GUST_SPEED_PREF] ?: windSpeed
        val precip = prefs[DEBUG_PRECIP_MM_PREF] ?: 0.0
        val cloud = prefs[DEBUG_CLOUD_PREF] ?: 0

        val conditionCode = prefs[DEBUG_CONDITION_CODE_PREF] ?: preset.conditionCode
        val conditionText = localizedDescriptionForCode(conditionCode)
        val cityName = prefs[DEBUG_CITY_PREF] ?: "Weather Lab"
        val lastUpdated = prefs[DEBUG_LAST_UPDATED_PREF]?.toLongOrNull() ?: System.currentTimeMillis()

        return WeatherData(
            temperature = temp,
            feelsLike = feelsLike,
            condition = conditionText,
            conditionCode = conditionCode,
            icon = "",
            cityName = cityName,
            humidity = humidity,
            windSpeed = windSpeed,
            windDegree = windDegree,
            gustSpeed = gust,
            precipMm = precip,
            cloud = cloud,
            isDay = isDay,
            lastUpdatedEpochMs = lastUpdated,
            tempMin = temp - 4,
            tempMax = temp + 3
        )
    }

    fun getWeatherCategory(conditionCode: Int): WeatherCategory {
        return when (conditionCode) {
            1000 -> WeatherCategory.CLEAR
            1003, 1006, 1009 -> WeatherCategory.CLOUDY
            1030, 1135, 1147 -> WeatherCategory.FOGGY
            1063, 1150, 1153, 1168, 1171, 1180, 1183, 1186, 1189, 1192, 1195, 1198, 1201,
            1240, 1243, 1246, 1249, 1252 -> WeatherCategory.RAINY
            1066, 1069, 1072, 1114, 1117, 1204, 1207, 1210, 1213, 1216, 1219, 1222, 1225,
            1237, 1255, 1258, 1261, 1264 -> WeatherCategory.SNOWY
            1087, 1273, 1276, 1279, 1282 -> WeatherCategory.STORMY
            else -> WeatherCategory.CLEAR
        }
    }

    fun getWeatherIconResource(conditionCode: Int, isDay: Boolean): Int {
        return when (getWeatherCategory(conditionCode)) {
            WeatherCategory.CLEAR -> if (isDay) R.drawable.ic_weather_sunny else R.drawable.ic_weather_clear_night
            WeatherCategory.CLOUDY -> if (conditionCode == 1003) R.drawable.ic_weather_partly_cloudy else R.drawable.ic_weather_cloudy
            WeatherCategory.FOGGY -> R.drawable.ic_weather_foggy
            WeatherCategory.RAINY -> R.drawable.ic_weather_rainy
            WeatherCategory.SNOWY -> R.drawable.ic_weather_snow
            WeatherCategory.STORMY -> R.drawable.ic_weather_thunderstorm
        }
    }

    enum class WeatherCategory {
        CLEAR,
        CLOUDY,
        FOGGY,
        RAINY,
        SNOWY,
        STORMY
    }

    data class WeatherData(
        val temperature: Int,
        val feelsLike: Int,
        val condition: String,
        val conditionCode: Int,
        val icon: String,
        val cityName: String,
        val humidity: Int,
        val windSpeed: Double,
        val windDegree: Int,
        val gustSpeed: Double,
        val precipMm: Double,
        val cloud: Int,
        val isDay: Boolean,
        val lastUpdatedEpochMs: Long,
        val forecast: List<DailyForecast> = emptyList(),
        val tempMin: Int? = null,
        val tempMax: Int? = null,
        val sunriseEpochMs: Long? = null,
        val sunsetEpochMs: Long? = null,
        val providerCredit: String? = null,
        val regionLabel: String = "",
        val timezone: String = "",
        val wmoCode: Int? = null
    )

    data class DailyForecast(
        val dateEpoch: Long,
        val maxTemp: Int,
        val minTemp: Int,
        val conditionText: String,
        val conditionCode: Int,
        val icon: String,
        val wmoCode: Int? = null
    )
}
