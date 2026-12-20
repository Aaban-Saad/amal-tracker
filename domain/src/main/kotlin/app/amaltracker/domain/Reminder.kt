package app.amaltracker.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When to remind about an amal, stored in user_amals.reminder as text:
 * "at:06:30" for a clock time, "prayer:ASR:-15" for minutes around a prayer.
 */
sealed interface Reminder {
    data class At(val time: LocalTime) : Reminder
    data class AroundPrayer(val prayer: Prayer, val minutes: Int) : Reminder

    fun encode(): String = when (this) {
        is At -> "at:" + time.withSecond(0).withNano(0)
        is AroundPrayer -> "prayer:${prayer.name}:$minutes"
    }

    /**
     * The moment this fires for amal day [date] (Fajr to Fajr), or null when a
     * prayer reminder has no prayer times. A clock time before the next Fajr
     * belongs to the night that ends the amal day.
     */
    fun fireAt(date: LocalDate, times: (LocalDate) -> DayPrayerTimes?): LocalDateTime? = when (this) {
        is At -> {
            val nextFajr = times(date.plusDays(1))?.fajr?.toLocalTime()
            if (nextFajr != null && time < nextFajr) date.plusDays(1).atTime(time) else date.atTime(time)
        }
        is AroundPrayer -> times(date)?.start(prayer)?.plusMinutes(minutes.toLong())
    }

    fun describe(): String = when (this) {
        is At -> "%d:%02d %s".format((time.hour + 11) % 12 + 1, time.minute, if (time.hour < 12) "AM" else "PM")
        is AroundPrayer -> when {
            minutes == 0 -> Words.t("At {0}", prayer.displayName)
            minutes < 0 -> Words.t("{0} min before {1}", -minutes, prayer.displayName)
            else -> Words.t("{0} min after {1}", minutes, prayer.displayName)
        }
    }

    companion object {
        /** Null for blank or unreadable text, so a bad row never crashes scheduling. */
        fun parse(text: String?): Reminder? = runCatching {
            val p = text!!.split(":")
            when (p[0]) {
                "at" -> At(LocalTime.of(p[1].toInt(), p[2].toInt()))
                "prayer" -> AroundPrayer(Prayer.valueOf(p[1]), p[2].toInt())
                else -> null
            }
        }.getOrNull()
    }
}
