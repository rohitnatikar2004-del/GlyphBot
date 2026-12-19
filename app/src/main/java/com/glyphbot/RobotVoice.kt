package com.glyphbot

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Text-to-speech with robot settings (low pitch, steady speed).
 * All callbacks arrive on the main thread.
 */
class RobotVoice(
    context: Context,
    private val onLineStart: (id: String) -> Unit,
    private val onWord: () -> Unit,
    private val onAllDone: () -> Unit,
) : TextToSpeech.OnInitListener {

    // Tweak these to change how robotic it sounds.
    var pitch = 0.5f      // 1.0 = normal. Lower = deeper robot.
    var speed = 0.85f     // 1.0 = normal.

    private val main = Handler(Looper.getMainLooper())
    private val tts = TextToSpeech(context, this)
    private val pending = mutableListOf<Pair<String, String>>()
    private val outstanding = AtomicInteger(0)
    private var counter = 0
    private var ready = false

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts.language = Locale.US
        tts.setPitch(pitch)
        tts.setSpeechRate(speed)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { main.post { onLineStart(id) } }
            override fun onRangeStart(id: String, start: Int, end: Int, frame: Int) { main.post { onWord() } }
            override fun onDone(id: String) = finished()
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) = finished()
            override fun onStop(id: String, interrupted: Boolean) = finished()
        })
        ready = true
        pending.forEach { (text, id) -> speak(text, id, TextToSpeech.QUEUE_ADD) }
        pending.clear()
    }

    private fun finished() {
        if (outstanding.decrementAndGet() <= 0) {
            outstanding.set(0)
            main.post { onAllDone() }
        }
    }

    /** Speak one line. [interrupt] = stop whatever is being said first. */
    fun say(text: String, id: String = "line${counter++}", interrupt: Boolean = false) {
        if (!ready) { pending += text to id; return }
        speak(text, id, if (interrupt) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD)
    }

    private fun speak(text: String, id: String, mode: Int) {
        outstanding.incrementAndGet()
        tts.speak(text, mode, null, id)
    }

    fun shutUp() { tts.stop() }

    fun shutdown() { tts.stop(); tts.shutdown() }
}
