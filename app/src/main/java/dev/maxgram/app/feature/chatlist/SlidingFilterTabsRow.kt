package dev.maxgram.app.feature.chatlist

import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.components.RollingCounterBadge
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class SlidingTabEntry(
    val id: String,
    val title: String,
    val badgeCount: Int = 0,
    val allUnreadMuted: Boolean = false,
)

/**
 * Telegram Android 13.4.6 `FilterTabsView`-faithful sliding pill strip:
 * - Single shared pill indicator continuously interpolates X and width directly in `drawBehind`.
 * - Each tab uses `RollingCounterBadge` and distinguishes muted vs unmuted unread counts.
 * - Auto-centers active tab on change (`320 ms`, `EASE_OUT_QUINT`).
 */
@Composable
fun SlidingFilterTabsRow(
    tabs: List<SlidingTabEntry>,
    selectedIndex: Int,
    positionProvider: () -> Float,
    onTabClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    val tabBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val horizontalPadPx = remember(density) { with(density) { 6.dp.toPx() } }

    LaunchedEffect(tabs.size) {
        tabBounds.keys.filter { it >= tabs.size }.forEach { tabBounds.remove(it) }
    }

    LaunchedEffect(selectedIndex, viewportWidthPx, tabBounds[selectedIndex]) {
        val bounds = tabBounds[selectedIndex] ?: return@LaunchedEffect
        if (viewportWidthPx <= 0 || scrollState.maxValue <= 0) return@LaunchedEffect
        val tabCenter = bounds.first + bounds.second / 2f + horizontalPadPx
        val target = (tabCenter - viewportWidthPx / 2f).roundToInt().coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(
            value = target,
            animationSpec = tween(MaxMotion.MainTabSwitchDurationMs, easing = MaxMotion.EaseOutQuintEasing),
        )
    }

    val pillBgColor = colors.tabPillSelectedBg
    val activeTextColor = colors.tabPillSelectedText
    val inactiveTextColor = colors.primaryText.copy(alpha = 0.72f)
    val activeBadgeBg = colors.accent
    val inactiveBadgeBg = colors.tabBadgeBg
    val inactiveBadgeText = colors.tabBadgeText

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidthPx = it.width }
            .horizontalScroll(scrollState)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .drawBehind {
                    if (tabs.isEmpty()) return@drawBehind
                    val pos = positionProvider().coerceIn(0f, (tabs.size - 1).coerceAtLeast(0).toFloat())
                    val low = floor(pos).toInt().coerceIn(0, tabs.lastIndex)
                    val high = ceil(pos).toInt().coerceIn(0, tabs.lastIndex)
                    val frac = (pos - low).coerceIn(0f, 1f)

                    val b1 = tabBounds[low]
                    val b2 = tabBounds[high] ?: b1
                    if (b1 != null && b2 != null) {
                        val x = b1.first + (b2.first - b1.first) * frac
                        val w = b1.second + (b2.second - b1.second) * frac
                        val pillH = size.height
                        val r = pillH / 2f
                        drawRoundRect(
                            color = pillBgColor,
                            topLeft = Offset(x, 0f),
                            size = Size(w.coerceAtLeast(0f), pillH),
                            cornerRadius = CornerRadius(r, r),
                        )
                    }
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            tabs.forEachIndexed { index, tab ->
                // Read only settled selectedIndex in composition so horizontal pager drags
                // animate the pill in drawBehind with ZERO tab recompositions per frame!
                val isSelected = index == selectedIndex
                val fg = if (isSelected) activeTextColor else inactiveTextColor
                val badgeBg = if (isSelected && !tab.allUnreadMuted) activeBadgeBg else inactiveBadgeBg
                val badgeFg = if (isSelected && !tab.allUnreadMuted) Color.White else inactiveBadgeText

                Row(
                    modifier = Modifier
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            val x = coords.positionInParent().x
                            val w = coords.size.width.toFloat()
                            val prev = tabBounds[index]
                            if (prev == null || abs(prev.first - x) > 0.5f || abs(prev.second - w) > 0.5f) {
                                tabBounds[index] = x to w
                            }
                        }
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onTabClick(index) },
                        )
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = tab.title,
                        color = fg,
                        fontSize = MaxTypographyTokens.tabLabel,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                    if (tab.badgeCount > 0) {
                        RollingCounterBadge(
                            count = tab.badgeCount,
                            backgroundColor = badgeBg,
                            textColor = badgeFg,
                            height = MaxDimens.filterTabCounterHeight,
                            cornerRadius = 9.dp,
                            horizontalPadding = 5.dp,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            capAt999 = true,
                        )
                    }
                }
            }
        }
    }
}
