package com.example

import android.app.Application
import com.example.data.api.RetrofitClient
import com.example.data.local.AppDatabase
import com.example.data.repository.WeatherRepository

class SkyCastApplication : Application() {
    val repository: WeatherRepository by lazy {
        val database = AppDatabase.getDatabase(this)
        WeatherRepository(this, RetrofitClient.service, database.weatherDao())
    }
}
