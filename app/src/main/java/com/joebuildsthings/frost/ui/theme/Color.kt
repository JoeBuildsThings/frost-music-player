package com.joebuildsthings.frost.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

class FrostPalette(
    val dark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val blobBlue: Color,
    val blobMint: Color,
    val blobPeach: Color,
    val blobSky: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentTint: Color,
    val glassTop: Color,
    val glassBottom: Color,
    val flatTop: Color,
    val flatBottom: Color,
    val glassFlat: Color,
    val edgeStrong: Color,
    val edgeFade: Color,
    val shadow: Color,
    val surface: Color,
    val scrim: Color,
    /** Icons and text drawn on top of [accent]. */
    val onAccent: Color = Color.White,
    /** The surface behind the glass; NONE keeps the frost colour fields. */
    val material: Material = Material.NONE
)

val LightPalette = FrostPalette(
    dark = false,
    bgTop = Color(0xFFEAF2FF),
    bgBottom = Color(0xFFFCF9F4),
    blobBlue = Color(0xFF8EB8FF),
    blobMint = Color(0xFF8FE3C8),
    blobPeach = Color(0xFFFFB98F),
    blobSky = Color(0xFFA5D8FF),
    ink = Color(0xFF0E1726),
    inkMuted = Color(0xFF566376),
    accent = Color(0xFF1A5FE0),
    accentTint = Color(0x1F1A5FE0),
    glassTop = Color(0xC2FFFFFF),
    glassBottom = Color(0x6BFFFFFF),
    flatTop = Color(0xB3FFFFFF),
    flatBottom = Color(0x59FFFFFF),
    glassFlat = Color(0x99FFFFFF),
    edgeStrong = Color(0xFFFFFFFF),
    edgeFade = Color(0x99FFFFFF),
    shadow = Color(0x331E3A66),
    surface = Color(0xF7FFFFFF),
    scrim = Color(0x61FFFFFF)
)

val DarkPalette = FrostPalette(
    dark = true,
    bgTop = Color(0xFF0B1220),
    bgBottom = Color(0xFF111A2B),
    blobBlue = Color(0xFF3A6FE0),
    blobMint = Color(0xFF2AA98C),
    blobPeach = Color(0xFFC9703A),
    blobSky = Color(0xFF3590C8),
    ink = Color(0xFFF1F5F9),
    inkMuted = Color(0xFFA3B0C2),
    accent = Color(0xFF3F7FF2),
    accentTint = Color(0x333F7FF2),
    glassTop = Color(0x38FFFFFF),
    glassBottom = Color(0x14FFFFFF),
    flatTop = Color(0x2EFFFFFF),
    flatBottom = Color(0x12FFFFFF),
    glassFlat = Color(0x26FFFFFF),
    edgeStrong = Color(0x80FFFFFF),
    edgeFade = Color(0x1FFFFFFF),
    shadow = Color(0x66000000),
    surface = Color(0xF21B2433),
    scrim = Color(0x80000000)
)

// Material themes. Every text colour is checked against the base and both texture tones
// (see ThemeContrastTest): body and secondary text at 4.5:1 or better.

val WalnutPalette = FrostPalette(
    dark = true,
    bgTop = Color(0xFF2B1D14),
    bgBottom = Color(0xFF24170F),
    blobBlue = Color(0xFF2B1D14),
    blobMint = Color(0xFF2B1D14),
    blobPeach = Color(0xFF2B1D14),
    blobSky = Color(0xFF2B1D14),
    ink = Color(0xFFF7EFE6),
    inkMuted = Color(0xFFD3BFAA),
    accent = Color(0xFFD9A441),
    accentTint = Color(0x33D9A441),
    glassTop = Color(0x33FFFFFF),
    glassBottom = Color(0x14FFFFFF),
    flatTop = Color(0x2BFFFFFF),
    flatBottom = Color(0x10FFFFFF),
    glassFlat = Color(0x24FFFFFF),
    edgeStrong = Color(0x73FFFFFF),
    edgeFade = Color(0x1AFFFFFF),
    shadow = Color(0x73000000),
    surface = Color(0xF2352419),
    scrim = Color(0x99000000),
    onAccent = Color(0xFF1E140C),
    material = Material.WALNUT
)

val MaplePalette = FrostPalette(
    dark = false,
    bgTop = Color(0xFFE6CBA0),
    bgBottom = Color(0xFFDCBE8E),
    blobBlue = Color(0xFFE6CBA0),
    blobMint = Color(0xFFE6CBA0),
    blobPeach = Color(0xFFE6CBA0),
    blobSky = Color(0xFFE6CBA0),
    ink = Color(0xFF2A1D10),
    inkMuted = Color(0xFF4E3A26),
    accent = Color(0xFF5E3208),
    accentTint = Color(0x245E3208),
    glassTop = Color(0xA6FFFBF4),
    glassBottom = Color(0x59FFFBF4),
    flatTop = Color(0x99FFFBF4),
    flatBottom = Color(0x4DFFFBF4),
    glassFlat = Color(0x85FFFBF4),
    edgeStrong = Color(0xFFFFFFFF),
    edgeFade = Color(0x99FFFFFF),
    shadow = Color(0x334A2E10),
    surface = Color(0xF7FFFBF4),
    scrim = Color(0x66F2E6D2),
    material = Material.MAPLE
)

val LawnPalette = FrostPalette(
    dark = false,
    bgTop = Color(0xFFA9D68E),
    bgBottom = Color(0xFF9ECC82),
    blobBlue = Color(0xFFA9D68E),
    blobMint = Color(0xFFA9D68E),
    blobPeach = Color(0xFFA9D68E),
    blobSky = Color(0xFFA9D68E),
    ink = Color(0xFF0C1F10),
    inkMuted = Color(0xFF24402A),
    accent = Color(0xFF0B3D1F),
    accentTint = Color(0x240B3D1F),
    glassTop = Color(0xA6FFFFFF),
    glassBottom = Color(0x59FFFFFF),
    flatTop = Color(0x99FFFFFF),
    flatBottom = Color(0x4DFFFFFF),
    glassFlat = Color(0x85FFFFFF),
    edgeStrong = Color(0xFFFFFFFF),
    edgeFade = Color(0x99FFFFFF),
    shadow = Color(0x33143A1C),
    surface = Color(0xF7FFFFFF),
    scrim = Color(0x66E8F5E0),
    material = Material.LAWN
)

val PitchPalette = FrostPalette(
    dark = true,
    bgTop = Color(0xFF1E5631),
    bgBottom = Color(0xFF1A4C2B),
    blobBlue = Color(0xFF1E5631),
    blobMint = Color(0xFF1E5631),
    blobPeach = Color(0xFF1E5631),
    blobSky = Color(0xFF1E5631),
    ink = Color(0xFFF4FBF6),
    inkMuted = Color(0xFFD4E8DA),
    accent = Color(0xFFFFD95C),
    accentTint = Color(0x33FFD95C),
    glassTop = Color(0x38FFFFFF),
    glassBottom = Color(0x14FFFFFF),
    flatTop = Color(0x2EFFFFFF),
    flatBottom = Color(0x12FFFFFF),
    glassFlat = Color(0x26FFFFFF),
    edgeStrong = Color(0x80FFFFFF),
    edgeFade = Color(0x1FFFFFFF),
    shadow = Color(0x66000000),
    surface = Color(0xF2163A24),
    scrim = Color(0x99000000),
    onAccent = Color(0xFF1A1A1A),
    material = Material.PITCH
)

fun paletteFor(theme: com.joebuildsthings.frost.appearance.ThemeId): FrostPalette = when (theme) {
    com.joebuildsthings.frost.appearance.ThemeId.FROST -> LightPalette
    com.joebuildsthings.frost.appearance.ThemeId.NIGHT -> DarkPalette
    com.joebuildsthings.frost.appearance.ThemeId.WALNUT -> WalnutPalette
    com.joebuildsthings.frost.appearance.ThemeId.MAPLE -> MaplePalette
    com.joebuildsthings.frost.appearance.ThemeId.LAWN -> LawnPalette
    com.joebuildsthings.frost.appearance.ThemeId.PITCH -> PitchPalette
}

val LocalPalette = staticCompositionLocalOf { LightPalette }

val OnAccent: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.onAccent

val BgTop: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.bgTop
val BgBottom: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.bgBottom
val BlobBlue: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.blobBlue
val BlobMint: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.blobMint
val BlobPeach: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.blobPeach
val BlobSky: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.blobSky
val Ink: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.ink
val InkMuted: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.inkMuted
val Accent: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val AccentTint: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.accentTint
val GlassFlat: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.glassFlat
val GlassEdgeStrong: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.edgeStrong
val GlassEdgeFade: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.edgeFade
val GlassShadow: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.shadow
val PanelSurface: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.surface
val PanelScrim: Color
    @Composable @ReadOnlyComposable get() = LocalPalette.current.scrim
