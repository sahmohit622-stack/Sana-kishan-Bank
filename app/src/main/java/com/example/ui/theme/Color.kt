package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalThemeIsDark = compositionLocalOf { true }

// Core Cooperative Green Branding Colors (Consistent in Light and Dark)
val PrimaryGreen = Color(0xFF1B5E20)
val PrimaryGreenLight = Color(0xFF2E7D32)
val AccentGreenContainer = Color(0xFF1E3A1E)

val RedDebit = Color(0xFFE53935)
val GreenCredit = Color(0xFF2E7D32)
val ColorWarningGold = Color(0xFFFFB74D)

// Global Floating Snackbar / Toast Colors
val ToastCharcoalBg = Color(0xFF555357)
val ToastTextWhite = Color(0xFFFFFFFF)

// Theme-Adaptive Colors (Automatically swap based on Dark / Light mode)
val DarkBackground: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFF121412) else Color(0xFFF5F7F5)

val DarkSurface: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFF1A1D1A) else Color(0xFFFFFFFF)

val DarkSurfaceVariant: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFF262A26) else Color(0xFFE2E7E2)

val TextWhite: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFFFFFFFF) else Color(0xFF161A16)

val TextGray: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFF9E9E9E) else Color(0xFF555E55)

val TextLightGray: Color
  @Composable get() = if (LocalThemeIsDark.current) Color(0xFFB0BEC5) else Color(0xFF6B756B)
