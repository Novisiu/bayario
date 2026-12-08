package io.github.novisiu.bayario.ui.preview

import io.github.novisiu.bayario.core.AlertPlanner
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.Planting
import io.github.novisiu.bayario.core.QuietAdvice
import io.github.novisiu.bayario.core.QuietHours
import io.github.novisiu.bayario.core.QuietPlanner
import io.github.novisiu.bayario.core.SectionEvaluator
import io.github.novisiu.bayario.core.SectionSnapshot
import io.github.novisiu.bayario.ui.format.TimeFormatter
import io.github.novisiu.bayario.ui.main.MainUiState
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Data for the @Previews, built with the real logic (SectionEvaluator), so previews show
 * exactly what the app would show. Same scenarios as the phase 2 mockup.
 */
object PreviewData {

    val zone: ZoneId = ZoneId.of("Europe/Madrid")
    // Previews use the default (English) texts, so dates in English too.
    val formatter = TimeFormatter(zone, TimeFormatter.ENGLISH)

    fun local(day: Int, hour: Int, minute: Int = 0): Instant =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant()

    // 44 h planted on sat 5 at 06:00, first watering at 14:00.
    private val h44 = Planting("h44", local(5, 6), listOf(local(5, 14)))
    // Same planting with its 3 waterings: ripe on mon 7 at 02:00.
    private val h44Done = Planting("h44", local(5, 6), listOf(local(5, 14), local(6, 5), local(6, 20)))

    /** The 44 h card in every state, in order: empty, growing, water, urgent, ready, last hour, losing, withered. */
    val states: List<SectionSnapshot> = listOf(
        SectionEvaluator.evaluate("h44", null, local(5, 18)),
        SectionEvaluator.evaluate("h44", h44, local(5, 18)),
        SectionEvaluator.evaluate("h44", h44, local(5, 20, 30)),
        SectionEvaluator.evaluate("h44", h44, local(6, 4, 40)),
        SectionEvaluator.evaluate("h44", h44Done, local(7, 3, 15)),
        SectionEvaluator.evaluate("h44", h44Done, local(7, 8, 20)),
        SectionEvaluator.evaluate("h44", h44Done, local(7, 9, 25)),
        SectionEvaluator.evaluate("h44", h44Done, local(7, 10, 30)),
    )

    /** Main screen on sat 5 dec at 20:30. */
    val mainNow: Instant = local(5, 20, 30)

    private val mainPlantings = mapOf(
        "h16" to Planting("h16", local(5, 4), listOf(local(5, 9))),
        "h20" to Planting("h20", local(5, 14)),
        "h42" to Planting("h42", local(5, 9), listOf(local(5, 17))),
        "h44" to h44,
    )

    val mainState = MainUiState(
        now = mainNow,
        zone = zone,
        sections = BerryConfig.groups.map { SectionEvaluator.evaluate(it.id, mainPlantings[it.id], mainNow) },
        nextAlert = AlertPlanner.upcoming(mainPlantings.values, mainNow).firstOrNull(),
    )

    /** Quiet hours 00:00–08:00, for the previews of the quiet-hours advice. */
    val quiet = QuietHours(LocalTime.MIDNIGHT, LocalTime.of(8, 0))

    /** Advice for the "Toca regar" 44 h card at sat 20:30 with those quiet hours. */
    val quietAdvice: QuietAdvice? = QuietPlanner.advise(h44, quiet, zone, from = local(5, 20, 30))
    val quietSnapshot: SectionSnapshot = SectionEvaluator.evaluate("h44", h44, local(5, 20, 30), advice = quietAdvice)

    /** Quiet hours 22:00–09:00 for the 67 h examples. */
    val longQuiet = QuietHours(LocalTime.of(22, 0), LocalTime.of(9, 0))

    // 67 h planted on sat 10:00, watered sat 18:00 and sun 09:00: watering 3 falls in the quiet hours.
    private val h67Forced = Planting("h67", local(5, 10), listOf(local(5, 18), local(6, 9)))

    /** Sun 12:00: the next watering will fall in the quiet hours anyway. */
    val forcedQuietAdvice: QuietAdvice? = QuietPlanner.advise(h67Forced, longQuiet, zone, from = local(6, 12))
    val forcedQuietSnapshot: SectionSnapshot =
        SectionEvaluator.evaluate("h67", h67Forced, local(6, 12), advice = forcedQuietAdvice)

    /** Sun 23:30: already inside the quiet hours, with the watering due before 00:00. */
    val insideQuietAdvice: QuietAdvice? = QuietPlanner.advise(h67Forced, longQuiet, zone, from = local(6, 23, 30))
    val insideQuietSnapshot: SectionSnapshot =
        SectionEvaluator.evaluate("h67", h67Forced, local(6, 23, 30), advice = insideQuietAdvice)

    // 67 h planted on sat 21:50 with quiet hours 00:00–08:00.
    private val h67Sleep = Planting("h67", local(5, 21, 50))

    /** "Regar más veces para no madrugar": 6 waterings instead of 4, none at night. */
    val sleepPlanAdvice: QuietAdvice? =
        QuietPlanner.advise(h67Sleep, quiet, zone, from = local(5, 21, 55), preferSleep = true)
    val sleepPlanSnapshot: SectionSnapshot =
        SectionEvaluator.evaluate("h67", h67Sleep, local(5, 21, 55), advice = sleepPlanAdvice)
}
