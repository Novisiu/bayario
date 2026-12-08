package io.github.novisiu.bayario.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.novisiu.bayario.MainActivity
import io.github.novisiu.bayario.R
import io.github.novisiu.bayario.core.Alert
import io.github.novisiu.bayario.core.AlertType
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.ui.format.TimeFormatter
import io.github.novisiu.bayario.ui.theme.notificationAccentArgb
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Builds and posts every notification of the app. Channels: "Riegos" and "Cosecha". */
class Notifier(private val context: Context) {

    fun createChannels() {
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(CHANNEL_WATERING, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.channel_watering))
                    .setDescription(context.getString(R.string.channel_watering_description))
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_HARVEST, NotificationManagerCompat.IMPORTANCE_HIGH)
                    .setName(context.getString(R.string.channel_harvest))
                    .setDescription(context.getString(R.string.channel_harvest_description))
                    .build(),
            ),
        )
    }

    /** Notifications allowed: the runtime permission (Android 13+) and the app switch. */
    fun canPost(): Boolean {
        val permission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permission && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun show(alert: Alert, zone: ZoneId) {
        val f = TimeFormatter.forLanguage(zone, context.getString(R.string.language_tag))
        val group = context.getString(R.string.group_hours, BerryConfig.group(alert.groupId).growthHours)
        val (title, text) = texts(alert, group, f)
        val watering = alert.type in WATERING_TYPES
        post(
            id = notificationId(alert.groupId, watering),
            channel = if (watering) CHANNEL_WATERING else CHANNEL_HARVEST,
            title = title,
            text = text,
            groupId = alert.groupId,
        )
    }

    /** "Probar notificación" in the settings. [scheduled]: it came through a real alarm. */
    fun showTest(scheduled: Boolean) {
        post(
            id = TEST_NOTIFICATION_ID,
            channel = CHANNEL_WATERING,
            title = context.getString(if (scheduled) R.string.test_scheduled_title else R.string.test_title),
            text = context.getString(if (scheduled) R.string.test_scheduled_text else R.string.test_text),
            groupId = null,
        )
    }

    @SuppressLint("MissingPermission") // checked in canPost()
    private fun post(id: Int, channel: String, title: String, text: String, groupId: String?) {
        if (!canPost()) return
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_bayario)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(notificationAccentArgb(groupId ?: "h44"))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(groupId))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /** Tapping opens the app scrolled to the section of the notification. */
    private fun openApp(groupId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_GROUP_ID, groupId)
        val requestCode = groupId?.let { BerryConfig.groups.indexOfFirst { g -> g.id == it } } ?: 99
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun texts(alert: Alert, group: String, f: TimeFormatter): Pair<String, String> {
        val number = alert.wateringNumber
        val total = alert.wateringTotal
        return when (alert.type) {
            AlertType.WINDOW_OPENS -> {
                val deadline = requireNotNull(alert.deadline)
                context.getString(R.string.notif_window_title, group, number, total) to
                    if (alert.duringQuietHours) {
                        context.getString(R.string.notif_window_text_quiet, at(f, alert.at, deadline))
                    } else {
                        context.getString(R.string.notif_window_text, at(f, alert.at, deadline))
                    }
            }

            AlertType.LAST_CHANCE -> {
                val deadline = requireNotNull(alert.deadline)
                val minutes = Duration.between(alert.at, deadline).toMinutes()
                when {
                    alert.adjustedForQuiet ->
                        context.getString(R.string.notif_last_chance_sleep_title, group, number, total) to
                            context.getString(R.string.notif_last_chance_sleep_text, at(f, alert.at, deadline))

                    alert.duringQuietHours ->
                        context.getString(R.string.notif_last_chance_forced_title, group, number, total) to
                            context.getString(R.string.notif_last_chance_forced_text, minutes, at(f, alert.at, deadline))

                    else ->
                        context.getString(R.string.notif_last_chance_title, group, number, total) to
                            context.getString(R.string.notif_last_chance_text, minutes, at(f, alert.at, deadline))
                }
            }

            AlertType.BEFORE_SLEEP -> {
                val deadline = requireNotNull(alert.deadline)
                val text = if (alert.extraWaterings == 1) {
                    context.getString(R.string.notif_before_sleep_text_one, at(f, alert.at, deadline))
                } else {
                    context.getString(R.string.notif_before_sleep_text_many, at(f, alert.at, deadline), alert.extraWaterings)
                }
                context.getString(R.string.notif_before_sleep_title, group) to text
            }

            AlertType.RIPE -> context.getString(R.string.notif_ripe_title, group) to
                context.getString(R.string.notif_ripe_text, at(f, alert.at, requireNotNull(alert.harvestUntil)))

            AlertType.LAST_CALL -> {
                val until = requireNotNull(alert.harvestUntil)
                val wither = requireNotNull(alert.witherAt)
                if (alert.adjustedForQuiet) {
                    context.getString(R.string.notif_last_call_sleep_title, group) to
                        context.getString(R.string.notif_last_call_sleep_text, at(f, alert.at, until))
                } else {
                    context.getString(R.string.notif_last_call_title, group) to
                        context.getString(R.string.notif_last_call_text, at(f, alert.at, until), at(f, alert.at, wither))
                }
            }
        }
    }

    /** "las 05:00" when it is the same day as the notification, "el dom 6 dic, 05:00" otherwise. */
    private fun at(f: TimeFormatter, reference: Instant, time: Instant): String =
        if (f.sameDay(reference, time)) {
            context.getString(R.string.at_time, f.time(time))
        } else {
            context.getString(R.string.at_date, f.dateTime(time))
        }

    companion object {
        const val CHANNEL_WATERING = "watering"
        const val CHANNEL_HARVEST = "harvest"
        private const val TEST_NOTIFICATION_ID = 999
        private val WATERING_TYPES = setOf(AlertType.WINDOW_OPENS, AlertType.LAST_CHANCE, AlertType.BEFORE_SLEEP)

        /** One watering and one harvest notification per section: a newer one replaces the older. */
        fun notificationId(groupId: String, watering: Boolean): Int =
            BerryConfig.groups.indexOfFirst { it.id == groupId } * 2 + if (watering) 0 else 1
    }
}
