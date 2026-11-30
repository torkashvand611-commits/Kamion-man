package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
@Entity(tableName = "truck_profile")
data class TruckProfileEntity(
    @PrimaryKey val id: Int = 1,
    val driverName: String,
    val brand: String,
    val model: String,
    val buildYear: Int,
    val currentOdometerKm: Long,
    val lastOdometerUpdateMillis: Long,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "service_parts")
data class ServicePartEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val partType: String,
    val intervalKm: Long? = null,
    val intervalDays: Int? = null,
    val lastPerformedKm: Long = 0,
    val lastPerformedDateMillis: Long = System.currentTimeMillis(),
    val nextDueKm: Long? = null,
    val nextDueDateMillis: Long? = null,
    val lastPartCost: Long = 0,
    val lastLaborCost: Long = 0,
    val notes: String = "",
    val isRepairTask: Boolean = false,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "service_records")
data class ServiceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val partId: Long = 0,
    val partName: String,
    val partType: String,
    val performedDateMillis: Long,
    val performedKm: Long,
    val partCost: Long,
    val laborCost: Long,
    val nextDueKm: Long? = null,
    val nextDueDateMillis: Long? = null,
    val notes: String = "",
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "tires")
data class TireEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val position: String,
    val installedDateMillis: Long,
    val installedKm: Long,
    val cost: Long,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val expiryDateMillis: Long,
    val isDefault: Boolean = false,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "fuel_logs")
data class FuelLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val liters: Double,
    val amount: Long,
    val odometerKm: Long,
    val dateMillis: Long,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: String,
    val amount: Long,
    val dateMillis: Long,
    val odometerKm: Long? = null,
    val partType: String? = null,
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "incomes")
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val dateMillis: Long,
    val origin: String = "",
    val destination: String = "",
    val notes: String = "",
    val syncId: String = UUID.randomUUID().toString(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "odometer_history")
data class OdometerHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val odometerKm: Long,
    val recordedDateMillis: Long,
    val syncId: String = UUID.randomUUID().toString()
)
