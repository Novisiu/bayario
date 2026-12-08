package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneOffset

class QuietPlannerTest {

    // T0 is sat 5 dec 10:00 UTC; tests use UTC so "+N h" maps to clock times directly.
    private val utc = ZoneOffset.UTC
    private val night = QuietHours(LocalTime.of(0, 0), LocalTime.of(8, 0))
    private val longNight = QuietHours(LocalTime.of(22, 0), LocalTime.of(9, 0))

    /**
     * Follows the advice like a user would (always the latest recommended time) until no
     * more waterings are needed. Returns every watering time.
     */
    private fun follow(start: Planting, quiet: QuietHours, alternative: Boolean = false): List<java.time.Instant> {
        var planting = start
        while (true) {
            val advice = QuietPlanner.advise(planting, quiet, utc) ?: return planting.waterings
            // Once the alternative has been taken, the new plan no longer needs one.
            val ranges = if (alternative) advice.alternative?.recommended ?: advice.recommended else advice.recommended
            planting = planting.withWatering(ranges.last().to)
        }
    }

    @Test
    fun `44 h planted at 10h00 - water between 17h00 and 18h00 to never get up`() {
        // Watering at 18:00 puts the 2nd window at 00:00–09:00: only 08:00–09:00 is outside the night.
        // Watering before 17:00 would end that window before 08:00.
        val advice = QuietPlanner.advise(Planting("h44", T0), night, utc)!!
        assertEquals(listOf(TimeRange(at(7), at(8))), advice.recommended)
        assertEquals(0, advice.quietWaterings)
        assertEquals(3, advice.totalWaterings)
        assertNull(advice.alternative)
    }

    @Test
    fun `following the advice never waters at night and keeps the minimum`() {
        BerryConfig.groups.forEach { group ->
            (0L until 24L).forEach { hour ->
                val planting = Planting(group.id, T0.plusSeconds(hour * 3600))
                val advice = QuietPlanner.advise(planting, night, utc)!!
                val waterings = follow(planting, night)
                assertEquals("${group.id} planted +$hour h", WateringPlanner.minimumWaterings(group), waterings.size)
                assertEquals(
                    "${group.id} planted +$hour h: night waterings",
                    advice.quietWaterings,
                    waterings.count { night.contains(it, utc) },
                )
                // The final plan is valid: every watering within its limit, ripe covered.
                assertEquals(0, WateringPlanner.plan(Planting(group.id, planting.plantedAt, waterings)).missedDeadlines)
                assertFalse(WateringPlanner.plan(Planting(group.id, planting.plantedAt, waterings)).needsMoreWater)
            }
        }
    }

    @Test
    fun `the plan always keeps the minimum number of waterings`() {
        listOf(night, longNight).forEach { quiet ->
            BerryConfig.groups.forEach { group ->
                (0L until 24L step 3).forEach { hour ->
                    val planting = Planting(group.id, T0.plusSeconds(hour * 3600))
                    val advice = QuietPlanner.advise(planting, quiet, utc)!!
                    assertEquals(WateringPlanner.minimumWaterings(group), advice.totalWaterings)
                }
            }
        }
    }

    @Test
    fun `a long night that cannot be avoided is reported with an alternative`() {
        // 67 h planted at 10:00 with quiet hours 22:00–09:00. Watering 1 at 18:00 lets
        // watering 2 be at 09:00 sharp (the end is not quiet), but then the 3rd window is
        // 23:00–00:00, all of it inside the quiet hours.
        val planting = Planting("h67", T0)
        val advice = QuietPlanner.advise(planting, longNight, utc)!!
        assertTrue(advice.quietWaterings > 0)
        assertEquals(3, advice.firstQuietNumber)
        val range = assertNotNull(advice.firstQuietRange).let { advice.firstQuietRange!! }
        assertTrue(longNight.contains(range.from, utc))

        val alternative = assertNotNull(advice.alternative).let { advice.alternative!! }
        assertTrue(alternative.extraWaterings > 0)
        val waterings = follow(planting, longNight, alternative = true)
        assertEquals(0, waterings.count { longNight.contains(it, utc) })
        assertEquals(WateringPlanner.minimumWaterings(planting.group) + alternative.extraWaterings, waterings.size)
        assertFalse(WateringPlanner.plan(Planting("h67", T0, waterings)).needsMoreWater)
    }

    @Test
    fun `no advice when nothing is left to water or the deadline has passed`() {
        assertNull(QuietPlanner.advise(Planting("h16", T0, listOf(at(5))), night, utc))
        assertNull(QuietPlanner.advise(Planting("h16", T0), night, utc, from = at(8)))
    }

    @Test
    fun `advice only offers times from now on`() {
        val advice = QuietPlanner.advise(Planting("h44", T0), night, utc, from = at(7, 30))!!
        assertEquals(listOf(TimeRange(at(7, 30), at(8))), advice.recommended)
    }
}
