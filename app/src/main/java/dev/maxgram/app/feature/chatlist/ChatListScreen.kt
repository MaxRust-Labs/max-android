package dev.maxgram.app.feature.chatlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.mapSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.BuildConfig
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.FtsSearchHitDto
import dev.maxgram.app.ui.components.BottomFadeScrim
import dev.maxgram.app.ui.components.GlassBackdropState
import dev.maxgram.app.ui.components.LiquidGlassSurface
import dev.maxgram.app.ui.components.LocalGlassBackdrop
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.components.MaxIcons
import dev.maxgram.app.ui.components.TelegramHairlineDivider
import dev.maxgram.app.ui.components.TelegramSectionHeader
import dev.maxgram.app.ui.components.glassBackdropSource
import dev.maxgram.app.ui.components.rememberGlassBackdropState
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxMotion
import dev.maxgram.app.ui.theme.MaxTypographyTokens
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ChatListScreen(
    viewModel: ChatListViewModel,
    onOpenChat: (Long) -> Unit,
    onOpenSearchHit: (FtsSearchHitDto) -> Unit,
    onCompose: () -> Unit,
    onOpenDevTools: () -> Unit,
    bottomContentPadding: Dp = 96.dp,
    externalBackdrop: GlassBackdropState? = LocalGlassBackdrop.current,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val snackbarHostState = remember { SnackbarHostState() }
    val localBackdrop = externalBackdrop ?: rememberGlassBackdropState()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var showCategoriesSheet by remember { mutableStateOf(false) }
    val savedChat = state.searchChats.firstOrNull { it.isSavedMessages } ?: state.savedChat

    // Per-tab collapsing search field & FAB visibility (matching DialogsActivity.java)
    val searchFieldHeightPx = remember(density) { with(density) { MaxDimens.searchFieldHeight.toPx() } }
    val archiveRevealThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }
    val searchCollapseByTab = remember { mutableStateMapOf<String, Float>() }
    var archiveRevealPx by remember { mutableFloatStateOf(0f) }
    var fabVisible by remember { mutableStateOf(true) }
    var scrollAccumForFab by remember { mutableFloatStateOf(0f) }

    val safePageCount = state.tabs.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { safePageCount })
    val listStatesByTab = rememberSaveable(
        state.myUserId,
        saver = mapSaver(
            save = { states: MutableMap<String, LazyListState> ->
                states.mapValues { (_, list) ->
                    intArrayOf(
                        list.firstVisibleItemIndex,
                        list.firstVisibleItemScrollOffset
                    )
                }
            },
            restore = { saved ->
                saved.mapValues { (_, value) ->
                    val position = value as IntArray
                    LazyListState(position[0], position[1])
                }.toMutableMap()
            },
        ),
    ) { mutableMapOf<String, LazyListState>() }
    val archiveState = rememberSaveable(state.myUserId, saver = LazyListState.Saver) { LazyListState() }

    fun listStateFor(tabId: String): LazyListState =
        listStatesByTab.getOrPut(tabId) { LazyListState() }

    LaunchedEffect(safePageCount) {
        if (pagerState.currentPage >= safePageCount) {
            pagerState.scrollToPage((safePageCount - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(state.tabs) {
        val validIds = state.tabs.mapTo(HashSet()) { it.id }
        listStatesByTab.keys.retainAll(validIds)
        searchCollapseByTab.keys.retainAll(validIds)
    }

    // Bring FAB back smoothly when switching between chat list folders
    LaunchedEffect(pagerState.currentPage) {
        fabVisible = true
    }

    // Reset collapse & FAB when leaving normal mode
    LaunchedEffect(state.searchActive, state.showArchive, state.selectedChatIds.isNotEmpty()) {
        if (state.searchActive || state.showArchive || state.selectedChatIds.isNotEmpty()) {
            searchCollapseByTab.clear()
            archiveRevealPx = 0f
            fabVisible = true
            scrollAccumForFab = 0f
        }
    }

    val nestedScrollConnection = remember(
        searchFieldHeightPx,
        archiveRevealThresholdPx,
        state.tabs,
        state.settings.archiveHiddenInList
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val tabId = state.tabs.getOrNull(pagerState.currentPage)?.id ?: "all"
                val curCollapse = searchCollapseByTab[tabId] ?: 0f
                val dy = available.y
                if (dy < 0f) {
                    if (pagerState.currentPage == 0 && archiveRevealPx > 0f) {
                        archiveRevealPx = (archiveRevealPx + dy).coerceAtLeast(0f)
                    }
                    searchCollapseByTab[tabId] = (curCollapse - dy).coerceIn(0f, searchFieldHeightPx)
                    scrollAccumForFab += dy
                    if (scrollAccumForFab < -72f) {
                        fabVisible = false
                    }
                } else if (dy > 0f) {
                    val nextCollapse = (curCollapse - dy).coerceIn(0f, searchFieldHeightPx)
                    searchCollapseByTab[tabId] = nextCollapse
                    scrollAccumForFab = (scrollAccumForFab + dy).coerceAtMost(0f)
                    if (dy > 6f || nextCollapse < searchFieldHeightPx * 0.5f) {
                        fabVisible = true
                        scrollAccumForFab = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Pull-to-reveal hidden archive at the very top of tab 0
                val canRevealArchive = pagerState.currentPage == 0 &&
                    state.settings.archiveHiddenInList &&
                    state.archivedChats.isNotEmpty() &&
                    available.y > 0f
                if (canRevealArchive) {
                    val next = (archiveRevealPx + available.y * 0.65f).coerceIn(0f, archiveRevealThresholdPx * 1.4f)
                    if (next >= archiveRevealThresholdPx && archiveRevealPx < archiveRevealThresholdPx) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    archiveRevealPx = next
                    if (next >= archiveRevealThresholdPx * 1.15f) {
                        viewModel.setArchiveHiddenInList(false)
                        archiveRevealPx = 0f
                    }
                }
                return Offset.Zero
            }
        }
    }

    // Smoothly interpolate header collapse across horizontal folder drags!
    val searchCollapsePx by remember(state.tabs, searchFieldHeightPx) {
        derivedStateOf {
            if (state.tabs.isEmpty()) {
                0f
            } else {
                val pos = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (state.tabs.size - 1).coerceAtLeast(0).toFloat())
                val lowIdx = kotlin.math.floor(pos).toInt().coerceIn(0, state.tabs.lastIndex)
                val highIdx = kotlin.math.ceil(pos).toInt().coerceIn(0, state.tabs.lastIndex)
                val frac = (pos - lowIdx).coerceIn(0f, 1f)
                val c1 = searchCollapseByTab[state.tabs[lowIdx].id] ?: 0f
                val c2 = searchCollapseByTab[state.tabs[highIdx].id] ?: c1
                (c1 + (c2 - c1) * frac).coerceIn(0f, searchFieldHeightPx)
            }
        }
    }

    val searchCollapsed by remember(searchFieldHeightPx) {
        derivedStateOf { searchCollapsePx >= searchFieldHeightPx * 0.85f }
    }
    val searchPillEnabled by remember(searchFieldHeightPx) {
        derivedStateOf { searchCollapsePx < searchFieldHeightPx * 0.7f }
    }
    val searchButtonProgress by animateFloatAsState(
        targetValue = if (searchCollapsed) 1f else 0f,
        animationSpec = tween(220, easing = MaxMotion.EaseOutQuintEasing),
        label = "search_btn_reveal",
    )
    val fabProgress by animateFloatAsState(
        targetValue = if (fabVisible && !state.searchActive && !state.showArchive && state.selectedChatIds.isEmpty()) 1f else 0f,
        animationSpec = tween(MaxMotion.FabToggleDurationMs, easing = MaxMotion.EaseOutQuintEasing),
        label = "fab_visibility",
    )

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val expandedTabsVisible = !state.searchActive && !state.showArchive && state.selectedChatIds.isEmpty() && state.tabs.isNotEmpty()
    val listTopPadding = when {
        state.selectedChatIds.isNotEmpty() || state.showArchive -> statusBarTop + MaxDimens.actionBarHeight
        state.searchActive -> statusBarTop + 6.dp + MaxDimens.searchFieldHeight + 6.dp + MaxDimens.filterTabsBarHeight + 4.dp
        else ->
            statusBarTop +
                MaxDimens.actionBarHeight +
                MaxDimens.searchFieldHeight +
                (if (expandedTabsVisible) MaxDimens.filterTabsBarHeight + 6.dp else 4.dp) +
                (if (state.syncError != null) 44.dp else 0.dp)
    }

    val closeSearch: () -> Unit = {
        keyboard?.hide()
        viewModel.setSearchActive(false)
    }

    BackHandler(enabled = state.selectedChatIds.isNotEmpty()) {
        viewModel.clearSelection()
    }
    BackHandler(enabled = state.selectedChatIds.isEmpty() && state.searchActive, onBack = closeSearch)
    BackHandler(enabled = state.selectedChatIds.isEmpty() && !state.searchActive && state.showArchive) {
        viewModel.setShowArchive(false)
    }

    fun archiveWithUndo(ids: Set<Long>, archive: Boolean, label: String) {
        val account = state.myUserId
        viewModel.archiveChats(ids, archive)
        snackbarHostState.currentSnackbarData?.dismiss()
        scope.launch {
            val res = snackbarHostState.showSnackbar(
                message = if (archive) "$label в архиве" else "$label вне архива",
                actionLabel = "Отменить",
                duration = SnackbarDuration.Short,
            )
            if (res == SnackbarResult.ActionPerformed && account == viewModel.uiState.value.myUserId) {
                viewModel.archiveChats(ids, !archive)
            }
        }
    }

    val triggerArchiveWithUndo: (ChatDto, Boolean) -> Unit = { chat, archive ->
        archiveWithUndo(setOf(chat.id), archive, "«${chat.title}»")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.listBackground),
    ) {
        // LAYER 0: Full-bleed scrolling content (recorded into backdrop layer for real Liquid Glass blur)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .glassBackdropSource(localBackdrop),
        ) {
            when {
                state.searchActive -> {
                    val baseMatches = state.searchChats
                    val chatsMatches = remember(baseMatches, state.searchFilter) {
                        when (state.searchFilter) {
                            SearchFilter.MESSAGES -> emptyList()
                            SearchFilter.UNREAD -> baseMatches.filter { it.unreadCount > 0 }
                            SearchFilter.ALL, SearchFilter.CHATS -> baseMatches
                        }
                    }
                    val ftsMatches = remember(state.ftsHits, state.searchFilter) {
                        when (state.searchFilter) {
                            SearchFilter.CHATS, SearchFilter.UNREAD -> emptyList()
                            SearchFilter.ALL, SearchFilter.MESSAGES -> state.ftsHits
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = listTopPadding,
                            bottom = navBarBottom + 24.dp,
                        ),
                    ) {
                        // Recent chats horizontal strip when query is empty (TG search behavior)
                        if (state.searchQuery.isBlank() && state.searchFilter == SearchFilter.ALL && baseMatches.isNotEmpty()) {
                            item(key = "recent_strip") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(baseMatches.take(10), key = { "rec_${it.id}" }) { chat ->
                                        Column(
                                            modifier = Modifier
                                                .width(60.dp)
                                                .clickable {
                                                    keyboard?.hide()
                                                    onOpenChat(chat.id)
                                                },
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            MaxAvatar(
                                                title = chat.title,
                                                avatarUrl = chat.avatarUrl,
                                                id = chat.id,
                                                size = 52.dp,
                                                isOnline = chat.isOnline,
                                                isSavedMessages = chat.isSavedMessages,
                                            )
                                            Spacer(Modifier.height(5.dp))
                                            Text(
                                                text = chat.title.substringBefore(' '),
                                                color = colors.primaryText,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (chatsMatches.isNotEmpty() && (state.searchQuery.isNotBlank() || state.searchFilter != SearchFilter.ALL)) {
                            item(key = "hdr_chats") {
                                TelegramSectionHeader(title = "Чаты")
                            }
                            items(
                                items = chatsMatches,
                                key = { "srch_${it.id}" },
                                contentType = { "dialog_row" },
                            ) { chat ->
                                TelegramDialogRow(
                                    chat = chat,
                                    isPinned = state.pinnedChatIdSet.contains(chat.id),
                                    isSelected = chat.id in state.selectedChatIds,
                                    isMuted = chat.isMuted,
                                    onClick = {
                                        keyboard?.hide()
                                        if (state.selectedChatIds.isEmpty()) {
                                            onOpenChat(chat.id)
                                        } else {
                                            viewModel.toggleChatSelection(chat.id)
                                        }
                                    },
                                    onRowLongClick = {
                                        keyboard?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        viewModel.toggleChatSelection(chat.id)
                                    },
                                    onAvatarLongClick = {
                                        keyboard?.hide()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (state.selectedChatIds.isNotEmpty()) {
                                            viewModel.toggleChatSelection(chat.id)
                                        } else {
                                            viewModel.openHoldPreview(chat)
                                        }
                                    },
                                )
                            }
                        }

                        if (ftsMatches.isNotEmpty()) {
                            item(key = "hdr_fts") {
                                TelegramSectionHeader(title = "Сообщения")
                            }
                            items(
                                items = ftsMatches,
                                key = { "fts_${it.chatId}_${it.messageId}" },
                                contentType = { "fts_hit" },
                            ) { hit ->
                                FtsHitRow(
                                    hit = hit,
                                    query = state.searchQuery,
                                    onClick = {
                                        keyboard?.hide()
                                        onOpenSearchHit(hit)
                                    },
                                )
                            }
                        }

                        if (chatsMatches.isEmpty() && ftsMatches.isEmpty() && state.searchQuery.isNotBlank()) {
                            item(key = "search_empty") {
                                EmptyStateBox("Ничего не найдено")
                            }
                        }
                    }
                }

                state.showArchive -> {
                    val archived = state.archivedChats
                    if (archived.isEmpty()) {
                        EmptyStateBox("Архив пуст")
                    } else {
                        LazyColumn(
                            state = archiveState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = listTopPadding,
                                bottom = bottomContentPadding + navBarBottom,
                            ),
                        ) {
                            items(
                                items = archived,
                                key = { "arch_${it.id}" },
                                contentType = { "dialog_row" },
                            ) { chat ->
                                val isPinned = state.pinnedChatIdSet.contains(chat.id)
                                val isSelected = state.selectedChatIds.contains(chat.id)
                                val isMuted = chat.isMuted
                                SwipeableDialogRow(
                                    isPinned = isPinned,
                                    isArchived = true,
                                    enabled = state.selectedChatIds.isEmpty(),
                                    onTogglePin = { viewModel.togglePinChat(chat.id) },
                                    onToggleArchive = { triggerArchiveWithUndo(chat, false) },
                                ) {
                                    TelegramDialogRow(
                                        chat = chat,
                                        threeLines = state.settings.dialogThreeLines,
                                        isPinned = isPinned,
                                        isSelected = isSelected,
                                        isMuted = isMuted,
                                        draftText = state.draftsByChatId[chat.id],
                                        onClick = {
                                            if (state.selectedChatIds.isNotEmpty()) {
                                                viewModel.toggleChatSelection(chat.id)
                                            } else {
                                                onOpenChat(chat.id)
                                            }
                                        },
                                        onRowLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleChatSelection(chat.id)
                                        },
                                        onAvatarLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (state.selectedChatIds.isNotEmpty()) {
                                                viewModel.toggleChatSelection(chat.id)
                                            } else {
                                                viewModel.openHoldPreview(chat)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.refreshing,
                        onRefresh = viewModel::refreshChats,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(nestedScrollConnection),
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            key = { index -> state.tabs.getOrNull(index)?.id ?: "all" },
                            beyondViewportPageCount = 0,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            val tab = state.tabs.getOrNull(page)
                            val chats = tab?.let { state.chatsByTab[it.id] }.orEmpty()
                            val showArchiveEntry = tab?.id in dev.maxgram.app.core.rust.ALL_FOLDER_IDS && state.archivedChats.isNotEmpty()
                            val pageListState = remember(tab?.id ?: "page_$page") {
                                listStateFor(tab?.id ?: "page_$page")
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        // Read pager offset strictly inside layer phase (0 page recompositions on swipe)
                                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                                        val absOffset = kotlin.math.abs(pageOffset).coerceIn(0f, 1f)
                                        alpha = 1f - 0.14f * absOffset
                                        val s = 1f - 0.018f * absOffset
                                        scaleX = s
                                        scaleY = s
                                    },
                            ) {
                                if (chats.isEmpty() && !showArchiveEntry) {
                                    EmptyStateBox(
                                        if (state.connectionState is ConnectionStateDto.Connecting) {
                                            "Загрузка чатов…"
                                        } else {
                                            "В этой вкладке пока пусто"
                                        },
                                    )
                                } else {
                                    LazyColumn(
                                        state = pageListState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(
                                            top = listTopPadding,
                                            bottom = bottomContentPadding + navBarBottom,
                                        ),
                                    ) {
                                        if (showArchiveEntry) {
                                            val archiveVisible = !state.settings.archiveHiddenInList || archiveRevealPx > 4f
                                            if (archiveVisible) {
                                                item(key = "archive_row", contentType = "archive_row") {
                                                    val revealFrac = if (state.settings.archiveHiddenInList) {
                                                        (archiveRevealPx / archiveRevealThresholdPx).coerceIn(0f, 1f)
                                                    } else {
                                                        1f
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .graphicsLayer {
                                                                alpha = revealFrac
                                                                scaleY = 0.7f + 0.3f * revealFrac
                                                            },
                                                    ) {
                                                        ArchiveSummaryRow(
                                                            archivedChats = state.archivedChats,
                                                            onClick = { viewModel.setShowArchive(true) },
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        items(
                                            items = chats,
                                            key = { it.id },
                                            contentType = { "dialog_row" },
                                        ) { chat ->
                                            val isPinned = state.pinnedChatIdSet.contains(chat.id)
                                            val isSelected = state.selectedChatIds.contains(chat.id)
                                            val isMuted = chat.isMuted
                                            SwipeableDialogRow(
                                                isPinned = isPinned,
                                                isArchived = false,
                                                enabled = state.selectedChatIds.isEmpty(),
                                                onTogglePin = { viewModel.togglePinChat(chat.id) },
                                                onToggleArchive = { triggerArchiveWithUndo(chat, true) },
                                            ) {
                                                TelegramDialogRow(
                                                    chat = chat,
                                                    threeLines = state.settings.dialogThreeLines,
                                                    isPinned = isPinned,
                                                    isSelected = isSelected,
                                                    isMuted = isMuted,
                                                    draftText = state.draftsByChatId[chat.id],
                                                    onClick = {
                                                        if (state.selectedChatIds.isNotEmpty()) {
                                                            viewModel.toggleChatSelection(chat.id)
                                                        } else {
                                                            onOpenChat(chat.id)
                                                        }
                                                    },
                                                    onRowLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        viewModel.toggleChatSelection(chat.id)
                                                    },
                                                    onAvatarLongClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        if (state.selectedChatIds.isNotEmpty()) {
                                                            viewModel.toggleChatSelection(chat.id)
                                                        } else {
                                                            viewModel.openHoldPreview(chat)
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // LAYER 1: Bottom gradient fade scrim under floating MainTabs capsule (matching TG FadeView)
        if (!state.searchActive) {
            BottomFadeScrim(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(MaxDimens.mainTabsTotalHeight + navBarBottom + 36.dp),
            )
        }

        // LAYER 2: Floating / collapsing top header overlay (ActionBar + Search Pill + Glass Tabs Capsule)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0.0f to colors.listBackground,
                        0.72f to colors.listBackground,
                        0.90f to colors.listBackground.copy(
                            alpha = if (
                                state.searchActive || state.showArchive || state.selectedChatIds.isNotEmpty()
                            ) {
                                1f
                            } else {
                                0.85f
                            },
                        ),
                        1.0f to colors.listBackground.copy(
                            alpha = if (
                                state.searchActive || state.showArchive || state.selectedChatIds.isNotEmpty()
                            ) {
                                1f
                            } else {
                                0f
                            },
                        ),
                    ),
                )
                .statusBarsPadding(),
        ) {
            when {
                // Contextual multi-select ActionMode bar
                state.selectedChatIds.isNotEmpty() -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MaxDimens.actionBarHeight)
                            .background(colors.listBackground)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = viewModel::clearSelection) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Отменить выделение",
                                tint = colors.primaryText,
                            )
                        }
                        Text(
                            text = "${state.selectedChatIds.size}",
                            color = colors.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        val editable = state.tabs.filter {
                            it.isServerFolder && it.id !in dev.maxgram.app.core.rust.ALL_FOLDER_IDS
                        }
                        if (editable.isNotEmpty()) {
                            SelectionFolders(editable, viewModel)
                        }
                        IconButton(onClick = viewModel::pinSelected) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (state.pinnedChatIdSet.containsAll(state.selectedChatIds)) {
                                    "Открепить"
                                } else {
                                    "Закрепить"
                                },
                                tint = colors.primaryText,
                            )
                        }
                        IconButton(onClick = viewModel::muteSelected) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = "Без звука",
                                tint = colors.primaryText,
                            )
                        }
                        IconButton(onClick = viewModel::markSelectedRead) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = "Прочитано",
                                tint = colors.primaryText,
                            )
                        }
                        IconButton(onClick = {
                            val ids = state.selectedChatIds
                            val archive = !state.showArchive
                            val changed = if (archive) ids - state.settings.archivedChatIds else ids
                            archiveWithUndo(changed, archive, "Чатов: ${changed.size}")
                        }) {
                            Icon(
                                imageVector = if (state.showArchive) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = if (state.showArchive) "Из архива" else "В архив",
                                tint = colors.primaryText,
                            )
                        }
                    }
                    TelegramHairlineDivider(color = colors.divider)
                }

                // Search active mode matching hi_02_5.png (pill at top with `×`, glass filter capsule below)
                state.searchActive -> {
                    val searchFocus = remember { FocusRequester() }
                    LaunchedEffect(searchFocus) {
                        searchFocus.requestFocus()
                        keyboard?.show()
                    }
                    Spacer(Modifier.height(6.dp))
                    SearchFieldPill(
                        query = state.searchQuery,
                        onQueryChange = viewModel::onSearchQueryChanged,
                        onClose = closeSearch,
                        focusRequester = searchFocus,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaxDimens.searchFieldMarginH),
                    )
                    Spacer(Modifier.height(6.dp))
                    val searchChips = remember {
                        listOf(
                            SearchFilter.ALL to "Все",
                            SearchFilter.CHATS to "Чаты",
                            SearchFilter.MESSAGES to "Сообщения",
                            SearchFilter.UNREAD to "Непрочитанные",
                        )
                    }
                    val searchTabEntries = remember(searchChips) {
                        searchChips.map { (filter, label) ->
                            SlidingTabEntry(id = filter.name, title = label)
                        }
                    }
                    val selectedSearchIdx = searchChips.indexOfFirst { it.first == state.searchFilter }.coerceAtLeast(0)
                    val animatedSearchPos by animateFloatAsState(
                        targetValue = selectedSearchIdx.toFloat(),
                        animationSpec = tween(280, easing = MaxMotion.EaseOutQuintEasing),
                        label = "search_tab_pill_pos",
                    )
                    GlassTabsCapsule(
                        backdrop = localBackdrop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MaxDimens.filterTabsMarginH),
                    ) {
                        SlidingFilterTabsRow(
                            tabs = searchTabEntries,
                            selectedIndex = selectedSearchIdx,
                            positionProvider = { animatedSearchPos },
                            onTabClick = { idx ->
                                searchChips.getOrNull(idx)?.let { viewModel.onSearchFilterSelected(it.first) }
                            },
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }

                // Archive sub-view top bar
                state.showArchive -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MaxDimens.actionBarHeight)
                            .background(colors.listBackground)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { viewModel.setShowArchive(false) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = colors.primaryText,
                            )
                        }
                        Text(
                            text = "Архив",
                            color = colors.primaryText,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    TelegramHairlineDivider(color = colors.divider)
                }

                // Main Telegram 13.4.6 header: Title + conditional Search icon + `⋮`, collapsing search pill, glass tabs capsule
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(MaxDimens.actionBarHeight)
                            .padding(start = 18.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.connectionState is ConnectionStateDto.Connected) {
                                "MaxGram"
                            } else {
                                connectionStatusTitle(state.connectionState)
                            },
                            color = colors.primaryText,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        // Search icon appears smoothly ONLY after the search pill collapses on scroll
                        if (searchButtonProgress > 0.01f) {
                            IconButton(
                                onClick = { viewModel.setSearchActive(true) },
                                modifier = Modifier.graphicsLayer {
                                    alpha = searchButtonProgress
                                    val s = 0.72f + 0.28f * searchButtonProgress
                                    scaleX = s
                                    scaleY = s
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Поиск",
                                    tint = colors.primaryText,
                                )
                            }
                        }

                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Меню",
                                    tint = colors.primaryText,
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = colors.surfaceBar,
                            ) {
                                if (savedChat != null) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Bookmark,
                                                contentDescription = null,
                                                tint = colors.accent,
                                            )
                                        },
                                        text = { Text("Избранное", color = colors.primaryText) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenChat(savedChat.id)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.VisibilityOff,
                                            contentDescription = null,
                                            tint = if (state.settings.ghost.globalEnabled) colors.accent else colors.iconTint,
                                        )
                                    },
                                    text = {
                                        Text(
                                            if (state.settings.ghost.globalEnabled) "Призрак: вкл" else "Призрак: выкл",
                                            color = colors.primaryText,
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.toggleGlobalGhost()
                                    },
                                )
                                if (state.archivedChats.isNotEmpty()) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                Icons.Rounded.Archive,
                                                contentDescription = null,
                                                tint = colors.iconTint
                                            )
                                        },
                                        text = {
                                            Text(
                                                "Архив (${state.archivedChats.size})",
                                                color = colors.primaryText
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            viewModel.setShowArchive(true)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.iconTint)
                                    },
                                    text = { Text("Папки и вкладки", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showCategoriesSheet = true
                                    },
                                )
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = colors.iconTint)
                                    },
                                    text = { Text("Обновить", color = colors.primaryText) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.refreshChats()
                                    },
                                )
                                if (BuildConfig.DEBUG) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Code, contentDescription = null, tint = colors.iconTint)
                                        },
                                        text = { Text("DevTools", color = colors.primaryText) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onOpenDevTools()
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Smoothly collapsing Search Pill + Pinned Glass Tabs Capsule (Layout avoids reallocating LazyColumn padding)
                    Layout(
                        modifier = Modifier.fillMaxWidth(),
                        content = {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = MaxDimens.searchFieldMarginH)
                                    .graphicsLayer {
                                        val p = (searchCollapsePx / searchFieldHeightPx).coerceIn(0f, 1f)
                                        alpha = (1f - p).coerceIn(0f, 1f)
                                        translationY = -searchCollapsePx * 0.45f
                                    },
                            ) {
                                FakeSearchFieldPill(
                                    onClick = { viewModel.setSearchActive(true) },
                                    enabled = searchPillEnabled,
                                )
                            }

                            if (expandedTabsVisible) {
                                val folderTabEntries = remember(state.tabs) {
                                    state.tabs.map {
                                        SlidingTabEntry(
                                            id = it.id,
                                            title = it.title,
                                            badgeCount = it.badgeCount,
                                            allUnreadMuted = it.allUnreadMuted,
                                        )
                                    }
                                }
                                GlassTabsCapsule(
                                    backdrop = localBackdrop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = MaxDimens.filterTabsMarginH),
                                ) {
                                    SlidingFilterTabsRow(
                                        tabs = folderTabEntries,
                                        selectedIndex = pagerState.currentPage.coerceIn(
                                            0,
                                            (folderTabEntries.size - 1).coerceAtLeast(0)
                                        ),
                                        positionProvider = {
                                            pagerState.currentPage + pagerState.currentPageOffsetFraction
                                        },
                                        onTabClick = { index ->
                                            val tabId = state.tabs.getOrNull(index)?.id
                                            if (pagerState.currentPage == index && tabId != null) {
                                                scope.launch { listStateFor(tabId).animateScrollToItem(0) }
                                            } else {
                                                scope.launch {
                                                    pagerState.animateScrollToPage(
                                                        page = index,
                                                        animationSpec = tween(
                                                            durationMillis = MaxMotion.MainTabSwitchDurationMs,
                                                            easing = MaxMotion.EaseOutQuintEasing,
                                                        ),
                                                    )
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        },
                    ) { measurables, constraints ->
                        val searchPlaceable = measurables[0].measure(constraints)
                        val tabsPlaceable = measurables.getOrNull(1)?.measure(constraints)
                        val p = (searchCollapsePx / searchFieldHeightPx).coerceIn(0f, 1f)
                        val visibleSearchH = (searchPlaceable.height * (1f - p)).roundToInt()
                        val gapPx = if (tabsPlaceable != null) 4.dp.roundToPx() else 0
                        val totalH = visibleSearchH + gapPx + (tabsPlaceable?.height ?: 0)
                        layout(constraints.maxWidth, totalH) {
                            if (visibleSearchH > 0) {
                                searchPlaceable.placeRelative(0, 0)
                            }
                            tabsPlaceable?.placeRelative(0, visibleSearchH + gapPx)
                        }
                    }

                    // Sync error banner (kept visible below glass tabs when offline/error)
                    state.syncError?.let { err ->
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.destructiveText.copy(alpha = 0.16f))
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = err,
                                color = colors.destructiveText,
                                fontSize = 12.5.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::retrySync) {
                                Text("Повторить", color = colors.accent, fontSize = 12.5.sp)
                            }
                            IconButton(
                                onClick = viewModel::dismissSyncError,
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Скрыть",
                                    tint = colors.destructiveText,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }

        // Snackbar host positioned above floating tabs capsule
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomContentPadding + navBarBottom),
        )

        // Show only actions backed by an available route.
        if (fabProgress > 0.01f) {
            val baseBottomPadding = MaxDimens.mainTabsTotalHeight + MaxDimens.fabBottomMargin + navBarBottom
            val mainTranslateY = with(density) { 40.dp.toPx() * (1f - fabProgress) }
            val fabScale = 0.4f + 0.6f * fabProgress

            // Primary circular blue compose '+' FAB (48 dp)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = MaxDimens.fabEndMargin, bottom = baseBottomPadding)
                    .size(MaxDimens.fabSize)
                    .graphicsLayer {
                        alpha = fabProgress
                        scaleX = fabScale
                        scaleY = fabScale
                        translationY = mainTranslateY
                    }
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.28f),
                        spotColor = Color.Black.copy(alpha = 0.28f),
                    )
                    .clip(CircleShape)
                    .background(colors.fabPrimary)
                    .clickable(
                        role = Role.Button,
                        onClick = onCompose,
                    )
                    .semantics { contentDescription = "Новое сообщение" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MaxIcons.ChatComposePlus,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }

    if (showCategoriesSheet) {
        CategoriesManagementSheet(
            state = state,
            viewModel = viewModel,
            onDismiss = { showCategoriesSheet = false },
        )
    }

    state.previewChat?.let { previewChat ->
        val isPinned = state.pinnedChatIdSet.contains(previewChat.id)
        val isMuted = previewChat.isMuted
        val isArchived = state.settings.archivedChatIds.contains(previewChat.id)
        ChatHoldPreviewOverlay(
            chat = previewChat,
            messages = state.previewMessages,
            isLoading = state.isPreviewLoading,
            isRefreshing = state.isPreviewRefreshing,
            errorMessage = state.previewError,
            isPinned = isPinned,
            isMuted = isMuted,
            isArchived = isArchived,
            onDismiss = viewModel::dismissHoldPreview,
            onRetry = viewModel::retryHoldPreview,
            onOpen = {
                viewModel.dismissHoldPreview()
                onOpenChat(previewChat.id)
            },
            onTogglePin = {
                viewModel.togglePinChat(previewChat.id)
                viewModel.dismissHoldPreview()
            },
            onToggleMute = {
                viewModel.toggleMuteChat(previewChat.id)
                viewModel.dismissHoldPreview()
            },
            onMarkRead = {
                viewModel.markChatRead(previewChat)
                viewModel.dismissHoldPreview()
            },
            onToggleArchive = {
                triggerArchiveWithUndo(previewChat, !isArchived)
                viewModel.dismissHoldPreview()
            },
            onSelect = {
                viewModel.toggleChatSelection(previewChat.id)
                viewModel.dismissHoldPreview()
            },
            onDelete = { forAll ->
                viewModel.dismissHoldPreview()
                viewModel.deleteChat(previewChat, forAll = forAll) { err ->
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = err,
                            duration = SnackbarDuration.Short,
                        )
                    }
                }
            },
        )
    }
}

/**
 * Collapsing pill search bar matching `FragmentSearchField` (`48 dp` container, `4 dp` padding, `20 dp` radius).
 */
@Composable
private fun SelectionFolders(folders: List<ChatTabItem>, viewModel: ChatListViewModel) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.Folder, contentDescription = "Изменить папки")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            folders.forEach { folder ->
                DropdownMenuItem(
                    text = { Text("Добавить в «${folder.title}»") },
                    onClick = {
                        expanded = false
                        viewModel.changeFolderMembership(folder.id, true)
                    },
                )
                DropdownMenuItem(
                    text = { Text("Убрать из «${folder.title}»") },
                    onClick = {
                        expanded = false
                        viewModel.changeFolderMembership(folder.id, false)
                    },
                )
            }
        }
    }
}

@Composable
private fun FakeSearchFieldPill(
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(MaxDimens.searchFieldHeight)
            .padding(vertical = MaxDimens.searchFieldInnerPadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(MaxDimens.searchPillRadius))
                .background(colors.searchFieldBackground)
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.primaryText.copy(alpha = 0.56f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Поиск чатов",
                color = colors.primaryText.copy(alpha = 0.48f),
                fontSize = 15.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SearchFieldPill(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = LocalMaxColors.current
    Box(
        modifier = modifier
            .height(MaxDimens.searchFieldHeight)
            .padding(vertical = MaxDimens.searchFieldInnerPadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(MaxDimens.searchPillRadius))
                .background(colors.searchFieldBackground)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = colors.primaryText.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = "Поиск чатов",
                        color = colors.primaryText.copy(alpha = 0.5f),
                        fontSize = 15.sp,
                        maxLines = 1,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(colors.accent),
                    textStyle = TextStyle(
                        color = colors.primaryText,
                        fontSize = 15.sp,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = if (query.isNotEmpty()) "Очистить" else "Закрыть поиск",
                tint = colors.primaryText.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(20.dp)
                    .clickable {
                        if (query.isNotEmpty()) {
                            onQueryChange("")
                        } else {
                            onClose()
                        }
                    },
            )
        }
    }
}

/**
 * Rounded Liquid Glass capsule wrapping `FilterTabsView` / `SearchTabsAndFiltersLayout` (`50 dp`, `radius = 18 dp`).
 */
@Composable
private fun GlassTabsCapsule(
    backdrop: GlassBackdropState?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = LocalMaxColors.current
    LiquidGlassSurface(
        shape = RoundedCornerShape(MaxDimens.filterTabsCapsuleRadius),
        surfaceColor = colors.glassPanelSurface,
        borderTopColor = colors.glassPanelBorderTop,
        borderBottomColor = colors.glassPanelBorderBottom,
        shadowColor = colors.glassPanelShadow,
        cornerRadius = MaxDimens.filterTabsCapsuleRadius,
        shadowElevation = 1.75.dp,
        strokeWidth = MaxDimens.glassStrokeWidth,
        blurRadius = 12.dp,
        backdrop = backdrop,
        modifier = modifier.height(MaxDimens.filterTabsBarHeight),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = MaxDimens.filterTabsPaddingV),
            contentAlignment = Alignment.CenterStart,
        ) {
            content()
        }
    }
}

@Composable
private fun ArchiveSummaryRow(
    archivedChats: List<ChatDto>,
    onClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val unread = remember(archivedChats) { archivedChats.count { it.unreadCount > 0 } }
    val preview = remember(archivedChats) { archivedChats.take(4).joinToString(", ") { it.title } }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MaxDimens.dialogTwoLineHeight)
            .clickable(onClick = onClick)
            .padding(start = MaxDimens.dialogAvatarStart, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(MaxDimens.dialogAvatarSizeTwoLine)
                .clip(CircleShape)
                .background(colors.swipeArchiveBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Archive,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(26.dp),
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Архив",
                color = colors.primaryText,
                fontSize = MaxTypographyTokens.dialogTitleTwoLine,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = preview,
                color = colors.secondaryText,
                fontSize = MaxTypographyTokens.dialogPreviewTwoLine,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (unread > 0) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = MaxDimens.dialogBadgeHeight)
                    .height(MaxDimens.dialogBadgeHeight)
                    .clip(RoundedCornerShape(MaxDimens.dialogBadgeCornerRadius))
                    .background(colors.mutedBadge)
                    .padding(horizontal = MaxDimens.dialogBadgeHorizontalPadding),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = unread.toString(),
                    color = Color.White,
                    fontSize = MaxTypographyTokens.dialogBadge,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoriesManagementSheet(
    state: ChatListUiState,
    viewModel: ChatListViewModel,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newTitle by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var mutedOnly by remember { mutableStateOf(false) }
    var selectedTypes by remember { mutableStateOf(setOf<String>()) }
    var saveOnServer by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Папки и вкладки",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = colors.primaryText,
            )

            val serverFolders = state.tabs.filter { it.isServerFolder }
            if (serverFolders.isNotEmpty()) {
                Text(
                    text = "Серверные папки MAX",
                    color = colors.sectionHeaderText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                serverFolders.forEachIndexed { idx, tab ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.listBackground)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tab.title,
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { viewModel.moveServerFolder(tab.id, moveUp = true) },
                            enabled = idx > 0,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "Выше",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = { viewModel.moveServerFolder(tab.id, moveUp = false) },
                            enabled = idx < serverFolders.lastIndex,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = "Ниже",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (tab.id != "all" && tab.id != "all.chat.folder" && tab.id != "0") {
                            IconButton(
                                onClick = { viewModel.deleteServerFolder(tab.id) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Удалить папку",
                                    tint = colors.destructiveText,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Быстрые локальные вкладки",
                color = colors.sectionHeaderText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PRESET_CUSTOM_TABS, key = { it.id }) { preset ->
                    val active = state.settings.customTabs.any { it.id == preset.id }
                    FilterChip(
                        selected = active,
                        onClick = { viewModel.togglePresetTab(preset) },
                        label = { Text(preset.title) },
                        leadingIcon = if (active) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else {
                            null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.tabPillSelectedBg,
                            selectedLabelColor = colors.tabPillSelectedText,
                        ),
                    )
                }
            }

            val customOnly = state.settings.customTabs.filter { ct -> PRESET_CUSTOM_TABS.none { it.id == ct.id } }
            if (customOnly.isNotEmpty()) {
                customOnly.forEach { tab ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.listBackground)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${tab.title} (локальная)",
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.removeCustomTab(tab.id) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Удалить",
                                tint = colors.destructiveText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            TelegramHairlineDivider()

            Text(
                text = "Создать новую",
                color = colors.sectionHeaderText,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                label = { Text("Название") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !saveOnServer,
                    onClick = { saveOnServer = false },
                    label = { Text("Локальная") },
                )
                FilterChip(
                    selected = saveOnServer,
                    onClick = { saveOnServer = true },
                    label = { Text("Серверная MAX") },
                )
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = unreadOnly,
                        onClick = { unreadOnly = !unreadOnly },
                        label = { Text("Непрочитанные") },
                    )
                }
                item {
                    FilterChip(
                        selected = mutedOnly,
                        onClick = { mutedOnly = !mutedOnly },
                        label = { Text("Без звука") },
                    )
                }
                items(listOf("DIALOG" to "Личные", "CHAT" to "Группы", "CHANNEL" to "Каналы")) { (type, label) ->
                    val sel = selectedTypes.contains(type)
                    FilterChip(
                        selected = sel,
                        onClick = {
                            selectedTypes = if (sel) selectedTypes - type else selectedTypes + type
                        },
                        label = { Text(label) },
                    )
                }
            }
            Button(
                onClick = {
                    if (saveOnServer) {
                        val filters = buildList {
                            if (unreadOnly) add(0)
                            if (selectedTypes.contains("CHANNEL")) add(2)
                            if (selectedTypes.contains("CHAT")) add(3)
                            if (selectedTypes.contains("DIALOG")) add(4)
                            if (mutedOnly) add(7)
                        }
                        viewModel.createServerFolder(newTitle, filters)
                    } else {
                        viewModel.addCustomTab(newTitle, unreadOnly, mutedOnly, selectedTypes)
                    }
                    newTitle = ""
                    unreadOnly = false
                    mutedOnly = false
                    selectedTypes = emptySet()
                },
                enabled = newTitle.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (saveOnServer) "Создать папку MAX" else "Добавить вкладку")
            }
        }
    }
}

@Composable
private fun FtsHitRow(
    hit: FtsSearchHitDto,
    query: String,
    onClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val zoneId = remember { ZoneId.systemDefault() }
    val timeLabel = remember(hit.timeMs, zoneId) { formatShortTime(hit.timeMs, zoneId) }

    val highlighted = remember(hit.snippet, query, colors.accent, colors.secondaryText) {
        val q = query.trim()
        buildAnnotatedString {
            val text = hit.snippet.replace('\n', ' ')
            val idx = if (q.isNotEmpty()) text.indexOf(q, ignoreCase = true) else -1
            if (idx >= 0) {
                withStyle(SpanStyle(color = colors.secondaryText)) {
                    append(text.substring(0, idx))
                }
                withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Medium)) {
                    append(text.substring(idx, idx + q.length))
                }
                withStyle(SpanStyle(color = colors.secondaryText)) {
                    append(text.substring(idx + q.length))
                }
            } else {
                withStyle(SpanStyle(color = colors.secondaryText)) {
                    append(text)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .drawBehind {
                drawLine(
                    color = colors.divider,
                    start = Offset(18.dp.toPx(), size.height - 0.5f),
                    end = Offset(size.width, size.height - 0.5f),
                    strokeWidth = 1f,
                )
            }
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = hit.chatTitle.ifBlank { "Чат #${hit.chatId}" },
                color = colors.primaryText,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (timeLabel.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                Text(text = timeLabel, color = colors.secondaryText, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = highlighted,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EmptyStateBox(text: String) {
    val colors = LocalMaxColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = colors.secondaryText,
            fontSize = 15.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun connectionStatusTitle(state: ConnectionStateDto): String = when (state) {
    is ConnectionStateDto.Connected -> "MaxGram"
    is ConnectionStateDto.Connecting -> "Соединение…"
    is ConnectionStateDto.Reconnecting -> "Переподключение…"
    is ConnectionStateDto.Disconnected -> "Ожидание сети…"
}

private val HIT_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm")
private val HIT_DATE_FMT = DateTimeFormatter.ofPattern("dd.MM")

private fun formatShortTime(timeMs: Long, zoneId: ZoneId): String {
    if (timeMs <= 0L) return ""
    val dt = Instant.ofEpochMilli(timeMs).atZone(zoneId)
    return if (dt.toLocalDate() == LocalDate.now(zoneId)) dt.format(HIT_TIME_FMT) else dt.format(HIT_DATE_FMT)
}
