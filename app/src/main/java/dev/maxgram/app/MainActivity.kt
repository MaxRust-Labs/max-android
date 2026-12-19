package dev.maxgram.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dev.maxgram.app.core.service.MaxForegroundService
import dev.maxgram.app.feature.auth.AuthScreen
import dev.maxgram.app.feature.auth.AuthViewModel
import dev.maxgram.app.feature.chat.ChatScreen
import dev.maxgram.app.feature.chat.ChatViewModel
import dev.maxgram.app.feature.chatlist.ChatListScreen
import dev.maxgram.app.feature.chatlist.ChatListViewModel
import dev.maxgram.app.feature.devtools.DevToolsScreen
import dev.maxgram.app.feature.devtools.SyntheticChatListShowcase
import dev.maxgram.app.feature.devtools.SyntheticChatScreenShowcase
import dev.maxgram.app.feature.settings.SettingsScreen
import dev.maxgram.app.ui.components.LocalGlassBackdrop
import dev.maxgram.app.ui.components.MaxAvatar
import dev.maxgram.app.ui.components.rememberGlassBackdropState
import dev.maxgram.app.ui.navigation.ChatDestination
import dev.maxgram.app.ui.navigation.RootTab
import dev.maxgram.app.ui.navigation.TelegramMainTabsBar
import dev.maxgram.app.ui.navigation.TelegramNavigationHost
import dev.maxgram.app.ui.theme.LocalMaxColors
import dev.maxgram.app.ui.theme.MaxDimens
import dev.maxgram.app.ui.theme.MaxGramTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingOpenChatId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        val app = application as MaxGramApplication
        setContent {
            val settings by app.repository.settings.collectAsStateWithLifecycle()
            val pendingChat by pendingOpenChatId.collectAsStateWithLifecycle()

            MaxGramTheme(preset = settings.theme) {
                MaxGramRootNav(
                    app = app,
                    pendingChatId = pendingChat,
                    onConsumedPendingChat = { pendingOpenChatId.value = null },
                    onStartForegroundService = { MaxForegroundService.start(this) },
                    onStopForegroundService = { MaxForegroundService.stop(this) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as MaxGramApplication).repository.setForeground(true)
    }

    override fun onPause() {
        val repo = (application as MaxGramApplication).repository
        Thread({
            repo.scrollMemory.persistAllDirty()
            repo.draftStore.flush()
        }, "maxgram-pause-flush").apply { isDaemon = true }.start()
        super.onPause()
    }

    override fun onStop() {
        (application as MaxGramApplication).repository.setForeground(false)
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val chatId = intent?.getLongExtra(EXTRA_CHAT_ID, -1L) ?: -1L
        if (chatId != -1L) {
            pendingOpenChatId.value = chatId
        }
    }

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
    }
}

@Composable
private fun MaxGramRootNav(
    app: MaxGramApplication,
    pendingChatId: Long?,
    onConsumedPendingChat: () -> Unit,
    onStartForegroundService: () -> Unit,
    onStopForegroundService: () -> Unit,
) {
    val navController = rememberNavController()
    val isLoggedIn by app.repository.isLoggedIn.collectAsStateWithLifecycle()
    val sessionExpired by app.repository.sessionExpired.collectAsStateWithLifecycle()
    var holdAuthNavigation by remember { mutableStateOf(false) }

    LaunchedEffect(isLoggedIn, holdAuthNavigation) {
        if (isLoggedIn && !holdAuthNavigation) {
            onStartForegroundService()
            val currentRoute = navController.currentDestination?.route
            if (currentRoute == "auth") {
                navController.navigate("chatlist") {
                    popUpTo("auth") { inclusive = true }
                }
            }
        }
    }

    LaunchedEffect(sessionExpired) {
        if (sessionExpired) {
            holdAuthNavigation = false
            onStopForegroundService()
            navController.navigate("auth") {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    LaunchedEffect(isLoggedIn, pendingChatId) {
        if (isLoggedIn && pendingChatId != null && navController.currentDestination?.route != "chatlist") {
            navController.popBackStack("chatlist", inclusive = false)
        }
    }

    NavHost(
        navController = navController,
        startDestination = if (isLoggedIn) "chatlist" else "auth",
    ) {
        composable("auth") {
            val vm: AuthViewModel = viewModel(
                factory = AuthViewModel.Factory(
                    repository = app.repository,
                    preferences = app.preferences,
                    onLoginTransitionHold = { hold -> holdAuthNavigation = hold },
                ),
            )
            AuthScreen(viewModel = vm)
        }

        composable("chatlist") {
            val vm: ChatListViewModel = viewModel(
                factory = ChatListViewModel.Factory(app.repository, app.preferences),
            )
            // Collect only narrow chrome slice so search/draft/preview/ping updates never recompose root nav.
            val chromeState by vm.rootChromeState.collectAsStateWithLifecycle()
            val stateHolder = rememberSaveableStateHolder()
            var selectedTab by rememberSaveable(chromeState.myUserId) { mutableStateOf(RootTab.CHATS) }
            var activeChat by remember { mutableStateOf<ChatDestination?>(null) }
            var lastOpenAtMs by remember { mutableLongStateOf(0L) }

            androidx.activity.compose.BackHandler(activeChat == null && selectedTab != RootTab.CHATS) {
                selectedTab = RootTab.CHATS
            }

            fun openChatGuarded(dest: ChatDestination) {
                val now = android.os.SystemClock.elapsedRealtime()
                if (activeChat == dest || (now - lastOpenAtMs) < 350L) return
                lastOpenAtMs = now
                activeChat = dest
            }

            LaunchedEffect(isLoggedIn, pendingChatId) {
                if (isLoggedIn && pendingChatId != null) {
                    selectedTab = RootTab.CHATS
                    openChatGuarded(ChatDestination(pendingChatId))
                    onConsumedPendingChat()
                }
            }

            val glassBackdrop = rememberGlassBackdropState(liveBlurEnabled = false)
            val tabsVisible = activeChat == null &&
                !(selectedTab == RootTab.CHATS && (chromeState.searchActive || chromeState.hasSelection || chromeState.hasPreview)) &&
                selectedTab != RootTab.DEVTOOLS

            CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
                TelegramNavigationHost(
                    activeChat = activeChat,
                    onRequestClose = { activeChat = null },
                    rootContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            stateHolder.SaveableStateProvider("${chromeState.myUserId}:${selectedTab.name}") {
                                when (selectedTab) {
                                    RootTab.CHATS -> ChatListScreen(
                                        viewModel = vm,
                                        onOpenChat = { chatId -> openChatGuarded(ChatDestination(chatId)) },
                                        onOpenSearchHit = { hit ->
                                            openChatGuarded(
                                                ChatDestination(
                                                    chatId = hit.chatId,
                                                    messageId = hit.messageId,
                                                    timeMs = hit.timeMs,
                                                ),
                                            )
                                        },
                                        onCompose = { selectedTab = RootTab.CONTACTS },
                                        onOpenDevTools = { selectedTab = RootTab.DEVTOOLS },
                                        bottomContentPadding = MaxDimens.mainTabsTotalHeight + 16.dp,
                                        externalBackdrop = glassBackdrop,
                                    )

                                    RootTab.CONTACTS -> {
                                        val colors = LocalMaxColors.current
                                        val allChats by app.repository.chats.collectAsStateWithLifecycle()
                                        val dialogs = remember(allChats) {
                                            allChats.filter { it.chatType == "DIALOG" && !it.isSavedMessages && !it.isService }
                                                .sortedBy { it.title.lowercase() }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(colors.listBackground)
                                                .statusBarsPadding(),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(MaxDimens.actionBarHeight),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = "Контакты",
                                                    color = colors.primaryText,
                                                    fontSize = 20.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                            LazyColumn(
                                                modifier = Modifier.fillMaxSize(),
                                                contentPadding = PaddingValues(
                                                    bottom = MaxDimens.mainTabsTotalHeight + 24.dp
                                                ),
                                            ) {
                                                if (dialogs.isEmpty()) {
                                                    item {
                                                        Text(
                                                            "Пока нет личных диалогов",
                                                            Modifier.padding(16.dp),
                                                            color = colors.secondaryText
                                                        )
                                                    }
                                                }
                                                items(dialogs, key = { it.id }) { contact ->
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .clickable { openChatGuarded(ChatDestination(contact.id)) }
                                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        MaxAvatar(
                                                            title = contact.title,
                                                            avatarUrl = contact.avatarUrl,
                                                            id = contact.id,
                                                            size = 44.dp,
                                                            isOnline = contact.isOnline,
                                                        )
                                                        Spacer(Modifier.width(14.dp))
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = contact.title,
                                                                color = colors.primaryText,
                                                                fontSize = 16.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = if (contact.isOnline) {
                                                                    "в сети"
                                                                } else {
                                                                    contact.subtitle.ifBlank { "недавно" }
                                                                },
                                                                color = if (contact.isOnline) colors.accent else colors.secondaryText,
                                                                fontSize = 13.5.sp,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    RootTab.SETTINGS -> SettingsScreen(
                                        repository = app.repository,
                                        preferences = app.preferences,
                                        onBack = { selectedTab = RootTab.CHATS },
                                        onLoggedOut = {
                                            onStopForegroundService()
                                            navController.navigate("auth") {
                                                popUpTo(0) { inclusive = true }
                                            }
                                        },
                                        showBackButton = false,
                                        bottomContentPadding = MaxDimens.mainTabsTotalHeight + 24.dp,
                                        displayName = chromeState.myDisplayName,
                                        userId = chromeState.myUserId,
                                        avatarUrl = chromeState.myAvatarUrl,
                                        onOpenDevTools = if (BuildConfig.DEBUG) {
                                            { selectedTab = RootTab.DEVTOOLS }
                                        } else {
                                            null
                                        },
                                    )

                                    RootTab.PROFILE -> {
                                        val colors = LocalMaxColors.current
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(colors.listBackground)
                                                .statusBarsPadding()
                                                .padding(top = 48.dp, bottom = MaxDimens.mainTabsTotalHeight + 24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            MaxAvatar(
                                                title = chromeState.myDisplayName,
                                                avatarUrl = chromeState.myAvatarUrl,
                                                id = chromeState.myUserId,
                                                size = 96.dp,
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            Text(
                                                text = chromeState.myDisplayName,
                                                color = colors.primaryText,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "ID: ${chromeState.myUserId}",
                                                color = colors.secondaryText,
                                                fontSize = 14.sp,
                                            )
                                        }
                                    }

                                    RootTab.DEVTOOLS -> DevToolsScreen(
                                        repository = app.repository,
                                        onBack = { selectedTab = RootTab.CHATS },
                                        onOpenChatListFixture = { navController.navigate("fixture_chatlist") },
                                        onOpenChatFixture = { navController.navigate("fixture_chat") },
                                    )
                                }
                            }

                            TelegramMainTabsBar(
                                selectedTab = selectedTab,
                                unreadChatsCount = chromeState.unreadTotal,
                                visible = tabsVisible,
                                onSelectTab = { selectedTab = it },
                                profileDisplayName = chromeState.myDisplayName,
                                profileUserId = chromeState.myUserId,
                                profileAvatarUrl = chromeState.myAvatarUrl,
                                backdrop = glassBackdrop,
                                modifier = Modifier.align(Alignment.BottomCenter),
                            )
                        }
                    },
                    chatContent = { dest, requestBack ->
                        val chatVm: ChatViewModel = viewModel(
                            key = "chat_${dest.chatId}_${dest.messageId}",
                            factory = ChatViewModel.Factory(
                                chatId = dest.chatId,
                                repository = app.repository,
                                preferences = app.preferences,
                                appContext = app,
                                searchMessageId = dest.messageId,
                                searchTimeMs = dest.timeMs,
                            ),
                        )
                        ChatScreen(
                            viewModel = chatVm,
                            onBack = requestBack,
                        )
                    },
                )
            }
        }

        composable(
            route = "chat/{chatId}?messageId={messageId}&timeMs={timeMs}",
            arguments = listOf(
                navArgument("chatId") { type = NavType.LongType },
                navArgument("messageId") {
                    type = NavType.LongType
                    defaultValue = 0L
                },
                navArgument("timeMs") {
                    type = NavType.LongType
                    defaultValue = 0L
                },
            ),
        ) { backStackEntry ->
            val chatId = backStackEntry.arguments?.getLong("chatId") ?: 0L
            val targetId = backStackEntry.arguments?.getLong("messageId") ?: 0L
            val targetTime = backStackEntry.arguments?.getLong("timeMs") ?: 0L
            val vm: ChatViewModel = viewModel(
                key = "chat_${chatId}_$targetId",
                factory = ChatViewModel.Factory(chatId, app.repository, app.preferences, app, targetId, targetTime),
            )
            ChatScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
            )
        }

        composable("settings") {
            SettingsScreen(
                repository = app.repository,
                preferences = app.preferences,
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    onStopForegroundService()
                    navController.navigate("auth") {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable("devtools") {
            DevToolsScreen(
                repository = app.repository,
                onBack = { navController.popBackStack() },
                onOpenChatListFixture = { navController.navigate("fixture_chatlist") },
                onOpenChatFixture = { navController.navigate("fixture_chat") },
            )
        }

        composable("fixture_chatlist") {
            SyntheticChatListShowcase(
                onBack = { navController.popBackStack() },
            )
        }

        composable("fixture_chat") {
            SyntheticChatScreenShowcase(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
