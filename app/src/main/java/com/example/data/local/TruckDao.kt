package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TruckDao {

    // Truck Profile
    @Query("SELECT * FROM truck_profile WHERE id = 1")
    fun observeTruckProfile(): Flow<TruckProfileEntity?>

    @Query("SELECT * FROM truck_profile WHERE id = 1")
    suspend fun getTruckProfileOnce(): TruckProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTruckProfile(profile: TruckProfileEntity)

    // Service Parts
    @Query("SELECT * FROM service_parts ORDER BY id ASC")
    fun observeServiceParts(): Flow<List<ServicePartEntity>>

    @Query("SELECT * FROM service_parts ORDER BY id ASC")
    suspend fun getServicePartsOnce(): List<ServicePartEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServicePart(part: ServicePartEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceParts(parts: List<ServicePartEntity>)

    @Update
    suspend fun updateServicePart(part: ServicePartEntity)

    @Query("DELETE FROM service_parts WHERE id = :id")
    suspend fun deleteServicePart(id: Long)

    // Service Records
    @Query("SELECT * FROM service_records ORDER BY performedDateMillis DESC, id DESC")
    fun observeServiceRecords(): Flow<List<ServiceRecordEntity>>

    @Query("SELECT * FROM service_records ORDER BY performedDateMillis DESC, id DESC")
    suspend fun getServiceRecordsOnce(): List<ServiceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceRecord(record: ServiceRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertServiceRecords(records: List<ServiceRecordEntity>)

    @Query("DELETE FROM service_records WHERE id = :id")
    suspend fun deleteServiceRecord(id: Long)

    // Tires
    @Query("SELECT * FROM tires ORDER BY installedDateMillis DESC, id DESC")
    fun observeTires(): Flow<List<TireEntity>>

    @Query("SELECT * FROM tires ORDER BY installedDateMillis DESC, id DESC")
    suspend fun getTiresOnce(): List<TireEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTire(tire: TireEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTires(tires: List<TireEntity>)

    @Query("DELETE FROM tires WHERE id = :id")
    suspend fun deleteTire(id: Long)

    // Documents
    @Query("SELECT * FROM documents ORDER BY expiryDateMillis ASC")
    fun observeDocuments(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents ORDER BY expiryDateMillis ASC")
    suspend fun getDocumentsOnce(): List<DocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocument(document: DocumentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDocuments(documents: List<DocumentEntity>)

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteDocument(id: Long)

    // Fuel Logs
    @Query("SELECT * FROM fuel_logs ORDER BY odometerKm DESC, dateMillis DESC")
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>

    @Query("SELECT * FROM fuel_logs ORDER BY odometerKm DESC, dateMillis DESC")
    suspend fun getFuelLogsOnce(): List<FuelLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelLog(fuelLog: FuelLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelLogs(fuelLogs: List<FuelLogEntity>)

    @Query("DELETE FROM fuel_logs WHERE id = :id")
    suspend fun deleteFuelLog(id: Long)

    // Expenses
    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, id DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, id DESC")
    suspend fun getExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: Long)

    // Incomes
    @Query("SELECT * FROM incomes ORDER BY dateMillis DESC, id DESC")
    fun observeIncomes(): Flow<List<IncomeEntity>>

    @Query("SELECT * FROM incomes ORDER BY dateMillis DESC, id DESC")
    suspend fun getIncomesOnce(): List<IncomeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncome(income: IncomeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncomes(incomes: List<IncomeEntity>)

    @Query("DELETE FROM incomes WHERE id = :id")
    suspend fun deleteIncome(id: Long)

    // Odometer History
    @Query("SELECT * FROM odometer_history ORDER BY recordedDateMillis ASC, odometerKm ASC")
    fun observeOdometerHistory(): Flow<List<OdometerHistoryEntity>>

    @Query("SELECT * FROM odometer_history ORDER BY recordedDateMillis ASC, odometerKm ASC")
    suspend fun getOdometerHistoryOnce(): List<OdometerHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOdometerHistory(entry: OdometerHistoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOdometerHistories(entries: List<OdometerHistoryEntity>)

    // Clear all for full JSON restore
    @Query("DELETE FROM truck_profile")
    suspend fun clearTruckProfile()

    @Query("DELETE FROM service_parts")
    suspend fun clearServiceParts()

    @Query("DELETE FROM service_records")
    suspend fun clearServiceRecords()

    @Query("DELETE FROM tires")
    suspend fun clearTires()

    @Query("DELETE FROM documents")
    suspend fun clearDocuments()

    @Query("DELETE FROM fuel_logs")
    suspend fun clearFuelLogs()

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM incomes")
    suspend fun clearIncomes()

    @Query("DELETE FROM odometer_history")
    suspend fun clearOdometerHistory()
}
