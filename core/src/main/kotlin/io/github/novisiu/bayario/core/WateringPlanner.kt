package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant

/**
 * Time window for one watering of the plan.
 *
 * Watering anywhere in [opensAt, deadline] keeps the maximum yield with the
 * minimum number of waterings.
 *
 * @property number position of this watering in the whole plan (1-based), e.g. 2 in "riego 2 de 3".
 * @property total total waterings of the plan (already done + still needed).
 * @property opensAt earliest moment to water without adding an extra watering or waterlogging.
 * @property deadline latest moment to water without losing yield.
 * @property isProjected true when the window assumes the previous one is watered at its deadline.
 *   Only the first upcoming window is exact; the others are recalculated after each watering.
 */
data class WateringWindow(
    val number: Int,
    val total: Int,
    val opensAt: Instant,
    val deadline: Instant,
    val isProjected: Boolean,
)

/**
 * Full watering plan of a planting at a given moment of its history.
 *
 * @property minimumWaterings waterings needed from planting: n = ceil((G - L0) / L).
 * @property remainingWaterings waterings still needed after the recorded ones.
 * @property coveredUntil moment the soil runs dry (last watering + L, or planting + L0).
 * @property upcoming windows for the remaining waterings, in order.
 * @property missedDeadlines recorded waterings that came after the soil had already run dry.
 * @property waterloggings recorded waterings made less than [BerryConfig.WATERLOG_PERIOD]
 *   after the previous one (each one costs 1 berry).
 */
data class WateringPlan(
    val group: BerryGroup,
    val plantedAt: Instant,
    val waterings: List<Instant>,
    val ripeAt: Instant,
    val losslessUntil: Instant,
    val witherAt: Instant,
    val minimumWaterings: Int,
    val remainingWaterings: Int,
    val coveredUntil: Instant,
    val upcoming: List<WateringWindow>,
    val missedDeadlines: Int,
    val waterloggings: Int,
) {
    val wateringsDone: Int get() = waterings.size
    val totalWaterings: Int get() = wateringsDone + remainingWaterings
    val nextWindow: WateringWindow? get() = upcoming.firstOrNull()
    val needsMoreWater: Boolean get() = remainingWaterings > 0
}

/**
 * Pure calculation of the minimum watering plan. No Android, no clock:
 * every function receives the times it needs, so it is fully testable.
 */
object WateringPlanner {

    /** n = ceil((G - L0) / L): waterings needed right after planting. */
    fun minimumWaterings(group: BerryGroup): Int =
        maxOf(0L, TimeMath.ceilDiv(group.growth - group.firstLimit, group.limit)).toInt()

    /** Waterings still needed after watering at [wateredAt]: max(0, ceil((P + G - (t + L)) / L)). */
    fun remainingAfterWatering(group: BerryGroup, plantedAt: Instant, wateredAt: Instant): Int {
        val ripeAt = plantedAt + group.growth
        val covered = wateredAt + group.limit
        return maxOf(0L, TimeMath.ceilDiv(Duration.between(covered, ripeAt), group.limit)).toInt()
    }

    fun plan(planting: Planting): WateringPlan =
        plan(planting.group, planting.plantedAt, planting.waterings)

    fun plan(group: BerryGroup, plantedAt: Instant, waterings: List<Instant>): WateringPlan {
        val ripeAt = plantedAt + group.growth
        val last = waterings.lastOrNull()
        val minimum = minimumWaterings(group)
        val remaining = if (last == null) minimum else remainingAfterWatering(group, plantedAt, last)
        val done = waterings.size

        val upcoming = buildList {
            // The first window after planting is measured with L0 and has no waterlog gap
            // (the soil starts at 2/5). Every other window uses L and the 3 h gap.
            var previous = last ?: plantedAt
            var fromPlanting = last == null
            for (j in 1..remaining) {
                val limit = if (fromPlanting) group.firstLimit else group.limit
                val gap = if (fromPlanting) Duration.ZERO else BerryConfig.WATERLOG_PERIOD
                val stillNeeded = remaining - j + 1
                val earliestByCount = ripeAt - group.limit.multipliedBy(stillNeeded.toLong())
                val deadline = previous + limit
                add(
                    WateringWindow(
                        number = done + j,
                        total = done + remaining,
                        opensAt = TimeMath.max(previous + gap, earliestByCount),
                        deadline = deadline,
                        isProjected = j > 1,
                    ),
                )
                previous = deadline
                fromPlanting = false
            }
        }

        return WateringPlan(
            group = group,
            plantedAt = plantedAt,
            waterings = waterings,
            ripeAt = ripeAt,
            losslessUntil = ripeAt + BerryConfig.HARVEST_LOSSLESS,
            witherAt = ripeAt + BerryConfig.WITHER_AFTER,
            minimumWaterings = minimum,
            remainingWaterings = remaining,
            coveredUntil = coverageEnd(group, plantedAt, last),
            upcoming = upcoming,
            missedDeadlines = countMissedDeadlines(group, plantedAt, waterings),
            waterloggings = countWaterloggings(waterings),
        )
    }

    /** Moment the soil runs dry: last watering + L, or planting + L0 if never watered. */
    fun coverageEnd(group: BerryGroup, plantedAt: Instant, lastWatering: Instant?): Instant =
        lastWatering?.plus(group.limit) ?: plantedAt.plus(group.firstLimit)

    private fun countMissedDeadlines(group: BerryGroup, plantedAt: Instant, waterings: List<Instant>): Int {
        val ripeAt = plantedAt + group.growth
        var covered = plantedAt + group.firstLimit
        var missed = 0
        for (watering in waterings) {
            // Once the coverage reaches ripeness, a dry soil no longer matters.
            if (watering > covered && covered < ripeAt) missed++
            covered = watering + group.limit
        }
        return missed
    }

    private fun countWaterloggings(waterings: List<Instant>): Int =
        waterings.zipWithNext().count { (previous, next) ->
            Duration.between(previous, next) < BerryConfig.WATERLOG_PERIOD
        }
}
