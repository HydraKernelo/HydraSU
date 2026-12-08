package com.rifsxd.ksunext.ui.theme

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = PRIMARY,
    onPrimary = Color(0xFF041420),
    primaryContainer = HYDRA_NAVY,
    onPrimaryContainer = DARK_ON_SURFACE,
    secondary = PRIMARY_DARK,
    onSecondary = Color(0xFF041E15),
    secondaryContainer = DARK_SURFACE_HIGH,
    onSecondaryContainer = DARK_ON_SURFACE,
    tertiary = SECONDARY_DARK,
    onTertiary = DARK_BG,
    tertiaryContainer = DARK_SURFACE_HIGHEST,
    onTertiaryContainer = DARK_ON_SURFACE,
    background = DARK_BG,
    onBackground = DARK_ON_SURFACE,
    surface = DARK_BG,
    onSurface = DARK_ON_SURFACE,
    surfaceVariant = DARK_SURFACE_HIGH,
    onSurfaceVariant = DARK_ON_SURFACE_VARIANT,
    surfaceContainerLowest = DARK_SURFACE_LOWEST,
    surfaceContainerLow = DARK_SURFACE_LOW,
    surfaceContainer = DARK_SURFACE,
    surfaceContainerHigh = DARK_SURFACE_HIGH,
    surfaceContainerHighest = DARK_SURFACE_HIGHEST,
    outline = DARK_OUTLINE,
    outlineVariant = DARK_OUTLINE_VARIANT,
    error = RED,
    onError = Color(0xFF28050A),
    errorContainer = Color(0xFF4A1822),
    onErrorContainer = Color(0xFFFFDADE)
)

private val LightColorScheme = lightColorScheme(
    primary = PRIMARY_LIGHT,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE4F7),
    onPrimaryContainer = Color(0xFF0C2230),
    secondary = SECONDARY_LIGHT,
    onSecondary = Color.White,
    secondaryContainer = LIGHT_SURFACE_HIGH,
    onSecondaryContainer = LIGHT_ON_SURFACE,
    tertiary = Color(0xFF256D85),
    onTertiary = Color.White,
    tertiaryContainer = LIGHT_SURFACE_HIGHEST,
    onTertiaryContainer = LIGHT_ON_SURFACE,
    background = LIGHT_BG,
    onBackground = LIGHT_ON_SURFACE,
    surface = LIGHT_BG,
    onSurface = LIGHT_ON_SURFACE,
    surfaceVariant = LIGHT_SURFACE_HIGH,
    onSurfaceVariant = LIGHT_ON_SURFACE_VARIANT,
    surfaceContainerLowest = LIGHT_SURFACE_LOWEST,
    surfaceContainerLow = LIGHT_SURFACE_LOW,
    surfaceContainer = LIGHT_SURFACE,
    surfaceContainerHigh = LIGHT_SURFACE_HIGH,
    surfaceContainerHighest = LIGHT_SURFACE_HIGHEST,
    outline = LIGHT_OUTLINE,
    outlineVariant = LIGHT_OUTLINE_VARIANT,
    error = Color(0xFFC93B4B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0E4),
    onErrorContainer = Color(0xFF470C15)
)

private val HydraLiquidShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

fun Color.blend(other: Color, ratio: Float): Color {
    val inverse = 1f - ratio
    return Color(
        red = red * inverse + other.red * ratio,
        green = green * inverse + other.green * ratio,
        blue = blue * inverse + other.blue * ratio,
        alpha = alpha
    )
}

@Composable
fun KernelSUTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    amoledMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        amoledMode && darkTheme && dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val dynamicScheme = dynamicDarkColorScheme(context)
            dynamicScheme.copy(
                background = AMOLED_BLACK,
                surface = AMOLED_BLACK,
                surfaceVariant = dynamicScheme.surfaceVariant.blend(AMOLED_BLACK, 0.6f),
                surfaceContainer = dynamicScheme.surfaceContainer.blend(AMOLED_BLACK, 0.6f),
                surfaceContainerLow = dynamicScheme.surfaceContainerLow.blend(AMOLED_BLACK, 0.6f),
                surfaceContainerLowest = dynamicScheme.surfaceContainerLowest.blend(AMOLED_BLACK, 0.6f),
                surfaceContainerHigh = dynamicScheme.surfaceContainerHigh.blend(AMOLED_BLACK, 0.6f),
                surfaceContainerHighest = dynamicScheme.surfaceContainerHighest.blend(AMOLED_BLACK, 0.6f)
            )
        }
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        amoledMode && darkTheme -> {
            DarkColorScheme.copy(
                background = AMOLED_BLACK,
                surface = AMOLED_BLACK,
                surfaceVariant = Color(0xFF0D151F),
                surfaceContainerLowest = AMOLED_BLACK,
                surfaceContainerLow = Color(0xFF070B10),
                surfaceContainer = Color(0xFF0C141E),
                surfaceContainerHigh = Color(0xFF121E2C),
                surfaceContainerHighest = Color(0xFF1A2A3C)
            )
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    SystemBarStyle(
        darkMode = darkTheme
    )

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = HydraLiquidShapes,
        typography = Typography,
        content = content
    )
}

@Composable
private fun SystemBarStyle(
    darkMode: Boolean,
    statusBarScrim: Color = Color.Transparent,
    navigationBarScrim: Color = Color.Transparent,
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity

    SideEffect {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                statusBarScrim.toArgb(),
                statusBarScrim.toArgb(),
            ) { darkMode },
            navigationBarStyle = when {
                darkMode -> SystemBarStyle.dark(
                    navigationBarScrim.toArgb()
                )

                else -> SystemBarStyle.light(
                    navigationBarScrim.toArgb(),
                    navigationBarScrim.toArgb(),
                )
            }
        )
    }
}
