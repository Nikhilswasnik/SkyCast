package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme =
  darkColorScheme(
    primary = AuraPrimary,
    secondary = AuraSecondary,
    tertiary = AuraAccent,
    background = AuraBackground,
    surface = AuraSurface,
    onPrimary = AuraTextPrimary,
    onSecondary = AuraTextPrimary,
    onTertiary = AuraBackground,
    onBackground = AuraTextPrimary,
    onSurface = AuraTextPrimary
  )

private val LightColorScheme =
  lightColorScheme(
    primary = AuraPrimary,
    secondary = AuraSecondary,
    tertiary = AuraAccent,
    background = AuraBackground,
    surface = AuraSurface,
    onPrimary = AuraTextPrimary,
    onSecondary = AuraTextPrimary,
    onTertiary = AuraBackground,
    onBackground = AuraTextPrimary,
    onSurface = AuraTextPrimary
  )

@Composable
fun MyApplicationTheme(
  darkTheme: Boolean = true, // Force dark theme for the beautiful cosmic vibe
  dynamicColor: Boolean = false, // Disable dynamic colors to keep our premium cosmic brand colors consistent
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
