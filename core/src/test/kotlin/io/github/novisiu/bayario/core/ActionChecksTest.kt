package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import io.github.novisiu.bayario.core.TestTime.planting
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionChecksTest {

    private fun rejected(reason: WateringRejection) = WateringCheck.Rejected(reason)
    private fun accepted(vararg warnings: WateringWarning) = WateringCheck.Accepted(warnings.toSet())

    // ---- "Acabo de regar" -----------------------------------------------------------------

    @Test
    fun `watering with nothing planted is rejected`() {
        assertEquals(rejected(WateringRejection.NOTHING_PLANTED), ActionChecks.checkWatering(null, T0, T0))
    }

    @Test
    fun `watering ripe berries is rejected`() {
        assertEquals(
            rejected(WateringRejection.ALREADY_RIPE),
            ActionChecks.checkWatering(planting("h16", 5), at(16), at(16)),
        )
    }

    @Test
    fun `watering times must be between the last event and now`() {
        val p = planting("h44", 8)
        assertEquals(rejected(WateringRejection.IN_THE_FUTURE), ActionChecks.checkWatering(p, at(13), at(12)))
        assertEquals(rejected(WateringRejection.NOT_AFTER_LAST_WATERING), ActionChecks.checkWatering(p, at(8), at(12)))
        assertEquals(rejected(WateringRejection.NOT_AFTER_LAST_WATERING), ActionChecks.checkWatering(p, at(7), at(12)))

        val fresh = planting("h44")
        assertEquals(
            rejected(WateringRejection.BEFORE_PLANTING),
            ActionChecks.checkWatering(fresh, T0.minusSeconds(60), at(1)),
        )
    }

    @Test
    fun `watering on time has no warnings`() {
        assertEquals(accepted(), ActionChecks.checkWatering(planting("h16"), at(5), at(5)))
        // Exactly at the deadline is still on time.
        assertEquals(accepted(), ActionChecks.checkWatering(planting("h16"), at(7), at(7)))
    }

    @Test
    fun `watering within 3 h of the previous one warns about waterlogging`() {
        // 20 h watered at +7: the next window opens at +10 only because of the 3 h gap.
        // Watering at +9:59 still finishes the plan (covered until +21:59 > +20).
        val p = planting("h20", 7)
        assertEquals(accepted(WateringWarning.WATERLOGGING), ActionChecks.checkWatering(p, at(9, 59), at(10)))
        assertEquals(accepted(), ActionChecks.checkWatering(p, at(10), at(10)))
    }

    @Test
    fun `waterlogging and too early can happen together`() {
        // 44 h watered at +8: next window +14 to +23. At +10:59 it waterlogs and adds a watering.
        assertEquals(
            WateringCheck.Accepted(setOf(WateringWarning.WATERLOGGING, WateringWarning.TOO_EARLY), extraWaterings = 1),
            ActionChecks.checkWatering(planting("h44", 8), at(10, 59), at(11)),
        )
    }

    @Test
    fun `watering after the deadline warns about lost yield`() {
        assertEquals(
            accepted(WateringWarning.DEADLINE_MISSED),
            ActionChecks.checkWatering(planting("h16"), at(7, 1), at(7, 1)),
        )
    }

    @Test
    fun `watering when the coverage already reaches ripeness says it is not needed`() {
        // 16 h watered at +5: covered until +17, ripens at +16.
        assertEquals(
            accepted(WateringWarning.NO_MORE_NEEDED),
            ActionChecks.checkWatering(planting("h16", 5), at(9), at(9)),
        )
    }

    @Test
    fun `watering before the window opens warns that the plan gets longer`() {
        // 67 h: window +7 to +8. Watering at +2 h takes the plan from 4 to 5 waterings.
        assertEquals(
            WateringCheck.Accepted(setOf(WateringWarning.TOO_EARLY), extraWaterings = 1),
            ActionChecks.checkWatering(planting("h67"), at(2), at(2)),
        )
        // 16 h: window +4 to +7. Watering at +3 h needs a second watering.
        assertEquals(
            WateringCheck.Accepted(setOf(WateringWarning.TOO_EARLY), extraWaterings = 1),
            ActionChecks.checkWatering(planting("h16"), at(3), at(3)),
        )
        // Right when the window opens it is fine.
        assertEquals(accepted(), ActionChecks.checkWatering(planting("h67"), at(7), at(7)))
    }

    // ---- "Acabo de plantar" ---------------------------------------------------------------

    @Test
    fun `planting in the future is rejected`() {
        assertEquals(PlantingCheck.RejectedInTheFuture, ActionChecks.checkPlanting(null, at(2), at(1)))
    }

    @Test
    fun `planting over an active planting asks to confirm`() {
        assertEquals(PlantingCheck.Accepted(false), ActionChecks.checkPlanting(null, at(0), at(0)))
        assertEquals(PlantingCheck.Accepted(true), ActionChecks.checkPlanting(planting("h16"), at(10), at(10)))
        // Withered at +24: nothing left to lose.
        assertEquals(PlantingCheck.Accepted(false), ActionChecks.checkPlanting(planting("h16"), at(24), at(24)))
    }
}
