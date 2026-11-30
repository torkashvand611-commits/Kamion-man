package com.example.data.repository

import com.example.data.local.DocumentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.IncomeEntity
import com.example.data.local.OdometerHistoryEntity
import com.example.data.local.ServicePartEntity
import com.example.data.local.ServiceRecordEntity
import com.example.data.local.TireEntity
import com.example.data.local.TruckDao
import com.example.data.local.TruckProfileEntity
import com.example.domain.ExpenseCategory
import com.example.domain.TruckPartType
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction designed so a future CloudSyncEngine can sync Room records by syncId + updatedAtMillis
 * without modifying UI or ViewModels.
 */
interface TruckRepository {
    fun observeTruckProfile(): Flow<TruckProfileEntity?>
    fun observeServiceParts(): Flow<List<ServicePartEntity>>
    fun observeServiceRecords(): Flow<List<ServiceRecordEntity>>
    fun observeTires(): Flow<List<TireEntity>>
    fun observeDocuments(): Flow<List<DocumentEntity>>
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>
    fun observeExpenses(): Flow<List<ExpenseEntity>>
    fun observeIncomes(): Flow<List<IncomeEntity>>
    fun observeOdometerHistory(): Flow<List<OdometerHistoryEntity>>

    suspend fun getTruckProfileOnce(): TruckProfileEntity?
    suspend fun getServicePartsOnce(): List<ServicePartEntity>
    suspend fun getDocumentsOnce(): List<DocumentEntity>

    suspend fun createInitialTruckSetup(
        driverName: String,
        brand: String,
        model: String,
        buildYear: Int,
        currentOdometerKm: Long
    )

    suspend fun updateTruckProfile(profile: TruckProfileEntity)
    suspend fun updateOdometer(newOdometerKm: Long, timestampMillis: Long = System.currentTimeMillis())

    suspend fun saveServicePart(part: ServicePartEntity): Long
    suspend fun logServicePerformed(
        partId: Long?,
        partName: String,
        partType: TruckPartType,
        performedKm: Long,
        performedDateMillis: Long,
        partCost: Long,
        laborCost: Long,
        nextDueKm: Long?,
        nextDueDateMillis: Long?,
        notes: String,
        alsoLogExpense: Boolean = true
    )
    suspend fun deleteServicePart(id: Long)
    suspend fun deleteServiceRecord(id: Long)

    suspend fun addTire(position: String, installedDateMillis: Long, installedKm: Long, cost: Long)
    suspend fun deleteTire(id: Long)

    suspend fun upsertDocument(document: DocumentEntity)
    suspend fun deleteDocument(id: Long)

    suspend fun addFuelLog(liters: Double, amount: Long, odometerKm: Long, dateMillis: Long, alsoLogExpense: Boolean = true)
    suspend fun deleteFuelLog(id: Long)

    suspend fun addExpense(
        title: String,
        category: ExpenseCategory,
        amount: Long,
        dateMillis: Long,
        odometerKm: Long?,
        partType: TruckPartType? = null
    )
    suspend fun deleteExpense(id: Long)

    suspend fun addIncome(amount: Long, dateMillis: Long, origin: String, destination: String, notes: String = "")
    suspend fun deleteIncome(id: Long)
}

class LocalTruckRepository(
    private val dao: TruckDao
) : TruckRepository {

    override fun observeTruckProfile() = dao.observeTruckProfile()
    override fun observeServiceParts() = dao.observeServiceParts()
    override fun observeServiceRecords() = dao.observeServiceRecords()
    override fun observeTires() = dao.observeTires()
    override fun observeDocuments() = dao.observeDocuments()
    override fun observeFuelLogs() = dao.observeFuelLogs()
    override fun observeExpenses() = dao.observeExpenses()
    override fun observeIncomes() = dao.observeIncomes()
    override fun observeOdometerHistory() = dao.observeOdometerHistory()

    override suspend fun getTruckProfileOnce() = dao.getTruckProfileOnce()
    override suspend fun getServicePartsOnce() = dao.getServicePartsOnce()
    override suspend fun getDocumentsOnce() = dao.getDocumentsOnce()

    override suspend fun createInitialTruckSetup(
        driverName: String,
        brand: String,
        model: String,
        buildYear: Int,
        currentOdometerKm: Long
    ) {
        val now = System.currentTimeMillis()
        val profile = TruckProfileEntity(
            id = 1,
            driverName = driverName.ifBlank { "راننده عزیز" },
            brand = brand,
            model = model,
            buildYear = buildYear,
            currentOdometerKm = currentOdometerKm,
            lastOdometerUpdateMillis = now,
            updatedAtMillis = now
        )
        dao.upsertTruckProfile(profile)
        dao.insertOdometerHistory(
            OdometerHistoryEntity(odometerKm = currentOdometerKm, recordedDateMillis = now)
        )

        if (dao.getServicePartsOnce().isEmpty()) {
            val defaults = buildDefaultServicesForModel(brand, model, currentOdometerKm, now)
            dao.insertServiceParts(defaults)
        }
    }

    override suspend fun updateTruckProfile(profile: TruckProfileEntity) {
        val now = System.currentTimeMillis()
        dao.upsertTruckProfile(profile.copy(updatedAtMillis = now))
    }

    override suspend fun updateOdometer(newOdometerKm: Long, timestampMillis: Long) {
        val profile = dao.getTruckProfileOnce() ?: return
        dao.upsertTruckProfile(
            profile.copy(
                currentOdometerKm = newOdometerKm,
                lastOdometerUpdateMillis = timestampMillis,
                updatedAtMillis = timestampMillis
            )
        )
        dao.insertOdometerHistory(
            OdometerHistoryEntity(odometerKm = newOdometerKm, recordedDateMillis = timestampMillis)
        )
    }

    override suspend fun saveServicePart(part: ServicePartEntity): Long {
        return dao.insertServicePart(part.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    override suspend fun logServicePerformed(
        partId: Long?,
        partName: String,
        partType: TruckPartType,
        performedKm: Long,
        performedDateMillis: Long,
        partCost: Long,
        laborCost: Long,
        nextDueKm: Long?,
        nextDueDateMillis: Long?,
        notes: String,
        alsoLogExpense: Boolean
    ) {
        val now = System.currentTimeMillis()
        val existingParts = dao.getServicePartsOnce()
        val matchedPart = existingParts.firstOrNull {
            (partId != null && it.id == partId) || it.name.trim() == partName.trim()
        }

        val resolvedIntervalKm = if (nextDueKm != null && nextDueKm > performedKm) {
            nextDueKm - performedKm
        } else {
            matchedPart?.intervalKm
        }
        val computedNextKm = nextDueKm ?: resolvedIntervalKm?.let { performedKm + it }

        val targetPartId = if (matchedPart != null) {
            dao.updateServicePart(
                matchedPart.copy(
                    partType = partType.name,
                    intervalKm = resolvedIntervalKm ?: matchedPart.intervalKm,
                    lastPerformedKm = performedKm,
                    lastPerformedDateMillis = performedDateMillis,
                    nextDueKm = computedNextKm,
                    nextDueDateMillis = nextDueDateMillis,
                    lastPartCost = partCost,
                    lastLaborCost = laborCost,
                    notes = notes,
                    isRepairTask = false,
                    updatedAtMillis = now
                )
            )
            matchedPart.id
        } else {
            dao.insertServicePart(
                ServicePartEntity(
                    name = partName,
                    partType = partType.name,
                    intervalKm = resolvedIntervalKm,
                    lastPerformedKm = performedKm,
                    lastPerformedDateMillis = performedDateMillis,
                    nextDueKm = computedNextKm,
                    nextDueDateMillis = nextDueDateMillis,
                    lastPartCost = partCost,
                    lastLaborCost = laborCost,
                    notes = notes,
                    isRepairTask = false,
                    updatedAtMillis = now
                )
            )
        }

        dao.insertServiceRecord(
            ServiceRecordEntity(
                partId = targetPartId,
                partName = partName,
                partType = partType.name,
                performedDateMillis = performedDateMillis,
                performedKm = performedKm,
                partCost = partCost,
                laborCost = laborCost,
                nextDueKm = computedNextKm,
                nextDueDateMillis = nextDueDateMillis,
                notes = notes,
                updatedAtMillis = now
            )
        )

        // Update truck odometer if performedKm is higher
        val profile = dao.getTruckProfileOnce()
        if (profile != null && performedKm > profile.currentOdometerKm) {
            updateOdometer(performedKm, performedDateMillis)
        }

        if (alsoLogExpense) {
            if (partCost > 0) {
                dao.insertExpense(
                    ExpenseEntity(
                        title = "قطعه / $partName",
                        category = if (partType == TruckPartType.ENGINE && partName.contains("روغن")) {
                            ExpenseCategory.OIL_FILTER.name
                        } else {
                            ExpenseCategory.PARTS.name
                        },
                        amount = partCost,
                        dateMillis = performedDateMillis,
                        odometerKm = performedKm,
                        partType = partType.name,
                        updatedAtMillis = now
                    )
                )
            }
            if (laborCost > 0) {
                dao.insertExpense(
                    ExpenseEntity(
                        title = "دستمزد / $partName",
                        category = ExpenseCategory.LABOR.name,
                        amount = laborCost,
                        dateMillis = performedDateMillis,
                        odometerKm = performedKm,
                        partType = partType.name,
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    override suspend fun deleteServicePart(id: Long) = dao.deleteServicePart(id)
    override suspend fun deleteServiceRecord(id: Long) = dao.deleteServiceRecord(id)

    override suspend fun addTire(position: String, installedDateMillis: Long, installedKm: Long, cost: Long) {
        val now = System.currentTimeMillis()
        dao.insertTire(
            TireEntity(
                position = position,
                installedDateMillis = installedDateMillis,
                installedKm = installedKm,
                cost = cost,
                updatedAtMillis = now
            )
        )
        if (cost > 0) {
            dao.insertExpense(
                ExpenseEntity(
                    title = "لاستیک ($position)",
                    category = ExpenseCategory.TIRES.name,
                    amount = cost,
                    dateMillis = installedDateMillis,
                    odometerKm = installedKm,
                    partType = TruckPartType.TIRES.name,
                    updatedAtMillis = now
                )
            )
        }
    }

    override suspend fun deleteTire(id: Long) = dao.deleteTire(id)

    override suspend fun upsertDocument(document: DocumentEntity) {
        dao.insertDocument(document.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    override suspend fun deleteDocument(id: Long) = dao.deleteDocument(id)

    override suspend fun addFuelLog(
        liters: Double,
        amount: Long,
        odometerKm: Long,
        dateMillis: Long,
        alsoLogExpense: Boolean
    ) {
        val now = System.currentTimeMillis()
        dao.insertFuelLog(
            FuelLogEntity(
                liters = liters,
                amount = amount,
                odometerKm = odometerKm,
                dateMillis = dateMillis,
                updatedAtMillis = now
            )
        )
        val profile = dao.getTruckProfileOnce()
        if (profile != null && odometerKm > profile.currentOdometerKm) {
            updateOdometer(odometerKm, dateMillis)
        }
        if (alsoLogExpense && amount > 0) {
            dao.insertExpense(
                ExpenseEntity(
                    title = "سوخت (${liters.toInt()} لیتر)",
                    category = ExpenseCategory.FUEL.name,
                    amount = amount,
                    dateMillis = dateMillis,
                    odometerKm = odometerKm,
                    partType = TruckPartType.FUEL.name,
                    updatedAtMillis = now
                )
            )
        }
    }

    override suspend fun deleteFuelLog(id: Long) = dao.deleteFuelLog(id)

    override suspend fun addExpense(
        title: String,
        category: ExpenseCategory,
        amount: Long,
        dateMillis: Long,
        odometerKm: Long?,
        partType: TruckPartType?
    ) {
        dao.insertExpense(
            ExpenseEntity(
                title = title,
                category = category.name,
                amount = amount,
                dateMillis = dateMillis,
                odometerKm = odometerKm,
                partType = partType?.name
            )
        )
    }

    override suspend fun deleteExpense(id: Long) = dao.deleteExpense(id)

    override suspend fun addIncome(
        amount: Long,
        dateMillis: Long,
        origin: String,
        destination: String,
        notes: String
    ) {
        dao.insertIncome(
            IncomeEntity(
                amount = amount,
                dateMillis = dateMillis,
                origin = origin,
                destination = destination,
                notes = notes
            )
        )
    }

    override suspend fun deleteIncome(id: Long) = dao.deleteIncome(id)

    companion object {
        fun buildDefaultServicesForModel(
            brand: String,
            model: String,
            currentKm: Long,
            nowMillis: Long
        ): List<ServicePartEntity> {
            val isEuropeanHeavy = brand.contains("ولوو") || brand.contains("اسکانیا") ||
                brand.contains("بنز") || brand.contains("داف") || brand.contains("مان") || brand.contains("رنو")
            val oilInterval = if (isEuropeanHeavy) 20_000L else 12_000L
            val filterInterval = oilInterval
            val fuelFilterInterval = if (isEuropeanHeavy) 25_000L else 15_000L
            val gearboxInterval = 100_000L
            val diffInterval = 100_000L
            val brakeInterval = 50_000L

            return listOf(
                ServicePartEntity(
                    name = "روغن موتور",
                    partType = TruckPartType.ENGINE.name,
                    intervalKm = oilInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + oilInterval
                ),
                ServicePartEntity(
                    name = "فیلتر روغن و هوا",
                    partType = TruckPartType.ENGINE.name,
                    intervalKm = filterInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + filterInterval
                ),
                ServicePartEntity(
                    name = "فیلتر گازوئیل و آب‌گیر",
                    partType = TruckPartType.FUEL.name,
                    intervalKm = fuelFilterInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + fuelFilterInterval
                ),
                ServicePartEntity(
                    name = "روغن گیربکس",
                    partType = TruckPartType.DRIVETRAIN.name,
                    intervalKm = gearboxInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + gearboxInterval
                ),
                ServicePartEntity(
                    name = "روغن دیفرانسیل",
                    partType = TruckPartType.DRIVETRAIN.name,
                    intervalKm = diffInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + diffInterval
                ),
                ServicePartEntity(
                    name = "لنت و سرویس ترمز",
                    partType = TruckPartType.BRAKES.name,
                    intervalKm = brakeInterval,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + brakeInterval
                ),
                ServicePartEntity(
                    name = "تسمه، پولی و ضدیخ",
                    partType = TruckPartType.ENGINE.name,
                    intervalKm = 60_000L,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + 60_000L
                ),
                ServicePartEntity(
                    name = "باتری و سیستم برق کابین",
                    partType = TruckPartType.CABIN_DOCS.name,
                    intervalKm = 80_000L,
                    lastPerformedKm = currentKm,
                    lastPerformedDateMillis = nowMillis,
                    nextDueKm = currentKm + 80_000L
                )
            )
        }
    }
}
