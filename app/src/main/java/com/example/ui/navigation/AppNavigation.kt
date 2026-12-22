package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Contactless
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.AppSettings
import com.example.domain.model.NfcHardwareStatus
import com.example.domain.model.ScanUiMessage
import com.example.domain.model.TagScanResult
import com.example.domain.model.WriteRecordType
import com.example.domain.model.WriteState
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ResultScreen
import com.example.ui.screens.ScanScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WriteScreen
import kotlinx.coroutines.flow.SharedFlow

enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SCAN("scan", "Scan", Icons.Rounded.Contactless, Icons.Outlined.Contactless),
    RESULT("result", "Result", Icons.Rounded.Memory, Icons.Outlined.Memory),
    HISTORY("history", "History", Icons.Rounded.History, Icons.Outlined.History),
    WRITE("write", "Write", Icons.Rounded.EditNote, Icons.Outlined.EditNote),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun NfcReaderAppShell(
    nfcStatus: NfcHardwareStatus,
    isScanningBusy: Boolean,
    settings: AppSettings,
    scanMessage: ScanUiMessage?,
    currentResult: TagScanResult?,
    historyItems: List<TagScanResult>,
    searchQuery: String,
    writeType: WriteRecordType,
    writeInput: String,
    writeLanguage: String,
    estimatedWriteBytes: Int,
    writeState: WriteState,
    navigateToResultEvent: SharedFlow<Unit>,
    snackbarEvent: SharedFlow<String>,
    onRouteChanged: (String) -> Unit,
    onOpenNfcSettings: () -> Unit,
    onDismissScanMessage: () -> Unit,
    onSelectDemoSample: (com.example.data.nfc.DemoTagFactory.DemoSample) -> Unit,
    onSaveMetadata: (id: Long, name: String, note: String) -> Unit,
    onCopied: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onHistoryItemClick: (TagScanResult) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onExportCsv: () -> Unit,
    onWriteTypeChange: (WriteRecordType) -> Unit,
    onWriteInputChange: (String) -> Unit,
    onWriteLanguageChange: (String) -> Unit,
    onArmWriter: () -> Unit,
    onCancelWrite: () -> Unit,
    onConfirmOverwrite: () -> Unit,
    onSimulateDemoWrite: () -> Unit,
    onDarkModeChange: (com.example.domain.model.DarkThemeMode) -> Unit,
    onVibrateChange: (Boolean) -> Unit,
    onSoundChange: (Boolean) -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onClearHistory: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.SCAN.route
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(currentRoute) {
        onRouteChanged(currentRoute)
    }

    LaunchedEffect(Unit) {
        navigateToResultEvent.collect {
            navController.navigate(AppDestination.RESULT.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    LaunchedEffect(Unit) {
        snackbarEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    fun navigateTo(dest: AppDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        Spacer(Modifier.weight(0.2f))
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppDestination.SCAN.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(AppDestination.SCAN.route) {
                        ScanScreen(
                            nfcStatus = nfcStatus,
                            isBusy = isScanningBusy,
                            settings = settings,
                            scanMessage = scanMessage,
                            onOpenNfcSettings = onOpenNfcSettings,
                            onDismissMessage = onDismissScanMessage,
                            onSelectDemoSample = onSelectDemoSample
                        )
                    }
                    composable(AppDestination.RESULT.route) {
                        ResultScreen(
                            result = currentResult,
                            onSaveMetadata = onSaveMetadata,
                            onGoToScan = { navigateTo(AppDestination.SCAN) },
                            onCopied = onCopied
                        )
                    }
                    composable(AppDestination.HISTORY.route) {
                        HistoryScreen(
                            items = historyItems,
                            searchQuery = searchQuery,
                            onSearchQueryChange = onSearchQueryChange,
                            onItemClick = onHistoryItemClick,
                            onEditMetadata = onSaveMetadata,
                            onDeleteItem = onDeleteHistoryItem,
                            onExportCsv = onExportCsv
                        )
                    }
                    composable(AppDestination.WRITE.route) {
                        WriteScreen(
                            nfcStatus = nfcStatus,
                            settings = settings,
                            writeType = writeType,
                            writeInput = writeInput,
                            writeLanguage = writeLanguage,
                            estimatedBytes = estimatedWriteBytes,
                            writeState = writeState,
                            onTypeChange = onWriteTypeChange,
                            onInputChange = onWriteInputChange,
                            onLanguageChange = onWriteLanguageChange,
                            onArmWriter = onArmWriter,
                            onCancelWrite = onCancelWrite,
                            onConfirmOverwrite = onConfirmOverwrite,
                            onSimulateDemoWrite = onSimulateDemoWrite,
                            onOpenNfcSettings = onOpenNfcSettings
                        )
                    }
                    composable(AppDestination.SETTINGS.route) {
                        SettingsScreen(
                            settings = settings,
                            historyCount = historyItems.size,
                            onDarkModeChange = onDarkModeChange,
                            onVibrateChange = onVibrateChange,
                            onSoundChange = onSoundChange,
                            onDemoModeChange = onDemoModeChange,
                            onClearHistory = onClearHistory
                        )
                    }
                }
            }
        }
    }
}
