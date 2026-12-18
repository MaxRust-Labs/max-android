package dev.maxgram.app.ui.navigation

import android.os.Build
import android.view.animation.DecelerateInterpolator
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

data class ChatDestination(
    val chatId: Long,
    val messageId: Long = 0L,
    val timeMs: Long = 0L,
)

/**
 * Telegram `ActionBarLayout`-compatible two-layer interactive navigation host.
 * Keeps `rootContent` (chat list + tabs + scroll state) mounted below `chatContent`
 * until push/pop or swipe-back completes.
 */
@Composable
fun TelegramNavigationHost(
    activeChat: ChatDestination?,
    onRequestClose: () -> Unit,
    modifier: Modifier = Modifier,
    rootContent: @Composable () -> Unit,
    chatContent: @Composable (dest: ChatDestination, requestBack: () -> Unit) -> Unit,
) {
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var renderedChat by remember { mutableStateOf(activeChat) }
    var isClosing by remember { mutableStateOf(false) }
    var popCommitted by remember { mutableStateOf(false) }

    val slideOffsetPx = remember { Animatable(0f) }
    val overlayAlpha = remember { Animatable(1f) }
    val predictiveScale = remember { Animatable(1f) }
    var isDragging by remember { mutableStateOf(false) }

    val pushDistancePx = remember(density) { with(density) { 48.dp.toPx() } }
    val swipeCaptureThresholdPx = remember(density) { with(density) { MaxDimens.swipeBackEdgeThreshold.toPx() } }
    val parallaxTxPx = remember(density) { with(density) { 4.dp.toPx() } }
    val predictiveMaxDxPx = remember(density) { with(density) { 56.dp.toPx() } }
    val shadowElevationPx = remember(density) { with(density) { 4.dp.toPx() } }
    val roundedCornerRadius = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 28.dp else 0.dp }
    val standardDecelerate = remember { DecelerateInterpolator(1.5f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)

        LaunchedEffect(activeChat) {
            if (activeChat != null) {
                val isNewPush = renderedChat != activeChat
                renderedChat = activeChat
                isClosing = false
                popCommitted = false
                predictiveScale.snapTo(1f)
                if (isNewPush) {
                    overlayAlpha.snapTo(0f)
                    slideOffsetPx.snapTo(pushDistancePx)
                    launch {
                        overlayAlpha.animateTo(
                            1f,
                            tween(MaxMotion.NavigationTransitionDurationMs, easing = MaxMotion.EaseOutEasing),
                        )
                    }
                    slideOffsetPx.animateTo(
                        0f,
                        tween(MaxMotion.NavigationTransitionDurationMs, easing = MaxMotion.EaseOutEasing),
                    )
                }
            } else if (renderedChat != null && !popCommitted) {
                isClosing = true
                popCommitted = true
                launch {
                    overlayAlpha.animateTo(
                        0f,
                        tween(MaxMotion.NavigationTransitionDurationMs, easing = MaxMotion.EaseOutEasing),
                    )
                }
                slideOffsetPx.animateTo(
                    pushDistancePx,
                    tween(MaxMotion.NavigationTransitionDurationMs, easing = MaxMotion.EaseOutEasing),
                )
                renderedChat = null
                isClosing = false
                slideOffsetPx.snapTo(0f)
                overlayAlpha.snapTo(1f)
                predictiveScale.snapTo(1f)
            }
        }

        fun commitPop(fromSwipe: Boolean) {
            if (popCommitted || renderedChat == null) return
            popCommitted = true
            isClosing = true
            keyboard?.hide()
            scope.launch {
                val currentX = slideOffsetPx.value.coerceIn(0f, widthPx)
                val dist = (widthPx - currentX).coerceAtLeast(0f)
                val duration = if (fromSwipe) {
                    max((200f * dist / widthPx).roundToInt(), 50)
                } else {
                    MaxMotion.NavigationTransitionDurationMs
                }
                if (!fromSwipe) {
                    launch {
                        overlayAlpha.animateTo(0f, tween(duration, easing = MaxMotion.EaseOutEasing))
                    }
                }
                val targetX = if (fromSwipe) widthPx else pushDistancePx
                slideOffsetPx.animateTo(targetX, tween(duration, easing = MaxMotion.EaseOutEasing))
                renderedChat = null
                isClosing = false
                slideOffsetPx.snapTo(0f)
                overlayAlpha.snapTo(1f)
                predictiveScale.snapTo(1f)
                onRequestClose()
            }
        }

        fun cancelPop() {
            scope.launch {
                val currentX = slideOffsetPx.value.coerceAtLeast(0f)
                val duration = max((320f * currentX / widthPx).roundToInt(), 120)
                launch { predictiveScale.animateTo(1f, tween(duration, easing = MaxMotion.EaseOutQuintEasing)) }
                launch { overlayAlpha.animateTo(1f, tween(duration, easing = MaxMotion.EaseOutEasing)) }
                slideOffsetPx.animateTo(0f, tween(duration, easing = MaxMotion.EaseOutQuintEasing))
            }
        }

        val currentRendered = renderedChat
        val openProgress = if (currentRendered == null) {
            1f
        } else {
            (slideOffsetPx.value / widthPx).coerceIn(0f, 1f)
        }

        // Bottom root layer: always mounted, gently scales & translates during slide-back.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (currentRendered != null) {
                        val s = 0.95f + 0.05f * openProgress
                        scaleX = s
                        scaleY = s
                        translationX = -parallaxTxPx * (1f - openProgress)
                    }
                },
        ) {
            rootContent()
        }

        if (currentRendered != null) {
            val scrimAlpha = (96f / 255f) * (1f - openProgress) * overlayAlpha.value
            if (scrimAlpha > 0.002f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = scrimAlpha)),
                )
            }

            PredictiveBackHandler(enabled = activeChat != null && !isClosing) { progressFlow: Flow<androidx.activity.BackEventCompat> ->
                try {
                    progressFlow.collect { event ->
                        val eased = standardDecelerate.getInterpolation(event.progress.coerceIn(0f, 1f))
                        slideOffsetPx.snapTo(predictiveMaxDxPx * eased)
                        predictiveScale.snapTo(1f - 0.10f * event.progress.coerceIn(0f, 1f))
                    }
                    commitPop(fromSwipe = true)
                } catch (_: CancellationException) {
                    cancelPop()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = slideOffsetPx.value
                        alpha = overlayAlpha.value
                        scaleX = predictiveScale.value
                        scaleY = predictiveScale.value
                        shadowElevation = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && (isDragging || slideOffsetPx.value > 0f)) {
                            shadowElevationPx
                        } else {
                            0f
                        }
                        if (roundedCornerRadius > 0.dp && (isDragging || slideOffsetPx.value > 0f)) {
                            shape = RoundedCornerShape(roundedCornerRadius)
                            clip = true
                        }
                    }
                    .pointerInput(currentRendered, isClosing) {
                        if (isClosing) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val tracker = VelocityTracker()
                            tracker.addPosition(down.uptimeMillis, down.position)
                            var totalDx = 0f
                            var totalDy = 0f
                            var tracking = false

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (tracking) {
                                        isDragging = false
                                        val velX = tracker.calculateVelocity().x
                                        val x = slideOffsetPx.value
                                        if (velX >= MaxMotion.SwipeBackFlingMinVelocityPxPerSec || x >= widthPx / 3f) {
                                            commitPop(fromSwipe = true)
                                        } else {
                                            cancelPop()
                                        }
                                    }
                                    break
                                }

                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y
                                tracker.addPosition(change.uptimeMillis, change.position)

                                if (!tracking) {
                                    if (totalDx >= swipeCaptureThresholdPx && abs(totalDx) / 3f > abs(totalDy)) {
                                        tracking = true
                                        isDragging = true
                                        keyboard?.hide()
                                        change.consume()
                                    } else if (abs(totalDy) > swipeCaptureThresholdPx) {
                                        break
                                    }
                                } else {
                                    change.consume()
                                    val clampedX = (slideOffsetPx.value + delta.x).coerceIn(0f, widthPx)
                                    scope.launch { slideOffsetPx.snapTo(clampedX) }
                                }
                            }
                        }
                    },
            ) {
                chatContent(currentRendered) {
                    commitPop(fromSwipe = false)
                }
            }
        }
    }
}
