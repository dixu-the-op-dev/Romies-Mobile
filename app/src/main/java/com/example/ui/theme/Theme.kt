package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val RoamiesDarkScheme =
  darkColorScheme(
    primary = MintTealAccent,
    onPrimary = Color(0xFF041311),
    primaryContainer = Color(0xFF0F2926),
    onPrimaryContainer = PrimaryTextDark,
    secondary = CyanFrostGlow,
    onSecondary = Color(0xFF051820),
    secondaryContainer = Color(0xFF132630),
    onSecondaryContainer = PrimaryTextDark,
    tertiary = WarningAmber,
    onTertiary = Color(0xFF1D1302),
    background = DeepSpaceBg,
    onBackground = PrimaryTextDark,
    surface = ElevatedCardSurface,
    onSurface = PrimaryTextDark,
    surfaceVariant = Color(0xFF19222B),
    onSurfaceVariant = SecondaryTextDark,
    outline = SubtleCardBorder,
    error = ErrorCoral,
    onError = PrimaryTextDark,
  )

private val RoamiesLightScheme =
  lightColorScheme(
    primary = LightMintTeal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = LightText,
    secondary = LightCyan,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = LightText,
    tertiary = WarningAmber,
    onTertiary = Color.White,
    background = LightBg,
    onBackground = LightText,
    surface = LightSurface,
    onSurface = LightText,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightSecondaryText,
    outline = Color(0xFFCBD5E1),
    error = ErrorCoral,
    onError = Color.White,
  )

val RoamiesShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
  )

@Composable
fun RoamiesMobileTheme(
  themeMode: ThemeMode = ThemeMode.DARK,
  content: @Composable () -> Unit,
) {
  val useDark =
    when (themeMode) {
      ThemeMode.DARK -> true
      ThemeMode.LIGHT -> false
      ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

  MaterialTheme(
    colorScheme = if (useDark) RoamiesDarkScheme else RoamiesLightScheme,
    typography = RoamiesTypography,
    shapes = RoamiesShapes,
    content = content,
  )
}
