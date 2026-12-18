package dev.maxgram.app.feature.chat.ui

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.MaxDimens
import kotlin.math.min

/**
 * Telegram `MessageDrawable` faithful bubble shape:
 * - `bubbleRadius = 17 dp`, `nearRad = 6 dp`
 * - `hasTail` (`isLastInGroup`): `5.4 dp` tail protrusion with `13x20 dp` concave arc (`-83° / +83°`)
 * - Non-tail grouped bubbles (`!isLastInGroup`): `6 dp` near radius on the grouped side.
 */
fun telegramBubbleShape(
    isOutgoing: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    density: Density,
): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return@GenericShape

    with(density) {
        val rad = min(MaxDimens.bubbleCornerRadius.toPx(), min(w, h) / 2f)
        val nearRad = min(MaxDimens.bubbleNearCornerRadius.toPx(), rad)
        val tailPad = 5.4.dp.toPx()
        val arcW = 13.dp.toPx()
        val arcH = 20.dp.toPx()

        if (isOutgoing) {
            val bodyRight = w - tailPad
            val topRightRad = if (!isFirstInGroup) nearRad else rad
            val bottomRightRad = nearRad

            if (isLastInGroup) {
                moveTo(w - 1.dp.toPx(), h)
            } else {
                moveTo(bodyRight - bottomRightRad, h)
            }
            // Bottom-left corner
            lineTo(rad, h)
            arcTo(Rect(0f, h - rad * 2f, rad * 2f, h), 90f, 90f, false)
            // Top-left corner
            lineTo(0f, rad)
            arcTo(Rect(0f, 0f, rad * 2f, rad * 2f), 180f, 90f, false)
            // Top-right corner
            lineTo(bodyRight - topRightRad, 0f)
            arcTo(
                Rect(bodyRight - topRightRad * 2f, 0f, bodyRight, topRightRad * 2f),
                270f,
                90f,
                false,
            )
            // Right edge -> bottom-right tail or rounded corner
            if (isLastInGroup) {
                val arcTop = (h - arcH).coerceAtLeast(topRightRad)
                lineTo(bodyRight, arcTop)
                arcTo(
                    Rect(bodyRight, arcTop, bodyRight + arcW, h),
                    180f,
                    -83f,
                    false,
                )
            } else {
                lineTo(bodyRight, h - bottomRightRad)
                arcTo(
                    Rect(bodyRight - bottomRightRad * 2f, h - bottomRightRad * 2f, bodyRight, h),
                    0f,
                    90f,
                    false,
                )
            }
            close()
        } else {
            val bodyLeft = tailPad
            val topLeftRad = if (!isFirstInGroup) nearRad else rad
            val bottomLeftRad = nearRad

            if (isLastInGroup) {
                moveTo(1.dp.toPx(), h)
            } else {
                moveTo(bodyLeft + bottomLeftRad, h)
            }
            // Bottom-right corner
            lineTo(w - rad, h)
            arcTo(Rect(w - rad * 2f, h - rad * 2f, w, h), 90f, -90f, false)
            // Top-right corner
            lineTo(w, rad)
            arcTo(Rect(w - rad * 2f, 0f, w, rad * 2f), 0f, -90f, false)
            // Top-left corner
            lineTo(bodyLeft + topLeftRad, 0f)
            arcTo(
                Rect(bodyLeft, 0f, bodyLeft + topLeftRad * 2f, topLeftRad * 2f),
                270f,
                -90f,
                false,
            )
            // Left edge -> bottom-left tail or rounded corner
            if (isLastInGroup) {
                val arcTop = (h - arcH).coerceAtLeast(topLeftRad)
                lineTo(bodyLeft, arcTop)
                arcTo(
                    Rect(bodyLeft - arcW, arcTop, bodyLeft, h),
                    0f,
                    83f,
                    false,
                )
            } else {
                lineTo(bodyLeft, h - bottomLeftRad)
                arcTo(
                    Rect(bodyLeft, h - bottomLeftRad * 2f, bodyLeft + bottomLeftRad * 2f, h),
                    180f,
                    -90f,
                    false,
                )
            }
            close()
        }
    }
}

/**
 * Helper to determine whether the timestamp + status ticks fit on the last line of the text
 * using Telegram's `timeMore = timeW + 6 dp + (out ? 20.5 dp : 0) + extraTimeX` rule.
 */
fun canPlaceTimeInline(
    lastLineWidthPx: Float,
    maxContentWidthPx: Float,
    timeWidthPx: Float,
    isOutgoing: Boolean,
    density: Density,
    extraTimeXPx: Float = 0f,
): Boolean = with(density) {
    val timeMore = timeWidthPx + 6.dp.toPx() + (if (isOutgoing) 20.5.dp.toPx() else 0f) + extraTimeXPx
    lastLineWidthPx + timeMore <= maxContentWidthPx
}

fun buildTelegramBubblePath(
    width: Float,
    height: Float,
    isOutgoing: Boolean,
    isFirstInGroup: Boolean,
    isLastInGroup: Boolean,
    density: Density,
): Path {
    val p = Path()
    val outline = telegramBubbleShape(isOutgoing, isFirstInGroup, isLastInGroup, density)
        .createOutline(androidx.compose.ui.geometry.Size(width, height), androidx.compose.ui.unit.LayoutDirection.Ltr, density)
    if (outline is androidx.compose.ui.graphics.Outline.Generic) {
        p.addPath(outline.path)
    }
    return p
}
