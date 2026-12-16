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
    val mosqueLabel: String?,
    val homeLabel: String?,
    val mosquePercent: Int?,
    val homePercent: Int?,
) {
    BEST("Takbir-e-ula in jamaat", "Within 15 minutes of the adhan, with sunnah", 100, 100),
    VERY_GOOD("In jamaat", "Within its time", 85, 80),
    GOOD("Masbuq (joined late)", "Late in its time", 70, 60),
    ALONE_ON_TIME("Prayed alone on time", null, 50, null),
    QADA("Qada", "Qada", 20, 20),
    MISSED("Missed", "Missed", 0, 0);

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
