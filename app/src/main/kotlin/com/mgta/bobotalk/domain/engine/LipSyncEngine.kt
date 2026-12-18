package com.mgta.bobotalk.domain.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class MouthState { CLOSED, SLIGHTLY_OPEN, HALF_OPEN, WIDE_OPEN }

/**
 * Converts real audio amplitude (RMS of PCM samples being played) into a
 * smoothed mouth-opening value in [0, 1] for the character renderer.
 *
 * Attack is fast so plosives open the mouth promptly; release is slower so
 * the mouth does not jitter shut between syllables.
 */
class LipSyncEngine {
    private val _mouthOpen = MutableStateFlow(0f)
    val mouthOpen: StateFlow<Float> = _mouthOpen.asStateFlow()

    private var running = false
    private var smoothed = 0f

    fun start() {
        running = true
    }

    /** [rms] is normalised amplitude in [0, 1] (see [rmsOfPcm16]). */
    fun updateAmplitude(rms: Float) {
        if (!running) return
        // Speech RMS is usually well below 1.0; expand the useful range.
        val target = min(1f, max(0f, rms) * GAIN)
        smoothed = if (target > smoothed) {
            smoothed + (target - smoothed) * ATTACK
        } else {
            smoothed + (target - smoothed) * RELEASE
        }
        if (smoothed < 0.01f) smoothed = 0f
        _mouthOpen.value = smoothed
    }

    fun stop() {
        running = false
        reset()
    }

    fun reset() {
        smoothed = 0f
        _mouthOpen.value = 0f
    }

    val mouthState: MouthState
        get() = when {
            smoothed < 0.08f -> MouthState.CLOSED
            smoothed < 0.35f -> MouthState.SLIGHTLY_OPEN
            smoothed < 0.7f -> MouthState.HALF_OPEN
            else -> MouthState.WIDE_OPEN
        }

    companion object {
        private const val GAIN = 3.2f
        private const val ATTACK = 0.65f
        private const val RELEASE = 0.28f

        /** Normalised RMS of 16-bit PCM samples in [0, 1]. */
        fun rmsOfPcm16(samples: ShortArray, count: Int = samples.size): Float {
            if (count <= 0) return 0f
            var sum = 0.0
            val n = min(count, samples.size)
            for (i in 0 until n) {
                val v = samples[i] / 32768.0
                sum += v * v
            }
            return sqrt(sum / n).toFloat()
        }

        /** Normalised RMS of little-endian 16-bit PCM bytes in [0, 1]. */
        fun rmsOfPcm16Bytes(bytes: ByteArray, count: Int = bytes.size): Float {
            val samples = count / 2
            if (samples <= 0) return 0f
            var sum = 0.0
            for (i in 0 until samples) {
                val lo = bytes[i * 2].toInt() and 0xFF
                val hi = bytes[i * 2 + 1].toInt()
                val v = ((hi shl 8) or lo) / 32768.0
                sum += v * v
            }
            return sqrt(sum / samples).toFloat()
        }
    }
}
