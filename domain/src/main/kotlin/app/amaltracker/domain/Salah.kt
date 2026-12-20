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
    BEST("Takbir-e-ula in jamaat", "Within 15 minutes of the adhan, with sunnah", 100, 100),
    VERY_GOOD("In jamaat", "Within its time", 85, 80),
    GOOD("Masbuq (joined late)", "Late in its time", 70, 60),
    ALONE_ON_TIME("Prayed alone on time", null, 50, null),
    QADA("Qada", "Qada", 20, 20),
    MISSED("Missed", "Missed", 0, 0);

    val mosqueLabel: String? get() = mosqueEn?.let(Words::t)
    val homeLabel: String? get() = homeEn?.let(Words::t)

    /** Percent of the full score on [profile], or null if not offered there. */
    fun percent(profile: SalahProfile): Int? = when (profile) {
        SalahProfile.MOSQUE -> mosquePercent
        SalahProfile.HOME -> homePercent
    }

    companion object {
        /** Tiers offered on [profile], best first. */
        fun forProfile(profile: SalahProfile): List<SalahTier> =
            entries.filter { it.percent(profile) != null }

        /** How long after the adhan the home top tier stays open. */
        const val HOME_BEST_WINDOW_MINUTES = 15
    }
}

/** Percent for [tier] on [scale], with group or amal overrides keyed "home.BEST" or "mosque.QADA". */
fun SalahTier.percent(scale: SalahProfile, overrides: Map<String, Int>): Int? {
    val base = percent(scale) ?: return null
    return (overrides["${scale.name.lowercase()}.$name"] ?: base).coerceIn(0, 100)
}

/** Where a prayed-at time falls within a prayer's time. */
enum class SalahTiming {
    /** Before the adhan: not yet valid. */
    BEFORE_TIME,
    /** Within 15 minutes of the adhan, the 15th minute included. */
    EARLY,
    /** Later, but before the last 30 minutes. */
    IN_TIME,
    /** In the last 30 minutes before the time ends. */
    LATE,
    /** After the time ended. */
    QADA,
}

object SalahTiers {
    const val LATE_WINDOW_MINUTES = 30L

    fun timing(prayer: Prayer, prayedAt: java.time.LocalDateTime, times: DayPrayerTimes): SalahTiming {
        val start = times.start(prayer)
        val end = times.end(prayer)
        return when {
            prayedAt < start -> SalahTiming.BEFORE_TIME
            prayedAt >= end -> SalahTiming.QADA
            prayedAt >= end.minusMinutes(LATE_WINDOW_MINUTES) -> SalahTiming.LATE
            prayedAt <= start.plusMinutes(SalahTier.HOME_BEST_WINDOW_MINUTES.toLong()) -> SalahTiming.EARLY
            else -> SalahTiming.IN_TIME
        }
    }

    /**
     * The best tier the person may pick. On the home scale it comes from the
     * prayed-at time; on the mosque scale only praying after the time caps it
     * at qada. Null means only "missed" fits (prayed before the time began).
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
        val all = SalahTier.forProfile(scale)
        if (best == null) return listOf(SalahTier.MISSED)
        return all.drop(all.indexOf(best).coerceAtLeast(0))
    }
}
