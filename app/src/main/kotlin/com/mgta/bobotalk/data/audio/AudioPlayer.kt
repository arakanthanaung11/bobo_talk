package com.mgta.bobotalk.data.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.PlaybackParams
import com.mgta.bobotalk.domain.engine.LipSyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * WAV playback with [AudioTrack]. Pitch / speed use [PlaybackParams], which
 * shifts pitch independently of speed on supported devices; if a device
 * rejects the parameters we fall back to normal playback instead of failing.
 *
 * Amplitude of the exact PCM chunk being written is reported through
 * [onAmplitude] so the mouth follows the real audio (lip-sync).
 */
class AudioPlayer {

    @Volatile
    private var stopRequested = false

    @Volatile
    var isPlaying: Boolean = false
        private set

    fun requestStop() {
        stopRequested = true
    }

    suspend fun play(
        file: File,
        pitch: Float = 1.0f,
        speed: Float = 1.0f,
        volume: Float = 1.0f,
        onAmplitude: (Float) -> Unit = {}
    ): Result<Unit> = withContext(Dispatchers.IO) {
        stopRequested = false
        if (!file.exists()) {
            return@withContext Result.failure(IllegalStateException("Recording file is missing."))
        }
        val wav = try {
            parseWav(file)
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        val channelMask = if (wav.channels == 2) {
            AudioFormat.CHANNEL_OUT_STEREO
        } else {
            AudioFormat.CHANNEL_OUT_MONO
        }
        val minBuffer = AudioTrack.getMinBufferSize(
            wav.sampleRate, channelMask, AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            return@withContext Result.failure(
                IllegalStateException("Audio playback is not available on this device.")
            )
        }
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(wav.sampleRate)
                        .setChannelMask(channelMask)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuffer, wav.sampleRate / 2))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        try {
            track.setVolume(volume.coerceIn(0f, 1f))
            try {
                track.playbackParams = PlaybackParams()
                    .setPitch(pitch.coerceIn(0.5f, 2.0f))
                    .setSpeed(speed.coerceIn(0.5f, 2.0f))
            } catch (_: Exception) {
                // Device rejected pitch/speed params: play normally.
            }
            isPlaying = true
            track.play()
            RandomAccessFile(file, "r").use { input ->
                input.seek(wav.dataOffset)
                val chunk = ByteArray(4096)
                var remaining = wav.dataLength
                while (!stopRequested && remaining > 0) {
                    val toRead = minOf(chunk.size.toLong(), remaining).toInt()
                    val read = input.read(chunk, 0, toRead)
                    if (read <= 0) break
                    onAmplitude(LipSyncEngine.rmsOfPcm16Bytes(chunk, read))
                    var written = 0
                    while (written < read && !stopRequested) {
                        val n = track.write(chunk, written, read - written)
                        if (n < 0) break
                        written += n
                    }
                    remaining -= read
                }
            }
            if (!stopRequested) {
                // Let the buffered tail finish instead of cutting it off.
                val tailMillis = (track.bufferSizeInFrames * 1000L /
                    maxOf(1, wav.sampleRate) / speed.coerceAtLeast(0.5f)).toLong()
                delay(minOf(tailMillis, 1_500L))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            isPlaying = false
            onAmplitude(0f)
            try {
                track.pause()
                track.flush()
                track.stop()
            } catch (_: Exception) {
            }
            track.release()
        }
    }

    private data class WavInfo(
        val sampleRate: Int,
        val channels: Int,
        val dataOffset: Long,
        val dataLength: Long
    )

    private fun parseWav(file: File): WavInfo {
        RandomAccessFile(file, "r").use { input ->
            val header = ByteArray(44)
            if (input.read(header) < 44 ||
                String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE"
            ) {
                // Assume raw 44.1 kHz mono PCM.
                return WavInfo(44_100, 1, 0, file.length())
            }
            val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            var channels = buf.getShort(22).toInt()
            var sampleRate = buf.getInt(24)
            // Walk chunks to find "data" (TTS engines may add extra chunks).
            var offset = 12L
            while (offset + 8 <= file.length()) {
                input.seek(offset)
                val chunkHeader = ByteArray(8)
                if (input.read(chunkHeader) < 8) break
                val id = String(chunkHeader, 0, 4)
                val size = ByteBuffer.wrap(chunkHeader, 4, 4)
                    .order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                if (id == "fmt " && size >= 16) {
                    val fmt = ByteArray(16)
                    input.read(fmt)
                    val fb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                    channels = fb.getShort(2).toInt()
                    sampleRate = fb.getInt(4)
                }
                if (id == "data") {
                    return WavInfo(
                        sampleRate = if (sampleRate > 0) sampleRate else 44_100,
                        channels = if (channels == 2) 2 else 1,
                        dataOffset = offset + 8,
                        dataLength = minOf(size, file.length() - offset - 8)
                    )
                }
                offset += 8 + size + (size % 2)
            }
            return WavInfo(44_100, 1, 44, file.length() - 44)
        }
    }
}
