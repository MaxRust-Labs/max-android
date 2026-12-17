package dev.maxgram.app.feature.chat

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val QUICK_REACTIONS = listOf("❤️", "👍", "🔥", "😂", "😮", "😢")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()

    var selectedMessage by remember { mutableStateOf<MessageDto?>(null) }
    var selectTextMessage by remember { mutableStateOf<MessageDto?>(null) }
    var inspectorMessage by remember { mutableStateOf<MessageDto?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<MessageDto?>(null) }
    var forwardWithoutAuthor by remember { mutableStateOf(false) }
    var fullscreenPhotoUrl by remember { mutableStateOf<String?>(null) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showSendMenu by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) viewModel.sendPhotoUri(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.sendFileUri(uri)
    }

    val searchTarget = state.searchTargetId
    val inSearchContext = searchTarget != null
    val displayedItems = if (inSearchContext) state.searchItems else state.items
    val searchIndex = remember(searchTarget, state.searchItems) {
        searchTarget?.let { id -> searchTargetIndex(state.searchItems.map { it.message.id }, id) }
    }
    LaunchedEffect(searchTarget, searchIndex) {
        if (searchIndex != null) listState.scrollToItem(searchIndex)
    }

    // Trigger upward pagination when scrolled near the oldest visible item (end of reversed list)
    LaunchedEffect(listState, state.items.size, inSearchContext) {
        if (inSearchContext) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastVisible ->
                val total = state.items.size
                if (lastVisible != null && total > 10 && lastVisible >= total - 5) {
                    viewModel.loadOlderHistory()
                }
            }
    }

    val reversedItems = remember(displayedItems) { displayedItems.asReversed() }

    Scaffold(
        containerColor = colors.chatBackground,
        topBar = {
            Surface(
                color = colors.surfaceBar.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(58.dp)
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
                        MaxAvatar(
                            title = state.chat?.title ?: "Чат",
                            avatarUrl = state.chat?.avatarUrl,
                            id = state.chatId,
                            size = 40.dp,
                            isOnline = state.chat?.isOnline == true,
                            isSavedMessages = state.chat?.isSavedMessages == true,
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.chat?.title ?: if (state.chatId == 0L) "Избранное" else "Чат ${state.chatId}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = when {
                                !state.typingLabel.isNullOrBlank() -> state.typingLabel!!
                                state.chat?.isOnline == true -> "в сети"
                                else -> state.chat?.subtitle.orEmpty()
                            }
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (!state.typingLabel.isNullOrBlank() || state.chat?.isOnline == true) {
                                        colors.accent
                                    } else {
                                        colors.secondaryText
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = viewModel::toggleChatGhost) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Призрак в чате",
                                tint = if (state.isGhostActive) colors.accent else colors.secondaryText,
                            )
                        }
                    }

                    if (state.isGhostActive) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "👻 Призрак активен",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accent,
                            )
                            Text(
                                text = "Отметить прочитанным",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                                modifier = Modifier.clickable(onClick = viewModel::markReadManually),
                            )
                        }
                    }

                    if (inSearchContext) {
                        TextButton(onClick = viewModel::openLatestFromSearch, enabled = !state.loadingSearch) {
                            Text(
                                when {
                                    state.loadingSearch -> "Открываю сообщение…"
                                    searchIndex == null -> "Сообщение недоступно · к последним"
                                    else -> "Результат поиска · к последним"
                                },
                            )
                        }
                    }
                    state.errorBanner?.let { err ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.antiDeleteBorder.copy(alpha = 0.16f))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.antiDeleteBorder,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = viewModel::clearError,
                                modifier = Modifier.size(20.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Скрыть",
                                    tint = colors.antiDeleteBorder,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (!inSearchContext) {
                Surface(
                    color = colors.surfaceBar.copy(alpha = 0.94f),
                    tonalElevation = 3.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding(),
                    ) {
                        val replyOrEdit = state.editingMessage ?: state.replyingTo
                        if (replyOrEdit != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.surfaceCard.copy(alpha = 0.7f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (state.editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.editingMessage != null) {
                                            "Редактирование"
                                        } else {
                                            "Ответ ${replyOrEdit.senderName}"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = replyOrEdit.text.ifBlank {
                                            replyOrEdit.attaches.firstOrNull()?.badge ?: "Сообщение"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = viewModel::cancelReplyOrEdit) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Отмена",
                                        tint = colors.secondaryText,
                                    )
                                }
                            }
                        }
    
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Box {
                                IconButton(onClick = { showAttachMenu = true }) {
                                    Icon(
                                        Icons.Rounded.AttachFile,
                                        contentDescription = "Вложение",
                                        tint = colors.secondaryText,
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { showAttachMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                        text = {
                                            Text(
                                                if (state.settings.stripExif) "Фото (EXIF очищен)" else "Фото",
                                            )
                                        },
                                        onClick = {
                                            showAttachMenu = false
                                            photoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                            )
                                        },
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                        text = { Text("Файл") },
                                        onClick = {
                                            showAttachMenu = false
                                            filePicker.launch(arrayOf("*/*"))
                                        },
                                    )
                                }
                            }
    
                            TextField(
                                value = state.composerText,
                                onValueChange = viewModel::onComposerTextChanged,
                                placeholder = { Text("Сообщение (или /silent ...)") },
                                maxLines = 5,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = colors.primaryText,
                                    unfocusedTextColor = colors.primaryText,
                                    focusedPlaceholderColor = colors.secondaryText,
                                    unfocusedPlaceholderColor = colors.secondaryText,
                                ),
                                modifier = Modifier.weight(1f),
                            )
    
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (state.composerText.isNotBlank()) colors.accent else Color.Transparent,
                                        )
                                        .combinedClickable(
                                            enabled = state.composerText.isNotBlank() && !state.isSending,
                                            onClick = { viewModel.send() },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showSendMenu = true
                                            },
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (state.isSending) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.onAccent,
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = "Отправить",
                                            tint = if (state.composerText.isNotBlank()) {
                                                colors.onAccent
                                            } else {
                                                colors.secondaryText
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
    
                                DropdownMenu(
                                    expanded = showSendMenu,
                                    onDismissRequest = { showSendMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.NotificationsOff, contentDescription = null) },
                                        text = { Text("Отправить без звука") },
                                        onClick = {
                                            showSendMenu = false
                                            viewModel.send(silent = true)
                                        },
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                        text = { Text("Отправить позже") },
                                        onClick = {
                                            showSendMenu = false
                                            showScheduleDialog = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (state.loadingSearch || (displayedItems.isEmpty() && state.isLoadingHistory)) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = colors.accent,
                )
            } else if (!inSearchContext || searchIndex != null) {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(
                        items = reversedItems,
                        key = { _, item ->
                            if (item.message.id != 0L) "id_${item.message.id}" else "tmp_${item.message.timeMs}_${item.message.text.hashCode()}"
                        },
                    ) { _, item ->
                        MessageBubbleRow(
                            item = item,
                            isGroupChat = state.chat?.chatType == "CHAT",
                            interactive = !inSearchContext,
                            selectedSearchHit = searchTarget == item.message.id,
                            onSwipeReply = { viewModel.startReply(item.message) },
                            onDoubleTap = { viewModel.reactQuick(item.message) },
                            onClick = { selectedMessage = item.message },
                            onEditHistoryClick = { viewModel.loadEditHistory(item.message) },
                            onPhotoClick = { url -> fullscreenPhotoUrl = url },
                            onFileClick = { fileId ->
                                viewModel.openFileDownloadUrl(fileId, item.message.id) { url ->
                                    launchFileViewer(onFailure = viewModel::showFileOpenError) {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            },
                            onReactionClick = { emoji -> viewModel.react(item.message, emoji) },
                        )

                        if (item.meta.showDateHeader) {
                            DateSeparatorChip(item.message.timeMs)
                        }
                    }
                }
            }
        }
    }

    selectedMessage?.let { msg ->
        val hasServerId = hasServerMessageId(msg.id)
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            containerColor = colors.surfaceBar,
            contentColor = colors.primaryText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
            ) {
                if (hasServerId) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        QUICK_REACTIONS.forEach { emoji ->
                            Text(
                                text = emoji,
                                fontSize = 26.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        selectedMessage = null
                                        viewModel.react(msg, emoji)
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = colors.divider)

                    ActionSheetRow(Icons.AutoMirrored.Rounded.Reply, "Ответить") {
                        selectedMessage = null
                        viewModel.startReply(msg)
                    }
                }
                if (msg.text.isNotBlank()) {
                    ActionSheetRow(Icons.Rounded.SelectAll, "Выделить часть текста") {
                        selectedMessage = null
                        selectTextMessage = msg
                    }
                    ActionSheetRow(Icons.Rounded.ContentCopy, "Копировать") {
                        selectedMessage = null
                        copyToClipboard(context, msg.decryptedText ?: msg.text)
                    }
                }
                if (hasServerId) {
                    ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, "Переслать") {
                        selectedMessage = null
                        forwardWithoutAuthor = false
                        forwardTargetMessage = msg
                    }
                    ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, "Переслать без автора") {
                        selectedMessage = null
                        forwardWithoutAuthor = true
                        forwardTargetMessage = msg
                    }
                }
                if (msg.isOutgoing && msg.id != 0L && msg.deletedRemotelyAt == null) {
                    ActionSheetRow(Icons.Rounded.Edit, "Редактировать") {
                        selectedMessage = null
                        viewModel.startEdit(msg)
                    }
                }
                if (msg.editCount > 0 || msg.isEdited) {
                    ActionSheetRow(Icons.Rounded.History, "История правок (${msg.editCount})") {
                        selectedMessage = null
                        viewModel.loadEditHistory(msg)
                    }
                }
                ActionSheetRow(Icons.Rounded.Code, "Инспектор протокола (JSON)") {
                    selectedMessage = null
                    inspectorMessage = msg
                }
                if (msg.id != 0L) {
                    ActionSheetRow(Icons.Rounded.Delete, "Удалить у себя", tint = colors.antiDeleteBorder) {
                        selectedMessage = null
                        viewModel.deleteMessage(msg, forMe = true)
                    }
                    if (msg.isOutgoing) {
                        ActionSheetRow(Icons.Rounded.Delete, "Удалить для всех", tint = colors.antiDeleteBorder) {
                            selectedMessage = null
                            viewModel.deleteMessage(msg, forMe = false)
                        }
                    }
                }
            }
        }
    }

    selectTextMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectTextMessage = null },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = { Text("Выделение текста") },
            text = {
                SelectionContainer {
                    Text(
                        text = msg.decryptedText ?: msg.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.primaryText,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(context, msg.decryptedText ?: msg.text)
                        selectTextMessage = null
                    },
                ) {
                    Text("Копировать всё")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectTextMessage = null }) {
                    Text("Закрыть")
                }
            },
        )
    }

    inspectorMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { inspectorMessage = null },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = { Text("Protocol Inspector · #${msg.id}") },
            text = {
                SelectionContainer {
                    Text(
                        text = msg.rawJson,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = colors.primaryText,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(context, msg.rawJson)
                        inspectorMessage = null
                    },
                ) {
                    Text("Копировать JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectorMessage = null }) {
                    Text("Закрыть")
                }
            },
        )
    }

    state.editHistoryTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissEditHistory,
            containerColor = colors.surfaceBar,
            contentColor = colors.primaryText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "История правок (#${target.id})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText,
                )
                if (state.editHistoryEntries.isEmpty()) {
                    Text(
                        text = "Локальные версии правок не зафиксированы (сообщение было изменено до кэширования).",
                        color = colors.secondaryText,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    state.editHistoryEntries.forEach { entry ->
                        val segments = remember(entry.id) {
                            EditDiffFormatter.diff(entry.oldText, entry.newText)
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceCard)
                                .padding(12.dp),
                        ) {
                            Text(
                                text = "Изменено в ${formatClockTime(entry.editedAtMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildAnnotatedString {
                                    for (seg in segments) {
                                        when (seg.kind) {
                                            DiffKind.UNCHANGED -> append(seg.text)
                                            DiffKind.REMOVED -> withStyle(
                                                SpanStyle(
                                                    color = Color(0xFFFF6B6B),
                                                    background = Color(0x33FF6B6B),
                                                    textDecoration = TextDecoration.LineThrough,
                                                ),
                                            ) { append(seg.text) }
                                            DiffKind.ADDED -> withStyle(
                                                SpanStyle(
                                                    color = Color(0xFF34D399),
                                                    background = Color(0x3334D399),
                                                    fontWeight = FontWeight.Medium,
                                                ),
                                            ) { append(seg.text) }
                                        }
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    forwardTargetMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = { forwardTargetMessage = null },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = {
                Text(if (forwardWithoutAuthor) "Переслать без автора" else "Переслать сообщение")
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Скрыть автора", color = colors.primaryText)
                        Switch(
                            checked = forwardWithoutAuthor,
                            onCheckedChange = { forwardWithoutAuthor = it },
                        )
                    }
                    HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))
                    LazyColumn(modifier = Modifier.height(260.dp)) {
                        itemsIndexed(state.allChats) { _, targetChat ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.forwardMessage(
                                            message = msg,
                                            targetChatId = targetChat.id,
                                            withoutAuthor = forwardWithoutAuthor,
                                        )
                                        forwardTargetMessage = null
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MaxAvatar(
                                    title = targetChat.title,
                                    avatarUrl = targetChat.avatarUrl,
                                    id = targetChat.id,
                                    size = 38.dp,
                                    isSavedMessages = targetChat.isSavedMessages,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = targetChat.title,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { forwardTargetMessage = null }) {
                    Text("Отмена")
                }
            },
        )
    }

    if (showScheduleDialog) {
        val now = System.currentTimeMillis()
        val presets = listOf(
            "Через 10 минут" to now + 10 * 60_000L,
            "Через 1 час" to now + 60 * 60_000L,
            "Через 3 часа" to now + 3 * 60 * 60_000L,
            "Через 12 часов" to now + 12 * 60 * 60_000L,
        )
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = { Text("Отложить отправку") },
            text = {
                Column {
                    presets.forEach { (label, ts) ->
                        ListItem(
                            headlineContent = { Text(label, color = colors.primaryText) },
                            modifier = Modifier.clickable {
                                showScheduleDialog = false
                                viewModel.send(scheduleAtMs = ts)
                            },
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Отмена")
                }
            },
        )
    }

    fullscreenPhotoUrl?.let { url ->
        Dialog(
            onDismissRequest = { fullscreenPhotoUrl = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .clickable { fullscreenPhotoUrl = null },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = "Фото",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubbleRow(
    item: ChatMessageItem,
    isGroupChat: Boolean,
    interactive: Boolean,
    selectedSearchHit: Boolean,
    onSwipeReply: () -> Unit,
    onDoubleTap: () -> Unit,
    onClick: () -> Unit,
    onEditHistoryClick: () -> Unit,
    onPhotoClick: (String) -> Unit,
    onFileClick: (Long) -> Unit,
    onReactionClick: (String) -> Unit,
) {
    val msg = item.message
    val hasServerId = hasServerMessageId(msg.id)
    val meta = item.meta
    val colors = LocalMaxColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }

    val topStart = if (!msg.isOutgoing && !meta.isFirstInGroup) 4.dp else 18.dp
    val bottomStart = if (!msg.isOutgoing && !meta.isLastInGroup) 4.dp else 18.dp
    val topEnd = if (msg.isOutgoing && !meta.isFirstInGroup) 4.dp else 18.dp
    val bottomEnd = if (msg.isOutgoing && !meta.isLastInGroup) 4.dp else 18.dp
    val bubbleShape = RoundedCornerShape(
        topStart = topStart,
        topEnd = topEnd,
        bottomStart = bottomStart,
        bottomEnd = bottomEnd,
    )

    val bubbleBg = when {
        selectedSearchHit -> colors.accent.copy(alpha = 0.30f)
        msg.isOutgoing -> colors.outgoingBubble
        else -> colors.incomingBubble
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                top = if (meta.isFirstInGroup) 5.dp else 1.5.dp,
                bottom = if (meta.isLastInGroup) 3.dp else 1.5.dp,
            )
            .pointerInput(msg.id, interactive) {
                if (!hasServerId || !interactive) return@pointerInput
                var triggered = false
                detectHorizontalDragGestures(
                    onDragStart = { triggered = false },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-140f, 0f)
                        scope.launch { offsetX.snapTo(next) }
                        if (!triggered && next <= -84f) {
                            triggered = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onDragEnd = {
                        if (offsetX.value <= -84f) {
                            onSwipeReply()
                        }
                        scope.launch {
                            offsetX.animateTo(
                                0f,
                                spring(stiffness = Spring.StiffnessMediumLow),
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch { offsetX.animateTo(0f) }
                    },
                )
            },
    ) {
        if (hasServerId && offsetX.value < -18f) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .size(22.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) },
            horizontalAlignment = if (msg.isOutgoing) Alignment.End else Alignment.Start,
        ) {
            val antiDeleteModifier = if (msg.deletedRemotelyAt != null) {
                val borderColor = colors.antiDeleteBorder
                Modifier.drawBehind {
                    drawRoundRect(
                        color = borderColor,
                        cornerRadius = CornerRadius(18.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                        ),
                    )
                }
            } else {
                Modifier
            }

            Column(
                modifier = Modifier
                    .widthIn(min = 76.dp, max = 310.dp)
                    .clip(bubbleShape)
                    .background(bubbleBg)
                    .then(antiDeleteModifier)
                    .combinedClickable(
                        enabled = interactive,
                        onClick = onClick,
                        onDoubleClick = onDoubleTap.takeIf { hasServerId }?.let { react ->
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                react()
                            }
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onClick()
                        },
                    )
                    .padding(horizontal = 12.dp, vertical = 7.dp),
            ) {
                if (!msg.isOutgoing && isGroupChat && meta.isFirstInGroup) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                    )
                    Spacer(Modifier.height(2.dp))
                }

                msg.forwardFromnameHeader()?.let { fwd ->
                    Text(
                        text = "Переслано от $fwd",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.accent,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(3.dp))
                }

                if (msg.replyToId != null && (!msg.replyPreview.isNullOrBlank() || !msg.replySenderName.isNullOrBlank())) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = msg.replySenderName ?: "Ответ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent,
                            maxLines = 1,
                        )
                        Text(
                            text = msg.replyPreview.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.primaryText.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                for (att in msg.attaches) {
                    when (att.attachType) {
                        "PHOTO" -> {
                            val url = att.url
                            if (!url.isNullOrBlank()) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = att.badge,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(190.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onPhotoClick(url) },
                                )
                                Spacer(Modifier.height(4.dp))
                            } else {
                                Text(
                                    text = att.badge,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.accent,
                                )
                            }
                        }

                        "STICKER" -> {
                            StickerAttachment(att.stickerImageCandidates, att.stickerBaseUrl)
                            Spacer(Modifier.height(4.dp))
                        }

                        "FILE" -> {
                            val fileId = att.fileId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.chatBackground.copy(alpha = 0.35f))
                                    .clickable(enabled = fileId != null) {
                                        if (fileId != null) onFileClick(fileId)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Description,
                                    contentDescription = null,
                                    tint = colors.accent,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = att.name ?: att.badge,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        "CONTROL" -> {
                            Text(
                                text = att.badge,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.secondaryText,
                            )
                        }

                        else -> {
                            Text(
                                text = att.badge,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.accent,
                            )
                        }
                    }
                }

                val displayBody = msg.decryptedText ?: msg.text
                if (displayBody.isNotBlank()) {
                    Text(
                        text = displayBody,
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 20.sp),
                        color = colors.primaryText,
                    )
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (msg.isE2ee) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "E2EE",
                            tint = colors.e2eeAccent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    msg.deletedRemotelyAt?.let { deletedAt ->
                        Text(
                            text = "🗑️ удалено · ${formatClockTime(deletedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.antiDeleteBorder,
                        )
                    }
                    if (msg.editCount > 0 || msg.isEdited) {
                        val editLabel = if (msg.editCount > 0) "изм. (${msg.editCount})" else "изм."
                        Text(
                            text = editLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (msg.isOutgoing) colors.outgoingMetaText else colors.secondaryText,
                            modifier = Modifier.clickable(onClick = onEditHistoryClick),
                        )
                    }
                    Text(
                        text = formatClockTime(msg.timeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.isOutgoing) colors.outgoingMetaText else colors.secondaryText,
                    )
                    if (msg.isOutgoing) {
                        val tickIcon = when {
                            msg.sendStatus == "pending" -> Icons.Rounded.Schedule
                            msg.isRead -> Icons.Rounded.DoneAll
                            else -> Icons.Rounded.Done
                        }
                        Icon(
                            imageVector = tickIcon,
                            contentDescription = null,
                            tint = if (msg.isRead) colors.accent else colors.outgoingMetaText,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }

            if (msg.reactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    msg.reactions.forEach { r ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (r.isMine) colors.accent.copy(alpha = 0.28f) else colors.surfaceBar,
                                )
                                .clickable(enabled = hasServerId && interactive) { onReactionClick(r.emoji) }
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = "${r.emoji} ${r.count}",
                                fontSize = 12.sp,
                                color = colors.primaryText,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun MessageDto.forwardFromnameHeader(): String? = forwardFromName

@Composable
private fun DateSeparatorChip(timeMs: Long) {
    val colors = LocalMaxColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceBar.copy(alpha = 0.85f))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(
                text = formatDayHeader(timeMs),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
            )
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val effectiveTint = tint ?: colors.primaryText
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = effectiveTint)
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = effectiveTint)
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("MaxGram", text))
}

private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy")

private fun formatClockTime(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    return CLOCK_FMT.format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()))
}

private fun formatDayHeader(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    return DAY_FMT.format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()))
}
