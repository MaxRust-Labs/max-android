package dev.maxgram.app.feature.chatlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.maxgram.app.core.rust.uniffi.ChatDto
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.FtsSearchHitDto
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxMotion
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatListScreen(
    viewModel: ChatListViewModel,
    onOpenChat: (Long) -> Unit,
    onOpenSearchHit: (FtsSearchHitDto) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDevTools: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = LocalMaxColors.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { state.tabs.size.coerceAtLeast(1) })
    var showCategoriesSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.tabs.size) {
        val last = (state.tabs.size - 1).coerceAtLeast(0)
        if (pagerState.currentPage > last) {
            pagerState.scrollToPage(last)
        }
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch: () -> Unit = {
        keyboard?.hide()
        viewModel.setSearchActive(false)
    }
    BackHandler(enabled = state.searchActive && drawerState.isClosed, onBack = closeSearch)

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = colors.surfaceBar,
                drawerContentColor = colors.primaryText,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.outgoingBubble.copy(alpha = 0.55f))
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                ) {
                    MaxAvatar(
                        title = state.myDisplayName,
                        avatarUrl = state.myAvatarUrl,
                        id = state.myUserId,
                        size = 58.dp,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = state.myDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText,
                    )
                    Text(
                        text = buildString {
                            append("ID ${state.myUserId}")
                            state.pingMs?.let { append(" · ${it}ms") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }

                Spacer(Modifier.height(8.dp))

                DrawerSwitchRow(
                    icon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                    label = "Режим призрака",
                    checked = state.settings.ghost.globalEnabled,
                    onCheckedChange = { viewModel.toggleGlobalGhost() },
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
                    label = { Text("Тема: ${state.settings.theme.label}") },
                    selected = false,
                    onClick = { viewModel.cycleTheme() },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent,
                        unselectedTextColor = colors.primaryText,
                        unselectedIconColor = colors.secondaryText,
                    ),
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                    label = {
                        Text(
                            if (state.settings.proxyUrl.isBlank()) "Прокси: выкл"
                            else "Прокси: активен",
                        )
                    },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent,
                        unselectedTextColor = colors.primaryText,
                        unselectedIconColor = colors.secondaryText,
                    ),
                )

                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null) },
                    label = { Text("Избранное") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenChat(0L)
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent,
                        unselectedTextColor = colors.primaryText,
                        unselectedIconColor = colors.accent,
                    ),
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text("Настройки") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenSettings()
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent,
                        unselectedTextColor = colors.primaryText,
                        unselectedIconColor = colors.secondaryText,
                    ),
                )

                NavigationDrawerItem(
                    icon = { Icon(Icons.Rounded.Code, contentDescription = null) },
                    label = { Text("DevTools / Инспектор") },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onOpenDevTools()
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent,
                        unselectedTextColor = colors.primaryText,
                        unselectedIconColor = colors.secondaryText,
                    ),
                )
            }
        },
    ) {
        Scaffold(
            containerColor = colors.chatBackground,
            topBar = {
                Surface(
                    color = colors.surfaceBar.copy(alpha = 0.94f),
                    tonalElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        if (state.searchActive) {
                            val searchFocus = remember { FocusRequester() }
                            LaunchedEffect(searchFocus) {
                                searchFocus.requestFocus()
                                keyboard?.show()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = closeSearch) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Назад",
                                        tint = colors.primaryText,
                                    )
                                }
                                TextField(
                                    value = state.searchQuery,
                                    onValueChange = viewModel::onSearchQueryChanged,
                                    placeholder = { Text("Поиск чатов и сообщений (FTS5)...") },
                                    singleLine = true,
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                        focusedTextColor = colors.primaryText,
                                        unfocusedTextColor = colors.primaryText,
                                    ),
                                    modifier = Modifier.weight(1f).focusRequester(searchFocus),
                                )
                                if (state.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Очистить",
                                            tint = colors.secondaryText,
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(
                                        Icons.Rounded.Menu,
                                        contentDescription = "Меню",
                                        tint = colors.primaryText,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "MaxGram",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primaryText,
                                    )
                                    ConnectionSubtitle(
                                        state = state.connectionState,
                                        pingMs = state.pingMs,
                                    )
                                }
                                IconButton(onClick = viewModel::toggleGlobalGhost) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Режим призрака",
                                        tint = if (state.settings.ghost.globalEnabled) colors.accent else colors.secondaryText,
                                    )
                                }
                                IconButton(onClick = viewModel::refreshChats) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Обновить",
                                        tint = colors.secondaryText,
                                    )
                                }
                                IconButton(onClick = { viewModel.setSearchActive(true) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = "Поиск",
                                        tint = colors.primaryText,
                                    )
                                }
                            }
                        }

                        if (!state.searchActive && state.tabs.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                PrimaryScrollableTabRow(
                                    selectedTabIndex = pagerState.currentPage.coerceAtMost(state.tabs.lastIndex),
                                    containerColor = Color.Transparent,
                                    contentColor = colors.accent,
                                    edgePadding = 12.dp,
                                    divider = { HorizontalDivider(color = colors.divider) },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    state.tabs.forEachIndexed { index, tab ->
                                        val selected = pagerState.currentPage == index
                                        Tab(
                                            selected = selected,
                                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                                            text = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text(
                                                        text = tab.title,
                                                        color = if (selected) colors.accent else colors.secondaryText,
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    )
                                                    if (tab.badgeCount > 0) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(10.dp))
                                                                .background(
                                                                    if (selected) colors.accent else colors.mutedBadge,
                                                                )
                                                                .padding(horizontal = 6.dp, vertical = 1.dp),
                                                        ) {
                                                            Text(
                                                                text = tab.badgeCount.toString(),
                                                                color = if (selected) colors.onAccent else Color.White,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                            )
                                                        }
                                                    }
                                                }
                                            },
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showCategoriesSheet = true },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Добавить категорию",
                                        tint = colors.secondaryText,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        state.syncError?.let { err ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.antiDeleteBorder.copy(alpha = 0.14f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.antiDeleteBorder,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = viewModel::retrySync) {
                                    Text("Повторить")
                                }
                                IconButton(
                                    onClick = viewModel::dismissSyncError,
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
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { onOpenChat(0L) },
                    containerColor = colors.accent,
                    contentColor = colors.onAccent,
                    modifier = Modifier.navigationBarsPadding(),
                ) {
                    Icon(Icons.Rounded.Bookmark, contentDescription = "Избранное")
                }
            },
        ) { innerPadding ->
            if (state.searchActive && state.searchQuery.isNotBlank()) {
                val matchedChats = state.chatsByTab["all"].orEmpty()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    if (matchedChats.isNotEmpty()) {
                        item {
                            SectionHeader("Чаты (${matchedChats.size})")
                        }
                        items(
                            items = matchedChats,
                            key = { "chat_${it.id}" },
                            contentType = { "search_chat" },
                        ) { chat ->
                            ChatRow(
                                chat = chat,
                                onClick = { onOpenChat(chat.id) },
                                onAvatarLongClick = { viewModel.openHoldPreview(chat) },
                            )
                        }
                    }
                    if (state.ftsHits.isNotEmpty()) {
                        item {
                            SectionHeader("Сообщения в локальном FTS5 (${state.ftsHits.size})")
                        }
                        items(
                            items = state.ftsHits,
                            key = { "fts_${it.chatId}_${it.messageId}" },
                            contentType = { "search_fts" },
                        ) { hit ->
                            FtsHitRow(hit = hit, onClick = { onOpenSearchHit(hit) })
                        }
                    }
                    if (matchedChats.isEmpty() && state.ftsHits.isEmpty()) {
                        item {
                            EmptyStateBox("Ничего не найдено")
                        }
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) { pageIndex ->
                    val tabId = state.tabs.getOrNull(pageIndex)?.id ?: "all"
                    val chats = state.chatsByTab[tabId].orEmpty()
                    if (chats.isEmpty()) {
                        EmptyStateBox("Чатов пока нет")
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 88.dp),
                        ) {
                            items(
                                items = chats,
                                key = { it.id },
                                contentType = { "dialog_row" },
                            ) { chat ->
                                TelegramDialogRow(
                                    chat = chat,
                                    modifier = Modifier.animateItem(
                                        placementSpec = tween(
                                            durationMillis = MaxMotion.DialogItemDurationMs,
                                            easing = MaxMotion.EaseOutEasing,
                                        ),
                                    ),
                                    onClick = { onOpenChat(chat.id) },
                                    onAvatarLongClick = { viewModel.openHoldPreview(chat) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    state.previewChat?.let { previewChat ->
        AlertDialog(
            onDismissRequest = viewModel::dismissHoldPreview,
            containerColor = colors.surfaceBar,
            titleContentColor = colors.primaryText,
            textContentColor = colors.primaryText,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MaxAvatar(
                        title = previewChat.title,
                        avatarUrl = previewChat.avatarUrl,
                        id = previewChat.id,
                        size = 38.dp,
                        isOnline = previewChat.isOnline,
                        isSavedMessages = previewChat.isSavedMessages,
                    )
                    Column {
                        Text(previewChat.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "👻 Предпросмотр без прочтения",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent,
                        )
                    }
                }
            },
            text = {
                if (state.isPreviewLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = colors.accent)
                    }
                } else if (state.previewMessages.isEmpty()) {
                    Text("История пока не загружена", color = colors.secondaryText)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.previewMessages.takeLast(8).forEach { m ->
                            val body = m.decryptedText
                                ?: m.text.takeIf { it.isNotBlank() }
                                ?: m.attaches.firstOrNull()?.badge
                                ?: "[Вложение]"
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (m.isOutgoing) colors.outgoingBubble else colors.incomingBubble,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = m.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                )
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.primaryText,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissHoldPreview()
                        onOpenChat(previewChat.id)
                    },
                ) {
                    Text("Открыть чат")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissHoldPreview) {
                    Text("Закрыть")
                }
            },
        )
    }

    if (showCategoriesSheet) {
        CategoriesManagementSheet(
            tabs = state.tabs,
            customTabs = state.settings.customTabs,
            onTogglePreset = { preset -> viewModel.togglePresetTab(preset) },
            onAddCustom = { title, unreadOnly, mutedOnly, types ->
                viewModel.addCustomTab(title, unreadOnly, mutedOnly, types)
            },
            onRemoveCustom = { id -> viewModel.removeCustomTab(id) },
            onDismiss = { showCategoriesSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoriesManagementSheet(
    tabs: List<ChatTabItem>,
    customTabs: List<dev.maxgram.app.core.prefs.CustomChatTab>,
    onTogglePreset: (dev.maxgram.app.core.prefs.CustomChatTab) -> Unit,
    onAddCustom: (title: String, unreadOnly: Boolean, mutedOnly: Boolean, types: Set<String>) -> Unit,
    onRemoveCustom: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMaxColors.current
    var newTitle by remember { mutableStateOf("") }
    var unreadOnly by remember { mutableStateOf(false) }
    var mutedOnly by remember { mutableStateOf(false) }
    var includeDialogs by remember { mutableStateOf(false) }
    var includeGroups by remember { mutableStateOf(false) }
    var includeChannels by remember { mutableStateOf(false) }

    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceBar,
        contentColor = colors.primaryText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Категории и вкладки",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primaryText,
            )
            Text(
                text = "Папки от MAX отображаются по умолчанию. Вы можете добавить свои вкладки ниже.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
            )

            val serverTabs = tabs.filter { it.isServerFolder || (!it.isCustom && it.id == "all") }
            if (serverTabs.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    serverTabs.take(4).forEach { tab ->
                        FilterChip(
                            selected = true,
                            onClick = {},
                            enabled = false,
                            label = { Text("${tab.title} · MAX", maxLines = 1) },
                        )
                    }
                }
            }

            Text(
                text = "Быстрые вкладки",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PRESET_CUSTOM_TABS.chunked(3).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val enabled = customTabs.any { it.id == preset.id }
                            FilterChip(
                                selected = enabled,
                                onClick = { onTogglePreset(preset) },
                                label = { Text(preset.title, maxLines = 1) },
                            )
                        }
                    }
                }
            }

            val manualTabs = customTabs.filterNot { ct -> PRESET_CUSTOM_TABS.any { it.id == ct.id } }
            if (manualTabs.isNotEmpty()) {
                HorizontalDivider(color = colors.divider)
                Text(
                    text = "Мои категории",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.accent,
                )
                manualTabs.forEach { tab ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = tab.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primaryText,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { onRemoveCustom(tab.id) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить",
                                tint = colors.antiDeleteBorder,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.divider)
            Text(
                text = "Создать свою вкладку",
                style = MaterialTheme.typography.labelLarge,
                color = colors.accent,
            )
            OutlinedTextField(
                value = newTitle,
                onValueChange = { newTitle = it },
                placeholder = { Text("Название (например, Работа)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = includeDialogs,
                    onClick = { includeDialogs = !includeDialogs },
                    label = { Text("Личные") },
                )
                FilterChip(
                    selected = includeGroups,
                    onClick = { includeGroups = !includeGroups },
                    label = { Text("Группы") },
                )
                FilterChip(
                    selected = includeChannels,
                    onClick = { includeChannels = !includeChannels },
                    label = { Text("Каналы") },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = unreadOnly,
                    onClick = { unreadOnly = !unreadOnly },
                    label = { Text("Непрочитанные") },
                )
                FilterChip(
                    selected = mutedOnly,
                    onClick = { mutedOnly = !mutedOnly },
                    label = { Text("Без звука") },
                )
            }
            Button(
                onClick = {
                    val types = buildSet {
                        if (includeDialogs) add("DIALOG")
                        if (includeGroups) add("CHAT")
                        if (includeChannels) add("CHANNEL")
                    }
                    onAddCustom(newTitle, unreadOnly, mutedOnly, types)
                    newTitle = ""
                    unreadOnly = false
                    mutedOnly = false
                    includeDialogs = false
                    includeGroups = false
                    includeChannels = false
                },
                enabled = newTitle.trim().isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Добавить вкладку")
            }
        }
    }
}

@Composable
private fun ConnectionSubtitle(
    state: ConnectionStateDto,
    pingMs: Long?,
) {
    val colors = LocalMaxColors.current
    val (dotColor, label) = when (state) {
        is ConnectionStateDto.Connected -> {
            val pingSuffix = pingMs?.let { " · ${it}ms" } ?: ""
            colors.onlineDot to "В сети$pingSuffix"
        }
        is ConnectionStateDto.Connecting -> colors.accent to "Подключение..."
        is ConnectionStateDto.Reconnecting -> Color(0xFFFBBF24) to "Переподключение..."
        is ConnectionStateDto.Disconnected -> colors.antiDeleteBorder to "Нет сети"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.secondaryText,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatRow(
    chat: ChatDto,
    onClick: () -> Unit,
    onAvatarLongClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    val haptic = LocalHapticFeedback.current

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 74.dp)
                .background(
                    if (chat.unreadCount > 0 && !chat.isMuted) {
                        colors.accent.copy(alpha = 0.06f)
                    } else {
                        Color.Transparent
                    },
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAvatarLongClick()
                    },
                ),
            ) {
                MaxAvatar(
                    title = chat.title,
                    avatarUrl = chat.avatarUrl,
                    id = chat.id,
                    size = 52.dp,
                    isOnline = chat.isOnline,
                    isSavedMessages = chat.isSavedMessages,
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = chat.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (chat.unreadCount > 0) FontWeight.SemiBold else FontWeight.Medium,
                        color = colors.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (chat.isMuted) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                            contentDescription = "Без звука",
                            tint = colors.secondaryText,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    if (chat.lastMessageOutgoing) {
                        Icon(
                            imageVector = if (chat.lastMessageRead) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                            contentDescription = null,
                            tint = if (chat.lastMessageRead) colors.accent else colors.secondaryText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                    }
                    Text(
                        text = formatChatTime(chat.lastMessageTimeMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val previewText = when {
                        !chat.typingLabel.isNullOrBlank() -> chat.typingLabel!!
                        !chat.lastMessageSender.isNullOrBlank() ->
                            "${chat.lastMessageSender}: ${chat.lastMessagePreview}"
                        else -> chat.lastMessagePreview
                    }
                    Text(
                        text = previewText.ifBlank { chat.subtitle },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (!chat.typingLabel.isNullOrBlank()) colors.accent else colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (chat.unreadCount > 0) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (chat.isMuted) colors.mutedBadge else colors.unreadBadge)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = chat.unreadCount.toString(),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            color = colors.divider,
            modifier = Modifier.padding(start = 80.dp, end = 16.dp),
        )
    }
}

@Composable
private fun FtsHitRow(
    hit: FtsSearchHitDto,
    onClick: () -> Unit,
) {
    val colors = LocalMaxColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = hit.chatTitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.accent,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = formatChatTime(hit.timeMs),
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${hit.senderName}: ${hit.snippet.ifBlank { hit.text }}",
            style = MaterialTheme.typography.bodySmall,
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (hit.deletedRemotelyAt != null) {
            Text(
                text = "🗑️ сохранено Anti-Delete",
                style = MaterialTheme.typography.labelSmall,
                color = colors.antiDeleteBorder,
            )
        }
    }
    HorizontalDivider(color = colors.divider)
}

@Composable
private fun DrawerSwitchRow(
    icon: @Composable () -> Unit,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalMaxColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            color = colors.primaryText,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SectionHeader(text: String) {
    val colors = LocalMaxColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.accent,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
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
        Text(text = text, color = colors.secondaryText, style = MaterialTheme.typography.bodyLarge)
    }
}

private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM")

private fun formatChatTime(timeMs: Long): String {
    if (timeMs <= 0L) return ""
    val zone = ZoneId.systemDefault()
    val zdt = Instant.ofEpochMilli(timeMs).atZone(zone)
    return if (zdt.toLocalDate() == LocalDate.now(zone)) {
        TIME_FMT.format(zdt)
    } else {
        DATE_FMT.format(zdt)
    }
}
