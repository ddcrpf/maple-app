package com.finguard.ui.voice

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.abs

class VoiceRecorder(private val onAudioChunk: (ByteArray) -> Unit) {
    private var audioRecord: AudioRecord? = null
    private var isRecording = false
    private val sampleRate = 16000 // 16kHz for Sarvam STT
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val chunkSize = 320 // 20ms at 16kHz = 320 bytes (160 samples × 2 bytes)

    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)

    fun startRecording() {
        if (isRecording) return

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                audioFormat,
                bufferSize
            )

            audioRecord?.let {
                if (it.state == AudioRecord.STATE_INITIALIZED) {
                    it.startRecording()
                    isRecording = true
                    // Start recording in background coroutine
                    recordAudioLoop()
                }
            }
        } catch (e: Exception) {
            throw RuntimeException("Failed to start recording: ${e.message}")
        }
    }

    fun stopRecording() {
        isRecording = false
        audioRecord?.let {
            if (it.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                it.stop()
            }
            it.release()
        }
        audioRecord = null
    }

    private fun recordAudioLoop() {
        CoroutineScope(Dispatchers.Default).launch {
            val audioBuffer = ByteArray(chunkSize)

            while (isRecording) {
                val bytesRead = audioRecord?.read(audioBuffer, 0, chunkSize) ?: 0

                if (bytesRead > 0) {
                    // Send chunk to client
                    onAudioChunk(audioBuffer.copyOfRange(0, bytesRead))
                }
            }
        }
    }

    /**
     * Calculate waveform amplitude for visualization (0.0 to 1.0)
     * Used to draw animated waveform during recording
     */
    fun getWaveformAmplitude(audioBytes: ByteArray): Float {
        if (audioBytes.isEmpty()) return 0f

        var sum = 0L
        var i = 0
        while (i < audioBytes.size - 1) {
            // Convert 2 bytes to int16
            val sample = ((audioBytes[i + 1].toInt() shl 8) or (audioBytes[i].toInt() and 0xFF))
            sum += abs(sample.toLong())
            i += 2
        }

        val average = sum / (audioBytes.size / 2)
        val normalized = (average / 32768.0).coerceIn(0.0, 1.0)
        return normalized.toFloat()
    }
}
