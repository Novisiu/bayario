package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant

/** Why a watering cannot be recorded. */
enum class WateringRejection {
    /** Nothing is planted in this section. */
    NOTHING_PLANTED,

    /** The berries are already ripe: "No hace falta regar: ya están listas". */
    ALREADY_RIPE,

    /** The chosen time is before the planting. */
    BEFORE_PLANTING,

    /** The chosen time is in the future. */
    IN_THE_FUTURE,

    /** The chosen time is not after the last recorded watering. */
    NOT_AFTER_LAST_WATERING,
}

/** Things the user should know before (or after) recording a watering. */
enum class WateringWarning {
    /** Less than 3 h since the last watering: the soil is waterlogged and 1 berry is lost. Ask to confirm. */
    WATERLOGGING,

    /** The soil had already run dry: some yield was probably lost. Record it anyway. */
    DEADLINE_MISSED,

    /** The previous waterings already cover until ripeness: this one is not needed. */
    NO_MORE_NEEDED,

    /**
     * The watering window is not open yet: watering now makes the plan longer
     * (see [WateringCheck.Accepted.extraWaterings]). Ask to confirm.
     */
    TOO_EARLY,
}

sealed interface WateringCheck {
    data class Rejected(val reason: WateringRejection) : WateringCheck

    /**
     * @property extraWaterings how many waterings this one adds to the plan when it is
     *   [WateringWarning.TOO_EARLY] (e.g. 67 h watered at +2 h goes from 4 to 5 → 1). Otherwise 0.
     */
    data class Accepted(
        val warnings: Set<WateringWarning>,
        val extraWaterings: Int = 0,
    ) : WateringCheck
}

sealed interface PlantingCheck {
    /** The chosen planting time is in the future. */
    data object RejectedInTheFuture : PlantingCheck

    /** @property replacesActivePlanting there is a planting that has not withered yet: ask to confirm. */
    data class Accepted(val replacesActivePlanting: Boolean) : PlantingCheck
}

/** Validation of the "Acabo de regar" and "Acabo de plantar" buttons. */
object ActionChecks {

    /**
     * Checks a watering at [at] (now, or an earlier time chosen with a long press).
     */
    fun checkWatering(planting: Planting?, at: Instant, now: Instant): WateringCheck {
        if (planting == null) return WateringCheck.Rejected(WateringRejection.NOTHING_PLANTED)
        if (at > now) return WateringCheck.Rejected(WateringRejection.IN_THE_FUTURE)
        if (at < planting.plantedAt) return WateringCheck.Rejected(WateringRejection.BEFORE_PLANTING)

        val group = planting.group
        val ripeAt = planting.plantedAt + group.growth
        if (at >= ripeAt) return WateringCheck.Rejected(WateringRejection.ALREADY_RIPE)

        val last = planting.lastWatering
        if (last != null && at <= last) {
            return WateringCheck.Rejected(WateringRejection.NOT_AFTER_LAST_WATERING)
        }

        val warnings = mutableSetOf<WateringWarning>()
        if (last != null && Duration.between(last, at) < BerryConfig.WATERLOG_PERIOD) {
            warnings += WateringWarning.WATERLOGGING
        }
        val coveredUntil = WateringPlanner.coverageEnd(group, planting.plantedAt, last)
        var extraWaterings = 0
        if (coveredUntil >= ripeAt) {
            warnings += WateringWarning.NO_MORE_NEEDED
        } else if (at > coveredUntil) {
            warnings += WateringWarning.DEADLINE_MISSED
        } else {
            // Watering before the window opens leaves more time to cover until ripeness,
            // so the plan needs more waterings than it does now.
            val totalBefore = WateringPlanner.plan(planting).totalWaterings
            val totalAfter = planting.waterings.size + 1 +
                WateringPlanner.remainingAfterWatering(group, planting.plantedAt, at)
            if (totalAfter > totalBefore) {
                warnings += WateringWarning.TOO_EARLY
                extraWaterings = totalAfter - totalBefore
            }
        }
        return WateringCheck.Accepted(warnings, extraWaterings)
    }

    /**
     * Checks a planting at [at] (now, or an earlier time chosen with a long press).
     * [current] is whatever is stored in the section right now.
     */
    fun checkPlanting(current: Planting?, at: Instant, now: Instant): PlantingCheck {
        if (at > now) return PlantingCheck.RejectedInTheFuture
        val active = current != null &&
            now < current.plantedAt + current.group.growth + BerryConfig.WITHER_AFTER
        return PlantingCheck.Accepted(replacesActivePlanting = active)
    }
}
