package com.example.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.IncomeEntity
import com.example.data.local.OdometerHistoryEntity
import com.example.data.local.TruckProfileEntity
import com.example.data.repository.TruckRepository
import com.example.domain.ExpenseCategory
import com.example.domain.FuelEntryWithConsumption
import com.example.domain.TruckCalculators
import com.example.util.JalaliCalendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FinanceTab(val label: String) {
    EXPENSES("هزینه"),
    FUEL("سوخت"),
    INCOME("درآمد")
}

data class CategorySpendItem(
    val category: ExpenseCategory,
    val totalToman: Long,
    val fractionOfMax: Float
)

data class FinanceUiState(
    val selectedTab: FinanceTab = FinanceTab.EXPENSES,
    val currentOdometerKm: Long = 0L,
    val expenses: List<ExpenseEntity> = emptyList(),
    val fuelEntries: List<FuelEntryWithConsumption> = emptyList(),
    val incomes: List<IncomeEntity> = emptyList(),
    val monthExpenseToman: Long = 0L,
    val yearExpenseToman: Long = 0L,
    val monthIncomeToman: Long = 0L,
    val monthNetProfitToman: Long = 0L,
    val avgFuelLitersPer100Km: Double? = null,
    val hasRecentFuelSpike: Boolean = false,
    val costPerKmToman: Long? = null,
    val categoryBreakdown: List<CategorySpendItem> = emptyList()
)

class FinanceViewModel(
    private val repository: TruckRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(FinanceTab.EXPENSES)

    private val baseFlow = combine(
        repository.observeTruckProfile(),
        repository.observeExpenses(),
        repository.observeFuelLogs(),
        repository.observeIncomes(),
        repository.observeOdometerHistory()
    ) { profile, expenses, fuels, incomes, odoHistory ->
        FinDataTuple(profile, expenses, fuels, incomes, odoHistory)
    }

    val uiState: StateFlow<FinanceUiState> = combine(baseFlow, _selectedTab) { data, tab ->
        val today = JalaliCalendar.today()
        val monthExpense = data.expenses
            .filter { TruckCalculators.isSameJalaliMonth(it.dateMillis, today) }
            .sumOf { it.amount }
        val yearExpense = data.expenses
            .filter { TruckCalculators.isSameJalaliYear(it.dateMillis, today.year) }
            .sumOf { it.amount }
        val monthIncome = data.incomes
            .filter { TruckCalculators.isSameJalaliMonth(it.dateMillis, today) }
            .sumOf { it.amount }

        val (evaluatedFuel, avgFuel) = TruckCalculators.evaluateFuelLogs(data.fuels)
        val hasSpike = evaluatedFuel.firstOrNull()?.isSpike == true

        // Cost per km calculated from total maintenance/operating expenses over tracked odometer span
        val costPerKm = computeCostPerKm(data.expenses, data.odoHistory, data.profile)

        val categorySums = ExpenseCategory.entries.map { cat ->
            cat to data.expenses.filter { it.category == cat.name }.sumOf { it.amount }
        }.filter { it.second > 0L }.sortedByDescending { it.second }

        val maxCat = (categorySums.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
        val breakdown = categorySums.map { (cat, sum) ->
            CategorySpendItem(cat, sum, sum.toFloat() / maxCat.toFloat())
        }

        FinanceUiState(
            selectedTab = tab,
            currentOdometerKm = data.profile?.currentOdometerKm ?: 0L,
            expenses = data.expenses,
            fuelEntries = evaluatedFuel,
            incomes = data.incomes,
            monthExpenseToman = monthExpense,
            yearExpenseToman = yearExpense,
            monthIncomeToman = monthIncome,
            monthNetProfitToman = monthIncome - monthExpense,
            avgFuelLitersPer100Km = avgFuel,
            hasRecentFuelSpike = hasSpike,
            costPerKmToman = costPerKm,
            categoryBreakdown = breakdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FinanceUiState()
    )

    fun selectTab(tab: FinanceTab) {
        _selectedTab.value = tab
    }

    fun addExpense(
        title: String,
        category: ExpenseCategory,
        amount: Long,
        dateMillis: Long,
        odometerKm: Long?
    ) {
        viewModelScope.launch {
            repository.addExpense(title, category, amount, dateMillis, odometerKm)
        }
    }

    fun deleteExpense(id: Long) {
        viewModelScope.launch { repository.deleteExpense(id) }
    }

    fun addFuel(liters: Double, amount: Long, odometerKm: Long, dateMillis: Long) {
        viewModelScope.launch {
            repository.addFuelLog(liters, amount, odometerKm, dateMillis, alsoLogExpense = true)
        }
    }

    fun deleteFuel(id: Long) {
        viewModelScope.launch { repository.deleteFuelLog(id) }
    }

    fun addIncome(amount: Long, dateMillis: Long, origin: String, destination: String) {
        viewModelScope.launch {
            repository.addIncome(amount, dateMillis, origin, destination)
        }
    }

    fun deleteIncome(id: Long) {
        viewModelScope.launch { repository.deleteIncome(id) }
    }

    private fun computeCostPerKm(
        expenses: List<ExpenseEntity>,
        history: List<OdometerHistoryEntity>,
        profile: TruckProfileEntity?
    ): Long? {
        if (expenses.isEmpty()) return null
        val totalExpenses = expenses.sumOf { it.amount }
        val minOdo = history.minOfOrNull { it.odometerKm } ?: profile?.currentOdometerKm ?: return null
        val maxOdo = maxOf(history.maxOfOrNull { it.odometerKm } ?: 0L, profile?.currentOdometerKm ?: 0L)
        val span = maxOdo - minOdo
        if (span < 100L) return null
        return totalExpenses / span
    }

    private data class FinDataTuple(
        val profile: TruckProfileEntity?,
        val expenses: List<ExpenseEntity>,
        val fuels: List<FuelLogEntity>,
        val incomes: List<IncomeEntity>,
        val odoHistory: List<OdometerHistoryEntity>
    )

    companion object {
        fun factory(repository: TruckRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FinanceViewModel(repository) as T
                }
            }
    }
}
