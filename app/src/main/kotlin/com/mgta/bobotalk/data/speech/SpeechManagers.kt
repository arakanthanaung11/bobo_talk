package com.mgta.bobotalk.data.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.mgta.bobotalk.domain.model.LanguageOption
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Speech-to-text via Android [SpeechRecognizer].
 *
 * Important honesty notes:
 * - Recognition may be performed by a remote service depending on the device;
 *   it is NOT guaranteed offline. We prefer the on-device recognizer when the
 *   device offers one and request offline preference, and the UI tells the
 *   user about this.
 * - Burmese works only if the installed recognition service supports it.
 */
class SpeechRecognitionManager(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    val isOnDeviceAvailable: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(
        language: LanguageOption,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            if (!isAvailable) {
                onError("Speech recognition is not available on this device. Please type instead.")
                return@post
            }
            destroyInternal()
            recognizer = if (isOnDeviceAvailable) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createSpeechRecognizer(context)
            }
            recognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}

                override fun onError(error: Int) {
                    onError(errorMessage(error, language))
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isBlank()) {
                        onError("I didn't catch that. Please try again or type your message.")
                    } else {
                        onFinal(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (text.isNotBlank()) onPartial(text)
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.tag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.tag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            try {
                recognizer?.startListening(intent)
            } catch (e: Exception) {
                onError("Could not start speech recognition: ${e.message}")
            }
        }
    }

    fun stop() {
        mainHandler.post {
            try {
                recognizer?.stopListening()
            } catch (_: Exception) {
            }
        }
    }

    fun destroy() {
        mainHandler.post { destroyInternal() }
    }

    private fun destroyInternal() {
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }

    private fun errorMessage(error: Int, language: LanguageOption): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please try again."
        SpeechRecognizer.ERROR_CLIENT -> "Speech recognition stopped."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Microphone permission is needed for speech recognition."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Network error during speech recognition. Check your connection or type instead."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "I didn't understand that. Please speak clearly or type your message."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Please wait a moment."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognition service error. Please try again later."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "I didn't hear anything. Tap the microphone and speak."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "${language.label} speech recognition is not supported by this device's " +
                "recognition service. Please choose another language or type your message."
        else -> "Speech recognition failed (code $error). Please type your message instead."
    }
}

/**
 * Text-to-speech via Android [TextToSpeech].
 *
 * For real lip-sync we [synthesizeToFile] and then play the WAV through
 * AudioPlayer, analysing the actual PCM amplitude. Direct [speak] is kept as
 * a fallback. Burmese speech works only if an installed TTS engine has a
 * Burmese voice; [isLanguageAvailable] checks this honestly.
 */
class TextToSpeechManager(context: Context) {
    private var tts: TextToSpeech? = null

    @Volatile
    var isReady: Boolean = false
        private set

    private val pending = ConcurrentHashMap<String, (Boolean, String?) -> Unit>()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            isReady = status == TextToSpeech.SUCCESS
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                utteranceId?.let { pending.remove(it)?.invoke(true, null) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                utteranceId?.let { pending.remove(it)?.invoke(false, "Text-to-speech failed.") }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                utteranceId?.let {
                    pending.remove(it)?.invoke(false, "Text-to-speech failed (code $errorCode).")
                }
            }
        })
    }

    fun isLanguageAvailable(locale: Locale): Boolean {
        val engine = tts ?: return false
        if (!isReady) return false
        return try {
            engine.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE
        } catch (_: Exception) {
            false
        }
    }

    fun availableVoiceNames(locale: Locale): List<String> {
        val engine = tts ?: return emptyList()
        if (!isReady) return emptyList()
        return try {
            engine.voices
                ?.filter { it.locale.language == locale.language }
                ?.map { it.name }
                ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun configure(locale: Locale, rate: Float, pitch: Float): Boolean {
        val engine = tts ?: return false
        if (!isReady) return false
        if (!isLanguageAvailable(locale)) return false
        engine.language = locale
        engine.setSpeechRate(rate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        return true
    }

    /** Synthesises [text] to a WAV [file] so playback can drive lip-sync. */
    fun synthesizeToFile(
        text: String,
        locale: Locale,
        rate: Float,
        pitch: Float,
        file: File,
        onDone: (Boolean, String?) -> Unit
    ) {
        val engine = tts
        if (engine == null || !configure(locale, rate, pitch)) {
            onDone(false, unavailableMessage(locale))
            return
        }
        val id = "synth_${System.nanoTime()}"
        pending[id] = onDone
        val result = engine.synthesizeToFile(text, Bundle(), file, id)
        if (result != TextToSpeech.SUCCESS) {
            pending.remove(id)
            onDone(false, "Could not synthesise speech on this device.")
        }
    }

    /** Direct speech fallback (no PCM available for lip-sync). */
    fun speak(
        text: String,
        locale: Locale,
        rate: Float,
        pitch: Float,
        onDone: (Boolean, String?) -> Unit
    ) {
        val engine = tts
        if (engine == null || !configure(locale, rate, pitch)) {
            onDone(false, unavailableMessage(locale))
            return
        }
        val id = "speak_${System.nanoTime()}"
        pending[id] = onDone
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), id)
        if (result != TextToSpeech.SUCCESS) {
            pending.remove(id)
            onDone(false, "Could not speak on this device.")
        }
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        isReady = false
    }

    private fun unavailableMessage(locale: Locale): String =
        if (locale.language == "my") {
            "Burmese text-to-speech is not installed on this device, so BOBO " +
                "will show the text without voice. You can install a Burmese " +
                "voice in Android Settings > Text-to-speech, or choose English."
        } else {
            "Text-to-speech for ${locale.displayLanguage} is not available on this device."
        }
}
