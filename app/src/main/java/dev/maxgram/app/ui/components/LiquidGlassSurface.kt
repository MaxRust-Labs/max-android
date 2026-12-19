package dev.maxgram.app.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import kotlin.math.roundToInt

private const val BLUR_DOWNSCALE = 0.16f
private const val BLUR_UPSCALE = 1f / BLUR_DOWNSCALE

/**
 * Shared backdrop state for floating glass surfaces.
 *
 * Defaults to `liveBlurEnabled = false` so scrolling chat lists never pay full-screen
 * offscreen recording + RenderEffect blur on every 60/120 Hz frame. Instead, glass capsules
 * render a crisp translucent tinted surface with a 0.4 dp vertical gradient specular border
 * and soft drop shadow at near-zero GPU cost.
 *
 * Coordinates and content readiness are stored as plain mutable fields (never Compose `State`)
 * so `onGloballyPositioned` and `drawWithContent` never trigger recomposition storms.
 */
@Stable
class GlassBackdropState(
    val sourceLayer: GraphicsLayer?,
    val blurredLayer: GraphicsLayer?,
    val liveBlurEnabled: Boolean,
) {
    var rootOriginX: Float = 0f
    var rootOriginY: Float = 0f

    @Volatile var hasContent: Boolean = false
}

@Composable
fun rememberGlassBackdropState(liveBlurEnabled: Boolean = false): GlassBackdropState {
    if (!liveBlurEnabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return remember(liveBlurEnabled) {
            GlassBackdropState(sourceLayer = null, blurredLayer = null, liveBlurEnabled = false)
        }
    }
    val sourceLayer = rememberGraphicsLayer()
    val blurredLayer = rememberGraphicsLayer()
    return remember(sourceLayer, blurredLayer) {
        blurredLayer.renderEffect = RenderEffect.createBlurEffect(
            6f,
            6f,
            Shader.TileMode.CLAMP,
        ).asComposeRenderEffect()
        GlassBackdropState(sourceLayer, blurredLayer, liveBlurEnabled = true)
    }
}

val LocalGlassBackdrop = compositionLocalOf<GlassBackdropState?> { null }

/**
 * Attaches this composable as the recording source for [state] only when live blur is enabled.
 * In default fast mode this is a zero-cost no-op modifier.
 */
fun Modifier.glassBackdropSource(state: GlassBackdropState?): Modifier {
    if (state == null || !state.liveBlurEnabled || state.sourceLayer == null || state.blurredLayer == null) {
        return this
    }
    val sourceLayer = state.sourceLayer
    val blurredLayer = state.blurredLayer
    return this
        .onGloballyPositioned { coords ->
            val pos = coords.positionInRoot()
            state.rootOriginX = pos.x
            state.rootOriginY = pos.y
        }
        .drawWithContent {
            sourceLayer.record {
                this@drawWithContent.drawContent()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val dw = (size.width * BLUR_DOWNSCALE).roundToInt().coerceAtLeast(1)
                val dh = (size.height * BLUR_DOWNSCALE).roundToInt().coerceAtLeast(1)
                blurredLayer.record(size = IntSize(dw, dh)) {
                    scale(scaleX = BLUR_DOWNSCALE, scaleY = BLUR_DOWNSCALE, pivot = Offset.Zero) {
                        drawLayer(sourceLayer)
                    }
                }
            }
            state.hasContent = true
            drawLayer(sourceLayer)
        }
}

/**
 * Liquid Glass capsule matching Telegram Android 13.4.6 visuals at 120 fps:
 * - Default fast path: translucent tinted glass + cached specular sheen + 0.4 dp gradient border.
 * - Optional live-blur path (API 31+ when `liveBlurEnabled = true`): zero-recomposition slice blit.
 */
@Composable
fun LiquidGlassSurface(
    shape: Shape,
    modifier: Modifier = Modifier,
    surfaceColor: Color = LocalMaxColors.current.glassPanelSurface,
    borderTopColor: Color = LocalMaxColors.current.glassPanelBorderTop,
    borderBottomColor: Color = LocalMaxColors.current.glassPanelBorderBottom,
    shadowColor: Color = LocalMaxColors.current.glassPanelShadow,
    cornerRadius: Dp = MaxDimens.filterTabsCapsuleRadius,
    shadowElevation: Dp = 2.dp,
    strokeWidth: Dp = MaxDimens.glassStrokeWidth,
    @Suppress("UNUSED_PARAMETER") blurRadius: Dp = 12.dp,
    backdrop: GlassBackdropState? = LocalGlassBackdrop.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = LocalMaxColors.current
    val supportsLiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        backdrop.liveBlurEnabled &&
        backdrop.blurredLayer != null
    val originHolder = remember { FloatArray(2) }

    val effectiveSurfaceColor = remember(surfaceColor, supportsLiveBlur, colors.isDark) {
        if (supportsLiveBlur) {
            surfaceColor.copy(alpha = if (colors.isDark) 0.72f else 0.78f)
        } else {
            surfaceColor.copy(alpha = if (colors.isDark) 0.90f else 0.93f)
        }
    }

    Box(
        modifier = modifier
            .then(
                if (supportsLiveBlur) {
                    Modifier.onGloballyPositioned { coords ->
                        val pos = coords.positionInRoot()
                        originHolder[0] = pos.x
                        originHolder[1] = pos.y
                    }
                } else {
                    Modifier
                },
            )
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
                clip = false,
            )
            .clip(shape),
    ) {
        if (supportsLiveBlur) {
            val blurred = backdrop!!.blurredLayer!!
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (!backdrop.hasContent) return@drawBehind
                        val dx = backdrop.rootOriginX - originHolder[0]
                        val dy = backdrop.rootOriginY - originHolder[1]
                        translate(left = dx, top = dy) {
                            scale(scaleX = BLUR_UPSCALE, scaleY = BLUR_UPSCALE, pivot = Offset.Zero) {
                                drawLayer(blurred)
                            }
                        }
                    },
            )
        }

        Box(
            modifier = Modifier
                .background(effectiveSurfaceColor)
                .drawWithCache {
                    val sheenBrush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.055f else 0.28f),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (colors.isDark) 0.07f else 0.025f),
                        ),
                    )
                    val borderBrush = Brush.verticalGradient(
                        colors = listOf(borderTopColor, borderBottomColor),
                    )
                    val strokePx = strokeWidth.toPx().coerceAtLeast(1f)
                    val half = strokePx / 2f
                    val radiusPx = cornerRadius.toPx()
                    val stroke = Stroke(width = strokePx)
                    val borderTopLeft = Offset(half, half)
                    val borderSize = Size(
                        width = (size.width - strokePx).coerceAtLeast(0f),
                        height = (size.height - strokePx).coerceAtLeast(0f),
                    )
                    val borderRadius = CornerRadius(
                        x = (radiusPx - half).coerceAtLeast(0f),
                        y = (radiusPx - half).coerceAtLeast(0f),
                    )
                    onDrawBehind {
                        drawRect(brush = sheenBrush)
                        drawRoundRect(
                            brush = borderBrush,
                            topLeft = borderTopLeft,
                            size = borderSize,
                            cornerRadius = borderRadius,
                            style = stroke,
                        )
                    }
                },
            content = content,
        )
    }
}

/**
 * Smooth bottom gradient fade under the floating MainTabs pill (matching Telegram `FadeView`).
 */
@Composable
fun BottomFadeScrim(
    modifier: Modifier = Modifier,
    baseColor: Color = LocalMaxColors.current.listBackground,
) {
    Box(
        modifier = modifier
            .drawWithCache {
                val brush = Brush.verticalGradient(
                    0.0f to baseColor.copy(alpha = 0f),
                    0.45f to baseColor.copy(alpha = 0.55f),
                    0.82f to baseColor.copy(alpha = 0.88f),
                    1.0f to baseColor.copy(alpha = 0.96f),
                )
                onDrawBehind {
                    drawRect(brush = brush)
                }
            },
    )
}
