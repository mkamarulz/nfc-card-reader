# NFC Card Reader

A native, 100% offline Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, and **MVVM** architecture for reading, decoding, writing, and logging NFC tags and contactless cards.

## Privacy & Safety Guarantees

- **Zero Internet Permission** — `android.permission.INTERNET` is explicitly removed (`tools:node="remove"`). All history and preferences live exclusively on the device.
- **No Cloud Backups** — `allowBackup="false"` and extraction rules exclude databases and preferences.
- **Payment Card Protection** — When an ISO-DEP card responds to `SELECT PPSE` (`2PAY.SYS.DDF01`) as an EMV payment card, scanning stops immediately. No PAN, expiry date, CVV, cardholder name, or transaction record is ever read or stored.
- **Default Public Keys Only** — MIFARE Classic sector reads try only well-known public default keys (`FF..FF`, `A0..A5`, `D3..F7`, `00..00`). Locked sectors are reported cleanly without cracking or brute forcing.
- **No Cloning or Emulation** — No HCE emulation or UID cloning features are included.

## Architecture (MVVM)

```
app/src/main/java/com/example/
├── NfcReaderApplication.kt       # Lightweight DI AppContainer host
├── MainActivity.kt                 # Edge-to-edge host, NfcAdapter.enableReaderMode lifecycle, SAF CSV export
├── domain/
│   ├── model/                      # TagScanResult, DecodedNdefRecord, MIFARE models, AppSettings, WriteState
│   └── parser/                     # Pure Kotlin (JVM-testable): HexUtils, NdefPayloadParser, EmvDetector, CsvExporter
├── data/
│   ├── local/                      # Room (ScanRecordEntity, ScanRecordDao, AppDatabase) & SettingsDataStore
│   ├── nfc/                        # NfcStatusHelper, NfcTagReader, NfcTagWriter, NfcFeedbackManager, DemoTagFactory
│   └── repository/                 # ScanRepository with privacy-safe serialization
└── ui/
    ├── theme/                      # Material 3 Light/Dark palette, Space Grotesk + Inter + JetBrains Mono
    ├── navigation/                 # Adaptive NavigationBar (phones) / NavigationRail (tablets)
    ├── state/                      # MainViewModel (StateFlow / SharedFlow)
    ├── components/                 # NfcRadarAnimation (Canvas), TechBadge, HexDumpBox, StatusBannerCard
    └── screens/                    # ScanScreen, ResultScreen, HistoryScreen, WriteScreen, SettingsScreen
```

## Supported Technologies & Formats

- **Hardware Modes**: `NfcAdapter.enableReaderMode` (active only while Scan or armed Write screen is visible) supporting **NFC-A**, **NFC-B**, **NFC-F**, **NFC-V**, and **ISO-DEP**.
- **NDEF Decoding**: Well-Known Text (UTF-8/UTF-16), URI (all 36 NFC Forum prefixes), MIME, vCard (`FN`, `ORG`, `TITLE`, `TEL`, `EMAIL`, `URL`, `ADR`), Wi-Fi Simple Configuration TLV (`SSID`, Auth, Encryption, masked Key), External, Empty, and Raw Hex dumps.
- **Memory Maps**: MIFARE Ultralight / NTAG page dumps (CC-aware sizing) and MIFARE Classic sector dumps (default public keys only).
- **Writing**: NDEF Text and URL records with live byte-size estimation, read-only/capacity checks, payment-card write blocking, and overwrite confirmation dialogs.
- **History & Export**: Local Room database with custom names, notes, search, filter chips, delete confirmation, and zero-permission Storage Access Framework (SAF) CSV export.

## Build & Install

Requirements: Android Studio (latest stable) with JDK 17+, Android SDK 37 (`minSdk 26`).

```bash
# Build debug APK
./gradlew :app:assembleDebug

# Install onto a connected Android device with USB debugging enabled
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Testing

### 1. Run Unit Tests (NDEF, Hex, EMV Detector, CSV Exporter)

```bash
./gradlew :app:testDebugUnitTest
```

### 2. Test Without NFC Hardware (Demo Mode)

1. Open the app on an emulator or phone without NFC hardware.
2. On the **Scan** screen, the **Demo Mode Samples** strip appears automatically (you can also enable it anytime in **Settings**).
3. Tap any sample card (`NTAG215 • URL`, `Wi-Fi Tag`, `vCard Badge`, `Text Label`, `Classic 1K`, `Payment Card`, `Empty Tag`) to inspect decoded fields, memory maps, and raw hex dumps, and test history search, editing, deletion, and CSV export.
4. On the **Write** screen, tap **Simulate Write (Demo Mode)** to preview the overwrite confirmation dialog.

### 3. Test With Physical NFC Tags

1. Ensure NFC is enabled on your phone (if off, tap **Open NFC Settings** from the Scan screen).
2. Keep the **Scan** screen visible and hold an NTAG213/215/216, Ultralight, MIFARE Classic, FeliCa, ISO 15693, or contactless card steady against the back of your device.
3. To write, open the **Write** tab, choose **URL** or **Text**, tap **Tap Tag to Write**, and touch a writable tag.
