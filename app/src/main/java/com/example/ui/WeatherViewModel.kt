package com.example.ui

import android.annotation.SuppressLint
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SkyCastApplication
import com.example.data.local.FavoriteCityEntity
import com.example.data.local.WeatherEntity
import com.example.data.model.GeocodingResult
import com.example.data.repository.CachedDailyItem
import com.example.data.repository.CachedHourlyItem
import com.example.data.repository.WeatherRepository
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    object Loading : WeatherUiState
    data class Success(val weather: WeatherEntity) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

data class WeatherConditionInfo(
    val description: String,
    val iconEmoji: String,
    val backgroundColors: List<Color>
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as SkyCastApplication).repository
    private val fusedLocationClient = LocationServices.getFusedLocationProviderClient(application)

    private val _uiState = MutableStateFlow<WeatherUiState>(WeatherUiState.Loading)
    val uiState: StateFlow<WeatherUiState> = _uiState.asStateFlow()

    val favoriteCities: StateFlow<List<FavoriteCityEntity>> = repository.favoriteCities
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Form settings
    var isCelsius by mutableStateOf(true)
    var isRefreshing by mutableStateOf(false)
    var isFavoriteCurrent by mutableStateOf(false)

    // Search and Geocoding states
    var searchQuery by mutableStateOf("")
    var isSearching by mutableStateOf(false)
    var searchResults by mutableStateOf<List<GeocodingResult>>(emptyList())
    var searchError by mutableStateOf<String?>(null)

    // Cached lists for current UI
    var hourlyList by mutableStateOf<List<CachedHourlyItem>>(emptyList())
    var dailyList by mutableStateOf<List<CachedDailyItem>>(emptyList())

    init {
        // Automatically fetch current location weather on load
        loadDefaultOrGPS()
    }

    fun loadDefaultOrGPS() {
        viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            refreshGpsLocation { success ->
                if (!success) {
                    // Fallback to New York if GPS fails or permission denied
                    loadLocation(40.7128, -74.0060, "New York", "NY", "United States")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshGpsLocation(onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                fusedLocationClient.getCurrentLocation(
                    Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                    null
                ).addOnSuccessListener { location ->
                    if (location != null) {
                        loadLocation(
                            location.latitude,
                            location.longitude,
                            null, // Let geocoder resolve
                            null,
                            null,
                            "current_gps",
                            onComplete
                        )
                    } else {
                        // Attempt fallback to last known location
                        fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                            if (lastLoc != null) {
                                loadLocation(
                                    lastLoc.latitude,
                                    lastLoc.longitude,
                                    null,
                                    null,
                                    null,
                                    "current_gps",
                                    onComplete
                                )
                            } else {
                                onComplete(false)
                            }
                        }.addOnFailureListener {
                            onComplete(false)
                        }
                    }
                }.addOnFailureListener {
                    onComplete(false)
                }
            } catch (e: Exception) {
                onComplete(false)
            }
        }
    }

    fun loadLocation(
        lat: Double,
        lon: Double,
        city: String? = null,
        state: String? = null,
        country: String? = null,
        cacheKey: String = "selected_location",
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            _uiState.value = WeatherUiState.Loading
            try {
                val weather = repository.fetchWeather(
                    lat = lat,
                    lon = lon,
                    cacheKey = cacheKey,
                    cityNameOverride = city,
                    stateNameOverride = state,
                    countryNameOverride = country
                )
                hourlyList = repository.parseHourlyCache(weather.hourlyJson)
                dailyList = repository.parseDailyCache(weather.dailyJson)

                // Check if currently loaded is in favorites
                isFavoriteCurrent = repository.isCityFavorite(weather.cityName, lat, lon)

                _uiState.value = WeatherUiState.Success(weather)
                onComplete(true)
            } catch (e: Exception) {
                _uiState.value = WeatherUiState.Error(
                    "Error loading weather: ${e.localizedMessage ?: "Please check your internet connection."}"
                )
                onComplete(false)
            }
        }
    }

    fun searchCity(query: String) {
        if (query.isBlank()) {
            searchResults = emptyList()
            return
        }
        viewModelScope.launch {
            isSearching = true
            searchError = null
            try {
                val resp = repository.searchCities(query)
                searchResults = resp.results ?: emptyList()
                if (searchResults.isEmpty()) {
                    searchError = "No cities found."
                }
            } catch (e: Exception) {
                searchError = "Search error: ${e.localizedMessage}"
            } finally {
                isSearching = false
            }
        }
    }

    fun toggleFavorite(weather: WeatherEntity) {
        viewModelScope.launch {
            val alreadyFav = repository.isCityFavorite(weather.cityName, weather.latitude, weather.longitude)
            if (alreadyFav) {
                // Find matching entity and delete
                favoriteCities.value.find {
                    it.name == weather.cityName && it.latitude == weather.latitude && it.longitude == weather.longitude
                }?.let {
                    repository.removeCityFromFavorites(it)
                }
                isFavoriteCurrent = false
            } else {
                repository.addCityToFavorites(
                    FavoriteCityEntity(
                        name = weather.cityName,
                        state = weather.stateName,
                        country = weather.countryName,
                        latitude = weather.latitude,
                        longitude = weather.longitude
                    )
                )
                isFavoriteCurrent = true
            }
        }
    }

    fun removeFavorite(city: FavoriteCityEntity) {
        viewModelScope.launch {
            repository.removeCityFromFavorites(city)
            // Re-eval favorite toggle if current SUCCESS matches deleted
            val state = _uiState.value
            if (state is WeatherUiState.Success) {
                if (state.weather.cityName == city.name && state.weather.latitude == city.latitude) {
                    isFavoriteCurrent = false
                }
            }
        }
    }

    fun refreshCurrentWeather() {
        val state = _uiState.value
        if (state is WeatherUiState.Success) {
            viewModelScope.launch {
                isRefreshing = true
                try {
                    val weather = repository.fetchWeather(
                        lat = state.weather.latitude,
                        lon = state.weather.longitude,
                        cacheKey = state.weather.id,
                        cityNameOverride = state.weather.cityName,
                        stateNameOverride = state.weather.stateName,
                        countryNameOverride = state.weather.countryName
                    )
                    hourlyList = repository.parseHourlyCache(weather.hourlyJson)
                    dailyList = repository.parseDailyCache(weather.dailyJson)
                    _uiState.value = WeatherUiState.Success(weather)
                } catch (e: Exception) {
                    // silently complete refresh or show toast
                } finally {
                    isRefreshing = false
                }
            }
        } else {
            loadDefaultOrGPS()
        }
    }

    // Dynamic Weather Condition helper
    fun getWeatherInfo(code: Int, isDay: Int): WeatherConditionInfo {
        return when (code) {
            0 -> {
                if (isDay == 1) {
                    WeatherConditionInfo("Sunny", "☀", listOf(Color(0xFFFF8A65), Color(0xFFFFD54F)))
                } else {
                    WeatherConditionInfo("Clear Night", "🌙", listOf(Color(0xFF111E2E), Color(0xFF1D324D)))
                }
            }
            1, 2, 3 -> {
                if (isDay == 1) {
                    WeatherConditionInfo("Partly Cloudy", "☁", listOf(Color(0xFF5D6D7E), Color(0xFF85929E)))
                } else {
                    WeatherConditionInfo("Cloudy Night", "☁", listOf(Color(0xFF2C3E50), Color(0xFF34495E)))
                }
            }
            45, 48 -> WeatherConditionInfo("Foggy", "🌫", listOf(Color(0xFF78909C), Color(0xFFB0BEC5)))
            51, 53, 55, 61, 63, 65, 80, 81, 82 -> {
                WeatherConditionInfo("Rainy", "🌧", listOf(Color(0xFF2B5876), Color(0xFF4E4376)))
            }
            56, 57, 66, 67, 71, 73, 75, 77, 85, 86 -> {
                WeatherConditionInfo("Snowy", "❄", listOf(Color(0xFFE0F7FA), Color(0xFF80DEEA)))
            }
            95, 96, 99 -> {
                WeatherConditionInfo("Thunderstorm", "⛈", listOf(Color(0xFF231F20), Color(0xFF1A1C29)))
            }
            else -> {
                if (isDay == 1) {
                    WeatherConditionInfo("Mild", "⛅", listOf(Color(0xFF3A7BD5), Color(0xFF3A6073)))
                } else {
                    WeatherConditionInfo("Clear Night", "🌙", listOf(Color(0xFF0F2027), Color(0xFF203A43)))
                }
            }
        }
    }

    fun formatTemp(celsius: Double): String {
        return if (isCelsius) {
            "${Math.round(celsius)}°C"
        } else {
            "${Math.round(celsius * 9 / 5 + 32)}°F"
        }
    }

    fun getUvDescription(uv: Double): String {
        return when {
            uv <= 2.0 -> "Low"
            uv <= 5.0 -> "Moderate"
            uv <= 7.0 -> "High"
            uv <= 10.0 -> "Very High"
            else -> "Extreme"
        }
    }

    fun getAqiDescription(aqi: Int): String {
        return when {
            aqi <= 50 -> "Good"
            aqi <= 100 -> "Moderate"
            aqi <= 150 -> "Unhealthy (Sensitive)"
            aqi <= 200 -> "Unhealthy"
            else -> "Very Unhealthy"
        }
    }
}
