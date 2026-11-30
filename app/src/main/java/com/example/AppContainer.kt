package com.example

import android.content.Context
import com.example.data.ai.TruckAiRepository
import com.example.data.backup.BackupManager
import com.example.data.local.AppDatabase
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LocalTruckRepository
import com.example.data.repository.TruckRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase by lazy { AppDatabase.getInstance(appContext) }
    val repository: TruckRepository by lazy { LocalTruckRepository(database.truckDao()) }
    val preferences: UserPreferencesRepository by lazy { UserPreferencesRepository(appContext) }
    val backupManager: BackupManager by lazy { BackupManager(appContext, database) }
    val aiRepository: TruckAiRepository by lazy { TruckAiRepository() }
}
