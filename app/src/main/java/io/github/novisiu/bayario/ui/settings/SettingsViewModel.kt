package io.github.novisiu.bayario.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.novisiu.bayario.BayarioApplication
import io.github.novisiu.bayario.data.Settings
import io.github.novisiu.bayario.data.SettingsRepository
import io.github.novisiu.bayario.data.ThemeMode
import io.github.novisiu.bayario.reminders.Notifier
import io.github.novisiu.bayario.reminders.ReminderScheduler
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalTime

/** Settings screen: reads and writes [Settings]; the alarms follow automatically (see Reminders). */
class SettingsViewModel(
    private val repository: SettingsRepository,
    private val notifier: Notifier,
    private val scheduler: ReminderScheduler,
    private val clock: Clock,
) : ViewModel() {

    val settings: StateFlow<Settings?> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun update(transform: (Settings) -> Settings) {
        viewModelScope.launch { repository.update(transform) }
    }

    fun setWarningMinutes(minutes: Int) = update { it.copy(warningMinutes = minutes) }
    fun setQuietEnabled(enabled: Boolean) = update { it.copy(quietEnabled = enabled) }
    fun setQuietStart(time: LocalTime) = update { it.copy(quietStart = time) }
    fun setQuietEnd(time: LocalTime) = update { it.copy(quietEnd = time) }
    fun setPreferSleep(enabled: Boolean) = update { it.copy(quietPreferSleep = enabled) }
    fun setTheme(mode: ThemeMode) = update { it.copy(theme = mode) }

    fun testNow() = notifier.showTest(scheduled = false)

    fun testInOneMinute() = scheduler.scheduleTest(clock.instant() + Duration.ofMinutes(1))

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val container = (this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as BayarioApplication).container
                SettingsViewModel(container.settingsRepository, container.notifier, container.scheduler, container.clock)
            }
        }
    }
}
