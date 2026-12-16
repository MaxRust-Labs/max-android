package dev.maxgram.app.core.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import dev.maxgram.app.MainActivity
import dev.maxgram.app.R
import dev.maxgram.app.core.rust.uniffi.ConnectionStateDto

object MaxNotificationHelper {
    const val CHANNEL_SERVICE = "maxgram_service"
    const val CHANNEL_MESSAGES = "maxgram_messages"
    const val SERVICE_NOTIFICATION_ID = 1001
    const val KEY_TEXT_REPLY = "key_text_reply"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val serviceChannel = NotificationChannel(
            CHANNEL_SERVICE,
            "Подключение MaxGram",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Поддержка постоянного соединения MAX без FCM"
            setShowBadge(false)
        }
        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Сообщения",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Входящие сообщения и ответы"
            enableVibration(true)
        }
        manager.createNotificationChannel(serviceChannel)
        manager.createNotificationChannel(msgChannel)
    }

    fun buildServiceNotification(context: Context, state: ConnectionStateDto): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val statusText = when (state) {
            is ConnectionStateDto.Connected -> "В сети · Соединение активно"
            is ConnectionStateDto.Connecting -> "Подключение..."
            is ConnectionStateDto.Reconnecting -> "Переподключение (${state.reason})"
            is ConnectionStateDto.Disconnected -> "Отключено"
        }

        return NotificationCompat.Builder(context, CHANNEL_SERVICE)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("MaxGram")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openPending)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun showIncomingMessageNotification(
        context: Context,
        chatId: Long,
        chatTitle: String,
        senderName: String,
        messageId: Long,
        messageTimeMs: Long,
        body: String,
        myDisplayName: String,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_CHAT_ID, chatId)
        }
        val openPending = PendingIntent.getActivity(
            context,
            chatId.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }

        val replyIntent = Intent(context, DirectReplyReceiver::class.java).apply {
            action = DirectReplyReceiver.ACTION_DIRECT_REPLY
            putExtra(DirectReplyReceiver.EXTRA_CHAT_ID, chatId)
            putExtra(DirectReplyReceiver.EXTRA_MESSAGE_ID, messageId)
            putExtra(DirectReplyReceiver.EXTRA_MESSAGE_TIME, messageTimeMs)
        }
        val replyPending = PendingIntent.getBroadcast(
            context,
            (chatId * 31 + 1).toInt(),
            replyIntent,
            replyFlags,
        )
        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Ответить...")
            .build()
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Ответить",
            replyPending,
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val markReadIntent = Intent(context, DirectReplyReceiver::class.java).apply {
            action = DirectReplyReceiver.ACTION_MARK_READ
            putExtra(DirectReplyReceiver.EXTRA_CHAT_ID, chatId)
            putExtra(DirectReplyReceiver.EXTRA_MESSAGE_ID, messageId)
            putExtra(DirectReplyReceiver.EXTRA_MESSAGE_TIME, messageTimeMs)
        }
        val markReadPending = PendingIntent.getBroadcast(
            context,
            (chatId * 31 + 2).toInt(),
            markReadIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val markReadAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_view,
            "Прочитано",
            markReadPending,
        ).build()

        val selfPerson = Person.Builder().setName(myDisplayName.ifBlank { "Вы" }).build()
        val senderPerson = Person.Builder().setName(senderName).build()
        val style = NotificationCompat.MessagingStyle(selfPerson)
            .setConversationTitle(chatTitle)
            .addMessage(body, messageTimeMs, senderPerson)

        val notif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setStyle(style)
            .setContentIntent(openPending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .addAction(replyAction)
            .addAction(markReadAction)
            .build()

        NotificationManagerCompat.from(context).notify(chatId.hashCode(), notif)
    }

    fun cancelChatNotification(context: Context, chatId: Long) {
        NotificationManagerCompat.from(context).cancel(chatId.hashCode())
    }
}
