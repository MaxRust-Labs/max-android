package dev.maxgram.app.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.ui.components.GlassBackdropState
import dev.maxgram.app.ui.components.LiquidGlassSurface
import dev.maxgram.app.ui.components.LocalGlassBackdrop
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import kotlinx.coroutines.launch

enum class RootTab {
    CHATS,
    CONTACTS,
    SETTINGS,
    PROFILE,
    DEVTOOLS,
}

private val VISIBLE_ROOT_TABS = arrayOf(
    RootTab.CHATS,
    RootTab.CONTACTS,
    RootTab.SETTINGS,
    RootTab.PROFILE,
)

/**
 * Floating Liquid Glass pill bottom navigation bar matching Telegram Android 13.4.6
 * (`MainTabsActivity` / `MainTabsLayout` / `GlassTabView`):
 * - `height = 56 dp`, `margin = 8 dp`, `maxWidth = 344 dp`, `cornerRadius = 28 dp`.
 * - 4 tabs matching TG 1:1: `Чаты`, `Контакты`, `Настройки`, `Профиль`.
 * - Interactive long-press drag-scrub (`MainTabsLayout.java:407–549`): capsule scales to
 *   `1.019×`, floating pill indicator springs under the finger with haptic boundary ticks.
 */
@Composable
fun TelegramMainTabsBar(
    selectedTab: RootTab,
    unreadChatsCount: Int,
    visible: Boolean,
    onSelectTab: (RootTab) -> Unit,
    modifier: Modifier = Modifier,
    profileDisplayName: String = "MaxGram",
    profileUserId: Long = 0L,
    profileAvatarUrl: String? = null,
    backdrop: GlassBackdropState? = LocalGlassBackdrop.current,
) {
    val colors = LocalMaxColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var rowWidthPx by remember { mutableIntStateOf(0) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubTabIndex by remember { mutableIntStateOf(VISIBLE_ROOT_TABS.indexOf(selectedTab).coerceAtLeast(0)) }
    val scrubCenterX = remember { Animatable(0f) }

    val capsuleScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.019f else 1f,
        animationSpec = tween(MaxMotion.FabToggleDurationMs, easing = MaxMotion.EaseOutQuintEasing),
        label = "main_tabs_scale",
    )

    val activeHighlightIndex = if (isScrubbing) scrubTabIndex else VISIBLE_ROOT_TABS.indexOf(selectedTab)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(240, easing = MaxMotion.EaseOutEasing)) +
            slideInVertically(tween(320, easing = MaxMotion.EaseOutQuintEasing)) { it / 2 },
        exit = fadeOut(tween(180, easing = MaxMotion.EaseOutEasing)) +
            slideOutVertically(tween(240, easing = MaxMotion.EaseOutQuintEasing)) { it / 2 },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MaxDimens.mainTabsMargin, vertical = MaxDimens.mainTabsMargin),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassSurface(
                shape = RoundedCornerShape(MaxDimens.mainTabsCornerRadius),
                surfaceColor = colors.navBarSurface,
                borderTopColor = colors.glassPanelBorderTop,
                borderBottomColor = colors.glassPanelBorderBottom,
                shadowColor = colors.glassPanelShadow,
                cornerRadius = MaxDimens.mainTabsCornerRadius,
                shadowElevation = 2.67.dp,
                strokeWidth = MaxDimens.glassStrokeWidth,
                blurRadius = 12.dp,
                backdrop = backdrop,
                modifier = Modifier
                    .widthIn(max = MaxDimens.mainTabsMaxWidth)
                    .fillMaxWidth()
                    .height(MaxDimens.mainTabsHeight)
                    .graphicsLayer {
                        scaleX = capsuleScale
                        scaleY = capsuleScale
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(horizontal = MaxDimens.mainTabsPadding, vertical = 4.dp)
                        .onSizeChanged { rowWidthPx = it.width }
                        .pointerInput(selectedTab, rowWidthPx) {
                            if (rowWidthPx <= 0) return@pointerInput
                            val count = VISIBLE_ROOT_TABS.size
                            val itemW = rowWidthPx.toFloat() / count
                            val minCx = itemW / 2f
                            val maxCx = rowWidthPx - itemW / 2f

                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    isScrubbing = true
                                    val clamped = offset.x.coerceIn(minCx, maxCx)
                                    val idx = (offset.x / itemW).toInt().coerceIn(0, count - 1)
                                    scrubTabIndex = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    scope.launch {
                                        val startIdx = VISIBLE_ROOT_TABS.indexOf(selectedTab).coerceAtLeast(0)
                                        scrubCenterX.snapTo(startIdx * itemW + itemW / 2f)
                                        scrubCenterX.animateTo(
                                            targetValue = clamped,
                                            animationSpec = spring(
                                                stiffness = Spring.StiffnessMedium,
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                            ),
                                        )
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val clamped = (change.position.x).coerceIn(minCx, maxCx)
                                    val idx = (change.position.x / itemW).toInt().coerceIn(0, count - 1)
                                    if (idx != scrubTabIndex) {
                                        scrubTabIndex = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    scope.launch { scrubCenterX.snapTo(clamped) }
                                },
                                onDragCancel = {
                                    isScrubbing = false
                                },
                                onDragEnd = {
                                    val targetTab = VISIBLE_ROOT_TABS[scrubTabIndex]
                                    val targetCx = scrubTabIndex * itemW + itemW / 2f
                                    scope.launch {
                                        scrubCenterX.animateTo(
                                            targetValue = targetCx,
                                            animationSpec = spring(
                                                stiffness = Spring.StiffnessMedium,
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                            ),
                                        )
                                        isScrubbing = false
                                    }
                                    if (targetTab != selectedTab) {
                                        onSelectTab(targetTab)
                                    }
                                },
                            )
                        }
                        .drawBehind {
                            if (isScrubbing && rowWidthPx > 0) {
                                val itemW = size.width / VISIBLE_ROOT_TABS.size
                                val pillH = size.height
                                val left = (scrubCenterX.value - itemW / 2f).coerceIn(0f, size.width - itemW)
                                drawRoundRect(
                                    color = colors.navBarActivePill,
                                    topLeft = Offset(left, 0f),
                                    size = Size(itemW, pillH),
                                    cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                                )
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    MainTabPillItem(
                        label = "Чаты",
                        icon = if (activeHighlightIndex == 0) Icons.Rounded.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                        selected = activeHighlightIndex == 0,
                        suppressPill = isScrubbing,
                        badgeCount = unreadChatsCount,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedTab != RootTab.CHATS) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(RootTab.CHATS)
                            }
                        },
                    )
                    MainTabPillItem(
                        label = "Контакты",
                        icon = if (activeHighlightIndex == 1) Icons.Rounded.AccountCircle else Icons.Outlined.AccountCircle,
                        selected = activeHighlightIndex == 1,
                        suppressPill = isScrubbing,
                        badgeCount = 0,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedTab != RootTab.CONTACTS) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(RootTab.CONTACTS)
                            }
                        },
                    )
                    MainTabPillItem(
                        label = "Настройки",
                        icon = if (activeHighlightIndex == 2) Icons.Rounded.Settings else Icons.Outlined.Settings,
                        selected = activeHighlightIndex == 2,
                        suppressPill = isScrubbing,
                        badgeCount = 0,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedTab != RootTab.SETTINGS) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(RootTab.SETTINGS)
                            }
                        },
                    )
                    MainTabAvatarPillItem(
                        label = "Профиль",
                        displayName = profileDisplayName,
                        userId = profileUserId,
                        avatarUrl = profileAvatarUrl,
                        selected = activeHighlightIndex == 3,
                        suppressPill = isScrubbing,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (selectedTab != RootTab.PROFILE) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(RootTab.PROFILE)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabPillItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    suppressPill: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val selectedFactor by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(MaxMotion.MainTabSwitchDurationMs, easing = MaxMotion.EaseOutEasing),
        label = "tab_sel_factor",
    )
    val contentColor = if (selected) colors.accent else colors.primaryText.copy(alpha = 0.88f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!suppressPill && selectedFactor > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 0.6f + 0.4f * selectedFactor
                        scaleX = s
                        scaleY = s
                        alpha = selectedFactor
                    }
                    .clip(RoundedCornerShape(percent = 50))
                    .background(colors.navBarActivePill),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp),
                )
                if (badgeCount > 0) {
                    Box(
                        modifier = Modifier
                            .offset(x = 10.dp, y = (-4).dp)
                            .defaultMinSize(minWidth = 16.dp)
                            .height(16.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.unreadBadge)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = MaxTypographyTokens.navLabel,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MainTabAvatarPillItem(
    label: String,
    displayName: String,
    userId: Long,
    avatarUrl: String?,
    selected: Boolean,
    suppressPill: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val selectedFactor by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(MaxMotion.MainTabSwitchDurationMs, easing = MaxMotion.EaseOutEasing),
        label = "tab_avatar_sel_factor",
    )
    val contentColor = if (selected) colors.accent else colors.primaryText.copy(alpha = 0.88f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(percent = 50))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (!suppressPill && selectedFactor > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val s = 0.6f + 0.4f * selectedFactor
                        scaleX = s
                        scaleY = s
                        alpha = selectedFactor
                    }
                    .clip(RoundedCornerShape(percent = 50))
                    .background(colors.navBarActivePill),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .then(
                        if (selected) {
                            Modifier
                                .border(1.5.dp, colors.accent, CircleShape)
                                .padding(1.5.dp)
                        } else {
                            Modifier
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                MaxAvatar(
                    title = displayName,
                    avatarUrl = avatarUrl,
                    id = userId,
                    size = if (selected) 21.dp else 23.dp,
                )
            }
            Spacer(Modifier.height(1.dp))
            Text(
                text = label,
                color = contentColor,
                fontSize = MaxTypographyTokens.navLabel,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
