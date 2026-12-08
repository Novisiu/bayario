package io.github.novisiu.bayario.core

import java.time.Duration

/**
 * Single source of truth for the PokeMMO berry mechanics.
 *
 * If the game changes growth times, watering limits or the berry lists,
 * this is the only file that needs editing. Everything else (plan, alarms,
 * UI) is derived from these values.
 */
object BerryConfig {

    /** Soil drops right after planting. */
    const val DROPS_AFTER_PLANTING: Int = 2

    /** Soil drops right after watering (the maximum). */
    const val DROPS_MAX: Int = 5

    /**
     * After a watering the soil stays at 5/5 for about this long.
     * Watering again inside this period waterlogs the soil and costs 1 berry.
     */
    val WATERLOG_PERIOD: Duration = Duration.ofHours(3)

    /** Ripe berries can be harvested without loss for this long after ripening. */
    val HARVEST_LOSSLESS: Duration = Duration.ofHours(7)

    /** Ripe berries wither (and can no longer be harvested) this long after ripening. */
    val WITHER_AFTER: Duration = Duration.ofHours(8)

    /** How long before the end of the lossless harvest the "last hour" warning starts. */
    val LAST_CALL_BEFORE_LOSSLESS_END: Duration = Duration.ofHours(1)

    /** Default minutes before a watering deadline for the "last chance" alert. */
    const val DEFAULT_WARNING_MINUTES: Int = 30

    /*
     * Berry names: English, the Spanish (Spain) translation and Simplified Chinese, as the
     * game shows them. To add a language, add a field to [Berry] and fill it here.
     */
    val groups: List<BerryGroup> = listOf(
        group(
            id = "h16",
            growthHours = 16,
            firstLimitHours = 7,
            limitHours = 12,
            featured = listOf("Cheri", "Pecha", "Oran", "Razz"),
            berries = listOf(
                Berry("Cheri", "Zreza", "樱子果"), Berry("Chesto", "Atania", "零余果"), Berry("Pecha", "Meloc", "桃桃果"),
                Berry("Rawst", "Safre", "莓莓果"), Berry("Aspear", "Perasi", "利木果"), Berry("Oran", "Aranja", "橙橙果"),
                Berry("Persim", "Caquic", "柿仔果"), Berry("Nanab", "Latano", "蕉香果"), Berry("Bluk", "Oram", "墨莓果"),
                Berry("Razz", "Frambu", "蔓莓果"), Berry("Pinap", "Pinia", "凰梨果"), Berry("Wepear", "Peragu", "西梨果"),
            ),
        ),
        group(
            id = "h20",
            growthHours = 20,
            firstLimitHours = 7,
            limitHours = 12,
            featured = listOf("Leppa", "Figy", "Wiki", "Cornn"),
            berries = listOf(
                Berry("Leppa", "Zanama", "苹野果"), Berry("Figy", "Higog", "勿花果"), Berry("Wiki", "Wiki", "异奇果"),
                Berry("Mago", "Ango", "芒芒果"), Berry("Aguav", "Guaya", "乐芭果"), Berry("Iapapa", "Pabaya", "芭亚果"),
                Berry("Cornn", "Mais", "玉黍果"), Berry("Magost", "Aostan", "岳竹果"), Berry("Rabuta", "Rautan", "茸丹果"),
                Berry("Nomel", "Monli", "檬柠果"), Berry("Belue", "Andano", "靛莓果"),
            ),
        ),
        group(
            id = "h42",
            growthHours = 42,
            firstLimitHours = 8,
            limitHours = 15,
            featured = listOf("Pamtre", "Durin", "Babiri", "Enigma"),
            berries = listOf(
                Berry("Occa", "Caoca", "巧可果"), Berry("Passho", "Pasio", "千香果"), Berry("Wacan", "Gualot", "烛木果"),
                Berry("Rindo", "Tamar", "罗子果"), Berry("Yache", "Rimoya", "番荔果"), Berry("Chople", "Pomaro", "莲蒲果"),
                Berry("Kebia", "Kebia", "通通果"), Berry("Shuca", "Acardo", "腰木果"), Berry("Coba", "Kouba", "棱瓜果"),
                Berry("Payapa", "Payapa", "福禄果"), Berry("Tanga", "Yecana", "扁樱果"), Berry("Charti", "Alcho", "草蚕果"),
                Berry("Kasib", "Drasi", "佛柑果"), Berry("Haban", "Anjiro", "莓榴果"), Berry("Colbur", "Dillo", "刺耳果"),
                Berry("Babiri", "Baribá", "霹霹果"), Berry("Chilan", "Chilan", "灯浆果"), Berry("Spelon", "Wikano", "刺角果"),
                Berry("Pamtre", "Plama", "椰木果"), Berry("Watmel", "Sambia", "瓜西果"), Berry("Durin", "Rudion", "金枕果"),
                Berry("Enigma", "Enigma", "谜芝果"),
            ),
        ),
        group(
            id = "h44",
            growthHours = 44,
            firstLimitHours = 8,
            limitHours = 15,
            featured = listOf("Sitrus", "Lum", "Kelpsy", "Qualot"),
            berries = listOf(
                Berry("Pomeg", "Grana", "榴石果"), Berry("Kelpsy", "Algama", "藻根果"), Berry("Qualot", "Ispero", "比巴果"),
                Berry("Hondew", "Meluce", "哈密果"), Berry("Grepa", "Uvav", "萄葡果"), Berry("Tamato", "Tamate", "茄番果"),
                Berry("Lum", "Ziuela", "木子果"), Berry("Sitrus", "Zidra", "文柚果"), Berry("Micle", "Lagro", "奇秘果"),
                Berry("Custap", "Chiri", "释陀果"), Berry("Jaboca", "Jaboca", "嘉珍果"), Berry("Rowap", "Magua", "雾莲果"),
            ),
        ),
        group(
            id = "h67",
            growthHours = 67,
            firstLimitHours = 8,
            limitHours = 15,
            featured = listOf("Liechi", "Salac", "Lansat", "Starf"),
            berries = listOf(
                Berry("Liechi", "Lichi", "枝荔果"), Berry("Ganlon", "Gonlan", "龙睛果"), Berry("Salac", "Aslac", "沙鳞果"),
                Berry("Petaya", "Yapati", "龙火果"), Berry("Apicot", "Aricoc", "杏仔果"), Berry("Lansat", "Zonlan", "兰萨果"),
                Berry("Starf", "Arabol", "星桃果"),
            ),
        ),
    )

    /** [featured] are English names of berries in [berries], shown in the collapsed card. */
    private fun group(
        id: String,
        growthHours: Long,
        firstLimitHours: Long,
        limitHours: Long,
        featured: List<String>,
        berries: List<Berry>,
    ): BerryGroup = BerryGroup(
        id = id,
        growth = Duration.ofHours(growthHours),
        firstLimit = Duration.ofHours(firstLimitHours),
        limit = Duration.ofHours(limitHours),
        featured = featured.map { name ->
            berries.firstOrNull { it.en == name }
                ?: throw IllegalArgumentException("Featured berry $name is not in group $id")
        },
        berries = berries,
    )

    /** Returns the group with the given [id]. Throws if it does not exist. */
    fun group(id: String): BerryGroup =
        groups.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Unknown berry group: $id")
}

/**
 * One growth-time group of berries.
 *
 * @property id stable identifier used for persistence and alarms (never shown to the user).
 * @property growth time from planting until the berries are ripe (G).
 * @property firstLimit maximum time from planting until the first watering (L0).
 * @property limit maximum time between two waterings (L).
 * @property featured berries shown in the collapsed card.
 * @property berries full list, shown under "See all berries".
 */
data class BerryGroup(
    val id: String,
    val growth: Duration,
    val firstLimit: Duration,
    val limit: Duration,
    val featured: List<Berry>,
    val berries: List<Berry>,
) {
    init {
        require(!growth.isNegative && !growth.isZero) { "growth must be positive" }
        require(!firstLimit.isNegative && !firstLimit.isZero) { "firstLimit must be positive" }
        require(limit > BerryConfig.WATERLOG_PERIOD) { "limit must be longer than the waterlog period" }
        require(berries.isNotEmpty()) { "berries must not be empty" }
        require(berries.containsAll(featured)) { "featured berries must be part of berries" }
    }

    /** Growth time in whole hours, for labels such as "44 h". */
    val growthHours: Long get() = growth.toHours()
}

/**
 * One berry, with its name in each language of the app. English and Spanish without the word
 * "Berry"/"Baya" (Cheri, Zreza); Chinese names already end in 果 (樱子果).
 * Spanish names are the Spain translation the game uses.
 */
data class Berry(val en: String, val es: String, val zh: String) {

    /** Name for the app language tag ("en", "es", "zh"). Other languages fall back to English. */
    fun name(language: String): String = when (language) {
        "es" -> es
        "zh" -> zh
        else -> en
    }
}
