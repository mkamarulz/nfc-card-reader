package com.example.data.nfc

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.ScanRepository

class AppContainer(application: Application) {
    private val database: AppDatabase = AppDatabase.getInstance(application)
    val scanRepository: ScanRepository = ScanRepository(database.scanRecordDao())
    val settingsDataStore: SettingsDataStore = SettingsDataStore(application)
    val nfcTagReader: NfcTagReader = NfcTagReader()
    val nfcTagWriter: NfcTagWriter = NfcTagWriter()
    val feedbackManager: NfcFeedbackManager = NfcFeedbackManager(application)
}
