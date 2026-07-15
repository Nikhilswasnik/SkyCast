package com.example.data.repository

import android.content.Context
import android.location.Geocoder
import com.example.data.api.WeatherApiService
import com.example.data.local.FavoriteCityEntity
import com.example.data.local.WeatherDao
import com.example.data.local.WeatherEntity
import com.example.data.model.AirQualityResponse
import com.example.data.model.GeocodingResponse
import com.example.data.model.WeatherResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.Locale

@JsonClass(generateAdapter = true)
data class CachedHourlyItem(
    val time: String,
    val temp: Double,
    val weatherCode: Int,
    val prepProb: Int
)

@JsonClass(generateAdapter = true)
data class CachedDailyItem(
    val date: String,
    val tempMax: Double,
    val tempMin: Double,
    val weatherCode: Int,
    val uvIndex: Double,
    val sunrise: String,
    val sunset: String
)

class WeatherRepository(
    private val context: Context,
    private val apiService: WeatherApiService,
    private val weatherDao: WeatherDao
) {
    private val moshi = Moshi.Builder().build()
    private val hourlyAdapter = moshi.adapter<List<CachedHourlyItem>>(
        Types.newParameterizedType(List::class.java, CachedHourlyItem::class.java)
    )
    private val dailyAdapter = moshi.adapter<List<CachedDailyItem>>(
        Types.newParameterizedType(List::class.java, CachedDailyItem::class.java)
    )

    // Room Favorites Stream
    val favoriteCities: Flow<List<FavoriteCityEntity>> = weatherDao.getAllFavoriteCities()

    suspend fun addCityToFavorites(city: FavoriteCityEntity) = withContext(Dispatchers.IO) {
        weatherDao.insertFavoriteCity(city)
    }

    suspend fun removeCityFromFavorites(city: FavoriteCityEntity) = withContext(Dispatchers.IO) {
        weatherDao.deleteFavoriteCity(city)
    }

    suspend fun isCityFavorite(name: String, lat: Double, lon: Double): Boolean = withContext(Dispatchers.IO) {
        weatherDao.isCityFavorite(name, lat, lon)
    }

    // Geocoding city search API
    suspend fun searchCities(query: String): GeocodingResponse = withContext(Dispatchers.IO) {
        apiService.searchCities(
            url = "https://geocoding-api.open-meteo.com/v1/search",
            name = query
        )
    }

    // Fetch Weather (Network + Cache fallback)
    suspend fun fetchWeather(
        lat: Double,
        lon: Double,
        cacheKey: String,
        cityNameOverride: String? = null,
        stateNameOverride: String? = null,
        countryNameOverride: String? = null
    ): WeatherEntity = withContext(Dispatchers.IO) {
        try {
            // 1. Fetch Forecast from Open-Meteo
            val weatherResp = apiService.getForecast(
                url = "https://api.open-meteo.com/v1/forecast",
                lat = lat,
                lon = lon
            )

            // 2. Fetch Air Quality from Open-Meteo
            var airResp: AirQualityResponse? = null
            try {
                airResp = apiService.getAirQuality(
                    url = "https://air-quality-api.open-meteo.com/v1/air-quality",
                    lat = lat,
                    lon = lon
                )
            } catch (aqiEx: Exception) {
                // Squelch and let AQI have empty fallback
            }

            // 3. Resolve location details
            var resolvedCity = cityNameOverride
            var resolvedState = stateNameOverride
            var resolvedCountry = countryNameOverride

            if (resolvedCity == null) {
                val geoResult = reverseGeocode(lat, lon)
                resolvedCity = geoResult.first
                resolvedState = geoResult.second
                resolvedCountry = geoResult.third
            }

            // 4. Map Current Stats
            val cur = weatherResp.current ?: throw Exception("Current weather block missing from API")
            val maxT = weatherResp.daily?.maxTemps?.firstOrNull() ?: cur.temperature
            val minT = weatherResp.daily?.minTemps?.firstOrNull() ?: cur.temperature

            // AQI Parsing
            val resolvedAqi = airResp?.current?.usAqi ?: 50 // moderate default
            val resolvedPm2_5 = airResp?.current?.pm2_5 ?: 12.0
            val resolvedPm10 = airResp?.current?.pm10 ?: 20.0

            // 5. Serialize hourly forecast (filter for next 24 elements from current time onwards)
            val hourlyItems = mutableListOf<CachedHourlyItem>()
            val hourlyData = weatherResp.hourly
            if (hourlyData != null) {
                val size = hourlyData.time.size
                for (i in 0 until size) {
                    hourlyItems.add(
                        CachedHourlyItem(
                            time = hourlyData.time[i],
                            temp = hourlyData.temperatures[i],
                            weatherCode = hourlyData.weatherCodes[i],
                            prepProb = hourlyData.precipitationProbability.getOrElse(i) { 0 }
                        )
                    )
                }
            }

            // Serialize daily forecast
            val dailyItems = mutableListOf<CachedDailyItem>()
            val dailyData = weatherResp.daily
            if (dailyData != null) {
                val size = dailyData.time.size
                for (i in 0 until size) {
                    dailyItems.add(
                        CachedDailyItem(
                            date = dailyData.time[i],
                            tempMax = dailyData.maxTemps[i],
                            tempMin = dailyData.minTemps[i],
                            weatherCode = dailyData.weatherCodes[i],
                            uvIndex = dailyData.uvIndexMax.getOrElse(i) { 2.0 },
                            sunrise = dailyData.sunrise.getOrElse(i) { "" },
                            sunset = dailyData.sunset.getOrElse(i) { "" }
                        )
                    )
                }
            }

            // 6. Build Entity and cache to Room
            val entity = WeatherEntity(
                id = cacheKey,
                latitude = lat,
                longitude = lon,
                cityName = resolvedCity ?: "Selected Location",
                stateName = resolvedState ?: "",
                countryName = resolvedCountry ?: "",
                temp = cur.temperature,
                feelsLike = cur.feelsLike,
                tempMin = minT,
                tempMax = maxT,
                humidity = cur.humidity,
                windSpeed = cur.windSpeed,
                pressure = cur.pressure,
                weatherCode = cur.weatherCode,
                isDay = cur.isDay,
                aqi = resolvedAqi,
                pm2_5 = resolvedPm2_5,
                pm10 = resolvedPm10,
                lastUpdated = System.currentTimeMillis(),
                hourlyJson = hourlyAdapter.toJson(hourlyItems),
                dailyJson = dailyAdapter.toJson(dailyItems)
            )

            weatherDao.insertWeatherCache(entity)
            entity

        } catch (e: Exception) {
            // Fallback to cache if database has any existing values
            val cached = weatherDao.getWeatherCache(cacheKey)
            cached ?: throw e // No internet and no cache -> rethrow to UI for nice error rendering
        }
    }

    private fun reverseGeocode(lat: Double, lon: Double): Triple<String?, String?, String?> {
        return try {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                val city = addr.locality ?: addr.subAdminArea ?: addr.adminArea
                val state = addr.adminArea
                val country = addr.countryName
                Triple(city, state, country)
            } else {
                Triple(null, null, null)
            }
        } catch (e: Exception) {
            Triple(null, null, null)
        }
    }

    // Helper deseralizers exposed to UI ViewModels
    fun parseHourlyCache(json: String): List<CachedHourlyItem> {
        return try {
            hourlyAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun parseDailyCache(json: String): List<CachedDailyItem> {
        return try {
            dailyAdapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
