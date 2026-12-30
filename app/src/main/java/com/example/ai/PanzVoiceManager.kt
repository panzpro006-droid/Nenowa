package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class PanzVoiceState(
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
    val speakingMessageId: String? = null,
    val ttsReady: Boolean = false,
    val error: String? = null,
    val availableVoices: List<String> = emptyList()
)

class PanzVoiceManager(private val appContext: Context) {
    private val _voiceState = MutableStateFlow(PanzVoiceState())
    val voiceState: StateFlow<PanzVoiceState> = _voiceState.asStateFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var onTranscriptCallback: ((String) -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                val ready = status == TextToSpeech.SUCCESS
                val voices = if (ready) {
                    runCatching {
                        tts?.voices.orEmpty()
                            .filter { it.locale.language == Locale.getDefault().language || it.locale.language == "en" }
                            .take(12)
                            .map { it.name }
                    }.getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                _voiceState.value = _voiceState.value.copy(ttsReady = ready, availableVoices = voices)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = true)
                    }

                    override fun onDone(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = false, speakingMessageId = null)
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _voiceState.value = _voiceState.value.copy(isSpeaking = false, speakingMessageId = null)
                    }
                })
            }
        } catch (e: Exception) {
            _voiceState.value = _voiceState.value.copy(error = e.localizedMessage)
        }
    }

    fun startListening(languageHint: String = "auto", onTranscript: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _voiceState.value = _voiceState.value.copy(error = "Speech recognition is not available on this device.")
            return
        }
        stopListening()
        onTranscriptCallback = onTranscript
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceState.value = _voiceState.value.copy(isListening = true, error = null)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _voiceState.value = _voiceState.value.copy(isListening = false)
            }
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out."
                    SpeechRecognizer.ERROR_NETWORK -> "Network error during voice input."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    else -> "Voice input stopped."
                }
                _voiceState.value = _voiceState.value.copy(isListening = false, error = msg)
            }
            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty().trim()
                _voiceState.value = _voiceState.value.copy(isListening = false)
                if (text.isNotBlank()) onTranscriptCallback?.invoke(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty().trim()
                if (text.isNotBlank()) onTranscriptCallback?.invoke(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val localeTag = when (languageHint) {
            "Swahili" -> "sw-KE"
            "French" -> "fr-FR"
            "Arabic" -> "ar"
            "English" -> "en-US"
            else -> Locale.getDefault().toLanguageTag()
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _voiceState.value = _voiceState.value.copy(isListening = false)
    }

    fun speak(messageId: String, text: String, speed: Float = 1.0f, voiceName: String = "") {
        val engine = tts
        if (engine == null || !_voiceState.value.ttsReady) {
            _voiceState.value = _voiceState.value.copy(error = "Text-to-speech is still initializing.")
            return
        }
        if (_voiceState.value.isSpeaking && _voiceState.value.speakingMessageId == messageId) {
            stopSpeaking()
            return
        }
        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), "Code block omitted.")
            .replace(Regex("[*_#`>|]"), "")
            .trim()
        if (cleanText.isBlank()) return

        runCatching {
            engine.setSpeechRate(speed.coerceIn(0.6f, 2.0f))
            if (voiceName.isNotBlank()) {
                engine.voices.firstOrNull { it.name == voiceName }?.let { engine.voice = it }
            }
            _voiceState.value = _voiceState.value.copy(
                isSpeaking = true,
                speakingMessageId = messageId,
                error = null
            )
            engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }.onFailure {
            _voiceState.value = _voiceState.value.copy(isSpeaking = false, speakingMessageId = null, error = it.localizedMessage)
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _voiceState.value = _voiceState.value.copy(isSpeaking = false, speakingMessageId = null)
    }

    fun clearError() {
        _voiceState.value = _voiceState.value.copy(error = null)
    }

    fun release() {
        stopListening()
        stopSpeaking()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
