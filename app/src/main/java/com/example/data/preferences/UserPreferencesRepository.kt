package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.JalaliCalendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "my_truck_prefs")

data class UserPreferences(
    val isDarkMode: Boolean = false,
    val odometerReminderEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderSoundEnabled: Boolean = true,
    val reminderVibrationEnabled: Boolean = true,
    val dailyAiLimit: Int = 30,
    val dailyAiUsed: Int = 0,
    val lastAiUsageDateKey: String = "",
    val lastSevenDayReminderNotifiedMillis: Long = 0L,
    val batteryPromptDismissed: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val IS_DARK_MODE = booleanPreferencesKey("is_dark_mode")
        val ODOMETER_REMINDER_ENABLED = booleanPreferencesKey("odometer_reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_SOUND_ENABLED = booleanPreferencesKey("reminder_sound_enabled")
        val REMINDER_VIBRATION_ENABLED = booleanPreferencesKey("reminder_vibration_enabled")
        val DAILY_AI_LIMIT = intPreferencesKey("daily_ai_limit")
        val DAILY_AI_USED = intPreferencesKey("daily_ai_used")
        val LAST_AI_USAGE_DATE = stringPreferencesKey("last_ai_usage_date")
        val LAST_SEVEN_DAY_NOTIFIED = longPreferencesKey("last_seven_day_notified")
        val BATTERY_PROMPT_DISMISSED = booleanPreferencesKey("battery_prompt_dismissed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val todayKey = JalaliCalendar.today().formatNumeric()
        val storedDate = prefs[Keys.LAST_AI_USAGE_DATE] ?: ""
        val usedToday = if (storedDate == todayKey) prefs[Keys.DAILY_AI_USED] ?: 0 else 0

        UserPreferences(
            isDarkMode = prefs[Keys.IS_DARK_MODE] ?: false,
            odometerReminderEnabled = prefs[Keys.ODOMETER_REMINDER_ENABLED] ?: true,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 9,
            reminderSoundEnabled = prefs[Keys.REMINDER_SOUND_ENABLED] ?: true,
            reminderVibrationEnabled = prefs[Keys.REMINDER_VIBRATION_ENABLED] ?: true,
            dailyAiLimit = prefs[Keys.DAILY_AI_LIMIT] ?: 30,
            dailyAiUsed = usedToday,
            lastAiUsageDateKey = todayKey,
            lastSevenDayReminderNotifiedMillis = prefs[Keys.LAST_SEVEN_DAY_NOTIFIED] ?: 0L,
            batteryPromptDismissed = prefs[Keys.BATTERY_PROMPT_DISMISSED] ?: false
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.IS_DARK_MODE] = enabled }
    }

    suspend fun setOdometerReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ODOMETER_REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderHour(hour: Int) {
        context.dataStore.edit { it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23) }
    }

    suspend fun setReminderSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_SOUND_ENABLED] = enabled }
    }

    suspend fun setReminderVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_VIBRATION_ENABLED] = enabled }
    }

    suspend fun setDailyAiLimit(limit: Int) {
        context.dataStore.edit { it[Keys.DAILY_AI_LIMIT] = limit.coerceIn(5, 200) }
    }

    suspend fun consumeAiQuotaIfAllowed(): Boolean {
        val todayKey = JalaliCalendar.today().formatNumeric()
        var allowed = false
        context.dataStore.edit { prefs ->
            val limit = prefs[Keys.DAILY_AI_LIMIT] ?: 30
            val storedDate = prefs[Keys.LAST_AI_USAGE_DATE] ?: ""
            val currentUsed = if (storedDate == todayKey) prefs[Keys.DAILY_AI_USED] ?: 0 else 0
            if (currentUsed < limit) {
                prefs[Keys.LAST_AI_USAGE_DATE] = todayKey
                prefs[Keys.DAILY_AI_USED] = currentUsed + 1
                allowed = true
            }
        }
        return allowed
    }

    suspend fun markSevenDayReminderNotified(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SEVEN_DAY_NOTIFIED] = millis }
    }

    suspend fun setBatteryPromptDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[Keys.BATTERY_PROMPT_DISMISSED] = dismissed }
    }
}
