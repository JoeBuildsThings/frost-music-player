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
    val scrim: Color
)

// Frost: cold daylight gradient, icy colour fields behind translucent glass.
// Album art colours replace the blobs while a song plays (see dynamicGlow).
val LightPalette = FrostPalette(
    dark = false,
    bgTop = Color(0xFFE6F0FF),
    bgBottom = Color(0xFFF7FAFF),
    blobBlue = Color(0xFF9CC2FF),
    blobMint = Color(0xFFA6E8F2),
    blobPeach = Color(0xFFC9C6FF),
    blobSky = Color(0xFFB4DCFF),
    ink = Color(0xFF0E1726),
    inkMuted = Color(0xFF556274),
    accent = Color(0xFF2468E8),
    accentTint = Color(0x1F2468E8),
    glassTop = Color(0xC7FFFFFF),
    glassBottom = Color(0x70FFFFFF),
    flatTop = Color(0xB8FFFFFF),
    flatBottom = Color(0x5CFFFFFF),
    glassFlat = Color(0x9EFFFFFF),
    edgeStrong = Color(0xFFFFFFFF),
    edgeFade = Color(0x99FFFFFF),
    shadow = Color(0x2E1E3A66),
    surface = Color(0xF7FFFFFF),
    scrim = Color(0x61FFFFFF)
)

val DarkPalette = FrostPalette(
    dark = true,
    bgTop = Color(0xFF070D1A),
    bgBottom = Color(0xFF0D1828),
    blobBlue = Color(0xFF2F5FC4),
    blobMint = Color(0xFF1F8FA8),
    blobPeach = Color(0xFF5A4FB8),
    blobSky = Color(0xFF2C7FC0),
    ink = Color(0xFFF1F5FB),
    inkMuted = Color(0xFFA3B0C4),
    accent = Color(0xFF5B9BFF),
    accentTint = Color(0x335B9BFF),
    glassTop = Color(0x38FFFFFF),
    glassBottom = Color(0x14FFFFFF),
    flatTop = Color(0x2EFFFFFF),
    flatBottom = Color(0x12FFFFFF),
    glassFlat = Color(0x26FFFFFF),
    edgeStrong = Color(0x80FFFFFF),
    edgeFade = Color(0x1FFFFFFF),
    shadow = Color(0x66000000),
    surface = Color(0xF2192335),
    scrim = Color(0x80000000)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }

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
