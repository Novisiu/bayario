package io.github.novisiu.bayario.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.novisiu.bayario.BayarioApplication
import kotlinx.coroutines.launch

/**
 * Android forgets every alarm when the phone restarts. This receiver puts them back after a
 * reboot, an app update, a change of time or time zone, and when the exact-alarm permission
 * is granted. The actions are listed in AndroidManifest.xml.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as BayarioApplication).container
        val pending = goAsync()
        container.appScope.launch {
            try {
                container.reminders.rescheduleNow()
            } finally {
                pending.finish()
            }
        }
    }
}
