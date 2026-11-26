package com.jarvis.assistant.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceController(
    context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit
) : RecognitionListener, TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var destroyed = false

    init {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Rozpoznávání hlasu není na tomto zařízení dostupné.")
        } else {
            speechRecognizer = createRecognizer()
            speechRecognizer?.setRecognitionListener(this)
        }

        textToSpeech = TextToSpeech(appContext, this)
    }

    private fun createRecognizer(): SpeechRecognizer {
        return if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
        ) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        } else {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }
    }

    fun startListening() {
        if (destroyed) return

        val recognizer = speechRecognizer ?: run {
            onError("Hlasové rozpoznávání není dostupné.")
            return
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)

            if (Build.VERSION.SDK_INT >= 34) {
                putExtra(
                    RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION,
                    true
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                    arrayListOf("cs-CZ", "en-US", "en-GB")
                )
            }
        }

        try {
            onListeningChanged(true)
            recognizer.startListening(intent)
        } catch (exception: Exception) {
            onListeningChanged(false)
            onError(
                exception.message ?: "Nepodařilo se spustit mikrofon."
            )
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {
            onListeningChanged(false)
        }
    }

    fun cancelListening() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
            // The recognizer may already be inactive.
        }
        onListeningChanged(false)
    }

    fun speak(text: String) {
        if (destroyed || !ttsReady || text.isBlank()) return

        val locale = detectLanguage(text)
        val result = textToSpeech?.setLanguage(locale)

        if (
            result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            textToSpeech?.language = Locale.getDefault()
        }

        textToSpeech?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "jarvis_response"
        )
    }

    fun stopSpeaking() {
        textToSpeech?.stop()
    }

    private fun detectLanguage(text: String): Locale {
        val czechCharacters = Regex("[áčďéěíňóřšťúůýžÁČĎÉĚÍŇÓŘŠŤÚŮÝŽ]")
        return if (czechCharacters.containsMatchIn(text)) {
            Locale.forLanguageTag("cs-CZ")
        } else {
            Locale.US
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS && !destroyed) {
            ttsReady = true
            textToSpeech?.language = Locale.getDefault()
        } else {
            onError("Hlasový výstup se nepodařilo inicializovat.")
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        onListeningChanged(true)
    }

    override fun onBeginningOfSpeech() {
        onListeningChanged(true)
    }

    override fun onRmsChanged(rmsdB: Float) = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() {
        onListeningChanged(false)
    }

    override fun onError(error: Int) {
        onListeningChanged(false)

        val message = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Chyba mikrofonu."
            SpeechRecognizer.ERROR_CLIENT -> "Hlasové rozpoznávání bylo přerušeno."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "JARVIS nemá povolený přístup k mikrofonu."
            SpeechRecognizer.ERROR_NETWORK -> "Chyba síťového připojení."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Vypršel časový limit připojení."
            SpeechRecognizer.ERROR_NO_MATCH -> "Nerozuměl jsem. Zkus to prosím znovu."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Mikrofon je právě používán."
            SpeechRecognizer.ERROR_SERVER -> "Chyba hlasového serveru."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Neslyšel jsem žádnou řeč."
            else -> "Nastala chyba hlasového rozpoznávání ($error)."
        }

        onError(message)
    }

    override fun onResults(results: Bundle?) {
        onListeningChanged(false)

        val recognizedText = results
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.trim()

        if (!recognizedText.isNullOrBlank()) {
            onResult(recognizedText)
        } else {
            onError("Nepodařilo se rozpoznat řeč.")
        }
    }

    override fun onPartialResults(partialResults: Bundle?) = Unit

    override fun onEvent(eventType: Int, params: Bundle?) = Unit

    fun destroy() {
        if (destroyed) return
        destroyed = true

        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
            // Ignore cleanup errors.
        }

        speechRecognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        ttsReady = false
    }
}
