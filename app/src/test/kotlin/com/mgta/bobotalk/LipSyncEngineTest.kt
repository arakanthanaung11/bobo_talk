package com.mgta.bobotalk

import com.mgta.bobotalk.domain.engine.LipSyncEngine
import com.mgta.bobotalk.domain.engine.MouthState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LipSyncEngineTest {

    @Test
    fun `silence keeps mouth closed`() {
        val engine = LipSyncEngine()
        engine.start()
        repeat(10) { engine.updateAmplitude(0f) }
        assertEquals(0f, engine.mouthOpen.value, 0.001f)
        assertEquals(MouthState.CLOSED, engine.mouthState)
    }

    @Test
    fun `loud audio opens mouth wide`() {
        val engine = LipSyncEngine()
        engine.start()
        repeat(10) { engine.updateAmplitude(0.6f) }
        assertTrue(engine.mouthOpen.value > 0.7f)
        assertEquals(MouthState.WIDE_OPEN, engine.mouthState)
    }

    @Test
    fun `mouth returns to closed after stop`() {
        val engine = LipSyncEngine()
        engine.start()
        repeat(5) { engine.updateAmplitude(0.5f) }
        engine.stop()
        assertEquals(0f, engine.mouthOpen.value, 0.001f)
    }

    @Test
    fun `amplitude is ignored before start`() {
        val engine = LipSyncEngine()
        engine.updateAmplitude(0.9f)
        assertEquals(0f, engine.mouthOpen.value, 0.001f)
    }

    @Test
    fun `rms of silence is zero and of full scale is near one`() {
        assertEquals(0f, LipSyncEngine.rmsOfPcm16(ShortArray(100)), 0.001f)
        val loud = ShortArray(100) { Short.MAX_VALUE }
        assertTrue(LipSyncEngine.rmsOfPcm16(loud) > 0.99f)
    }

    @Test
    fun `rms of pcm bytes matches samples`() {
        val bytes = byteArrayOf(0x00, 0x40, 0x00, 0xC0.toByte()) // +16384, -16384
        assertEquals(0.5f, LipSyncEngine.rmsOfPcm16Bytes(bytes), 0.01f)
    }
}
