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
    primary = DARK_ON_SURFACE,
    onPrimary = DARK_BG,
    primaryContainer = DARK_OUTLINE_VARIANT,
    onPrimaryContainer = DARK_ON_SURFACE,
    secondary = HYDRA_ACCENT_DARK,
    onSecondary = DARK_BG,
    secondaryContainer = DARK_SURFACE_HIGH,
    onSecondaryContainer = DARK_ON_SURFACE,
    tertiary = HYDRA_ACCENT_DARK,
    onTertiary = DARK_BG,
    tertiaryContainer = DARK_SURFACE_HIGH,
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
    error = Color(0xFFCFD6DF),
    onError = DARK_BG,
    errorContainer = DARK_SURFACE_HIGHEST,
    onErrorContainer = DARK_ON_SURFACE
)

private val LightColorScheme = lightColorScheme(
    primary = LIGHT_ON_SURFACE,
    onPrimary = Color.White,
    primaryContainer = LIGHT_SURFACE_HIGHEST,
    onPrimaryContainer = LIGHT_ON_SURFACE,
    secondary = HYDRA_ACCENT_LIGHT,
    onSecondary = Color.White,
    secondaryContainer = LIGHT_SURFACE_HIGH,
    onSecondaryContainer = LIGHT_ON_SURFACE,
    tertiary = HYDRA_ACCENT_LIGHT,
    onTertiary = Color.White,
    tertiaryContainer = LIGHT_SURFACE_HIGH,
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
    error = Color(0xFF2B313B),
    onError = Color.White,
    errorContainer = LIGHT_SURFACE_HIGHEST,
    onErrorContainer = LIGHT_ON_SURFACE
)

private val HydraShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp)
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
                surfaceVariant = Color(0xFF14181E),
                surfaceContainerLowest = AMOLED_BLACK,
                surfaceContainerLow = Color(0xFF0A0C0F),
                surfaceContainer = Color(0xFF111419),
                surfaceContainerHigh = Color(0xFF181C23),
                surfaceContainerHighest = Color(0xFF20252E)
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
        shapes = HydraShapes,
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
