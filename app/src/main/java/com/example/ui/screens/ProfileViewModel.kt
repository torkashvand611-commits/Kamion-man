package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupManager
import com.example.data.local.DocumentEntity
import com.example.data.local.TruckProfileEntity
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.TruckRepository
import com.example.domain.PartStatus
import com.example.domain.TruckCalculators
import com.example.util.toPersianDigits
import com.example.worker.ReminderWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DocumentWithStatus(
    val doc: DocumentEntity,
    val status: PartStatus,
    val daysLeft: Int
)

data class ProfileUiState(
    val profile: TruckProfileEntity? = null,
    val serviceCount: Int = 0,
    val documents: List<DocumentWithStatus> = emptyList(),
    val expiringDocuments: List<DocumentWithStatus> = emptyList(),
    val preferences: UserPreferences = UserPreferences(),
    val feedbackMessage: String? = null
)

class ProfileViewModel(
    private val appContext: Context,
    private val repository: TruckRepository,
    private val preferences: UserPreferencesRepository,
    private val backupManager: BackupManager
) : ViewModel() {

    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        repository.observeTruckProfile(),
        repository.observeServiceParts(),
        repository.observeDocuments(),
        preferences.preferencesFlow,
        _feedback
    ) { profile, parts, docs, prefs, feedback ->
        val now = System.currentTimeMillis()
        val evaluatedDocs = docs.map { doc ->
            val (status, days) = TruckCalculators.evaluateDocumentStatus(doc, now)
            DocumentWithStatus(doc, status, days)
        }
        val expiring = evaluatedDocs.filter { it.daysLeft <= 30 }

        ProfileUiState(
            profile = profile,
            serviceCount = parts.size,
            documents = evaluatedDocs,
            expiringDocuments = expiring,
            preferences = prefs,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProfileUiState()
    )

    fun clearFeedback() {
        _feedback.value = null
    }

    fun updateProfile(driverName: String, brand: String, model: String, buildYear: Int, odometerKm: Long) {
        viewModelScope.launch {
            val current = repository.getTruckProfileOnce() ?: return@launch
            repository.updateTruckProfile(
                current.copy(
                    driverName = driverName.ifBlank { "راننده عزیز" },
                    brand = brand,
                    model = model,
                    buildYear = buildYear,
                    currentOdometerKm = odometerKm
                )
            )
            _feedback.value = "مشخصات کامیون ذخیره شد."
        }
    }

    fun upsertDocument(id: Long = 0, title: String, expiryDateMillis: Long, isDefault: Boolean = false) {
        viewModelScope.launch {
            repository.upsertDocument(
                DocumentEntity(
                    id = id,
                    title = title,
                    expiryDateMillis = expiryDateMillis,
                    isDefault = isDefault
                )
            )
            _feedback.value = "مدرک «$title» ثبت شد و یادآوری ۳۰ و ۷ روزه فعال است."
        }
    }

    fun deleteDocument(id: Long) {
        viewModelScope.launch {
            repository.deleteDocument(id)
        }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(enabled) }
    }

    fun setOdometerReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setOdometerReminderEnabled(enabled) }
    }

    fun setReminderHour(hour: Int) {
        viewModelScope.launch { preferences.setReminderHour(hour) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setReminderSoundEnabled(enabled) }
    }

    fun setVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setReminderVibrationEnabled(enabled) }
    }

    fun setDailyAiLimit(limit: Int) {
        viewModelScope.launch { preferences.setDailyAiLimit(limit) }
    }

    fun testReminderNow() {
        val prefs = uiState.value.preferences
        ReminderWorker.sendTestNotification(appContext, prefs.reminderSoundEnabled, prefs.reminderVibrationEnabled)
        ReminderWorker.runImmediateCheck(appContext)
        _feedback.value = "اعلان آزمایشی ارسال شد."
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.exportToUri(uri)
            _feedback.value = res.fold(
                onSuccess = { count -> "فایل پشتیبان با ${count.toString().toPersianDigits()} رکورد ذخیره شد." },
                onFailure = { err -> err.message ?: "خطا در ذخیره فایل پشتیبان." }
            )
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            val res = backupManager.importFromUri(uri)
            _feedback.value = res.fold(
                onSuccess = { count -> "بازیابی با موفقیت انجام شد (${count.toString().toPersianDigits()} رکورد)." },
                onFailure = { err -> err.message ?: "فایل پشتیبان معتبر نیست." }
            )
        }
    }

    companion object {
        fun factory(
            context: Context,
            repository: TruckRepository,
            preferences: UserPreferencesRepository,
            backupManager: BackupManager
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProfileViewModel(context.applicationContext, repository, preferences, backupManager) as T
            }
        }
    }
}
