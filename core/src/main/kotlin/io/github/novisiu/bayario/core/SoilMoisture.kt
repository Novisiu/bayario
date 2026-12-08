package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant
import kotlin.math.ceil

/**
 * Visual estimate of the soil drops. The reliable data is always the deadline
 * of the plan; this only drives the 5 drop icons.
 *
 * - After planting: from 2 to 0, linearly, reaching 0 at planting + L0.
 * - After watering: 5 during the waterlog period (3 h), then from 4 to 0,
 *   linearly, reaching 0 at watering + L. For L = 15 h this is exactly the
 *   straight line from 5 to 0; for L = 12 h it keeps the icons in sync with
 *   the "you still have 5 drops" warning.
 */
object SoilMoisture {

    /** Estimated drop level between 0.0 and [BerryConfig.DROPS_MAX] at [now]. */
    fun level(group: BerryGroup, plantedAt: Instant, lastWatering: Instant?, now: Instant): Double {
        if (lastWatering == null) {
            val elapsed = Duration.between(plantedAt, now)
            if (elapsed.isNegative) return BerryConfig.DROPS_AFTER_PLANTING.toDouble()
            val remaining = 1.0 - TimeMath.ratio(elapsed, group.firstLimit)
            return (BerryConfig.DROPS_AFTER_PLANTING * remaining)
                .coerceIn(0.0, BerryConfig.DROPS_AFTER_PLANTING.toDouble())
        }

        val elapsed = Duration.between(lastWatering, now)
        if (elapsed < BerryConfig.WATERLOG_PERIOD) return BerryConfig.DROPS_MAX.toDouble()

        val afterSaturation = (BerryConfig.DROPS_MAX - 1).toDouble()
        val drainTime = group.limit - BerryConfig.WATERLOG_PERIOD
        val remaining = 1.0 - TimeMath.ratio(elapsed - BerryConfig.WATERLOG_PERIOD, drainTime)
        return (afterSaturation * remaining).coerceIn(0.0, afterSaturation)
    }

    fun level(planting: Planting, now: Instant): Double =
        level(planting.group, planting.plantedAt, planting.lastWatering, now)

    /**
     * Number of drop icons to show filled. A drop stays filled until it is
     * completely empty, so 0 filled drops means the deadline has passed.
     */
    fun filledDrops(level: Double): Int =
        ceil(level - EPSILON).toInt().coerceIn(0, BerryConfig.DROPS_MAX)

    private const val EPSILON = 1e-9
}
