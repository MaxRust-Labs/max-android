package dev.maxgram.app.feature.chatlist

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.components.RollingCounterBadge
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
 * Telegram Android 13.4.6 `DialogCell` faithful row layout:
 * - 2-line height `70 dp`, 3-line height `76 dp` (`avatar 52/56 dp`).
 * - Supports verified/official badge, chat-type micro-icon (group/channel/bot),
 *   compact `18 dp` media thumbnail preview, draft prefix, rolling counter badge,
 *   pinned time pill with read ticks positioned cleanly to its left.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramDialogRow(
    chat: ChatDto,
    modifier: Modifier = Modifier,
    threeLines: Boolean = false,
    isPinned: Boolean = false,
    isSelected: Boolean = false,
    isMuted: Boolean = chat.isMuted,
    draftText: String? = null,
    deliveryStatus: DialogDeliveryStatus = when {
        !chat.lastMessageOutgoing -> DialogDeliveryStatus.NONE
        chat.lastMessageRead -> DialogDeliveryStatus.READ
        else -> DialogDeliveryStatus.SENT
    },
    showDivider: Boolean = false,
    onClick: () -> Unit,
    onRowLongClick: () -> Unit = {},
    onAvatarLongClick: () -> Unit = {},
) {
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val zoneId = remember { ZoneId.systemDefault() }
    val timeLabel = remember(chat.lastMessageTimeMs, zoneId) {
        formatDialogTime(chat.lastMessageTimeMs, zoneId)
    }

    val rowBackground = when {
        isSelected -> colors.selectionOverlay
        isPinned -> colors.pinnedOverlay
        else -> Color.Transparent
    }
    val avatarSize = if (threeLines) MaxDimens.dialogAvatarSizeThreeLine else MaxDimens.dialogAvatarSizeTwoLine
    val showMediaThumb = draftText.isNullOrBlank() &&
        chat.typingLabel.isNullOrBlank() &&
        !chat.lastMessageMediaThumbUrl.isNullOrBlank()
    val thumbSizePx = remember(density) { with(density) { 18.dp.roundToPx() } }
    val thumbRequest = remember(chat.lastMessageMediaThumbUrl, showMediaThumb, thumbSizePx, context) {
        if (!showMediaThumb) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(chat.lastMessageMediaThumbUrl)
                .size(thumbSizePx)
                .memoryCacheKey(chat.lastMessageMediaThumbUrl)
                .diskCacheKey(chat.lastMessageMediaThumbUrl)
                .build()
        }
    }

    val previewAnnotated = remember(
        draftText,
        chat.typingLabel,
        chat.lastMessageSender,
        chat.lastMessagePreview,
        chat.lastMessageAttachType,
        chat.subtitle,
        colors.antiDeleteBorder,
        colors.accent,
        colors.primaryText,
        colors.secondaryText,
        colors.senderPrefixText,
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
                    val previewText = chat.lastMessagePreview.replace('\n', ' ')
                    val (mediaPrefix, restText) = splitMediaPrefix(chat.lastMessageAttachType, previewText)
                    withStyle(SpanStyle(color = colors.senderPrefixText, fontWeight = FontWeight.Medium)) {
                        append(chat.lastMessageSender)
                        append(": ")
                    }
                    if (mediaPrefix != null) {
                        withStyle(SpanStyle(color = colors.accent)) {
                            append(mediaPrefix)
                        }
                        if (restText.isNotEmpty()) {
                            withStyle(SpanStyle(color = colors.secondaryText)) {
                                append(restText)
                            }
                        }
                    } else {
                        withStyle(SpanStyle(color = colors.secondaryText)) {
                            append(previewText)
                        }
                    }
                }
                else -> {
                    val previewText = chat.lastMessagePreview.ifBlank { chat.subtitle }.replace('\n', ' ')
                    val (mediaPrefix, restText) = splitMediaPrefix(chat.lastMessageAttachType, previewText)
                    if (mediaPrefix != null) {
                        withStyle(SpanStyle(color = colors.accent)) {
                            append(mediaPrefix)
                        }
                        if (restText.isNotEmpty()) {
                            withStyle(SpanStyle(color = colors.secondaryText)) {
                                append(restText)
                            }
                        }
                    } else {
                        withStyle(SpanStyle(color = colors.secondaryText)) {
                            append(previewText)
                        }
                    }
                }
            }
        }
    }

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
                onLongClick = onRowLongClick,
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
                        strokeWidth = 1f,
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
                    borderColor = colors.listBackground,
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(colors.accent)
                            .padding(2.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Done,
                            contentDescription = "Выбрано",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.layoutId("title"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!chat.isSavedMessages) {
                    val kindIcon = when {
                        chat.isBot -> Icons.Rounded.SmartToy
                        chat.chatType == "CHANNEL" -> Icons.Rounded.Campaign
                        chat.chatType == "CHAT" -> Icons.Rounded.Group
                        else -> null
                    }
                    if (kindIcon != null) {
                        Icon(
                            imageVector = kindIcon,
                            contentDescription = null,
                            tint = colors.secondaryText.copy(alpha = 0.85f),
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .size(15.dp),
                        )
                    }
                }
                Text(
                    text = chat.title,
                    color = colors.primaryText,
                    fontSize = if (threeLines) {
                        MaxTypographyTokens.dialogTitleThreeLine
                    } else {
                        MaxTypographyTokens.dialogTitleTwoLine
                    },
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (chat.isOfficial && !chat.isSavedMessages) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = "Официальный",
                        tint = colors.accent,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(15.dp),
                    )
                }
                if (isMuted) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                        contentDescription = "Без звука",
                        tint = colors.secondaryText,
                        modifier = Modifier
                            .padding(start = 5.dp)
                            .size(14.dp),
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
                    val timeColor = if (chat.unreadCount > 0 && !isMuted) {
                        colors.accent
                    } else {
                        colors.secondaryText
                    }
                    val timeWeight = if (chat.unreadCount > 0 && !isMuted) {
                        FontWeight.Medium
                    } else {
                        FontWeight.Normal
                    }
                    if (isPinned) {
                        Row(
                            modifier = Modifier
                                .height(MaxDimens.dialogPinnedTimeHeight)
                                .clip(RoundedCornerShape(MaxDimens.dialogPinnedTimeRadius))
                                .background(colors.pinnedTimePill)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = "Закреплено",
                                tint = timeColor,
                                modifier = Modifier
                                    .size(10.dp)
                                    .rotate(45f),
                            )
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

            Row(
                modifier = Modifier.layoutId("preview"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (thumbRequest != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(colors.pinnedTimePill),
                    )
                    Spacer(Modifier.width(5.dp))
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
                    modifier = Modifier.weight(1f),
                )
            }

            if (chat.unreadCount > 0) {
                RollingCounterBadge(
                    count = chat.unreadCount,
                    backgroundColor = if (isMuted) colors.mutedBadge else colors.unreadBadge,
                    textColor = Color.White,
                    modifier = Modifier.layoutId("badge"),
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
        val badgePlaceable = badgeMeasurable?.measure(Constraints(maxWidth = width / 2))

        val badgeEndMarginPx = MaxDimens.dialogBadgeEndMargin.roundToPx()
        val rightAccessoryWidth = if (badgePlaceable != null) {
            badgePlaceable.width + badgeEndMarginPx + 8.dp.roundToPx()
        } else {
            16.dp.roundToPx()
        }
        val previewMaxWidth = (width - contentLeftPx - rightAccessoryWidth).coerceAtLeast(0)
        val previewPlaceable = measurables.first { it.layoutId == "preview" }
            .measure(Constraints(maxWidth = previewMaxWidth))

        val titleY = if (threeLines) 10.dp.roundToPx() else 14.dp.roundToPx()
        val metaCenterY = if (threeLines) 13.dp.roundToPx() else 16.dp.roundToPx()
        val previewY = if (threeLines) 32.dp.roundToPx() else 39.dp.roundToPx()
        val badgeY = if (threeLines) 42.33f.dp.roundToPx() else 38.dp.roundToPx()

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
            }
        }
    }
}

private val TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FMT = DateTimeFormatter.ofPattern("dd.MM")
private val SHORT_WEEKDAYS_RU = arrayOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private fun formatDialogTime(timeMs: Long, zoneId: ZoneId): String {
    if (timeMs <= 0L) return ""
    val dt = Instant.ofEpochMilli(timeMs).atZone(zoneId)
    val date = dt.toLocalDate()
    val today = LocalDate.now(zoneId)
    return when {
        date == today -> dt.format(TIME_FMT)
        !date.isBefore(today.minusDays(6)) && !date.isAfter(today) ->
            SHORT_WEEKDAYS_RU[(date.dayOfWeek.value - 1).coerceIn(0, 6)]
        else -> dt.format(DATE_FMT)
    }
}

private val VISUAL_MEDIA_TYPES = setOf("PHOTO", "VIDEO", "STICKER", "AUDIO", "VOICE", "FILE")
private val MEDIA_LABELS = setOf(
    "фото",
    "фотография",
    "видео",
    "стикер",
    "голосовое сообщение",
    "голосовое",
    "видеосообщение",
    "файл",
    "документ",
    "gif",
    "аудио",
    "контакт",
    "геолокация",
)

private fun splitMediaPrefix(attachType: String?, text: String): Pair<String?, String> {
    val sepIdx = text.indexOf(" · ")
    if (sepIdx > 0) {
        val head = text.substring(0, sepIdx)
        val tail = text.substring(sepIdx)
        if (!attachType.isNullOrBlank() && attachType in VISUAL_MEDIA_TYPES) {
            return head to tail
        }
        val normHead = head.trim().lowercase()
        if (normHead in MEDIA_LABELS || normHead.startsWith("фотографи") || normHead.startsWith("стикер") || normHead.startsWith("файл:")) {
            return head to tail
        }
        return null to text
    }
    if (!attachType.isNullOrBlank() && attachType in VISUAL_MEDIA_TYPES) {
        val norm = text.trim().lowercase()
        if (norm in MEDIA_LABELS || norm.startsWith("фотографи") || norm.startsWith("стикер") || norm.startsWith("файл")) {
            return text to ""
        }
    }
    val norm = text.trim().lowercase()
    return if (norm in MEDIA_LABELS || norm.startsWith("фотографи") || norm.startsWith("стикер")) {
        text to ""
    } else {
        null to text
    }
}
