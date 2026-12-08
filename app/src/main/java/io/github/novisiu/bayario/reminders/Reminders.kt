package io.github.novisiu.bayario.reminders

import io.github.novisiu.bayario.core.AlertPlanner
import io.github.novisiu.bayario.core.Planting
import io.github.novisiu.bayario.data.PlantingRepository
import io.github.novisiu.bayario.data.Settings
import io.github.novisiu.bayario.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.ZoneId

/**
 * Keeps the alarms in sync with the data: any change of a planting or of the settings
 * reschedules everything. Also handles a fired alarm: it recomputes the alerts from the
 * stored data and only shows the notification if it still applies.
 */
class Reminders(
    private val plantings: PlantingRepository,
    private val settings: SettingsRepository,
    private val scheduler: ReminderScheduler,
    private val notifier: Notifier,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {

    /** Called once from BayarioApplication.onCreate. */
    fun start() {
        scope.launch {
            combine(plantings.plantings, settings.settings) { p, s -> p to s }
                .collectLatest { (p, s) -> schedule(p.values, s) }
        }
    }

    /** After a reboot, a time change or an app update. */
    suspend fun rescheduleNow() {
        schedule(plantings.plantings.first().values, settings.settings.first())
    }

    suspend fun onAlarm(groupId: String, type: String) {
        if (groupId == ReminderScheduler.TEST_GROUP) {
            notifier.showTest(scheduled = true)
            return
        }
        val current = plantings.plantings.first()
        val prefs = settings.settings.first()
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        current[groupId]?.let { planting ->
            AlertPlanner.alertsFor(planting, prefs.warningMinutes, prefs.quietHours, zone, prefs.quietPreferSleep)
                .firstOrNull { alert ->
                    alert.type.name == type &&
                        !alert.at.isAfter(now + EARLY_TOLERANCE) &&
                        !alert.at.isBefore(now - LATE_TOLERANCE)
                }
                ?.let { notifier.show(it, zone) }
        }
        schedule(current.values, prefs)
    }

    private fun schedule(plantings: Collection<Planting>, prefs: Settings) {
        val alerts = AlertPlanner.upcoming(
            plantings = plantings,
            now = clock.instant(),
            warningMinutes = prefs.warningMinutes,
            quiet = prefs.quietHours,
            zone = ZoneId.systemDefault(),
            preferSleep = prefs.quietPreferSleep,
        )
        scheduler.reschedule(alerts)
    }

    private companion object {
        /** Alarms can fire a little early or, if Android delays them, late. */
        val EARLY_TOLERANCE: Duration = Duration.ofMinutes(2)
        val LATE_TOLERANCE: Duration = Duration.ofMinutes(45)
    }
}
