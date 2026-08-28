package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val placeType: String // HOME, WORK, GYM, FAVORITE
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_trips")
data class CachedTripEntity(
    @PrimaryKey val tripId: String,
    val riderName: String,
    val driverName: String,
    val pickupAddress: String,
    val destinationAddress: String,
    val finalFare: Double,
    val status: String,
    val timestamp: Long
)

@Entity(tableName = "historical_demand")
data class HistoricalDemandEntity(
    @PrimaryKey val id: String,
    val zoneId: String,
    val zoneName: String,
    val latitude: Double,
    val longitude: Double,
    val historicalRequestCount: Int,
    val surgeMultiplier: Double,
    val demandLevel: String,
    val timeSlot: String,
    val activeWaitingRiders: Int,
    val nearbyAvailableDrivers: Int,
    val timestamp: Long = System.currentTimeMillis()
)
