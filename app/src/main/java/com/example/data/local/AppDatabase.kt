package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TruckProfileEntity::class,
        ServicePartEntity::class,
        ServiceRecordEntity::class,
        TireEntity::class,
        DocumentEntity::class,
        FuelLogEntity::class,
        ExpenseEntity::class,
        IncomeEntity::class,
        OdometerHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun truckDao(): TruckDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "my_truck_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
