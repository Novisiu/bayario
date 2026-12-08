package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime
import java.time.ZoneOffset

class AlertPlannerQuietTest {

    private val utc = ZoneOffset.UTC
    private val night = QuietHours(LocalTime.of(0, 0), LocalTime.of(8, 0))
    private val longNight = QuietHours(LocalTime.of(22, 0), LocalTime.of(9, 0))

    private fun alerts(planting: Planting, quiet: QuietHours) =
        AlertPlanner.alertsFor(planting, warningMinutes = 30, quiet = quiet, zone = utc)

    @Test
    fun `watering alerts follow the times that avoid the night`() {
        // 44 h planted sat 10:00: best first watering 17:00–18:00 (see QuietPlannerTest).
        val list = alerts(Planting("h44", T0), night)
        val opens = list.first { it.type == AlertType.WINDOW_OPENS }
        val last = list.first { it.type == AlertType.LAST_CHANCE }
        assertEquals(at(7), opens.at)
        assertEquals(at(7, 30), last.at)
        assertEquals(at(8), last.deadline)
        assertFalse(last.adjustedForQuiet)
        assertFalse(last.duringQuietHours)
    }

    @Test
    fun `ripe during the night is announced at wake-up time`() {
        // 44 h planted sat 10:00 ripens mon 06:00 (night); lossless until 13:00.
        val ripe = alerts(Planting("h44", T0), night).first { it.type == AlertType.RIPE }
        assertEquals(at(46), ripe.at) // mon 08:00
        assertTrue(ripe.adjustedForQuiet)
        assertFalse(ripe.duringQuietHours)
    }

    @Test
    fun `last call that would fall at night comes before going to sleep`() {
        // 16 h planted sat 06:00 (T0 - 4 h): ripe 22:00, lossless until sun 05:00.
        val planting = Planting("h16", T0.minusSeconds(4 * 3600))
        val lastCall = alerts(planting, night).first { it.type == AlertType.LAST_CALL }
        assertEquals(at(13, 30), lastCall.at) // sat 23:30, 30 min before the night
        assertTrue(lastCall.adjustedForQuiet)
    }

    @Test
    fun `an unavoidable night watering still rings and offers the alternative before sleeping`() {
        // 67 h with quiet hours 22:00–09:00, watered sat 18:00 and sun 09:00: the 3rd window
        // is sun 23:00–00:00, all of it inside the quiet hours (see QuietPlannerTest).
        val planting = Planting("h67", T0, listOf(at(8), at(23)))
        val list = alerts(planting, longNight)
        val last = list.first { it.type == AlertType.LAST_CHANCE }
        assertTrue(last.duringQuietHours)
        val beforeSleep = list.first { it.type == AlertType.BEFORE_SLEEP }
        assertTrue(beforeSleep.extraWaterings > 0)
        assertFalse(longNight.contains(beforeSleep.deadline!!, utc))
        assertTrue(beforeSleep.at < last.at)
    }

    @Test
    fun `without quiet hours nothing changes`() {
        val planting = Planting("h44", T0)
        assertEquals(AlertPlanner.alertsFor(planting, 30), AlertPlanner.alertsFor(planting, 30, quiet = null))
        assertEquals(
            AlertPlanner.alertsFor(planting, 30),
            AlertPlanner.alertsFor(planting, 30, QuietHours(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT), utc),
        )
    }
}
