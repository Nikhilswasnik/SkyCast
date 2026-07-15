package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weather_cache")
data class WeatherEntity(
    @PrimaryKey val id: String, // e.g., "current_gps" or "city_12345"
    val latitude: Double,
    val longitude: Double,
    val cityName: String,
    val stateName: String,
    val countryName: String,
    val temp: Double,
    val feelsLike: Double,
    val tempMin: Double,
    val tempMax: Double,
    val humidity: Double,
    val windSpeed: Double,
    val pressure: Double,
    val weatherCode: Int,
    val isDay: Int,
    val aqi: Int,
    val pm2_5: Double,
    val pm10: Double,
    val lastUpdated: Long = System.currentTimeMillis(),
    val hourlyJson: String, // serialized list of hourly points
    val dailyJson: String   // serialized list of daily points
)
