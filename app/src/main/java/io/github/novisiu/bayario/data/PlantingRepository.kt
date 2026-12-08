package io.github.novisiu.bayario.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.novisiu.bayario.core.BerryConfig
import io.github.novisiu.bayario.core.Planting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Where the plantings live. The ViewModels only see this interface. */
interface PlantingRepository {

    /** Current planting of every section that has one, keyed by group id. */
    val plantings: Flow<Map<String, Planting>>

    suspend fun save(planting: Planting)

    suspend fun clear(groupId: String)
}

/**
 * [PlantingRepository] on Preferences DataStore. Survives closing the app and rebooting
 * the phone; nothing leaves the device.
 */
class DataStorePlantingRepository(
    private val dataStore: DataStore<Preferences>,
) : PlantingRepository {

    override val plantings: Flow<Map<String, Planting>> = dataStore.data
        .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
        .map { prefs ->
            BerryConfig.groups.mapNotNull { group ->
                PlantingCodec.decode(group.id, prefs[plantedAtKey(group.id)], prefs[wateringsKey(group.id)])
                    ?.let { group.id to it }
            }.toMap()
        }
        .distinctUntilChanged()

    override suspend fun save(planting: Planting) {
        dataStore.edit { prefs ->
            prefs[plantedAtKey(planting.groupId)] = planting.plantedAt.toEpochMilli()
            prefs[wateringsKey(planting.groupId)] = PlantingCodec.encodeWaterings(planting.waterings)
        }
    }

    override suspend fun clear(groupId: String) {
        dataStore.edit { prefs ->
            prefs.remove(plantedAtKey(groupId))
            prefs.remove(wateringsKey(groupId))
        }
    }

    private fun plantedAtKey(groupId: String) = longPreferencesKey("${groupId}_planted_at")
    private fun wateringsKey(groupId: String) = stringPreferencesKey("${groupId}_waterings")
}
