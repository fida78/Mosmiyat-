package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteLocationDao {
    @Query("SELECT * FROM favorite_locations ORDER BY addedAt DESC")
    fun getAllFavorites(): Flow<List<FavoriteLocation>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(location: FavoriteLocation): Long

    @Delete
    suspend fun deleteFavorite(location: FavoriteLocation)

    @Query("DELETE FROM favorite_locations WHERE cityName = :cityName AND country = :country")
    suspend fun deleteByCityAndCountry(cityName: String, country: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_locations WHERE cityName = :cityName AND country = :country LIMIT 1)")
    fun isFavorite(cityName: String, country: String): Flow<Boolean>

    @Query("SELECT * FROM favorite_locations WHERE id = :id LIMIT 1")
    suspend fun getFavoriteById(id: Long): FavoriteLocation?
}
