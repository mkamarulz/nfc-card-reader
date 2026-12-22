package com.example

import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.nfc.NfcStatusHelper
import com.example.domain.model.DarkThemeMode
import com.example.domain.model.WriteState
import com.example.ui.navigation.AppDestination
import com.example.ui.navigation.NfcReaderAppShell
import com.example.ui.state.MainViewModel
import com.example.ui.theme.NfcCardReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory(application)
    }

    private var nfcAdapter: NfcAdapter? = null
    private var isResumed = false
    private var currentRoute: String = AppDestination.SCAN.route
    private var currentWriteState: WriteState = WriteState.Idle

    // Zero-permission Storage Access Framework CSV export
    private val createCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        val csvContent = viewModel.buildCsvExport()
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(csvContent.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output stream")
                }
            }
            if (result.isSuccess) {
                viewModel.emitSnackbar("CSV exported successfully")
            } else {
                viewModel.emitSnackbar("Failed to export CSV")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        nfcAdapter = NfcStatusHelper.getAdapter(this)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val nfcStatus by viewModel.nfcStatus.collectAsStateWithLifecycle()
            val isScanningBusy by viewModel.isScanningBusy.collectAsStateWithLifecycle()
            val scanMessage by viewModel.scanMessage.collectAsStateWithLifecycle()
            val currentResult by viewModel.currentResult.collectAsStateWithLifecycle()
            val historyItems by viewModel.historyItems.collectAsStateWithLifecycle()
            val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
            val writeType by viewModel.writeType.collectAsStateWithLifecycle()
            val writeInput by viewModel.writeInput.collectAsStateWithLifecycle()
            val writeLanguage by viewModel.writeLanguage.collectAsStateWithLifecycle()
            val writeState by viewModel.writeState.collectAsStateWithLifecycle()

            LaunchedEffect(writeState) {
                currentWriteState = writeState
                updateReaderMode()
            }

            val darkTheme = when (settings.darkThemeMode) {
                DarkThemeMode.SYSTEM -> isSystemInDarkTheme()
                DarkThemeMode.LIGHT -> false
                DarkThemeMode.DARK -> true
            }

            NfcCardReaderTheme(darkTheme = darkTheme) {
                NfcReaderAppShell(
                    nfcStatus = nfcStatus,
                    isScanningBusy = isScanningBusy,
                    settings = settings,
                    scanMessage = scanMessage,
                    currentResult = currentResult,
                    historyItems = historyItems,
                    searchQuery = searchQuery,
                    writeType = writeType,
                    writeInput = writeInput,
                    writeLanguage = writeLanguage,
                    estimatedWriteBytes = viewModel.estimateWriteBytes(),
                    writeState = writeState,
                    navigateToResultEvent = viewModel.navigateToResultEvent,
                    snackbarEvent = viewModel.snackbarEvent,
                    onRouteChanged = { route ->
                        currentRoute = route
                        updateReaderMode()
                    },
                    onOpenNfcSettings = {
                        runCatching { startActivity(NfcStatusHelper.buildNfcSettingsIntent()) }
                    },
                    onDismissScanMessage = viewModel::dismissScanMessage,
                    onSelectDemoSample = viewModel::loadDemoSample,
                    onSaveMetadata = viewModel::updateRecordMetadata,
                    onCopied = viewModel::emitSnackbar,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onHistoryItemClick = viewModel::openHistoryItem,
                    onDeleteHistoryItem = viewModel::deleteHistoryItem,
                    onExportCsv = {
                        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                        createCsvLauncher.launch("nfc_scans_$stamp.csv")
                    },
                    onWriteTypeChange = viewModel::setWriteType,
                    onWriteInputChange = viewModel::setWriteInput,
                    onWriteLanguageChange = viewModel::setWriteLanguage,
                    onArmWriter = viewModel::armWriter,
                    onCancelWrite = viewModel::cancelWrite,
                    onConfirmOverwrite = viewModel::confirmOverwriteWrite,
                    onSimulateDemoWrite = { viewModel.simulateDemoWrite(overwrite = true) },
                    onDarkModeChange = viewModel::setDarkThemeMode,
                    onVibrateChange = viewModel::setVibrateOnScan,
                    onSoundChange = viewModel::setSoundOnScan,
                    onDemoModeChange = viewModel::setDemoModeEnabled,
                    onClearHistory = viewModel::clearAllHistory
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        isResumed = true
        viewModel.refreshNfcStatus()
        updateReaderMode()
    }

    override fun onPause() {
        isResumed = false
        disableReaderMode()
        super.onPause()
    }

    private fun shouldEnableReaderMode(): Boolean {
        if (!isResumed) return false
        val adapter = nfcAdapter ?: return false
        if (!adapter.isEnabled) return false
        val scanScreenVisible = currentRoute == AppDestination.SCAN.route
        val writeArmed = currentRoute == AppDestination.WRITE.route && currentWriteState is WriteState.WaitingForTag
        return scanScreenVisible || writeArmed
    }

    private fun updateReaderMode() {
        if (shouldEnableReaderMode()) {
            enableReaderMode()
        } else {
            disableReaderMode()
        }
    }

    private fun enableReaderMode() {
        val adapter = nfcAdapter ?: return
        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or
            NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS

        runCatching {
            adapter.enableReaderMode(this, this, flags, null)
        }
    }

    private fun disableReaderMode() {
        val adapter = nfcAdapter ?: return
        runCatching {
            adapter.disableReaderMode(this)
        }
    }

    override fun onTagDiscovered(tag: Tag?) {
        if (tag == null) return
        val isWriteArmed = currentRoute == AppDestination.WRITE.route && currentWriteState is WriteState.WaitingForTag
        viewModel.onPhysicalTagDiscovered(tag, isWriteModeActive = isWriteArmed)
    }
}
