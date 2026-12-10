package org.trecho.app.domain

import java.time.LocalDate
import java.time.LocalTime

enum class SceneBiome(
    val crestImgVPort: Float,
    val trackCrestHalfWPort: Float,
    val trackBottomHalfWPort: Float,
    val crestImgVWide: Float,
    val trackCrestHalfWWide: Float,
    val trackBottomHalfWWide: Float,
    val isUrban: Boolean,
    val favorsMist: Boolean,
    val previewAccentHex: Long,
    val previewGroundHex: Long
) {
    HILLSIDE_BARRIO(
        crestImgVPort = 0.5807f,
        trackCrestHalfWPort = 0.032f,
        trackBottomHalfWPort = 0.245f,
        crestImgVWide = 0.6123f,
        trackCrestHalfWWide = 0.019f,
        trackBottomHalfWWide = 0.115f,
        isUrban = true,
        favorsMist = false,
        previewAccentHex = 0xFFE46743L,
        previewGroundHex = 0xFF4DB377L
    ),
    COASTAL_PROMENADE(
        crestImgVPort = 0.5807f,
        trackCrestHalfWPort = 0.032f,
        trackBottomHalfWPort = 0.235f,
        crestImgVWide = 0.5977f,
        trackCrestHalfWWide = 0.022f,
        trackBottomHalfWWide = 0.125f,
        isUrban = true,
        favorsMist = false,
        previewAccentHex = 0xFF2889A8L,
        previewGroundHex = 0xFFD98A64L
    ),
    FOREST_TRAIL(
        crestImgVPort = 0.5820f,
        trackCrestHalfWPort = 0.030f,
        trackBottomHalfWPort = 0.245f,
        crestImgVWide = 0.5801f,
        trackCrestHalfWWide = 0.020f,
        trackBottomHalfWWide = 0.130f,
        isUrban = false,
        favorsMist = true,
        previewAccentHex = 0xFF2F855AL,
        previewGroundHex = 0xFF3E9460L
    ),
    PARAMO_HIGHLAND(
        crestImgVPort = 0.5794f,
        trackCrestHalfWPort = 0.015f,
        trackBottomHalfWPort = 0.240f,
        crestImgVWide = 0.5801f,
        trackCrestHalfWWide = 0.011f,
        trackBottomHalfWWide = 0.145f,
        isUrban = false,
        favorsMist = true,
        previewAccentHex = 0xFFC78F32L,
        previewGroundHex = 0xFF8C9B48L
    )
}

enum class SceneTimeOfDay(val skySwatchHex: Long) {
    DAWN(0xFFF3B89AL),
    MORNING(0xFF66D1CAL),
    MIDDAY(0xFF5DCBC5L),
    GOLDEN_HOUR(0xFFE7A96EL),
    TWILIGHT_NIGHT(0xFF2A4258L)
}

enum class SceneAtmosphere {
    CLEAR,
    SOFT_MIST,
    LIGHT_DRIZZLE,
    BREEZY_PETALS,
    FIREFLIES
}

enum class ScenePaletteTone {
    CRISP_DAYLIGHT,
    WARM_OCHRE,
    SAGE_MIST,
    ROSE_TWILIGHT,
    MOONLIT_SLATE
}

enum class WalkerOutfit {
    OCHRE_VERMILION,
    SAGE_MUSTARD,
    COBALT_TERRACOTTA,
    SAND_TEAL,
    PLUM_OCHRE
}

enum class ScenicDetail {
    DISTANT_KITE,
    WIRE_BIRDS,
    FLYING_FLOCK,
    MOON_AND_STARS,
    HORIZON_MIST_BAND,
    FLOATING_DANDELIONS,
    WARM_SUNBEAMS,
    DRIFTING_LEAVES,
    FIREFLY_SWARM,
    HIGH_CLOUDS,
    WARM_HORIZON_GLOW,
    GOLDEN_POLLEN
}

data class DailySceneSpec(
    val logicalDate: LocalDate,
    val seed: Long,
    val biome: SceneBiome,
    val timeOfDay: SceneTimeOfDay,
    val atmosphere: SceneAtmosphere,
    val palette: ScenePaletteTone,
    val outfit: WalkerOutfit,
    val details: List<ScenicDetail>,
    val moonPhaseFraction: Float,
    val isMoonWaxing: Boolean,
    val isRareGiftScene: Boolean
)

/**
 * Deterministic daily landscape composer with compatibility grammar.
 * Given the same [LocalDate] (+ current local time & optional offline barometer trend),
 * always produces the exact same curated, harmonious scene with zero network access.
 */
object DailySceneEngine {

    /**
     * SplitMix64 deterministic hash of a local date.
     */
    fun seedForDate(date: LocalDate): Long {
        var z = date.toEpochDay() * 0x9E3779B97F4A7C15UL.toLong() + 0x54524543484FL
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    private fun nextRand(state: LongArray): Long {
        state[0] = state[0] + 0x9E3779B97F4A7C15UL.toLong()
        var z = state[0]
        z = (z xor (z ushr 30)) * 0xBF58476D1CE4E5B9UL.toLong()
        z = (z xor (z ushr 27)) * 0x94D049BB133111EBUL.toLong()
        return z xor (z ushr 31)
    }

    private fun pickIndex(state: LongArray, bound: Int): Int {
        if (bound <= 1) return 0
        val v = nextRand(state) ushr 1
        return (v % bound.toLong()).toInt()
    }

    fun composeForDate(
        date: LocalDate,
        localTime: LocalTime = LocalTime.of(10, 0),
        barometerFallingDrizzle: Boolean = false,
        barometerMisty: Boolean = false,
        biomeOverride: SceneBiome? = null,
        timeOverride: SceneTimeOfDay? = null,
        atmosphereOverride: SceneAtmosphere? = null
    ): DailySceneSpec {
        val baseSeed = seedForDate(date)
        val rng = longArrayOf(baseSeed)

        val isRare = (Math.floorMod(baseSeed, 25L) == 0L)

        // 1. Biome (all 4 biomes rotate deterministically across days)
        val biome = biomeOverride ?: SceneBiome.entries[pickIndex(rng, SceneBiome.entries.size)]

        // 2. Time of day (driven by real local clock unless overridden in Debug Explorer)
        val timeOfDay = timeOverride ?: CelestialCalculator.timeOfDayFor(localTime)

        // 3. Atmosphere respecting compatibility grammar + optional hardware barometer trend
        val allowedAtmospheres = compatibleAtmospheres(biome, timeOfDay)
        val atmosphere = when {
            atmosphereOverride != null -> atmosphereOverride
            barometerFallingDrizzle && SceneAtmosphere.LIGHT_DRIZZLE in allowedAtmospheres ->
                SceneAtmosphere.LIGHT_DRIZZLE
            barometerMisty && SceneAtmosphere.SOFT_MIST in allowedAtmospheres ->
                SceneAtmosphere.SOFT_MIST
            isRare && timeOfDay == SceneTimeOfDay.TWILIGHT_NIGHT ->
                SceneAtmosphere.FIREFLIES
            else -> {
                // Favor mist slightly more in mountain/forest biomes
                if (biome.favorsMist && SceneAtmosphere.SOFT_MIST in allowedAtmospheres && pickIndex(rng, 3) == 0) {
                    SceneAtmosphere.SOFT_MIST
                } else {
                    allowedAtmospheres[pickIndex(rng, allowedAtmospheres.size)]
                }
            }
        }

        // 4. Palette tone locked to time-of-day + atmosphere grammar (always harmonious!)
        val palette = compatiblePalette(timeOfDay, atmosphere, rng)

        // 5. Androgynous walker outfit
        val outfit = WalkerOutfit.entries[pickIndex(rng, WalkerOutfit.entries.size)]

        // 6. Pick 2-3 compatible scenic details without contradictions
        val pool = compatibleDetails(biome, timeOfDay, atmosphere).toMutableList()
        val desiredCount = if (isRare) 3 else (2 + pickIndex(rng, 2))
        val chosenDetails = mutableListOf<ScenicDetail>()
        while (chosenDetails.size < desiredCount && pool.isNotEmpty()) {
            val idx = pickIndex(rng, pool.size)
            chosenDetails.add(pool.removeAt(idx))
        }
        // Always include moon/stars at clear twilight/night for real lunar phase fidelity
        if (timeOfDay == SceneTimeOfDay.TWILIGHT_NIGHT &&
            atmosphere != SceneAtmosphere.LIGHT_DRIZZLE &&
            ScenicDetail.MOON_AND_STARS !in chosenDetails
        ) {
            chosenDetails.add(0, ScenicDetail.MOON_AND_STARS)
        }

        return DailySceneSpec(
            logicalDate = date,
            seed = baseSeed,
            biome = biome,
            timeOfDay = timeOfDay,
            atmosphere = atmosphere,
            palette = palette,
            outfit = outfit,
            details = chosenDetails,
            moonPhaseFraction = CelestialCalculator.moonPhaseFraction(date),
            isMoonWaxing = CelestialCalculator.isMoonWaxing(date),
            isRareGiftScene = isRare
        )
    }

    fun compatibleAtmospheres(biome: SceneBiome, time: SceneTimeOfDay): List<SceneAtmosphere> {
        return when (time) {
            SceneTimeOfDay.TWILIGHT_NIGHT -> listOf(
                SceneAtmosphere.CLEAR,
                SceneAtmosphere.SOFT_MIST,
                SceneAtmosphere.FIREFLIES,
                SceneAtmosphere.LIGHT_DRIZZLE
            )
            SceneTimeOfDay.GOLDEN_HOUR -> listOf(
                SceneAtmosphere.CLEAR,
                SceneAtmosphere.BREEZY_PETALS,
                SceneAtmosphere.FIREFLIES,
                SceneAtmosphere.SOFT_MIST
            )
            SceneTimeOfDay.DAWN -> listOf(
                SceneAtmosphere.CLEAR,
                SceneAtmosphere.SOFT_MIST,
                SceneAtmosphere.BREEZY_PETALS
            )
            SceneTimeOfDay.MORNING, SceneTimeOfDay.MIDDAY -> buildList {
                add(SceneAtmosphere.CLEAR)
                add(SceneAtmosphere.BREEZY_PETALS)
                add(SceneAtmosphere.LIGHT_DRIZZLE)
                if (biome.favorsMist) add(SceneAtmosphere.SOFT_MIST)
            }
        }
    }

    private fun compatiblePalette(
        time: SceneTimeOfDay,
        atmosphere: SceneAtmosphere,
        rng: LongArray
    ): ScenePaletteTone {
        if (time == SceneTimeOfDay.TWILIGHT_NIGHT) return ScenePaletteTone.MOONLIT_SLATE
        if (atmosphere == SceneAtmosphere.LIGHT_DRIZZLE) return ScenePaletteTone.SAGE_MIST
        return when (time) {
            SceneTimeOfDay.DAWN -> if (pickIndex(rng, 2) == 0) ScenePaletteTone.ROSE_TWILIGHT else ScenePaletteTone.WARM_OCHRE
            SceneTimeOfDay.MORNING -> if (atmosphere == SceneAtmosphere.SOFT_MIST) ScenePaletteTone.SAGE_MIST else ScenePaletteTone.CRISP_DAYLIGHT
            SceneTimeOfDay.MIDDAY -> ScenePaletteTone.CRISP_DAYLIGHT
            SceneTimeOfDay.GOLDEN_HOUR -> ScenePaletteTone.WARM_OCHRE
            SceneTimeOfDay.TWILIGHT_NIGHT -> ScenePaletteTone.MOONLIT_SLATE
        }
    }

    fun compatibleDetails(
        biome: SceneBiome,
        time: SceneTimeOfDay,
        atmosphere: SceneAtmosphere
    ): List<ScenicDetail> {
        val isNight = time == SceneTimeOfDay.TWILIGHT_NIGHT
        val isRainy = atmosphere == SceneAtmosphere.LIGHT_DRIZZLE
        return buildList {
            add(ScenicDetail.HIGH_CLOUDS)
            if (!isNight && !isRainy) {
                add(ScenicDetail.FLYING_FLOCK)
                add(ScenicDetail.GOLDEN_POLLEN)
                add(ScenicDetail.FLOATING_DANDELIONS)
                if (biome != SceneBiome.PARAMO_HIGHLAND) {
                    add(ScenicDetail.DISTANT_KITE)
                }
            }
            if ((time == SceneTimeOfDay.DAWN || time == SceneTimeOfDay.GOLDEN_HOUR) && !isRainy) {
                add(ScenicDetail.WARM_SUNBEAMS)
                add(ScenicDetail.WARM_HORIZON_GLOW)
            }
            if (biome.isUrban && !isRainy) {
                add(ScenicDetail.WIRE_BIRDS)
            }
            if (!biome.isUrban || biome == SceneBiome.HILLSIDE_BARRIO) {
                add(ScenicDetail.DRIFTING_LEAVES)
            }
            if (atmosphere == SceneAtmosphere.SOFT_MIST || biome.favorsMist) {
                add(ScenicDetail.HORIZON_MIST_BAND)
            }
            if (isNight && !isRainy) {
                add(ScenicDetail.MOON_AND_STARS)
                add(ScenicDetail.FIREFLY_SWARM)
            }
            if (time == SceneTimeOfDay.GOLDEN_HOUR && !isRainy) {
                add(ScenicDetail.FIREFLY_SWARM)
            }
        }
    }
}
