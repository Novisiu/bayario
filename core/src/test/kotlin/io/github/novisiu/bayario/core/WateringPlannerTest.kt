package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import io.github.novisiu.bayario.core.TestTime.planting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WateringPlannerTest {

    private fun group(id: String) = BerryConfig.group(id)

    private fun assertWindow(window: WateringWindow?, opensAtHour: Long, deadlineHour: Long) {
        requireNotNull(window) { "expected a watering window" }
        assertEquals("opensAt", at(opensAtHour), window.opensAt)
        assertEquals("deadline", at(deadlineHour), window.deadline)
    }

    // ---- Required tests ----------------------------------------------------------------

    @Test
    fun `minimum waterings are 1, 2, 3, 3 and 4 for 16, 20, 42, 44 and 67 h`() {
        val expected = mapOf("h16" to 1, "h20" to 2, "h42" to 3, "h44" to 3, "h67" to 4)
        expected.forEach { (id, n) ->
            assertEquals("group $id", n, WateringPlanner.minimumWaterings(group(id)))
        }
    }

    @Test
    fun `16 h - the only watering goes between +4 h and +7 h after planting`() {
        val plan = WateringPlanner.plan(planting("h16"))

        assertEquals(1, plan.upcoming.size)
        assertWindow(plan.nextWindow, opensAtHour = 4, deadlineHour = 7)
        assertEquals(1, plan.nextWindow!!.number)
        assertEquals(1, plan.nextWindow!!.total)
    }

    @Test
    fun `44 h - waterings at +8, +23 and +38 ripen at +44 and harvest without loss until +51`() {
        var current = planting("h44")
        val expectedRemaining = listOf(2, 1, 0)

        listOf(8L, 23L, 38L).forEachIndexed { index, hour ->
            val window = WateringPlanner.plan(current).nextWindow!!
            assertTrue("watering at +$hour h opens on time", window.opensAt <= at(hour))
            assertTrue("watering at +$hour h is before the deadline", at(hour) <= window.deadline)
            assertEquals(index + 1, window.number)
            assertEquals(3, window.total)

            current = current.withWatering(at(hour))
            assertEquals(expectedRemaining[index], WateringPlanner.plan(current).remainingWaterings)
        }

        val plan = WateringPlanner.plan(current)
        assertEquals(at(44), plan.ripeAt)
        assertEquals(at(51), plan.losslessUntil)
        assertEquals(at(52), plan.witherAt)
        assertEquals(at(53), plan.coveredUntil)
        assertFalse(plan.needsMoreWater)
        assertNull(plan.nextWindow)
        assertEquals(0, plan.missedDeadlines)
        assertEquals(0, plan.waterloggings)
    }

    @Test
    fun `67 h - first window is +7 to +8 and after watering at +8 the second is +22 to +23`() {
        val atPlanting = WateringPlanner.plan(planting("h67"))
        assertWindow(atPlanting.nextWindow, opensAtHour = 7, deadlineHour = 8)

        val afterFirst = WateringPlanner.plan(planting("h67", 8))
        assertEquals(3, afterFirst.remainingWaterings)
        assertWindow(afterFirst.nextWindow, opensAtHour = 22, deadlineHour = 23)
        assertEquals(2, afterFirst.nextWindow!!.number)
        assertEquals(4, afterFirst.nextWindow!!.total)
    }

    // ---- Full plans at planting time -----------------------------------------------------

    @Test
    fun `44 h - projected plan at planting`() {
        val windows = WateringPlanner.plan(planting("h44")).upcoming
        assertEquals(3, windows.size)
        assertWindow(windows[0], 0, 8)
        assertWindow(windows[1], 14, 23)
        assertWindow(windows[2], 29, 38)
        assertFalse(windows[0].isProjected)
        assertTrue(windows[1].isProjected)
        assertTrue(windows[2].isProjected)
    }

    @Test
    fun `42 h - projected plan at planting`() {
        val windows = WateringPlanner.plan(planting("h42")).upcoming
        assertEquals(3, windows.size)
        assertWindow(windows[0], 0, 8)
        assertWindow(windows[1], 12, 23)
        assertWindow(windows[2], 27, 38)
    }

    @Test
    fun `67 h - projected plan at planting`() {
        val windows = WateringPlanner.plan(planting("h67")).upcoming
        assertEquals(4, windows.size)
        assertWindow(windows[0], 7, 8)
        assertWindow(windows[1], 22, 23)
        assertWindow(windows[2], 37, 38)
        assertWindow(windows[3], 52, 53)
    }

    @Test
    fun `20 h - projected plan at planting`() {
        val windows = WateringPlanner.plan(planting("h20")).upcoming
        assertEquals(2, windows.size)
        assertWindow(windows[0], 0, 7)
        assertWindow(windows[1], 10, 19)
    }

    // ---- Recalculation after real waterings -----------------------------------------------

    @Test
    fun `20 h - after watering at +7 the 3 h waterlog gap sets the opening`() {
        // earliest = max(+7 + 3 h, +20 - 1 x 12 h) = max(+10, +8) = +10
        val plan = WateringPlanner.plan(planting("h20", 7))
        assertEquals(1, plan.remainingWaterings)
        assertWindow(plan.nextWindow, opensAtHour = 10, deadlineHour = 19)
        assertEquals(2, plan.nextWindow!!.number)
        assertEquals(2, plan.totalWaterings)
    }

    @Test
    fun `watering earlier than the window adds waterings to the plan`() {
        // 67 h watered at +2 h: remaining = ceil((67 - 17) / 15) = 4, so 5 in total.
        val plan = WateringPlanner.plan(planting("h67", 2))
        assertEquals(4, plan.remainingWaterings)
        assertEquals(5, plan.totalWaterings)
        assertWindow(plan.nextWindow, opensAtHour = 7, deadlineHour = 17)
    }

    @Test
    fun `16 h - a watering inside the window finishes the plan`() {
        val plan = WateringPlanner.plan(planting("h16", 5))
        assertEquals(0, plan.remainingWaterings)
        assertEquals(1, plan.totalWaterings)
        assertFalse(plan.needsMoreWater)
        assertEquals(at(17), plan.coveredUntil)
    }

    @Test
    fun `remaining waterings follow max(0, ceil((P + G - (t + L)) div L))`() {
        val g44 = group("h44")
        assertEquals(2, WateringPlanner.remainingAfterWatering(g44, T0, at(8)))
        assertEquals(1, WateringPlanner.remainingAfterWatering(g44, T0, at(23)))
        assertEquals(0, WateringPlanner.remainingAfterWatering(g44, T0, at(38)))
        assertEquals(0, WateringPlanner.remainingAfterWatering(g44, T0, at(43)))
        // Exactly covering ripeness (t + L = P + G) needs nothing more.
        assertEquals(0, WateringPlanner.remainingAfterWatering(g44, T0, at(29)))
        // One minute short of covering it needs one more.
        assertEquals(1, WateringPlanner.remainingAfterWatering(g44, T0, at(28, 59)))
    }

    // ---- History bookkeeping ---------------------------------------------------------------

    @Test
    fun `a watering after the soil ran dry counts as a missed deadline`() {
        assertEquals(1, WateringPlanner.plan(planting("h16", 8)).missedDeadlines)
        assertEquals(0, WateringPlanner.plan(planting("h16", 7)).missedDeadlines)
    }

    @Test
    fun `a watering less than 3 h after the previous one counts as a waterlogging`() {
        assertEquals(1, WateringPlanner.plan(planting("h44", 8, 10)).waterloggings)
        assertEquals(0, WateringPlanner.plan(planting("h44", 8, 11)).waterloggings)
    }
}
