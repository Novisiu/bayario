package io.github.novisiu.bayario.ui.format

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Date and time texts, always in local time and 24 h, always with the day:
 * "sáb 6 dic, 14:30" in Spanish, "Sat 6 Dec, 14:30" in English, "12月6日 周日 14:30" in Chinese.
 * Pure Kotlin + java.time, so it is unit-tested on the JVM.
 */
class TimeFormatter(val zone: ZoneId, val locale: Locale = SPANISH) {

    private val chinese = locale.language == "zh"
    private val dayFormat = DateTimeFormatter.ofPattern(if (chinese) "M月d日 EEE" else "EEE d MMM", locale)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", locale)

    /** "sáb 6 dic". Some Android versions add a dot to abbreviations ("dic."): it is removed. */
    fun day(instant: Instant): String = dayFormat.format(instant.atZone(zone)).replace(".", "")

    /** "14:30" */
    fun time(instant: Instant): String = timeFormat.format(instant.atZone(zone))

    /** "sáb 6 dic, 14:30" / "12月6日 周日 14:30" */
    fun dateTime(instant: Instant): String =
        if (chinese) "${day(instant)} ${time(instant)}" else "${day(instant)}, ${time(instant)}"

    fun sameDay(a: Instant, b: Instant): Boolean =
        a.atZone(zone).toLocalDate() == b.atZone(zone).toLocalDate()

    /**
     * Second half of a range: only the time when it is the same day as [start]
     * ("sáb 5 dic, 20:00 y 23:00"), the full date otherwise ("… y dom 6 dic, 05:00").
     */
    fun rangeEnd(start: Instant, end: Instant): String = if (sameDay(start, end)) time(end) else dateTime(end)

    companion object {
        val SPANISH: Locale = Locale.forLanguageTag("es-ES")
        val ENGLISH: Locale = Locale.forLanguageTag("en-GB")
        val CHINESE: Locale = Locale.forLanguageTag("zh-CN")

        /**
         * For the app's text language (R.string.language_tag: "en", "es" or "zh"), so dates are
         * always in the same language as the texts around them, whatever the phone's language is.
         */
        fun forLanguage(zone: ZoneId, language: String): TimeFormatter = TimeFormatter(
            zone,
            when (language) {
                "es" -> SPANISH
                "zh" -> CHINESE
                else -> ENGLISH
            },
        )
    }
}

/** Hours and minutes left, rounded UP to the minute so it never shows 0 min too early. */
data class Countdown(val hours: Long, val minutes: Long) {
    companion object {
        fun between(from: Instant, to: Instant): Countdown {
            val seconds = Duration.between(from, to).seconds.coerceAtLeast(0)
            val totalMinutes = (seconds + 59) / 60
            return Countdown(totalMinutes / 60, totalMinutes % 60)
        }
    }
}

/**
 * The last time [hour]:[minute] happened, up to [now]: today, or yesterday if that
 * time has not arrived yet today. Used by the long press ("regué hace un rato").
 */
fun lastOccurrence(hour: Int, minute: Int, now: ZonedDateTime): Instant {
    val today = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0)
    return (if (today.isAfter(now)) today.minusDays(1) else today).toInstant()
}
