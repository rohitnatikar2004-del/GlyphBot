package com.glyphbot

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.graphics.Color
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.random.Random

class MainActivity : Activity(), Robot {

    private enum class LightMode { TALK, ON, SHOW }

    companion object {
        private const val REQ_MIC = 1
        private const val REQ_MIC_TALK = 3
        private const val REQ_TALK = 2
    }

    private lateinit var face: RobotFaceView
    private lateinit var status: TextView
    private lateinit var heardText: TextView
    private lateinit var listenButton: Button

    private lateinit var glyph: GlyphLights
    private lateinit var voice: RobotVoice
    private lateinit var ears: RobotEars
    private lateinit var brain: Brain

    private val main = Handler(Looper.getMainLooper())
    private var lightMode = LightMode.TALK
    private var countdownRunning = false
    private var sleepWhenDone = false
    private var wasListening = false

    // ---------------------------------------------------------------- setup

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildScreen()

        glyph = GlyphLights(this).apply { onChange = { face.setLeds(it) } }
        glyph.start()

        voice = RobotVoice(
            this,
            onLineStart = ::onLineStart,
            onWord = ::onWord,
            onAllDone = ::onDoneTalking,
        )
        ears = RobotEars(
            this,
            onHeard = ::handleHeard,
            onStatus = { status.text = it },
        )
        brain = Brain(this)
    }

    override fun onResume() {
        super.onResume()
        if (wasListening) wakeUp(greet = false)
    }

    override fun onPause() {
        super.onPause()
        wasListening = ears.enabled
        ears.stop()
        voice.shutUp()
        glyph.off()
    }

    override fun onDestroy() {
        ears.destroy()
        voice.shutdown()
        glyph.stop()
        super.onDestroy()
    }

    private fun buildScreen() {
        val mono = Typeface.MONOSPACE
        fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

        face = RobotFaceView(this)
        status = TextView(this).apply {
            text = "SLEEPING"; setTextColor(Color.rgb(215, 25, 33)); typeface = mono
            textSize = 16f; gravity = Gravity.CENTER
        }
        heardText = TextView(this).apply {
            text = "TAP WAKE UP, THEN SAY \"HELLO\""; setTextColor(Color.LTGRAY); typeface = mono
            textSize = 14f; gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val input = EditText(this).apply {
            hint = "or type a command"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            typeface = mono; isSingleLine = true; imeOptions = EditorInfo.IME_ACTION_SEND
        }
        val send = Button(this).apply { text = "SEND" }
        val sendTyped = {
            val t = input.text.toString().trim()
            if (t.isNotEmpty()) { handleHeard(listOf(t)); input.setText("") }
        }
        send.setOnClickListener { sendTyped() }
        input.setOnEditorActionListener { _, _, _ -> sendTyped(); true }

        listenButton = Button(this).apply {
            text = "WAKE UP"; textSize = 18f
            setOnClickListener { if (ears.enabled) sleep() else wakeUp(greet = true) }
        }
        val talkButton = Button(this).apply {
            text = "🎤 TAP TO TALK"; textSize = 16f
            setOnClickListener { tapToTalk() }
        }
        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
            addView(listenButton, LinearLayout.LayoutParams(0, dp(72), 1f).apply { marginEnd = dp(8) })
            addView(talkButton, LinearLayout.LayoutParams(0, dp(72), 1f))
        }

        val typeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), 0, dp(16), 0)
            addView(input, LinearLayout.LayoutParams(0, -2, 1f))
            addView(send)
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            addView(face, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(status)
            addView(heardText)
            addView(typeRow)
            addView(buttonRow)
        })
    }

    /** Backup: Google's own "speak now" popup. Works even when continuous listening doesn't. */
    private fun tapToTalk() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC_TALK)
            return
        }
        ears.pause()
        voice.shutUp()
        try {
            startActivityForResult(ears.intent().putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to Glyph Bot"), REQ_TALK)
        } catch (t: Throwable) {
            status.text = "NO SPEECH APP FOUND. INSTALL/ENABLE THE GOOGLE APP"
            if (ears.enabled) ears.resume()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_TALK) return
        val heard = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        if (resultCode == RESULT_OK && heard.isNotEmpty()) handleHeard(heard)
        else status.text = "DIDN'T CATCH THAT. TRY AGAIN"
        if (ears.enabled && face.mood != RobotFaceView.Mood.TALKING) ears.resume()
    }

    // ---------------------------------------------------------------- listening

    private fun wakeUp(greet: Boolean) {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        sleepWhenDone = false
        ears.start()
        if (!ears.enabled) return   // no speech service: status already explains, TAP TO TALK / typing still work
        listenButton.text = "SLEEP"
        // Coming back from the TAP TO TALK popup while the robot is answering: wait until it's done.
        if (face.mood == RobotFaceView.Mood.TALKING) { ears.pause(); return }
        face.mood = RobotFaceView.Mood.LISTENING
        if (greet) say("ROBOT ONLINE.", "SAY HELP TO HEAR MY COMMANDS.")
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (results.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            status.text = "I NEED MICROPHONE PERMISSION"; return
        }
        if (code == REQ_MIC_TALK) tapToTalk() else wakeUp(greet = true)
    }

    private fun handleHeard(heard: List<String>) {
        heardText.text = "YOU: " + heard.first()
        val keyword = brain.think(heard)
        status.text = if (keyword != null) "KEYWORD: ${keyword.uppercase()}" else "?? UNKNOWN. SAY \"HELP\""
    }

    // ---------------------------------------------------------------- talking + lights

    private fun onLineStart(id: String) {
        when {
            id.startsWith("count_") -> glyph.bar(id.removePrefix("count_").toInt())
            id == "liftoff" -> glyph.breathe(cycles = 2)
        }
    }

    /** Called on every spoken word: flash a random "mouth" level on the LEDs. */
    private fun onWord() {
        if (lightMode != LightMode.TALK) return
        glyph.bar(Random.nextInt(2, GlyphLights.LED_COUNT + 1))
        main.postDelayed({ if (lightMode == LightMode.TALK) glyph.bar(1) }, 120)
    }

    /** Safety net: if the voice engine never reports "done", don't stay deaf forever. */
    private val unstick = Runnable { if (ears.isPaused) onDoneTalking() }

    private fun onDoneTalking() {
        main.removeCallbacks(unstick)
        if (countdownRunning) {
            countdownRunning = false
            main.postDelayed({ lightMode = LightMode.TALK; glyph.off() }, 2500)
        } else if (lightMode == LightMode.TALK) {
            glyph.off()
        }
        if (sleepWhenDone) {
            sleepWhenDone = false
            ears.stop()
            face.mood = RobotFaceView.Mood.SLEEPING
            listenButton.text = "WAKE UP"
            return
        }
        face.mood = if (ears.enabled) RobotFaceView.Mood.LISTENING else RobotFaceView.Mood.SLEEPING
        ears.resume()
    }

    // ---------------------------------------------------------------- Robot (used by Brain)

    override fun say(vararg lines: String) {
        ears.pause()   // don't hear ourselves
        face.mood = RobotFaceView.Mood.TALKING
        lines.forEachIndexed { i, line -> voice.say(line, interrupt = i == 0) }
        main.removeCallbacks(unstick)
        main.postDelayed(unstick, 5000L + lines.sumOf { it.length } * 150L)
    }

    override fun lightsOn() { lightMode = LightMode.ON; glyph.allOn() }

    override fun lightsOff() { lightMode = LightMode.TALK; glyph.off() }

    override fun dance() {
        lightMode = LightMode.SHOW
        say("INITIATING DANCE PROTOCOL.", "BEEP BOOP. BEEP BOOP.", "DANCE COMPLETE.")
        val steps = listOf(
            listOf(0), listOf(1), listOf(2), listOf(3), listOf(4), listOf(5),
            listOf(4), listOf(3), listOf(2), listOf(1), listOf(0),
            listOf(0, 2, 4), listOf(1, 3, 5), listOf(0, 2, 4), listOf(1, 3, 5),
            listOf(2, 3), listOf(1, 2, 3, 4), listOf(0, 1, 2, 3, 4, 5), listOf(), listOf(0, 1, 2, 3, 4, 5), listOf(),
        )
        steps.forEachIndexed { i, leds -> main.postDelayed({ glyph.show(leds) }, i * 160L) }
        main.postDelayed({ lightMode = LightMode.TALK; glyph.off() }, steps.size * 160L + 100)
    }

    override fun countdown() {
        lightMode = LightMode.SHOW
        countdownRunning = true
        ears.pause()
        face.mood = RobotFaceView.Mood.TALKING
        glyph.allOn()
        voice.say("COUNTDOWN INITIATED.", interrupt = true)
        for (n in GlyphLights.LED_COUNT downTo 1) voice.say("$n", id = "count_$n")
        voice.say("LIFTOFF!", id = "liftoff")
        main.removeCallbacks(unstick)
        main.postDelayed(unstick, 20000L)
    }

    override fun sleep() {
        if (!ears.enabled) { say("I AM ALREADY ASLEEP."); return }
        sleepWhenDone = true
        say("POWERING DOWN.", "GOODBYE, HUMAN.")
    }

    override fun batteryPercent(): Int =
        getSystemService(BatteryManager::class.java).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
}
