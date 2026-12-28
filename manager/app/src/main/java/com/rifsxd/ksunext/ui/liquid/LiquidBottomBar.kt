// Inspired by tiann/KernelSU FloatingBottomBar.kt & Kyant0/AndroidLiquidGlass
package com.rifsxd.ksunext.ui.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.ramcosta.composedestinations.generated.NavGraphs
import com.ramcosta.composedestinations.utils.isRouteOnBackStackAsState
import com.ramcosta.composedestinations.utils.rememberDestinationsNavigator
import com.rifsxd.ksunext.Natives
import com.rifsxd.ksunext.ui.screen.BottomBarDestination
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

@Composable
fun LiquidFloatingBottomBar(
    navController: NavHostController,
    lastValidSelection: MutableState<Int>,
    contentBackdrop: LiquidBackdropState?,
) {
    val navigator = navController.rememberDestinationsNavigator()
    val fullFeatured = Natives.isFullFeatured()
    val visibleDestinations = remember(fullFeatured) {
        BottomBarDestination.entries.filter { fullFeatured || !it.rootRequired }
    }
    if (visibleDestinations.isEmpty()) return

    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route

    val isOnBackStack = visibleDestinations.map { destination ->
        navController.isRouteOnBackStackAsState(destination.direction).value
    }

    val selectedIndex = run {
        val exactMatch = visibleDestinations.indexOfFirst { it.direction.route == currentRoute }
        if (exactMatch != -1) exactMatch
        else isOnBackStack.indexOfLast { it }
    }

    if (selectedIndex != -1) lastValidSelection.value = selectedIndex
    val effectiveSelectedIndex = if (selectedIndex != -1) selectedIndex else lastValidSelection.value

    val ambientBackdrop = LocalAmbientBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val itemWidth = if (visibleDestinations.size >= 5) 56.dp else 64.dp
    val itemHeight = 52.dp
    val itemSpacing = 4.dp
    val containerPadding = 6.dp
    val barHeight = itemHeight + containerPadding * 2

    val navBarWidth = (itemWidth * visibleDestinations.size) +
        (itemSpacing * (visibleDestinations.size - 1)) +
        (containerPadding * 2)

    val itemWidthPx = with(density) { itemWidth.toPx() }
    val itemSpacingPx = with(density) { itemSpacing.toPx() }
    val containerPaddingPx = with(density) { containerPadding.toPx() }
    val rubberBandPx = with(density) { 5.dp.toPx() }

    val pillIndexAnim = remember { Animatable(effectiveSelectedIndex.toFloat()) }
    val pressAnim = remember { Animatable(0f) }
    val dragOffsetAnim = remember { Animatable(0f) }

    var isDraggingPill by remember { mutableStateOf(false) }
    var dragTargetIndex by remember { mutableIntStateOf(effectiveSelectedIndex) }
    var lastDragX by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(effectiveSelectedIndex, isDraggingPill) {
        if (!isDraggingPill) {
            pillIndexAnim.animateTo(
                targetValue = effectiveSelectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    val currentNavLambda by rememberUpdatedState(newValue = { idx: Int ->
        val destination = visibleDestinations.getOrNull(idx) ?: return@rememberUpdatedState
        if (destination.direction.route == currentRoute) return@rememberUpdatedState
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (destination == BottomBarDestination.Home) {
            if (!navController.popBackStack(destination.direction.route, inclusive = false)) {
                navigator.navigate(destination.direction) {
                    popUpTo(NavGraphs.root.startRoute) { saveState = false }
                    launchSingleTop = true
                    restoreState = false
                }
            }
            return@rememberUpdatedState
        }
        val isSettingsTab = destination == BottomBarDestination.Settings
        navigator.navigate(destination.direction) {
            popUpTo(NavGraphs.root.startRoute) { saveState = !isSettingsTab }
            launchSingleTop = true
            restoreState = !isSettingsTab
        }
    })

    val panelShift by remember {
        derivedStateOf {
            val totalW = with(density) { navBarWidth.toPx() }.coerceAtLeast(1f)
            val fraction = (dragOffsetAnim.value / totalW).fastCoerceIn(-1f, 1f)
            rubberBandPx * fraction.sign * EaseOut.transform(abs(fraction))
        }
    }

    val tabsBackdrop = rememberLiquidBackdrop()

    val barTint = if (isDark) {
        Color(0xFF151E28).copy(alpha = 0.40f)
    } else {
        Color.White.copy(alpha = 0.46f)
    }
    val pressProgress = pressAnim.value
    val dropletTint = if (isDark) {
        Color.White.copy(alpha = 0.11f * (1f - pressProgress) + 0.03f * pressProgress)
    } else {
        Color.Black.copy(alpha = 0.08f * (1f - pressProgress) + 0.03f * pressProgress)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                bottom = WindowInsets.navigationBars
                    .asPaddingValues()
                    .calculateBottomPadding()
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(navBarWidth)
                    .height(barHeight)
                    .graphicsLayer {
                        translationX = panelShift
                        val barScale = 1f + 0.03f * pressProgress
                        scaleX = barScale
                        scaleY = barScale
                    }
                    .shadow(
                        elevation = if (glassEnabled) 12.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    )
                    .liquidGlass(
                        backdrop = ambientBackdrop,
                        overlayBackdrop = contentBackdrop,
                        shape = CircleShape,
                        blurRadius = 4.dp,
                        refractionHeight = 24.dp,
                        refractionAmount = 24.dp,
                        chromaticAberration = 0.08f,
                        depthEffect = true,
                        vibrancySaturation = 1.5f,
                        tintColor = barTint,
                        specularAlpha = 0.62f,
                        enabled = glassEnabled,
                    )
                    .pointerInput(visibleDestinations, effectiveSelectedIndex) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val extraTouch = with(density) { 18.dp.toPx() }
                                val currentX = containerPaddingPx +
                                    pillIndexAnim.value * (itemWidthPx + itemSpacingPx)
                                if (offset.x in (currentX - extraTouch)..(currentX + itemWidthPx + extraTouch)) {
                                    isDraggingPill = true
                                    lastDragX = offset.x
                                    dragTargetIndex = effectiveSelectedIndex
                                    scope.launch {
                                        pressAnim.animateTo(1f, spring(0.8f, 500f))
                                    }
                                }
                            },
                            onDragEnd = {
                                if (isDraggingPill) {
                                    val snapped = dragTargetIndex.coerceIn(0, visibleDestinations.lastIndex)
                                    isDraggingPill = false
                                    currentNavLambda(snapped)
                                    scope.launch {
                                        launch {
                                            pillIndexAnim.animateTo(
                                                snapped.toFloat(),
                                                spring(0.68f, Spring.StiffnessMediumLow)
                                            )
                                        }
                                        launch { pressAnim.animateTo(0f, spring(0.75f, 350f)) }
                                        launch { dragOffsetAnim.animateTo(0f, spring(0.6f, 320f)) }
                                    }
                                }
                            },
                            onDragCancel = {
                                if (isDraggingPill) {
                                    isDraggingPill = false
                                    scope.launch {
                                        launch {
                                            pillIndexAnim.animateTo(
                                                effectiveSelectedIndex.toFloat(),
                                                spring(0.68f, Spring.StiffnessMediumLow)
                                            )
                                        }
                                        launch { pressAnim.animateTo(0f, spring(0.75f, 350f)) }
                                        launch { dragOffsetAnim.animateTo(0f, spring(0.6f, 320f)) }
                                    }
                                }
                            },
                            onDrag = { change, dragAmount ->
                                if (isDraggingPill) {
                                    change.consume()
                                    val maxIdx = (visibleDestinations.size - 1).toFloat()
                                    val nextVal = (pillIndexAnim.value + dragAmount.x / (itemWidthPx + itemSpacingPx))
                                        .coerceIn(0f, maxIdx)
                                    dragTargetIndex = nextVal.roundToInt().coerceIn(0, visibleDestinations.lastIndex)
                                    scope.launch {
                                        pillIndexAnim.snapTo(nextVal)
                                        dragOffsetAnim.snapTo(dragOffsetAnim.value + dragAmount.x)
                                    }
                                }
                            }
                        )
                    }
            ) {
                var totalWidth by remember { mutableIntStateOf(0) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = containerPadding)
                        .onSizeChanged { totalWidth = it.width }
                ) {
                    // Underlying icons recorded into tabsBackdrop so the liquid droplet refracts them!
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .liquidBackdropSource(tabsBackdrop),
                        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        visibleDestinations.forEachIndexed { index, destination ->
                            val isSelected = index == (if (isDraggingPill) dragTargetIndex else effectiveSelectedIndex)

                            Box(
                                modifier = Modifier
                                    .width(itemWidth)
                                    .height(itemHeight)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {
                                        if (destination.direction.route == currentRoute) return@clickable
                                        currentNavLambda(index)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isSelected) destination.iconSelected else destination.iconNotSelected,
                                    contentDescription = stringResource(destination.label),
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }

                    // Active refracting liquid glass droplet
                    if (totalWidth > 0 && visibleDestinations.isNotEmpty()) {
                        val indicatorOffsetPx = (itemWidthPx + itemSpacingPx) * pillIndexAnim.value
                        val scaleFactor = 1f + 0.14f * pressProgress

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(vertical = containerPadding)
                                .offset { IntOffset(x = indicatorOffsetPx.roundToInt(), y = 0) }
                                .width(itemWidth)
                                .graphicsLayer {
                                    scaleX = scaleFactor
                                    scaleY = scaleFactor
                                }
                                .then(
                                    if (glassEnabled) {
                                        Modifier.liquidGlass(
                                            backdrop = contentBackdrop ?: ambientBackdrop,
                                            overlayBackdrop = tabsBackdrop,
                                            shape = CircleShape,
                                            blurRadius = 0.dp,
                                            refractionHeight = 2.dp + (10.dp * pressProgress),
                                            refractionAmount = 3.dp + (14.dp * pressProgress),
                                            chromaticAberration = 0.08f + (0.45f * pressProgress),
                                            depthEffect = true,
                                            vibrancySaturation = 1.35f,
                                            tintColor = dropletTint,
                                            specularAlpha = 0.42f + (0.45f * pressProgress),
                                            enabled = true,
                                        )
                                    } else {
                                        Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}
