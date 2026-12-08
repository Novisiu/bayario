package io.github.novisiu.bayario.ui.format

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class TimeFormatterTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val formatter = TimeFormatter(madrid)

    private fun local(day: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(madrid).toInstant()

    @Test
    fun `dates are Spanish, 24 h and always carry the day`() {
        assertEquals("sáb 5 dic, 20:30", formatter.dateTime(local(5, 20, 30)))
        assertEquals("dom 6 dic, 05:00", formatter.dateTime(local(6, 5)))
        assertEquals("lun 7 dic, 00:00", formatter.dateTime(local(7, 0)))
    }

    @Test
    fun `English dates follow the same shape`() {
        val english = TimeFormatter.forLanguage(madrid, "en")
        assertEquals("Sat 5 Dec, 20:30", english.dateTime(local(5, 20, 30)))
        assertEquals("Mon 7 Dec, 00:00", english.dateTime(local(7, 0)))
        // Any language other than Spanish gets the English dates, like the texts.
        assertEquals("Sun 6 Dec, 05:00", TimeFormatter.forLanguage(madrid, "fr").dateTime(local(6, 5)))
        assertEquals("dom 6 dic, 05:00", TimeFormatter.forLanguage(madrid, "es").dateTime(local(6, 5)))
    }

    @Test
    fun `Chinese dates put the month and day first`() {
        val chinese = TimeFormatter.forLanguage(madrid, "zh")
        assertEquals("12月5日 周六 20:30", chinese.dateTime(local(5, 20, 30)))
        assertEquals("12月6日 周日 05:00", chinese.rangeEnd(local(5, 20), local(6, 5)))
        assertEquals("23:00", chinese.rangeEnd(local(5, 20), local(5, 23)))
    }

    @Test
    fun `times are converted to local time`() {
        // 19:30 UTC is 20:30 in Madrid in December (UTC+1).
        assertEquals("20:30", formatter.time(Instant.parse("2026-12-05T19:30:00Z")))
    }

    @Test
    fun `range end keeps only the time on the same day`() {
        assertEquals("23:00", formatter.rangeEnd(local(5, 20), local(5, 23)))
        assertEquals("dom 6 dic, 05:00", formatter.rangeEnd(local(5, 20), local(6, 5)))
    }

    @Test
    fun `countdown rounds up to the minute`() {
        assertEquals(Countdown(15, 42), Countdown.between(local(5, 0, 18), local(5, 16)))
        assertEquals(Countdown(0, 1), Countdown.between(local(5, 0), local(5, 0).plusSeconds(10)))
        assertEquals(Countdown(0, 0), Countdown.between(local(5, 1), local(5, 0)))
    }

    @Test
    fun `a time that has not arrived today means yesterday`() {
        val now = local(5, 20, 30).atZone(madrid)
        assertEquals(local(5, 18, 15), lastOccurrence(18, 15, now))
        assertEquals(local(4, 22, 0), lastOccurrence(22, 0, now))
        assertEquals(local(5, 20, 30), lastOccurrence(20, 30, now))
    }
}
