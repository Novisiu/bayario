package io.github.novisiu.bayario.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

class QuietHoursTest {

    private val utc = ZoneOffset.UTC
    private fun t(iso: String) = Instant.parse(iso)

    @Test
    fun `quiet hours that cross midnight`() {
        val night = QuietHours(LocalTime.of(23, 0), LocalTime.of(7, 30))
        assertTrue(night.contains(t("2026-12-05T23:00:00Z"), utc))
        assertTrue(night.contains(t("2026-12-06T03:00:00Z"), utc))
        assertTrue(night.contains(t("2026-12-06T07:29:00Z"), utc))
        assertFalse(night.contains(t("2026-12-06T07:30:00Z"), utc))
        assertFalse(night.contains(t("2026-12-05T22:59:00Z"), utc))
    }

    @Test
    fun `quiet hours inside one day`() {
        val siesta = QuietHours(LocalTime.of(14, 0), LocalTime.of(16, 0))
        assertTrue(siesta.contains(t("2026-12-05T15:00:00Z"), utc))
        assertFalse(siesta.contains(t("2026-12-05T16:00:00Z"), utc))
        assertFalse(siesta.contains(t("2026-12-05T13:59:00Z"), utc))
    }

    @Test
    fun `equal start and end means no quiet hours`() {
        val none = QuietHours(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)
        assertTrue(none.isEmpty)
        assertFalse(none.contains(t("2026-12-05T00:00:00Z"), utc))
    }

    @Test
    fun `end after and start before`() {
        val night = QuietHours(LocalTime.of(0, 0), LocalTime.of(8, 0))
        assertEquals(t("2026-12-06T08:00:00Z"), night.endAfter(t("2026-12-06T03:10:00Z"), utc))
        assertEquals(t("2026-12-06T09:00:00Z"), night.endAfter(t("2026-12-06T09:00:00Z"), utc))
        assertEquals(t("2026-12-06T00:00:00Z"), night.startBefore(t("2026-12-06T04:00:00Z"), utc))
        assertEquals(t("2026-12-06T00:00:00Z"), night.startBefore(t("2026-12-06T22:00:00Z"), utc))
    }
}
