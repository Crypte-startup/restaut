package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val CryptyLightColorScheme = lightColorScheme(
    primary = CryptyOrange,
    onPrimary = CryptyWhite,
    primaryContainer = CryptyOrangeContainer,
    onPrimaryContainer = CryptyOnOrangeContainer,
    secondary = CryptyCharcoal,
    onSecondary = CryptyWhite,
    secondaryContainer = CryptySurfaceVariant,
    onSecondaryContainer = CryptyCharcoal,
    tertiary = CryptySuccess,
    onTertiary = CryptyWhite,
    tertiaryContainer = CryptySuccessContainer,
    onTertiaryContainer = CryptySuccess,
    background = CryptyWhite,
    onBackground = CryptyCharcoal,
    surface = CryptyWhite,
    onSurface = CryptyCharcoal,
    surfaceVariant = CryptySurfaceLow,
    onSurfaceVariant = CryptyCharcoalMuted,
    surfaceContainerLowest = CryptyWhite,
    surfaceContainerLow = CryptySurfaceLow,
    surfaceContainer = CryptySurfaceLow,
    surfaceContainerHigh = CryptySurfaceVariant,
    outline = CryptyOutline,
    outlineVariant = CryptyOutline,
    error = CryptyError,
    onError = CryptyWhite,
    errorContainer = CryptyErrorContainer,
    onErrorContainer = CryptyError
)

private val CryptyDarkColorScheme = darkColorScheme(
    primary = CryptyOrange,
    onPrimary = CryptyWhite,
    primaryContainer = ColorTokens.DarkOrangeContainer,
    onPrimaryContainer = CryptyOrangeContainer,
    secondary = CryptyWhite,
    onSecondary = CryptyCharcoal,
    secondaryContainer = CryptyDarkSurfaceVariant,
    onSecondaryContainer = CryptyDarkOnSurface,
    background = CryptyDarkBackground,
    onBackground = CryptyDarkOnSurface,
    surface = CryptyDarkSurface,
    onSurface = CryptyDarkOnSurface,
    surfaceVariant = CryptyDarkSurfaceVariant,
    onSurfaceVariant = ColorTokens.DarkMutedText,
    outline = CryptyDarkOutline,
    error = CryptyError,
    onError = CryptyWhite
)

private object ColorTokens {
    val DarkOrangeContainer = androidx.compose.ui.graphics.Color(0xFF4A1905)
    val DarkMutedText = androidx.compose.ui.graphics.Color(0xFFA1A1AA)
}

val CryptyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CryptyTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme && isSystemInDarkTheme()) {
        CryptyDarkColorScheme
    } else {
        CryptyLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CryptyTypography,
        shapes = CryptyShapes,
        content = content
    )
}
