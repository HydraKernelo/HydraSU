package com.rifsxd.ksunext.ui.liquid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize

@Stable
class LiquidBackdropState(val layer: GraphicsLayer) {
    var windowOffset by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)
    val isReady: Boolean get() = size.width > 0 && size.height > 0
}

@Composable
fun rememberLiquidBackdrop(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

fun Modifier.liquidBackdropSource(state: LiquidBackdropState): Modifier = this
    .onGloballyPositioned { coords ->
        if (coords.isAttached) {
            state.windowOffset = coords.positionInWindow()
            state.size = coords.size
        }
    }
    .drawWithContent {
        if (size.width >= 1f && size.height >= 1f) {
            state.layer.record {
                this@drawWithContent.drawContent()
            }
            drawLayer(state.layer)
        } else {
            drawContent()
        }
    }

val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }
val LocalAmbientBackdrop = staticCompositionLocalOf<LiquidBackdropState?> { null }
val LocalContentBackdrop = staticCompositionLocalOf<LiquidBackdropState?> { null }
