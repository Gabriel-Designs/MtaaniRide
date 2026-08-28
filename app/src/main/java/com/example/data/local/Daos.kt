package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places ORDER BY id ASC")
    fun getAllSavedPlaces(): Flow<List<SavedPlaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlace(place: SavedPlaceEntity): Long

    @Query("DELETE FROM saved_places WHERE id = :id")
    suspend fun deletePlaceById(id: Long)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY timestamp DESC LIMIT 10")
    fun getRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSearch(search: RecentSearchEntity)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()
}

@Dao
interface CachedTripDao {
    @Query("SELECT * FROM cached_trips ORDER BY timestamp DESC")
    fun getCachedTrips(): Flow<List<CachedTripEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: CachedTripEntity)
}

@Dao
interface HistoricalDemandDao {
    @Query("SELECT * FROM historical_demand")
    fun getAllDemand(): Flow<List<HistoricalDemandEntity>>

    @Query("SELECT * FROM historical_demand WHERE timeSlot = :timeSlot OR timeSlot = 'ALL_DAY'")
    fun getDemandByTimeSlot(timeSlot: String): Flow<List<HistoricalDemandEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDemands(demands: List<HistoricalDemandEntity>)

    @Query("DELETE FROM historical_demand")
    suspend fun clearDemand()
}
