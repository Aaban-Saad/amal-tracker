package app.amaltracker.data.sync

import app.amaltracker.domain.GrowthStage
import app.amaltracker.domain.Levels
import app.amaltracker.domain.NafsMood
import kotlinx.serialization.Serializable
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * A person's qalb tree as their own phone worked it out (table qalb_states),
 * so co-members see the same tree as its owner does. No amal names in it.
 */
@Serializable
data class QalbState(
    val userId: String,
    val health: Double,
    val xp: Long,
    val streak: Int = 0,
    val resting: Boolean = false,
    /** The owner's day this state is for. */
    val asOf: String,
    val updatedAt: Long = 0,
) {
    val mood: NafsMood get() = NafsMood.fromHealth(health.roundToInt())
    val level: Int get() = Levels.levelFor(xp)
    val stage: GrowthStage get() = GrowthStage.forLevel(level)
    val date: LocalDate get() = LocalDate.parse(asOf)
}
