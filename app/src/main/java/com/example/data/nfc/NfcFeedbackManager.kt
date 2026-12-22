package com.example.data.nfc

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.domain.model.AppSettings

class NfcFeedbackManager(private val context: Context) {

    fun playScanFeedback(settings: AppSettings, isError: Boolean = false) {
        if (settings.vibrateOnScan) {
            vibrate(isError)
        }
        if (settings.soundOnScan) {
            playTone(isError)
        }
    }

    private fun vibrate(isError: Boolean) {
        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                val effect = if (isError) {
                    VibrationEffect.createWaveform(longArrayOf(0, 60, 50, 90), -1)
                } else {
                    VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE)
                }
                vibrator.vibrate(effect)
            }
        }
    }

    private fun playTone(isError: Boolean) {
        runCatching {
            val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            val tone = if (isError) ToneGenerator.TONE_PROP_NACK else ToneGenerator.TONE_PROP_BEEP2
            toneGen.startTone(tone, if (isError) 180 else 110)
            // Release after short delay on background thread to avoid cutting tone
            Thread {
                runCatching {
                    Thread.sleep(240)
                    toneGen.release()
                }
            }.start()
        }
    }
}
