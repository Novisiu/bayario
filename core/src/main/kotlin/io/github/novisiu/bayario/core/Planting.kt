package io.github.novisiu.bayario.core

import java.time.Instant

/**
 * What the user has done in one section: when they planted and every watering
 * they recorded since. This is the only state that needs to be persisted;
 * the plan, the drops and the status are always recomputed from it.
 *
 * @property groupId id of the [BerryGroup] (see [BerryConfig.groups]).
 * @property plantedAt moment the berries were planted.
 * @property waterings recorded waterings, in chronological order.
 */
data class Planting(
    val groupId: String,
    val plantedAt: Instant,
    val waterings: List<Instant> = emptyList(),
) {
    init {
        require(waterings.zipWithNext().all { (a, b) -> a < b }) {
            "waterings must be strictly increasing"
        }
        require(waterings.all { it >= plantedAt }) { "waterings cannot precede planting" }
    }

    val group: BerryGroup get() = BerryConfig.group(groupId)

    val lastWatering: Instant? get() = waterings.lastOrNull()

    /** Returns a copy with one more watering appended. */
    fun withWatering(at: Instant): Planting = copy(waterings = waterings + at)
}
