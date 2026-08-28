package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SavedPlaceEntity::class,
        RecentSearchEntity::class,
        CachedTripEntity::class,
        HistoricalDemandEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class MtaaniDatabase : RoomDatabase() {
    abstract fun savedPlaceDao(): SavedPlaceDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun cachedTripDao(): CachedTripDao
    abstract fun historicalDemandDao(): HistoricalDemandDao

    companion object {
        @Volatile
        private var INSTANCE: MtaaniDatabase? = null

        fun getInstance(context: Context): MtaaniDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MtaaniDatabase::class.java,
                    "mtaani_ride.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
