package com.example.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.DocumentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FuelLogEntity
import com.example.data.local.IncomeEntity
import com.example.data.local.OdometerHistoryEntity
import com.example.data.local.ServicePartEntity
import com.example.data.local.ServiceRecordEntity
import com.example.data.local.TruckProfileEntity
import com.example.data.repository.TruckRepository
import com.example.domain.PartStatus
import com.example.domain.TruckCalculators
import com.example.domain.UpcomingReminderItem
import com.example.ui.theme.PrimaryOrange
import com.example.ui.theme.StatusNormalGreen
import com.example.ui.theme.StatusOverdueRed
import com.example.ui.theme.StatusSoonYellow
import com.example.util.JalaliCalendar
import com.example.util.JalaliDate
import com.example.util.formatToman
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.TimeUnit

enum class CalendarEventType(val label: String, val dotColor: Color) {
    SERVICE("سرویس", PrimaryOrange),
    DOCUMENT("مدارک", StatusOverdueRed),
    EXPENSE("هزینه", StatusSoonYellow),
    INCOME("درآمد", StatusNormalGreen)
}

data class CalendarDayEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: CalendarEventType,
    val status: PartStatus? = null
)

data class CalendarUiState(
    val currentMonthYear: Int = JalaliCalendar.today().year,
    val currentMonth: Int = JalaliCalendar.today().month,
    val selectedDate: JalaliDate = JalaliCalendar.today(),
    val upcomingReminders: List<UpcomingReminderItem> = emptyList(),
    val dayDots: Map<Int, Set<CalendarEventType>> = emptyMap(),
    val selectedDayEvents: List<CalendarDayEvent> = emptyList(),
    val avgDailyKm: Double = 300.0
)

class CalendarViewModel(
    repository: TruckRepository
) : ViewModel() {

    private val today = JalaliCalendar.today()
    private val _displayedMonth = MutableStateFlow(today.year to today.month)
    private val _selectedDate = MutableStateFlow(today)

    private val baseDataFlow = combine(
        repository.observeTruckProfile(),
        repository.observeServiceParts(),
        repository.observeServiceRecords(),
        repository.observeDocuments(),
        repository.observeOdometerHistory()
    ) { profile, parts, records, docs, history ->
        CalCore(profile, parts, records, docs, history)
    }

    private val financeDataFlow = combine(
        repository.observeExpenses(),
        repository.observeIncomes(),
        repository.observeFuelLogs(),
        _displayedMonth,
        _selectedDate
    ) { expenses, incomes, fuels, monthPair, selectedDate ->
        CalExtra(expenses, incomes, fuels, monthPair.first, monthPair.second, selectedDate)
    }

    val uiState: StateFlow<CalendarUiState> = combine(baseDataFlow, financeDataFlow) { core, extra ->
        val now = System.currentTimeMillis()
        val avgDailyKm = TruckCalculators.computeAverageDailyKm(core.history)
        val currentOdo = core.profile?.currentOdometerKm ?: 0L
        val summaries = core.parts.map { TruckCalculators.evaluateService(it, currentOdo, avgDailyKm, now) }
        val reminders = TruckCalculators.buildUpcomingReminders(core.profile, summaries, core.docs, now)

        val allEventsByDate = mutableMapOf<JalaliDate, MutableList<CalendarDayEvent>>()
        fun addEvent(date: JalaliDate, event: CalendarDayEvent) {
            allEventsByDate.getOrPut(date) { mutableListOf() }.add(event)
        }

        // Estimated/scheduled future services
        summaries.forEach { s ->
            s.estimatedDueMillis?.let { estMillis ->
                val jDate = JalaliCalendar.fromMillis(estMillis)
                addEvent(
                    jDate,
                    CalendarDayEvent(
                        id = "est_${s.part.id}",
                        title = "موعد تخمینی: ${s.part.name}",
                        subtitle = s.statusDescription,
                        type = CalendarEventType.SERVICE,
                        status = s.status
                    )
                )
            }
        }

        // Past performed service records
        core.records.forEach { r ->
            val jDate = JalaliCalendar.fromMillis(r.performedDateMillis)
            addEvent(
                jDate,
                CalendarDayEvent(
                    id = "rec_${r.id}",
                    title = "انجام سرویس: ${r.partName}",
                    subtitle = formatToman(r.partCost + r.laborCost),
                    type = CalendarEventType.SERVICE,
                    status = PartStatus.NORMAL
                )
            )
        }

        // Documents (expiry date + 30 day + 7 day reminders)
        core.docs.forEach { doc ->
            val expDate = JalaliCalendar.fromMillis(doc.expiryDateMillis)
            addEvent(
                expDate,
                CalendarDayEvent(
                    id = "doc_exp_${doc.id}",
                    title = "انقضای ${doc.title}",
                    subtitle = "تاریخ انقضا",
                    type = CalendarEventType.DOCUMENT,
                    status = PartStatus.OVERDUE
                )
            )
            val d7 = JalaliCalendar.fromMillis(doc.expiryDateMillis - TimeUnit.DAYS.toMillis(7))
            addEvent(
                d7,
                CalendarDayEvent(
                    id = "doc_7_${doc.id}",
                    title = "یادآور ۷ روزه ${doc.title}",
                    subtitle = "۷ روز تا انقضا",
                    type = CalendarEventType.DOCUMENT,
                    status = PartStatus.DUE
                )
            )
            val d30 = JalaliCalendar.fromMillis(doc.expiryDateMillis - TimeUnit.DAYS.toMillis(30))
            addEvent(
                d30,
                CalendarDayEvent(
                    id = "doc_30_${doc.id}",
                    title = "یادآور ۳۰ روزه ${doc.title}",
                    subtitle = "۳۰ روز تا انقضا",
                    type = CalendarEventType.DOCUMENT,
                    status = PartStatus.SOON
                )
            )
        }

        // Expenses
        extra.expenses.forEach { exp ->
            val jDate = JalaliCalendar.fromMillis(exp.dateMillis)
            addEvent(
                jDate,
                CalendarDayEvent(
                    id = "exp_${exp.id}",
                    title = exp.title,
                    subtitle = formatToman(exp.amount),
                    type = CalendarEventType.EXPENSE
                )
            )
        }

        // Incomes
        extra.incomes.forEach { inc ->
            val jDate = JalaliCalendar.fromMillis(inc.dateMillis)
            val routeLabel = if (inc.origin.isNotBlank() || inc.destination.isNotBlank()) {
                "${inc.origin} به ${inc.destination}"
            } else "کرایه سفر"
            addEvent(
                jDate,
                CalendarDayEvent(
                    id = "inc_${inc.id}",
                    title = routeLabel,
                    subtitle = "+ ${formatToman(inc.amount)}",
                    type = CalendarEventType.INCOME
                )
            )
        }

        // Dots for displayed month
        val dots = mutableMapOf<Int, MutableSet<CalendarEventType>>()
        allEventsByDate.forEach { (date, events) ->
            if (date.year == extra.year && date.month == extra.month) {
                val set = dots.getOrPut(date.day) { mutableSetOf() }
                events.forEach { set.add(it.type) }
            }
        }

        CalendarUiState(
            currentMonthYear = extra.year,
            currentMonth = extra.month,
            selectedDate = extra.selectedDate,
            upcomingReminders = reminders,
            dayDots = dots,
            selectedDayEvents = allEventsByDate[extra.selectedDate].orEmpty(),
            avgDailyKm = avgDailyKm
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CalendarUiState()
    )

    fun previousMonth() {
        val (y, m) = _displayedMonth.value
        _displayedMonth.value = if (m == 1) (y - 1) to 12 else y to (m - 1)
    }

    fun nextMonth() {
        val (y, m) = _displayedMonth.value
        _displayedMonth.value = if (m == 12) (y + 1) to 1 else y to (m + 1)
    }

    fun selectDay(day: Int) {
        val (y, m) = _displayedMonth.value
        _selectedDate.value = JalaliDate(y, m, day)
    }

    private data class CalCore(
        val profile: TruckProfileEntity?,
        val parts: List<ServicePartEntity>,
        val records: List<ServiceRecordEntity>,
        val docs: List<DocumentEntity>,
        val history: List<OdometerHistoryEntity>
    )

    private data class CalExtra(
        val expenses: List<ExpenseEntity>,
        val incomes: List<IncomeEntity>,
        val fuels: List<FuelLogEntity>,
        val year: Int,
        val month: Int,
        val selectedDate: JalaliDate
    )

    companion object {
        fun factory(repository: TruckRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CalendarViewModel(repository) as T
                }
            }
    }
}
