package dev.maxgram.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens

/**
 * Lightweight Telegram-style counter pill (`CounterView`).
 * Skips `AnimatedContent` composition overhead during initial row bind/recycle on scroll;
 * only animates when `count` actually changes after first frame.
 */
@Composable
fun RollingCounterBadge(
    count: Int,
    backgroundColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = MaxDimens.dialogBadgeHeight,
    cornerRadius: Dp = MaxDimens.dialogBadgeCornerRadius,
    horizontalPadding: Dp = MaxDimens.dialogBadgeHorizontalPadding,
    fontSize: TextUnit = MaxTypographyTokens.dialogBadge,
    fontWeight: FontWeight = FontWeight.Medium,
    capAt999: Boolean = false,
) {
    val initialCount = remember { count }
    val animate = count != initialCount

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = height)
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
            .padding(horizontal = horizontalPadding),
        contentAlignment = Alignment.Center,
    ) {
        if (!animate) {
            Text(
                text = if (capAt999 && count > 999) "999+" else count.toString(),
                color = textColor,
                fontSize = fontSize,
                fontWeight = fontWeight,
                maxLines = 1,
            )
        } else {
            AnimatedContent(
                targetState = count,
                transitionSpec = {
                    val up = targetState >= initialState
                    (
                        slideInVertically(tween(210, easing = MaxMotion.EaseOutQuintEasing)) { h ->
                            if (up) h / 2 else -h / 2
                        } + fadeIn(tween(170))
                        ) togetherWith
                        (
                            slideOutVertically(tween(180, easing = MaxMotion.EaseOutEasing)) { h ->
                                if (up) -h / 2 else h / 2
                            } + fadeOut(tween(140))
                            ) using
                        SizeTransform(clip = false)
                },
                label = "rolling_counter",
            ) { targetCount ->
                Text(
                    text = if (capAt999 && targetCount > 999) "999+" else targetCount.toString(),
                    color = textColor,
                    fontSize = fontSize,
                    fontWeight = fontWeight,
                    maxLines = 1,
                )
            }
        }
    }
}
