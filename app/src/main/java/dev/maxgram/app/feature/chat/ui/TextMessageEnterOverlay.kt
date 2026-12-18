package dev.maxgram.app.feature.chat.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import kotlin.math.roundToInt

const val MAX_ENTER_TRANSITION_LINES = 10

@Immutable
data class ActiveTextEnterTransition(
    val cid: Long,
    val text: String,
    val startBoundsInWindow: Rect?,
    val lineCount: Int,
)

@Immutable
data class EnterTransitionFrame(
    val yProgress: Float,
    val xProgress: Float,
    val scale: Float,
    val bubbleAlpha: Float,
)

/**
 * Computes frame interpolation matching Telegram's `TextMessageEnterTransition`:
 * - Linear `t in [0, 1]` over 250 ms
 * - `yProgress` via `DEFAULT_INTERPOLATOR` (`CubicBezier(0.25, 0.1, 0.25, 1.0)`)
 * - `xProgress` via `EASE_OUT(EASE_OUT_QUINT(t))`
 * - text scale `1.125 -> 1.0` (`18 sp / 16 sp`) by `xProgress`
 * - bubble chrome alpha `min(1, t / 0.4f)`
 */
fun computeEnterTransitionFrame(t: Float): EnterTransitionFrame {
    val clamped = t.coerceIn(0f, 1f)
    val yProg = MaxMotion.DefaultEasing.transform(clamped)
    val quint = MaxMotion.EaseOutQuintEasing.transform(clamped)
    val xProg = MaxMotion.EaseOutEasing.transform(quint)
    val scale = 1.125f + (1.0f - 1.125f) * xProg
    val alpha = (clamped / 0.4f).coerceIn(0f, 1f)
    return EnterTransitionFrame(
        yProgress = yProg,
        xProgress = xProg,
        scale = scale,
        bubbleAlpha = alpha,
    )
}

fun areSystemAnimationsEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        scale > 0f
    }.getOrDefault(true)
}

/**
 * Renders the single flying text bubble during a 250 ms send transition from the composer
 * rect to the target message bubble rect, keeping the real bubble hidden until completion
 * so early ACK or rapid resend never shows duplicate visible text.
 */
@Composable
fun TextMessageEnterOverlay(
    transition: ActiveTextEnterTransition?,
    targetBoundsInWindow: Rect?,
    onFinished: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (transition == null) return

    val context = LocalContext.current
    val animationsEnabled = remember(context) { areSystemAnimationsEnabled(context) }

    if (!animationsEnabled ||
        transition.startBoundsInWindow == null ||
        transition.lineCount > MAX_ENTER_TRANSITION_LINES
    ) {
        LaunchedEffect(transition.cid) {
            onFinished(transition.cid)
        }
        return
    }

    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val progress = remember(transition.cid) { Animatable(0f) }
    var overlayOriginInWindow by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }

    LaunchedEffect(transition.cid) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = MaxMotion.TextEnterTransitionDurationMs,
                easing = LinearEasing,
            ),
        )
        onFinished(transition.cid)
    }

    val frame = computeEnterTransitionFrame(progress.value)
    val start = transition.startBoundsInWindow
    val end = targetBoundsInWindow ?: Rect(
        left = start.right - 220f,
        top = start.top - 110f,
        right = start.right,
        bottom = start.top - 40f,
    )

    val currentX = (start.left + (end.left - start.left) * frame.xProgress) - overlayOriginInWindow.x
    val currentY = (start.top + (end.top - start.top) * frame.yProgress) - overlayOriginInWindow.y

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .onGloballyPositioned { overlayOriginInWindow = it.positionInWindow() },
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(currentX.roundToInt(), currentY.roundToInt()) }
                .widthIn(min = 56.dp, max = 310.dp)
                .clip(
                    telegramBubbleShape(
                        isOutgoing = true,
                        isFirstInGroup = true,
                        isLastInGroup = true,
                        density = density,
                    ),
                )
                .background(colors.outgoingBubble.copy(alpha = frame.bubbleAlpha))
                .padding(horizontal = 11.dp, vertical = 7.dp),
        ) {
            Text(
                text = transition.text,
                color = colors.primaryText,
                fontSize = MaxTypographyTokens.messageBody,
                lineHeight = 20.sp,
                modifier = Modifier.graphicsLayer {
                    scaleX = frame.scale
                    scaleY = frame.scale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
            )
        }
    }
}
