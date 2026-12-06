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

// Ink neutral ramp from the design direction: quiet surfaces, one frost accent used rarely.
// The blob fields stay for source compatibility but are transparent, so nothing glows.
val LightPalette = FrostPalette(
    dark = false,
    bgTop = Color(0xFFF5F7FA),
    bgBottom = Color(0xFFF5F7FA),
    blobBlue = Color.Transparent,
    blobMint = Color.Transparent,
    blobPeach = Color.Transparent,
    blobSky = Color.Transparent,
    ink = Color(0xFF111827),
    inkMuted = Color(0xFF4B5565),
    accent = Color(0xFF1D5F99),
    accentTint = Color(0x1F1D5F99),
    glassTop = Color(0xFFFFFFFF),
    glassBottom = Color(0xFFFFFFFF),
    flatTop = Color(0xFFFFFFFF),
    flatBottom = Color(0xFFFFFFFF),
    glassFlat = Color(0xFFFFFFFF),
    edgeStrong = Color(0x14111827),
    edgeFade = Color(0x14111827),
    shadow = Color(0x14111827),
    surface = Color(0xFFFFFFFF),
    scrim = Color(0xF0F5F7FA)
)

val DarkPalette = FrostPalette(
    dark = true,
    bgTop = Color(0xFF0B0D14),
    bgBottom = Color(0xFF0B0D14),
    blobBlue = Color.Transparent,
    blobMint = Color.Transparent,
    blobPeach = Color.Transparent,
    blobSky = Color.Transparent,
    ink = Color(0xFFEEF0F5),
    inkMuted = Color(0xFFA3A9B8),
    accent = Color(0xFF3B8BD4),
    accentTint = Color(0x293B8BD4),
    glassTop = Color(0xFF11141C),
    glassBottom = Color(0xFF11141C),
    flatTop = Color(0xFF11141C),
    flatBottom = Color(0xFF11141C),
    glassFlat = Color(0xFF11141C),
    edgeStrong = Color(0x14EEF0F5),
    edgeFade = Color(0x14EEF0F5),
    shadow = Color(0x33000000),
    surface = Color(0xFF1A1E28),
    scrim = Color(0xF00B0D14)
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
