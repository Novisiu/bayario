package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Plans the waterings around the user's quiet hours.
 *
 * When you water decides where the NEXT window falls, so checking one window at a time is
 * not enough: watering at 16:00 instead of 18:00 can push a later watering into the night.
 * This planner looks at the whole remaining plan (every possible watering time, in 5 min
 * steps) and answers three questions:
 *
 * 1. When should I do the next watering so that, keeping the minimum number of waterings,
 *    as few waterings as possible fall in my quiet hours? ([QuietAdvice.recommended])
 * 2. How many waterings fall in the quiet hours no matter what? ([QuietAdvice.quietWaterings])
 * 3. If some do, is there a plan with a few extra waterings that never needs getting up?
 *    ([QuietAdvice.alternative])
 *
 * With `preferSleep` (setting "Regar más veces para no madrugar") that plan with extra
 * waterings becomes the main advice instead of an alternative.
 *
 * Pure Kotlin: dynamic programming over a 5-minute grid, a few thousand states at most.
 */
object QuietPlanner {

    private val STEP: Duration = Duration.ofMinutes(5)

    /**
     * @param from ignore watering times before this moment (usually "now"). Null: from the
     *   start of the next window.
     * @param preferSleep water more times if that means fewer waterings in the quiet hours.
     * @return null when no more waterings are needed, or the deadline has already passed.
     */
    fun advise(
        planting: Planting,
        quiet: QuietHours,
        zone: ZoneId,
        from: Instant? = null,
        preferSleep: Boolean = false,
    ): QuietAdvice? {
        val group = planting.group
        val ripeAt = planting.plantedAt + group.growth
        val last = planting.lastWatering
        val origin = last ?: planting.plantedAt
        val firstLimit = if (last == null) group.firstLimit else group.limit
        val firstGap = if (last == null) Duration.ZERO else BerryConfig.WATERLOG_PERIOD
        if (origin + firstLimit >= ripeAt) return null

        val deadline = origin + firstLimit
        if (from != null && from > deadline) return null

        // Candidate times for the next watering, on a grid anchored at the last event.
        val candidates = buildList {
            var t = origin + firstGap
            while (t <= deadline) {
                if (from == null || t >= from) add(t)
                t += STEP
            }
        }
        if (candidates.isEmpty()) return null

        val done = planting.waterings.size
        val minimum = Solver(group, ripeAt, quiet, zone, Goal.MIN_WATERINGS)
        val best = candidates.minOfWith(Goal.MIN_WATERINGS.comparator) { minimum.costIfWateredAt(it) }

        if (preferSleep && best.quiet > 0) {
            val avoid = Solver(group, ripeAt, quiet, zone, Goal.AVOID_QUIET)
            val avoidBest = candidates.minOfWith(Goal.AVOID_QUIET.comparator) { avoid.costIfWateredAt(it) }
            if (avoidBest.quiet < best.quiet) {
                val firstQuiet = avoid.firstQuietStep(candidates, avoidBest, done + 1)
                return QuietAdvice(
                    recommended = ranges(candidates) { avoid.costIfWateredAt(it) == avoidBest },
                    totalWaterings = done + avoidBest.total,
                    quietWaterings = avoidBest.quiet,
                    firstQuietNumber = firstQuiet?.first ?: 0,
                    firstQuietRange = firstQuiet?.second,
                    alternative = null,
                    extraWaterings = avoidBest.total - best.total,
                    avoidedQuietWaterings = best.quiet - avoidBest.quiet,
                    schedule = avoid.schedule(candidates, avoidBest),
                )
            }
        }

        val recommended = ranges(candidates) { minimum.costIfWateredAt(it) == best }
        val firstQuiet = minimum.firstQuietStep(candidates, best, done + 1)

        val alternative = if (best.quiet > 0) {
            val avoid = Solver(group, ripeAt, quiet, zone, Goal.AVOID_QUIET)
            val avoidBest = candidates.minOfWith(Goal.AVOID_QUIET.comparator) { avoid.costIfWateredAt(it) }
            if (avoidBest.quiet == 0) {
                QuietAlternative(
                    extraWaterings = avoidBest.total - best.total,
                    recommended = ranges(candidates) { avoid.costIfWateredAt(it) == avoidBest },
                )
            } else {
                null
            }
        } else {
            null
        }

        return QuietAdvice(
            recommended = recommended,
            totalWaterings = done + best.total,
            quietWaterings = best.quiet,
            firstQuietNumber = firstQuiet?.first ?: 0,
            firstQuietRange = firstQuiet?.second,
            alternative = alternative,
            schedule = minimum.schedule(candidates, best),
        )
    }

    /** Groups consecutive grid points that pass [keep] into ranges. */
    private fun ranges(candidates: List<Instant>, keep: (Instant) -> Boolean): List<TimeRange> {
        val out = mutableListOf<TimeRange>()
        var start: Instant? = null
        var previous: Instant? = null
        for (t in candidates) {
            if (keep(t)) {
                if (start == null) start = t
                previous = t
            } else if (start != null) {
                out += TimeRange(start, previous!!)
                start = null
            }
        }
        if (start != null) out += TimeRange(start, previous!!)
        return out
    }

    private enum class Goal(val comparator: Comparator<Cost>) {
        /** Fewest waterings first; among those, fewest in quiet hours. */
        MIN_WATERINGS(compareBy<Cost>({ it.total }, { it.quiet })),

        /** Fewest waterings in quiet hours first; among those, fewest waterings. */
        AVOID_QUIET(compareBy<Cost>({ it.quiet }, { it.total })),
    }

    /** Waterings still to do ([total]) and how many of them fall in quiet hours ([quiet]). */
    private data class Cost(val quiet: Int, val total: Int)

    private class Solver(
        private val group: BerryGroup,
        private val ripeAt: Instant,
        private val quiet: QuietHours,
        private val zone: ZoneId,
        private val goal: Goal,
    ) {
        private val memo = HashMap<Instant, Cost>()

        /** Cost of watering at [t] (counting this watering) and then following the best plan. */
        fun costIfWateredAt(t: Instant): Cost {
            val rest = costAfter(t)
            return Cost(rest.quiet + if (quiet.contains(t, zone)) 1 else 0, rest.total + 1)
        }

        /** Best cost of the waterings needed after one at [t]. */
        private fun costAfter(t: Instant): Cost {
            if (t + group.limit >= ripeAt) return Cost(0, 0)
            memo[t]?.let { return it }
            var best: Cost? = null
            var next = t + BerryConfig.WATERLOG_PERIOD
            val deadline = t + group.limit
            while (next <= deadline) {
                val cost = costIfWateredAt(next)
                if (best == null || goal.comparator.compare(cost, best) < 0) best = cost
                next += STEP
            }
            return requireNotNull(best).also { memo[t] = it }
        }

        /** Best next times after [t]. */
        private fun bestAfter(t: Instant): Pair<Cost, List<Instant>> {
            val options = buildList {
                var next = t + BerryConfig.WATERLOG_PERIOD
                while (next <= t + group.limit) {
                    add(next)
                    next += STEP
                }
            }
            val best = options.minOfWith(goal.comparator) { costIfWateredAt(it) }
            return best to options.filter { costIfWateredAt(it) == best }
        }

        /**
         * The upcoming waterings of one optimal plan: for each one, the span of optimal times
         * assuming the previous one is done at its latest optimal time outside the quiet hours.
         * Only the first is exact; the rest are an estimate that is recalculated after watering.
         */
        fun schedule(candidates: List<Instant>, best: Cost): List<TimeRange> {
            val out = mutableListOf<TimeRange>()
            var options = candidates.filter { costIfWateredAt(it) == best }
            while (options.isNotEmpty()) {
                out += TimeRange(options.first(), options.last())
                val chosen = options.filter { !quiet.contains(it, zone) }.ifEmpty { options }.last()
                if (chosen + group.limit >= ripeAt) break
                options = bestAfter(chosen).second
            }
            return out
        }

        /**
         * Follows one optimal plan (preferring times outside quiet hours, and the latest of
         * those) and returns the first watering that has to be in quiet hours: its number
         * and the range of optimal times for it.
         */
        fun firstQuietStep(candidates: List<Instant>, best: Cost, firstNumber: Int): Pair<Int, TimeRange>? {
            if (best.quiet == 0) return null
            var options = candidates.filter { costIfWateredAt(it) == best }
            var number = firstNumber
            while (options.isNotEmpty()) {
                val outside = options.filter { !quiet.contains(it, zone) }
                if (outside.isEmpty()) return number to TimeRange(options.first(), options.last())
                val chosen = outside.last()
                if (chosen + group.limit >= ripeAt) return null
                options = bestAfter(chosen).second
                number++
            }
            return null
        }
    }
}

/**
 * Advice for the next watering, taking the quiet hours into account.
 *
 * @property recommended times for the next watering that keep the minimum number of waterings
 *   and put as few of them as possible in the quiet hours. Usually one range.
 * @property totalWaterings total of the plan (done + still needed): always the minimum.
 * @property quietWaterings waterings that fall in the quiet hours however you water. 0 = none.
 * @property firstQuietNumber number of the first of those ("riego 2 de 3"), 0 if none.
 * @property firstQuietRange when that watering will be (inside the quiet hours).
 * @property alternative a plan with extra waterings and none in the quiet hours, if one exists
 *   (only when the plan keeps the minimum).
 * @property extraWaterings waterings above the minimum, when the plan follows "no madrugar".
 * @property avoidedQuietWaterings night waterings that those extra waterings avoid.
 * @property schedule upcoming waterings of the plan, first one exact, the rest estimated.
 */
data class QuietAdvice(
    val recommended: List<TimeRange>,
    val totalWaterings: Int,
    val quietWaterings: Int,
    val firstQuietNumber: Int,
    val firstQuietRange: TimeRange?,
    val alternative: QuietAlternative?,
    val extraWaterings: Int = 0,
    val avoidedQuietWaterings: Int = 0,
    val schedule: List<TimeRange> = emptyList(),
)

/** "Si prefieres no levantarte: riega entre … y harás 1 riego más." */
data class QuietAlternative(val extraWaterings: Int, val recommended: List<TimeRange>)
