package com.glyphbot

import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.nothing.ketchum.Glyph
import com.nothing.ketchum.GlyphManager

/**
 * Controls the 6 Glyph LEDs on Nothing Phone (4a): A1 (top) .. A6 (bottom) = index 0..5.
 * Every call is safe: if the phone isn't a Nothing phone or debug mode is off,
 * the lights simply do nothing and the rest of the app still works.
 */
class GlyphLights(context: Context) {

    companion object {
        const val LED_COUNT = 6
        private const val TAG = "GlyphLights"
    }

    private val manager: GlyphManager? = try {
        GlyphManager.getInstance(context.applicationContext)
    } catch (t: Throwable) {
        Log.w(TAG, "Glyph SDK not available", t); null
    }

    var ready = false
        private set

    /** Called with the LED state every time it changes, so the screen can mirror it. */
    var onChange: ((BooleanArray) -> Unit)? = null

    private val callback = object : GlyphManager.Callback {
        override fun onServiceConnected(componentName: ComponentName) {
            try {
                manager?.register(Glyph.DEVICE_25111)   // Phone (4a)
                manager?.openSession()
                ready = true
                Log.i(TAG, "Glyph session open")
            } catch (t: Throwable) {
                Log.w(TAG, "Could not open Glyph session (is debug mode on?)", t)
            }
        }

        override fun onServiceDisconnected(componentName: ComponentName) {
            ready = false
        }
    }

    fun start() {
        try { manager?.init(callback) } catch (t: Throwable) { Log.w(TAG, "init failed", t) }
    }

    fun stop() {
        off()
        try { manager?.closeSession() } catch (t: Throwable) { }
        try { manager?.unInit() } catch (t: Throwable) { }
        ready = false
    }

    /** Light exactly these LEDs (0 = top A1 ... 5 = bottom A6). */
    fun show(leds: Collection<Int>) {
        val state = BooleanArray(LED_COUNT) { it in leds }
        onChange?.invoke(state)
        if (!ready) return
        if (leds.isEmpty()) { off(); return }
        try {
            val builder = manager!!.glyphFrameBuilder
            leds.filter { it in 0 until LED_COUNT }.forEach { builder.buildChannel(it) }
            manager.toggle(builder.build())
        } catch (t: Throwable) {
            Log.w(TAG, "toggle failed", t)
        }
    }

    /** Light the top [n] LEDs, like a level bar. */
    fun bar(n: Int) = show((0 until n.coerceIn(0, LED_COUNT)).toList())

    fun allOn() = bar(LED_COUNT)

    fun off() {
        onChange?.invoke(BooleanArray(LED_COUNT))
        if (!ready) return
        try { manager?.turnOff() } catch (t: Throwable) { }
    }

    /** Built-in breathing animation on the whole strip. */
    fun breathe(cycles: Int = 3) {
        onChange?.invoke(BooleanArray(LED_COUNT) { true })
        if (!ready) return
        try {
            val frame = manager!!.glyphFrameBuilder
                .buildChannelA()
                .buildPeriod(1200)
                .buildCycles(cycles)
                .buildInterval(150)
                .build()
            manager.animate(frame)
        } catch (t: Throwable) {
            Log.w(TAG, "animate failed", t)
        }
    }
}
