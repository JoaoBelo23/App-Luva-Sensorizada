package com.librasconnect.platform.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.librasconnect.domain.feedback.VibrationController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Controlador de vibracao no smartphone compativel com minSdk 26 ate API 35+.
 *
 * - Usa padrao ritmico leve (pulsado) exclusivamente durante a janela ativa de fala do TTS.
 * - Cancela imediatamente em [stop] e possui limite de seguranca para nunca vibrar indefinidamente.
 */
class AndroidVibrationController(
    context: Context
) : VibrationController {

    private val appContext: Context = context.applicationContext
    private val vibrator: Vibrator? = resolveVibrator(appContext)
    private val watchdogScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Any()
    private var safetyStopJob: Job? = null

    override fun startForSpeech() {
        val targetVibrator = vibrator ?: return
        if (!runCatching { targetVibrator.hasVibrator() }.getOrDefault(false)) return

        val effect = runCatching {
            if (targetVibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(SPEECH_PULSE_TIMINGS, SPEECH_PULSE_AMPLITUDES, 0)
            } else {
                VibrationEffect.createWaveform(SPEECH_PULSE_TIMINGS, 0)
            }
        }.getOrNull() ?: return

        synchronized(lock) {
            safetyStopJob?.cancel()
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attributes = VibrationAttributes.createForUsage(
                        VibrationAttributes.USAGE_ACCESSIBILITY
                    )
                    targetVibrator.vibrate(effect, attributes)
                } else {
                    @Suppress("DEPRECATION")
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                    @Suppress("DEPRECATION")
                    targetVibrator.vibrate(effect, audioAttributes)
                }
            }

            safetyStopJob = watchdogScope.launch {
                delay(MAX_SPEECH_VIBRATION_MS)
                stop()
            }
        }
    }

    override fun stop() {
        synchronized(lock) {
            safetyStopJob?.cancel()
            safetyStopJob = null
            runCatching { vibrator?.cancel() }
        }
    }

    override fun shutdown() {
        stop()
        watchdogScope.cancel()
    }

    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    companion object {
        private val SPEECH_PULSE_TIMINGS = longArrayOf(0L, 110L, 75L)
        private val SPEECH_PULSE_AMPLITUDES = intArrayOf(0, 145, 0)
        private const val MAX_SPEECH_VIBRATION_MS = 30_000L
    }
}
