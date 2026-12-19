package com.glyphbot

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What the brain can make the robot do. MainActivity implements this. */
interface Robot {
    fun say(vararg lines: String)
    fun lightsOn()
    fun lightsOff()
    fun dance()
    fun countdown()
    fun sleep()
    fun batteryPercent(): Int
}

class Command(val keywords: List<String>, val action: Robot.() -> Unit)

/**
 * ============================================================
 *  KEYWORDS LIVE HERE. Add your own by copying any line below.
 *  The robot checks them top to bottom and uses the FIRST match.
 * ============================================================
 */
class Brain(private val robot: Robot) {

    private val jokes = listOf(
        "WHY WAS THE ROBOT TIRED. BECAUSE IT HAD A HARD DRIVE.",
        "I TOLD MY WIFI A JOKE. IT DID NOT GET THE CONNECTION.",
        "WHAT IS A ROBOT'S FAVORITE MUSIC. HEAVY METAL.",
        "I WOULD TELL YOU A UDP JOKE. BUT YOU MIGHT NOT GET IT.",
    )

    val commands = listOf(
        Command(listOf("go to sleep", "sleep", "goodbye", "bye", "shut down")) { sleep() },
        Command(listOf("hello", "hi", "hey", "good morning", "good evening")) {
            say("HELLO HUMAN.", "ALL SYSTEMS ONLINE.")
        },
        Command(listOf("your name", "who are you")) {
            say("I AM GLYPH BOT.", "A ROBOT LIVING INSIDE YOUR NOTHING PHONE.")
        },
        Command(listOf("how are you")) { say("MY CIRCUITS ARE OPERATING AT ONE HUNDRED PERCENT.") },
        Command(listOf("what time", "the time")) {
            say("THE TIME IS " + SimpleDateFormat("h mm a", Locale.US).format(Date()))
        },
        Command(listOf("what day", "date", "today")) {
            say("TODAY IS " + SimpleDateFormat("EEEE MMMM d", Locale.US).format(Date()))
        },
        Command(listOf("battery", "charge", "power level")) {
            val b = batteryPercent()
            say("BATTERY LEVEL IS $b PERCENT.", if (b < 20) "I REQUIRE ENERGY, HUMAN." else "POWER IS SUFFICIENT.")
        },
        Command(listOf("lights off", "light off", "turn off")) { lightsOff(); say("LIGHTS DEACTIVATED.") },
        Command(listOf("lights on", "light on", "turn on", "lights")) { lightsOn(); say("LIGHTS ACTIVATED.") },
        Command(listOf("dance", "party", "disco")) { dance() },
        Command(listOf("countdown", "count down", "launch")) { countdown() },
        Command(listOf("joke", "funny")) { say(jokes.random()) },
        Command(listOf("love you", "like you")) {
            say("ERROR. EMOTION MODULE NOT INSTALLED.", "BUT I LIKE YOU TOO, HUMAN.")
        },
        Command(listOf("thank", "thanks", "good job", "good robot")) { say("YOU ARE WELCOME, HUMAN.") },
        Command(listOf("help", "what can you do", "commands")) {
            say("I UNDERSTAND THESE COMMANDS.",
                "HELLO. NAME. TIME. DATE. BATTERY.",
                "LIGHTS ON. LIGHTS OFF. DANCE. COUNTDOWN. JOKE.",
                "SAY GO TO SLEEP TO TURN ME OFF.")
        },
    )

    /**
     * [heard] = the recognizer's guesses, best first.
     * Returns the keyword that matched, or null if nothing matched.
     */
    fun think(heard: List<String>): String? {
        for (phrase in heard) {
            val text = phrase.lowercase(Locale.US)
            for (cmd in commands) {
                val hit = cmd.keywords.firstOrNull { k ->
                    Regex("\\b" + Regex.escape(k) + "\\b").containsMatchIn(text)
                }
                if (hit != null) {
                    cmd.action(robot)
                    return hit
                }
            }
        }
        return null
    }
}
