package com.finguard.ui.maple.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.finguard.R

/**
 * Maple typography. Fraunces (warm editorial serif) for display/headlines/numbers,
 * Inter for body/UI. Numbers use tabular figures so amounts always align.
 *
 * Fonts load via the GMS downloadable-fonts provider; serif/sans fallbacks hold the
 * layout until they arrive.
 */

private val provider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs
)

private val frauncesGF = GoogleFont("Fraunces")
private val interGF = GoogleFont("Inter")

val Fraunces = FontFamily(
    Font(frauncesGF, provider, FontWeight.Normal),
    Font(frauncesGF, provider, FontWeight.Normal, FontStyle.Italic),
    Font(frauncesGF, provider, FontWeight.Medium),
    Font(frauncesGF, provider, FontWeight.SemiBold),
    Font(frauncesGF, provider, FontWeight.Bold)
)

val Inter = FontFamily(
    Font(interGF, provider, FontWeight.Light),
    Font(interGF, provider, FontWeight.Normal),
    Font(interGF, provider, FontWeight.Medium),
    Font(interGF, provider, FontWeight.SemiBold)
)

/** Tabular figures — applied to every style that renders money. */
private const val TNUM = "tnum"

@Immutable
data class MapleTypography(
    val heroNumber: TextStyle,
    val display: TextStyle,
    val h1: TextStyle,
    val h2: TextStyle,
    val title: TextStyle,
    val body: TextStyle,
    val bodyEmphasis: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val number: TextStyle
)

val MapleType = MapleTypography(
    // The largest, most confident element on a screen — the daily budget / balance.
    heroNumber = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 56.sp,
        lineHeight = 60.sp,
        letterSpacing = (-0.02).em,
        fontFeatureSettings = TNUM
    ),
    display = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.02).em
    ),
    h1 = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.Medium,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.01).em
    ),
    h2 = TextStyle(
        fontFamily = Fraunces,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    title = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    body = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodyEmphasis = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    label = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.01.em
    ),
    caption = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    // Inline money/figures within UI rows.
    number = TextStyle(
        fontFamily = Inter,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = TNUM
    )
)

val LocalMapleTypography = staticCompositionLocalOf { MapleType }
