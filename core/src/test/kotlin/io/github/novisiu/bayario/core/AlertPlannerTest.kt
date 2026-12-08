package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.at
import io.github.novisiu.bayario.core.TestTime.planting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertPlannerTest {

    private fun summary(alerts: List<Alert>) = alerts.map { it.type to it.at }

    @Test
    fun `44 h at planting - window opens, last chance, ripe and last call`() {
        val alerts = AlertPlanner.alertsFor(planting("h44"), warningMinutes = 30)
        assertEquals(
            listOf(
                AlertType.WINDOW_OPENS to at(0),
                AlertType.LAST_CHANCE to at(7, 30),
                AlertType.RIPE to at(44),
                AlertType.LAST_CALL to at(50),
            ),
            summary(alerts),
        )
        val window = alerts.first { it.type == AlertType.LAST_CHANCE }
        assertEquals(1, window.wateringNumber)
        assertEquals(3, window.wateringTotal)
        assertEquals(at(51), alerts.first { it.type == AlertType.RIPE }.harvestUntil)
    }

    @Test
    fun `after a watering only the next window gets alerts`() {
        // 44 h watered at +8: next window +14 to +23.
        val alerts = AlertPlanner.alertsFor(planting("h44", 8), warningMinutes = 30)
        assertEquals(at(14), alerts.first { it.type == AlertType.WINDOW_OPENS }.at)
        assertEquals(at(22, 30), alerts.first { it.type == AlertType.LAST_CHANCE }.at)
        assertEquals(2, alerts.first { it.type == AlertType.LAST_CHANCE }.wateringNumber)
        assertEquals(1, alerts.count { it.type == AlertType.LAST_CHANCE })
    }

    @Test
    fun `a window shorter than the warning gets a single alert when it opens`() {
        // 67 h: window +7 to +8. A 90 min warning would fall before +7.
        val alerts = AlertPlanner.alertsFor(planting("h67"), warningMinutes = 90)
        assertEquals(listOf(AlertType.LAST_CHANCE to at(7)), summary(alerts).filter { it.first != AlertType.RIPE && it.first != AlertType.LAST_CALL })
    }

    @Test
    fun `no watering alerts when the plan is complete`() {
        val alerts = AlertPlanner.alertsFor(planting("h16", 5))
        assertEquals(listOf(AlertType.RIPE to at(16), AlertType.LAST_CALL to at(22)), summary(alerts))
    }

    @Test
    fun `upcoming keeps only future alerts of every section, soonest first`() {
        val plantings = listOf(planting("h44"), planting("h16", 5))
        val upcoming = AlertPlanner.upcoming(plantings, now = at(1), warningMinutes = 30)
        assertEquals(AlertType.LAST_CHANCE, upcoming.first().type)
        assertEquals("h44", upcoming.first().groupId)
        assertTrue(upcoming.all { it.at > at(1) })
        assertEquals(upcoming.sortedBy { it.at }, upcoming)
    }
}
