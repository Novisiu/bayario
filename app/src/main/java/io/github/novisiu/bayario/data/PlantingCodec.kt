package io.github.novisiu.bayario.data

import io.github.novisiu.bayario.core.Planting
import java.time.Instant

/**
 * How a [Planting] is stored: the planting time as epoch millis and the waterings as
 * comma-separated epoch millis. Reading is forgiving: broken or out-of-order values are
 * dropped instead of crashing the app.
 */
internal object PlantingCodec {

    fun encodeWaterings(waterings: List<Instant>): String =
        waterings.joinToString(",") { it.toEpochMilli().toString() }

    fun decode(groupId: String, plantedAtMillis: Long?, waterings: String?): Planting? {
        if (plantedAtMillis == null) return null
        val plantedAt = Instant.ofEpochMilli(plantedAtMillis)
        val times = waterings.orEmpty()
            .split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .map(Instant::ofEpochMilli)
            .filter { it >= plantedAt }
            .distinct()
            .sorted()
        return Planting(groupId, plantedAt, times)
    }
}
