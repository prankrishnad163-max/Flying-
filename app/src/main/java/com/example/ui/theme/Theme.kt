package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val RegainDarkColorScheme = darkColorScheme(
    primary = WarmAmber,
    onPrimary = OnWarmAmber,
    primaryContainer = WarmAmberContainer,
    onPrimaryContainer = OnWarmAmberContainer,
    secondary = SageEmerald,
    onSecondary = OnSageEmerald,
    secondaryContainer = SageEmeraldContainer,
    onSecondaryContainer = OnSageEmeraldContainer,
    tertiary = SoftIndigo,
    onTertiary = OnSoftIndigo,
    tertiaryContainer = SoftIndigoContainer,
    onTertiaryContainer = OnSoftIndigoContainer,
    error = CoralRose,
    onError = OnCoralRose,
    errorContainer = CoralRoseContainer,
    onErrorContainer = OnCoralRoseContainer,
    background = ObsidianVoid,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianHairline,
    outlineVariant = ObsidianHairline
)

private val RegainLightColorScheme = lightColorScheme(
    primary = WarmAmberLight,
    onPrimary = WarmPaperSurface,
    primaryContainer = WarmAmberContainerLight,
    onPrimaryContainer = OnWarmAmber,
    secondary = SageEmerald,
    onSecondary = OnSageEmerald,
    tertiary = SoftIndigo,
    onTertiary = OnSoftIndigo,
    error = CoralRose,
    background = WarmPaper,
    onBackground = TextPrimaryLight,
    surface = WarmPaperSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = WarmPaperVariant,
    onSurfaceVariant = TextSecondaryLight
)

val RegainShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RegainKrishnaTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> RegainDarkColorScheme
        else -> RegainLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RegainShapes,
        content = content
    )
}
