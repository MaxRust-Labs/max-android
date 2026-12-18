package dev.maxgram.app.feature.chatlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

enum class DialogDeliveryStatus {
    NONE,
    PENDING,
    SENT,
    READ,
    FAILED,
}

/**
 * Telegram Android `DialogCell` faithful row layout:
 * - 2-line height `70 dp + 1 px` (`avatar 52 dp` at `11, 9 dp`), 3-line height `76 dp + 1 px` (`avatar 56 dp` at `11, 11 dp`).
 * - `messagePaddingStart = 72 dp`, fixed right margin (`15 dp` for time, `15.67 dp` for unread badge).
 * - Pinned overlay / pill, optional 1 physical px hairline divider, stable `MaxAvatar`.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramDialogRow(
    chat: ChatDto,
    modifier: Modifier = Modifier,
    threeLines: Boolean = false,
    isPinned: Boolean = false,
    draftText: String? = null,
    deliveryStatus: DialogDeliveryStatus = when {
        !chat.lastMessageOutgoing -> DialogDeliveryStatus.NONE
        chat.lastMessageRead -> DialogDeliveryStatus.READ
        else -> DialogDeliveryStatus.SENT
    },
    showDivider: Boolean = true,
    onClick: () -> Unit,
    onAvatarLongClick: () -> Unit = {},
) {
    val colors = LocalMaxColors.current
    val zoneId = remember { ZoneId.systemDefault() }
    val timeLabel = remember(chat.lastMessageTimeMs, zoneId) {
        formatDialogTime(chat.lastMessageTimeMs, zoneId)
    }

    val rowBackground = if (isPinned) colors.pinnedOverlay else Color.Transparent
    val avatarSize = if (threeLines) MaxDimens.dialogAvatarSizeThreeLine else MaxDimens.dialogAvatarSizeTwoLine

    val previewAnnotated = remember(
        draftText,
        chat.typingLabel,
        chat.lastMessageSender,
        chat.lastMessagePreview,
        chat.subtitle,
        colors.antiDeleteBorder,
        colors.accent,
        colors.primaryText,
        colors.secondaryText,
    ) {
        buildAnnotatedString {
            when {
                !draftText.isNullOrBlank() -> {
                    withStyle(SpanStyle(color = colors.antiDeleteBorder, fontWeight = FontWeight.Normal)) {
                        append("Черновик: ")
                    }
                    withStyle(SpanStyle(color = colors.secondaryText)) {
                        append(draftText.replace('\n', ' '))
                    }
                }
                !chat.typingLabel.isNullOrBlank() -> {
                    withStyle(SpanStyle(color = colors.accent)) {
                        append(chat.typingLabel)
                    }
                }
                !chat.lastMessageSender.isNullOrBlank() -> {
                    withStyle(SpanStyle(color = colors.primaryText)) {
                        append(chat.lastMessageSender)
                        append(": ")
                    }
                    withStyle(SpanStyle(color = colors.secondaryText)) {
                        append(chat.lastMessagePreview.replace('\n', ' '))
                    }
                }
                else -> {
                    withStyle(SpanStyle(color = colors.secondaryText)) {
                        append(chat.lastMessagePreview.ifBlank { chat.subtitle }.replace('\n', ' '))
                    }
                }
            }
        }
    }

    val badgeText = remember(chat.unreadCount) { formatBadgeCount(chat.unreadCount) }
    val a11yDescription = remember(chat.title, chat.unreadCount, timeLabel) {
        buildString {
            append(chat.title)
            if (chat.unreadCount > 0) append(", непрочитанных: ${chat.unreadCount}")
            if (timeLabel.isNotEmpty()) append(", $timeLabel")
        }
    }

    Layout(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBackground)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onAvatarLongClick,
            )
            .semantics { contentDescription = a11yDescription }
            .drawBehind {
                if (showDivider) {
                    val startX = MaxDimens.dialogMessagePaddingStart.toPx()
                    val y = size.height - 0.5f
                    drawLine(
                        color = colors.divider,
                        start = Offset(startX, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f, // Exact 1 physical pixel (Theme.dividerPaint.setStrokeWidth(1))
                    )
                }
            },
        content = {
            Box(
                modifier = Modifier
                    .layoutId("avatar")
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onAvatarLongClick,
                    ),
            ) {
                MaxAvatar(
                    title = chat.title,
                    avatarUrl = chat.avatarUrl,
                    id = chat.id,
                    size = avatarSize,
                    isOnline = chat.isOnline,
                    isSavedMessages = chat.isSavedMessages,
                )
            }

            Row(
                modifier = Modifier.layoutId("title"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = chat.title,
                    color = colors.primaryText,
                    fontSize = if (threeLines) {
                        MaxTypographyTokens.dialogTitleThreeLine
                    } else {
                        MaxTypographyTokens.dialogTitleTwoLine
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (chat.isMuted) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Без звука",
                        tint = colors.secondaryText,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(15.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.layoutId("meta"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                when (deliveryStatus) {
                    DialogDeliveryStatus.NONE -> Unit
                    DialogDeliveryStatus.PENDING -> Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = colors.secondaryText,
                        modifier = Modifier.size(14.dp),
                    )
                    DialogDeliveryStatus.SENT -> Icon(
                        imageVector = Icons.Rounded.Done,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    DialogDeliveryStatus.READ -> Icon(
                        imageVector = Icons.Rounded.DoneAll,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp),
                    )
                    DialogDeliveryStatus.FAILED -> Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.antiDeleteBorder,
                        modifier = Modifier.size(15.dp),
                    )
                }

                if (timeLabel.isNotEmpty()) {
                    val timeColor = if (chat.unreadCount > 0 && !chat.isMuted) {
                        colors.accent
                    } else {
                        colors.secondaryText
                    }
                    val timeWeight = if (chat.unreadCount > 0 && !chat.isMuted) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Normal
                    }
                    if (isPinned) {
                        Box(
                            modifier = Modifier
                                .height(MaxDimens.dialogPinnedTimeHeight)
                                .clip(RoundedCornerShape(MaxDimens.dialogPinnedTimeRadius))
                                .background(colors.pinnedOverlay)
                                .padding(horizontal = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = timeLabel,
                                color = timeColor,
                                fontSize = MaxTypographyTokens.dialogTime,
                                fontWeight = timeWeight,
                                maxLines = 1,
                            )
                        }
                    } else {
                        Text(
                            text = timeLabel,
                            color = timeColor,
                            fontSize = MaxTypographyTokens.dialogTime,
                            fontWeight = timeWeight,
                            maxLines = 1,
                        )
                    }
                }
            }

            Text(
                text = previewAnnotated,
                fontSize = if (threeLines) {
                    MaxTypographyTokens.dialogPreviewThreeLine
                } else {
                    MaxTypographyTokens.dialogPreviewTwoLine
                },
                maxLines = if (threeLines) 2 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.layoutId("preview"),
            )

            if (chat.unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .layoutId("badge")
                        .defaultMinSize(minWidth = MaxDimens.dialogBadgeHeight)
                        .height(MaxDimens.dialogBadgeHeight)
                        .clip(RoundedCornerShape(MaxDimens.dialogBadgeCornerRadius))
                        .background(if (chat.isMuted) colors.mutedBadge else colors.unreadBadge)
                        .padding(horizontal = MaxDimens.dialogBadgeHorizontalPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = MaxTypographyTokens.dialogBadge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else if (isPinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Закреплено",
                    tint = colors.secondaryText,
                    modifier = Modifier
                        .layoutId("pinIcon")
                        .size(16.dp),
                )
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val dividerPx = if (showDivider) 1 else 0
        val baseHeightDp = if (threeLines) MaxDimens.dialogThreeLineHeight else MaxDimens.dialogTwoLineHeight
        val height = baseHeightDp.roundToPx() + dividerPx

        val avatarX = MaxDimens.dialogAvatarStart.roundToPx()
        val avatarY = if (threeLines) {
            MaxDimens.dialogAvatarTopThreeLine.roundToPx()
        } else {
            MaxDimens.dialogAvatarTopTwoLine.roundToPx()
        }
        val avatarPx = avatarSize.roundToPx()
        val msgPadStartPx = MaxDimens.dialogMessagePaddingStart.roundToPx()
        val contentLeftPx = msgPadStartPx + (if (threeLines) 6.dp else 4.dp).roundToPx()

        val avatarPlaceable = measurables.first { it.layoutId == "avatar" }
            .measure(Constraints.fixed(avatarPx, avatarPx))

        val metaPlaceable = measurables.first { it.layoutId == "meta" }
            .measure(Constraints(maxWidth = (width / 2).coerceAtLeast(0)))

        val timeEndMarginPx = MaxDimens.dialogTimeEndMargin.roundToPx()
        val metaX = (width - timeEndMarginPx - metaPlaceable.width).coerceAtLeast(contentLeftPx)
        val titleMaxWidth = (metaX - contentLeftPx - 8.dp.roundToPx()).coerceAtLeast(0)
        val titlePlaceable = measurables.first { it.layoutId == "title" }
            .measure(Constraints(maxWidth = titleMaxWidth))

        val badgeMeasurable = measurables.firstOrNull { it.layoutId == "badge" }
        val pinMeasurable = measurables.firstOrNull { it.layoutId == "pinIcon" }
        val badgePlaceable = badgeMeasurable?.measure(Constraints(maxWidth = width / 2))
        val pinPlaceable = pinMeasurable?.measure(Constraints(maxWidth = 24.dp.roundToPx()))

        val badgeEndMarginPx = MaxDimens.dialogBadgeEndMargin.roundToPx()
        val rightAccessoryWidth = when {
            badgePlaceable != null -> badgePlaceable.width + badgeEndMarginPx + 8.dp.roundToPx()
            pinPlaceable != null -> pinPlaceable.width + 14.dp.roundToPx() + 8.dp.roundToPx()
            else -> 16.dp.roundToPx()
        }
        val previewMaxWidth = (width - contentLeftPx - rightAccessoryWidth).coerceAtLeast(0)
        val previewPlaceable = measurables.first { it.layoutId == "preview" }
            .measure(Constraints(maxWidth = previewMaxWidth))

        val titleY = if (threeLines) 10.dp.roundToPx() else 14.dp.roundToPx()
        val metaCenterY = if (threeLines) 13.dp.roundToPx() else 16.dp.roundToPx()
        val previewY = if (threeLines) 32.dp.roundToPx() else 39.dp.roundToPx()
        val badgeY = if (threeLines) 42.33f.dp.roundToPx() else 38.dp.roundToPx()
        val pinY = if (threeLines) 43.dp.roundToPx() else 39.dp.roundToPx()

        layout(width, height) {
            avatarPlaceable.placeRelative(avatarX, avatarY)
            titlePlaceable.placeRelative(contentLeftPx, titleY)
            val metaY = max(0, metaCenterY + (titlePlaceable.height - metaPlaceable.height) / 2 - 2.dp.roundToPx())
            metaPlaceable.placeRelative(metaX, metaY)
            previewPlaceable.placeRelative(contentLeftPx, previewY)

            if (badgePlaceable != null) {
                badgePlaceable.placeRelative(
                    x = (width - badgeEndMarginPx - badgePlaceable.width).coerceAtLeast(0),
                    y = badgeY,
                )
            } else if (pinPlaceable != null) {
                pinPlaceable.placeRelative(
                    x = (width - 14.dp.roundToPx() - pinPlaceable.width).coerceAtLeast(0),
                    y = pinY,
                )
            }
        }
    }
}

private fun formatBadgeCount(count: Int): String = if (count <= 0) "" else count.toString()

private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FMT = DateTimeFormatter.ofPattern("dd.MM")

private fun formatDialogTime(timeMs: Long, zoneId: ZoneId): String {
    if (timeMs <= 0L) return ""
    val dt = Instant.ofEpochMilli(timeMs).atZone(zoneId)
    val today = LocalDate.now(zoneId)
    return if (dt.toLocalDate() == today) dt.format(TIME_FMT) else dt.format(DATE_FMT)
}
