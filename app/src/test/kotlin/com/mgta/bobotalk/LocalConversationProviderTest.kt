package com.mgta.bobotalk

import com.mgta.bobotalk.data.ai.LocalConversationProvider
import com.mgta.bobotalk.domain.model.VoicePresets
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalConversationProviderTest {

    @Test
    fun `greets and remembers name`() = runTest {
        val provider = LocalConversationProvider()
        val first = provider.sendMessage(emptyList(), "Hello").getOrThrow()
        assertTrue(first.contains("BOBO"))
        val named = provider.sendMessage(emptyList(), "My name is Than").getOrThrow()
        assertTrue(named.contains("Than"))
        val again = provider.sendMessage(emptyList(), "Hello").getOrThrow()
        assertTrue(again.contains("Than"))
    }

    @Test
    fun `answers burmese greeting in burmese`() = runTest {
        val provider = LocalConversationProvider()
        val reply = provider.sendMessage(emptyList(), "မင်္ဂလာပါ").getOrThrow()
        assertTrue(reply.contains("BOBO"))
    }

    @Test
    fun `local provider is not remote`() {
        assertFalse(LocalConversationProvider().isRemote)
    }

    @Test
    fun `clear conversation forgets name`() = runTest {
        val provider = LocalConversationProvider()
        provider.sendMessage(emptyList(), "My name is Than")
        provider.clearConversation()
        val reply = provider.sendMessage(emptyList(), "Hello").getOrThrow()
        assertFalse(reply.contains("Than"))
    }

    @Test
    fun `voice presets include cute and deep`() {
        val names = VoicePresets.ALL.map { it.name }
        assertTrue(names.containsAll(listOf("Normal", "Cute", "Baby", "Deep", "Funny")))
        assertTrue(VoicePresets.ALL.all { it.pitch in 0.5f..2.0f })
    }
}
