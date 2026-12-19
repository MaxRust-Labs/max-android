package dev.maxgram.app.feature.chatlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.maxgram.app.core.rust.stableMessageKey
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.feature.chat.GroupingInput
import dev.maxgram.app.feature.chat.MessageGroupMeta
import dev.maxgram.app.feature.chat.MessageGrouping
import dev.maxgram.app.feature.chat.ui.TelegramDatePill
import dev.maxgram.app.feature.chat.ui.TelegramServicePill
import dev.maxgram.app.feature.chat.ui.telegramBubbleShape
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.components.TelegramHairlineDivider
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxMotion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Immutable
private data class PreviewBubbleItem(
    val key: String,
    val message: MessageDto,
    val meta: MessageGroupMeta,
)

private val PREVIEW_AUTHOR_COLORS_DARK = arrayOf(
    Color(0xFF70B5F9),
    Color(0xFFAB87F5),
    Color(0xFF7ED97B),
    Color(0xFFF6B26B),
    Color(0xFFF08CAE),
    Color(0xFF67D4CB),
    Color(0xFFFFD166),
)

private val PREVIEW_AUTHOR_COLORS_LIGHT = arrayOf(
    Color(0xFF2077C9),
    Color(0xFF6D4CC4),
    Color(0xFF2F8A41),
    Color(0xFFC26A1A),
    Color(0xFFC23C66),
    Color(0xFF1F8780),
    Color(0xFF9C7212),
)

/**
 * Telegram-style strict read-only hold preview popup triggered by long-pressing a chat avatar.
 * - Never opens a composer, never sends typing, and never calls markRead automatically.
 * - Scrolling and tapping inside the message card stay strictly read-only.
 * - Explicit context menu below provides Open, Archive, Mark Read (if unread), Pin, Mute, Select, Delete.
 */
@Composable
fun ChatHoldPreviewOverlay(
    chat: ChatDto,
    messages: List<MessageDto>,
    isLoading: Boolean,
    isRefreshing: Boolean,
    errorMessage: String?,
    isPinned: Boolean,
    isMuted: Boolean,
    isArchived: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onMarkRead: () -> Unit,
    onToggleArchive: () -> Unit,
    onSelect: () -> Unit,
    onDelete: (forAll: Boolean) -> Unit,
) {
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val zoneId = remember { ZoneId.systemDefault() }
    val anim = remember(chat.id) { Animatable(0f) }
    var showDeleteConfirm by remember(chat.id) { mutableStateOf(false) }

    BackHandler(onBack = onDismiss)

    LaunchedEffect(chat.id) {
        anim.animateTo(1f, tween(220, easing = MaxMotion.EaseOutQuintEasing))
    }

    val previewItems = remember(messages, zoneId) {
        if (messages.isEmpty()) {
            emptyList()
        } else {
            val sorted = messages.sortedWith(compareBy<MessageDto> { it.timeMs }.thenBy { it.seq }.thenBy { it.id })
            val metas = MessageGrouping.compute(
                chronological = sorted.map { GroupingInput(it.id, it.senderId, it.timeMs) },
                zoneId = zoneId,
            )
            sorted.zip(metas) { msg, meta ->
                PreviewBubbleItem(key = stableMessageKey(msg), message = msg, meta = meta)
            }.asReversed()
        }
    }

    val showAuthor = chat.chatType == "CHAT"
    val previewListState = rememberLazyListState()
    val newestKey = previewItems.firstOrNull()?.key
    LaunchedEffect(newestKey) {
        if (newestKey != null && !previewListState.isScrollInProgress && previewListState.firstVisibleItemIndex <= 1) {
            previewListState.scrollToItem(0)
        }
    }
    val headerSubtitle = remember(chat.subtitle, chat.isOnline, chat.lastMessageTimeMs, zoneId) {
        buildPreviewSubtitle(chat, zoneId)
    }
    val menuSurfaceColor = remember(colors.surfaceBar, colors.isDark) {
        colors.surfaceBar.copy(alpha = if (colors.isDark) 0.94f else 0.97f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.60f * anim.value))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .graphicsLayer {
                    val p = anim.value
                    val s = 0.92f + 0.08f * p
                    scaleX = s
                    scaleY = s
                    alpha = p
                },
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Read-only preview chat card (NO implicit click-to-open so user cannot accidentally mark read!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 240.dp, max = 460.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(22.dp),
                        ambientColor = Color.Black.copy(alpha = 0.35f),
                        spotColor = Color.Black.copy(alpha = 0.35f),
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(colors.chatBackground)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
            ) {
                // Header pill bar matching Telegram screenshot
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.surfaceBar)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MaxAvatar(
                        title = chat.title,
                        avatarUrl = chat.avatarUrl,
                        id = chat.id,
                        size = 40.dp,
                        isOnline = chat.isOnline,
                        isSavedMessages = chat.isSavedMessages,
                        borderColor = colors.surfaceBar,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = chat.title,
                            color = colors.primaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = headerSubtitle,
                            color = if (chat.isOnline) colors.accent else colors.secondaryText,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = "Только просмотр, не отмечается прочитанным",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "Превью",
                            color = colors.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                if (isRefreshing && previewItems.isNotEmpty()) {
                    LinearProgressIndicator(
                        color = colors.accent,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }

                // Read-only scrollable messages area (no composer!)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(colors.chatBackground),
                ) {
                    when {
                        isLoading && previewItems.isEmpty() -> {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(28.dp),
                            )
                        }
                        errorMessage != null && previewItems.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = colors.secondaryText,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = onRetry) {
                                    Text(
                                        text = "Повторить",
                                        color = colors.accent,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                        previewItems.isEmpty() -> {
                            Text(
                                text = "Нет сообщений",
                                color = colors.secondaryText,
                                fontSize = 14.sp,
                                modifier = Modifier.align(Alignment.Center),
                            )
                        }
                        else -> {
                            LazyColumn(
                                state = previewListState,
                                modifier = Modifier.fillMaxSize(),
                                reverseLayout = true,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            ) {
                                items(
                                    items = previewItems,
                                    key = { it.key },
                                    contentType = { if (it.message.isOutgoing) "preview_out" else "preview_in" },
                                ) { item ->
                                    PreviewMessageRow(
                                        item = item,
                                        showAuthor = showAuthor,
                                        zoneId = zoneId,
                                        density = density,
                                    )
                                    if (item.meta.showDateHeader) {
                                        TelegramDatePill(timeMs = item.message.timeMs)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Context menu aligned bottom-left like Telegram screenshot (no live blur cost)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.CenterStart,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .widthIn(min = 210.dp, max = 280.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(18.dp),
                            ambientColor = Color.Black.copy(alpha = 0.28f),
                            spotColor = Color.Black.copy(alpha = 0.28f),
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(menuSurfaceColor)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    PreviewActionRow(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        label = "Открыть чат",
                        tint = colors.primaryText,
                        onClick = onOpen,
                    )
                    TelegramHairlineDivider(color = colors.divider)
                    if (chat.unreadCount > 0) {
                        PreviewActionRow(
                            icon = Icons.Rounded.DoneAll,
                            label = "Пометить прочитанным",
                            tint = colors.accent,
                            onClick = onMarkRead,
                        )
                        TelegramHairlineDivider(color = colors.divider)
                    }
                    PreviewActionRow(
                        icon = Icons.Rounded.PushPin,
                        label = if (isPinned) "Открепить" else "Закрепить",
                        tint = colors.primaryText,
                        onClick = onTogglePin,
                    )
                    TelegramHairlineDivider(color = colors.divider)
                    PreviewActionRow(
                        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                        label = if (isMuted) "Включить звук" else "Уведомления",
                        tint = colors.primaryText,
                        onClick = onToggleMute,
                    )
                    TelegramHairlineDivider(color = colors.divider)
                    PreviewActionRow(
                        icon = if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                        label = if (isArchived) "Вернуть из архива" else "В архив",
                        tint = colors.primaryText,
                        onClick = onToggleArchive,
                    )
                    TelegramHairlineDivider(color = colors.divider)
                    PreviewActionRow(
                        icon = Icons.Rounded.CheckCircleOutline,
                        label = "Выбрать",
                        tint = colors.primaryText,
                        onClick = onSelect,
                    )
                    if (!chat.isSavedMessages) {
                        TelegramHairlineDivider(color = colors.divider)
                        PreviewActionRow(
                            icon = Icons.Rounded.DeleteOutline,
                            label = "Удалить",
                            tint = colors.destructiveText,
                            onClick = { showDeleteConfirm = true },
                        )
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        val canDeleteForAll = chat.chatType == "DIALOG"
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.secondaryText,
            title = { Text("Удалить чат?") },
            text = { Text("«${chat.title}» будет удалён из списка чатов.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(false)
                    },
                ) {
                    Text("Удалить", color = colors.destructiveText, fontWeight = FontWeight.Medium)
                }
            },
            dismissButton = {
                Row {
                    if (canDeleteForAll) {
                        TextButton(
                            onClick = {
                                showDeleteConfirm = false
                                onDelete(true)
                            },
                        ) {
                            Text("У всех", color = colors.destructiveText)
                        }
                    }
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Отмена", color = colors.accent)
                    }
                }
            },
        )
    }
}

@Composable
private fun PreviewMessageRow(
    item: PreviewBubbleItem,
    showAuthor: Boolean,
    zoneId: ZoneId,
    density: androidx.compose.ui.unit.Density,
) {
    val msg = item.message
    val meta = item.meta
    val colors = LocalMaxColors.current
    val context = LocalContext.current

    val controlOnlyText = remember(msg.text, msg.decryptedText, msg.attaches) {
        val hasBody = !(msg.decryptedText ?: msg.text).isNullOrBlank()
        if (!hasBody && msg.attaches.isNotEmpty() && msg.attaches.all { it.attachType == "CONTROL" }) {
            val raw = msg.attaches.joinToString(" · ") { it.badge.trim() }
                .removePrefix("[").removeSuffix("]").trim()
            if (raw.isNotEmpty()) raw else null
        } else {
            null
        }
    }
    if (controlOnlyText != null) {
        TelegramServicePill(text = controlOnlyText)
        return
    }

    val bubbleShape = remember(msg.isOutgoing, meta.isFirstInGroup, meta.isLastInGroup, density) {
        telegramBubbleShape(
            isOutgoing = msg.isOutgoing,
            isFirstInGroup = meta.isFirstInGroup,
            isLastInGroup = meta.isLastInGroup,
            density = density,
        )
    }
    val timeLabel = remember(msg.timeMs, zoneId) {
        if (msg.timeMs > 0L) Instant.ofEpochMilli(msg.timeMs).atZone(zoneId).format(PREVIEW_TIME_FMT) else ""
    }
    val authorColor = remember(msg.senderId, colors.isDark) {
        val palette = if (colors.isDark) PREVIEW_AUTHOR_COLORS_DARK else PREVIEW_AUTHOR_COLORS_LIGHT
        val idx = (abs(msg.senderId.hashCode()) % palette.size)
        palette[idx]
    }
    val displayText = msg.decryptedText ?: msg.text
    val metaColor = if (msg.isOutgoing) colors.outgoingMetaText else colors.secondaryText

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (meta.isFirstInGroup) 5.dp else 1.5.dp,
                bottom = if (meta.isLastInGroup) 2.5.dp else 1.5.dp,
            ),
        contentAlignment = if (msg.isOutgoing) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 72.dp, max = 285.dp)
                .clip(bubbleShape)
                .background(if (msg.isOutgoing) colors.outgoingBubble else colors.incomingBubble)
                .padding(
                    start = if (!msg.isOutgoing) 14.dp else 10.dp,
                    end = if (msg.isOutgoing) 14.dp else 10.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
        ) {
            val showSender = !msg.isOutgoing && showAuthor && meta.isFirstInGroup &&
                msg.senderId != 0L && msg.senderName.isNotBlank() && msg.senderName != "User 0"
            if (showSender) {
                Text(
                    text = msg.senderName,
                    color = authorColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(1.5.dp))
            }

            if (!msg.forwardFromName.isNullOrBlank()) {
                Text(
                    text = "Переслано от ${msg.forwardFromName}",
                    color = if (msg.isOutgoing) colors.outgoingMetaText else colors.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
            }

            if (msg.replyToId != null && (!msg.replySenderName.isNullOrBlank() || !msg.replyPreview.isNullOrBlank())) {
                val quoteAccent = if (msg.isOutgoing) colors.onAccent.copy(alpha = 0.85f) else authorColor
                val quoteBg = if (msg.isOutgoing) Color.White.copy(alpha = 0.14f) else colors.accent.copy(alpha = 0.12f)
                Row(
                    modifier = Modifier
                        .height(IntrinsicSize.Min)
                        .clip(RoundedCornerShape(6.dp))
                        .background(quoteBg),
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .fillMaxHeight()
                            .background(quoteAccent),
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = msg.replySenderName?.takeIf { it.isNotBlank() } ?: "Ответ",
                            color = quoteAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!msg.replyPreview.isNullOrBlank()) {
                            Text(
                                text = msg.replyPreview.orEmpty(),
                                color = colors.primaryText.copy(alpha = 0.88f),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(3.dp))
            }

            for (att in msg.attaches) {
                when {
                    att.isMalformed -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(bottom = 2.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = metaColor,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                att.badge,
                                color = metaColor,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    att.attachType == "PHOTO" -> {
                        val url = att.previewUrl?.takeIf { it.isNotBlank() } ?: att.url?.takeIf { it.isNotBlank() }
                        if (url != null) {
                            val req = remember(url, context) {
                                ImageRequest.Builder(context)
                                    .data(url)
                                    .size(320, 240)
                                    .memoryCacheKey(url)
                                    .diskCacheKey(url)
                                    .build()
                            }
                            AsyncImage(
                                model = req,
                                contentDescription = "Фото",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .widthIn(min = 120.dp, max = 230.dp)
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.chatBackground.copy(alpha = 0.3f)),
                            )
                            Spacer(Modifier.height(3.dp))
                        } else {
                            Text(
                                "Фото",
                                color = metaColor,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                        }
                    }
                    att.attachType == "FILE" -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.12f))
                                .padding(horizontal = 7.dp, vertical = 4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Description,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = att.name ?: att.badge,
                                color = colors.primaryText,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                    }
                    att.attachType == "CONTROL" -> {
                        Text(att.badge, color = metaColor, fontSize = 12.sp)
                    }
                    att.previewLabel.isNotBlank() -> {
                        Text(
                            text = att.previewLabel,
                            color = if (msg.isOutgoing) colors.outgoingMetaText else colors.accent,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }

            if (displayText.isNotBlank()) {
                Text(
                    text = displayText,
                    color = colors.primaryText,
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis,
                )
            } else if (msg.attaches.isEmpty()) {
                Text(
                    text = "…",
                    color = colors.secondaryText,
                    fontSize = 14.sp,
                )
            }

            // Compact meta row: e2ee / deleted / edited / time / read ticks
            Row(
                modifier = Modifier
                    .align(Alignment.End)
                    .padding(top = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (msg.isE2ee) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "E2EE",
                        tint = colors.e2eeAccent,
                        modifier = Modifier.size(11.dp),
                    )
                }
                if (msg.deletedRemotelyAt != null) {
                    Text(
                        text = "удалено",
                        color = colors.antiDeleteBorder,
                        fontSize = 10.sp,
                    )
                }
                if (msg.isEdited || msg.editCount > 0) {
                    Text(
                        text = "изм.",
                        color = metaColor,
                        fontSize = 10.sp,
                    )
                }
                if (timeLabel.isNotEmpty()) {
                    Text(
                        text = timeLabel,
                        color = metaColor,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                    )
                }
                if (msg.isOutgoing) {
                    val isFailed = msg.sendStatus == "failed" || msg.sendStatus == "error"
                    val isPending = msg.sendStatus == "pending" || msg.sendStatus == "sending" || msg.sendStatus == "uncertain"
                    Icon(
                        imageVector = when {
                            isFailed -> Icons.Rounded.ErrorOutline
                            isPending -> Icons.Rounded.Schedule
                            msg.isRead -> Icons.Rounded.DoneAll
                            else -> Icons.Rounded.Done
                        },
                        contentDescription = null,
                        tint = when {
                            isFailed -> colors.antiDeleteBorder
                            msg.isRead -> colors.accent
                            else -> metaColor
                        },
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            color = tint,
            fontSize = 15.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun buildPreviewSubtitle(chat: ChatDto, zoneId: ZoneId): String {
    if (chat.isOnline) return "в сети"
    if (chat.subtitle.isNotBlank()) return chat.subtitle
    if (chat.lastMessageTimeMs > 0L) {
        val dt = Instant.ofEpochMilli(chat.lastMessageTimeMs).atZone(zoneId)
        val today = LocalDate.now(zoneId)
        return when (dt.toLocalDate()) {
            today -> "сегодня в ${dt.format(PREVIEW_TIME_FMT)}"
            today.minusDays(1) -> "вчера в ${dt.format(PREVIEW_TIME_FMT)}"
            else -> dt.format(PREVIEW_DATE_TIME_FMT)
        }
    }
    return when (chat.chatType) {
        "CHAT" -> "Группа"
        "CHANNEL" -> "Канал"
        else -> "Чат"
    }
}

private val PREVIEW_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val PREVIEW_DATE_TIME_FMT = DateTimeFormatter.ofPattern("dd.MM в HH:mm")
