package com.mgta.bobotalk.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mgta.bobotalk.domain.model.AppSettings
import com.mgta.bobotalk.domain.model.LanguageOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "bobo_settings")

/** Persists [AppSettings] with DataStore Preferences. */
class SettingsStore(private val context: Context) {

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            pitch = prefs[Keys.PITCH] ?: 1.4f,
            playbackSpeed = prefs[Keys.SPEED] ?: 1.0f,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            language = LanguageOption.fromName(prefs[Keys.LANGUAGE]),
            soundOn = prefs[Keys.SOUND] ?: true,
            vibrationOn = prefs[Keys.VIBRATION] ?: true,
            backgroundAnimation = prefs[Keys.BG_ANIM] ?: true,
            darkMode = prefs[Keys.DARK] ?: false,
            characterSize = prefs[Keys.CHAR_SIZE] ?: 1.0f,
            animationIntensity = prefs[Keys.ANIM_INTENSITY] ?: 1.0f,
            interactionsOn = prefs[Keys.INTERACTIONS] ?: true,
            volume = prefs[Keys.VOLUME] ?: 1.0f,
            useRemoteAi = prefs[Keys.USE_REMOTE_AI] ?: false,
            aiBackendUrl = prefs[Keys.AI_URL] ?: ""
        )
    }

    suspend fun save(settings: AppSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PITCH] = settings.pitch
            prefs[Keys.SPEED] = settings.playbackSpeed
            prefs[Keys.SPEECH_RATE] = settings.speechRate
            prefs[Keys.LANGUAGE] = settings.language.name
            prefs[Keys.SOUND] = settings.soundOn
            prefs[Keys.VIBRATION] = settings.vibrationOn
            prefs[Keys.BG_ANIM] = settings.backgroundAnimation
            prefs[Keys.DARK] = settings.darkMode
            prefs[Keys.CHAR_SIZE] = settings.characterSize
            prefs[Keys.ANIM_INTENSITY] = settings.animationIntensity
            prefs[Keys.INTERACTIONS] = settings.interactionsOn
            prefs[Keys.VOLUME] = settings.volume
            prefs[Keys.USE_REMOTE_AI] = settings.useRemoteAi
            prefs[Keys.AI_URL] = settings.aiBackendUrl
        }
    }

    suspend fun reset() {
        context.dataStore.edit { it.clear() }
    }

    private object Keys {
        val PITCH = floatPreferencesKey("pitch")
        val SPEED = floatPreferencesKey("playback_speed")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val LANGUAGE = stringPreferencesKey("language")
        val SOUND = booleanPreferencesKey("sound_on")
        val VIBRATION = booleanPreferencesKey("vibration_on")
        val BG_ANIM = booleanPreferencesKey("background_animation")
        val DARK = booleanPreferencesKey("dark_mode")
        val CHAR_SIZE = floatPreferencesKey("character_size")
        val ANIM_INTENSITY = floatPreferencesKey("animation_intensity")
        val INTERACTIONS = booleanPreferencesKey("interactions_on")
        val VOLUME = floatPreferencesKey("volume")
        val USE_REMOTE_AI = booleanPreferencesKey("use_remote_ai")
        val AI_URL = stringPreferencesKey("ai_backend_url")
    }
}
