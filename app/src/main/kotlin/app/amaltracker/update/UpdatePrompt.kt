package app.amaltracker.update

import android.content.Context

/**
 * The prompt on Today. "Later" hides it until a newer version than the one
 * put off comes out, or until [SNOOZE_DAYS] have passed, so an update isn't
 * forgotten for good. The Profile card stays either way.
 */
object UpdatePrompt {
    const val SNOOZE_DAYS = 3L
    private const val DAY_MS = 24 * 60 * 60 * 1000L
    private const val PREFS = "update"
    private const val KEY_VERSION = "later_version"
    private const val KEY_AT = "later_at"

    /** Whether to show the prompt for [version], given the version put off with Later and when. */
    fun due(version: String, laterVersion: String?, laterAt: Long, now: Long): Boolean =
        version != laterVersion || now - laterAt !in 0 until SNOOZE_DAYS * DAY_MS

    fun due(context: Context, update: Update, now: Long = System.currentTimeMillis()): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return due(update.version, prefs.getString(KEY_VERSION, null), prefs.getLong(KEY_AT, 0L), now)
    }

    fun later(context: Context, update: Update, now: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_VERSION, update.version).putLong(KEY_AT, now).apply()
    }
}
