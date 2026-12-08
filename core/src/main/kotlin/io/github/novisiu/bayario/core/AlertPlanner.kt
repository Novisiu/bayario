package io.github.novisiu.bayario.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** Kind of reminder the app can show. */
enum class AlertType {
    /** The next watering can be done: "Ya puedes regar las bayas de 44 h (riego 2 de 3)". */
    WINDOW_OPENS,

    /** A few minutes before the watering deadline (the user's warning minutes). */
    LAST_CHANCE,

    /**
     * Some watering will fall in the quiet hours, but watering now-ish with an extra watering
     * avoids it: "Si no quieres madrugar, riega antes de las 23:55 (1 riego más)".
     */
    BEFORE_SLEEP,

    /** The berries are ripe: "¡Bayas de 20 h listas! Recógelas antes de las 15:00". */
    RIPE,

    /** One hour before the lossless harvest ends (or before the quiet hours, if it ends in them). */
    LAST_CALL,
}

/**
 * One reminder for one section.
 *
 * @property deadline for watering alerts: the time to water before (may be the start of the
 *   quiet hours when [adjustedForQuiet]).
 * @property harvestUntil / witherAt for harvest alerts.
 * @property adjustedForQuiet the alert was moved because of the quiet hours ("antes de dormir").
 * @property duringQuietHours the alert fires inside the quiet hours because there is no way
 *   around it: it must still ring.
 * @property extraWaterings for BEFORE_SLEEP: how many waterings the alternative adds.
 */
data class Alert(
    val groupId: String,
    val type: AlertType,
    val at: Instant,
    val wateringNumber: Int = 0,
    val wateringTotal: Int = 0,
    val harvestUntil: Instant? = null,
    val deadline: Instant? = null,
    val witherAt: Instant? = null,
    val adjustedForQuiet: Boolean = false,
    val duringQuietHours: Boolean = false,
    val extraWaterings: Int = 0,
)

/**
 * Turns plantings into reminders. Only the NEXT watering gets alerts: the ones after it
 * depend on when the user actually waters, so they are recalculated after each watering.
 * With [QuietHours], watering alerts follow [QuietPlanner] and harvest alerts are moved
 * out of the quiet hours whenever that loses nothing.
 */
object AlertPlanner {

    /** @param preferSleep follow the plan with extra waterings that avoids the quiet hours. */
    fun alertsFor(
        planting: Planting,
        warningMinutes: Int = BerryConfig.DEFAULT_WARNING_MINUTES,
        quiet: QuietHours? = null,
        zone: ZoneId = ZoneOffset.UTC,
        preferSleep: Boolean = false,
    ): List<Alert> {
        require(warningMinutes >= 0) { "warningMinutes must not be negative" }
        val warning = Duration.ofMinutes(warningMinutes.toLong())
        val activeQuiet = quiet?.takeUnless { it.isEmpty }
        val plan = WateringPlanner.plan(planting)
        val alerts = mutableListOf<Alert>()

        plan.nextWindow?.let { window ->
            val advice = activeQuiet?.let { QuietPlanner.advise(planting, it, zone, preferSleep = preferSleep) }
            if (advice == null) {
                alerts += wateringAlerts(planting.groupId, window, window.opensAt, window.deadline, warning)
            } else {
                val opensAt = advice.recommended.first().from
                val deadline = advice.recommended.last().to
                val forced = advice.firstQuietNumber == window.number
                alerts += wateringAlerts(planting.groupId, window.copy(total = advice.totalWaterings), opensAt, deadline, warning).map {
                    it.copy(
                        adjustedForQuiet = it.type == AlertType.LAST_CHANCE && deadline < window.deadline,
                        duringQuietHours = forced,
                    )
                }
                advice.alternative?.let { alternative ->
                    val altDeadline = alternative.recommended.last().to
                    alerts += Alert(
                        groupId = planting.groupId,
                        type = AlertType.BEFORE_SLEEP,
                        at = TimeMath.max(altDeadline - warning, alternative.recommended.first().from),
                        wateringNumber = window.number,
                        wateringTotal = window.total,
                        deadline = altDeadline,
                        adjustedForQuiet = true,
                        extraWaterings = alternative.extraWaterings,
                    )
                }
            }
        }

        alerts += harvestAlerts(planting.groupId, plan, warning, activeQuiet, zone)
        return alerts.sortedBy { it.at }
    }

    private fun wateringAlerts(
        groupId: String,
        window: WateringWindow,
        opensAt: Instant,
        deadline: Instant,
        warning: Duration,
    ): List<Alert> {
        // Never before the window opens: watering earlier would add an extra watering.
        val lastChance = TimeMath.max(deadline - warning, opensAt)
        val base = Alert(groupId, AlertType.LAST_CHANCE, lastChance, window.number, window.total, deadline = deadline)
        return if (lastChance > opensAt) {
            listOf(base.copy(type = AlertType.WINDOW_OPENS, at = opensAt), base)
        } else {
            listOf(base)
        }
    }

    private fun harvestAlerts(
        groupId: String,
        plan: WateringPlan,
        warning: Duration,
        quiet: QuietHours?,
        zone: ZoneId,
    ): List<Alert> {
        // Ripe during the quiet hours: tell at wake-up time if the berries are still fine then.
        var ripeAt = plan.ripeAt
        var ripeAdjusted = false
        if (quiet != null && quiet.contains(ripeAt, zone)) {
            val wake = quiet.endAfter(ripeAt, zone)
            if (wake < plan.losslessUntil) {
                ripeAt = wake
                ripeAdjusted = true
            }
        }
        val ripe = Alert(
            groupId = groupId,
            type = AlertType.RIPE,
            at = ripeAt,
            harvestUntil = plan.losslessUntil,
            witherAt = plan.witherAt,
            adjustedForQuiet = ripeAdjusted,
            duringQuietHours = quiet?.contains(ripeAt, zone) == true,
        )

        // Last call during the quiet hours: move it before going to sleep if the berries are
        // ripe by then; if they ripen during the quiet hours there is no way around it.
        var lastCall = plan.losslessUntil - BerryConfig.LAST_CALL_BEFORE_LOSSLESS_END
        var lastCallAdjusted = false
        if (quiet != null && quiet.contains(lastCall, zone)) {
            val sleepStart = quiet.startBefore(lastCall, zone)
            if (sleepStart > plan.ripeAt) {
                lastCall = TimeMath.max(sleepStart - warning, plan.ripeAt)
                lastCallAdjusted = true
            }
        }
        val alerts = mutableListOf(ripe)
        // If the "ripe" alert already comes after the last call (moved to wake-up time), it is enough.
        if (lastCall > ripe.at || lastCallAdjusted) {
            alerts += Alert(
                groupId = groupId,
                type = AlertType.LAST_CALL,
                at = lastCall,
                harvestUntil = plan.losslessUntil,
                witherAt = plan.witherAt,
                adjustedForQuiet = lastCallAdjusted,
                duringQuietHours = quiet?.contains(lastCall, zone) == true,
            )
        }
        return alerts
    }

    /** Alerts still to come after [now], for every planting, soonest first. */
    fun upcoming(
        plantings: Collection<Planting>,
        now: Instant,
        warningMinutes: Int = BerryConfig.DEFAULT_WARNING_MINUTES,
        quiet: QuietHours? = null,
        zone: ZoneId = ZoneOffset.UTC,
        preferSleep: Boolean = false,
    ): List<Alert> =
        plantings.flatMap { alertsFor(it, warningMinutes, quiet, zone, preferSleep) }
            .filter { it.at > now }
            .sortedWith(compareBy<Alert> { it.at }.thenBy { it.groupId })
}
