package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

/**
 * iOS-inspired typography system using bundled local fonts:
 * - Plus Jakarta Sans → SF Pro Display aesthetic (tight negative tracking, clean geometric rounds)
 * - DM Sans → SF Pro Text aesthetic (crisp optical readability on frosted glass surfaces)
 * - JetBrains Mono → SF Mono aesthetic (tabular numerals for live metrics & telemetry)
 */
val IosDisplayFontFamily =
  FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
    Font(R.font.plus_jakarta_sans, FontWeight.ExtraBold),
  )

val IosTextFontFamily =
  FontFamily(
    Font(R.font.dm_sans, FontWeight.Normal),
    Font(R.font.dm_sans, FontWeight.Medium),
    Font(R.font.dm_sans, FontWeight.SemiBold),
    Font(R.font.dm_sans, FontWeight.Bold),
  )

val JetBrainsMonoFontFamily =
  FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.Bold),
  )

// Legacy aliases mapped cleanly onto the iOS font system so existing call sites stay cohesive
val OutfitFontFamily = IosDisplayFontFamily
val SpaceGroteskFontFamily = IosDisplayFontFamily
val InterFontFamily = IosTextFontFamily

val RoamiesTypography =
  Typography(
    // iOS Large Title (34sp equivalent scaled comfortably for Android density)
    displaySmall =
      TextStyle(
        fontFamily = IosDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
      ),
    // iOS Title 1
    headlineMedium =
      TextStyle(
        fontFamily = IosDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.5).sp,
      ),
    // iOS Title 2
    headlineSmall =
      TextStyle(
        fontFamily = IosDisplayFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.4).sp,
      ),
    // iOS Title 3
    titleLarge =
      TextStyle(
        fontFamily = IosDisplayFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
      ),
    // iOS Headline
    titleMedium =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.25).sp,
      ),
    // iOS Subheadline Bold
    titleSmall =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.15).sp,
      ),
    // iOS Body
    bodyLarge =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp,
      ),
    // iOS Callout / Subheadline
    bodyMedium =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = (-0.1).sp,
      ),
    // iOS Footnote
    bodySmall =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
      ),
    // iOS Button / Pill Label
    labelLarge =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.1).sp,
      ),
    // iOS Caption 1 (tabular numeric safe)
    labelMedium =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.05.sp,
        fontFeatureSettings = "tnum",
      ),
    // iOS Caption 2 / Uppercase Section Header
    labelSmall =
      TextStyle(
        fontFamily = IosTextFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        letterSpacing = 0.15.sp,
        fontFeatureSettings = "tnum",
      ),
  )
