package com.example.ui.theme

import androidx.compose.ui.graphics.Color

enum class AppThemeStyle(
  val displayName: String,
  val subtitle: String,
  val previewPrimary: Color,
  val previewSecondary: Color,
) {
  WHITE_ORANGE(
    displayName = "Putih & Oranye",
    subtitle = "Putih bersih dengan aksen oranye presisi",
    previewPrimary = Color(0xFFE65100),
    previewSecondary = Color(0xFFFF8A3D),
  ),
  APRICOT_MINIMAL(
    displayName = "Oranye Pastel",
    subtitle = "Putih gading lembut & oranye hangat",
    previewPrimary = Color(0xFFEA580C),
    previewSecondary = Color(0xFFFDBA74),
  ),
  SUNSET_AMBER(
    displayName = "Oranye & Emas",
    subtitle = "Putih terang dengan aksen oranye keemasan",
    previewPrimary = Color(0xFFD9480F),
    previewSecondary = Color(0xFFF59E0B),
  ),
  CHARCOAL_ORANGE(
    displayName = "Oranye Kontras",
    subtitle = "Putih arsitektural & oranye tegas",
    previewPrimary = Color(0xFFFF6B00),
    previewSecondary = Color(0xFF1F2937),
  ),
}

enum class ThemeAppearanceMode(val label: String) {
  LIGHT("Mode Terang"),
  DARK("Mode Gelap"),
  SYSTEM("Ikuti Sistem"),
}

// 1. Putih & Oranye (Default — High-Precision Architectural White & Signal Orange)
val WhiteOrangePrimaryLight = Color(0xFFE65100)          // Rich vibrant orange (WCAG AA+ with white text)
val WhiteOrangeOnPrimaryLight = Color(0xFFFFFFFF)
val WhiteOrangePrimaryContainerLight = Color(0xFFFFEDE0) // Crisp warm orange tint
val WhiteOrangeOnPrimaryContainerLight = Color(0xFF5C1D00)
val WhiteOrangeSecondaryLight = Color(0xFFF97316)        // Bright energetic orange
val WhiteOrangeOnSecondaryLight = Color(0xFFFFFFFF)
val WhiteOrangeSecondaryContainerLight = Color(0xFFFFF5EB)
val WhiteOrangeOnSecondaryContainerLight = Color(0xFF7C2D12)
val WhiteOrangeTertiaryLight = Color(0xFFFB923C)
val WhiteOrangeBgLight = Color(0xFFFAFAFC)               // Ultra-clean porcelain white
val WhiteOrangeSurfaceLight = Color(0xFFFFFFFF)          // Pure crisp white cards
val WhiteOrangeSurfaceVariantLight = Color(0xFFF5EFEA)   // Soft warm alabaster
val WhiteOrangeOutlineLight = Color(0xFFEBD9CA)

val WhiteOrangePrimaryDark = Color(0xFFFF8A3D)
val WhiteOrangeOnPrimaryDark = Color(0xFF3D1300)
val WhiteOrangePrimaryContainerDark = Color(0xFF7C2D12)
val WhiteOrangeOnPrimaryContainerDark = Color(0xFFFFE4CE)
val WhiteOrangeSecondaryDark = Color(0xFFFDBA74)
val WhiteOrangeOnSecondaryDark = Color(0xFF431407)
val WhiteOrangeSecondaryContainerDark = Color(0xFF5C220A)
val WhiteOrangeOnSecondaryContainerDark = Color(0xFFFFEDD5)
val WhiteOrangeBgDark = Color(0xFF12100E)
val WhiteOrangeSurfaceDark = Color(0xFF1C1815)
val WhiteOrangeSurfaceVariantDark = Color(0xFF2B231E)
val WhiteOrangeOutlineDark = Color(0xFF4A3B31)

// 2. Oranye Pastel
val ApricotPrimaryLight = Color(0xFFEA580C)
val ApricotPrimaryContainerLight = Color(0xFFFFEDD5)
val ApricotOnPrimaryContainerLight = Color(0xFF431407)
val ApricotSecondaryLight = Color(0xFFF59E0B)
val ApricotSecondaryContainerLight = Color(0xFFFFFBEB)
val ApricotBgLight = Color(0xFFFFFCF8)
val ApricotSurfaceVariantLight = Color(0xFFFAF0E6)

val ApricotPrimaryDark = Color(0xFFFB923C)
val ApricotPrimaryContainerDark = Color(0xFF9A3412)
val ApricotSecondaryDark = Color(0xFFFCD34D)
val ApricotBgDark = Color(0xFF17120E)
val ApricotSurfaceDark = Color(0xFF221A14)
val ApricotSurfaceVariantDark = Color(0xFF33261D)

// 3. Oranye & Emas
val SunsetPrimaryLight = Color(0xFFD9480F)
val SunsetPrimaryContainerLight = Color(0xFFFFE8DF)
val SunsetOnPrimaryContainerLight = Color(0xFF4A1500)
val SunsetSecondaryLight = Color(0xFFD97706)
val SunsetSecondaryContainerLight = Color(0xFFFEF3C7)
val SunsetBgLight = Color(0xFFFCFAF8)
val SunsetSurfaceVariantLight = Color(0xFFF6EEE8)

val SunsetPrimaryDark = Color(0xFFFF7A45)
val SunsetPrimaryContainerDark = Color(0xFF8C2D05)
val SunsetSecondaryDark = Color(0xFFFBBF24)
val SunsetBgDark = Color(0xFF15100D)
val SunsetSurfaceDark = Color(0xFF201813)
val SunsetSurfaceVariantDark = Color(0xFF30241D)

// 4. Oranye Kontras
val CharcoalPrimaryLight = Color(0xFFFF6B00)
val CharcoalPrimaryContainerLight = Color(0xFFFFEAD9)
val CharcoalOnPrimaryContainerLight = Color(0xFF4D1D00)
val CharcoalSecondaryLight = Color(0xFF1F2937)
val CharcoalSecondaryContainerLight = Color(0xFFF3F4F6)
val CharcoalBgLight = Color(0xFFFFFFFF)
val CharcoalSurfaceVariantLight = Color(0xFFF4F4F5)

val CharcoalPrimaryDark = Color(0xFFFF8533)
val CharcoalPrimaryContainerDark = Color(0xFF803300)
val CharcoalSecondaryDark = Color(0xFFE5E7EB)
val CharcoalBgDark = Color(0xFF0F1115)
val CharcoalSurfaceDark = Color(0xFF181B20)
val CharcoalSurfaceVariantDark = Color(0xFF262A32)

// Semantic Status Colors
val StatusSuccess = Color(0xFF10B981)
val StatusWarning = Color(0xFFF59E0B)
val StatusDanger = Color(0xFFEF4444)
val WhatsAppGreen = Color(0xFF25D366)
