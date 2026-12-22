package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppSettings
import com.example.domain.model.NfcHardwareStatus
import com.example.domain.model.WriteRecordType
import com.example.domain.model.WriteState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.NfcRadarAnimation
import com.example.ui.components.RadarVisualState
import com.example.ui.components.StatusBannerCard
import com.example.ui.components.TechBadge
import com.example.ui.theme.NfcTheme

@Composable
fun WriteScreen(
    nfcStatus: NfcHardwareStatus,
    settings: AppSettings,
    writeType: WriteRecordType,
    writeInput: String,
    writeLanguage: String,
    estimatedBytes: Int,
    writeState: WriteState,
    onTypeChange: (WriteRecordType) -> Unit,
    onInputChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onArmWriter: () -> Unit,
    onCancelWrite: () -> Unit,
    onConfirmOverwrite: () -> Unit,
    onSimulateDemoWrite: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = "Write NDEF Tag",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Encode plain text or URL records onto writable tags",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Composer card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WriteRecordType.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = writeType == option,
                                onClick = { onTypeChange(option) },
                                shape = SegmentedButtonDefaults.itemShape(index, WriteRecordType.entries.size),
                                icon = {
                                    Icon(
                                        imageVector = if (option == WriteRecordType.URL) Icons.Rounded.Link else Icons.Rounded.NoteAlt,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("write_type_${option.name.lowercase()}")
                            ) {
                                Text(if (option == WriteRecordType.URL) "URL" else "Text")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = writeInput,
                        onValueChange = onInputChange,
                        label = {
                            Text(if (writeType == WriteRecordType.URL) "Website URL or URI" else "Plain Text Message")
                        },
                        placeholder = {
                            Text(
                                if (writeType == WriteRecordType.URL) "https://example.com"
                                else "Enter text to store on the tag"
                            )
                        },
                        minLines = if (writeType == WriteRecordType.TEXT) 3 else 1,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("write_payload_input")
                    )

                    if (writeType == WriteRecordType.TEXT) {
                        OutlinedTextField(
                            value = writeLanguage,
                            onValueChange = onLanguageChange,
                            label = { Text("Language Code (IANA)") },
                            placeholder = { Text("en") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth(0.48f)
                                .testTag("write_language_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estimated NDEF size",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TechBadge(
                            label = "$estimatedBytes bytes",
                            containerColor = when {
                                estimatedBytes > 504 -> MaterialTheme.colorScheme.errorContainer
                                estimatedBytes > 137 -> NfcTheme.semantic.warningContainer
                                else -> NfcTheme.semantic.successContainer
                            },
                            contentColor = when {
                                estimatedBytes > 504 -> MaterialTheme.colorScheme.error
                                estimatedBytes > 137 -> NfcTheme.semantic.warning
                                else -> NfcTheme.semantic.success
                            }
                        )
                    }

                    Text(
                        text = "Tip: NTAG213 holds ~137 B, NTAG215 ~492 B, NTAG216 ~868 B.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Write action / armed radar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (writeState) {
                    is WriteState.Idle -> {
                        if (nfcStatus == NfcHardwareStatus.SupportedEnabled) {
                            Button(
                                onClick = onArmWriter,
                                enabled = writeInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("start_write_button")
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("Tap Tag to Write")
                            }
                        } else if (nfcStatus == NfcHardwareStatus.SupportedDisabled) {
                            Button(
                                onClick = onOpenNfcSettings,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("write_open_nfc_settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = null)
                                Spacer(Modifier.size(8.dp))
                                Text("Enable NFC to Write")
                            }
                        }

                        if (settings.demoModeEnabled || nfcStatus != NfcHardwareStatus.SupportedEnabled) {
                            OutlinedButton(
                                onClick = onSimulateDemoWrite,
                                enabled = writeInput.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("simulate_demo_write_button")
                            ) {
                                Icon(Icons.Rounded.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.size(8.dp))
                                Text("Simulate Write (Demo Mode)")
                            }
                        }
                    }

                    is WriteState.WaitingForTag -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.extraLarge,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                NfcRadarAnimation(state = RadarVisualState.WRITING, size = 180.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = "Ready to write",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Hold a writable NFC tag against your phone. Existing data will ask for confirmation before overwriting.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(14.dp))
                                TextButton(
                                    onClick = onCancelWrite,
                                    modifier = Modifier.testTag("cancel_write_button")
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }

                    is WriteState.Writing -> {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                                Text("Writing NDEF payload — keep tag steady…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    is WriteState.Success -> {
                        StatusBannerCard(
                            title = if (writeState.isDemo) "Demo Write Simulated" else "Write Complete",
                            body = writeState.message,
                            containerColor = NfcTheme.semantic.successContainer.copy(alpha = 0.5f),
                            accentColor = NfcTheme.semantic.success,
                            icon = Icons.Rounded.CheckCircle,
                            action = {
                                TextButton(onClick = onCancelWrite, modifier = Modifier.testTag("write_done_button")) {
                                    Text("Write Another")
                                }
                            }
                        )
                    }

                    is WriteState.Error -> {
                        ErrorBannerCard(
                            title = writeState.title,
                            detail = writeState.message,
                            action = {
                                TextButton(onClick = onCancelWrite, modifier = Modifier.testTag("write_retry_button")) {
                                    Text("Try Again")
                                }
                            }
                        )
                    }

                    is WriteState.ConfirmOverwrite -> Unit
                }

                StatusBannerCard(
                    title = "Safe Writing Guard",
                    body = "Before overwriting any tag that already contains NDEF data, the app asks for confirmation. Writing to contactless payment cards is always blocked.",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    icon = Icons.Rounded.WarningAmber
                )
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (writeState is WriteState.ConfirmOverwrite) {
        AlertDialog(
            onDismissRequest = onCancelWrite,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = NfcTheme.semantic.warning
                )
            },
            title = { Text("Overwrite Existing Tag?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tag ${writeState.tagUidHex} already contains data:",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = "${writeState.existingSummary}\nSize: ${writeState.payloadSizeBytes} / ${writeState.maxSizeBytes} bytes",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Text(
                        text = "Do you want to permanently replace the existing NDEF message?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmOverwrite,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_overwrite_button")
                ) {
                    Text("Overwrite Tag")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelWrite,
                    modifier = Modifier.testTag("cancel_overwrite_button")
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
