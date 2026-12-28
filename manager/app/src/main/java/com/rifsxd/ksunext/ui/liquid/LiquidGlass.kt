package com.rifsxd.ksunext.ui.liquid

import android.os.Build
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rifsxd.ksunext.ui.LocalScrollState

fun Modifier.liquidGlass(
    backdrop: LiquidBackdropState?,
    overlayBackdrop: LiquidBackdropState? = null,
    shape: CornerBasedShape = RoundedCornerShape(22.dp),
    blurRadius: Dp = 18.dp,
    refractionHeight: Dp = 14.dp,
    refractionAmount: Dp = 18.dp,
    chromaticAberration: Float = 0f,
    depthEffect: Boolean = true,
    vibrancySaturation: Float = 1.32f,
    tintColor: Color = Color.Unspecified,
    specularAlpha: Float = 0.42f,
    fallbackColor: Color = Color.Unspecified,
    enabled: Boolean? = null,
): Modifier = composed {
    val globalEnabled = LocalLiquidGlassEnabled.current
    val isScrolling = LocalScrollState.current?.isScrolling?.value == true
    val isGlassActive = enabled ?: globalEnabled
    val isAmoled = MaterialTheme.colorScheme.background == Color.Black
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current

    val resolvedTint = if (tintColor.isSpecified) {
        tintColor
    } else if (isAmoled) {
        Color(0xFF14181E).copy(alpha = 0.72f)
    } else if (isDark) {
        Color(0xFF161A20).copy(alpha = 0.54f)
    } else {
        Color.White.copy(alpha = 0.68f)
    }

    val resolvedFallback = if (fallbackColor.isSpecified) {
        fallbackColor
    } else {
        MaterialTheme.colorScheme.background
    }

    val solidFallbackSurface = if (tintColor.isSpecified && tintColor.alpha > 0.6f) {
        tintColor
    } else if (isAmoled) {
        Color(0xFF101318)
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val fallbackBorderColor = if (isAmoled) {
        Color.White.copy(alpha = 0.16f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f)
    }

    val effectLayer = rememberGraphicsLayer().apply {
        compositingStrategy = CompositingStrategy.Offscreen
    }
    var myWindowOffset by remember { mutableStateOf(Offset.Zero) }
    var mySize by remember { mutableStateOf(IntSize.Zero) }
    val clipPath = remember { Path() }

    val blurPx = with(density) { blurRadius.toPx() }
    val refractionHeightPx = with(density) { refractionHeight.toPx() }
    val refractionAmountPx = with(density) { refractionAmount.toPx() }
    val strokePx = with(density) { 1.dp.toPx() }
    val cornerRadiusPx = remember(shape, mySize, density) {
        if (mySize.width > 0 && mySize.height > 0) {
            val sz = androidx.compose.ui.geometry.Size(mySize.width.toFloat(), mySize.height.toFloat())
            shape.topStart.toPx(sz, density)
        } else {
            with(density) { 22.dp.toPx() }
        }
    }

    val quantizedW = (mySize.width / 4) * 4
    val quantizedH = (mySize.height / 4) * 4
    val cachedRenderEffect = remember(
        isGlassActive,
        quantizedW,
        quantizedH,
        cornerRadiusPx,
        blurPx,
        refractionHeightPx,
        refractionAmountPx,
        depthEffect,
        chromaticAberration,
        vibrancySaturation,
    ) {
        if (isGlassActive &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            mySize.width >= 4 &&
            mySize.height >= 4
        ) {
            buildLiquidComposeRenderEffect(
                width = mySize.width.toFloat(),
                height = mySize.height.toFloat(),
                cornerRadiusPx = cornerRadiusPx,
                blurRadiusPx = blurPx,
                refractionHeightPx = refractionHeightPx,
                refractionAmountPx = refractionAmountPx,
                depthEffect = depthEffect,
                chromaticAberration = chromaticAberration,
                vibrancySaturation = vibrancySaturation,
            )
        } else {
            null
        }
    }

    this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                myWindowOffset = coords.positionInWindow()
                mySize = coords.size
            }
        }
        .drawWithContent {
            val outline = shape.createOutline(size, layoutDirection, this)
            clipPath.reset()
            when (outline) {
                is Outline.Rectangle -> clipPath.addRect(outline.rect)
                is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
                is Outline.Generic -> clipPath.addPath(outline.path)
            }

            if (!isGlassActive) {
                clipPath(clipPath) {
                    drawRect(solidFallbackSurface)
                }
                drawOutline(
                    outline = outline,
                    color = fallbackBorderColor,
                    style = Stroke(width = strokePx),
                )
                drawContent()
                return@drawWithContent
            }

            val hasPrimary = backdrop != null && backdrop.isReady
            val hasOverlay = overlayBackdrop != null && overlayBackdrop.isReady
            val canSample = !isScrolling &&
                (hasPrimary || hasOverlay) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                size.width >= 4f &&
                size.height >= 4f &&
                !myWindowOffset.x.isNaN() &&
                !myWindowOffset.y.isNaN()

            if (canSample) {
                if (effectLayer.renderEffect != cachedRenderEffect) {
                    effectLayer.renderEffect = cachedRenderEffect
                }
                effectLayer.record {
                    drawRect(resolvedFallback)
                    if (hasPrimary && backdrop != null) {
                        val dx = myWindowOffset.x - backdrop.windowOffset.x
                        val dy = myWindowOffset.y - backdrop.windowOffset.y
                        translate(left = -dx, top = -dy) {
                            drawLayer(backdrop.layer)
                        }
                    }
                    if (hasOverlay && overlayBackdrop != null) {
                        val ox = myWindowOffset.x - overlayBackdrop.windowOffset.x
                        val oy = myWindowOffset.y - overlayBackdrop.windowOffset.y
                        translate(left = -ox, top = -oy) {
                            drawLayer(overlayBackdrop.layer)
                        }
                    }
                }
                clipPath(clipPath) {
                    drawLayer(effectLayer)
                }
            }

            // Pure glass tint (no hazy vertical fog)
            clipPath(clipPath) {
                drawRect(resolvedTint)
            }

            // Neutral monochrome specular rim stroke (no cyan tint)
            if (specularAlpha > 0f) {
                val rimStart = if (isAmoled) {
                    Color.White.copy(alpha = 0.24f)
                } else if (isDark) {
                    Color.White.copy(alpha = (specularAlpha * 0.55f).coerceIn(0f, 0.35f))
                } else {
                    Color.Black.copy(alpha = 0.14f)
                }
                val rimMid = if (isDark) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    Color.Black.copy(alpha = 0.08f)
                }
                val rimEnd = if (isDark) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    Color.Black.copy(alpha = 0.12f)
                }
                drawOutline(
                    outline = outline,
                    brush = Brush.linearGradient(
                        0.0f to rimStart,
                        0.5f to rimMid,
                        1.0f to rimEnd,
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                    style = Stroke(width = strokePx),
                )
            }

            drawContent()
        }
}
