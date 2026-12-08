package com.rifsxd.ksunext.ui.liquid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Composable
fun LiquidAmbientBackground(
    amoledMode: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
) {
    val baseColor = when {
        amoledMode && darkTheme -> Color(0xFF000000)
        darkTheme -> Color(0xFF080C12)
        else -> Color(0xFFF2F5F9)
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        if (darkTheme) {
            val alphaScale = if (amoledMode) 0.25f else 0.42f

            // Top-left Hydra deep ocean-navy bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1C4C6E).copy(alpha = 0.55f * alphaScale),
                        Color(0xFF17303F).copy(alpha = 0.28f * alphaScale),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.15f, h * 0.14f),
                    radius = maxOf(w, h) * 0.55f,
                ),
                radius = maxOf(w, h) * 0.55f,
                center = Offset(w * 0.15f, h * 0.14f),
            )

            // Right-middle cyan-teal refractive light pool
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF1A5A7A).copy(alpha = 0.36f * alphaScale),
                        Color(0xFF0E2B3E).copy(alpha = 0.16f * alphaScale),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.90f, h * 0.44f),
                    radius = maxOf(w, h) * 0.52f,
                ),
                radius = maxOf(w, h) * 0.52f,
                center = Offset(w * 0.90f, h * 0.44f),
            )

            // Bottom-left deep emerald-slate glow for floating bottom bar refraction
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF144854).copy(alpha = 0.42f * alphaScale),
                        Color(0xFF0B2230).copy(alpha = 0.18f * alphaScale),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.25f, h * 0.88f),
                    radius = maxOf(w, h) * 0.50f,
                ),
                radius = maxOf(w, h) * 0.50f,
                center = Offset(w * 0.25f, h * 0.88f),
            )
        } else {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFC2DCF5).copy(alpha = 0.34f),
                        Color(0xFFDCEBFA).copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.18f, h * 0.12f),
                    radius = maxOf(w, h) * 0.55f,
                ),
                radius = maxOf(w, h) * 0.55f,
                center = Offset(w * 0.18f, h * 0.12f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFC5E5EA).copy(alpha = 0.26f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.88f, h * 0.55f),
                    radius = maxOf(w, h) * 0.50f,
                ),
                radius = maxOf(w, h) * 0.50f,
                center = Offset(w * 0.88f, h * 0.55f),
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFBBD7F2).copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                    center = Offset(w * 0.28f, h * 0.90f),
                    radius = maxOf(w, h) * 0.46f,
                ),
                radius = maxOf(w, h) * 0.46f,
                center = Offset(w * 0.28f, h * 0.90f),
            )
        }
    }
}
