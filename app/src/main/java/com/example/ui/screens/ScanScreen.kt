package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PhonelinkErase
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TabUnselected
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.nfc.DemoTagFactory
import com.example.domain.model.AppSettings
import com.example.domain.model.NfcHardwareStatus
import com.example.domain.model.ScanUiMessage
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.NfcRadarAnimation
import com.example.ui.components.PrivacyOfflinePill
import com.example.ui.components.RadarVisualState
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBannerCard
import com.example.ui.components.TechBadge
import com.example.ui.theme.NfcTheme

@Composable
fun ScanScreen(
    nfcStatus: NfcHardwareStatus,
    isBusy: Boolean,
    settings: AppSettings,
    scanMessage: ScanUiMessage?,
    onOpenNfcSettings: () -> Unit,
    onDismissMessage: () -> Unit,
    onSelectDemoSample: (DemoTagFactory.DemoSample) -> Unit,
    modifier: Modifier = Modifier
) {
    val radarState = when (nfcStatus) {
        NfcHardwareStatus.SupportedEnabled -> RadarVisualState.SCANNING
        NfcHardwareStatus.SupportedDisabled,
        NfcHardwareStatus.Unsupported -> RadarVisualState.INACTIVE
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.background
                    )
                )
            ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "NFC Card Reader",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "ISO 14443 • FeliCa • ISO 15693",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TechBadge(
                        label = when (nfcStatus) {
                            NfcHardwareStatus.SupportedEnabled -> "READER ON"
                            NfcHardwareStatus.SupportedDisabled -> "NFC OFF"
                            NfcHardwareStatus.Unsupported -> "NO NFC"
                        },
                        containerColor = when (nfcStatus) {
                            NfcHardwareStatus.SupportedEnabled -> NfcTheme.semantic.successContainer
                            NfcHardwareStatus.SupportedDisabled -> NfcTheme.semantic.warningContainer
                            NfcHardwareStatus.Unsupported -> MaterialTheme.colorScheme.errorContainer
                        },
                        contentColor = when (nfcStatus) {
                            NfcHardwareStatus.SupportedEnabled -> NfcTheme.semantic.success
                            NfcHardwareStatus.SupportedDisabled -> NfcTheme.semantic.warning
                            NfcHardwareStatus.Unsupported -> MaterialTheme.colorScheme.error
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                    PrivacyOfflinePill()
                }
            }
        }

        // Animated Radar Hero Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                ),
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        NfcRadarAnimation(state = radarState, size = 216.dp)
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(96.dp),
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = when {
                            isBusy -> "Reading tag…"
                            nfcStatus == NfcHardwareStatus.SupportedEnabled -> "Hold card near phone"
                            nfcStatus == NfcHardwareStatus.SupportedDisabled -> "Enable NFC to start scanning"
                            else -> "Demo Mode ready"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(6.dp))

                    Text(
                        text = when {
                            isBusy -> "Keep the tag steady until reading completes."
                            nfcStatus == NfcHardwareStatus.SupportedEnabled ->
                                "Supports NFC-A, NFC-B, NFC-F, NFC-V, ISO-DEP, NDEF, Ultralight & Classic."
                            nfcStatus == NfcHardwareStatus.SupportedDisabled ->
                                "Turn on NFC in Android settings or explore sample tags in Demo Mode."
                            else ->
                                "This device lacks NFC hardware. Tap any sample card below to test the reader UI."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Hardware missing / disabled banners
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (nfcStatus) {
                    NfcHardwareStatus.Unsupported -> {
                        StatusBannerCard(
                            title = "NFC Hardware Unavailable",
                            body = "This device does not include an NFC radio. Every decoder, memory viewer, history log, and CSV export still works with Demo Mode below.",
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            accentColor = NfcTheme.semantic.warning,
                            icon = Icons.Rounded.PhonelinkErase
                        )
                    }
                    NfcHardwareStatus.SupportedDisabled -> {
                        StatusBannerCard(
                            title = "NFC is Turned Off",
                            body = "Enable NFC in system settings so reader mode can detect physical tags and contactless cards.",
                            containerColor = NfcTheme.semantic.warningContainer.copy(alpha = 0.45f),
                            accentColor = NfcTheme.semantic.warning,
                            icon = Icons.Rounded.Nfc,
                            action = {
                                Button(
                                    onClick = onOpenNfcSettings,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("open_nfc_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Settings,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text("Open NFC Settings")
                                }
                            }
                        )
                    }
                    NfcHardwareStatus.SupportedEnabled -> Unit
                }

                AnimatedVisibility(
                    visible = scanMessage != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    scanMessage?.let { msg ->
                        when (msg) {
                            is ScanUiMessage.Error -> ErrorBannerCard(
                                title = msg.title,
                                detail = msg.detail,
                                action = {
                                    TextButton(
                                        onClick = onDismissMessage,
                                        modifier = Modifier.testTag("dismiss_scan_error_button")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.size(4.dp))
                                        Text("Dismiss")
                                    }
                                }
                            )
                            is ScanUiMessage.Info -> StatusBannerCard(
                                title = msg.title,
                                body = msg.detail,
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                accentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        // Demo Mode quick samples (always visible when NFC missing/off or Demo Mode enabled)
        val showDemoSection = settings.demoModeEnabled || nfcStatus != NfcHardwareStatus.SupportedEnabled
        if (showDemoSection) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                ) {
                    SectionHeader(
                        title = "Demo Mode Samples",
                        icon = Icons.Rounded.Science
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap any sample card to simulate a real scan and save it to local history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(DemoTagFactory.samples, key = { it.id }) { sample ->
                            DemoSampleCard(
                                sample = sample,
                                onClick = { onSelectDemoSample(sample) }
                            )
                        }
                    }
                }
            }
        }

        // Supported Protocols Strip
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                SectionHeader(title = "Supported Protocols")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TechBadge("NFC-A")
                    TechBadge("NFC-B")
                    TechBadge("NFC-F")
                    TechBadge("NFC-V")
                    TechBadge("ISO-DEP")
                }
            }
        }
    }
}

@Composable
private fun DemoSampleCard(
    sample: DemoTagFactory.DemoSample,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (sample.id) {
        "ntag215_url" -> Icons.Rounded.Link
        "wifi_tag" -> Icons.Rounded.Wifi
        "vcard" -> Icons.Rounded.Badge
        "text_note" -> Icons.Rounded.NoteAlt
        "mifare_classic" -> Icons.Rounded.Memory
        "payment_card" -> Icons.Rounded.CreditCard
        else -> Icons.Rounded.TabUnselected
    }

    Surface(
        modifier = Modifier
            .size(width = 164.dp, height = 108.dp)
            .testTag("demo_sample_${sample.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (sample.id == "payment_card") {
                    NfcTheme.semantic.warning
                } else {
                    MaterialTheme.colorScheme.secondary
                },
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = sample.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = sample.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
