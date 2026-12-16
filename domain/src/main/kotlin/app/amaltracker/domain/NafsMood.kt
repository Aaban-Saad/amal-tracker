package app.amaltracker.domain

/**
 * The five moods of the nafs tree, picked from its health (0 to 100).
 * Health follows recent effort; the tree never dies, it goes dormant and
 * can be revived.
 */
enum class NafsMood(val minHealth: Int) {
    FLOURISHING(80),
    HEALTHY(60),
    STEADY(40),
    WILTING(20),
    DORMANT(0);

    companion object {
        fun fromHealth(health: Int): NafsMood {
            val h = health.coerceIn(0, 100)
            return entries.first { h >= it.minHealth }
        }
    }
}
