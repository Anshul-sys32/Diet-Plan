package com.anshul.dietplan.data.local

import androidx.room.Entity

@Entity(tableName = "panchang_cache", primaryKeys = ["date", "locationKey"])
data class PanchangCacheEntity(
    val date: String,
    val locationKey: String,
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val tithiNumber: Int,
    val tithiName: String,
    val paksha: String,
    val nakshatraName: String,
    val yogaName: String,
    val karanaName: String,
    val sunrise: String,
    val fetchedAt: Long
)

@Entity(tableName = "water_intake", primaryKeys = ["date"])
data class WaterIntakeEntity(
    val date: String,
    val milliliters: Int
)
