package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AppShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(22.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

private fun colorSchemeFor(style: AppThemeStyle, dark: Boolean): ColorScheme =
  when (style) {
    AppThemeStyle.WHITE_ORANGE -> if (dark) {
      darkColorScheme(
        primary = WhiteOrangePrimaryDark,
        onPrimary = WhiteOrangeOnPrimaryDark,
        primaryContainer = WhiteOrangePrimaryContainerDark,
        onPrimaryContainer = WhiteOrangeOnPrimaryContainerDark,
        secondary = WhiteOrangeSecondaryDark,
        onSecondary = WhiteOrangeOnSecondaryDark,
        secondaryContainer = WhiteOrangeSecondaryContainerDark,
        onSecondaryContainer = WhiteOrangeOnSecondaryContainerDark,
        tertiary = WhiteOrangeTertiaryLight,
        background = WhiteOrangeBgDark,
        onBackground = Color(0xFFFAF5F0),
        surface = WhiteOrangeSurfaceDark,
        onSurface = Color(0xFFFAF5F0),
        surfaceVariant = WhiteOrangeSurfaceVariantDark,
        onSurfaceVariant = Color(0xFFD6C5B8),
        outline = WhiteOrangeOutlineDark,
      )
    } else {
      lightColorScheme(
        primary = WhiteOrangePrimaryLight,
        onPrimary = WhiteOrangeOnPrimaryLight,
        primaryContainer = WhiteOrangePrimaryContainerLight,
        onPrimaryContainer = WhiteOrangeOnPrimaryContainerLight,
        secondary = WhiteOrangeSecondaryLight,
        onSecondary = WhiteOrangeOnSecondaryLight,
        secondaryContainer = WhiteOrangeSecondaryContainerLight,
        onSecondaryContainer = WhiteOrangeOnSecondaryContainerLight,
        tertiary = WhiteOrangeTertiaryLight,
        background = WhiteOrangeBgLight,
        onBackground = Color(0xFF1A1614),
        surface = WhiteOrangeSurfaceLight,
        onSurface = Color(0xFF1A1614),
        surfaceVariant = WhiteOrangeSurfaceVariantLight,
        onSurfaceVariant = Color(0xFF6B5B50),
        outline = WhiteOrangeOutlineLight,
      )
    }

    AppThemeStyle.APRICOT_MINIMAL -> if (dark) {
      darkColorScheme(
        primary = ApricotPrimaryDark,
        onPrimary = Color(0xFF431407),
        primaryContainer = ApricotPrimaryContainerDark,
        onPrimaryContainer = Color(0xFFFFEDD5),
        secondary = ApricotSecondaryDark,
        onSecondary = Color(0xFF422006),
        secondaryContainer = Color(0xFF78350F),
        onSecondaryContainer = Color(0xFFFEF3C7),
        background = ApricotBgDark,
        onBackground = Color(0xFFFAF3EC),
        surface = ApricotSurfaceDark,
        onSurface = Color(0xFFFAF3EC),
        surfaceVariant = ApricotSurfaceVariantDark,
        onSurfaceVariant = Color(0xFFD9C6B8),
        outline = Color(0xFF543F31),
      )
    } else {
      lightColorScheme(
        primary = ApricotPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = ApricotPrimaryContainerLight,
        onPrimaryContainer = ApricotOnPrimaryContainerLight,
        secondary = ApricotSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = ApricotSecondaryContainerLight,
        onSecondaryContainer = Color(0xFF451A03),
        background = ApricotBgLight,
        onBackground = Color(0xFF231810),
        surface = Color.White,
        onSurface = Color(0xFF231810),
        surfaceVariant = ApricotSurfaceVariantLight,
        onSurfaceVariant = Color(0xFF735D4E),
        outline = Color(0xFFEED8C7),
      )
    }

    AppThemeStyle.SUNSET_AMBER -> if (dark) {
      darkColorScheme(
        primary = SunsetPrimaryDark,
        onPrimary = Color(0xFF451200),
        primaryContainer = SunsetPrimaryContainerDark,
        onPrimaryContainer = Color(0xFFFFE4D6),
        secondary = SunsetSecondaryDark,
        onSecondary = Color(0xFF422006),
        secondaryContainer = Color(0xFF78350F),
        onSecondaryContainer = Color(0xFFFEF3C7),
        background = SunsetBgDark,
        onBackground = Color(0xFFFAF2ED),
        surface = SunsetSurfaceDark,
        onSurface = Color(0xFFFAF2ED),
        surfaceVariant = SunsetSurfaceVariantDark,
        onSurfaceVariant = Color(0xFFD9C2B4),
        outline = Color(0xFF52392F),
      )
    } else {
      lightColorScheme(
        primary = SunsetPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = SunsetPrimaryContainerLight,
        onPrimaryContainer = SunsetOnPrimaryContainerLight,
        secondary = SunsetSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = SunsetSecondaryContainerLight,
        onSecondaryContainer = Color(0xFF451A03),
        background = SunsetBgLight,
        onBackground = Color(0xFF24160E),
        surface = Color.White,
        onSurface = Color(0xFF24160E),
        surfaceVariant = SunsetSurfaceVariantLight,
        onSurfaceVariant = Color(0xFF6B5347),
        outline = Color(0xFFEBD6C8),
      )
    }

    AppThemeStyle.CHARCOAL_ORANGE -> if (dark) {
      darkColorScheme(
        primary = CharcoalPrimaryDark,
        onPrimary = Color(0xFF331400),
        primaryContainer = CharcoalPrimaryContainerDark,
        onPrimaryContainer = Color(0xFFFFE5D4),
        secondary = CharcoalSecondaryDark,
        onSecondary = Color(0xFF111827),
        secondaryContainer = Color(0xFF374151),
        onSecondaryContainer = Color(0xFFF3F4F6),
        background = CharcoalBgDark,
        onBackground = Color(0xFFF9FAFB),
        surface = CharcoalSurfaceDark,
        onSurface = Color(0xFFF9FAFB),
        surfaceVariant = CharcoalSurfaceVariantDark,
        onSurfaceVariant = Color(0xFFD1D5DB),
        outline = Color(0xFF3F4552),
      )
    } else {
      lightColorScheme(
        primary = CharcoalPrimaryLight,
        onPrimary = Color.White,
        primaryContainer = CharcoalPrimaryContainerLight,
        onPrimaryContainer = CharcoalOnPrimaryContainerLight,
        secondary = CharcoalSecondaryLight,
        onSecondary = Color.White,
        secondaryContainer = CharcoalSecondaryContainerLight,
        onSecondaryContainer = Color(0xFF111827),
        background = CharcoalBgLight,
        onBackground = Color(0xFF111827),
        surface = Color.White,
        onSurface = Color(0xFF111827),
        surfaceVariant = CharcoalSurfaceVariantLight,
        onSurfaceVariant = Color(0xFF4B5563),
        outline = Color(0xFFE5E7EB),
      )
    }
  }

@Composable
fun HaloClientNusaTheme(
  themeStyle: AppThemeStyle = AppThemeStyle.WHITE_ORANGE,
  appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.LIGHT,
  content: @Composable () -> Unit,
) {
  val isDark =
    when (appearanceMode) {
      ThemeAppearanceMode.SYSTEM -> isSystemInDarkTheme()
      ThemeAppearanceMode.LIGHT -> false
      ThemeAppearanceMode.DARK -> true
    }

  MaterialTheme(
    colorScheme = colorSchemeFor(themeStyle, isDark),
    typography = Typography,
    shapes = AppShapes,
    content = content,
  )
}
