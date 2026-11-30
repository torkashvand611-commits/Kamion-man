package com.example.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AssistantLogType
import com.example.data.ai.AssistantMode
import com.example.data.ai.ParsedLogDraft
import com.example.data.ai.SuggestedAction
import com.example.data.ai.SuggestedActionType
import com.example.data.ai.TruckAiRepository
import com.example.data.local.ServicePartEntity
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.TruckRepository
import com.example.domain.ExpenseCategory
import com.example.domain.TruckCalculators
import com.example.domain.TruckPartType
import com.example.util.JalaliCalendar
import com.example.util.formatKm
import com.example.util.toPersianDigits
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class ChatMessageItem(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isDangerousWarning: Boolean = false,
    val suggestedActions: List<SuggestedAction> = emptyList(),
    val pendingDraft: ParsedLogDraft? = null,
    val isDraftConfirmed: Boolean = false,
    val isError: Boolean = false
)

data class AssistantUiState(
    val messages: List<ChatMessageItem> = listOf(
        ChatMessageItem(
            isUser = false,
            text = "سلام! هر سرویس، هزینه، سوخت‌گیری یا کرایه‌ای را بگویید تا خلاصه آن را برای تأیید آماده کنم؛ یا درباره خرابی و چراغ‌های داشبورد بپرسید."
        )
    ),
    val isLoading: Boolean = false,
    val isListening: Boolean = false,
    val partialSpeechText: String = "",
    val dailyUsed: Int = 0,
    val dailyLimit: Int = 30,
    val isOnline: Boolean = true,
    val currentOdometerKm: Long = 0L,
    val statusBanner: String? = null
)

class AssistantViewModel(
    private val appContext: Context,
    private val repository: TruckRepository,
    private val aiRepository: TruckAiRepository,
    private val preferences: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.preferencesFlow.collect { prefs ->
                _uiState.update {
                    it.copy(
                        dailyUsed = prefs.dailyAiUsed,
                        dailyLimit = prefs.dailyAiLimit
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.observeTruckProfile().collect { profile ->
                if (profile != null) {
                    _uiState.update { it.copy(currentOdometerKm = profile.currentOdometerKm) }
                }
            }
        }
        refreshConnectivity()
    }

    fun refreshConnectivity() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val online = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        _uiState.update { it.copy(isOnline = online) }
    }

    fun setListening(listening: Boolean, partialText: String = "") {
        _uiState.update { it.copy(isListening = listening, partialSpeechText = partialText) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank() || _uiState.value.isLoading) return

        refreshConnectivity()
        val userMsg = ChatMessageItem(isUser = true, text = trimmed)
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                partialSpeechText = "",
                statusBanner = null
            )
        }

        if (!_uiState.value.isOnline) {
            _uiState.update {
                it.copy(
                    messages = it.messages + ChatMessageItem(
                        isUser = false,
                        text = "اتصال اینترنت برقرار نیست. می‌توانید با دکمه‌های فرم ساده زیر اطلاعات را آفلاین ثبت کنید.",
                        isError = true
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            val allowed = preferences.consumeAiQuotaIfAllowed()
            if (!allowed) {
                _uiState.update {
                    it.copy(
                        messages = it.messages + ChatMessageItem(
                            isUser = false,
                            text = "سقف پرسش روزانه (${it.dailyLimit.toString().toPersianDigits()} پیام) پر شده است. از بخش پروفایل می‌توانید سقف روزانه را تنظیم کنید یا از فرم‌های سریع استفاده کنید.",
                            isError = true
                        )
                    )
                }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true) }
            try {
                val contextSummary = buildTruckContextSummary()
                val recentHistory = _uiState.value.messages
                    .takeLast(6)
                    .joinToString("\n") { (if (it.isUser) "راننده: " else "دستیار: ") + it.text }

                val result = aiRepository.analyzeDriverMessage(
                    userMessage = trimmed,
                    truckContextSummary = contextSummary,
                    recentHistorySummary = recentHistory
                )

                result.fold(
                    onSuccess = { aiResp ->
                        val replyMsg = ChatMessageItem(
                            isUser = false,
                            text = aiResp.replyText.ifBlank {
                                if (aiResp.mode == AssistantMode.LOG_ENTRY) {
                                    "اطلاعات آماده ثبت است. لطفاً بررسی و تأیید کنید."
                                } else {
                                    "پاسخ آماده شد."
                                }
                            },
                            isDangerousWarning = aiResp.isDangerousSafetyWarning,
                            suggestedActions = aiResp.suggestedActions,
                            pendingDraft = aiResp.logDraft
                        )
                        _uiState.update { it.copy(isLoading = false, messages = it.messages + replyMsg) }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                messages = it.messages + ChatMessageItem(
                                    isUser = false,
                                    text = err.message ?: "خطا در دریافت پاسخ هوشمند.",
                                    isError = true
                                )
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        messages = it.messages + ChatMessageItem(
                            isUser = false,
                            text = e.localizedMessage ?: "خطای غیرمنتظره در دستیار.",
                            isError = true
                        )
                    )
                }
            }
        }
    }

    fun confirmDraft(
        messageId: String,
        logType: AssistantLogType,
        title: String,
        amountToman: Long?,
        odometerKm: Long?,
        liters: Double?,
        category: ExpenseCategory,
        dateMillis: Long,
        origin: String,
        destination: String
    ) {
        viewModelScope.launch {
            val currentOdo = repository.getTruckProfileOnce()?.currentOdometerKm ?: 0L
            val resolvedOdo = odometerKm ?: currentOdo
            val resolvedAmt = amountToman ?: 0L

            when (logType) {
                AssistantLogType.SERVICE -> {
                    val existingParts = repository.getServicePartsOnce()
                    val matched = existingParts.firstOrNull {
                        it.name.contains(title, ignoreCase = true) || title.contains(it.name, ignoreCase = true)
                    }
                    val partType = matched?.let {
                        runCatching { TruckPartType.valueOf(it.partType) }.getOrNull()
                    } ?: TruckPartType.ENGINE
                    val nextKm = matched?.intervalKm?.let { resolvedOdo + it }
                    repository.logServicePerformed(
                        partId = matched?.id,
                        partName = matched?.name ?: title,
                        partType = partType,
                        performedKm = resolvedOdo,
                        performedDateMillis = dateMillis,
                        partCost = resolvedAmt,
                        laborCost = 0L,
                        nextDueKm = nextKm,
                        nextDueDateMillis = null,
                        notes = "ثبت با دستیار",
                        alsoLogExpense = resolvedAmt > 0L
                    )
                }
                AssistantLogType.EXPENSE -> {
                    repository.addExpense(
                        title = title,
                        category = category,
                        amount = resolvedAmt,
                        dateMillis = dateMillis,
                        odometerKm = odometerKm
                    )
                }
                AssistantLogType.FUEL -> {
                    repository.addFuelLog(
                        liters = liters ?: 0.0,
                        amount = resolvedAmt,
                        odometerKm = resolvedOdo,
                        dateMillis = dateMillis,
                        alsoLogExpense = true
                    )
                }
                AssistantLogType.INCOME -> {
                    repository.addIncome(
                        amount = resolvedAmt,
                        dateMillis = dateMillis,
                        origin = origin,
                        destination = destination,
                        notes = title
                    )
                }
            }

            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id == messageId) msg.copy(isDraftConfirmed = true) else msg
                    },
                    statusBanner = "«$title» با موفقیت ثبت شد و یادآوری‌ها به‌روز شدند."
                )
            }
        }
    }

    fun executeSuggestedAction(action: SuggestedAction) {
        viewModelScope.launch {
            val profile = repository.getTruckProfileOnce()
            val currentOdo = profile?.currentOdometerKm ?: 0L
            val now = System.currentTimeMillis()
            when (action.type) {
                SuggestedActionType.ADD_REMINDER -> {
                    repository.saveServicePart(
                        ServicePartEntity(
                            name = action.title,
                            partType = TruckPartType.ENGINE.name,
                            lastPerformedKm = currentOdo,
                            lastPerformedDateMillis = now,
                            nextDueKm = currentOdo + 5000L,
                            nextDueDateMillis = now + 7L * 24 * 60 * 60 * 1000,
                            notes = "یادآوری پیشنهادی دستیار"
                        )
                    )
                    _uiState.update { it.copy(statusBanner = "یادآوری «${action.title}» اضافه شد.") }
                }
                SuggestedActionType.ADD_REPAIR_TASK -> {
                    repository.saveServicePart(
                        ServicePartEntity(
                            name = action.title,
                            partType = TruckPartType.ENGINE.name,
                            lastPerformedKm = currentOdo,
                            lastPerformedDateMillis = now,
                            isRepairTask = true,
                            notes = "افزوده‌شده از پرسش و پاسخ دستیار"
                        )
                    )
                    _uiState.update { it.copy(statusBanner = "«${action.title}» به کارهای تعمیر اضافه شد.") }
                }
                SuggestedActionType.LOG_EXPENSE -> {
                    repository.addExpense(
                        title = action.title,
                        category = ExpenseCategory.REPAIR,
                        amount = action.estimatedAmount ?: 0L,
                        dateMillis = now,
                        odometerKm = currentOdo
                    )
                    _uiState.update { it.copy(statusBanner = "هزینه «${action.title}» ثبت شد.") }
                }
            }
        }
    }

    private suspend fun buildTruckContextSummary(): String {
        val profile = repository.getTruckProfileOnce()
        val parts = repository.getServicePartsOnce()
        val docs = repository.getDocumentsOnce()
        val history = repository.observeOdometerHistory().first()
        val avgDaily = TruckCalculators.computeAverageDailyKm(history)
        val now = System.currentTimeMillis()

        return buildString {
            if (profile != null) {
                appendLine("کامیون: ${profile.brand} ${profile.model} سال ${profile.buildYear}")
                appendLine("کیلومتر فعلی: ${formatKm(profile.currentOdometerKm)}")
            }
            if (parts.isNotEmpty()) {
                appendLine("فهرست سرویس‌های کامیون:")
                parts.forEach { p ->
                    val eval = TruckCalculators.evaluateService(p, profile?.currentOdometerKm ?: 0L, avgDaily, now)
                    appendLine("- ${p.name} (${eval.status.persianLabel}: ${eval.statusDescription})")
                }
            }
            if (docs.isNotEmpty()) {
                appendLine("مدارک:")
                docs.forEach { d ->
                    val (st, days) = TruckCalculators.evaluateDocumentStatus(d, now)
                    appendLine("- ${d.title}: ${st.persianLabel} ($days روز تا انقضا، انقضا ${JalaliCalendar.fromMillis(d.expiryDateMillis).formatNumeric()})")
                }
            }
        }
    }

    companion object {
        fun factory(
            context: Context,
            repository: TruckRepository,
            aiRepository: TruckAiRepository,
            preferences: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AssistantViewModel(context.applicationContext, repository, aiRepository, preferences) as T
            }
        }
    }
}
