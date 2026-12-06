package com.mo.moplayer.data.location

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

private val Context.locationDataStore: DataStore<Preferences> by preferencesDataStore(name = "location_settings")

/**
 * Location Service supporting both automatic IP geolocation and user-selected city override.
 *
 * Uses Open-Meteo Geocoding API for city search and ipwho.is / ip-api.com for IP detection.
 */
@Singleton
class IpLocationService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    enum class LocationMode {
        AUTO_IP,
        MANUAL
    }

    data class CitySearchResult(
        val name: String,
        val country: String,
        val admin1: String,
        val latitude: Double,
        val longitude: Double,
        val timezone: String
    ) {
        fun getDisplayName(): String =
            listOf(name, admin1.takeIf { it.isNotBlank() && !it.equals(name, ignoreCase = true) }, country)
                .filterNotNull()
                .filter { it.isNotBlank() }
                .joinToString(", ")
    }

    companion object {
        private val LATITUDE_PREF = doublePreferencesKey("location_latitude")
        private val LONGITUDE_PREF = doublePreferencesKey("location_longitude")
        private val CITY_PREF = stringPreferencesKey("location_city")
        private val COUNTRY_PREF = stringPreferencesKey("location_country")
        private val REGION_PREF = stringPreferencesKey("location_region")
        private val TIMEZONE_PREF = stringPreferencesKey("location_timezone")
        private val LAST_UPDATE_PREF = stringPreferencesKey("location_last_update")

        private val LOCATION_MODE_PREF = stringPreferencesKey("location_mode")
        private val MANUAL_LAT_PREF = doublePreferencesKey("manual_location_lat")
        private val MANUAL_LON_PREF = doublePreferencesKey("manual_location_lon")
        private val MANUAL_CITY_PREF = stringPreferencesKey("manual_location_city")
        private val MANUAL_COUNTRY_PREF = stringPreferencesKey("manual_location_country")
        private val MANUAL_REGION_PREF = stringPreferencesKey("manual_location_region")
        private val MANUAL_TIMEZONE_PREF = stringPreferencesKey("manual_location_timezone")

        private const val IP_API_URL =
            "http://ip-api.com/json/?fields=status,message,country,countryCode,region,regionName,city,lat,lon,timezone"
        private const val IP_WHO_URL = "https://ipwho.is/"
        private const val IPAPI_CO_URL = "https://ipapi.co/json/"
        private const val GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search"

        private const val CACHE_EXPIRATION_MS = 24 * 60 * 60 * 1000L
        private const val CONNECT_TIMEOUT_MS = 7_000
        private const val READ_TIMEOUT_MS = 7_000
    }

    val locationMode: Flow<LocationMode> = context.locationDataStore.data.map { prefs ->
        runCatching {
            LocationMode.valueOf(prefs[LOCATION_MODE_PREF] ?: LocationMode.AUTO_IP.name)
        }.getOrDefault(LocationMode.AUTO_IP)
    }

    val locationData: Flow<LocationData?> = context.locationDataStore.data.map { prefs ->
        resolveLocationFromPrefs(prefs)
    }

    private fun resolveLocationFromPrefs(prefs: Preferences): LocationData? {
        val mode = runCatching {
            LocationMode.valueOf(prefs[LOCATION_MODE_PREF] ?: LocationMode.AUTO_IP.name)
        }.getOrDefault(LocationMode.AUTO_IP)

        if (mode == LocationMode.MANUAL) {
            val lat = prefs[MANUAL_LAT_PREF]
            val lon = prefs[MANUAL_LON_PREF]
            val city = prefs[MANUAL_CITY_PREF]
            if (lat != null && lon != null && !city.isNullOrBlank()) {
                return LocationData(
                    latitude = lat,
                    longitude = lon,
                    city = city,
                    country = prefs[MANUAL_COUNTRY_PREF] ?: "",
                    region = prefs[MANUAL_REGION_PREF] ?: "",
                    timezone = prefs[MANUAL_TIMEZONE_PREF] ?: "",
                    isManual = true
                )
            }
        }

        val lat = prefs[LATITUDE_PREF]
        val lon = prefs[LONGITUDE_PREF]
        val city = prefs[CITY_PREF]
        return if (lat != null && lon != null && !city.isNullOrBlank()) {
            LocationData(
                latitude = lat,
                longitude = lon,
                city = city,
                country = prefs[COUNTRY_PREF] ?: "",
                region = prefs[REGION_PREF] ?: "",
                timezone = prefs[TIMEZONE_PREF] ?: "",
                isManual = false
            )
        } else {
            null
        }
    }

    suspend fun setManualCity(result: CitySearchResult): LocationData {
        val saved = LocationData(
            latitude = result.latitude,
            longitude = result.longitude,
            city = result.name,
            country = result.country,
            region = result.admin1,
            timezone = result.timezone,
            isManual = true
        )
        context.locationDataStore.edit { prefs ->
            prefs[LOCATION_MODE_PREF] = LocationMode.MANUAL.name
            prefs[MANUAL_LAT_PREF] = result.latitude
            prefs[MANUAL_LON_PREF] = result.longitude
            prefs[MANUAL_CITY_PREF] = result.name
            prefs[MANUAL_COUNTRY_PREF] = result.country
            prefs[MANUAL_REGION_PREF] = result.admin1
            prefs[MANUAL_TIMEZONE_PREF] = result.timezone
        }
        return saved
    }

    suspend fun setAutoIpLocation(): Result<LocationData> {
        context.locationDataStore.edit { prefs ->
            prefs[LOCATION_MODE_PREF] = LocationMode.AUTO_IP.name
        }
        return fetchLocation(forceRefresh = true)
    }

    suspend fun searchCities(query: String, language: String = "en"): Result<List<CitySearchResult>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) {
                return@withContext Result.success(emptyList())
            }
            try {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val lang = if (language.startsWith("ar", ignoreCase = true)) "ar" else "en"
                val url = "$GEOCODING_URL?name=$encoded&count=8&language=$lang&format=json"
                val body = httpGet(url)
                val root = JSONObject(body)
                val resultsArray = root.optJSONArray("results") ?: return@withContext Result.success(emptyList())
                val items = buildList {
                    for (i in 0 until resultsArray.length()) {
                        val obj = resultsArray.optJSONObject(i) ?: continue
                        val name = obj.optString("name").trim()
                        if (name.isBlank()) continue
                        add(
                            CitySearchResult(
                                name = name,
                                country = obj.optString("country", ""),
                                admin1 = obj.optString("admin1", ""),
                                latitude = obj.optDouble("latitude", 0.0),
                                longitude = obj.optDouble("longitude", 0.0),
                                timezone = obj.optString("timezone", "")
                            )
                        )
                    }
                }
                Result.success(items)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    /**
     * Fetch active location (manual override if configured, otherwise automatic IP geolocation).
     */
    suspend fun fetchLocation(forceRefresh: Boolean = false): Result<LocationData> = withContext(Dispatchers.IO) {
        val currentPrefs = context.locationDataStore.data.first()
        val mode = runCatching {
            LocationMode.valueOf(currentPrefs[LOCATION_MODE_PREF] ?: LocationMode.AUTO_IP.name)
        }.getOrDefault(LocationMode.AUTO_IP)

        if (mode == LocationMode.MANUAL) {
            val manual = resolveLocationFromPrefs(currentPrefs)
            if (manual != null) {
                return@withContext Result.success(manual)
            }
        }

        try {
            if (!forceRefresh) {
                val lastUpdate = currentPrefs[LAST_UPDATE_PREF]?.toLongOrNull() ?: 0L
                val now = System.currentTimeMillis()
                if (now - lastUpdate < CACHE_EXPIRATION_MS) {
                    val cached = resolveLocationFromPrefs(currentPrefs)
                    if (cached != null) {
                        return@withContext Result.success(cached)
                    }
                }
            }

            val detected = fetchFromIpWho() ?: fetchFromIpApiCo() ?: fetchFromIpApi()
                ?: throw IllegalStateException("IP geolocation failed")

            context.locationDataStore.edit { prefs ->
                prefs[LATITUDE_PREF] = detected.latitude
                prefs[LONGITUDE_PREF] = detected.longitude
                prefs[CITY_PREF] = detected.city
                prefs[COUNTRY_PREF] = detected.country
                prefs[REGION_PREF] = detected.region
                prefs[TIMEZONE_PREF] = detected.timezone
                prefs[LAST_UPDATE_PREF] = System.currentTimeMillis().toString()
            }

            Result.success(detected)
        } catch (e: Exception) {
            val cached = resolveLocationFromPrefs(currentPrefs)
            if (cached != null) {
                return@withContext Result.success(cached)
            }
            val fallback = LocationData(
                latitude = 52.52,
                longitude = 13.405,
                city = "Berlin",
                country = "Germany",
                region = "Berlin",
                timezone = "Europe/Berlin",
                isManual = false
            )
            Result.success(fallback)
        }
    }

    private fun fetchFromIpWho(): LocationData? = runCatching {
        val json = JSONObject(httpGet(IP_WHO_URL))
        if (!json.optBoolean("success", false)) return@runCatching null
        val city = json.optString("city").trim()
        if (city.isBlank()) return@runCatching null
        val tzObj = json.optJSONObject("timezone")
        LocationData(
            latitude = json.optDouble("latitude", 0.0),
            longitude = json.optDouble("longitude", 0.0),
            city = city,
            country = json.optString("country", ""),
            region = json.optString("region", ""),
            timezone = tzObj?.optString("id", "") ?: "",
            isManual = false
        )
    }.getOrNull()

    private fun fetchFromIpApiCo(): LocationData? = runCatching {
        val json = JSONObject(httpGet(IPAPI_CO_URL))
        if (json.optBoolean("error", false)) return@runCatching null
        val city = json.optString("city").trim()
        if (city.isBlank()) return@runCatching null
        val lat = json.optDouble("latitude", Double.NaN)
        val lon = json.optDouble("longitude", Double.NaN)
        if (!lat.isFinite() || !lon.isFinite()) return@runCatching null
        LocationData(
            latitude = lat,
            longitude = lon,
            city = city,
            country = json.optString("country_name", json.optString("country", "")),
            region = json.optString("region", ""),
            timezone = json.optString("timezone", ""),
            isManual = false
        )
    }.getOrNull()

    private fun fetchFromIpApi(): LocationData? = runCatching {
        val json = JSONObject(httpGet(IP_API_URL))
        if (json.optString("status") != "success") return@runCatching null
        val city = json.optString("city").trim()
        if (city.isBlank()) return@runCatching null
        LocationData(
            latitude = json.optDouble("lat", 0.0),
            longitude = json.optDouble("lon", 0.0),
            city = city,
            country = json.optString("country", ""),
            region = json.optString("regionName", ""),
            timezone = json.optString("timezone", ""),
            isManual = false
        )
    }.getOrNull()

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

    suspend fun getCachedLocation(): LocationData? {
        return locationData.first()
    }

    suspend fun clearCache() {
        context.locationDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    data class LocationData(
        val latitude: Double,
        val longitude: Double,
        val city: String,
        val country: String,
        val region: String,
        val timezone: String,
        val isManual: Boolean = false
    ) {
        fun getDisplayName(): String {
            val cleanCity = city.trim()
            val cleanRegion = region.trim()
            val cleanCountry = country.trim()
            val parts = buildList {
                if (cleanCity.isNotEmpty()) add(cleanCity)
                if (cleanRegion.isNotEmpty() &&
                    !cleanRegion.equals(cleanCity, ignoreCase = true) &&
                    !cleanRegion.equals(cleanCountry, ignoreCase = true)
                ) {
                    add(cleanRegion)
                }
                if (cleanCountry.isNotEmpty() && !cleanCountry.equals(cleanCity, ignoreCase = true)) {
                    add(cleanCountry)
                }
            }
            return parts.joinToString(", ")
        }
    }
}
