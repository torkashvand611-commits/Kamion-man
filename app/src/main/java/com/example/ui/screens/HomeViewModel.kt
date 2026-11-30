package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ServicePartEntity
import com.example.data.local.ServiceRecordEntity
import com.example.data.local.TireEntity
import com.example.data.local.TruckProfileEntity
import com.example.data.repository.TruckRepository
import com.example.domain.PartStatus
import com.example.domain.ServiceStatusSummary
import com.example.domain.TruckCalculators
import com.example.domain.TruckPartType
import com.example.domain.UpcomingReminderItem
import com.example.util.JalaliCalendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val profile: TruckProfileEntity? = null,
    val serviceSummaries: List<ServiceStatusSummary> = emptyList(),
    val serviceRecords: List<ServiceRecordEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val tires: List<TireEntity> = emptyList(),
    val documents: List<DocumentEntity> = emptyList(),
    val partStatuses: Map<TruckPartType, PartStatus> = emptyMap(),
    val thisMonthExpenseToman: Long = 0L,
    val avgFuelConsumption: Double? = null,
    val nextServiceSummary: ServiceStatusSummary? = null,
    val upcomingReminders: List<UpcomingReminderItem> = emptyList(),
    val selectedPart: TruckPartType? = null
)

class HomeViewModel(
    private val repository: TruckRepository
) : ViewModel() {

    private val _selectedPart = MutableStateFlow<TruckPartType?>(null)

    private val coreDataFlow = combine(
        repository.observeTruckProfile(),
        repository.observeServiceParts(),
        repository.observeServiceRecords(),
        repository.observeTires(),
        repository.observeDocuments()
    ) { profile, parts, records, tires, docs ->
        CoreTuple(profile, parts, records, tires, docs)
    }

    private val extraDataFlow = combine(
        repository.observeFuelLogs(),
        repository.observeExpenses(),
        repository.observeOdometerHistory(),
        _selectedPart
    ) { fuels, expenses, odoHistory, selectedPart ->
        ExtraTuple(fuels, expenses, odoHistory, selectedPart)
    }

    val uiState: StateFlow<HomeUiState> = combine(coreDataFlow, extraDataFlow) { core, extra ->
        val profile = core.profile
        val now = System.currentTimeMillis()
        val avgDailyKm = TruckCalculators.computeAverageDailyKm(extra.odoHistory)
        val currentOdo = profile?.currentOdometerKm ?: 0L

        val summaries = core.parts
            .map { TruckCalculators.evaluateService(it, currentOdo, avgDailyKm, now) }
            .sortedWith(compareBy<ServiceStatusSummary> { it.status.priority }.thenBy { it.remainingKm ?: Long.MAX_VALUE })

        val partStatuses = TruckCalculators.computePartStatusesMap(
            services = summaries,
            documents = core.docs,
            tiresCount = core.tires.size,
            nowMillis = now
        )

        val todayJalali = JalaliCalendar.today()
        val monthExpense = extra.expenses
            .filter { TruckCalculators.isSameJalaliMonth(it.dateMillis, todayJalali) }
            .sumOf { it.amount }

        val (_, avgFuel) = TruckCalculators.evaluateFuelLogs(extra.fuels)
        val reminders = TruckCalculators.buildUpcomingReminders(profile, summaries, core.docs, now)

        HomeUiState(
            isLoading = false,
            profile = profile,
            serviceSummaries = summaries,
            serviceRecords = core.records,
            expenses = extra.expenses,
            tires = core.tires,
            documents = core.docs,
            partStatuses = partStatuses,
            thisMonthExpenseToman = monthExpense,
            avgFuelConsumption = avgFuel,
            nextServiceSummary = summaries.firstOrNull(),
            upcomingReminders = reminders,
            selectedPart = extra.selectedPart
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun selectPart(part: TruckPartType?) {
        _selectedPart.value = part
    }

    fun updateOdometer(newKm: Long) {
        viewModelScope.launch {
            repository.updateOdometer(newKm)
        }
    }

    fun logService(
        partId: Long?,
        partName: String,
        partType: TruckPartType,
        performedKm: Long,
        performedDateMillis: Long,
        partCost: Long,
        laborCost: Long,
        nextDueKm: Long?,
        nextDueDateMillis: Long?,
        notes: String
    ) {
        viewModelScope.launch {
            repository.logServicePerformed(
                partId = partId,
                partName = partName,
                partType = partType,
                performedKm = performedKm,
                performedDateMillis = performedDateMillis,
                partCost = partCost,
                laborCost = laborCost,
                nextDueKm = nextDueKm,
                nextDueDateMillis = nextDueDateMillis,
                notes = notes
            )
        }
    }

    fun addTire(position: String, installedDateMillis: Long, installedKm: Long, cost: Long) {
        viewModelScope.launch {
            repository.addTire(position, installedDateMillis, installedKm, cost)
        }
    }

    fun deleteServiceRecord(id: Long) {
        viewModelScope.launch { repository.deleteServiceRecord(id) }
    }

    fun deleteTire(id: Long) {
        viewModelScope.launch { repository.deleteTire(id) }
    }

    private data class CoreTuple(
        val profile: TruckProfileEntity?,
        val parts: List<ServicePartEntity>,
        val records: List<ServiceRecordEntity>,
        val tires: List<TireEntity>,
        val docs: List<DocumentEntity>
    )

    private data class ExtraTuple(
        val fuels: List<com.example.data.local.FuelLogEntity>,
        val expenses: List<ExpenseEntity>,
        val odoHistory: List<com.example.data.local.OdometerHistoryEntity>,
        val selectedPart: TruckPartType?
    )

    companion object {
        fun factory(repository: TruckRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(repository) as T
                }
            }
    }
}
