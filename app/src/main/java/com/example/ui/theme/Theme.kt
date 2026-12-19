package com.example.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

private val ModernBankDarkColorScheme =
  darkColorScheme(
    primary = PrimaryGreenLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = AccentGreenContainer,
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = PrimaryGreen,
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFF121412),
    surface = Color(0xFF1A1D1A),
    surfaceVariant = Color(0xFF262A26),
    onBackground = Color(0xFFFFFFFF),
    onSurface = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFFB0BEC5),
    outline = Color(0xFF384338),
    outlineVariant = Color(0xFF2A332A)
  )

private val ModernBankLightColorScheme =
  lightColorScheme(
    primary = PrimaryGreen,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD7EED7),
    onPrimaryContainer = PrimaryGreen,
    secondary = PrimaryGreenLight,
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF5F7F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE2E7E2),
    onBackground = Color(0xFF161A16),
    onSurface = Color(0xFF161A16),
    onSurfaceVariant = Color(0xFF555E55),
    outline = Color(0xFFB0BEC5),
    outlineVariant = Color(0xFFCFD8DC)
  )

@Composable
fun coopTextFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedTextColor = TextWhite,
  unfocusedTextColor = TextWhite,
  cursorColor = PrimaryGreenLight,
  focusedBorderColor = PrimaryGreenLight,
  unfocusedBorderColor = DarkSurfaceVariant,
  focusedLabelColor = PrimaryGreenLight,
  unfocusedLabelColor = TextGray,
  focusedPlaceholderColor = TextGray,
  unfocusedPlaceholderColor = TextGray,
  focusedLeadingIconColor = PrimaryGreenLight,
  unfocusedLeadingIconColor = TextGray,
  focusedTrailingIconColor = PrimaryGreenLight,
  unfocusedTrailingIconColor = TextGray
)

@Composable
fun ThemeToggleButton(
  isDark: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier
) {
  IconButton(onClick = onToggle, modifier = modifier) {
    Icon(
      imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
      contentDescription = if (isDark) "Switch to Light Mode" else "Switch to Dark Mode",
      tint = if (isDark) Color(0xFFFFD54F) else PrimaryGreenLight
    )
  }
}

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true,
  dynamicColor: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) ModernBankDarkColorScheme else ModernBankLightColorScheme

  CompositionLocalProvider(LocalThemeIsDark provides darkTheme) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      content = content
    )
  }
}
