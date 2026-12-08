package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant

/** Small time helpers shared by the planner. Kept internal to the module. */
internal object TimeMath {

    /**
     * ceil(dividend / divisor) for durations, exact to the millisecond.
     * Works for negative dividends too (ceil(-0.6) = 0), which the planner relies on.
     */
    fun ceilDiv(dividend: Duration, divisor: Duration): Long {
        val divisorMillis = divisor.toMillis()
        require(divisorMillis > 0) { "divisor must be positive" }
        return -Math.floorDiv(-dividend.toMillis(), divisorMillis)
    }

    fun max(a: Instant, b: Instant): Instant = if (a >= b) a else b

    /** Fraction of [total] that [part] represents, as a Double. */
    fun ratio(part: Duration, total: Duration): Double =
        part.toMillis().toDouble() / total.toMillis().toDouble()
}
