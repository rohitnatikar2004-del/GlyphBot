package com.glyphbot

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Keeps listening in a loop. Each time you finish a sentence, [onHeard] gets
 * the best guesses of what you said. Pauses while the robot is talking so it
 * doesn't hear itself. Shows clear error messages on screen when something is wrong.
 */
class RobotEars(
    private val context: Context,
    private val onHeard: (List<String>) -> Unit,
    private val onStatus: (String) -> Unit,
) : RecognitionListener {

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    var enabled = false
        private set
    private var paused = false
    private var errorsInARow = 0

    /** False if the phone has no speech-recognition service (Google app missing/disabled). */
    val available: Boolean get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start() {
        if (!available) {
            onStatus("NO SPEECH SERVICE. ENABLE THE GOOGLE APP, OR USE TAP TO TALK")
            return
        }
        enabled = true; paused = false; errorsInARow = 0
        freshRecognizer()
        listenSoon(0)
    }

    fun stop() {
        enabled = false
        main.removeCallbacks(go)
        recognizer?.cancel()
        onStatus("SLEEPING")
    }

    fun pause() {
        paused = true
        main.removeCallbacks(go)
        recognizer?.cancel()
    }

    fun resume() { paused = false; listenSoon(400) }

    val isPaused get() = paused

    fun destroy() { main.removeCallbacks(go); recognizer?.destroy(); recognizer = null }

    /** Some phones break the recognizer after an error; a fresh one fixes it. */
    private fun freshRecognizer() {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(context).also { it.setRecognitionListener(this) }
    }

    private fun listenSoon(delayMs: Long) {
        main.removeCallbacks(go)
        if (enabled && !paused) main.postDelayed(go, delayMs)
    }

    private val go = Runnable {
        if (!enabled || paused) return@Runnable
        try {
            recognizer?.startListening(intent())
            onStatus("LISTENING... SAY \"HELLO\"")
        } catch (t: Throwable) {
            onStatus("MIC ERROR: ${t.message}")
            freshRecognizer()
            listenSoon(1000)
        }
    }

    fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
    }

    override fun onResults(results: Bundle) {
        errorsInARow = 0
        val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (heard.isNotEmpty()) onHeard(heard)
        listenSoon(200)   // does nothing if onHeard paused us to speak
    }

    override fun onError(error: Int) {
        if (!enabled) return
        errorsInARow++
        val name = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> null  // just silence, keep going
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "NO MIC PERMISSION. ALLOW IT IN SETTINGS > APPS > GLYPH BOT"
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "NO INTERNET FOR SPEECH. CHECK WIFI/DATA"
            SpeechRecognizer.ERROR_AUDIO -> "MICROPHONE BUSY. CLOSE OTHER APPS USING THE MIC"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "ENGLISH SPEECH PACK MISSING. ADD IT IN GOOGLE APP SETTINGS"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "RECOGNIZER BUSY, RETRYING"
            SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
            SpeechRecognizer.ERROR_SERVER -> "SPEECH SERVICE ERROR $error, RESTARTING"
            else -> "SPEECH ERROR $error"
        }
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { stop(); onStatus(name!!); return }
        if (name != null) onStatus(name)
        // After errors, rebuild the recognizer; back off if it keeps failing.
        if (name != null || errorsInARow > 5) freshRecognizer()
        listenSoon(if (errorsInARow > 5) 2000 else if (name != null) 800 else 250)
    }

    override fun onBeginningOfSpeech() = onStatus("HEARING YOU...")
    override fun onReadyForSpeech(params: Bundle?) { onStatus("LISTENING... SAY \"HELLO\"") }
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() = onStatus("THINKING...")
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
