// Adapted from Kyant0/AndroidLiquidGlass (Apache 2.0) and tiann/KernelSU
package com.rifsxd.ksunext.ui.liquid

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

private const val ROUNDED_RECT_SDF = """
float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        float2 clampedCorner = max(cornerCoord, 0.0);
        float len = length(clampedCorner);
        return len > 0.0001 ? sign(coord) * (clampedCorner / len) : float2(0.0, 0.0);
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

private const val ROUNDED_RECT_REFRACTION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    float cx = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - cx * cx));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - (-sd / max(refractionHeight, 0.001))) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 centerDir = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0, 0.0);
    float2 gradRaw = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * centerDir;
    float2 grad = length(gradRaw) > 0.001 ? normalize(gradRaw) : float2(0.0, 0.0);

    float2 refractedCoord = coord + d * grad;
    return content.eval(refractedCoord);
}
"""

private const val ROUNDED_RECT_REFRACTION_WITH_DISPERSION_SHADER = """
uniform shader content;

uniform float2 size;
uniform float2 offset;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    float cx = clamp(x, 0.0, 1.0);
    return 1.0 - sqrt(max(0.0, 1.0 - cx * cx));
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = (coord + offset) - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);

    float sd = sdRoundedRect(centeredCoord, halfSize, radius);
    if (-sd >= refractionHeight) {
        return content.eval(coord);
    }
    sd = min(sd, 0.0);

    float d = circleMap(1.0 - (-sd / max(refractionHeight, 0.001))) * refractionAmount;
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 centerDir = length(centeredCoord) > 0.001 ? normalize(centeredCoord) : float2(0.0, 0.0);
    float2 gradRaw = gradSdRoundedRect(centeredCoord, halfSize, gradRadius) + depthEffect * centerDir;
    float2 grad = length(gradRaw) > 0.001 ? normalize(gradRaw) : float2(0.0, 0.0);

    float2 refractedCoord = coord + d * grad;
    float denom = max(halfSize.x * halfSize.y, 1.0);
    float dispersionIntensity = chromaticAberration * ((centeredCoord.x * centeredCoord.y) / denom);
    float2 dispersedCoord = d * grad * dispersionIntensity;

    half4 color = half4(0.0);

    half4 red = content.eval(refractedCoord + dispersedCoord);
    color.r += red.r / 3.5;
    color.a += red.a / 7.0;

    half4 orange = content.eval(refractedCoord + dispersedCoord * (2.0 / 3.0));
    color.r += orange.r / 3.5;
    color.g += orange.g / 7.0;
    color.a += orange.a / 7.0;

    half4 yellow = content.eval(refractedCoord + dispersedCoord * (1.0 / 3.0));
    color.r += yellow.r / 3.5;
    color.g += yellow.g / 3.5;
    color.a += yellow.a / 7.0;

    half4 green = content.eval(refractedCoord);
    color.g += green.g / 3.5;
    color.a += green.a / 7.0;

    half4 cyan = content.eval(refractedCoord - dispersedCoord * (1.0 / 3.0));
    color.g += cyan.g / 3.5;
    color.b += cyan.b / 3.0;
    color.a += cyan.a / 7.0;

    half4 blue = content.eval(refractedCoord - dispersedCoord * (2.0 / 3.0));
    color.b += blue.b / 3.0;
    color.a += blue.a / 7.0;

    half4 purple = content.eval(refractedCoord - dispersedCoord);
    color.r += purple.r / 7.0;
    color.b += purple.b / 3.0;
    color.a += purple.a / 7.0;

    return color;
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33LensHelper {
    fun chainLens(
        baseEffect: AndroidRenderEffect?,
        width: Float,
        height: Float,
        cornerRadiusPx: Float,
        refractionHeightPx: Float,
        refractionAmountPx: Float,
        depthEffect: Boolean,
        chromaticAberration: Float,
    ): AndroidRenderEffect? {
        return try {
            val dispersion = chromaticAberration > 0.01f
            val shaderStr = if (dispersion) {
                ROUNDED_RECT_REFRACTION_WITH_DISPERSION_SHADER
            } else {
                ROUNDED_RECT_REFRACTION_SHADER
            }
            val maxR = minOf(width, height) * 0.5f
            val r = cornerRadiusPx.coerceIn(0f, maxR)
            val safeHeight = refractionHeightPx.coerceIn(1f, minOf(width, height) * 0.48f)

            val shader = RuntimeShader(shaderStr).apply {
                setFloatUniform("size", width, height)
                setFloatUniform("offset", 0f, 0f)
                setFloatUniform("cornerRadii", r, r, r, r)
                setFloatUniform("refractionHeight", safeHeight)
                setFloatUniform("refractionAmount", -refractionAmountPx)
                setFloatUniform("depthEffect", if (depthEffect) 1f else 0f)
                if (dispersion) {
                    setFloatUniform("chromaticAberration", chromaticAberration)
                }
            }
            val lensEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
            if (baseEffect != null) {
                AndroidRenderEffect.createChainEffect(lensEffect, baseEffect)
            } else {
                lensEffect
            }
        } catch (_: Throwable) {
            baseEffect
        }
    }
}

@RequiresApi(Build.VERSION_CODES.S)
fun buildLiquidComposeRenderEffect(
    width: Float,
    height: Float,
    cornerRadiusPx: Float,
    blurRadiusPx: Float,
    refractionHeightPx: Float,
    refractionAmountPx: Float,
    depthEffect: Boolean,
    chromaticAberration: Float,
    vibrancySaturation: Float,
): RenderEffect? {
    if (width < 4f || height < 4f) return null
    var effect: AndroidRenderEffect? = null

    if (blurRadiusPx > 0.5f) {
        effect = AndroidRenderEffect.createBlurEffect(
            blurRadiusPx,
            blurRadiusPx,
            Shader.TileMode.CLAMP,
        )
    }

    if (vibrancySaturation != 1f) {
        val cm = ColorMatrix().apply { setSaturation(vibrancySaturation) }
        val cf = ColorMatrixColorFilter(cm)
        effect = if (effect != null) {
            AndroidRenderEffect.createColorFilterEffect(cf, effect)
        } else {
            AndroidRenderEffect.createColorFilterEffect(cf)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        refractionHeightPx > 1f &&
        refractionAmountPx > 1f
    ) {
        effect = Api33LensHelper.chainLens(
            baseEffect = effect,
            width = width,
            height = height,
            cornerRadiusPx = cornerRadiusPx,
            refractionHeightPx = refractionHeightPx,
            refractionAmountPx = refractionAmountPx,
            depthEffect = depthEffect,
            chromaticAberration = chromaticAberration,
        )
    }

    return effect?.asComposeRenderEffect()
}
