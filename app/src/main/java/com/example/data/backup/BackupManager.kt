package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.DocumentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.IncomeEntity
import com.example.data.local.OdometerHistoryEntity
import com.example.data.local.ServicePartEntity
import com.example.data.local.ServiceRecordEntity
import com.example.data.local.TireEntity
import com.example.data.local.TruckProfileEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class TruckBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val truckProfile: TruckProfileEntity? = null,
    val serviceParts: List<ServicePartEntity> = emptyList(),
    val serviceRecords: List<ServiceRecordEntity> = emptyList(),
    val tires: List<TireEntity> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val fuelLogs: List<FuelLogEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val incomes: List<IncomeEntity> = emptyList(),
    val odometerHistory: List<OdometerHistoryEntity> = emptyList()
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val dao = db.truckDao()
            val payload = TruckBackupPayload(
                truckProfile = dao.getTruckProfileOnce(),
                serviceParts = dao.getServicePartsOnce(),
                serviceRecords = dao.getServiceRecordsOnce(),
                tires = dao.getTiresOnce(),
                documents = dao.getDocumentsOnce(),
                fuelLogs = dao.getFuelLogsOnce(),
                expenses = dao.getExpensesOnce(),
                incomes = dao.getIncomesOnce(),
                odometerHistory = dao.getOdometerHistoryOnce()
            )
            val content = json.encodeToString(TruckBackupPayload.serializer(), payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("دسترسی به فایل برای ذخیره ممکن نشد.")

            payload.serviceParts.size + payload.serviceRecords.size + payload.expenses.size +
                payload.incomes.size + payload.documents.size + payload.fuelLogs.size + payload.tires.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("فایل پشتیبان قابل خواندن نیست.")

            val payload = json.decodeFromString(TruckBackupPayload.serializer(), raw)
            val dao = db.truckDao()
            db.withTransaction {
                dao.clearOdometerHistory()
                dao.clearIncomes()
                dao.clearExpenses()
                dao.clearFuelLogs()
                dao.clearDocuments()
                dao.clearTires()
                dao.clearServiceRecords()
                dao.clearServiceParts()
                dao.clearTruckProfile()

                payload.truckProfile?.let { dao.upsertTruckProfile(it) }
                if (payload.serviceParts.isNotEmpty()) dao.insertServiceParts(payload.serviceParts)
                if (payload.serviceRecords.isNotEmpty()) dao.insertServiceRecords(payload.serviceRecords)
                if (payload.tires.isNotEmpty()) dao.insertTires(payload.tires)
                if (payload.documents.isNotEmpty()) dao.insertDocuments(payload.documents)
                if (payload.fuelLogs.isNotEmpty()) dao.insertFuelLogs(payload.fuelLogs)
                if (payload.expenses.isNotEmpty()) dao.insertExpenses(payload.expenses)
                if (payload.incomes.isNotEmpty()) dao.insertIncomes(payload.incomes)
                if (payload.odometerHistory.isNotEmpty()) dao.insertOdometerHistories(payload.odometerHistory)
            }

            payload.serviceParts.size + payload.serviceRecords.size + payload.expenses.size +
                payload.incomes.size + payload.documents.size + payload.fuelLogs.size + payload.tires.size
        }
    }
}
