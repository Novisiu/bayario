package io.github.novisiu.bayario.core

import io.github.novisiu.bayario.core.TestTime.T0
import io.github.novisiu.bayario.core.TestTime.at
import org.junit.Assert.assertEquals
import org.junit.Test

class SoilMoistureTest {

    private val delta = 1e-9
    private val g16 = BerryConfig.group("h16")
    private val g44 = BerryConfig.group("h44")

    @Test
    fun `after planting the soil goes from 2 to 0 drops in L0`() {
        // 16 h: L0 = 7 h
        assertEquals(2.0, SoilMoisture.level(g16, T0, null, T0), delta)
        assertEquals(1.0, SoilMoisture.level(g16, T0, null, at(3, 30)), delta)
        assertEquals(0.0, SoilMoisture.level(g16, T0, null, at(7)), delta)
        assertEquals(0.0, SoilMoisture.level(g16, T0, null, at(9)), delta)
    }

    @Test
    fun `after watering the soil stays at 5 drops for 3 h`() {
        val watered = at(5)
        assertEquals(5.0, SoilMoisture.level(g16, T0, watered, watered), delta)
        assertEquals(5.0, SoilMoisture.level(g16, T0, watered, at(7, 59)), delta)
        assertEquals(4.0, SoilMoisture.level(g16, T0, watered, at(8)), delta)
    }

    @Test
    fun `12 h groups drain from 4 to 0 between +3 h and +12 h after watering`() {
        val watered = at(5)
        // Halfway through the 9 h drain: 2 drops.
        assertEquals(2.0, SoilMoisture.level(g16, T0, watered, at(12, 30)), delta)
        assertEquals(0.0, SoilMoisture.level(g16, T0, watered, at(17)), delta)
    }

    @Test
    fun `15 h groups match the straight line from 5 to 0`() {
        val watered = at(8)
        // Straight line: 5 - elapsed / 3 h
        assertEquals(3.0, SoilMoisture.level(g44, T0, watered, at(14)), delta)
        assertEquals(1.0, SoilMoisture.level(g44, T0, watered, at(20)), delta)
        assertEquals(0.0, SoilMoisture.level(g44, T0, watered, at(23)), delta)
    }

    @Test
    fun `a drop icon stays filled until it is completely empty`() {
        assertEquals(5, SoilMoisture.filledDrops(5.0))
        assertEquals(4, SoilMoisture.filledDrops(4.0))
        assertEquals(4, SoilMoisture.filledDrops(3.999))
        assertEquals(1, SoilMoisture.filledDrops(0.0001))
        assertEquals(0, SoilMoisture.filledDrops(0.0))
    }
}
