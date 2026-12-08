package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneOffset

/** Setting "Regar más veces para no madrugar" (a real case: 67 h planted at 21:50). */
class PreferSleepTest {

    private val utc = ZoneOffset.UTC
    private val night = QuietHours(LocalTime.MIDNIGHT, LocalTime.of(8, 0))

    // T0 is sat 10:00 UTC, so +11h50 is sat 21:50.
    private val plantedAt = at(11, 50)
    private val planting = Planting("h67", plantedAt)

    @Test
    fun `without the setting the minimum plan waters twice at night and offers the alternative`() {
        val advice = QuietPlanner.advise(planting, night, utc, from = plantedAt)!!
        assertEquals(4, advice.totalWaterings)
        assertEquals(2, advice.quietWaterings)
        assertEquals(listOf(TimeRange(at(18, 50), at(19, 50))), advice.recommended) // sun 04:50–05:50
        assertEquals(2, advice.alternative!!.extraWaterings)
    }

    @Test
    fun `with the setting the plan waters before sleeping and never at night`() {
        val advice = QuietPlanner.advise(planting, night, utc, from = plantedAt, preferSleep = true)!!
        assertEquals(listOf(TimeRange(at(11, 50), at(13, 55))), advice.recommended) // sat 21:50–23:55
        assertEquals(6, advice.totalWaterings)
        assertEquals(0, advice.quietWaterings)
        assertEquals(2, advice.extraWaterings)
        assertEquals(2, advice.avoidedQuietWaterings)
        assertNull(advice.alternative)
        assertEquals(6, advice.schedule.size)
        assertTrue(advice.schedule.none { night.contains(it.to, utc) })
    }

    @Test
    fun `following the no-night plan to the end`() {
        var current = planting
        while (true) {
            val advice = QuietPlanner.advise(current, night, utc, preferSleep = true) ?: break
            current = current.withWatering(advice.recommended.last().to)
        }
        assertEquals(6, current.waterings.size)
        assertEquals(0, current.waterings.count { night.contains(it, utc) })
        val plan = WateringPlanner.plan(current)
        assertFalse(plan.needsMoreWater)
        assertEquals(0, plan.missedDeadlines)
        assertEquals(0, plan.waterloggings)
    }

    @Test
    fun `the setting changes nothing when the minimum plan already avoids the night`() {
        val p = Planting("h44", T0)
        assertEquals(
            QuietPlanner.advise(p, night, utc),
            QuietPlanner.advise(p, night, utc, preferSleep = true),
        )
    }

    @Test
    fun `the card follows the recommended times`() {
        val advice = QuietPlanner.advise(planting, night, utc, from = at(12), preferSleep = true)!!
        val waterNow = SectionEvaluator.evaluate("h67", planting, at(12), 30, advice)
        assertEquals(SectionStatus.WATER_NOW, waterNow.status)
        assertEquals(6, waterNow.nextWindow!!.total)
        assertEquals(at(13, 55), waterNow.nextWindow!!.deadline)
        assertTrue(waterNow.deadlineSetByQuiet)

        val late = QuietPlanner.advise(planting, night, utc, from = at(13, 30), preferSleep = true)!!
        assertEquals(SectionStatus.URGENT, SectionEvaluator.evaluate("h67", planting, at(13, 30), 30, late).status)
        assertFalse(SectionEvaluator.evaluate("h67", planting, at(13, 30), 30, late).isOverdue)
    }

    @Test
    fun `a narrowed window keeps the card growing until the recommended time`() {
        // 44 h planted sat 10:00: the plan allows 10:00–18:00, the night advice says 17:00–18:00.
        val p = Planting("h44", T0)
        val advice = QuietPlanner.advise(p, night, utc, from = at(2))
        assertEquals(SectionStatus.WATER_NOW, SectionEvaluator.evaluate("h44", p, at(2)).status)
        assertEquals(SectionStatus.GROWING, SectionEvaluator.evaluate("h44", p, at(2), 30, advice).status)
    }

    @Test
    fun `alarms follow the no-night plan`() {
        val alerts = AlertPlanner.alertsFor(planting, 30, night, utc, preferSleep = true)
        val last = alerts.first { it.type == AlertType.LAST_CHANCE }
        assertEquals(at(13, 25), last.at) // sat 23:25
        assertTrue(last.adjustedForQuiet)
        assertFalse(last.duringQuietHours)
        assertEquals(6, last.wateringTotal)
        assertTrue(alerts.none { it.type == AlertType.BEFORE_SLEEP })
    }
}
