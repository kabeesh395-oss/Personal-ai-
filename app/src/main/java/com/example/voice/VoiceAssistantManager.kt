package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

enum class VoiceLanguage(
    val localeTag: String,
    val displayName: String,
    val nativeLabel: String,
) {
    ENGLISH("en-US", "English", "English"),
    TAMIL("ta-IN", "Tamil", "தமிழ்");

    fun toLocale(): Locale = Locale.forLanguageTag(localeTag)
}

data class VoiceUiState(
    val selectedLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    val conversationModeEnabled: Boolean = false,
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val partialTranscript: String = "",
    val finalTranscript: String = "",
    val recognizerAvailable: Boolean = true,
    val ttsReady: Boolean = false,
    val tamilVoiceAvailable: Boolean = false,
    val statusMessage: String = "Tap the mic to speak in English or Tamil.",
    val errorMessage: String? = null,
)

/**
 * Built-in Android SpeechRecognizer (STT) + TextToSpeech (TTS) controller.
 * Free, zero paid API keys required. Always checks RECORD_AUDIO permission and
 * device voice-pack availability honestly.
 */
class VoiceAssistantManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null

    private val _state = MutableStateFlow(
        VoiceUiState(
            recognizerAvailable = SpeechRecognizer.isRecognitionAvailable(appContext),
            statusMessage = if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
                "Ready — choose English or Tamil and tap Start Listening."
            } else {
                "Speech recognition service is unavailable on this device. Use text input instead."
            },
        )
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts
                    val tamilRes = engine?.isLanguageAvailable(VoiceLanguage.TAMIL.toLocale())
                        ?: TextToSpeech.LANG_NOT_SUPPORTED
                    val tamilOk = tamilRes >= TextToSpeech.LANG_AVAILABLE
                    engine?.language = _state.value.selectedLanguage.toLocale()
                    engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _state.value = _state.value.copy(isSpeaking = false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _state.value = _state.value.copy(
                                isSpeaking = false,
                                errorMessage = "Text-to-speech playback failed on this device.",
                            )
                        }
                    })
                    _state.value = _state.value.copy(
                        ttsReady = true,
                        tamilVoiceAvailable = tamilOk,
                    )
                } else {
                    _state.value = _state.value.copy(
                        ttsReady = false,
                        statusMessage = "Text-to-speech engine unavailable; responses will display as text.",
                    )
                }
            }
        }.onFailure {
            _state.value = _state.value.copy(
                ttsReady = false,
                errorMessage = "Could not initialize Android Text-to-Speech.",
            )
        }
    }

    fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED

    fun selectLanguage(language: VoiceLanguage) {
        _state.value = _state.value.copy(
            selectedLanguage = language,
            errorMessage = null,
            statusMessage = when {
                language == VoiceLanguage.TAMIL && _state.value.ttsReady && !_state.value.tamilVoiceAvailable ->
                    "Tamil STT requested. Install Tamil voice data in Android TTS settings for spoken Tamil replies."
                else -> "Voice language set to ${language.displayName} (${language.nativeLabel})."
            },
        )
        tts?.language = language.toLocale()
    }

    fun setConversationMode(enabled: Boolean) {
        _state.value = _state.value.copy(
            conversationModeEnabled = enabled,
            statusMessage = if (enabled) {
                "Voice conversation mode ON — agent replies will be read aloud."
            } else {
                "Voice conversation mode OFF — replies stay silent."
            },
        )
    }

    fun startListening() {
        if (!hasMicPermission()) {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = "Microphone permission is required for voice input.",
            )
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _state.value = _state.value.copy(
                recognizerAvailable = false,
                isListening = false,
                errorMessage = "No Android speech recognition service found on this device.",
            )
            return
        }

        stopSpeaking()
        val lang = _state.value.selectedLanguage
        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
            it.setRecognitionListener(listener)
            speechRecognizer = it
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        _state.value = _state.value.copy(
            isListening = true,
            partialTranscript = "",
            errorMessage = null,
            statusMessage = "Listening (${lang.displayName})...",
        )
        runCatching {
            recognizer.startListening(intent)
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = err.localizedMessage ?: "Failed to start microphone listening.",
            )
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _state.value = _state.value.copy(
            isListening = false,
            statusMessage = "Stopped listening.",
        )
    }

    fun speak(text: String) {
        val clean = text
            .replace(Regex("[#*_`>]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
        if (clean.isEmpty()) return
        val engine = tts
        if (engine == null || !_state.value.ttsReady) {
            _state.value = _state.value.copy(
                statusMessage = "TTS unavailable on device — read reply in chat.",
            )
            return
        }
        val lang = _state.value.selectedLanguage
        val res = engine.setLanguage(lang.toLocale())
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            _state.value = _state.value.copy(
                errorMessage = "${lang.displayName} TTS voice pack is not installed on this device.",
            )
            return
        }
        _state.value = _state.value.copy(errorMessage = null, isSpeaking = true)
        engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "kabeesh_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun destroy() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = _state.value.copy(isListening = true, errorMessage = null)
        }

        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.value = _state.value.copy(isListening = false, statusMessage = "Processing speech...")
        }

        override fun onError(error: Int) {
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                SpeechRecognizer.ERROR_CLIENT -> "Speech request cancelled."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition on this device."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try speaking closer to the mic."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer busy. Tap Stop and retry."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                else -> "Speech recognition error ($error)."
            }
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = message,
                statusMessage = "Tap Start Listening to try again.",
            )
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull()?.trim().orEmpty()
            _state.value = _state.value.copy(
                isListening = false,
                partialTranscript = "",
                finalTranscript = best,
                statusMessage = if (best.isNotEmpty()) "Heard: \"$best\"" else "No speech captured.",
            )
            if (best.isNotEmpty()) {
                onFinalTranscript(best)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                _state.value = _state.value.copy(partialTranscript = partial)
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
