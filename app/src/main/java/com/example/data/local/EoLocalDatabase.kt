package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CachedEventEntity::class,
        CachedTaskEntity::class,
        CachedRundownEntity::class,
        CachedTransactionEntity::class,
        PendingSyncEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EoLocalDatabase : RoomDatabase() {
    abstract fun eoLocalDao(): EoLocalDao

    companion object {
        @Volatile
        private var INSTANCE: EoLocalDatabase? = null

        fun getInstance(context: Context): EoLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EoLocalDatabase::class.java,
                    "eo_manager_local.db"
                ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
            }
        }
    }
}
