package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather_cache WHERE id = :id LIMIT 1")
    suspend fun getWeatherCache(id: String): WeatherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeatherCache(cache: WeatherEntity)

    @Query("SELECT * FROM favorite_cities ORDER BY name ASC")
    fun getAllFavoriteCities(): Flow<List<FavoriteCityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteCity(city: FavoriteCityEntity)

    @Delete
    suspend fun deleteFavoriteCity(city: FavoriteCityEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_cities WHERE name = :name AND latitude = :lat AND longitude = :lon)")
    suspend fun isCityFavorite(name: String, lat: Double, lon: Double): Boolean
}
