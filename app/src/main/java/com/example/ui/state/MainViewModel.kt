package com.example.ui.state

import android.app.Application
import android.nfc.Tag
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.NfcReaderApplication
import com.example.data.nfc.DemoTagFactory
import com.example.data.nfc.NfcStatusHelper
import com.example.data.nfc.TagReadOutcome
import com.example.data.nfc.WriteCommitOutcome
import com.example.data.nfc.WriteInspectOutcome
import com.example.domain.model.AppSettings
import com.example.domain.model.DarkThemeMode
import com.example.domain.model.NfcHardwareStatus
import com.example.domain.model.ScanUiMessage
import com.example.domain.model.TagScanResult
import com.example.domain.model.WriteRecordType
import com.example.domain.model.WriteState
import com.example.domain.parser.CsvExporter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as NfcReaderApplication).container
    private val repository = container.scanRepository
    private val settingsStore = container.settingsDataStore
    private val tagReader = container.nfcTagReader
    private val tagWriter = container.nfcTagWriter
    private val feedback = container.feedbackManager

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _nfcStatus = MutableStateFlow(NfcStatusHelper.checkStatus(application))
    val nfcStatus: StateFlow<NfcHardwareStatus> = _nfcStatus.asStateFlow()

    private val _isScanningBusy = MutableStateFlow(false)
    val isScanningBusy: StateFlow<Boolean> = _isScanningBusy.asStateFlow()

    private val _scanMessage = MutableStateFlow<ScanUiMessage?>(null)
    val scanMessage: StateFlow<ScanUiMessage?> = _scanMessage.asStateFlow()

    private val _currentResult = MutableStateFlow<TagScanResult?>(null)
    val currentResult: StateFlow<TagScanResult?> = _currentResult.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val historyItems: StateFlow<List<TagScanResult>> = _searchQuery
        .flatMapLatest { q -> repository.search(q) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Write tab state
    private val _writeType = MutableStateFlow(WriteRecordType.URL)
    val writeType: StateFlow<WriteRecordType> = _writeType.asStateFlow()

    private val _writeInput = MutableStateFlow("https://developer.android.com")
    val writeInput: StateFlow<String> = _writeInput.asStateFlow()

    private val _writeLanguage = MutableStateFlow("en")
    val writeLanguage: StateFlow<String> = _writeLanguage.asStateFlow()

    private val _writeState = MutableStateFlow<WriteState>(WriteState.Idle)
    val writeState: StateFlow<WriteState> = _writeState.asStateFlow()

    private var pendingWriteTag: Tag? = null

    private val _navigateToResultEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val navigateToResultEvent: SharedFlow<Unit> = _navigateToResultEvent.asSharedFlow()

    private val _snackbarEvent = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val snackbarEvent: SharedFlow<String> = _snackbarEvent.asSharedFlow()

    fun refreshNfcStatus() {
        _nfcStatus.value = NfcStatusHelper.checkStatus(getApplication())
    }

    fun dismissScanMessage() {
        _scanMessage.value = null
    }

    fun onPhysicalTagDiscovered(tag: Tag, isWriteModeActive: Boolean) {
        if (isWriteModeActive) {
            handleTagForWrite(tag)
        } else {
            handleTagForRead(tag)
        }
    }

    private fun handleTagForRead(tag: Tag) {
        if (_isScanningBusy.value) return
        _isScanningBusy.value = true
        _scanMessage.value = null

        viewModelScope.launch {
            try {
                when (val outcome = tagReader.readTag(tag)) {
                    is TagReadOutcome.Success -> {
                        val savedId = repository.save(outcome.result)
                        val persisted = outcome.result.copy(id = savedId)
                        _currentResult.value = persisted
                        feedback.playScanFeedback(settings.value, isError = false)
                        _navigateToResultEvent.tryEmit(Unit)
                    }
                    is TagReadOutcome.Failure -> {
                        _scanMessage.value = ScanUiMessage.Error(outcome.title, outcome.message)
                        feedback.playScanFeedback(settings.value, isError = true)
                    }
                }
            } finally {
                _isScanningBusy.value = false
            }
        }
    }

    fun loadDemoSample(sample: DemoTagFactory.DemoSample) {
        viewModelScope.launch {
            val result = sample.build().copy(timestampMs = System.currentTimeMillis())
            val savedId = repository.save(result)
            _currentResult.value = result.copy(id = savedId)
            _scanMessage.value = null
            feedback.playScanFeedback(settings.value, isError = false)
            _navigateToResultEvent.tryEmit(Unit)
        }
    }

    fun openHistoryItem(item: TagScanResult) {
        _currentResult.value = item
        _navigateToResultEvent.tryEmit(Unit)
    }

    fun updateRecordMetadata(id: Long, customName: String, note: String) {
        viewModelScope.launch {
            repository.updateMetadata(id, customName, note)
            val current = _currentResult.value
            if (current != null && current.id == id) {
                _currentResult.value = current.copy(
                    customName = customName.trim(),
                    note = note.trim()
                )
            }
            _snackbarEvent.tryEmit("Card details saved locally")
        }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteById(id)
            if (_currentResult.value?.id == id) {
                _currentResult.value = null
            }
            _snackbarEvent.tryEmit("Scan removed from history")
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.deleteAll()
            _currentResult.value = null
            _snackbarEvent.tryEmit("All scan history cleared")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun buildCsvExport(): String = CsvExporter.export(historyItems.value)

    // Write workflow
    fun setWriteType(type: WriteRecordType) {
        _writeType.value = type
        if (type == WriteRecordType.URL && _writeInput.value == "Hello from NFC Card Reader!") {
            _writeInput.value = "https://developer.android.com"
        } else if (type == WriteRecordType.TEXT && _writeInput.value == "https://developer.android.com") {
            _writeInput.value = "Hello from NFC Card Reader!"
        }
    }

    fun setWriteInput(value: String) {
        _writeInput.value = value
    }

    fun setWriteLanguage(lang: String) {
        _writeLanguage.value = lang.take(8)
    }

    fun estimateWriteBytes(): Int {
        val text = _writeInput.value
        if (text.isBlank()) return 0
        return runCatching {
            tagWriter.estimatePayloadBytes(_writeType.value, text, _writeLanguage.value.ifBlank { "en" })
        }.getOrDefault(text.encodeToByteArray().size + 5)
    }

    fun armWriter() {
        if (_writeInput.value.isBlank()) {
            _writeState.value = WriteState.Error(
                "Nothing to Write",
                "Enter text or a URL before tapping a tag."
            )
            return
        }
        pendingWriteTag = null
        _writeState.value = WriteState.WaitingForTag
    }

    fun cancelWrite() {
        pendingWriteTag = null
        _writeState.value = WriteState.Idle
    }

    fun simulateDemoWrite(overwrite: Boolean = true) {
        if (_writeInput.value.isBlank()) {
            _writeState.value = WriteState.Error("Nothing to Write", "Enter text or a URL first.")
            return
        }
        if (overwrite) {
            _writeState.value = WriteState.ConfirmOverwrite(
                existingSummary = "1 record(s) — first: URI (https://example.org)",
                tagUidHex = "04:51:9E:22:7D:4C:80",
                maxSizeBytes = 137,
                payloadSizeBytes = estimateWriteBytes()
            )
        } else {
            confirmDemoWrite()
        }
    }

    private fun confirmDemoWrite() {
        val bytes = estimateWriteBytes()
        _writeState.value = WriteState.Success(
            message = "Demo write simulated: $bytes bytes encoded as ${_writeType.value.name} record.",
            tagUidHex = "04:51:9E:22:7D:4C:80",
            isDemo = true
        )
        feedback.playScanFeedback(settings.value, isError = false)
    }

    private fun handleTagForWrite(tag: Tag) {
        if (_writeState.value !is WriteState.WaitingForTag) return
        val message = runCatching {
            tagWriter.buildNdefMessage(
                _writeType.value,
                _writeInput.value,
                _writeLanguage.value.ifBlank { "en" }
            )
        }.getOrElse {
            _writeState.value = WriteState.Error("Invalid Payload", it.localizedMessage ?: "Could not encode record.")
            return
        }

        viewModelScope.launch {
            when (val inspect = tagWriter.inspectTagForWrite(tag, message.byteArrayLength)) {
                is WriteInspectOutcome.ReadyToWriteEmpty -> {
                    _writeState.value = WriteState.Writing
                    commitWrite(tag, message)
                }
                is WriteInspectOutcome.NeedsOverwriteConfirm -> {
                    pendingWriteTag = tag
                    _writeState.value = WriteState.ConfirmOverwrite(
                        existingSummary = inspect.existingSummary,
                        tagUidHex = inspect.tagUidHex,
                        maxSizeBytes = inspect.maxSizeBytes,
                        payloadSizeBytes = inspect.payloadSizeBytes
                    )
                    feedback.playScanFeedback(settings.value, isError = false)
                }
                is WriteInspectOutcome.Failed -> {
                    _writeState.value = WriteState.Error(inspect.title, inspect.message)
                    feedback.playScanFeedback(settings.value, isError = true)
                }
            }
        }
    }

    fun confirmOverwriteWrite() {
        val tag = pendingWriteTag
        if (tag == null) {
            // Demo mode confirmation path
            confirmDemoWrite()
            return
        }
        val message = runCatching {
            tagWriter.buildNdefMessage(
                _writeType.value,
                _writeInput.value,
                _writeLanguage.value.ifBlank { "en" }
            )
        }.getOrElse {
            _writeState.value = WriteState.Error("Invalid Payload", it.localizedMessage ?: "Could not encode record.")
            pendingWriteTag = null
            return
        }
        _writeState.value = WriteState.Writing
        viewModelScope.launch {
            commitWrite(tag, message)
            pendingWriteTag = null
        }
    }

    private suspend fun commitWrite(tag: Tag, message: android.nfc.NdefMessage) {
        when (val result = tagWriter.writeMessage(tag, message)) {
            is WriteCommitOutcome.Success -> {
                _writeState.value = WriteState.Success(result.message, result.tagUidHex)
                feedback.playScanFeedback(settings.value, isError = false)
            }
            is WriteCommitOutcome.Failed -> {
                _writeState.value = WriteState.Error(result.title, result.message)
                feedback.playScanFeedback(settings.value, isError = true)
            }
        }
    }

    // Settings
    fun setDarkThemeMode(mode: DarkThemeMode) {
        viewModelScope.launch { settingsStore.setDarkThemeMode(mode) }
    }

    fun setVibrateOnScan(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setVibrateOnScan(enabled) }
    }

    fun setSoundOnScan(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setSoundOnScan(enabled) }
    }

    fun setDemoModeEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setDemoModeEnabled(enabled) }
    }

    fun emitSnackbar(message: String) {
        _snackbarEvent.tryEmit(message)
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(application) as T
                }
            }
    }
}
