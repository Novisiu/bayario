package io.github.novisiu.bayario.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.QuietHours
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.time.LocalTime

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * User preferences.
 *
 * @property warningMinutes minutes before a watering deadline for the "last chance" alert.
 * @property quietEnabled whether the quiet hours ("prefiero no regar") are on.
 * @property quietPreferSleep "Regar más veces para no madrugar": when the minimum plan has
 *   waterings in the quiet hours, follow a plan with extra waterings that avoids them.
 * @property introSeen the permissions screen has been shown once.
 */
data class Settings(
    val warningMinutes: Int = BerryConfig.DEFAULT_WARNING_MINUTES,
    val quietEnabled: Boolean = false,
    val quietStart: LocalTime = LocalTime.of(0, 0),
    val quietEnd: LocalTime = LocalTime.of(8, 0),
    val quietPreferSleep: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val introSeen: Boolean = false,
) {
    /** The quiet hours to plan around, or null when they are off. */
    val quietHours: QuietHours?
        get() = QuietHours(quietStart, quietEnd).takeIf { quietEnabled && !it.isEmpty }
}

interface SettingsRepository {
    val settings: Flow<Settings>

    suspend fun update(transform: (Settings) -> Settings)
}

class DataStoreSettingsRepository(private val dataStore: DataStore<Preferences>) : SettingsRepository {

    override val settings: Flow<Settings> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map(::read)
        .distinctUntilChanged()

    override suspend fun update(transform: (Settings) -> Settings) {
        dataStore.edit { prefs ->
            val updated = transform(read(prefs))
            prefs[WARNING_MINUTES] = updated.warningMinutes
            prefs[QUIET_ENABLED] = updated.quietEnabled
            prefs[QUIET_START] = updated.quietStart.toSecondOfDay() / 60
            prefs[QUIET_END] = updated.quietEnd.toSecondOfDay() / 60
            prefs[QUIET_PREFER_SLEEP] = updated.quietPreferSleep
            prefs[THEME] = updated.theme.name
            prefs[INTRO_SEEN] = updated.introSeen
        }
    }

    private fun read(prefs: Preferences): Settings {
        val defaults = Settings()
        return Settings(
            warningMinutes = prefs[WARNING_MINUTES] ?: defaults.warningMinutes,
            quietEnabled = prefs[QUIET_ENABLED] ?: defaults.quietEnabled,
            quietStart = prefs[QUIET_START]?.let(::minuteOfDay) ?: defaults.quietStart,
            quietEnd = prefs[QUIET_END]?.let(::minuteOfDay) ?: defaults.quietEnd,
            quietPreferSleep = prefs[QUIET_PREFER_SLEEP] ?: defaults.quietPreferSleep,
            theme = prefs[THEME]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: defaults.theme,
            introSeen = prefs[INTRO_SEEN] ?: defaults.introSeen,
        )
    }

    private fun minuteOfDay(minutes: Int): LocalTime = LocalTime.ofSecondOfDay((minutes.coerceIn(0, 1439) * 60).toLong())

    private companion object {
        val WARNING_MINUTES = intPreferencesKey("warning_minutes")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_enabled")
        val QUIET_START = intPreferencesKey("quiet_start_minute")
        val QUIET_END = intPreferencesKey("quiet_end_minute")
        val QUIET_PREFER_SLEEP = booleanPreferencesKey("quiet_prefer_sleep")
        val THEME = stringPreferencesKey("theme")
        val INTRO_SEEN = booleanPreferencesKey("intro_seen")
    }
}
