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
 * doesn't hear itself.
 */
class RobotEars(
    context: Context,
    private val onHeard: (List<String>) -> Unit,
    private val onStatus: (String) -> Unit,
) : RecognitionListener {

    private val main = Handler(Looper.getMainLooper())
    private val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
    var enabled = false
        private set
    private var paused = false

    init { recognizer.setRecognitionListener(this) }

    fun start() { enabled = true; paused = false; listenSoon(0) }

    fun stop() {
        enabled = false
        main.removeCallbacks(go)
        recognizer.cancel()
        onStatus("SLEEPING")
    }

    fun pause() {
        paused = true
        main.removeCallbacks(go)
        recognizer.cancel()
    }

    fun resume() { paused = false; listenSoon(400) }

    fun destroy() { main.removeCallbacks(go); recognizer.destroy() }

    private fun listenSoon(delayMs: Long) {
        main.removeCallbacks(go)
        if (enabled && !paused) main.postDelayed(go, delayMs)
    }

    private val go = Runnable {
        if (!enabled || paused) return@Runnable
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        try {
            recognizer.startListening(intent)
            onStatus("LISTENING")
        } catch (t: Throwable) {
            listenSoon(1000)
        }
    }

    override fun onResults(results: Bundle) {
        val heard = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        if (heard.isNotEmpty()) onHeard(heard)
        listenSoon(200)   // does nothing if onHeard paused us to speak
    }

    override fun onError(error: Int) {
        if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) { stop(); onStatus("NO MIC PERMISSION"); return }
        listenSoon(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 800 else 250)
    }

    override fun onBeginningOfSpeech() = onStatus("HEARING YOU...")
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() = onStatus("THINKING...")
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
}
