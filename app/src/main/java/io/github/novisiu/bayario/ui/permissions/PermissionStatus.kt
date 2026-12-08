package io.github.novisiu.bayario.ui.permissions

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.novisiu.bayario.BayarioApplication

/** What Android currently lets the app do. */
data class PermissionStatus(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val batteryUnrestricted: Boolean,
) {
    val allGood: Boolean get() = notifications && exactAlarms

    companion object {
        val AllGranted = PermissionStatus(notifications = true, exactAlarms = true, batteryUnrestricted = true)

        fun read(context: Context): PermissionStatus {
            val container = (context.applicationContext as BayarioApplication).container
            val power = context.getSystemService(PowerManager::class.java)
            return PermissionStatus(
                notifications = container.notifier.canPost(),
                exactAlarms = container.scheduler.canScheduleExact(),
                batteryUnrestricted = power.isIgnoringBatteryOptimizations(context.packageName),
            )
        }
    }
}

/** Permission status, refreshed every time the user comes back to the app (e.g. from Android settings). */
@Composable
fun rememberPermissionStatus(): State<PermissionStatus> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(PermissionStatus.read(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        state.value = PermissionStatus.read(context)
    }
    return state
}

/** Shortcuts to the Android screens where each permission is changed. */
object PermissionIntents {

    fun notificationSettings(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

    fun exactAlarmSettings(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else {
            appDetails(context)
        }

    /** Asks directly to stop optimising the battery for Bayario (alarms are not delayed). */
    @SuppressLint("BatteryLife") // Sideloaded app: the direct request is allowed.
    fun batterySettings(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}
