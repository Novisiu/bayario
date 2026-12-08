package io.github.novisiu.bayario.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.novisiu.bayario.BayarioApplication
import kotlinx.coroutines.launch

/** Receives the alarms set by [ReminderScheduler]. Works with the app closed. */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val groupId = intent.getStringExtra(EXTRA_GROUP_ID) ?: return
        val type = intent.getStringExtra(EXTRA_TYPE) ?: return
        val container = (context.applicationContext as BayarioApplication).container
        // goAsync: the receiver may finish its work (reading DataStore) after onReceive returns.
        val pending = goAsync()
        container.appScope.launch {
            try {
                container.reminders.onAlarm(groupId, type)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_REMINDER = "io.github.novisiu.bayario.action.REMINDER"
        const val EXTRA_GROUP_ID = "group_id"
        const val EXTRA_TYPE = "type"
    }
}
