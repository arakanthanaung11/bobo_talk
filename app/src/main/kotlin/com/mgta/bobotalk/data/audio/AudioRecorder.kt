package com.mgta.bobotalk.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.mgta.bobotalk.domain.engine.LipSyncEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class RecordingResult(val file: File, val durationMillis: Long, val peakRms: Float)

/**
 * Microphone capture with [AudioRecord]: 44.1 kHz mono 16-bit PCM, written to
 * app-private storage as a WAV file. Recording only ever starts from an
 * explicit user action and stops at [MAX_DURATION_MILLIS] at the latest.
 */
class AudioRecorder(private val recordingsDir: File) {

    @Volatile
    private var stopRequested = false

    @Volatile
    var isRecording: Boolean = false
        private set

    fun requestStop() {
        stopRequested = true
    }

    /**
     * Records until [requestStop] is called or the safety limit is reached.
     * [onAmplitude] receives normalised RMS levels for the waveform / UI.
     * Caller must hold RECORD_AUDIO permission.
     */
    @SuppressLint("MissingPermission")
    suspend fun record(onAmplitude: (Float) -> Unit): Result<RecordingResult> =
        withContext(Dispatchers.IO) {
            stopRequested = false
            recordingsDir.mkdirs()
            val pcmFile = File(recordingsDir, "recording_${System.currentTimeMillis()}.pcm")
            val minBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuffer <= 0) {
                return@withContext Result.failure(
                    IllegalStateException("Microphone is not available on this device.")
                )
            }
            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer, SAMPLE_RATE) // ~0.5 s of audio
                )
            } catch (e: Exception) {
                return@withContext Result.failure(e)
            }
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                return@withContext Result.failure(
                    IllegalStateException("Could not initialise the microphone.")
                )
            }

            var totalBytes = 0L
            var peak = 0f
            val startedAt = System.currentTimeMillis()
            try {
                isRecording = true
                recorder.startRecording()
                FileOutputStream(pcmFile).use { out ->
                    val buffer = ShortArray(2048)
                    val byteBuffer = ByteBuffer.allocate(buffer.size * 2)
                        .order(ByteOrder.LITTLE_ENDIAN)
                    while (!stopRequested &&
                        System.currentTimeMillis() - startedAt < MAX_DURATION_MILLIS
                    ) {
                        val read = recorder.read(buffer, 0, buffer.size)
                        if (read < 0) break
                        if (read == 0) continue
                        val rms = LipSyncEngine.rmsOfPcm16(buffer, read)
                        if (rms > peak) peak = rms
                        onAmplitude(rms)
                        byteBuffer.clear()
                        for (i in 0 until read) byteBuffer.putShort(buffer[i])
                        out.write(byteBuffer.array(), 0, read * 2)
                        totalBytes += read * 2
                    }
                }
            } catch (e: Exception) {
                pcmFile.delete()
                return@withContext Result.failure(e)
            } finally {
                isRecording = false
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }

            val durationMillis = totalBytes * 1000 / (SAMPLE_RATE * 2)
            if (totalBytes == 0L) {
                pcmFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("No audio was recorded.")
                )
            }
            val wavFile = File(recordingsDir, pcmFile.nameWithoutExtension + ".wav")
            writeWav(pcmFile, wavFile)
            pcmFile.delete()
            Result.success(RecordingResult(wavFile, durationMillis, peak))
        }

    private fun writeWav(pcm: File, wav: File) {
        val pcmLength = pcm.length()
        RandomAccessFile(wav, "rw").use { out ->
            out.write(ByteArray(44)) // header placeholder
            pcm.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                }
            }
            out.seek(0)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt((36 + pcmLength).toInt())
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1) // PCM
            header.putShort(1) // mono
            header.putInt(SAMPLE_RATE)
            header.putInt(SAMPLE_RATE * 2)
            header.putShort(2) // block align
            header.putShort(16) // bits per sample
            header.put("data".toByteArray())
            header.putInt(pcmLength.toInt())
            out.write(header.array())
        }
    }

    companion object {
        const val SAMPLE_RATE = 44_100
        const val MAX_DURATION_MILLIS = 30_000L
    }
}
