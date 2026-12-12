package com.espressoprofessor.app.di

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.espressoprofessor.app.data.backup.BackupManager
import com.espressoprofessor.app.data.local.EspressoDatabase
import com.espressoprofessor.app.data.preferences.SettingsDataStore
import com.espressoprofessor.app.data.repository.EspressoRepository
import com.espressoprofessor.app.data.storage.ImageStorageManager
import com.espressoprofessor.app.network.AppUpdateManager
import com.espressoprofessor.app.network.GeminiLabelScanner

class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val database: EspressoDatabase by lazy {
        EspressoDatabase.create(appContext)
    }

    val settingsDataStore: SettingsDataStore by lazy {
        SettingsDataStore(appContext)
    }

    val imageStorageManager: ImageStorageManager by lazy {
        ImageStorageManager(appContext)
    }

    val repository: EspressoRepository by lazy {
        EspressoRepository(
            database = database,
            settingsDataStore = settingsDataStore,
            imageStorageManager = imageStorageManager
        )
    }

    val backupManager: BackupManager by lazy {
        BackupManager(
            context = appContext,
            database = database,
            settingsDataStore = settingsDataStore,
            imageStorageManager = imageStorageManager
        )
    }

    val geminiLabelScanner: GeminiLabelScanner by lazy {
        GeminiLabelScanner()
    }

    val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManager(appContext)
    }
}

inline fun <reified VM : ViewModel> simpleViewModelFactory(
    crossinline creator: () -> VM
): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(VM::class.java)) {
            return creator() as T
        }
        throw IllegalArgumentException("Unbekannte ViewModel-Klasse: ${modelClass.name}")
    }
}
