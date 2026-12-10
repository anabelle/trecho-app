package org.trecho.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light: Raw cotton paper + sumi ink + celadon/pine watercolor + single warm ochre accent
val PaperCanvas = Color(0xFFF6F2EA)
val PaperVellum = Color(0xFFFCFBF7)
val PaperSurfaceSubtle = Color(0xFFEFEAE0)
val PaperSurfaceElevated = Color(0xFFE7E1D5)

val SumiInk = Color(0xFF1D201D)
val GraphiteInk = Color(0xFF5D615B)
val HairlineInk = Color(0xFFDDD6C9)

val PineInkPrimary = Color(0xFF2B4C3F)
val PineOnPrimary = Color(0xFFFCFBF7)
val PineWashContainer = Color(0xFFDCE7DF)
val PineOnWashContainer = Color(0xFF163227)

val MistWashContainer = Color(0xFFE7EBE4)
val MistOnWashContainer = Color(0xFF28312A)

val OchreAccent = Color(0xFFC67A3E)
val OchreWashContainer = Color(0xFFF5E3CF)
val OchreOnWashContainer = Color(0xFF422209)

val SoftError = Color(0xFFA64B3C)
val SoftErrorContainer = Color(0xFFF6DFDA)
val OnSoftErrorContainer = Color(0xFF4A1B14)

// Dark: Night ink wash + moonlit sage + muted ochre
val NightCanvas = Color(0xFF131513)
val NightVellum = Color(0xFF1A1D1A)
val NightSurfaceSubtle = Color(0xFF222622)
val NightSurfaceElevated = Color(0xFF2A2F2A)

val NightInk = Color(0xFFEBE6DC)
val NightMutedInk = Color(0xFFA9A69D)
val NightHairline = Color(0xFF333732)

val NightSagePrimary = Color(0xFF9AC9B0)
val NightOnPrimary = Color(0xFF0F2B1F)
val NightSageContainer = Color(0xFF213C30)
val NightOnSageContainer = Color(0xFFD2ECDC)

val NightMistContainer = Color(0xFF272D28)
val NightOnMistContainer = Color(0xFFD4DACF)

val NightOchreAccent = Color(0xFFDF9E63)
val NightOchreContainer = Color(0xFF3F2B19)
val NightOnOchreContainer = Color(0xFFF6DFC6)

@Immutable
data class TrechoArtPalette(
    val skyTop: Color,
    val skyBottom: Color,
    val sunCore: Color,
    val sunWash: Color,
    val sunDoneCore: Color,
    val cloudWash: Color,
    val mountainFar: Color,
    val hillMid: Color,
    val meadowNear: Color,
    val inkStroke: Color,
    val inkSoft: Color,
    val trailFuture: Color,
    val trailWalked: Color,
    val paperGrain: Color
)

val LightArtPalette = TrechoArtPalette(
    skyTop = Color(0xFFF9F6EE),
    skyBottom = Color(0xFFEFEAE0),
    sunCore = Color(0xFFD28647),
    sunWash = Color(0xFFEBD0B0),
    sunDoneCore = Color(0xFFC97837),
    cloudWash = Color(0xFFFCFBF7),
    mountainFar = Color(0xFFD7E0DC),
    hillMid = Color(0xFFC6D6C9),
    meadowNear = Color(0xFFB3C7B8),
    inkStroke = Color(0xFF25322A),
    inkSoft = Color(0xFF4B5A50),
    trailFuture = Color(0xFFB7B0A2),
    trailWalked = Color(0xFF2B4C3F),
    paperGrain = Color(0xFF5A4E3C)
)

val DarkArtPalette = TrechoArtPalette(
    skyTop = Color(0xFF171B18),
    skyBottom = Color(0xFF1F2520),
    sunCore = Color(0xFFDF9E63),
    sunWash = Color(0xFF563D27),
    sunDoneCore = Color(0xFFE7AA71),
    cloudWash = Color(0xFF2C332D),
    mountainFar = Color(0xFF242D28),
    hillMid = Color(0xFF2A3830),
    meadowNear = Color(0xFF32463A),
    inkStroke = Color(0xFFCFE2D6),
    inkSoft = Color(0xFF8CA194),
    trailFuture = Color(0xFF4F5750),
    trailWalked = Color(0xFF9AC9B0),
    paperGrain = Color(0xFFEBE6DC)
)

val LocalTrechoArtPalette = staticCompositionLocalOf { LightArtPalette }
