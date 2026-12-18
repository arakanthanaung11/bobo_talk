package com.mgta.bobotalk.domain.model

import java.util.Locale

/** Visual / behavioural state of BOBO. Driven by [com.mgta.bobotalk.presentation.HomeViewModel]. */
enum class CharacterState {
    IDLE, LISTENING, THINKING, TALKING, HAPPY, SAD, SURPRISED, ANGRY, SLEEPING, ERROR
}

/** What the microphone / text input does. */
enum class TalkMode(val label: String) {
    MIMIC("Mimic Me"),
    AI("Talk to BOBO"),
    TEXT("Type & Speak")
}

/**
 * Speech language. Burmese is only actually usable when the device's
 * recognition / TTS engine provides it; the app checks at runtime and
 * says so honestly instead of pretending.
 */
enum class LanguageOption(val label: String, val tag: String) {
    EN_US("English (US)", "en-US"),
    EN_UK("English (UK)", "en-GB"),
    MYANMAR("Burmese (Myanmar)", "my-MM");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        fun fromName(name: String?): LanguageOption =
            entries.firstOrNull { it.name == name } ?: EN_US
    }
}

/** Voice pitch presets for recorded-voice playback. Effect varies by device. */
data class VoicePreset(val name: String, val pitch: Float, val speed: Float = 1.0f)

object VoicePresets {
    val ALL = listOf(
        VoicePreset("Normal", 1.0f),
        VoicePreset("Cute", 1.4f),
        VoicePreset("Baby", 1.7f),
        VoicePreset("Deep", 0.8f),
        VoicePreset("Funny", 1.9f, speed = 1.05f),
        VoicePreset("Slow", 0.9f, speed = 0.75f),
        VoicePreset("Fast", 1.2f, speed = 1.35f)
    )
}

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

/** Persisted user settings (DataStore). */
data class AppSettings(
    val pitch: Float = 1.4f,
    val playbackSpeed: Float = 1.0f,
    val speechRate: Float = 1.0f,
    val language: LanguageOption = LanguageOption.EN_US,
    val soundOn: Boolean = true,
    val vibrationOn: Boolean = true,
    val backgroundAnimation: Boolean = true,
    val darkMode: Boolean = false,
    val characterSize: Float = 1.0f,
    val animationIntensity: Float = 1.0f,
    val interactionsOn: Boolean = true,
    val volume: Float = 1.0f,
    val useRemoteAi: Boolean = false,
    val aiBackendUrl: String = ""
)
