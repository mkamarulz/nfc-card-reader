package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.model.DecodedNdefRecord
import com.example.domain.model.MifareClassicSector
import com.example.domain.model.SectorStatus
import com.example.domain.model.TagScanResult
import com.example.domain.parser.HexUtils
import com.example.ui.components.HexDumpBox
import com.example.ui.components.KeyValueMonoRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBannerCard
import com.example.ui.components.TechBadge
import com.example.ui.theme.MonoSmallTextStyle
import com.example.ui.theme.NfcTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    result: TagScanResult?,
    onSaveMetadata: (id: Long, name: String, note: String) -> Unit,
    onGoToScan: () -> Unit,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (result == null) {
        EmptyResultState(onGoToScan = onGoToScan, modifier = modifier)
        return
    }

    var showEditDialog by remember(result.id) { mutableStateOf(false) }
    var expandUltralight by remember(result.id) { mutableStateOf(true) }
    var expandMifare by remember(result.id) { mutableStateOf(true) }
    var expandRawHex by remember(result.id) { mutableStateOf(false) }

    val timeLabel = remember(result.timestampMs) {
        DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm:ss")
            .format(Instant.ofEpochMilli(result.timestampMs).atZone(ZoneId.systemDefault()))
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Summary Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                ),
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (result.isDemo) {
                                    TechBadge(
                                        label = "DEMO",
                                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                if (result.isPaymentCard) {
                                    TechBadge(
                                        label = "EMV PAYMENT",
                                        containerColor = NfcTheme.semantic.warningContainer,
                                        contentColor = NfcTheme.semantic.warning
                                    )
                                }
                                Text(
                                    text = timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = result.displayTitle,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = result.tagType,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (result.id > 0L) {
                            IconButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier.testTag("edit_tag_metadata_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Rename or add note",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (result.note.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = result.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(Modifier.height(10.dp))

                    KeyValueMonoRow(
                        label = "UID (Hex)",
                        value = result.uidHex,
                        allowCopy = true,
                        onCopied = { onCopied("Copied UID (hex)") }
                    )
                    KeyValueMonoRow(
                        label = "UID (Decimal)",
                        value = result.uidDecimal,
                        allowCopy = true,
                        onCopied = { onCopied("Copied UID (decimal)") }
                    )
                    if (result.uidDecimalReversed != result.uidDecimal) {
                        KeyValueMonoRow(
                            label = "UID (Decimal Reversed)",
                            value = result.uidDecimalReversed,
                            allowCopy = true,
                            onCopied = { onCopied("Copied reversed decimal UID") }
                        )
                    }
                }
            }
        }

        // Payment Card Safety Banner (stops here for payment cards!)
        if (result.isPaymentCard) {
            item {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                    StatusBannerCard(
                        title = "Payment Card Detected",
                        body = "For your privacy and safety, NFC Card Reader detects only that this is a contactless payment card. Card numbers (PAN), expiry dates, CVV, cardholder names, and transactions are never read or stored.",
                        containerColor = NfcTheme.semantic.warningContainer.copy(alpha = 0.45f),
                        accentColor = NfcTheme.semantic.warning,
                        icon = Icons.Rounded.CreditCard
                    )
                }
            }
        }

        // Warning banner (if partial read, etc.)
        if (!result.isPaymentCard && !result.warningMessage.isNullOrBlank()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                    StatusBannerCard(
                        title = "Scan Note",
                        body = result.warningMessage,
                        containerColor = NfcTheme.semantic.warningContainer.copy(alpha = 0.4f),
                        accentColor = NfcTheme.semantic.warning,
                        icon = Icons.Rounded.Info
                    )
                }
            }
        }

        // RF & Memory Specs
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "RF & Memory Details", icon = Icons.Rounded.Memory)

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        result.technologies.forEach { tech ->
                            TechBadge(label = tech)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        result.atqa?.let {
                            MetricTile(label = "ATQA", value = it, modifier = Modifier.weight(1f))
                        }
                        result.sak?.let {
                            MetricTile(label = "SAK", value = it, modifier = Modifier.weight(1f))
                        }
                        result.ats?.let {
                            MetricTile(label = "ATS", value = it, modifier = Modifier.weight(1.4f))
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        result.memorySizeBytes?.let {
                            MetricTile(label = "Memory", value = "$it bytes", modifier = Modifier.weight(1f))
                        }
                        result.maxNdefSizeBytes?.let {
                            MetricTile(label = "Max NDEF", value = "$it bytes", modifier = Modifier.weight(1f))
                        }
                        if (result.isWritable != null) {
                            MetricTile(
                                label = "Status",
                                value = if (result.isWritable) "Writable" else "Read-Only",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Decoded NDEF Records (non-payment tags only)
        if (!result.isPaymentCard) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    SectionHeader(
                        title = "NDEF Records (${result.ndefRecords.size})",
                        icon = Icons.Rounded.DataObject
                    )
                }
            }

            if (result.ndefRecords.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                        StatusBannerCard(
                            title = if (result.isEmptyTag) "Empty NFC Tag" else "No NDEF Payload",
                            body = if (result.isEmptyTag) {
                                "This tag has no stored NDEF records yet. You can write text or a URL to it in the Write tab."
                            } else {
                                "No standard NDEF message was found. Check the memory pages or sector map below."
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            accentColor = MaterialTheme.colorScheme.secondary,
                            icon = Icons.Rounded.Shield
                        )
                    }
                }
            } else {
                itemsIndexed(result.ndefRecords) { index, record ->
                    Box(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
                        NdefRecordCard(index = index + 1, record = record, onCopied = onCopied)
                    }
                }
            }

            // MIFARE Ultralight / NTAG Pages
            if (result.ultralightPages.isNotEmpty()) {
                item {
                    ExpandableSectionCard(
                        title = "MIFARE Ultralight Pages (${result.ultralightPages.size})",
                        icon = Icons.Rounded.Memory,
                        expanded = expandUltralight,
                        onToggle = { expandUltralight = !expandUltralight }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            result.ultralightPages.forEach { page ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (page.pageIndex % 2 == 0) {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            RoundedCornerShape(6.dp)
                                        )
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "P${page.pageIndex.toString().padStart(2, '0')}",
                                        style = MonoSmallTextStyle,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = page.hexData,
                                        style = MonoSmallTextStyle,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = page.ascii,
                                        style = MonoSmallTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!page.label.isNullOrBlank()) {
                                    Text(
                                        text = "   ↳ ${page.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // MIFARE Classic Sectors
            if (result.mifareSectors.isNotEmpty() || !result.mifareStatusMessage.isNullOrBlank()) {
                item {
                    ExpandableSectionCard(
                        title = "MIFARE Classic Sectors (${result.mifareSectors.size})",
                        icon = Icons.Rounded.Lock,
                        expanded = expandMifare,
                        onToggle = { expandMifare = !expandMifare }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            result.mifareStatusMessage?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            result.mifareSectors.forEach { sector ->
                                MifareSectorItem(sector)
                            }
                        }
                    }
                }
            }

            // Raw NDEF Hex Dump
            if (result.rawNdefHex.isNotBlank()) {
                item {
                    ExpandableSectionCard(
                        title = "Raw NDEF Hex Dump",
                        icon = Icons.Rounded.Code,
                        expanded = expandRawHex,
                        onToggle = { expandRawHex = !expandRawHex }
                    ) {
                        val formatted = remember(result.rawNdefHex) {
                            runCatching {
                                HexUtils.formatHexDump(HexUtils.hexToBytes(result.rawNdefHex), 8)
                            }.getOrDefault(result.rawNdefHex)
                        }
                        HexDumpBox(
                            hexDump = formatted,
                            onCopy = { onCopied("Copied raw hex dump") }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showEditDialog) {
        EditMetadataDialog(
            initialName = result.customName,
            initialNote = result.note,
            onDismiss = { showEditDialog = false },
            onSave = { name, note ->
                onSaveMetadata(result.id, name, note)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun EmptyResultState(
    onGoToScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Contactless,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
            modifier = Modifier.size(72.dp)
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "No tag scanned yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Tap a physical card or launch a Demo Mode sample from the Scan screen to inspect its full details here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onGoToScan,
            modifier = Modifier.testTag("empty_result_go_scan_button")
        ) {
            Text("Go to Scan")
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MonoSmallTextStyle,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun NdefRecordCard(
    index: Int,
    record: DecodedNdefRecord,
    onCopied: (String) -> Unit
) {
    val context = LocalContext.current
    var showWifiKey by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when (record) {
                            is DecodedNdefRecord.Text -> Icons.Rounded.NoteAlt
                            is DecodedNdefRecord.Uri -> Icons.Rounded.Link
                            is DecodedNdefRecord.VCard -> Icons.Rounded.Badge
                            is DecodedNdefRecord.Wifi -> Icons.Rounded.Wifi
                            else -> Icons.Rounded.DataObject
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Record #$index • ${record.typeLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TechBadge(label = "${record.payloadSizeBytes} B")
            }

            when (record) {
                is DecodedNdefRecord.Text -> {
                    Text(
                        text = record.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Language: ${record.languageCode.ifBlank { "unspecified" }} • ${record.encoding}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is DecodedNdefRecord.Uri -> {
                    Text(
                        text = record.uri,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(record.uri))
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.testTag("open_uri_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text("Open Link")
                    }
                }
                is DecodedNdefRecord.VCard -> {
                    Text(
                        text = record.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    listOfNotNull(
                        record.title?.let { "Title" to it },
                        record.organization?.let { "Organization" to it },
                        record.phone?.let { "Phone" to it },
                        record.email?.let { "Email" to it },
                        record.website?.let { "Website" to it },
                        record.address?.let { "Address" to it }
                    ).forEach { (k, v) ->
                        KeyValueMonoRow(label = k, value = v)
                    }
                }
                is DecodedNdefRecord.Wifi -> {
                    KeyValueMonoRow(label = "SSID", value = record.ssid, allowCopy = true, onCopied = { onCopied("Copied SSID") })
                    KeyValueMonoRow(label = "Security", value = "${record.authType} / ${record.encryptionType}")
                    if (record.networkKey.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Network Key",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (showWifiKey) record.networkKey else "•".repeat(record.networkKey.length.coerceAtMost(14)),
                                    style = MonoSmallTextStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showWifiKey = !showWifiKey },
                                modifier = Modifier.testTag("toggle_wifi_key_button")
                            ) {
                                Icon(
                                    imageVector = if (showWifiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (showWifiKey) "Hide Wi-Fi password" else "Show Wi-Fi password",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                is DecodedNdefRecord.Mime -> {
                    Text(
                        text = record.mimeType,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    record.textPreview?.let {
                        Text(
                            text = it,
                            style = MonoSmallTextStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                is DecodedNdefRecord.External -> {
                    Text(
                        text = record.domainType,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    record.textPreview?.let {
                        Text(text = it, style = MonoSmallTextStyle, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                is DecodedNdefRecord.Empty -> {
                    Text(
                        text = "Empty record",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is DecodedNdefRecord.Unknown -> {
                    Text(
                        text = "${record.tnfName}: ${record.typeName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (record.rawHex.isNotBlank()) {
                HexDumpBox(
                    hexDump = record.rawHex,
                    onCopy = { onCopied("Copied record hex") }
                )
            }
        }
    }
}

@Composable
private fun MifareSectorItem(sector: MifareClassicSector) {
    val isUnlocked = sector.status == SectorStatus.READ_DEFAULT_KEY
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            if (isUnlocked) NfcTheme.semantic.success.copy(alpha = 0.3f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (isUnlocked) NfcTheme.semantic.success else NfcTheme.semantic.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sector ${sector.sectorIndex}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                TechBadge(
                    label = if (isUnlocked) "UNLOCKED" else "LOCKED",
                    containerColor = if (isUnlocked) NfcTheme.semantic.successContainer else NfcTheme.semantic.warningContainer,
                    contentColor = if (isUnlocked) NfcTheme.semantic.success else NfcTheme.semantic.warning
                )
            }
            sector.keyUsed?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            sector.note?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            sector.blocks.forEach { block ->
                Text(
                    text = "B${block.blockIndex.toString().padStart(2, '0')}: ${block.hexData}" +
                        if (block.isTrailer) "  [Trailer]" else "",
                    style = MonoSmallTextStyle,
                    color = if (block.isTrailer) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            }
        }
    }
}

@Composable
private fun ExpandableSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
fun EditMetadataDialog(
    initialName: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (name: String, note: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var note by remember { mutableStateOf(initialNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Card Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Custom Name") },
                    placeholder = { Text("e.g. Office Badge, Keyfob") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_card_name_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    placeholder = { Text("Add location or purpose") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_card_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, note) },
                modifier = Modifier.testTag("save_card_metadata_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
