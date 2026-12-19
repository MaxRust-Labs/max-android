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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import dev.maxgram.app.core.rust.stableMessageKey
import dev.maxgram.app.core.rust.uniffi.MessageDto
import dev.maxgram.app.feature.chat.ui.TelegramChatHeader
import dev.maxgram.app.feature.chat.ui.TelegramComposer
import dev.maxgram.app.feature.chat.ui.TelegramDatePill
import dev.maxgram.app.feature.chat.ui.TelegramServicePill
import dev.maxgram.app.feature.chat.ui.TextMessageEnterOverlay
import dev.maxgram.app.feature.chat.ui.canPlaceTimeInline
import dev.maxgram.app.feature.chat.ui.telegramBubbleShape
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxTypographyTokens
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
    val activeEnterTransition by viewModel.activeEnterTransition.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val uiScope = rememberCoroutineScope()

    var selectedMessage by remember { mutableStateOf<MessageDto?>(null) }
    var selectTextMessage by remember { mutableStateOf<MessageDto?>(null) }
    var inspectorMessage by remember { mutableStateOf<MessageDto?>(null) }
    var forwardTargetMessage by remember { mutableStateOf<MessageDto?>(null) }
    var forwardWithoutAuthor by remember { mutableStateOf(false) }
    var fullscreenPhotoUrl by remember { mutableStateOf<String?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var targetEnterBounds by remember { mutableStateOf<Rect?>(null) }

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
    val density = LocalDensity.current
    val bottomClearThresholdPx = remember(density) { with(density) { 120.dp.roundToPx() } }

    val searchIndex = remember(searchTarget, state.searchItems) {
        searchTarget?.let { id -> searchTargetIndex(state.searchItems.map { it.message.id }, id) }
    }
    LaunchedEffect(searchTarget, searchIndex) {
        if (searchIndex != null) listState.scrollToItem(searchIndex)
    }

    // Apply initial scroll anchor once when chat opens (explicit target > first unread > saved > bottom).
    LaunchedEffect(state.initialAnchor, state.items.size, inSearchContext) {
        val anchor = state.initialAnchor ?: return@LaunchedEffect
        if (inSearchContext || state.items.isEmpty()) return@LaunchedEffect
        val reversedIndex = (state.items.lastIndex - anchor.index).coerceIn(0, state.items.lastIndex)
        listState.scrollToItem(reversedIndex, anchor.offsetPx)
        viewModel.consumeInitialAnchor()
    }

    // Track scroll anchor in memory (flush on pause/exit, clear within 120 dp of bottom).
    LaunchedEffect(listState, state.items.size, inSearchContext) {
        if (inSearchContext) return@LaunchedEffect
        snapshotFlow {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
            val distancePx = if (first == null || first.index == 0) {
                first?.offset?.let { kotlin.math.abs(it) } ?: 0
            } else {
                Int.MAX_VALUE
            }
            Triple(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, distancePx)
        }.collect { (firstIdx, offsetPx, distancePx) ->
            viewModel.onScrollPositionChanged(
                firstVisibleReversedIndex = firstIdx,
                firstVisibleOffsetPx = offsetPx,
                distanceFromBottomPx = distancePx,
                bottomClearThresholdPx = bottomClearThresholdPx,
            )
        }
    }

    // Trigger upward pagination automatically when scrolled near the oldest visible item
    LaunchedEffect(listState, state.items.size, inSearchContext) {
        if (inSearchContext) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { lastVisible ->
                val total = state.items.size
                if (lastVisible != null && total > 0 && lastVisible >= total - 12) {
                    viewModel.loadOlderHistory()
                }
            }
    }

    // Trigger downward pagination automatically when scrolling back toward newer messages
    LaunchedEffect(listState, state.hasMoreNewer, inSearchContext) {
        if (inSearchContext || !state.hasMoreNewer) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index }
            .collect { firstVisible ->
                if (firstVisible != null && firstVisible <= 10) {
                    viewModel.loadNewerHistory()
                }
            }
    }

    val reversedItems = if (inSearchContext) state.reversedSearchItems else state.reversedItems

    Scaffold(
        containerColor = colors.chatBackground,
        topBar = {
            val sub = when {
                !state.typingLabel.isNullOrBlank() -> state.typingLabel!!
                state.chat?.isOnline == true -> "в сети"
                else -> state.chat?.subtitle.orEmpty()
            }
            Column {
                TelegramChatHeader(
                    title = state.chat?.title ?: if (state.chatId == 0L) "Избранное" else "Чат ${state.chatId}",
                    subtitle = sub,
                    avatarUrl = state.chat?.avatarUrl,
                    chatId = state.chatId,
                    isOnline = state.chat?.isOnline == true,
                    isSavedMessages = state.chat?.isSavedMessages == true,
                    isTyping = !state.typingLabel.isNullOrBlank(),
                    isGhostActive = state.isGhostActive,
                    syncError = if (state.errorBanner == null) state.syncError else null,
                    onBack = onBack,
                    onToggleGhost = viewModel::toggleChatGhost,
                    onMarkReadManually = viewModel::markReadManually,
                    onRetrySync = viewModel::retrySync,
                    onDismissSyncError = viewModel::dismissSyncError,
                )
                if (inSearchContext) {
                    Surface(color = colors.surfaceBar) {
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
                }
                state.storageError?.let { storageErr ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.antiDeleteBorder.copy(alpha = 0.16f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.antiDeleteBorder,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Ошибка записи БД (${storageErr.operation}): ${storageErr.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.antiDeleteBorder,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = viewModel::retryStorageRecovery) {
                            Text("Повторить", color = colors.accent, fontSize = 12.sp)
                        }
                        IconButton(
                            onClick = viewModel::dismissStorageError,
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
        },
        bottomBar = {
            if (!inSearchContext) {
                val composerState by viewModel.composerState.collectAsStateWithLifecycle()
                TelegramComposer(
                    text = composerState.composerText,
                    replyingTo = composerState.replyingTo,
                    editingMessage = composerState.editingMessage,
                    isSending = composerState.isSending,
                    stripExif = state.settings.stripExif,
                    onTextChanged = viewModel::onComposerTextChanged,
                    onCancelReplyOrEdit = viewModel::cancelReplyOrEdit,
                    onPickPhoto = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onPickFile = { filePicker.launch(arrayOf("*/*")) },
                    onSend = { silent, scheduleAtMs, snapshot ->
                        targetEnterBounds = null
                        viewModel.send(
                            silent = silent,
                            scheduleAtMs = scheduleAtMs,
                            enterSnapshot = snapshot,
                        )
                    },
                    onOpenScheduleDialog = { showScheduleDialog = true },
                )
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
                        key = { _, item -> stableMessageKey(item.message) },
                        contentType = { _, item ->
                            when {
                                item.message.attaches.any { it.attachType == "PHOTO" } -> "photo_bubble"
                                item.message.attaches.any { it.attachType == "CONTROL" } -> "control_bubble"
                                item.message.isOutgoing -> "out_bubble"
                                else -> "in_bubble"
                            }
                        },
                    ) { _, item ->
                        val isAnimatingTarget = activeEnterTransition != null &&
                            item.message.cid != null &&
                            item.message.cid == activeEnterTransition?.cid
                        MessageBubbleRow(
                            item = item,
                            isGroupChat = state.chat?.chatType == "CHAT",
                            interactive = !inSearchContext,
                            selectedSearchHit = searchTarget == item.message.id,
                            hiddenForEnterTransition = isAnimatingTarget,
                            onMeasureEnterTarget = if (isAnimatingTarget) {
                                { rect -> targetEnterBounds = rect }
                            } else {
                                null
                            },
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
                val showScrollToBottom by remember(inSearchContext, state.hasMoreNewer, state.deferredCount) {
                    derivedStateOf {
                        !inSearchContext && (listState.firstVisibleItemIndex > 4 || state.hasMoreNewer || state.deferredCount > 0)
                    }
                }
                if (showScrollToBottom) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 14.dp),
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                uiScope.launch {
                                    if (state.hasMoreNewer || state.deferredCount > 0) {
                                        viewModel.jumpToLatest()
                                    }
                                    listState.animateScrollToItem(0)
                                }
                            },
                            containerColor = colors.surfaceBar,
                            contentColor = colors.accent,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "К последним сообщениям",
                            )
                        }
                        if (state.deferredCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(colors.unreadBadge)
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = state.deferredCount.toString(),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            TextMessageEnterOverlay(
                transition = activeEnterTransition,
                targetBoundsInWindow = targetEnterBounds,
                onFinished = { cid ->
                    targetEnterBounds = null
                    viewModel.completeEnterTransition(cid)
                },
            )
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
                if (msg.isOutgoing && msg.cid != null && (msg.sendStatus == "failed" || msg.sendStatus == "error" || msg.sendStatus == "uncertain")) {
                    ActionSheetRow(Icons.Rounded.Refresh, "Повторить отправку") {
                        selectedMessage = null
                        viewModel.retryMessage(msg)
                    }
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

            TextMessageEnterOverlay(
                transition = activeEnterTransition,
                targetBoundsInWindow = targetEnterBounds,
                onFinished = { cid ->
                    targetEnterBounds = null
                    viewModel.completeEnterTransition(cid)
                },
            )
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
        var loadedJson by remember(msg.id) { mutableStateOf(msg.rawJson) }
        LaunchedEffect(msg.id) {
            if (loadedJson.isBlank()) {
                loadedJson = viewModel.loadRawJson(msg.id).ifBlank { "{}" }
            }
        }
        AlertDialog(
            onDismissRequest = { inspectorMessage = null },
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = { Text("Protocol Inspector · #${msg.id}") },
            text = {
                SelectionContainer {
                    Text(
                        text = loadedJson.ifBlank { "Загрузка..." },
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
                        copyToClipboard(context, loadedJson)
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
        val forwardChats by viewModel.allChats.collectAsStateWithLifecycle()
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
                        itemsIndexed(forwardChats) { _, targetChat ->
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
internal fun MessageBubbleRow(
    item: ChatMessageItem,
    isGroupChat: Boolean,
    interactive: Boolean,
    selectedSearchHit: Boolean,
    textMeasurer: TextMeasurer? = null,
    hiddenForEnterTransition: Boolean = false,
    onMeasureEnterTarget: ((Rect) -> Unit)? = null,
    onSwipeReply: () -> Unit,
    onDoubleTap: () -> Unit,
    onClick: () -> Unit,
    onEditHistoryClick: () -> Unit,
    onPhotoClick: (String) -> Unit,
    onFileClick: (Long) -> Unit,
    onReactionClick: (String) -> Unit,
) {
    val msg = item.message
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
    val hasServerId = hasServerMessageId(msg.id)
    val meta = item.meta
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }

    val bubbleShape = remember(msg.isOutgoing, meta.isFirstInGroup, meta.isLastInGroup, density) {
        telegramBubbleShape(
            isOutgoing = msg.isOutgoing,
            isFirstInGroup = meta.isFirstInGroup,
            isLastInGroup = meta.isLastInGroup,
            density = density,
        )
    }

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
        if (hasServerId) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Reply,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
                    .size(22.dp)
                    .graphicsLayer {
                        alpha = ((-offsetX.value - 18f) / 40f).coerceIn(0f, 1f)
                    },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value },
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
                    .widthIn(min = 76.dp, max = 316.dp)
                    .then(
                        if (onMeasureEnterTarget != null) {
                            Modifier.onGloballyPositioned { coords ->
                                if (coords.isAttached) {
                                    onMeasureEnterTarget(coords.boundsInWindow())
                                }
                            }
                        } else {
                            Modifier
                        },
                    )
                    .graphicsLayer { alpha = if (hiddenForEnterTransition) 0f else 1f }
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
                    .padding(
                        start = if (!msg.isOutgoing) 15.4.dp else 10.dp,
                        end = if (msg.isOutgoing) 15.4.dp else 10.dp,
                        top = 7.dp,
                        bottom = 7.dp,
                    ),
            ) {
                if (!msg.isOutgoing && isGroupChat && meta.isFirstInGroup) {
                    Text(
                        text = msg.senderName,
                        fontSize = MaxTypographyTokens.messageAuthorName,
                        fontWeight = FontWeight.Bold,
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
                    if (att.isMalformed) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.chatBackground.copy(alpha = 0.28f))
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = att.badge,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        continue
                    }
                    when (att.attachType) {
                        "PHOTO" -> {
                            val url = att.url?.takeIf { it.isNotBlank() }
                                ?: att.previewUrl?.takeIf { it.isNotBlank() }
                            val w = att.width?.takeIf { it > 0 }
                            val h = att.height?.takeIf { it > 0 }
                            val ratio = if (w != null && h != null) {
                                (w.toFloat() / h.toFloat()).coerceIn(0.6f, 2.2f)
                            } else {
                                4f / 3f
                            }
                            if (url != null) {
                                var loadFailed by remember(url) { mutableStateOf(false) }
                                var retryTick by remember(url) { mutableStateOf(0) }
                                val context = LocalContext.current
                                val density = LocalDensity.current
                                val maxPhotoPx = remember(density) { with(density) { 260.dp.roundToPx() } }
                                val photoReq = remember(url, retryTick, maxPhotoPx, context) {
                                    ImageRequest.Builder(context)
                                        .data(url)
                                        .size(maxPhotoPx, maxPhotoPx)
                                        .memoryCacheKey(url)
                                        .diskCacheKey(url)
                                        .placeholderMemoryCacheKey(url)
                                        .build()
                                }
                                if (loadFailed) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.chatBackground.copy(alpha = 0.35f))
                                            .clickable {
                                                loadFailed = false
                                                retryTick++
                                            }
                                            .padding(horizontal = 10.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BrokenImage,
                                            contentDescription = null,
                                            tint = colors.secondaryText,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = "Не удалось загрузить фото · повторить",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.accent,
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(ratio)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(colors.chatBackground.copy(alpha = 0.35f))
                                            .clickable { onPhotoClick(url) },
                                    ) {
                                        AsyncImage(
                                            model = photoReq,
                                            contentDescription = "Фото",
                                            contentScale = ContentScale.Crop,
                                            onError = { loadFailed = true },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.chatBackground.copy(alpha = 0.32f))
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (att.isGif) "GIF" else "Фото",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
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
                val timeLabel = remember(msg.timeMs) { formatClockTime(msg.timeMs) }
                val bodyStyle = remember(colors.primaryText) {
                    TextStyle(
                        fontSize = MaxTypographyTokens.messageBody,
                        lineHeight = 20.sp,
                        color = colors.primaryText,
                    )
                }
                val timeColor = if (msg.isOutgoing) colors.outgoingMetaText else colors.secondaryText
                val timeStyle = remember(timeColor) {
                    TextStyle(
                        fontSize = MaxTypographyTokens.messageTime,
                        color = timeColor,
                    )
                }

                val metaRowContent: @Composable () -> Unit = {
                    Row(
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
                                fontSize = MaxTypographyTokens.messageTime,
                                color = if (msg.isOutgoing) colors.outgoingMetaText else colors.secondaryText,
                                modifier = Modifier.clickable(onClick = onEditHistoryClick),
                            )
                        }
                        Text(
                            text = timeLabel,
                            style = timeStyle,
                        )
                        if (msg.isOutgoing) {
                            val isFailed = msg.sendStatus == "failed" || msg.sendStatus == "error"
                            val isPending = msg.sendStatus == "pending" || msg.sendStatus == "sending" || msg.sendStatus == "uncertain"
                            val tickIcon = when {
                                isFailed -> Icons.Rounded.ErrorOutline
                                isPending -> Icons.Rounded.Schedule
                                msg.isRead -> Icons.Rounded.DoneAll
                                else -> Icons.Rounded.Done
                            }
                            Icon(
                                imageVector = tickIcon,
                                contentDescription = null,
                                tint = when {
                                    isFailed -> colors.antiDeleteBorder
                                    msg.isRead -> colors.accent
                                    else -> colors.outgoingMetaText
                                },
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }

                if (displayBody.isNotBlank()) {
                    val hasExtraMeta = msg.isE2ee || msg.deletedRemotelyAt != null || msg.editCount > 0 || msg.isEdited
                    var bodyLayoutResult by remember(displayBody) { mutableStateOf<TextLayoutResult?>(null) }
                    val inlineGapPx = remember(density) { with(density) { 8.dp.roundToPx() } }
                    val stackedGapPx = remember(density) { with(density) { 2.dp.roundToPx() } }

                    // Single custom Layout replaces BoxWithConstraints + double TextMeasurer.measure
                    // (eliminates subcomposition per visible bubble in LazyColumn!).
                    Layout(
                        content = {
                            Text(
                                text = displayBody,
                                style = bodyStyle,
                                onTextLayout = { bodyLayoutResult = it },
                                modifier = Modifier.layoutId("body"),
                            )
                            Box(modifier = Modifier.layoutId("meta")) {
                                metaRowContent()
                            }
                        },
                    ) { measurables, constraints ->
                        val maxW = constraints.maxWidth
                        val metaPlaceable = measurables.first { it.layoutId == "meta" }
                            .measure(Constraints(maxWidth = maxW))
                        val bodyPlaceable = measurables.first { it.layoutId == "body" }
                            .measure(Constraints(maxWidth = maxW))

                        val result = bodyLayoutResult
                        val lastLineW = if (result != null && result.lineCount > 0) {
                            val idx = result.lineCount - 1
                            result.getLineRight(idx) - result.getLineLeft(idx)
                        } else {
                            bodyPlaceable.width.toFloat()
                        }
                        val fitsInline = !hasExtraMeta &&
                            (lastLineW + inlineGapPx + metaPlaceable.width <= maxW)

                        if (fitsInline) {
                            val totalW = maxOf(
                                bodyPlaceable.width,
                                (lastLineW.roundToInt() + inlineGapPx + metaPlaceable.width),
                            ).coerceAtMost(maxW)
                            val totalH = maxOf(bodyPlaceable.height, metaPlaceable.height)
                            layout(totalW, totalH) {
                                bodyPlaceable.placeRelative(0, 0)
                                metaPlaceable.placeRelative(
                                    x = (totalW - metaPlaceable.width).coerceAtLeast(0),
                                    y = (totalH - metaPlaceable.height).coerceAtLeast(0),
                                )
                            }
                        } else {
                            val totalW = maxOf(bodyPlaceable.width, metaPlaceable.width).coerceAtMost(maxW)
                            val totalH = bodyPlaceable.height + stackedGapPx + metaPlaceable.height
                            layout(totalW, totalH) {
                                bodyPlaceable.placeRelative(0, 0)
                                metaPlaceable.placeRelative(
                                    x = (totalW - metaPlaceable.width).coerceAtLeast(0),
                                    y = bodyPlaceable.height + stackedGapPx,
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(2.dp))
                    Box(modifier = Modifier.align(Alignment.End)) {
                        metaRowContent()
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
internal fun DateSeparatorChip(timeMs: Long) {
    TelegramDatePill(timeMs = timeMs)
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

private fun formatClockTime(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    return CLOCK_FMT.format(Instant.ofEpochMilli(timeMs).atZone(ZoneId.systemDefault()))
}
