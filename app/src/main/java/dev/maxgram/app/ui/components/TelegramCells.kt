package dev.maxgram.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens

/**
 * Exact 1 physical pixel horizontal divider matching Telegram `Theme.dividerPaint.setStrokeWidth(1)`.
 */
@Composable
fun TelegramHairlineDivider(
    modifier: Modifier = Modifier,
    startPadding: Dp = 0.dp,
    color: Color = LocalMaxColors.current.divider,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .drawBehind {
                drawLine(
                    color = color,
                    start = Offset(startPadding.toPx(), size.height - 0.5f),
                    end = Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1f,
                )
            },
    )
}

/**
 * Telegram `ShadowSectionCell` spacer between grouped settings/list blocks.
 */
@Composable
fun TelegramSectionGap(
    modifier: Modifier = Modifier,
    height: Dp = MaxDimens.sectionGapHeight,
) {
    val colors = LocalMaxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(colors.sectionBackground)
            .drawBehind {
                drawLine(colors.divider, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1f)
                drawLine(
                    colors.divider,
                    Offset(0f, size.height - 0.5f),
                    Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1f
                )
            },
    )
}

/**
 * Telegram `HeaderCell` (`40 dp`, `14 sp` SemiBold accent text).
 */
@Composable
fun TelegramSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colors = LocalMaxColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.listBackground)
            .defaultMinSize(minHeight = MaxDimens.settingsHeaderHeight)
            .padding(start = MaxDimens.settingsTextStartNoIcon, end = 21.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            color = colors.sectionHeaderText,
            fontSize = MaxTypographyTokens.sectionHeader,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = colors.secondaryText,
                fontSize = MaxTypographyTokens.settingsSubtitle,
                maxLines = 1,
            )
        }
    }
}

/**
 * Telegram-styled compact switch without thick Material 3 outline.
 */
@Composable
fun TelegramSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            colors.accent
        } else {
            colors.secondaryText.copy(
                alpha = if (colors.isDark) 0.42f else 0.35f
            )
        },
        animationSpec = tween(160, easing = MaxMotion.DefaultEasing),
        label = "tg_switch_track",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 18.dp else 2.dp,
        animationSpec = tween(160, easing = MaxMotion.DefaultEasing),
        label = "tg_switch_thumb",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) colors.accent else colors.secondaryText.copy(alpha = 0.55f),
        animationSpec = tween(160, easing = MaxMotion.DefaultEasing),
        label = "tg_switch_border",
    )
    val thumbColor = Color.White

    Box(
        modifier = modifier
            .size(width = 40.dp, height = 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(trackColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(20.dp)
                .clip(CircleShape)
                .background(thumbColor),
        )
    }
}

/**
 * Telegram `TextSettingsCell` (`50 dp + 1 px`, optional `28×28 dp` rounded `8 dp` icon badge).
 */
@Composable
fun TelegramSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTintBg: Color? = null,
    isDestructive: Boolean = false,
    showDivider: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalMaxColors.current
    val dividerStart = if (icon != null) MaxDimens.settingsTextStartWithIcon else MaxDimens.settingsTextStartNoIcon

    val rowMod = modifier
        .fillMaxWidth()
        .background(colors.listBackground)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .drawBehind {
            if (showDivider) {
                drawLine(
                    color = colors.divider,
                    start = Offset(dividerStart.toPx(), size.height - 0.5f),
                    end = Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1f,
                )
            }
        }
        .defaultMinSize(minHeight = MaxDimens.settingsRowHeight)
        .padding(
            start = if (icon != null) 16.dp else MaxDimens.settingsTextStartNoIcon,
            end = 18.dp,
            top = if (subtitle != null) 9.dp else 0.dp,
            bottom = if (subtitle != null) 9.dp else 0.dp,
        )

    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(MaxDimens.settingsIconBoxSize)
                    .clip(RoundedCornerShape(MaxDimens.settingsIconBoxRadius))
                    .background(iconTintBg ?: if (isDestructive) colors.destructiveText else colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (isDestructive) colors.destructiveText else colors.primaryText,
                fontSize = MaxTypographyTokens.settingsTitle,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.secondaryText,
                    fontSize = MaxTypographyTokens.settingsSubtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = colors.accent,
                fontSize = MaxTypographyTokens.settingsValue,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Telegram `TextCheckCell` with compact TelegramSwitch and full-row touch target.
 */
@Composable
fun TelegramSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTintBg: Color? = null,
    showDivider: Boolean = true,
) {
    val colors = LocalMaxColors.current
    val dividerStart = if (icon != null) MaxDimens.settingsTextStartWithIcon else MaxDimens.settingsTextStartNoIcon

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.listBackground)
            .clickable { onCheckedChange(!checked) }
            .drawBehind {
                if (showDivider) {
                    drawLine(
                        color = colors.divider,
                        start = Offset(dividerStart.toPx(), size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                }
            }
            .defaultMinSize(minHeight = MaxDimens.settingsRowHeight)
            .padding(
                start = if (icon != null) 16.dp else MaxDimens.settingsTextStartNoIcon,
                end = 18.dp,
                top = if (subtitle != null) 9.dp else 0.dp,
                bottom = if (subtitle != null) 9.dp else 0.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(MaxDimens.settingsIconBoxSize)
                    .clip(RoundedCornerShape(MaxDimens.settingsIconBoxRadius))
                    .background(iconTintBg ?: colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.primaryText,
                fontSize = MaxTypographyTokens.settingsTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.secondaryText,
                    fontSize = MaxTypographyTokens.settingsSubtitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(Modifier.width(12.dp))
        TelegramSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Compact radio/theme row with optional color swatch preview matching Telegram theme pickers.
 */
@Composable
fun TelegramThemeRow(
    title: String,
    selected: Boolean,
    swatchBg: Color,
    swatchAccent: Color,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.listBackground)
            .clickable(onClick = onClick)
            .drawBehind {
                if (showDivider) {
                    drawLine(
                        color = colors.divider,
                        start = Offset(MaxDimens.settingsTextStartWithIcon.toPx(), size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                }
            }
            .height(MaxDimens.settingsRowHeight)
            .padding(start = 16.dp, end = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(swatchBg)
                .border(1.5.dp, if (selected) colors.accent else colors.divider, CircleShape),
            contentAlignment = Alignment.BottomEnd,
        ) {
            Box(
                modifier = Modifier
                    .padding(3.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(swatchAccent),
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            color = colors.primaryText,
            fontSize = MaxTypographyTokens.settingsTitle,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
