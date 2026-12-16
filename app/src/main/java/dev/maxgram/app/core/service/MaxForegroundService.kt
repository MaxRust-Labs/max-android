package dev.maxgram.app.core.service

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.IBinder
import dev.maxgram.app.MaxGramApplication
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto
import dev.maxgram.app.core.rust.uniffi.UpdateEventDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MaxForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var lastNetworkHandle: Long? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as MaxGramApplication
        val initialNotif = MaxNotificationHelper.buildServiceNotification(
            this,
            app.repository.connectionState.value,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                MaxNotificationHelper.SERVICE_NOTIFICATION_ID,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING,
            )
        } else {
            startForeground(MaxNotificationHelper.SERVICE_NOTIFICATION_ID, initialNotif)
        }

        registerNetworkCallback(app)
        observeRepository(app)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterNetworkCallback()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun observeRepository(app: MaxGramApplication) {
        val repo = app.repository
        serviceScope.launch {
            repo.connectionState.collect { state ->
                val notif = MaxNotificationHelper.buildServiceNotification(this@MaxForegroundService, state)
                getSystemService(NotificationManager::class.java)
                    ?.notify(MaxNotificationHelper.SERVICE_NOTIFICATION_ID, notif)
            }
        }

        serviceScope.launch {
            repo.events.collect { event ->
                if (event is UpdateEventDto.NewMessage) {
                    val msg = event.message
                    val isActive = repo.activeChatId.value == event.chatId
                    if (!msg.isOutgoing && !event.isSilent && !isActive) {
                        val chat = repo.chats.value.firstOrNull { it.id == event.chatId }
                        if (chat?.isMuted != true) {
                            val title = chat?.title ?: msg.senderName
                            val preview = msg.decryptedText
                                ?: msg.text.takeIf { it.isNotBlank() }
                                ?: msg.attaches.firstOrNull()?.badge
                                ?: "Новое сообщение"
                            MaxNotificationHelper.showIncomingMessageNotification(
                                context = this@MaxForegroundService,
                                chatId = event.chatId,
                                chatTitle = title,
                                senderName = msg.senderName,
                                messageId = msg.id,
                                messageTimeMs = msg.timeMs,
                                body = preview,
                                myDisplayName = repo.myDisplayName.value,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun registerNetworkCallback(app: MaxGramApplication) {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        val req = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val handle = network.networkHandle
                if (lastNetworkHandle != null && lastNetworkHandle != handle) {
                    serviceScope.launch {
                        if (app.repository.isLoggedIn.value &&
                            app.repository.connectionState.value !is ConnectionStateDto.Connecting
                        ) {
                            app.repository.reconnectNow()
                        }
                    }
                }
                lastNetworkHandle = handle
            }
        }
        networkCallback = cb
        runCatching { cm.registerNetworkCallback(req, cb) }
    }

    private fun unregisterNetworkCallback() {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return
        networkCallback?.let { cb ->
            runCatching { cm.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
    }

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, MaxForegroundService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MaxForegroundService::class.java))
        }
    }
}
