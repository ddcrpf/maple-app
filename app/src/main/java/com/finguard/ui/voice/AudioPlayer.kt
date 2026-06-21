package com.finguard.ui.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AudioPlayer {
    private var audioTrack: AudioTrack? = null
    private var isPlaying = false
    private val sampleRate = 16000 // 16kHz
    private val channelConfig = AudioFormat.CHANNEL_OUT_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private var onPlaybackComplete: (() -> Unit)? = null

    private val bufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, audioFormat)

    fun initialize() {
        audioTrack = AudioTrack(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build(),
            AudioFormat.Builder()
                .setSampleRate(sampleRate)
                .setChannelMask(channelConfig)
                .setEncoding(audioFormat)
                .build(),
            bufferSize,
            AudioTrack.MODE_STREAM,
            android.media.AudioManager.AUDIO_SESSION_ID_GENERATE
        )
    }

    fun playAudioChunk(audioBytes: ByteArray) {
        if (!isPlaying) {
            audioTrack?.play()
            isPlaying = true
        }

        audioTrack?.write(audioBytes, 0, audioBytes.size)
    }

    fun stopPlayback() {
        isPlaying = false
        audioTrack?.stop()
    }

    fun release() {
        stopPlayback()
        audioTrack?.release()
        audioTrack = null
    }

    fun setOnPlaybackCompleteListener(listener: () -> Unit) {
        onPlaybackComplete = listener
    }

    fun notifyPlaybackComplete() {
        stopPlayback()
        onPlaybackComplete?.invoke()
    }
}
