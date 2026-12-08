package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.at
import io.github.novisiu.bayario.core.TestTime.planting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class SectionEvaluatorTest {

    private fun status(p: Planting, hours: Long, minutes: Long = 0, warningMinutes: Int = 30) =
        SectionEvaluator.evaluate(p.groupId, p, at(hours, minutes), warningMinutes)

    @Test
    fun `an empty section is EMPTY`() {
        val snapshot = SectionEvaluator.evaluate("h44", null, at(0))
        assertEquals(SectionStatus.EMPTY, snapshot.status)
        assertNull(snapshot.plan)
        assertNull(snapshot.timeToRipe)
        assertEquals(0, snapshot.filledDrops)
    }

    @Test
    fun `16 h - growing, window open, urgent and overdue`() {
        val p = planting("h16")
        assertEquals(SectionStatus.GROWING, status(p, 0).status)
        assertEquals(SectionStatus.GROWING, status(p, 3, 59).status)
        assertEquals(SectionStatus.WATER_NOW, status(p, 4).status)
        assertEquals(SectionStatus.WATER_NOW, status(p, 6, 29).status)
        assertEquals(SectionStatus.URGENT, status(p, 6, 30).status)
        assertFalse(status(p, 7).isOverdue)

        val late = status(p, 7, 1)
        assertEquals(SectionStatus.URGENT, late.status)
        assertTrue(late.isOverdue)
        assertTrue(late.yieldLossLikely)
    }

    @Test
    fun `16 h - after its only watering it keeps growing without more waterings`() {
        val p = planting("h16", 5)
        val snapshot = status(p, 6)
        assertEquals(SectionStatus.GROWING, snapshot.status)
        assertFalse(snapshot.plan!!.needsMoreWater)
        assertFalse(snapshot.yieldLossLikely)
        assertEquals(5, snapshot.filledDrops)
    }

    @Test
    fun `16 h - harvest states from ripening to withering`() {
        val p = planting("h16", 5)
        val ripe = status(p, 16)
        assertEquals(SectionStatus.READY, ripe.status)
        assertEquals(Duration.ZERO, ripe.timeToRipe)

        assertEquals(SectionStatus.READY, status(p, 21, 59).status)

        val lastHour = status(p, 22)
        assertEquals(SectionStatus.LAST_HOUR, lastHour.status)
        assertFalse(lastHour.isLosingYield)

        val losing = status(p, 23)
        assertEquals(SectionStatus.LAST_HOUR, losing.status)
        assertTrue(losing.isLosingYield)

        assertEquals(SectionStatus.WITHERED, status(p, 24).status)
    }

    @Test
    fun `44 h - required scenario stays lossless until +51 h`() {
        val p = planting("h44", 8, 23, 38)
        assertEquals(SectionStatus.READY, status(p, 44).status)
        assertEquals(SectionStatus.LAST_HOUR, status(p, 50).status)
        assertFalse(status(p, 50, 59).isLosingYield)
        assertTrue(status(p, 51).isLosingYield)
        assertEquals(SectionStatus.WITHERED, status(p, 52).status)
        assertFalse(status(p, 44).yieldLossLikely)
    }

    @Test
    fun `never urgent before the window opens`() {
        // 67 h: window +7 to +8. With a 90 min warning, urgency must wait for +7.
        val p = planting("h67")
        assertEquals(SectionStatus.GROWING, status(p, 6, 45, warningMinutes = 90).status)
        assertEquals(SectionStatus.URGENT, status(p, 7, warningMinutes = 90).status)
    }

    @Test
    fun `countdown until ripe`() {
        // Planted at T0, 18 minutes later: "Faltan 15 h 42 min".
        val snapshot = status(planting("h16"), 0, 18)
        assertEquals(Duration.ofHours(15).plusMinutes(42), snapshot.timeToRipe)
    }

    @Test
    fun `soil running dry before ripening flags a likely yield loss`() {
        // 44 h watered once at +8: covered until +23, ripens at +44.
        val p = planting("h44", 8)
        assertFalse(status(p, 23).yieldLossLikely)
        assertTrue(status(p, 23, 1).yieldLossLikely)
    }
}
