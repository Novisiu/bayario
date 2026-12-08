package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant

/** Shared helpers so tests read in "+N h" offsets from a fixed planting time. */
internal object TestTime {
    val T0: Instant = Instant.parse("2026-12-05T10:00:00Z")

    /** T0 plus [hours] hours and [minutes] minutes. */
    fun at(hours: Long, minutes: Long = 0): Instant =
        T0 + Duration.ofHours(hours) + Duration.ofMinutes(minutes)

    fun hours(h: Long): Duration = Duration.ofHours(h)

    fun planting(groupId: String, vararg wateringHours: Long): Planting =
        Planting(groupId, T0, wateringHours.map { at(it) })
}
