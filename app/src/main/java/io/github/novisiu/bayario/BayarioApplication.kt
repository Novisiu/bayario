package io.github.novisiu.bayario

import android.app.Application

/** Registered in AndroidManifest.xml (android:name). Owns the [AppContainer]. */
class BayarioApplication : Application() {

    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.notifier.createChannels()
        // From now on, every change of a planting or of the settings reschedules the alarms.
        container.reminders.start()
    }
}
