package com.example.thornburydental.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LightColorScheme = lightColorScheme(
    primary = LightThornburyPrimary,
    onPrimary = LightThornburyOnPrimary,
    primaryContainer = LightThornburySurfaceSoft,
    onPrimaryContainer = LightThornburyPrimaryText,
    inversePrimary = DarkThornburyPrimary,
    secondary = LightThornburyPrimaryActive,
    onSecondary = LightThornburyOnPrimary,
    secondaryContainer = LightThornburySurfaceCard,
    onSecondaryContainer = LightThornburyInk,
    tertiary = LightThornburyAccentTeal,
    onTertiary = Color.White,
    tertiaryContainer = LightThornburyInfoWash,
    onTertiaryContainer = LightThornburyTertiaryText,
    background = LightThornburyCanvas,
    onBackground = LightThornburyInk,
    surface = LightThornburyCanvas,
    onSurface = LightThornburyInk,
    surfaceVariant = LightThornburySurfaceCard,
    onSurfaceVariant = LightThornburyBody,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = LightThornburyCanvas,
    surfaceContainer = LightThornburySurfaceSoft,
    surfaceContainerHigh = LightThornburySurfaceCard,
    surfaceContainerHighest = LightThornburySurfaceCreamStrong,
    surfaceDim = LightThornburySurfaceCard,
    surfaceBright = Color.White,
    outline = LightThornburyHairline,
    outlineVariant = LightThornburyHairlineSoft,
    scrim = ThornburyScrim,
    error = LightThornburyError,
    onError = Color.White,
    errorContainer = LightThornburyErrorWash,
    onErrorContainer = LightThornburyError,
    inverseSurface = DarkThornburyCanvas,
    inverseOnSurface = DarkThornburyInk,
    surfaceTint = LightThornburyPrimary
)

val DarkColorScheme = darkColorScheme(
    primary = DarkThornburyPrimary,
    onPrimary = DarkThornburyOnPrimary,
    primaryContainer = DarkThornburySurfaceCard,
    onPrimaryContainer = DarkThornburyInk,
    inversePrimary = LightThornburyPrimary,
    secondary = DarkThornburyPrimaryActive,
    onSecondary = DarkThornburyOnPrimary,
    secondaryContainer = DarkThornburySurfaceSoft,
    onSecondaryContainer = DarkThornburyInk,
    tertiary = DarkThornburyAccentTeal,
    onTertiary = DarkThornburyOnPrimary,
    tertiaryContainer = DarkThornburyInfoWash,
    onTertiaryContainer = DarkThornburyTertiaryText,
    background = DarkThornburyCanvas,
    onBackground = DarkThornburyInk,
    surface = DarkThornburyCanvas,
    onSurface = DarkThornburyInk,
    surfaceVariant = DarkThornburySurfaceCard,
    onSurfaceVariant = DarkThornburyBody,
    surfaceContainerLowest = ThornburySurfaceDarkLowest,
    surfaceContainerLow = DarkThornburyCanvas,
    surfaceContainer = DarkThornburySurfaceSoft,
    surfaceContainerHigh = DarkThornburySurfaceCard,
    surfaceContainerHighest = DarkThornburySurfaceCreamStrong,
    surfaceDim = DarkThornburyCanvas,
    surfaceBright = DarkThornburySurfaceCreamStrong,
    outline = DarkThornburyHairline,
    outlineVariant = DarkThornburyHairlineSoft,
    scrim = ThornburyScrim,
    error = DarkThornburyError,
    onError = DarkThornburyOnPrimary,
    errorContainer = DarkThornburyErrorWash,
    onErrorContainer = DarkThornburyError,
    inverseSurface = LightThornburyCanvas,
    inverseOnSurface = LightThornburyInk,
    surfaceTint = DarkThornburyPrimary
)

// A softer, friendlier rounding scale than stock M3 — modern clinical apps
// lean into generous corner radii (approachable, non-clinical-cold) while
// keeping small controls crisp enough to read as precise/clinical.
val ThornburyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Standard text field color styling for Thornbury Dental.
 * Ensures input font color is always legible ThornburyInk (never white-on-white).
 */
@Composable
fun thornburyTextFieldColors(
    containerColor: Color = ThornburyCanvas,
    focusedBorderColor: Color = ThornburyPrimary,
    unfocusedBorderColor: Color = ThornburyHairline,
    textColor: Color = ThornburyInk,
    placeholderColor: Color = ThornburyMutedSoft,
    labelColor: Color = ThornburyMuted,
    cursorColor: Color = ThornburyPrimary
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = textColor,
    unfocusedTextColor = textColor,
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    focusedBorderColor = focusedBorderColor,
    unfocusedBorderColor = unfocusedBorderColor,
    focusedPlaceholderColor = placeholderColor,
    unfocusedPlaceholderColor = placeholderColor,
    focusedLabelColor = focusedBorderColor,
    unfocusedLabelColor = labelColor,
    cursorColor = cursorColor
)

@Composable
fun ThornburyDentalTheme(
    darkTheme: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isDynamicActive = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        isDynamicActive -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val basePalette = if (darkTheme) DarkThornburyPalette else LightThornburyPalette
    val palette = if (isDynamicActive) {
        dynamicThornburyPalette(basePalette, colorScheme)
    } else {
        basePalette
    }

    CompositionLocalProvider(LocalThornburyPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ThornburyTypography,
            shapes = ThornburyShapes,
            content = content
        )
    }
}

private fun dynamicThornburyPalette(
    base: ThornburyPalette,
    scheme: ColorScheme
): ThornburyPalette = base.copy(
    primary = scheme.primary,
    primaryActive = scheme.secondary,
    primaryText = scheme.onPrimaryContainer,
    onPrimary = scheme.onPrimary,
    ink = scheme.onBackground,
    body = scheme.onSurfaceVariant,
    bodyStrong = scheme.onSurface,
    hairline = scheme.outlineVariant,
    hairlineSoft = scheme.outlineVariant.copy(alpha = 0.6f),
    canvas = scheme.background,
    surfaceSoft = scheme.surfaceContainer,
    surfaceCard = scheme.surfaceContainerHigh,
    surfaceCreamStrong = scheme.surfaceContainerHighest,
    primaryWash = scheme.primaryContainer,
    border = scheme.outlineVariant,
    infoWash = scheme.tertiaryContainer,
    tertiaryText = scheme.onTertiaryContainer
)
