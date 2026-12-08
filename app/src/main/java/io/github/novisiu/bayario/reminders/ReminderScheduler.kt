package io.github.novisiu.bayario.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import io.github.novisiu.bayario.core.Alert
import io.github.novisiu.bayario.core.AlertType
import io.github.novisiu.bayario.core.BerryConfig
import java.time.Instant

/**
 * Puts the alerts into AlarmManager so they ring with the app closed and the phone locked.
 * Each (section, alert type) has a fixed slot: rescheduling cancels every slot first, so an
 * alert that no longer applies (the user already watered) never fires.
 */
class ReminderScheduler(private val context: Context) {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    /** False when Android blocks exact alarms: alerts may then arrive late. */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun reschedule(alerts: List<Alert>) {
        cancelAll()
        alerts.forEach { alert -> setAlarm(alert.at, pendingIntent(alert.groupId, alert.type.name, create = true)!!) }
    }

    /** "Probar en 1 minuto": a real alarm through the same path as the reminders. */
    fun scheduleTest(at: Instant) {
        setAlarm(at, pendingIntent(TEST_GROUP, TEST_TYPE, create = true)!!)
    }

    private fun setAlarm(at: Instant, pendingIntent: PendingIntent) {
        val millis = at.toEpochMilli()
        try {
            if (canScheduleExact()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
            }
        } catch (_: SecurityException) {
            // The exact-alarm permission was revoked between the check and the call.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pendingIntent)
        }
    }

    private fun cancelAll() {
        BerryConfig.groups.forEach { group ->
            AlertType.entries.forEach { type ->
                pendingIntent(group.id, type.name, create = false)?.let {
                    alarmManager.cancel(it)
                    it.cancel()
                }
            }
        }
    }

    private fun pendingIntent(groupId: String, type: String, create: Boolean): PendingIntent? {
        val intent = Intent(context, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_REMINDER)
            .setData(Uri.parse("bayario://reminder/$groupId/$type"))
            .putExtra(ReminderReceiver.EXTRA_GROUP_ID, groupId)
            .putExtra(ReminderReceiver.EXTRA_TYPE, type)
        val flags = PendingIntent.FLAG_IMMUTABLE or
            if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE
        return PendingIntent.getBroadcast(context, requestCode(groupId, type), intent, flags)
    }

    private fun requestCode(groupId: String, type: String): Int {
        if (groupId == TEST_GROUP) return 999
        val group = BerryConfig.groups.indexOfFirst { it.id == groupId }
        val alertType = AlertType.entries.indexOfFirst { it.name == type }
        return 100 + group * 10 + alertType
    }

    companion object {
        const val TEST_GROUP = "test"
        const val TEST_TYPE = "TEST"
    }
}
