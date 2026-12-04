package com.joebuildsthings.frost.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.joebuildsthings.frost.R

/**
 * IBM Plex, bundled (OFL, see licenses/OFL-IBMPlex.txt) and subset to Latin. Only Regular and
 * Medium ship: every heavier weight maps to Medium, so headings stay at 500 by design.
 * Scripts outside the subset fall back to the system font.
 */
val PlexSans = FontFamily(
    Font(R.font.plex_sans_regular, FontWeight.Normal),
    Font(R.font.plex_sans_medium, FontWeight.Medium),
    Font(R.font.plex_sans_medium, FontWeight.SemiBold),
    Font(R.font.plex_sans_medium, FontWeight.Bold),
    Font(R.font.plex_sans_medium, FontWeight.ExtraBold),
    Font(R.font.plex_sans_medium, FontWeight.Black)
)

val PlexMono = FontFamily(Font(R.font.plex_mono_regular, FontWeight.Normal))

private fun TextStyle.plex() = copy(fontFamily = PlexSans)

val FrostTypography: Typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.plex(),
        displayMedium = t.displayMedium.plex(),
        displaySmall = t.displaySmall.plex(),
        headlineLarge = t.headlineLarge.plex(),
        headlineMedium = t.headlineMedium.plex(),
        headlineSmall = t.headlineSmall.plex(),
        titleLarge = t.titleLarge.plex(),
        titleMedium = t.titleMedium.plex(),
        titleSmall = t.titleSmall.plex(),
        bodyLarge = t.bodyLarge.plex(),
        bodyMedium = t.bodyMedium.plex(),
        bodySmall = t.bodySmall.plex(),
        labelLarge = t.labelLarge.plex(),
        labelMedium = t.labelMedium.plex(),
        labelSmall = t.labelSmall.plex()
    )
}
