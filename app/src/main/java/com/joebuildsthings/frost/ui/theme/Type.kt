package com.joebuildsthings.frost.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.joebuildsthings.frost.R

/** Anybody, slightly narrow. Page titles and the playing song only. Covers Yoruba. */
val TitleFont = FontFamily(Font(R.font.anybody_title, FontWeight.Bold))

/** Onest, for everything people read. Covers Yoruba, Igbo and Hausa letters. */
val TextFont = FontFamily(
    Font(R.font.onest_regular, FontWeight.Normal),
    Font(R.font.onest_medium, FontWeight.Medium),
    Font(R.font.onest_bold, FontWeight.Bold)
)

/** The whole type scale. Screens pick from here and do not set sizes of their own. */
object FrostType {
    val page = TextStyle(fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp)
    val song = TextStyle(fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp)
    val sheet = TextStyle(fontFamily = TitleFont, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp)
    val section = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 24.sp)
    val row = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)
    val body = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp)
    val detail = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 19.sp)
    val button = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
    val tab = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)

    /** Tabular figures, so running times do not jitter. */
    val time = TextStyle(
        fontFamily = TextFont,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum"
    )
    val lyric = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 34.sp)
}

/** Gives Material's own components, and any text without a style, the same family. */
internal val FrostTypography = Typography().run {
    fun TextStyle.onest() = copy(fontFamily = TextFont, letterSpacing = 0.sp)
    copy(
        bodyLarge = bodyLarge.onest(),
        bodyMedium = bodyMedium.onest(),
        bodySmall = bodySmall.onest(),
        labelLarge = labelLarge.onest(),
        labelMedium = labelMedium.onest(),
        labelSmall = labelSmall.onest(),
        titleLarge = titleLarge.onest(),
        titleMedium = titleMedium.onest(),
        titleSmall = titleSmall.onest()
    )
}
