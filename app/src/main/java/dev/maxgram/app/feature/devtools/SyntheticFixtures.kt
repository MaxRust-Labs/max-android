package dev.maxgram.app.feature.devtools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.core.rust.uniffi.ReactionCounterDto
import dev.maxgram.app.feature.chat.ChatMessageItem
import dev.maxgram.app.feature.chat.DateSeparatorChip
import dev.maxgram.app.feature.chat.GroupingInput
import dev.maxgram.app.feature.chat.MessageBubbleRow
import dev.maxgram.app.feature.chat.MessageGrouping
import dev.maxgram.app.feature.chat.ui.TelegramChatHeader
import dev.maxgram.app.feature.chat.ui.TelegramComposer
import dev.maxgram.app.feature.chatlist.TelegramDialogRow
import dev.maxgram.app.core.prefs.ThemePreset
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxGramTheme
import java.time.ZoneId
import java.time.ZonedDateTime

data class SyntheticChatListFixture(
    val chats: List<ChatDto>,
    val draftsByChatId: Map<Long, String>,
    val pinnedChatIds: Set<Long>,
    val isOffline: Boolean,
    val syncErrorBanner: String,
)

data class SyntheticChatFixture(
    val chat: ChatDto,
    val items: List<ChatMessageItem>,
    val composerDraft: String,
    val syncErrorBanner: String,
)

/**
 * Deterministic synthetic datasets without real chats, phone numbers, or session tokens.
 * Reference timestamp: 2026-12-18 14:30 local time.
 */
object SyntheticFixtures {
    fun referenceTimeMs(zoneId: ZoneId = ZoneId.systemDefault()): Long =
        ZonedDateTime.of(2026, 12, 18, 14, 30, 0, 0, zoneId).toInstant().toEpochMilli()

    fun buildChatListFixture(zoneId: ZoneId = ZoneId.systemDefault()): SyntheticChatListFixture {
        val now = referenceTimeMs(zoneId)
        val chats = listOf(
            ChatDto(
                id = 1001L,
                chatType = "DIALOG",
                title = "Аня",
                subtitle = "в сети",
                avatarUrl = null,
                lastMessagePreview = "Привет! Проверим список чатов на синтетических данных 👋",
                lastMessageSender = null,
                lastMessageTimeMs = now,
                lastMessageOutgoing = false,
                lastMessageRead = false,
                unreadCount = 1,
                isMuted = false,
                isOnline = true,
                isSavedMessages = false,
                isService = false,
                typingLabel = null,
                partnerId = 2001L,
                isBot = false,
                isOfficial = false,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
            ChatDto(
                id = 1002L,
                chatType = "CHAT",
                title = "Команда дизайна и архитектуры MaxGram Android 🚀",
                subtitle = "18 участников",
                avatarUrl = null,
                lastMessagePreview = "Сверили отступы 72 dp, кириллицу, emoji 🎯 и переход назад",
                lastMessageSender = "Мария",
                lastMessageTimeMs = now - 4 * 60_000L,
                lastMessageOutgoing = false,
                lastMessageRead = false,
                unreadCount = 99,
                isMuted = false,
                isOnline = false,
                isSavedMessages = false,
                isService = false,
                typingLabel = null,
                partnerId = null,
                isBot = false,
                isOfficial = true,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
            ChatDto(
                id = 1003L,
                chatType = "CHAT",
                title = "СверхдлинноеНеразрывноеСловоБезПробеловДляПроверкиОбрезкиЗаголовка1234567890",
                subtitle = "542 участника",
                avatarUrl = null,
                lastMessagePreview = "проверканеразрывногословабезединогопробелаипереносастроквпревьюдиалога0987654321",
                lastMessageSender = "Илья",
                lastMessageTimeMs = now - 25 * 60_000L,
                lastMessageOutgoing = false,
                lastMessageRead = false,
                unreadCount = 1000,
                isMuted = true,
                isOnline = false,
                isSavedMessages = false,
                isService = false,
                typingLabel = null,
                partnerId = null,
                isBot = false,
                isOfficial = false,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
            ChatDto(
                id = 1004L,
                chatType = "DIALOG",
                title = "Дмитрий (черновик)",
                subtitle = "был(а) недавно",
                avatarUrl = null,
                lastMessagePreview = "Жду подтверждение отправки после переподключения",
                lastMessageSender = null,
                lastMessageTimeMs = now - 2 * 3_600_000L,
                lastMessageOutgoing = true,
                lastMessageRead = true,
                unreadCount = 0,
                isMuted = false,
                isOnline = false,
                isSavedMessages = false,
                isService = false,
                typingLabel = null,
                partnerId = 2004L,
                isBot = false,
                isOfficial = false,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
            ChatDto(
                id = 1005L,
                chatType = "DIALOG",
                title = "Елена",
                subtitle = "печатает...",
                avatarUrl = null,
                lastMessagePreview = "Отправила вчерашний макет",
                lastMessageSender = null,
                lastMessageTimeMs = now - 26 * 3_600_000L,
                lastMessageOutgoing = true,
                lastMessageRead = false,
                unreadCount = 0,
                isMuted = false,
                isOnline = true,
                isSavedMessages = false,
                isService = false,
                typingLabel = "печатает...",
                partnerId = 2005L,
                isBot = false,
                isOfficial = false,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
            ChatDto(
                id = 0L,
                chatType = "DIALOG",
                title = "Избранное",
                subtitle = "Личные заметки",
                avatarUrl = null,
                lastMessagePreview = "Контрольный список 0.2.1: baseline и фикстуры",
                lastMessageSender = null,
                lastMessageTimeMs = now - 50 * 3_600_000L,
                lastMessageOutgoing = true,
                lastMessageRead = true,
                unreadCount = 0,
                isMuted = false,
                isOnline = false,
                isSavedMessages = true,
                isService = false,
                typingLabel = null,
                partnerId = null,
                isBot = false,
                isOfficial = false,
                lastMessageAttachType = null,
                lastMessageMediaThumbUrl = null,
            ),
        )
        return SyntheticChatListFixture(
            chats = chats,
            draftsByChatId = mapOf(1004L to "проверить 1 px разделитель"),
            pinnedChatIds = setOf(1001L, 0L),
            isOffline = true,
            syncErrorBanner = "Синхронизация: потеряно 3 события, ожидание сети",
        )
    }

    fun buildGroupChatFixture(zoneId: ZoneId = ZoneId.systemDefault()): SyntheticChatFixture {
        val now = referenceTimeMs(zoneId)
        val yesterday = now - 24 * 3_600_000L
        val chat = ChatDto(
            id = 1002L,
            chatType = "CHAT",
            title = "Команда MaxGram Android",
            subtitle = "18 участников · 4 в сети",
            avatarUrl = null,
            lastMessagePreview = "Проверяем статусы и переходы",
            lastMessageSender = "Вы",
            lastMessageTimeMs = now,
            lastMessageOutgoing = true,
            lastMessageRead = false,
            unreadCount = 2,
            isMuted = false,
            isOnline = false,
            isSavedMessages = false,
            isService = false,
            typingLabel = null,
            partnerId = null,
            isBot = false,
            isOfficial = false,
            lastMessageAttachType = null,
            lastMessageMediaThumbUrl = null,
        )

        val messages = listOf(
            fixtureMsg(
                id = 5001L,
                chatId = chat.id,
                senderId = 3001L,
                senderName = "Мария Соколова",
                isOutgoing = false,
                timeMs = yesterday - 120_000L,
                text = "Вчерашнее сообщение для проверки разделителя даты и длинного текста на кириллице с emoji ✨📱",
                isRead = true,
            ),
            fixtureMsg(
                id = 5002L,
                chatId = chat.id,
                senderId = 3002L,
                senderName = "Илья Новиков",
                isOutgoing = false,
                timeMs = now - 600_000L,
                text = "Ок, принято",
                isRead = true,
            ),
            fixtureMsg(
                id = 5003L,
                chatId = chat.id,
                senderId = 3002L,
                senderName = "Илья Новиков",
                isOutgoing = false,
                timeMs = now - 580_000L,
                text = "Ок, принято",
                isRead = true,
                reactions = listOf(
                    ReactionCounterDto(emoji = "👍", count = 2, isMine = false),
                    ReactionCounterDto(emoji = "🔥", count = 1, isMine = true),
                ),
            ),
            fixtureMsg(
                id = 5004L,
                chatId = chat.id,
                senderId = 3001L,
                senderName = "Мария Соколова",
                isOutgoing = false,
                timeMs = now - 420_000L,
                text = "супердлинноенеразрывноесловодляпроверкипереносавнутрипузырясообщениябезпробелов1234567890",
                replyToId = 5003L,
                replySenderName = "Илья Новиков",
                replyPreview = "Ок, принято",
                isEdited = true,
                editCount = 1,
                isRead = true,
            ),
            fixtureMsg(
                id = 5005L,
                chatId = chat.id,
                senderId = 3003L,
                senderName = "Олег (удалено)",
                isOutgoing = false,
                timeMs = now - 300_000L,
                text = "Это сообщение сохранено режимом Anti-Delete после удаления на сервере.",
                deletedRemotelyAt = now - 250_000L,
                isRead = true,
            ),
            fixtureMsg(
                id = 5006L,
                chatId = chat.id,
                senderId = 1L,
                senderName = "Вы",
                isOutgoing = true,
                timeMs = now - 180_000L,
                text = "Отправлено и прочитано ✅",
                sendStatus = "sent",
                isRead = true,
            ),
            fixtureMsg(
                id = 5007L,
                chatId = chat.id,
                senderId = 1L,
                senderName = "Вы",
                isOutgoing = true,
                timeMs = now - 120_000L,
                text = "Отправлено на сервер, ждём прочтения",
                sendStatus = "sent",
                isRead = false,
            ),
            fixtureMsg(
                id = 5008L,
                chatId = chat.id,
                senderId = 1L,
                senderName = "Вы",
                isOutgoing = true,
                timeMs = now - 30_000L,
                text = "В очереди (pending)",
                sendStatus = "pending",
                isRead = false,
            ),
            fixtureMsg(
                id = 5009L,
                chatId = chat.id,
                senderId = 1L,
                senderName = "Вы",
                isOutgoing = true,
                timeMs = now,
                text = "Ошибка доставки (failed / error)",
                sendStatus = "error",
                isRead = false,
            ),
        )

        val metas = MessageGrouping.compute(
            chronological = messages.map { GroupingInput(it.id, it.senderId, it.timeMs) },
            zoneId = zoneId,
        )
        val items = messages.zip(metas) { msg, meta -> ChatMessageItem(msg, meta) }

        return SyntheticChatFixture(
            chat = chat,
            items = items,
            composerDraft = "Черновик ответа в групповой чат",
            syncErrorBanner = "Нет соединения: сообщения ожидают в очереди",
        )
    }

    private fun fixtureMsg(
        id: Long,
        chatId: Long,
        senderId: Long,
        senderName: String,
        isOutgoing: Boolean,
        timeMs: Long,
        text: String,
        sendStatus: String = "sent",
        isRead: Boolean = false,
        isEdited: Boolean = false,
        editCount: Int = 0,
        deletedRemotelyAt: Long? = null,
        replyToId: Long? = null,
        replySenderName: String? = null,
        replyPreview: String? = null,
        reactions: List<ReactionCounterDto> = emptyList(),
    ) = MessageDto(
        id = id,
        cid = null,
        seq = id.coerceAtLeast(0L),
        chatId = chatId,
        senderId = senderId,
        senderName = senderName,
        isOutgoing = isOutgoing,
        timeMs = timeMs,
        updateTimeMs = if (isEdited) timeMs + 10_000L else null,
        text = text,
        decryptedText = null,
        isE2ee = false,
        isEdited = isEdited,
        editCount = editCount,
        deletedRemotelyAt = deletedRemotelyAt,
        sendStatus = sendStatus,
        isRead = isRead,
        replyToId = replyToId,
        replySenderName = replySenderName,
        replyPreview = replyPreview,
        forwardFromName = null,
        attaches = emptyList(),
        reactions = reactions,
        rawJson = "{}",
    )
}

@Composable
fun SyntheticChatListShowcase(onBack: () -> Unit) {
    val fixture = remember { SyntheticFixtures.buildChatListFixture() }
    val colors = LocalMaxColors.current

    Scaffold(
        containerColor = colors.chatBackground,
        topBar = {
            Surface(color = colors.surfaceBar, tonalElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = colors.primaryText,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "MaxGram · Фикстура списка",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WifiOff,
                                    contentDescription = null,
                                    tint = colors.antiDeleteBorder,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = if (fixture.isOffline) "Нет сети (offline)" else "В сети",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText,
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.antiDeleteBorder.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = fixture.syncErrorBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.antiDeleteBorder,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            items(fixture.chats, key = { it.id }) { chat ->
                val draft = fixture.draftsByChatId[chat.id]
                TelegramDialogRow(
                    chat = chat,
                    threeLines = !chat.lastMessageSender.isNullOrBlank(),
                    isPinned = chat.id in fixture.pinnedChatIds,
                    draftText = draft,
                    onClick = {},
                    onAvatarLongClick = {},
                )
            }
        }
    }
}

@Composable
fun SyntheticChatScreenShowcase(onBack: () -> Unit) {
    val fixture = remember { SyntheticFixtures.buildGroupChatFixture() }
    val colors = LocalMaxColors.current
    val reversedItems = remember(fixture) { fixture.items.asReversed() }

    Scaffold(
        containerColor = colors.chatBackground,
        topBar = {
            TelegramChatHeader(
                title = fixture.chat.title,
                subtitle = fixture.chat.subtitle,
                avatarUrl = null,
                chatId = fixture.chat.id,
                isOnline = fixture.chat.isOnline,
                isSavedMessages = fixture.chat.isSavedMessages,
                isTyping = false,
                isGhostActive = false,
                syncError = fixture.syncErrorBanner,
                onBack = onBack,
            )
        },
        bottomBar = {
            var draftText by remember(fixture.composerDraft) { mutableStateOf(fixture.composerDraft) }
            TelegramComposer(
                text = draftText,
                replyingTo = null,
                editingMessage = null,
                isSending = false,
                stripExif = true,
                onTextChanged = { draftText = it },
                onCancelReplyOrEdit = {},
                onPickPhoto = {},
                onPickFile = {},
                onSend = { _, _, _ -> draftText = "" },
                onOpenScheduleDialog = {},
            )
        },
    ) { innerPadding ->
        LazyColumn(
            reverseLayout = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            items(reversedItems, key = { it.message.id }) { item ->
                MessageBubbleRow(
                    item = item,
                    isGroupChat = true,
                    interactive = false,
                    selectedSearchHit = false,
                    onSwipeReply = {},
                    onDoubleTap = {},
                    onClick = {},
                    onEditHistoryClick = {},
                    onPhotoClick = {},
                    onFileClick = {},
                    onReactionClick = {},
                )
                if (item.meta.showDateHeader) {
                    DateSeparatorChip(item.message.timeMs)
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun PreviewSyntheticChatListDark() {
    MaxGramTheme(preset = ThemePreset.MIDNIGHT) {
        SyntheticChatListShowcase(onBack = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun PreviewSyntheticChatListLight() {
    MaxGramTheme(preset = ThemePreset.DAYLIGHT) {
        SyntheticChatListShowcase(onBack = {})
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun PreviewSyntheticChatScreenDark() {
    MaxGramTheme(preset = ThemePreset.MIDNIGHT) {
        SyntheticChatScreenShowcase(onBack = {})
    }
}
