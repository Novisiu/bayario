package io.github.novisiu.bayario

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import io.github.novisiu.bayario.data.DataStorePlantingRepository
import io.github.novisiu.bayario.data.DataStoreSettingsRepository
import io.github.novisiu.bayario.data.PlantingRepository
import io.github.novisiu.bayario.data.SettingsRepository
import io.github.novisiu.bayario.reminders.Notifier
import io.github.novisiu.bayario.reminders.ReminderScheduler
import io.github.novisiu.bayario.reminders.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock

/** One DataStore per file and per process: these delegates guarantee it. */
private val Context.plantingStore: DataStore<Preferences> by preferencesDataStore(name = "plantings")
private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Manual dependency injection: the few long-lived objects of the app, created once in
 * [BayarioApplication]. Small enough that Hilt would be overkill.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val clock: Clock = Clock.systemDefaultZone()

    /** Lives as long as the process: reminders and broadcast receivers run here. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val plantingRepository: PlantingRepository = DataStorePlantingRepository(appContext.plantingStore)

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext.settingsStore)

    val notifier = Notifier(appContext)

    val scheduler = ReminderScheduler(appContext)

    val reminders = Reminders(plantingRepository, settingsRepository, scheduler, notifier, clock, appScope)
}
