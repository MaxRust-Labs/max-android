package dev.maxgram.app.feature.chatlist

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * Telegram-style horizontal swipe wrapper for dialog rows:
 * - Zero idle overhead and ZERO recompositions during horizontal drag (all reads live inside
 *   `graphicsLayer` / `drawBehind`).
 * - Soft rubber-band resistance beyond `72 dp` threshold.
 * - Swipe left -> Archive / Unarchive.
 * - Swipe right -> Pin / Unpin.
 */
@Composable
fun SwipeableDialogRow(
    isPinned: Boolean,
    isArchived: Boolean,
    enabled: Boolean,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val thresholdPx = remember(density) { with(density) { 72.dp.toPx() } }
    val maxDragPx = remember(density) { with(density) { 128.dp.toPx() } }

    LaunchedEffect(enabled, isPinned, isArchived) { offsetX.snapTo(0f) }

    val pinBg = colors.swipePinBg
    val pinBgSoft = remember(pinBg) { pinBg.copy(alpha = 0.72f) }
    val archiveBg = colors.swipeArchiveBg
    val archiveBgSoft = remember(archiveBg) { archiveBg.copy(alpha = 0.72f) }

    Box(modifier = modifier.fillMaxWidth()) {
        // Background action layer drawn strictly in draw/layer phase (0 recompositions during swipe)
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val x = offsetX.value
                    if (abs(x) <= 1f) return@drawBehind
                    val swipingRight = x > 0f
                    val past = abs(x) >= thresholdPx
                    drawRect(
                        color = when {
                            swipingRight && past -> pinBg
                            swipingRight -> pinBgSoft
                            past -> archiveBg
                            else -> archiveBgSoft
                        },
                    )
                },
        ) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = if (offsetX.value > 2f) 1f else 0f },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = if (isPinned) "Открепить" else "Закрепить",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .padding(horizontal = 20.dp)
                    .graphicsLayer { alpha = if (offsetX.value < -2f) 1f else 0f },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = if (isArchived) "Из архива" else "В архив",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Icon(
                    imageVector = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .background(colors.listBackground)
                .pointerInput(enabled, isPinned, isArchived) {
                    if (!enabled) return@pointerInput
                    var rawDrag = 0f
                    var armed = false
                    detectHorizontalDragGestures(
                        onDragStart = {
                            rawDrag = 0f
                            armed = false
                            scope.launch { offsetX.stop() }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            rawDrag += dragAmount
                            val absRaw = abs(rawDrag)
                            val damped = if (absRaw <= thresholdPx) {
                                rawDrag
                            } else {
                                val extra = absRaw - thresholdPx
                                sign(rawDrag) * (thresholdPx + extra * 0.35f).coerceAtMost(maxDragPx)
                            }
                            val nowArmed = abs(damped) >= thresholdPx
                            if (nowArmed && !armed) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            armed = nowArmed
                            scope.launch { offsetX.snapTo(damped) }
                        },
                        onDragCancel = {
                            scope.launch {
                                offsetX.animateTo(0f, tween(180, easing = MaxMotion.EaseOutQuintEasing))
                            }
                        },
                        onDragEnd = {
                            val finalX = rawDrag
                            scope.launch {
                                offsetX.animateTo(0f, tween(180, easing = MaxMotion.EaseOutQuintEasing))
                            }
                            if (finalX >= thresholdPx) {
                                onTogglePin()
                            } else if (finalX <= -thresholdPx) {
                                onToggleArchive()
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}
