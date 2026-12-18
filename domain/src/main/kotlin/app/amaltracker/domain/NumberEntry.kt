package app.amaltracker.domain

/**
 * Rules for setting a number with + / - buttons or by typing it, shared by
 * every stepper in the app (counts, weights, times, minutes).
 */
object NumberEntry {
    /** Largest count anyone can log or type; matches the 5 digit goal field. */
    const val MAX_COUNT = 99_999

    /** Wait before a held button starts repeating, in ms. */
    const val HOLD_DELAY_MS = 400L

    /**
     * Reads what was typed. Keeps digits only, so pasted "1,000" works.
     * Returns null when nothing usable was typed; otherwise the value kept within [min]..[max].
     */
    fun parse(text: String, min: Int, max: Int): Int? {
        val digits = text.filter { it.isDigit() }.trimStart('0').ifEmpty { if (text.any { it == '0' }) "0" else "" }
        if (digits.isEmpty()) return null
        val n = if (digits.length > 9) Int.MAX_VALUE else digits.toInt()
        return n.coerceIn(min, max)
    }

    /** Pause before repeat number [i] (0 = first repeat) while a button is held: starts gentle, then speeds up. */
    fun repeatDelayMs(i: Int): Long = when {
        i < 5 -> 160L
        i < 15 -> 90L
        else -> 50L
    }

    /**
     * How many steps repeat number [i] moves. Big ranges (counts, minutes) jump
     * by 10 steps after a couple of seconds of holding; small ranges stay at 1
     * so a weight of 7 is still easy to land on.
     */
    fun repeatMultiplier(i: Int, bigRange: Boolean): Int = when {
        !bigRange -> 1
        i < 25 -> 1
        else -> 10
    }

    /** A range counts as big when it takes more than 40 presses to cross. */
    fun isBigRange(min: Int, max: Int, step: Int): Boolean = (max.toLong() - min) / step.coerceAtLeast(1) > 40
}
