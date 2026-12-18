package com.mgta.bobotalk.presentation

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mgta.bobotalk.data.ai.AiConversationRepository
import com.mgta.bobotalk.data.ai.LocalConversationProvider
import com.mgta.bobotalk.data.ai.RemoteConversationProvider
import com.mgta.bobotalk.data.audio.AudioPlayer
import com.mgta.bobotalk.data.audio.AudioRecorder
import com.mgta.bobotalk.data.preferences.SettingsStore
import com.mgta.bobotalk.data.speech.SpeechRecognitionManager
import com.mgta.bobotalk.data.speech.TextToSpeechManager
import com.mgta.bobotalk.domain.engine.LipSyncEngine
import com.mgta.bobotalk.domain.model.AppSettings
import com.mgta.bobotalk.domain.model.CharacterState
import com.mgta.bobotalk.domain.model.ChatMessage
import com.mgta.bobotalk.domain.model.LanguageOption
import com.mgta.bobotalk.domain.model.TalkMode
import com.mgta.bobotalk.presentation.components.TapZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.math.sin

data class HomeUiState(
    val characterState: CharacterState = CharacterState.IDLE,
    val mode: TalkMode = TalkMode.MIMIC,
    val settings: AppSettings = AppSettings(),
    val statusText: String = "Tap the microphone and talk to me!",
    val userText: String = "",
    val boboText: String = "Hello! I'm BOBO!",
    val isRecording: Boolean = false,
    val isPlaying: Boolean = false,
    val isListening: Boolean = false,
    val isThinking: Boolean = false,
    val isSpeaking: Boolean = false,
    val mouthOpen: Float = 0f,
    val waveform: List<Float> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val hasRecording: Boolean = false,
    val errorMessage: String? = null,
    val recognitionAvailable: Boolean = false,
    val onDeviceRecognition: Boolean = false,
    val burmeseTtsAvailable: Boolean = false,
    val aiIsRemote: Boolean = false
) {
    val isBusy: Boolean get() = isRecording || isPlaying || isListening || isThinking || isSpeaking
}

/**
 * MVVM view model: owns the audio session state machine so recording,
 * recognition, TTS and playback never run at the same time, and releases
 * every audio resource when done or when the screen goes away.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext: Context = application.applicationContext
    private val recordingsDir = File(appContext.filesDir, "recordings")
    private val settingsStore = SettingsStore(appContext)
    private val recorder = AudioRecorder(recordingsDir)
    private val player = AudioPlayer()
    private val lipSync = LipSyncEngine()
    private val recognition = SpeechRecognitionManager(appContext)
    private val tts = TextToSpeechManager(appContext)
    private val localAi = LocalConversationProvider()

    private val _uiState = MutableStateFlow(
        HomeUiState(
            recognitionAvailable = recognition.isAvailable,
            onDeviceRecognition = recognition.isOnDeviceAvailable
        )
    )
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var lastRecording: File? = null
    private var sessionJob: Job? = null
    private var reactionJob: Job? = null
    private var idleJob: Job? = null
    private var nextMessageId = 1L

    init {
        viewModelScope.launch {
            settingsStore.settings.collect { settings ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        aiIsRemote = settings.useRemoteAi && settings.aiBackendUrl.isNotBlank()
                    )
                }
            }
        }
        viewModelScope.launch {
            lipSync.mouthOpen.collect { mouth ->
                _uiState.update { it.copy(mouthOpen = mouth) }
            }
        }
        // TTS readiness is asynchronous; poll briefly for the Burmese check.
        viewModelScope.launch {
            repeat(20) {
                if (tts.isReady) {
                    _uiState.update {
                        it.copy(
                            burmeseTtsAvailable = tts.isLanguageAvailable(
                                LanguageOption.MYANMAR.locale
                            )
                        )
                    }
                    return@launch
                }
                delay(250)
            }
        }
        scheduleSleep()
    }

    // ------------------------------------------------------------- settings

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update {
            it.copy(
                settings = updated,
                aiIsRemote = updated.useRemoteAi && updated.aiBackendUrl.isNotBlank()
            )
        }
        viewModelScope.launch { settingsStore.save(updated) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            settingsStore.reset()
            _uiState.update { it.copy(statusText = "Settings reset.") }
        }
    }

    fun deleteRecordings() {
        stopAll()
        recordingsDir.listFiles()?.forEach { it.delete() }
        lastRecording = null
        _uiState.update {
            it.copy(hasRecording = false, statusText = "All recordings deleted.")
        }
    }

    fun clearConversation() {
        localAi.clearConversation()
        _uiState.update {
            it.copy(messages = emptyList(), userText = "", boboText = "Hello! I'm BOBO!")
        }
    }

    fun recordingCount(): Int = recordingsDir.listFiles()?.count { it.extension == "wav" } ?: 0

    // ----------------------------------------------------------------- mode

    fun setMode(mode: TalkMode) {
        if (_uiState.value.isBusy) stopAll()
        _uiState.update {
            it.copy(
                mode = mode,
                characterState = CharacterState.IDLE,
                statusText = when (mode) {
                    TalkMode.MIMIC -> "Tap the microphone, say something, and I'll repeat it!"
                    TalkMode.AI -> aiStatusText()
                    TalkMode.TEXT -> "Type something and I'll say it out loud!"
                }
            )
        }
        scheduleSleep()
    }

    private fun aiStatusText(): String =
        if (_uiState.value.aiIsRemote) {
            "Talk to BOBO (connected to your AI backend)."
        } else {
            "Talk to BOBO (local demo brain — no AI service connected)."
        }

    // ------------------------------------------------------------ mic flows

    /** Microphone button: behaviour depends on the selected mode. */
    fun onMicrophoneTap() {
        val state = _uiState.value
        when {
            state.isRecording -> stopRecordingAndPlay()
            state.isListening -> recognition.stop()
            state.isBusy -> stopAll()
            state.mode == TalkMode.MIMIC -> startMimicRecording()
            state.mode == TalkMode.AI -> startAiListening()
            state.mode == TalkMode.TEXT -> startAiListening()
        }
    }

    private fun startMimicRecording() {
        wake()
        _uiState.update {
            it.copy(
                isRecording = true,
                characterState = CharacterState.LISTENING,
                statusText = "Listening... tap stop when you finish (max 30 seconds).",
                waveform = emptyList(),
                errorMessage = null
            )
        }
        sessionJob = viewModelScope.launch {
            val result = recorder.record { rms ->
                _uiState.update { state ->
                    state.copy(waveform = (state.waveform + rms).takeLast(48))
                }
            }
            _uiState.update { it.copy(isRecording = false) }
            result.fold(
                onSuccess = { recording ->
                    lastRecording = recording.file
                    _uiState.update { it.copy(hasRecording = true) }
                    playRecording()
                },
                onFailure = { error -> showError(error.message ?: "Recording failed.") }
            )
        }
    }

    private fun stopRecordingAndPlay() {
        recorder.requestStop()
        _uiState.update { it.copy(statusText = "Got it! Listen to this...") }
    }

    fun replay() {
        if (_uiState.value.isBusy) return
        playRecording()
    }

    private fun playRecording() {
        val file = lastRecording
        if (file == null || !file.exists()) {
            showError("Record your voice first, then I can repeat it.")
            return
        }
        wake()
        val settings = _uiState.value.settings
        _uiState.update {
            it.copy(
                isPlaying = true,
                characterState = CharacterState.TALKING,
                statusText = "Repeating your voice (pitch ${"%.1f".format(settings.pitch)}x)..."
            )
        }
        sessionJob = viewModelScope.launch {
            lipSync.start()
            val result = player.play(
                file = file,
                pitch = settings.pitch,
                speed = settings.playbackSpeed,
                volume = settings.volume,
                onAmplitude = { rms -> lipSync.updateAmplitude(rms) }
            )
            lipSync.stop()
            _uiState.update {
                it.copy(
                    isPlaying = false,
                    characterState = CharacterState.HAPPY,
                    statusText = "Hee hee! Tap replay to hear it again."
                )
            }
            result.onFailure { error -> showError(error.message ?: "Playback failed.") }
            delay(1400)
            backToIdle()
        }
    }

    private fun startAiListening() {
        wake()
        val language = _uiState.value.settings.language
        _uiState.update {
            it.copy(
                isListening = true,
                characterState = CharacterState.LISTENING,
                statusText = "Listening in ${language.label}...",
                userText = "",
                errorMessage = null
            )
        }
        recognition.start(
            language = language,
            onPartial = { text -> _uiState.update { it.copy(userText = text) } },
            onFinal = { text ->
                _uiState.update { it.copy(isListening = false) }
                if (_uiState.value.mode == TalkMode.TEXT) {
                    speakText(text)
                } else {
                    sendChat(text)
                }
            },
            onError = { message ->
                _uiState.update { it.copy(isListening = false) }
                showError(message)
            }
        )
    }

    // ------------------------------------------------------------- chat/TTS

    fun sendChat(text: String) {
        val message = text.trim()
        if (message.isEmpty()) return
        wake()
        val userMessage = ChatMessage(nextMessageId++, fromUser = true, text = message)
        _uiState.update {
            it.copy(
                messages = it.messages + userMessage,
                userText = message,
                isThinking = true,
                characterState = CharacterState.THINKING,
                statusText = "BOBO is thinking...",
                errorMessage = null
            )
        }
        sessionJob = viewModelScope.launch {
            delay(450) // let the thinking animation read naturally
            val settings = _uiState.value.settings
            val provider: AiConversationRepository =
                if (settings.useRemoteAi && settings.aiBackendUrl.isNotBlank()) {
                    RemoteConversationProvider(settings.aiBackendUrl)
                } else {
                    localAi
                }
            val history = _uiState.value.messages.dropLast(1)
            provider.sendMessage(history, message).fold(
                onSuccess = { reply ->
                    val boboMessage = ChatMessage(nextMessageId++, fromUser = false, text = reply)
                    _uiState.update {
                        it.copy(
                            messages = it.messages + boboMessage,
                            boboText = reply,
                            isThinking = false
                        )
                    }
                    speakTextInternal(reply)
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isThinking = false) }
                    showError(error.message ?: "Conversation failed.")
                }
            )
        }
    }

    /** Type & Speak mode: BOBO says the typed text. */
    fun speakText(text: String) {
        val message = text.trim()
        if (message.isEmpty()) return
        wake()
        _uiState.update { it.copy(userText = message, boboText = message, errorMessage = null) }
        sessionJob = viewModelScope.launch { speakTextInternal(message) }
    }

    /**
     * Speaks via TTS synthesised to a WAV file, then played through
     * AudioPlayer so lip-sync follows the real PCM amplitude. Falls back to
     * direct TTS (with a gentle envelope) or text-only with an honest
     * explanation when the voice is unavailable (e.g. no Burmese TTS).
     */
    private suspend fun speakTextInternal(text: String) {
        val settings = _uiState.value.settings
        val locale = settings.language.locale
        _uiState.update {
            it.copy(
                isSpeaking = true,
                characterState = CharacterState.TALKING,
                statusText = "BOBO is speaking..."
            )
        }
        recordingsDir.mkdirs()
        val wavFile = File(recordingsDir, "tts_${System.currentTimeMillis()}.wav")
        val synthResult = suspendCancellableCoroutine { cont ->
            tts.synthesizeToFile(
                text = text,
                locale = locale,
                rate = settings.speechRate,
                pitch = 1.0f, // pitch applied at playback so lip-sync stays true
                file = wavFile
            ) { success, error ->
                if (cont.isActive) cont.resume(success to error)
            }
        }
        if (synthResult.first && wavFile.exists() && wavFile.length() > 44) {
            lipSync.start()
            player.play(
                file = wavFile,
                pitch = settings.pitch.coerceIn(0.8f, 1.9f),
                speed = 1.0f,
                volume = settings.volume,
                onAmplitude = { rms -> lipSync.updateAmplitude(rms) }
            )
            lipSync.stop()
            wavFile.delete()
            finishSpeaking()
            return
        }
        wavFile.delete()
        // Fallback: direct TTS with a soft speech envelope for the mouth.
        val speakResult = suspendCancellableCoroutine { cont ->
            tts.speak(text, locale, settings.speechRate, settings.pitch) { success, error ->
                if (cont.isActive) cont.resume(success to error)
            }
        }
        if (speakResult.first) {
            finishSpeaking()
        } else {
            _uiState.update { it.copy(isSpeaking = false) }
            showError(speakResult.second ?: synthResult.second ?: "Speech is unavailable.")
        }
    }

    private fun finishSpeaking() {
        _uiState.update {
            it.copy(
                isSpeaking = false,
                characterState = CharacterState.HAPPY,
                statusText = when (it.mode) {
                    TalkMode.AI -> aiStatusText()
                    TalkMode.TEXT -> "Type something else for me to say!"
                    TalkMode.MIMIC -> "Tap the microphone and talk to me!"
                }
            )
        }
        reactionJob = viewModelScope.launch {
            delay(1200)
            backToIdle()
        }
    }

    // -------------------------------------------------------------- stopping

    fun stopAll() {
        sessionJob?.cancel()
        reactionJob?.cancel()
        recorder.requestStop()
        player.requestStop()
        recognition.stop()
        tts.stop()
        lipSync.stop()
        _uiState.update {
            it.copy(
                isRecording = false,
                isPlaying = false,
                isListening = false,
                isThinking = false,
                isSpeaking = false,
                characterState = CharacterState.IDLE,
                statusText = "Stopped. Tap the microphone when you're ready!"
            )
        }
        scheduleSleep()
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
        backToIdle()
    }

    private fun showError(message: String) {
        _uiState.update {
            it.copy(
                characterState = CharacterState.ERROR,
                errorMessage = message,
                statusText = message
            )
        }
        reactionJob = viewModelScope.launch {
            delay(2600)
            _uiState.update { it.copy(errorMessage = null) }
            backToIdle()
        }
    }

    private fun backToIdle() {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(characterState = CharacterState.IDLE) }
        scheduleSleep()
    }

    private fun wake() {
        idleJob?.cancel()
        if (_uiState.value.characterState == CharacterState.SLEEPING) {
            _uiState.update {
                it.copy(characterState = CharacterState.SURPRISED, boboText = "Oh! Hello!")
            }
        }
    }

    private fun scheduleSleep() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(90_000)
            if (!_uiState.value.isBusy) {
                _uiState.update {
                    it.copy(
                        characterState = CharacterState.SLEEPING,
                        statusText = "BOBO is sleepy... tap BOBO to wake up."
                    )
                }
            }
        }
    }

    // ----------------------------------------------------------- touch play

    fun onTapZone(zone: TapZone) {
        if (!_uiState.value.settings.interactionsOn || _uiState.value.isBusy) return
        wake()
        val (state, text, tone) = when (zone) {
            TapZone.HEAD -> Triple(CharacterState.HAPPY, "Hee hee, that tickles!", ToneGenerator.TONE_PROP_BEEP)
            TapZone.EYES -> Triple(CharacterState.SURPRISED, "Blink blink! I see you!", ToneGenerator.TONE_PROP_BEEP2)
            TapZone.BELLY -> Triple(CharacterState.HAPPY, "Ha ha ha! My belly!", ToneGenerator.TONE_PROP_ACK)
            TapZone.BODY -> Triple(CharacterState.HAPPY, "I love hugs!", ToneGenerator.TONE_PROP_BEEP)
        }
        react(state, text, tone)
    }

    fun onLongPress() {
        if (!_uiState.value.settings.interactionsOn || _uiState.value.isBusy) return
        wake()
        react(CharacterState.SURPRISED, "Whoa! You surprised me!", ToneGenerator.TONE_PROP_NACK)
    }

    fun onSwipe(direction: Int) {
        if (!_uiState.value.settings.interactionsOn || _uiState.value.isBusy) return
        wake()
        react(
            CharacterState.HAPPY,
            if (direction > 0) "Wheee! That way!" else "Wheee! This way!",
            ToneGenerator.TONE_PROP_BEEP
        )
    }

    private fun react(state: CharacterState, text: String, tone: Int) {
        _uiState.update { it.copy(characterState = state, boboText = text) }
        if (_uiState.value.settings.soundOn) playTone(tone)
        if (_uiState.value.settings.vibrationOn) vibrate(45)
        reactionJob?.cancel()
        reactionJob = viewModelScope.launch {
            // Cute mouth wiggle while reacting.
            lipSync.start()
            repeat(10) { i ->
                lipSync.updateAmplitude(0.25f + 0.2f * sin(i * 1.4f).toFloat())
                delay(70)
            }
            lipSync.stop()
            backToIdle()
        }
        scheduleSleep()
    }

    private fun playTone(tone: Int) {
        try {
            val generator = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            generator.startTone(tone, 160)
            viewModelScope.launch {
                delay(220)
                generator.release()
            }
        } catch (_: Exception) {
        }
    }

    private fun vibrate(millis: Long) {
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(
                VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        recorder.requestStop()
        player.requestStop()
        recognition.destroy()
        tts.shutdown()
        lipSync.stop()
        super.onCleared()
    }
}
