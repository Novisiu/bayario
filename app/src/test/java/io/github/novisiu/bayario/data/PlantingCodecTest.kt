package io.github.novisiu.bayario.data

import io.github.novisiu.bayario.core.Planting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class PlantingCodecTest {

    private val t0 = Instant.parse("2026-12-05T05:00:00Z")

    @Test
    fun `a planting survives a round trip`() {
        val planting = Planting("h44", t0, listOf(t0.plusSeconds(8 * 3600), t0.plusSeconds(23 * 3600)))
        val decoded = PlantingCodec.decode(
            "h44",
            planting.plantedAt.toEpochMilli(),
            PlantingCodec.encodeWaterings(planting.waterings),
        )
        assertEquals(planting, decoded)
    }

    @Test
    fun `nothing stored means nothing planted`() {
        assertNull(PlantingCodec.decode("h44", null, "123"))
    }

    @Test
    fun `broken values are dropped instead of crashing`() {
        val ok = t0.plusSeconds(3600).toEpochMilli()
        val beforePlanting = t0.minusSeconds(3600).toEpochMilli()
        val decoded = PlantingCodec.decode("h16", t0.toEpochMilli(), "abc,$ok,,$beforePlanting,$ok")
        assertEquals(listOf(Instant.ofEpochMilli(ok)), decoded!!.waterings)
    }
}
