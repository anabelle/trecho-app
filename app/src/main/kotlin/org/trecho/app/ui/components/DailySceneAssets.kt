package org.trecho.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import org.trecho.app.R
import org.trecho.app.domain.DailySceneEngine
import org.trecho.app.domain.DailySceneSpec
import org.trecho.app.domain.SceneAtmosphere
import org.trecho.app.domain.SceneBiome
import org.trecho.app.domain.ScenePaletteTone
import org.trecho.app.domain.SceneTimeOfDay
import org.trecho.app.domain.WalkerOutfit
import org.trecho.app.service.BarometerWeatherHint
import org.trecho.app.service.rememberBarometerWeatherHint
import java.time.LocalDate
import java.time.LocalTime

data class SceneDebugOverride(
    val dateOffsetDays: Int = 0,
    val biome: SceneBiome? = null,
    val timeOfDay: SceneTimeOfDay? = null,
    val atmosphere: SceneAtmosphere? = null
) {
    val isActive: Boolean
        get() = dateOffsetDays != 0 || biome != null || timeOfDay != null || atmosphere != null
}

@DrawableRes
fun SceneBiome.worldDrawableRes(isWide: Boolean): Int = when (this) {
    SceneBiome.HILLSIDE_BARRIO -> if (isWide) R.drawable.z_world_hillside_wide else R.drawable.z_street_world
    SceneBiome.COASTAL_PROMENADE -> if (isWide) R.drawable.z_world_coastal_wide else R.drawable.z_world_coastal_port
    SceneBiome.FOREST_TRAIL -> if (isWide) R.drawable.z_world_forest_wide else R.drawable.z_world_forest_port
    SceneBiome.PARAMO_HIGHLAND -> if (isWide) R.drawable.z_world_paramo_wide else R.drawable.z_world_paramo_port
}

@DrawableRes
fun WalkerOutfit.drawableRes(): Int = when (this) {
    WalkerOutfit.OCHRE_VERMILION -> R.drawable.z_walker_back
    WalkerOutfit.SAGE_MUSTARD -> R.drawable.z_walker_outfit_sage
    WalkerOutfit.COBALT_TERRACOTTA -> R.drawable.z_walker_outfit_cobalt
    WalkerOutfit.SAND_TEAL -> R.drawable.z_walker_outfit_sand
    WalkerOutfit.PLUM_OCHRE -> R.drawable.z_walker_outfit_plum
}

/**
 * Subtle art-directed color grading preserving crisp charcoal ink outlines while transforming
 * daylight illustrations smoothly into dawn, golden hour, misty rain, or moonlit twilight.
 */
fun DailySceneSpec.worldColorFilter(): ColorFilter? {
    val m = when (palette) {
        ScenePaletteTone.CRISP_DAYLIGHT -> return null
        ScenePaletteTone.WARM_OCHRE -> ColorMatrix(
            floatArrayOf(
                1.08f, 0.04f, 0f, 0f, 10f,
                0.02f, 0.98f, 0f, 0f, 2f,
                0f, 0f, 0.84f, 0f, -8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ScenePaletteTone.ROSE_TWILIGHT -> ColorMatrix(
            floatArrayOf(
                1.06f, 0.05f, 0.03f, 0f, 12f,
                0f, 0.90f, 0.04f, 0f, -2f,
                0.03f, 0.04f, 0.96f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ScenePaletteTone.SAGE_MIST -> ColorMatrix(
            floatArrayOf(
                0.90f, 0.05f, 0.05f, 0f, 4f,
                0.04f, 0.94f, 0.04f, 0f, 4f,
                0.05f, 0.06f, 0.95f, 0f, 8f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        ScenePaletteTone.MOONLIT_SLATE -> ColorMatrix(
            floatArrayOf(
                0.62f, 0.04f, 0.08f, 0f, -14f,
                0.04f, 0.72f, 0.10f, 0f, -8f,
                0.08f, 0.10f, 0.92f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f
            )
        )
    }
    return ColorFilter.colorMatrix(m)
}

fun DailySceneSpec.skyOverlayTint(): Color = when (palette) {
    ScenePaletteTone.CRISP_DAYLIGHT -> Color.Transparent
    ScenePaletteTone.WARM_OCHRE -> Color(0xFFFFB86B).copy(alpha = 0.14f)
    ScenePaletteTone.ROSE_TWILIGHT -> Color(0xFFF39C8B).copy(alpha = 0.18f)
    ScenePaletteTone.SAGE_MIST -> Color(0xFFC8DCD9).copy(alpha = 0.22f)
    ScenePaletteTone.MOONLIT_SLATE -> Color(0xFF132438).copy(alpha = 0.34f)
}

@Composable
fun rememberDailySceneSpec(
    logicalDate: LocalDate,
    debugOverride: SceneDebugOverride = SceneDebugOverride()
): DailySceneSpec {
    val barometerHint by rememberBarometerWeatherHint()
    val effectiveDate = remember(logicalDate, debugOverride.dateOffsetDays) {
        logicalDate.plusDays(debugOverride.dateOffsetDays.toLong())
    }
    val currentTime = remember(logicalDate, debugOverride) { LocalTime.now() }
    return remember(effectiveDate, currentTime, barometerHint, debugOverride) {
        DailySceneEngine.composeForDate(
            date = effectiveDate,
            localTime = currentTime,
            barometerFallingDrizzle = barometerHint == BarometerWeatherHint.FALLING_DRIZZLE,
            barometerMisty = barometerHint == BarometerWeatherHint.LOW_MISTY,
            biomeOverride = debugOverride.biome,
            timeOverride = debugOverride.timeOfDay,
            atmosphereOverride = debugOverride.atmosphere
        )
    }
}
