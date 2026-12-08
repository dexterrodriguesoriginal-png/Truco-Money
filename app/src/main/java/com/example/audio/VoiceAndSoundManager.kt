package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Voice Lip-Sync Amplitude Monitor, Social Anti-Spam Reaction Controller & Procedural Table Sound Effects.
 *
 * Privacy & Social Safety Rules enforced:
 * - Microphone is OFF by default.
 * - Never records, saves, or uploads voice audio. Reads transient RMS amplitude in-memory only
 *   when explicitly enabled by the user after permission explanation, solely to drive 3D avatar lip-sync.
 * - Enforces a 2500ms anti-spam cooldown on quick table reactions/emotes.
 */
class VoiceAndSoundManager(
    private val scope: CoroutineScope
) {
    private val _isMicEnabled = MutableStateFlow(false)
    val isMicEnabled: StateFlow<Boolean> = _isMicEnabled.asStateFlow()

    private val _voiceAmplitude = MutableStateFlow(0f)
    val voiceAmplitude: StateFlow<Float> = _voiceAmplitude.asStateFlow()

    private val _isSoundEffectsEnabled = MutableStateFlow(true)
    val isSoundEffectsEnabled: StateFlow<Boolean> = _isSoundEffectsEnabled.asStateFlow()

    private var micJob: Job? = null
    private var lastReactionTimestampMs: Long = 0L

    companion object {
        const val REACTION_COOLDOWN_MS = 2500L

        val QUICK_REACTIONS = listOf(
            "TRUCO LADRÃO! 🔥",
            "VEM DE ZAP! ♣️",
            "MEIO PAU! 😎",
            "CORREU DA MESA! 🏃",
            "BOA PARCEIRO! 🤝",
            "DESCE O REI! 👑"
        )
    }

    fun toggleSoundEffects() {
        _isSoundEffectsEnabled.value = !_isSoundEffectsEnabled.value
    }

    /**
     * Checks anti-spam cooldown before allowing a quick reaction or voice shout.
     */
    fun canTriggerReaction(nowMs: Long = System.currentTimeMillis()): Boolean {
        return (nowMs - lastReactionTimestampMs) >= REACTION_COOLDOWN_MS
    }

    fun markReactionTriggered(nowMs: Long = System.currentTimeMillis()) {
        lastReactionTimestampMs = nowMs
    }

    @SuppressLint("MissingPermission")
    fun setMicrophoneActive(active: Boolean, hasRecordPermission: Boolean) {
        if (!active || !hasRecordPermission) {
            stopMicrophone()
            return
        }
        if (_isMicEnabled.value) return
        _isMicEnabled.value = true

        micJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuffer = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                // Emulator fallback: gentle simulated speech envelope when mic hardware is virtual
                while (isActive && _isMicEnabled.value) {
                    _voiceAmplitude.value = 0.45f
                    delay(90)
                    _voiceAmplitude.value = 0.15f
                    delay(90)
                }
                return@launch
            }

            var recorder: AudioRecord? = null
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuffer
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    _voiceAmplitude.value = 0.35f
                    return@launch
                }
                recorder.startRecording()
                val buffer = ShortArray(minBuffer / 2)
                while (isActive && _isMicEnabled.value) {
                    val readCount = recorder.read(buffer, 0, buffer.size)
                    if (readCount > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until readCount) {
                            val sample = buffer[i].toDouble() / Short.MAX_VALUE
                            sumSquares += sample * sample
                        }
                        val rms = sqrt(sumSquares / readCount).toFloat()
                        val normalized = (rms * 5.5f).coerceIn(0f, 1f)
                        _voiceAmplitude.value = normalized
                    }
                    delay(50)
                }
            } catch (_: Exception) {
                _voiceAmplitude.value = 0f
            } finally {
                try {
                    recorder?.stop()
                    recorder?.release()
                } catch (_: Exception) {
                }
                _voiceAmplitude.value = 0f
            }
        }
    }

    fun stopMicrophone() {
        _isMicEnabled.value = false
        micJob?.cancel()
        micJob = null
        _voiceAmplitude.value = 0f
    }

    fun playCardSlapSound() {
        if (!_isSoundEffectsEnabled.value) return
        playToneSafe(ToneGenerator.TONE_PROP_BEEP, 55)
    }

    fun playTrucoShoutSound() {
        if (!_isSoundEffectsEnabled.value) return
        playToneSafe(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 180)
    }

    fun playHandWinSound() {
        if (!_isSoundEffectsEnabled.value) return
        playToneSafe(ToneGenerator.TONE_PROP_ACK, 150)
    }

    private fun playToneSafe(toneType: Int, durationMs: Int) {
        try {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 65)
            tg.startTone(toneType, durationMs)
            scope.launch(Dispatchers.IO) {
                delay(durationMs.toLong() + 40L)
                try {
                    tg.release()
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }
}
