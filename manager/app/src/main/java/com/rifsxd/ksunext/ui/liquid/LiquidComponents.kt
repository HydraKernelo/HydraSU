package com.rifsxd.ksunext.ui.liquid

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = RoundedCornerShape(22.dp),
    tintColor: Color = Color.Unspecified,
    blurRadius: Dp = 18.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 16.dp,
    chromaticAberration: Float = 0f,
    specularAlpha: Float = 0.40f,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val resolvedTint = if (tintColor.isSpecified) {
        tintColor
    } else if (isDark) {
        Color(0xFF102030).copy(alpha = 0.44f)
    } else {
        Color.White.copy(alpha = 0.58f)
    }

    val clickableModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    Column(
        modifier = modifier
            .then(clickableModifier)
            .liquidGlass(
                backdrop = ambient,
                shape = shape,
                blurRadius = blurRadius,
                refractionHeight = refractionHeight,
                refractionAmount = refractionAmount,
                chromaticAberration = chromaticAberration,
                tintColor = resolvedTint,
                specularAlpha = specularAlpha,
                enabled = glassEnabled,
            ),
        content = content,
    )
}

@Composable
fun LiquidHeroCard(
    modifier: Modifier = Modifier,
    isWorking: Boolean,
    shape: CornerBasedShape = RoundedCornerShape(24.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val heroTint = when {
        isWorking && isDark -> Color(0xFF17303F).copy(alpha = 0.68f)
        isWorking && !isDark -> Color(0xFF17303F).copy(alpha = 0.88f)
        isDark -> Color(0xFF202A36).copy(alpha = 0.58f)
        else -> Color(0xFFE4ECF4).copy(alpha = 0.78f)
    }

    val heroContentColor = when {
        isWorking -> Color(0xFFF3F8FC)
        isDark -> Color(0xFFF2F6FA)
        else -> Color(0xFF111822)
    }

    val clickableModifier = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(onClick = onClick)
    } else {
        Modifier.clip(shape)
    }

    CompositionLocalProvider(LocalContentColor provides heroContentColor) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .then(clickableModifier)
                .liquidGlass(
                    backdrop = ambient,
                    shape = shape,
                    blurRadius = 22.dp,
                    refractionHeight = 16.dp,
                    refractionAmount = 24.dp,
                    chromaticAberration = 0.25f,
                    vibrancySaturation = 1.45f,
                    tintColor = heroTint,
                    specularAlpha = 0.58f,
                    enabled = glassEnabled,
                ),
            content = content,
        )
    }
}

@Composable
fun LiquidTopBarContainer(
    bodyBackdrop: LiquidBackdropState? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val overlay = bodyBackdrop ?: LocalContentBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val topBarTint = if (isDark) {
        Color(0xFF0A1420).copy(alpha = 0.66f)
    } else {
        Color(0xFFF4F8FC).copy(alpha = 0.72f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlass(
                backdrop = ambient,
                overlayBackdrop = overlay,
                shape = RoundedCornerShape(0.dp),
                blurRadius = 24.dp,
                refractionHeight = 8.dp,
                refractionAmount = 10.dp,
                chromaticAberration = 0f,
                depthEffect = false,
                vibrancySaturation = 1.35f,
                tintColor = topBarTint,
                specularAlpha = 0.22f,
                enabled = glassEnabled,
            ),
    ) {
        content()
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(0.5.dp)
                .background(
                    if (isDark) Color.White.copy(alpha = 0.12f)
                    else Color(0xFF17303F).copy(alpha = 0.10f)
                )
        )
    }
}

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tintColor: Color = Color.Unspecified,
    contentColor: Color = Color.Unspecified,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(0.65f, 500f),
        label = "liquidButtonScale",
    )

    val resolvedTint = if (tintColor.isSpecified) {
        tintColor
    } else if (isDark) {
        Color(0xFF1A4E6E).copy(alpha = 0.65f)
    } else {
        Color(0xFF17303F).copy(alpha = 0.88f)
    }

    val resolvedContent = if (contentColor.isSpecified) {
        contentColor
    } else {
        Color(0xFFF4FAFF)
    }

    CompositionLocalProvider(LocalContentColor provides resolvedContent) {
        ProvideTextStyle(MaterialTheme.typography.labelLarge) {
            Row(
                modifier = modifier
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .alpha(if (enabled) 1f else 0.45f)
                    .clip(CircleShape)
                    .liquidGlass(
                        backdrop = ambient,
                        shape = CircleShape,
                        blurRadius = 14.dp,
                        refractionHeight = 10.dp,
                        refractionAmount = 14.dp,
                        chromaticAberration = 0.2f,
                        tintColor = resolvedTint,
                        specularAlpha = 0.55f,
                        enabled = glassEnabled,
                    )
                    .clickable(
                        enabled = enabled,
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

@Composable
fun LiquidTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    LiquidButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        tintColor = if (isDark) Color(0xFF182A3C).copy(alpha = 0.46f) else Color.White.copy(alpha = 0.68f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun LiquidFloatingActionButton(
    onClick: () -> Unit,
    bodyBackdrop: LiquidBackdropState? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val overlay = bodyBackdrop ?: LocalContentBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val shape = RoundedCornerShape(18.dp)

    val fabTint = if (isDark) {
        Color(0xFF1A4B6C).copy(alpha = 0.64f)
    } else {
        Color(0xFF17303F).copy(alpha = 0.85f)
    }

    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(
            modifier = modifier
                .size(56.dp)
                .shadow(
                    elevation = if (glassEnabled) 10.dp else 4.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.45f),
                )
                .clip(shape)
                .liquidGlass(
                    backdrop = ambient,
                    overlayBackdrop = overlay,
                    shape = shape,
                    blurRadius = 18.dp,
                    refractionHeight = 14.dp,
                    refractionAmount = 22.dp,
                    chromaticAberration = 0.45f,
                    vibrancySaturation = 1.45f,
                    tintColor = fabTint,
                    specularAlpha = 0.68f,
                    enabled = glassEnabled,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

@Composable
fun LiquidSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 480f),
        label = "liquidSwitchProgress",
    )

    val trackW = 52.dp
    val trackH = 30.dp
    val thumbSize = 24.dp
    val pad = 3.dp
    val travelPx = with(androidx.compose.ui.platform.LocalDensity.current) {
        (trackW - thumbSize - pad * 2).toPx()
    }

    val trackColor = when {
        checked && isDark -> Color(0xFF5FD0FF).copy(alpha = 0.78f)
        checked && !isDark -> Color(0xFF17303F).copy(alpha = 0.88f)
        isDark -> Color.White.copy(alpha = 0.14f)
        else -> Color(0xFF17303F).copy(alpha = 0.16f)
    }

    val borderColor = when {
        checked && isDark -> Color(0xFF9CE2FF).copy(alpha = 0.65f)
        checked && !isDark -> Color(0xFF3A7094).copy(alpha = 0.55f)
        isDark -> Color.White.copy(alpha = 0.22f)
        else -> Color(0xFF17303F).copy(alpha = 0.22f)
    }

    val toggleModifier = if (onCheckedChange != null) {
        Modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .width(trackW)
            .height(trackH)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(trackColor)
            .border(1.dp, borderColor, CircleShape)
            .then(toggleModifier)
            .padding(pad),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset((travelPx * progress).roundToInt(), 0) }
                .size(thumbSize)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(if (checked && isDark) Color(0xFFF6FBFF) else Color.White)
        )
    }
}

@Composable
fun LiquidDialogSurface(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = RoundedCornerShape(26.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val ambient = LocalAmbientBackdrop.current
    val overlay = LocalContentBackdrop.current
    val glassEnabled = LocalLiquidGlassEnabled.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    val dialogTint = if (isDark) {
        Color(0xFF0E1D2C).copy(alpha = 0.80f)
    } else {
        Color(0xFFF5F9FD).copy(alpha = 0.88f)
    }

    Column(
        modifier = modifier
            .clip(shape)
            .liquidGlass(
                backdrop = ambient,
                overlayBackdrop = overlay,
                shape = shape,
                blurRadius = 24.dp,
                refractionHeight = 14.dp,
                refractionAmount = 18.dp,
                chromaticAberration = 0.18f,
                vibrancySaturation = 1.35f,
                tintColor = dialogTint,
                specularAlpha = 0.48f,
                enabled = glassEnabled,
            ),
        content = content,
    )
}
