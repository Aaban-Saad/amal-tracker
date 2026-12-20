package app.amaltracker.domain

/**
 * Which scale a salah log is scored on. Both scales top out at 100%, so a
 * person praying at home can score as well as one praying in the mosque.
 */
enum class SalahProfile { MOSQUE, HOME }

/**
 * Salah quality tiers with their default share of the full score, as agreed
 * in the software plan. A group admin may override these later.
 *
 * [mosquePercent] or [homePercent] is null when the tier is not offered on
 * that scale.
 */
enum class SalahTier(
    private val mosqueEn: String?,
    private val homeEn: String?,
    val mosquePercent: Int?,
    val homePercent: Int?,
) {
    BEST("Takbir-e-ula in jamaat", "Early in its time, with sunnah", 100, 100),
    VERY_GOOD("In jamaat", "Within its time", 85, 80),
    GOOD("Masbuq (joined late)", "Late in its time", 70, 60),
    ALONE_ON_TIME("Prayed alone on time", null, 50, null),
    QADA("Qada", "Qada", 0, 0),
    /** Kept only to read old logs; it is no longer offered. An unlogged prayer counts as missed. */
    MISSED("Missed", "Missed", 0, 0);

    val mosqueLabel: String? get() = mosqueEn?.let(Words::t)
    val homeLabel: String? get() = homeEn?.let(Words::t)

    /** Percent of the full score on [profile], or null if not offered there. */
    fun percent(profile: SalahProfile): Int? = when (profile) {
        SalahProfile.MOSQUE -> mosquePercent
        SalahProfile.HOME -> homePercent
    }

    companion object {
        /** Tiers on [profile], best first, the legacy MISSED included (for stats). */
        fun forProfile(profile: SalahProfile): List<SalahTier> =
            entries.filter { it.percent(profile) != null }

        /** Tiers a person can pick when logging on [profile], best first. */
        fun pickable(profile: SalahProfile): List<SalahTier> = forProfile(profile) - MISSED

        /** Tiers whose percent is fixed: qada and missed always score 0. */
        val FIXED_ZERO = setOf(QADA, MISSED)

        /** The home top tier lasts the first quarter of the prayer's time, at most this long. */
        const val HOME_BEST_MAX_MINUTES = 60L
    }
}

/** Percent for [tier] on [scale], with group or amal overrides keyed "home.BEST" or "mosque.QADA". */
fun SalahTier.percent(scale: SalahProfile, overrides: Map<String, Int>): Int? {
    val base = percent(scale) ?: return null
    if (this in SalahTier.FIXED_ZERO) return 0
    return (overrides["${scale.name.lowercase()}.$name"] ?: base).coerceIn(0, 100)
}

/** Where a prayed-at time falls within a prayer's time. */
enum class SalahTiming {
    /** Before the time begins: not yet valid. */
    BEFORE_TIME,
    /** In the first quarter of the time (at most 60 minutes), its last minute included. */
    EARLY,
    /** Between the early and late windows. */
    IN_TIME,
    /** In the last quarter of the time (at most 30 minutes). */
    LATE,
    /** After the time ended. */
    QADA,
}

object SalahTiers {
    const val LATE_MAX_MINUTES = 30L

    private fun quarter(prayer: Prayer, times: DayPrayerTimes): Long =
        java.time.Duration.between(times.start(prayer), times.end(prayer)).toMinutes() / 4

    /**
     * When the home top tier ("early") closes: a quarter of the way into the
     * prayer's time, capped at [SalahTier.HOME_BEST_MAX_MINUTES]. With the late
     * window also a quarter, a short time like Maghrib splits 1:2:1 and the
     * middle "on time" tier keeps the most room; long ones like Dhuhr or Isha
     * get the full hour.
     */
    fun earlyEnd(prayer: Prayer, times: DayPrayerTimes): java.time.LocalDateTime =
        times.start(prayer).plusMinutes(quarter(prayer, times).coerceIn(0, SalahTier.HOME_BEST_MAX_MINUTES))

    /** When "late in its time" begins: the last quarter of the time, at most [LATE_MAX_MINUTES]. */
    fun lateStart(prayer: Prayer, times: DayPrayerTimes): java.time.LocalDateTime =
        times.end(prayer).minusMinutes(quarter(prayer, times).coerceIn(0, LATE_MAX_MINUTES))

    fun timing(prayer: Prayer, prayedAt: java.time.LocalDateTime, times: DayPrayerTimes): SalahTiming {
        val start = times.start(prayer)
        val end = times.end(prayer)
        return when {
            prayedAt < start -> SalahTiming.BEFORE_TIME
            prayedAt >= end -> SalahTiming.QADA
            prayedAt >= lateStart(prayer, times) -> SalahTiming.LATE
            prayedAt <= earlyEnd(prayer, times) -> SalahTiming.EARLY
            else -> SalahTiming.IN_TIME
        }
    }

    /**
     * The best tier the person may pick. On the home scale it comes from the
     * prayed-at time; on the mosque scale only praying after the time caps it
     * at qada. Null means no tier fits (prayed before the time began).
     */
    fun bestAllowed(scale: SalahProfile, timing: SalahTiming, withSunnah: Boolean): SalahTier? = when (timing) {
        SalahTiming.BEFORE_TIME -> null
        SalahTiming.QADA -> SalahTier.QADA
        else -> when (scale) {
            SalahProfile.MOSQUE -> SalahTier.BEST
            SalahProfile.HOME -> when (timing) {
                SalahTiming.EARLY -> if (withSunnah) SalahTier.BEST else SalahTier.VERY_GOOD
                SalahTiming.IN_TIME -> SalahTier.VERY_GOOD
                else -> SalahTier.GOOD
            }
        }
    }

    /** Tiers the person may pick on [scale]: the suggestion and everything below it. */
    fun allowed(scale: SalahProfile, best: SalahTier?): List<SalahTier> {
        val all = SalahTier.pickable(scale)
        if (best == null) return emptyList()
        return all.drop(all.indexOf(best).coerceAtLeast(0))
    }
}
