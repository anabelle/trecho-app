package org.trecho.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

private val LightGalleryScheme = lightColorScheme(
    primary = PineInkPrimary,
    onPrimary = PineOnPrimary,
    primaryContainer = PineWashContainer,
    onPrimaryContainer = PineOnWashContainer,
    secondary = GraphiteInk,
    secondaryContainer = MistWashContainer,
    onSecondaryContainer = MistOnWashContainer,
    tertiary = OchreAccent,
    tertiaryContainer = OchreWashContainer,
    onTertiaryContainer = OchreOnWashContainer,
    background = PaperCanvas,
    surface = PaperVellum,
    surfaceContainerLowest = PaperVellum,
    surfaceContainerLow = PaperVellum,
    surfaceContainer = PaperSurfaceSubtle,
    surfaceContainerHigh = PaperSurfaceElevated,
    onBackground = SumiInk,
    onSurface = SumiInk,
    onSurfaceVariant = GraphiteInk,
    outlineVariant = HairlineInk,
    error = SoftError,
    errorContainer = SoftErrorContainer,
    onErrorContainer = OnSoftErrorContainer
)

private val DarkGalleryScheme = darkColorScheme(
    primary = NightSagePrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightSageContainer,
    onPrimaryContainer = NightOnSageContainer,
    secondaryContainer = NightMistContainer,
    onSecondaryContainer = NightOnMistContainer,
    tertiary = NightOchreAccent,
    tertiaryContainer = NightOchreContainer,
    onTertiaryContainer = NightOnOchreContainer,
    background = NightCanvas,
    surface = NightVellum,
    surfaceContainerLowest = NightVellum,
    surfaceContainerLow = NightVellum,
    surfaceContainer = NightSurfaceSubtle,
    surfaceContainerHigh = NightSurfaceElevated,
    onBackground = NightInk,
    onSurface = NightInk,
    onSurfaceVariant = NightMutedInk,
    outlineVariant = NightHairline
)

@Composable
fun TrechoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkGalleryScheme
        else -> LightGalleryScheme
    }

    val artPalette = if (darkTheme) DarkArtPalette else LightArtPalette

    CompositionLocalProvider(LocalTrechoArtPalette provides artPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typographyFor(LocalConfiguration.current.locales[0]?.language),
            content = content
        )
    }
}

// Joined scripts (Arabic, Devanagari) get no tracking from the text engine, but Compose still
// measures with our negative letterSpacing → the box comes out too narrow and words split
// mid-word ("الإعدادا / ت"). Drop tracking for those languages.
private val UNTRACKED_LANGUAGES = setOf("ar", "hi")

private fun typographyFor(language: String?) =
    if (language !in UNTRACKED_LANGUAGES) TrechoTypography
    else with(TrechoTypography) {
        fun TextStyle.flat() = copy(letterSpacing = 0.sp)
        copy(
            displayLarge = displayLarge.flat(), displayMedium = displayMedium.flat(), displaySmall = displaySmall.flat(),
            headlineLarge = headlineLarge.flat(), headlineMedium = headlineMedium.flat(), headlineSmall = headlineSmall.flat(),
            titleLarge = titleLarge.flat(), titleMedium = titleMedium.flat(), titleSmall = titleSmall.flat(),
            bodyLarge = bodyLarge.flat(), bodyMedium = bodyMedium.flat(), bodySmall = bodySmall.flat(),
            labelLarge = labelLarge.flat(), labelMedium = labelMedium.flat(), labelSmall = labelSmall.flat()
        )
    }
