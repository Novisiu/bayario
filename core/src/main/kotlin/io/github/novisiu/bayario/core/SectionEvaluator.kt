package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant

/** State of one section, as shown by the chip of its card. */
enum class SectionStatus {
    /** Nothing planted ("Sin plantar"). */
    EMPTY,

    /** Growing; no watering window open right now ("Creciendo"). */
    GROWING,

    /** A watering window is open ("Toca regar"). */
    WATER_NOW,

    /** Less than the warning minutes until the deadline, or already past it ("Urgente"). */
    URGENT,

    /** Ripe, inside the lossless harvest window ("Lista para recoger"). */
    READY,

    /**
     * From 1 h before the lossless harvest ends until the berries wither
     * ("Última hora antes de marchitarse"). See [SectionSnapshot.isLosingYield].
     */
    LAST_HOUR,

    /** The berries withered and can no longer be harvested. */
    WITHERED,
}

/**
 * Everything the UI needs to draw a section at a given moment.
 *
 * @property plan null when nothing is planted.
 * @property moistureLevel estimated drops, 0.0 to 5.0 (see [SoilMoisture]).
 * @property filledDrops number of drop icons to fill.
 * @property timeToRipe countdown until ripeness; zero once ripe, null when empty.
 * @property nextWindow the next watering as the card shows it: the plan's window, or the
 *   recommended times when the quiet hours change it. Null when no more water is needed.
 * @property deadlineSetByQuiet [nextWindow]'s deadline is the start of the quiet hours, not
 *   the plant's limit: missing it means watering at night, not losing berries.
 * @property isOverdue the current watering deadline has already passed.
 * @property isLosingYield harvesting now loses berries (between lossless end and withering).
 * @property yieldLossLikely some yield has probably been lost already
 *   (a missed deadline, a waterlogging, or the soil ran dry before ripening).
 */
data class SectionSnapshot(
    val groupId: String,
    val now: Instant,
    val status: SectionStatus,
    val plan: WateringPlan?,
    val nextWindow: WateringWindow?,
    val deadlineSetByQuiet: Boolean,
    val moistureLevel: Double,
    val filledDrops: Int,
    val timeToRipe: Duration?,
    val isOverdue: Boolean,
    val isLosingYield: Boolean,
    val yieldLossLikely: Boolean,
)

/** Turns a [Planting] (or its absence) into a [SectionSnapshot] for a given moment. */
object SectionEvaluator {

    /**
     * @param advice quiet-hours advice for this planting computed from [now] (see QuietPlanner).
     *   When given, the next watering follows its recommended times instead of the plan's window.
     */
    fun evaluate(
        groupId: String,
        planting: Planting?,
        now: Instant,
        warningMinutes: Int = BerryConfig.DEFAULT_WARNING_MINUTES,
        advice: QuietAdvice? = null,
    ): SectionSnapshot {
        require(warningMinutes >= 0) { "warningMinutes must not be negative" }
        if (planting == null) return empty(groupId, now)
        require(planting.groupId == groupId) { "planting belongs to another group" }

        val plan = WateringPlanner.plan(planting)
        val planWindow = plan.nextWindow
        val ripe = now >= plan.ripeAt
        // The plant's own limit decides "overdue"; the quiet hours only move the advice.
        val isOverdue = !ripe && planWindow != null && now > planWindow.deadline
        val recommended = advice?.recommended?.firstOrNull { it.to >= now }
        val next = if (planWindow != null && advice != null && recommended != null && !isOverdue) {
            planWindow.copy(
                total = advice.totalWaterings,
                opensAt = recommended.from,
                deadline = recommended.to,
            )
        } else {
            planWindow
        }
        val deadlineSetByQuiet = next != null && planWindow != null && next.deadline < planWindow.deadline
        val lastHourStarts = plan.losslessUntil - BerryConfig.LAST_CALL_BEFORE_LOSSLESS_END

        val status = when {
            now >= plan.witherAt -> SectionStatus.WITHERED
            now >= lastHourStarts && ripe -> SectionStatus.LAST_HOUR
            ripe -> SectionStatus.READY
            next == null -> SectionStatus.GROWING
            isOverdue -> SectionStatus.URGENT
            // Never urgent before the window opens: watering early would add an extra watering.
            now >= TimeMath.max(next.opensAt, next.deadline.minus(Duration.ofMinutes(warningMinutes.toLong()))) ->
                SectionStatus.URGENT
            now >= next.opensAt -> SectionStatus.WATER_NOW
            else -> SectionStatus.GROWING
        }

        val level = SoilMoisture.level(planting, now)
        val dryBeforeRipe = plan.coveredUntil < plan.ripeAt && now > plan.coveredUntil
        return SectionSnapshot(
            groupId = groupId,
            now = now,
            status = status,
            plan = plan,
            nextWindow = if (plan.needsMoreWater && !ripe) next else null,
            deadlineSetByQuiet = deadlineSetByQuiet,
            moistureLevel = level,
            filledDrops = SoilMoisture.filledDrops(level),
            timeToRipe = if (ripe) Duration.ZERO else Duration.between(now, plan.ripeAt),
            isOverdue = isOverdue,
            isLosingYield = now >= plan.losslessUntil && now < plan.witherAt,
            yieldLossLikely = plan.missedDeadlines > 0 || plan.waterloggings > 0 || dryBeforeRipe,
        )
    }

    private fun empty(groupId: String, now: Instant) = SectionSnapshot(
        groupId = groupId,
        now = now,
        status = SectionStatus.EMPTY,
        plan = null,
        nextWindow = null,
        deadlineSetByQuiet = false,
        moistureLevel = 0.0,
        filledDrops = 0,
        timeToRipe = null,
        isOverdue = false,
        isLosingYield = false,
        yieldLossLikely = false,
    )
}
