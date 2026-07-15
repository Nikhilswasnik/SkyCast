package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class AirQualityResponse(
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "current") val current: CurrentAirQuality?
)

@JsonClass(generateAdapter = true)
data class CurrentAirQuality(
    @Json(name = "time") val time: String,
    @Json(name = "european_aqi") val europeanAqi: Int?,
    @Json(name = "us_aqi") val usAqi: Int?,
    @Json(name = "pm2_5") val pm2_5: Double?,
    @Json(name = "pm10") val pm10: Double?
)
