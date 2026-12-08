package io.github.novisiu.bayario.core

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Daily period in which the user prefers NOT to water (usually while sleeping).
 * It may cross midnight: 23:00–07:30 means from 23:00 until 07:30 the next morning.
 * [start] is included and [end] is not. When start == end there are no quiet hours.
 */
data class QuietHours(val start: LocalTime, val end: LocalTime) {

    val isEmpty: Boolean get() = start == end

    fun contains(instant: Instant, zone: ZoneId): Boolean {
        if (isEmpty) return false
        val time = instant.atZone(zone).toLocalTime()
        return if (start < end) {
            time >= start && time < end
        } else {
            time >= start || time < end
        }
    }

    /** First moment at or after [instant] that is outside the quiet hours. */
    fun endAfter(instant: Instant, zone: ZoneId): Instant {
        if (!contains(instant, zone)) return instant
        val now = instant.atZone(zone)
        var candidate = now.with(end).withSecond(0).withNano(0)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        return candidate.toInstant()
    }

    /** Most recent moment the quiet hours started, at or before [instant]. */
    fun startBefore(instant: Instant, zone: ZoneId): Instant {
        val now = instant.atZone(zone)
        var candidate = now.with(start).withSecond(0).withNano(0)
        if (candidate.isAfter(now)) candidate = candidate.minusDays(1)
        return candidate.toInstant()
    }
}

/** A span of time, both ends included: "entre 17:00 y 18:00". */
data class TimeRange(val from: Instant, val to: Instant) {
    init {
        require(from <= to) { "from must not be after to" }
    }
}
