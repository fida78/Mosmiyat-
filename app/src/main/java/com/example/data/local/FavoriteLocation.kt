package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "favorite_locations")
data class FavoriteLocation(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cityName: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val isDefault: Boolean = false,
    val lastTempC: Int? = null,
    val lastCondition: String? = null,
    val lastPrecipitationChance: Int? = null,
    val addedAt: Long = System.currentTimeMillis()
)
