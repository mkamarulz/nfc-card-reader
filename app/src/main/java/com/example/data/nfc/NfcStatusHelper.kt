package com.example.data.nfc

import android.content.Context
import android.content.Intent
import android.nfc.NfcAdapter
import android.provider.Settings
import com.example.domain.model.NfcHardwareStatus

object NfcStatusHelper {

    fun getAdapter(context: Context): NfcAdapter? = NfcAdapter.getDefaultAdapter(context)

    fun checkStatus(context: Context): NfcHardwareStatus {
        val adapter = getAdapter(context) ?: return NfcHardwareStatus.Unsupported
        return if (adapter.isEnabled) {
            NfcHardwareStatus.SupportedEnabled
        } else {
            NfcHardwareStatus.SupportedDisabled
        }
    }

    fun buildNfcSettingsIntent(): Intent {
        return Intent(Settings.ACTION_NFC_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
