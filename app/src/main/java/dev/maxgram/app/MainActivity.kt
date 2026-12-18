package dev.maxgram.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import dev.maxgram.app.ui.navigation.ChatDestination
import dev.maxgram.app.ui.navigation.TelegramNavigationHost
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

    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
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
                factory = AuthViewModel.Factory(app.repository, app.preferences),
            )
            AuthScreen(viewModel = vm)
        }

        composable("chatlist") {
            val vm: ChatListViewModel = viewModel(
                factory = ChatListViewModel.Factory(app.repository, app.preferences),
            )
            var activeChat by remember { mutableStateOf<ChatDestination?>(null) }
            var lastOpenAtMs by remember { mutableLongStateOf(0L) }

            fun openChatGuarded(dest: ChatDestination) {
                val now = android.os.SystemClock.elapsedRealtime()
                if (activeChat == dest || (now - lastOpenAtMs) < 350L) return
                lastOpenAtMs = now
                activeChat = dest
            }

            LaunchedEffect(isLoggedIn, pendingChatId) {
                if (isLoggedIn && pendingChatId != null) {
                    openChatGuarded(ChatDestination(pendingChatId))
                    onConsumedPendingChat()
                }
            }

            TelegramNavigationHost(
                activeChat = activeChat,
                onRequestClose = { activeChat = null },
                rootContent = {
                    ChatListScreen(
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
                        onOpenSettings = { navController.navigate("settings") },
                        onOpenDevTools = { navController.navigate("devtools") },
                    )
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

        composable(
            route = "chat/{chatId}?messageId={messageId}&timeMs={timeMs}",
            arguments = listOf(
                navArgument("chatId") { type = NavType.LongType },
                navArgument("messageId") { type = NavType.LongType; defaultValue = 0L },
                navArgument("timeMs") { type = NavType.LongType; defaultValue = 0L },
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
