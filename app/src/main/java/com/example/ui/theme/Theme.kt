package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

/**
 * True when ChatGPT Skydive is the active companion — switches the liquid glass palette to a
 * calm, ultra-minimal bluish-purple frosted glass aesthetic.
 */
val LocalMinimalSkydiveStyle = staticCompositionLocalOf { false }

/**
 * Design tokens for the iOS Liquid Glass / Frosted Glass surface system.
 */
@Immutable
data class IosGlassTokens(
  val isDark: Boolean,
  val isSkydive: Boolean,
  val glassFillTop: Color,
  val glassFillBottom: Color,
  val glassBarFill: Color,
  val glassBorderTop: Color,
  val glassBorderBottom: Color,
  val glassHighlightSweep: Color,
  val glassShadow: Color,
  val groupedSeparator: Color,
  val ambientOrbA: Color,
  val ambientOrbB: Color,
  val ambientOrbC: Color,
  val backdropBaseTop: Color,
  val backdropBaseBottom: Color,
  val lensFill: Color,
  val lensBorder: Color,
  val activeTint: Color,
)

private val RoamiesGlassDarkTokens =
  IosGlassTokens(
    isDark = true,
    isSkydive = false,
    glassFillTop = Color(0x47FFFFFF).copy(alpha = 0.11f),
    glassFillBottom = Color(0x1E0D1B22).copy(alpha = 0.62f),
    glassBarFill = Color(0xCC0D1820),
    glassBorderTop = Color(0x52FFFFFF),
    glassBorderBottom = Color(0x1A67E8F9),
    glassHighlightSweep = Color(0x28E0FFF9),
    glassShadow = Color(0x59000000),
    groupedSeparator = Color(0x1FFFFFFF),
    ambientOrbA = Color(0x382DD4BF),
    ambientOrbB = Color(0x2C38BDF8),
    ambientOrbC = Color(0x2410B981),
    backdropBaseTop = Color(0xFF07131A),
    backdropBaseBottom = Color(0xFF090E16),
    lensFill = Color(0x2E2DD4BF),
    lensBorder = Color(0x6699F6E4),
    activeTint = MintTealAccent,
  )

private val RoamiesGlassLightTokens =
  IosGlassTokens(
    isDark = false,
    isSkydive = false,
    glassFillTop = Color(0xD9FFFFFF),
    glassFillBottom = Color(0xA6F4FAFB),
    glassBarFill = Color(0xD4F8FCFD),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x2E0F766E),
    glassHighlightSweep = Color(0x4DFFFFFF),
    glassShadow = Color(0x140F172A),
    groupedSeparator = Color(0x1A0F172A),
    ambientOrbA = Color(0x332DD4BF),
    ambientOrbB = Color(0x2E67E8F9),
    ambientOrbC = Color(0x2486EFAC),
    backdropBaseTop = Color(0xFFEAF7F6),
    backdropBaseBottom = Color(0xFFF3F6FA),
    lensFill = Color(0x260D9488),
    lensBorder = Color(0x4D0D9488),
    activeTint = LightMintTeal,
  )

private val SkydiveGlassDarkTokens =
  IosGlassTokens(
    isDark = true,
    isSkydive = true,
    glassFillTop = Color(0x1FFFFFFF),
    glassFillBottom = Color(0x9E0F1422),
    glassBarFill = Color(0xCC0E1220),
    glassBorderTop = Color(0x47FFFFFF),
    glassBorderBottom = Color(0x24818CF8),
    glassHighlightSweep = Color(0x24C7D2FE),
    glassShadow = Color(0x66020617),
    groupedSeparator = Color(0x1EFFFFFF),
    ambientOrbA = Color(0x3A60A5FA),
    ambientOrbB = Color(0x36818CF8),
    ambientOrbC = Color(0x2638BDF8),
    backdropBaseTop = Color(0xFF0A0F1E),
    backdropBaseBottom = Color(0xFF080A12),
    lensFill = Color(0x33818CF8),
    lensBorder = Color(0x66BFDBFE),
    activeTint = Color(0xFF93C5FD),
  )

private val SkydiveGlassLightTokens =
  IosGlassTokens(
    isDark = false,
    isSkydive = true,
    glassFillTop = Color(0xE0FFFFFF),
    glassFillBottom = Color(0xB3F5F7FF),
    glassBarFill = Color(0xD9F8FAFF),
    glassBorderTop = Color(0xFFFFFFFF),
    glassBorderBottom = Color(0x294F46E5),
    glassHighlightSweep = Color(0x66FFFFFF),
    glassShadow = Color(0x161E1B4B),
    groupedSeparator = Color(0x180F172A),
    ambientOrbA = Color(0x3393C5FD),
    ambientOrbB = Color(0x2EA5B4FC),
    ambientOrbC = Color(0x24BAE6FD),
    backdropBaseTop = Color(0xFFEEF2FF),
    backdropBaseBottom = Color(0xFFF6F8FC),
    lensFill = Color(0x264F46E5),
    lensBorder = Color(0x4D4F46E5),
    activeTint = Color(0xFF4F46E5),
  )

val LocalIosGlassTokens = staticCompositionLocalOf { RoamiesGlassDarkTokens }

private val RoamiesDarkScheme =
  darkColorScheme(
    primary = MintTealAccent,
    onPrimary = Color(0xFF031714),
    primaryContainer = Color(0xFF103633),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = DuoFeatherGreen,
    onSecondary = Color(0xFF041901),
    secondaryContainer = Color(0xFF153420),
    onSecondaryContainer = Color(0xFFDCFCE7),
    tertiary = WarningAmber,
    onTertiary = Color(0xFF1E1300),
    tertiaryContainer = Color(0xFF382706),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF081118),
    onBackground = Color(0xFFF4F9FA),
    surface = Color(0xFF122029),
    onSurface = Color(0xFFF4F9FA),
    surfaceVariant = Color(0xFF1A2B36),
    onSurfaceVariant = Color(0xFF9EB3BE),
    surfaceContainerLowest = Color(0xFF060B10),
    surfaceContainerLow = Color(0xFF0E1A22),
    surfaceContainer = Color(0xFF122029),
    surfaceContainerHigh = Color(0xFF1A2B36),
    surfaceContainerHighest = Color(0xFF233745),
    outline = Color(0xFF2D4352),
    outlineVariant = Color(0xFF1C2C38),
    error = ErrorCoral,
    onError = Color.White,
  )

private val RoamiesLightScheme =
  lightColorScheme(
    primary = LightMintTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F5F0),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF082F49),
    tertiary = WarningAmber,
    onTertiary = Color(0xFF1E1300),
    background = Color(0xFFF0F6F7),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE7F0F2),
    onSurfaceVariant = Color(0xFF526675),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7FBFC),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEAF2F4),
    surfaceContainerHighest = Color(0xFFD9E5E9),
    outline = Color(0xFFCAD8DE),
    outlineVariant = Color(0xFFE1EAEF),
    error = ErrorCoral,
    onError = Color.White,
  )

private val SkydiveMinimalDarkScheme =
  darkColorScheme(
    primary = Color(0xFF93C5FD),
    onPrimary = Color(0xFF091224),
    primaryContainer = Color(0xFF1F2A4A),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF818CF8),
    onSecondary = Color(0xFF0B1120),
    secondaryContainer = Color(0xFF24214C),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF061626),
    background = Color(0xFF090C14),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF131828),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1B2236),
    onSurfaceVariant = Color(0xFF9AA8BE),
    surfaceContainerLowest = Color(0xFF06080E),
    surfaceContainerLow = Color(0xFF0E1320),
    surfaceContainer = Color(0xFF131828),
    surfaceContainerHigh = Color(0xFF1B2236),
    surfaceContainerHighest = Color(0xFF242D45),
    outline = Color(0xFF28324B),
    outlineVariant = Color(0xFF1B2338),
    error = ErrorCoral,
    onError = Color.White,
  )

private val SkydiveMinimalLightScheme =
  lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEEF2FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEFF6FF),
    onSecondaryContainer = Color(0xFF1E3A8A),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = Color(0xFFF4F6FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEEF2FF),
    onSurfaceVariant = Color(0xFF5A677C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFE),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEDF1FB),
    surfaceContainerHighest = Color(0xFFDFE6F5),
    outline = Color(0xFFD5DDF0),
    outlineVariant = Color(0xFFE8EDF8),
    error = ErrorCoral,
    onError = Color.White,
  )

val RoamiesShapes =
  Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
  )

@Composable
fun RoamiesMobileTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  isSkydiveMinimal: Boolean = false,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
  val scheme =
    when {
      isSkydiveMinimal && useDark -> SkydiveMinimalDarkScheme
      isSkydiveMinimal && !useDark -> SkydiveMinimalLightScheme
      useDark -> RoamiesDarkScheme
      else -> RoamiesLightScheme
    }
  val glassTokens =
    when {
      isSkydiveMinimal && useDark -> SkydiveGlassDarkTokens
      isSkydiveMinimal && !useDark -> SkydiveGlassLightTokens
      useDark -> RoamiesGlassDarkTokens
      else -> RoamiesGlassLightTokens
    }

  MaterialTheme(
    colorScheme = scheme,
    typography = RoamiesTypography,
    shapes = RoamiesShapes,
  ) {
    CompositionLocalProvider(
      LocalContentColor provides scheme.onBackground,
      LocalMinimalSkydiveStyle provides isSkydiveMinimal,
      LocalIosGlassTokens provides glassTokens,
    ) {
      content()
    }
  }
}
