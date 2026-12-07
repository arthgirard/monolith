package com.monolith.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.monolith.app.R

val MonolithFontFamily = FontFamily(
    Font(R.font.geist_regular, FontWeight.Normal),
    Font(R.font.geist_medium, FontWeight.Medium),
    Font(R.font.geist_semibold, FontWeight.SemiBold),
    Font(R.font.geist_bold, FontWeight.Bold),
)

/**
 * Monospace as a material for data only: durations, counts, codes, one-word states ("blocked")
 * and the waiver's copy-typing target. Never headings or body copy, where Geist stays. Fixed width also keeps a ticking streak from shifting its neighbours.
 */
val MonolithMonoFamily = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
)

/**
 * The brand voice: the "monolith" wordmark and the blocked app's name on the wall. Geist like
 * every other line, so word and mark share one geometry and the app speaks with one voice; set
 * Medium, light enough to let the mark lead, and tracked in a little, as display type wants.
 */
val MonolithBrandStyle = TextStyle(
    fontFamily = MonolithFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 22.sp,
    letterSpacing = (-0.025).em,
)

/**
 * One scale for the whole app: 12, 14, 16, 20, 24, 32 and 40, three weights (Normal, Medium,
 * SemiBold). Material's slots that would add a size of their own (45, 36, 30, 11) are folded onto
 * the nearest step, and screens take a slot rather than setting a size of their own, so a screen
 * never ends up with seven sizes on it.
 */
val MonolithTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
    ),
    // The period's one number on Progress.
    displaySmall = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 40.sp,
        lineHeight = 48.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
    ),
    // Screen titles: tight tracking, as the mockups set them.
    headlineSmall = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.48).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        letterSpacing = 0.5.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = MonolithFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
)

/**
 * Tabular figures. Geist's default numerals are proportional, so a value that ticks -- a streak
 * counting up, a countdown counting down -- reflows every time a 1 replaces a 4, and the text
 * around it jitters. This is also the app's "this is data, not prose" signal: the design
 * direction asks for monospace on figures, and Geist's `tnum` gets the even rhythm without
 * shipping a second font family.
 */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

/** This style set in [MonolithMonoFamily], for figures and codes. */
fun TextStyle.mono(): TextStyle = copy(fontFamily = MonolithMonoFamily)
