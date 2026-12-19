package com.glyphbot

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.random.Random

/** Robot face: two eyes + a 6-bar "mouth" that mirrors the Glyph LEDs. */
class RobotFaceView(context: Context) : View(context) {

    enum class Mood { SLEEPING, LISTENING, TALKING }

    var mood = Mood.SLEEPING
        set(value) { field = value; invalidate() }

    private var leds = BooleanArray(GlyphLights.LED_COUNT)
    private var blinking = false

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(215, 25, 33) }
    private val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(40, 40, 40) }

    private val blinkLoop = object : Runnable {
        override fun run() {
            blinking = true; invalidate()
            postDelayed({ blinking = false; invalidate() }, 140)
            postDelayed(this, 2500L + Random.nextLong(3000))
        }
    }

    fun setLeds(state: BooleanArray) { leds = state.copyOf(); invalidate() }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); postDelayed(blinkLoop, 2000) }
    override fun onDetachedFromWindow() { removeCallbacks(blinkLoop); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        val w = width.toFloat()
        val h = height.toFloat()
        val eyeW = w * 0.2f
        val eyeH = if (mood == Mood.SLEEPING || blinking) h * 0.03f else h * 0.22f
        val eyeY = h * 0.32f
        val eyePaint = if (mood == Mood.TALKING) red else white
        for (cx in listOf(w * 0.3f, w * 0.7f)) {
            canvas.drawRoundRect(
                RectF(cx - eyeW / 2, eyeY - eyeH / 2, cx + eyeW / 2, eyeY + eyeH / 2),
                eyeW / 3, eyeW / 3, eyePaint
            )
        }
        // Mouth: one bar per Glyph LED, A1 on the left .. A6 on the right.
        val n = leds.size
        val gap = w * 0.02f
        val mouthW = w * 0.6f
        val barW = (mouthW - gap * (n - 1)) / n
        val left = (w - mouthW) / 2
        val mouthY = h * 0.75f
        for (i in 0 until n) {
            val barH = if (leds[i]) h * 0.12f else h * 0.025f
            val x = left + i * (barW + gap)
            canvas.drawRoundRect(
                RectF(x, mouthY - barH / 2, x + barW, mouthY + barH / 2),
                barW / 4, barW / 4, if (leds[i]) white else dim
            )
        }
    }
}
